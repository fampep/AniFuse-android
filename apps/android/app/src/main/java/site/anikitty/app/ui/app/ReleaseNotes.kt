// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType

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

/**
 * Blocks whose text mentions [query], so a reader can search the notes. A blank
 * query keeps every block, which is what an unfiltered page wants.
 */
internal fun releaseNoteBlocksMatching(
    blocks: List<ReleaseNoteBlock>,
    query: String,
): List<ReleaseNoteBlock> {
    val needle = query.trim()
    if (needle.isEmpty()) return blocks
    return blocks.filter { block ->
        when (block) {
            is ReleaseNoteBlock.Heading -> block.text.contains(needle, ignoreCase = true)
            is ReleaseNoteBlock.Bullet -> block.text.contains(needle, ignoreCase = true)
            is ReleaseNoteBlock.Paragraph -> block.text.contains(needle, ignoreCase = true)
            is ReleaseNoteBlock.Callout ->
                block.title?.contains(needle, ignoreCase = true) == true ||
                    block.lines.any { it.contains(needle, ignoreCase = true) }
        }
    }
}

@Composable
fun ReleaseNotes(
    body: String,
    modifier: Modifier = Modifier,
    /** Narrows the notes to the blocks that mention it; blank shows everything. */
    query: String = "",
) {
    val blocks = remember(body, query) {
        releaseNoteBlocksMatching(parseReleaseNotes(body), query)
    }
    if (blocks.isEmpty()) {
        if (query.isNotBlank()) {
            Text(
                "Nothing in these notes matches “${query.trim()}”.",
                color = KittyMono.Ash,
                style = KittyType.body,
                modifier = modifier,
            )
        }
        return
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        // UI v3: notes are 13sp, and a section inside a card is split from the
        // one above it by #1F1F1F — never by the #292929 card edge.
        blocks.forEachIndexed { index, block ->
            when (block) {
                is ReleaseNoteBlock.Heading -> {
                    if (index > 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))
                    }
                    Text(
                        releaseNoteInline(block.text),
                        color = KittyMono.White,
                        style = if (block.level <= 2) KittyType.section else KittyType.button,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                is ReleaseNoteBlock.Bullet -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            "•",
                            color = KittyMono.Ash,
                            style = KittyType.body,
                        )
                        Text(
                            releaseNoteInline(block.text),
                            color = KittyMono.Silver,
                            style = KittyType.body,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is ReleaseNoteBlock.Paragraph -> {
                    Text(
                        releaseNoteInline(block.text),
                        color = KittyMono.Silver,
                        style = KittyType.body,
                    )
                }
                is ReleaseNoteBlock.Callout -> {
                    val shape = RoundedCornerShape(KittyRadius.xs)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.04f), shape)
                            .border(1.dp, KittyMono.LineSoft, shape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val title = block.title
                        if (!title.isNullOrBlank()) {
                            Text(
                                releaseNoteInline(title),
                                color = KittyMono.White,
                                style = KittyType.button,
                            )
                        }
                        block.lines.forEach { line ->
                            val bullet = bulletRe.find(line)
                            if (bullet != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text("•", color = KittyMono.Ash, style = KittyType.body)
                                    Text(
                                        releaseNoteInline(bullet.groupValues[1].trim()),
                                        color = KittyMono.Silver,
                                        style = KittyType.body,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Text(
                                    releaseNoteInline(line),
                                    color = KittyMono.Silver,
                                    style = KittyType.body,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
