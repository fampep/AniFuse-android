// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Stage 1 of moving the player menu out of `PlayerScreen`.
 *
 * The root sheet used to inline every side effect (lock, screenshot, next,
 * report, PiP) in its row callbacks. They live here instead, so the rows only
 * describe what they show and the sheet can be lifted into its own file without
 * dragging `PlayerScreen`'s whole state graph along.
 */
internal class PlayerMenuActions(
    val openPage: (PlayerMenuPage) -> Unit,
    val close: () -> Unit,
    val lockControls: () -> Unit,
    val screenshot: () -> Unit,
    val enterPip: () -> Unit,
    val nextEpisode: () -> Unit,
    val openEpisodes: () -> Unit,
    val report: () -> Unit,
) {
    fun open(page: PlayerMenuPage) = openPage(page)

    companion object {
        /** Prefills the public forum, or falls back to the browser. */
        fun reportAction(
            context: Context,
            onReport: ((String) -> Unit)?,
            title: String,
            episode: Int,
        ): () -> Unit = {
            val url = playerReportUrl(title, episode)
            val handler = onReport
            if (handler != null) handler(url) else openInBrowser(context, url)
        }

        fun openInBrowser(context: Context, url: String) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }
}
