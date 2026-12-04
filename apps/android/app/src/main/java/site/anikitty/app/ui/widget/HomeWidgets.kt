// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.AnikittyApp
import site.anikitty.app.MainActivity
import site.anikitty.app.data.local.WatchHistoryEntity

// Home-screen widgets (mockup 4), strict black/white: "Continue watching"
// with two covers and progress bars, and a 1x1 "Next: EP n". Data comes from
// the on-device watch history only.

private val Ink = Color(0xFF080808)
private val Line = Color(0xFF292929)
private val Silver = Color(0xFFA1A1A1)

/** One show on a widget. */
internal data class WidgetShow(
    val anilistId: Int,
    val title: String,
    val coverUrl: String?,
    val nextEpisode: Int,
    /** 0..1 within the current episode, or overall when no playhead. */
    val progress: Float,
)

/** In-progress shows, most recent first. Pure so it can be unit-tested. */
internal fun continueWatching(history: List<WatchHistoryEntity>, limit: Int): List<WidgetShow> =
    history
        .filter { entry ->
            val status = entry.listStatus?.uppercase()
            status != "COMPLETED" && status != "DROPPED" && status != "PLANNING" &&
                (entry.positionMs > 0L || entry.episodesFinished() > 0)
        }
        .sortedByDescending { it.updatedAtEpochMs }
        .take(limit)
        .map { entry ->
            val inEpisode = entry.positionMs > 2_000L && entry.durationMs > 0L
            val progress = when {
                inEpisode -> entry.positionMs.toFloat() / entry.durationMs
                (entry.totalEpisodes ?: 0) > 0 -> entry.episodesFinished().toFloat() / entry.totalEpisodes!!
                else -> 0f
            }.coerceIn(0f, 1f)
            val next = if (inEpisode) entry.episode else entry.episodesFinished() + 1
            WidgetShow(entry.anilistId, entry.title, entry.coverImageUrl, next.coerceAtLeast(1), progress)
        }

private suspend fun loadShows(context: Context, limit: Int): List<WidgetShow> {
    val app = context.applicationContext as? AnikittyApp ?: return emptyList()
    val history = runCatching { app.database.watchHistoryDao().getAll() }.getOrDefault(emptyList())
    return continueWatching(history, limit)
}

private suspend fun loadCover(context: Context, url: String?): Bitmap? {
    if (url.isNullOrBlank()) return null
    return withTimeoutOrNull(5_000L) {
        runCatching {
            val request = ImageRequest.Builder(context).data(url).size(240, 340).allowHardware(false).build()
            (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }
}

private fun openIntent(context: Context, show: WidgetShow?): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (show != null) {
            putExtra(MainActivity.EXTRA_TITLE_ID, show.anilistId)
            putExtra(MainActivity.EXTRA_EPISODE, show.nextEpisode)
        }
    }

class ContinueWatchingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val shows = loadShows(context, 2)
        val covers = shows.map { loadCover(context, it.coverUrl) }
        val intents = shows.map { openIntent(context, it) }
        val fallback = openIntent(context, null)
        provideContent { ContinueContent(shows, covers, intents, fallback) }
    }
}

@Composable
private fun ContinueContent(shows: List<WidgetShow>, covers: List<Bitmap?>, intents: List<Intent>, fallback: Intent) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Ink)
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(fallback)),
    ) {
        Text(
            "Continue watching",
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(GlanceModifier.height(8.dp))
        if (shows.isEmpty()) {
            Text(
                "Start a show and it lands here.",
                style = TextStyle(color = ColorProvider(Silver), fontSize = 12.sp),
            )
            return@Column
        }
        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            shows.forEachIndexed { i, show ->
                if (i > 0) Spacer(GlanceModifier.width(8.dp))
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(intents[i])),
                ) {
                    val cover = covers.getOrNull(i)
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .cornerRadius(8.dp)
                            .background(Line),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (cover != null) {
                            Image(
                                provider = ImageProvider(cover),
                                contentDescription = show.title,
                                contentScale = ContentScale.Crop,
                                modifier = GlanceModifier.fillMaxSize().cornerRadius(8.dp),
                            )
                        } else {
                            Text(show.title, style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp), maxLines = 3)
                        }
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = show.progress,
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = ColorProvider(Color.White),
                        backgroundColor = ColorProvider(Line),
                    )
                }
            }
        }
    }
}

class NextEpisodeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val show = loadShows(context, 1).firstOrNull()
        val intent = openIntent(context, show)
        provideContent { NextContent(show, intent) }
    }
}

@Composable
private fun NextContent(show: WidgetShow?, intent: Intent) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Ink)
            .cornerRadius(16.dp)
            .padding(10.dp)
            .clickable(actionStartActivity(intent)),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            show?.title ?: "AniFuse",
            style = TextStyle(color = ColorProvider(Silver), fontSize = 11.sp),
            maxLines = 2,
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            if (show != null) "Next: EP ${show.nextEpisode}" else "Nothing yet",
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold),
        )
    }
}

class ContinueWatchingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueWatchingWidget()
}

class NextEpisodeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextEpisodeWidget()
}

/** Refresh both widgets (cheap when none are placed). */
object HomeWidgets {
    suspend fun refresh(context: Context) {
        runCatching { ContinueWatchingWidget().updateAll(context) }
        runCatching { NextEpisodeWidget().updateAll(context) }
    }
}
