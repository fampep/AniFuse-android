// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * One block of a Forgejo release body.
 *
 * The release workflow publishes prose (headings, bullets, callouts), while the
 * forge also supports a generated "What's Changed" pull-request list. The App
 * builds screen used to render only the PR list, so a prose release looked like
 * it had no notes at all.
 */
internal sealed interface ReleaseNoteBlock {
    data class Heading(val level: Int, val text: String) : ReleaseNoteBlock
    data class Bullet(val text: String) : ReleaseNoteBlock
    data class Paragraph(val text: String) : ReleaseNoteBlock
    data class Callout(
        val kind: String?,
        val title: String?,
        val lines: List<String>,
    ) : ReleaseNoteBlock
}

private val headingRe = Regex("""^(#{1,6})\s+(.*)$""")
private val bulletRe = Regex("""^\s*[-*+]\s+(.*)$""")
private val orderedRe = Regex("""^\s*\d+[.)]\s+(.*)$""")
private val quoteRe = Regex("""^\s*>\s?(.*)$""")
private val markerRe = Regex("""^\[!(WARNING|IMPORTANT|NOTE|TIP|CAUTION)\]\s*$""", RegexOption.IGNORE_CASE)

internal fun parseReleaseNotes(body: String): List<ReleaseNoteBlock> {
    val text = body.replace("\r\n", "\n").trim()
    if (text.isEmpty()) return emptyList()
    val out = ArrayList<ReleaseNoteBlock>()
    var quoteKind: String? = null
    val quoteLines = ArrayList<String>()

    fun flushQuote() {
        if (quoteLines.isNotEmpty() || quoteKind != null) {
            out += ReleaseNoteBlock.Callout(
                kind = quoteKind,
                title = quoteLines.firstOrNull(),
                lines = quoteLines.drop(1),
            )
        }
        quoteKind = null
        quoteLines.clear()
    }

    for (raw in text.split("\n")) {
        val line = raw.trimEnd()
        val quoted = quoteRe.find(line)
        if (quoted != null) {
            val inner = quoted.groupValues[1].trim()
            val marker = markerRe.find(inner)
            if (marker != null) {
                quoteKind = marker.groupValues[1].lowercase()
                continue
            }
            if (inner.isNotEmpty()) quoteLines += inner
            continue
        }
        flushQuote()
        if (line.isBlank()) continue
        val heading = headingRe.find(line)
        if (heading != null) {
            val level = heading.groupValues[1].length
            val title = heading.groupValues[2].trim()
            if (title.isNotEmpty()) out += ReleaseNoteBlock.Heading(level, title)
            continue
        }
        val bullet = bulletRe.find(line) ?: orderedRe.find(line)
        if (bullet != null) {
            out += ReleaseNoteBlock.Bullet(bullet.groupValues[1].trim())
            continue
        }
        out += ReleaseNoteBlock.Paragraph(line.trim())
    }
    flushQuote()
    return out
}

/** `**bold**` and `` `code` `` only; release notes need nothing heavier. */
internal fun releaseNoteInline(raw: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < raw.length) {
        val boldAt = raw.indexOf("**", index)
        val codeAt = raw.indexOf('`', index)
        val at = when {
            boldAt < 0 -> codeAt
            codeAt < 0 -> boldAt
            else -> minOf(boldAt, codeAt)
        }
        if (at < 0) {
            append(raw.substring(index))
            break
        }
        append(raw.substring(index, at))
        if (at == boldAt) {
            val end = raw.indexOf("**", at + 2)
            if (end < 0) {
                append(raw.substring(at))
                break
            }
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(raw.substring(at + 2, end))
            pop()
            index = end + 2
        } else {
            val end = raw.indexOf('`', at + 1)
            if (end < 0) {
                append(raw.substring(at))
                break
            }
            pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
            append(raw.substring(at + 1, end))
            pop()
            index = end + 1
        }
    }
}

@Composable
fun ReleaseNotes(
    body: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val blocks = remember(body) { parseReleaseNotes(body) }
    if (blocks.isEmpty()) return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        blocks.forEach { block ->
            when (block) {
                is ReleaseNoteBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 22.sp
                        2 -> 19.sp
                        3 -> 17.sp
                        else -> 15.sp
                    }
                    Text(
                        releaseNoteInline(block.text),
                        color = palette.text,
                        fontWeight = FontWeight.Black,
                        fontSize = size,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.padding(top = if (block.level <= 2) 6.dp else 2.dp),
                    )
                }
                is ReleaseNoteBlock.Bullet -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            "•",
                            color = palette.faint,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                        Text(
                            releaseNoteInline(block.text),
                            color = palette.muted,
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is ReleaseNoteBlock.Paragraph -> {
                    Text(
                        releaseNoteInline(block.text),
                        color = palette.muted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                }
                is ReleaseNoteBlock.Callout -> {
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.04f), shape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.14f), shape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val title = block.title
                        if (!title.isNullOrBlank()) {
                            Text(
                                releaseNoteInline(title),
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                        block.lines.forEach { line ->
                            val bullet = bulletRe.find(line)
                            if (bullet != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text("•", color = palette.faint, fontSize = 13.sp)
                                    Text(
                                        releaseNoteInline(bullet.groupValues[1].trim()),
                                        color = palette.muted,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Text(
                                    releaseNoteInline(line),
                                    color = palette.muted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
