// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.PlayerView
import site.anikitty.app.ui.app.spacePress

/**
 * Small chrome pieces pulled out of PlayerScreen so the page file stops growing.
 * Nothing here holds player state; every value arrives as a parameter.
 */

/** Pill used by the "watch below" shelf in the theater. */
@Composable
internal fun ShelfAction(
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val filled = selected
    val tint = when {
        filled -> Color.Black
        enabled -> Color.White.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.3f)
    }
    Box(
        modifier = Modifier
            .height(36.dp)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .background(if (filled) Color.White else Color(0xFF0C0C10))
            .border(
                0.5.dp,
                if (filled) Color.White else Color.White.copy(alpha = if (enabled) 0.08f else 0.04f),
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = tint)
                Spacer(Modifier.width(4.dp))
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}

/** Uppercase section divider inside the player menu. */
@Composable
internal fun PlayerMenuSectionLabel(label: String) {
    Text(
        label.uppercase(),
        color = Color.White.copy(alpha = 0.45f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp, end = 16.dp),
    )
}

/** Grabs the current video frame through PixelCopy and hands it to the share sheet. */
internal fun capturePlayerFrame(context: android.content.Context, playerView: PlayerView?) {
    val surfaceView = playerView?.videoSurfaceView as? android.view.SurfaceView
    val surface = surfaceView?.holder?.surface
    if (surfaceView == null || surface == null || !surface.isValid ||
        surfaceView.width <= 0 || surfaceView.height <= 0
    ) {
        Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
        return
    }
    val bitmap = android.graphics.Bitmap.createBitmap(
        surfaceView.width,
        surfaceView.height,
        android.graphics.Bitmap.Config.ARGB_8888,
    )
    android.view.PixelCopy.request(
        surfaceView,
        bitmap,
        { result ->
            if (result != android.view.PixelCopy.SUCCESS) {
                Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
                return@request
            }
            val dir = java.io.File(context.cacheDir, "frames").apply { mkdirs() }
            val file = java.io.File(dir, "frame-${System.currentTimeMillis()}.png")
            val wrote = runCatching {
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }.isSuccess
            if (!wrote) {
                Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
                return@request
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                android.content.Intent.createChooser(share, "Save frame")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
        android.os.Handler(android.os.Looper.getMainLooper()),
    )
}

/** Percent-encodes a query value without pulling in android.net.Uri. */
internal fun encodeQueryComponent(value: String): String {
    val hex = "0123456789ABCDEF"
    val out = StringBuilder(value.length)
    for (byte in value.toByteArray(Charsets.UTF_8)) {
        val code = byte.toInt() and 0xFF
        val ch = code.toChar()
        val plain = code < 128 && (
            ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' || ch == '~'
            )
        if (plain) {
            out.append(ch)
        } else {
            out.append('%').append(hex[code shr 4]).append(hex[code and 0x0F])
        }
    }
    return out.toString()
}

/** Public forum link that carries the show and episode so the board can prefill. */
internal fun playerReportUrl(title: String, episode: Int): String =
    "https://anikitty.moe/forum.html?ref=player&title=${encodeQueryComponent(title)}&episode=$episode"
