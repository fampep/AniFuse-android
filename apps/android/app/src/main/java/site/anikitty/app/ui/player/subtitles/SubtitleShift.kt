// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.ByteArrayOutputStream

/**
 * Subtitle timing shift.
 *
 * Media3 has no caption-offset knob anywhere on `MediaItem.SubtitleConfiguration`,
 * the text renderer, or `SubtitleView`, so the only way to move a line earlier
 * or later is to hand the player a re-timed copy of the sidecar file. This wraps
 * the top of the data-source chain and does exactly that, and only for the URIs
 * that carry [SUB_SHIFT_MARKER] in their fragment.
 *
 * Everything else — the video, every HLS segment, a subtitle with no shift —
 * passes straight through to the upstream factory untouched, so a viewer who
 * never touches the control keeps the exact pipeline they had.
 */
private const val SUB_SHIFT_MARKER = "anikitty-sub-shift"

/** Marks a subtitle URI as re-timed by [shiftMs]. */
internal fun subShiftUri(uri: Uri, shiftMs: Int): Uri {
    if (shiftMs == 0) return uri
    val marker = "$SUB_SHIFT_MARKER=$shiftMs"
    val existing = uri.fragment
    return uri.buildUpon()
        .fragment(if (existing.isNullOrEmpty()) marker else "$existing&$marker")
        .build()
}

/** The shift a marked subtitle URI carries, or null when it is not marked. */
internal fun subShiftMsFromUri(uri: Uri?): Int? {
    val fragment = uri?.fragment ?: return null
    val entry = fragment.split('&').firstOrNull { it.startsWith("$SUB_SHIFT_MARKER=") }
        ?: return null
    return entry.removePrefix("$SUB_SHIFT_MARKER=").toIntOrNull()?.takeIf { it != 0 }
}

/** The same URI with only our marker dropped, so the real host still sees its own fragment. */
private fun subShiftStrippedUri(uri: Uri): Uri {
    val kept = uri.fragment
        ?.split('&')
        ?.filterNot { it.startsWith("$SUB_SHIFT_MARKER=") }
        ?.joinToString("&")
        .orEmpty()
    return uri.buildUpon().fragment(kept.takeIf { it.isNotEmpty() }).build()
}

/** Timing-line shape shared by SRT, WebVTT and ASS/SSA: `[H:]MM:SS[,.]fff`. */
private val SUB_TIMESTAMP = Regex("""(?:(\d{1,3}):)?(\d{1,2}):(\d{1,2})[,.](\d{1,3})""")

/** Only lines that actually carry timing are rewritten — counters and prose stay byte-exact. */
private fun subTimingLine(line: String): Boolean =
    line.contains("-->") || line.trimStart().startsWith("Dialogue:")

private fun subShiftStamp(match: MatchResult, shiftMs: Int): String {
    val hours = match.groupValues[1]
    val minutes = match.groupValues[2].toIntOrNull() ?: return match.value
    val seconds = match.groupValues[3].toIntOrNull() ?: return match.value
    val fraction = match.groupValues[4]
    val fractionMs = when (fraction.length) {
        1 -> (fraction.toIntOrNull() ?: 0) * 100
        2 -> (fraction.toIntOrNull() ?: 0) * 10
        else -> fraction.take(3).toIntOrNull() ?: 0
    }
    val base = ((hours.toIntOrNull() ?: 0) * 3_600L + minutes * 60L + seconds) * 1_000L + fractionMs
    val moved = (base + shiftMs).coerceAtLeast(0L)
    val outHours = moved / 3_600_000L
    val outMinutes = (moved / 60_000L) % 60L
    val outSeconds = (moved / 1_000L) % 60L
    val outMs = moved % 1_000L
    val head = if (hours.isEmpty() && outHours == 0L) {
        ""
    } else {
        outHours.toString().padStart(if (hours.isEmpty()) 1 else hours.length, '0') + ":"
    }
    val tail = when (fraction.length) {
        1 -> (outMs / 100L).toString()
        2 -> (outMs / 10L).toString().padStart(2, '0')
        else -> outMs.toString().padStart(3, '0')
    }
    val separator = if (match.value.contains(',')) ',' else '.'
    return head +
        outMinutes.toString().padStart(2, '0') + ":" +
        outSeconds.toString().padStart(2, '0') + separator + tail
}

/** Re-time every timing line of a caption file. Non-timing lines are returned unchanged. */
internal fun shiftSubtitleText(text: String, shiftMs: Int): String {
    if (shiftMs == 0) return text
    return text.split('\n').joinToString("\n") { line ->
        if (subTimingLine(line)) {
            SUB_TIMESTAMP.replace(line) { subShiftStamp(it, shiftMs) }
        } else {
            line
        }
    }
}

/**
 * Latin-1 round-trips every byte, so an untouched line stays byte-identical no
 * matter what encoding the provider actually used. Only the rewritten timing
 * digits are ASCII anyway.
 */
internal fun shiftSubtitleBytes(raw: ByteArray, shiftMs: Int): ByteArray {
    if (shiftMs == 0) return raw
    val text = String(raw, Charsets.ISO_8859_1)
    return shiftSubtitleText(text, shiftMs).toByteArray(Charsets.ISO_8859_1)
}

@OptIn(UnstableApi::class)
private fun readFully(source: DataSource): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val read = source.read(buffer, 0, buffer.size)
        if (read == C.RESULT_END_OF_INPUT) break
        if (read > 0) out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

/**
 * Passes every load straight through unless the URI is marked, in which case it
 * pulls the sidecar once, re-times it, and serves the rewritten bytes.
 */
@OptIn(UnstableApi::class)
internal class SubtitleShiftDataSource(
    private val upstream: DataSource,
) : DataSource {
    private var shifted: ByteArrayDataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val shiftMs = subShiftMsFromUri(dataSpec.uri)
        if (shiftMs == null) return upstream.open(dataSpec)
        val raw = try {
            upstream.open(dataSpec.buildUpon().setUri(subShiftStrippedUri(dataSpec.uri)).build())
            readFully(upstream)
        } finally {
            upstream.close()
        }
        val source = ByteArrayDataSource(shiftSubtitleBytes(raw, shiftMs))
        shifted = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val source = shifted ?: return upstream.read(buffer, offset, length)
        return source.read(buffer, offset, length)
    }

    override fun getUri(): Uri? = shifted?.uri ?: upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()

    override fun close() {
        shifted?.close()
        shifted = null
        upstream.close()
    }
}

/** Top of the player data-source chain, with subtitle re-timing bolted on. */
@OptIn(UnstableApi::class)
internal fun subtitleShiftFactory(upstream: DataSource.Factory): DataSource.Factory =
    DataSource.Factory { SubtitleShiftDataSource(upstream.createDataSource()) }
