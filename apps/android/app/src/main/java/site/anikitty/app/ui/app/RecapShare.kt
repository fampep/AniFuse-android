// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.data.account.LevelDto
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.stats.YearRecap
import site.anikitty.app.data.stats.recapCardStats
import java.io.File

// A 1080×1920 black-and-white recap card drawn with plain Canvas calls (no
// screenshots, no network), saved to the cache and handed to the share sheet.
// The level tag is the one coloured element, like everywhere else.

private const val W = 1080
private const val H = 1920

internal fun drawRecapCard(r: YearRecap, level: LevelDto?): Bitmap {
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFF080808.toInt())
    val white = 0xFFFFFFFF.toInt()
    val silver = 0xFFA1A1A1.toInt()
    val ash = 0xFF707070.toInt()
    val line = 0xFF292929.toInt()
    val coal = 0xFF101010.toInt()
    fun paint(size: Float, color: Int, bold: Boolean = false, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        letterSpacing = spacing
    }
    val left = 96f
    c.drawText("${r.year} ON ANIFUSE", left, 200f, paint(36f, ash, bold = true, spacing = 0.18f))
    c.drawText("My year", left, 330f, paint(120f, white, bold = true))
    c.drawText("in anime", left, 460f, paint(120f, white, bold = true))

    // Stat grid: two columns of hairline cards.
    val stats = recapCardStats(r)
    val cardW = (W - left * 2 - 32f) / 2f
    val cardH = 210f
    var y = 560f
    stats.forEachIndexed { i, (value, label) ->
        val x = if (i % 2 == 0) left else left + cardW + 32f
        if (i % 2 == 0 && i > 0) y += cardH + 32f
        val rect = RectF(x, y, x + cardW, y + cardH)
        c.drawRoundRect(rect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = coal })
        c.drawRoundRect(rect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = line; style = Paint.Style.STROKE; strokeWidth = 3f })
        c.drawText(value, x + 40f, y + 115f, paint(84f, white, bold = true))
        c.drawText(label, x + 40f, y + 170f, paint(36f, silver))
    }
    y += cardH + 90f

    // Top titles.
    if (r.top.isNotEmpty()) {
        c.drawText("MOST WATCHED", left, y, paint(32f, ash, bold = true, spacing = 0.18f))
        y += 30f
        val titlePaint = paint(44f, white, bold = true)
        r.top.take(5).forEachIndexed { i, t ->
            y += 80f
            c.drawText("${i + 1}", left, y, paint(44f, silver, bold = true))
            var title = t.title
            val maxW = W - left * 2 - 80f - 200f
            while (title.length > 4 && titlePaint.measureText(title) > maxW) title = title.dropLast(2).trimEnd() + "…"
            c.drawText(title, left + 80f, y, titlePaint)
            val eps = "${t.episodes} ep"
            val ep = paint(36f, silver)
            c.drawText(eps, W - left - ep.measureText(eps), y, ep)
        }
        y += 60f
    }

    // Level tag (coloured, the one exception to black and white).
    if (level != null) {
        val col = LevelRules.levelColor(level.level).toInt()
        val label = "Lv ${level.level} · ${level.role.name}"
        val p = paint(40f, col, bold = true)
        val tw = p.measureText(label)
        val rect = RectF(left, y, left + tw + 64f, y + 84f)
        c.drawRoundRect(rect, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (col and 0x00FFFFFF) or 0x22000000 })
        c.drawRoundRect(rect, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.STROKE; strokeWidth = 3f })
        c.drawText(label, left + 32f, y + 56f, p)
    }

    c.drawLine(left, H - 200f, W - left, H - 200f, Paint().apply { color = line; strokeWidth = 2f })
    c.drawText("AniFuse", left, H - 110f, paint(48f, white, bold = true))
    val site = "anikitty.moe"
    val sp = paint(36f, silver)
    c.drawText(site, W - left - sp.measureText(site), H - 110f, sp)
    return bmp
}

/** Draws, saves under cache/frames and opens the share sheet. */
internal suspend fun shareRecapCard(context: Context, r: YearRecap, level: LevelDto?): Boolean {
    val file = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "frames").apply { mkdirs() }
            val out = File(dir, "anifuse-recap-${r.year}.png")
            val bmp = drawRecapCard(r, level)
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            out
        }.getOrNull()
    } ?: return false
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My ${r.year} in anime on AniFuse")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share recap").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
