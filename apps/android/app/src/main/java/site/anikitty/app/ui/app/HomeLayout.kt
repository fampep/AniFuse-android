// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.RestartAlt
import site.anikitty.app.ui.components.ButtonLeadingIcon
import site.anikitty.app.ui.components.KittySwitch
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyFaint
import site.anikitty.app.ui.theme.KittyMuted
import site.anikitty.app.ui.theme.KittyOnAccent
import site.anikitty.app.ui.theme.KittyText

data class HomeSection(
    val id: String,
    val title: String,
)

data class HomeSectionState(
    val id: String,
    val title: String,
    val enabled: Boolean,
)

object HomeCatalog {
    /**
     * Home v2 order: what you are watching first, then discovery.
     * "Upcoming" is no longer a home shelf — it has its own page.
     */
    val sections = listOf(
        HomeSection("featured", "Featured"),
        HomeSection("continue", "Continue watching"),
        HomeSection("fresh", "Latest Episodes"),
        HomeSection("manga", "Manga"),
        HomeSection("airing", "Top Airing"),
        HomeSection("trending", "Trending Now"),
        HomeSection("popular", "Popular Anime"),
        HomeSection("rated", "Top Rated"),
        HomeSection("recent", "Recently Added"),
        HomeSection("season", "This season"),
        HomeSection("foryou", "Recommended For You"),
        HomeSection("because", "Because You Watched"),
        HomeSection("gems", "Hidden Gems"),
        HomeSection("top", "Top 10"),
        HomeSection("plan", "Plan to watch"),
        HomeSection("network", "Network"),
        HomeSection("collection", "Collection"),
        HomeSection("genres", "Genres"),
    )

    /**
     * Shelves that ship hidden. A fresh Home keeps the Miruro order: hero,
     * continue, latest episodes, top airing, then discovery rows.
     */
    val hiddenByDefault: Set<String> = setOf(
        "top",
        "plan",
        "network",
        "collection",
        "genres",
    )

    /** Default order written by the previous layout version. */
    internal val legacyV3Order = listOf(
        "continue", "featured", "fresh", "trending", "popular", "foryou",
        "rated", "recent", "because", "season", "gems", "airing", "top",
        "plan", "network", "collection", "genres",
    )
    internal val legacyV3Hidden = setOf(
        "airing", "plan", "network", "collection", "genres", "top",
    )
}

/**
 * Order and visibility of home rows.
 * Missing ids from a newer build are appended so a saved layout does not drop them.
 */
class HomeLayoutStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("anikitty_home", Context.MODE_PRIVATE)

    /**
     * Process-wide recomposition tick. A row can be hidden from its own header
     * (which holds its own store), so the feed reading [sections] from another
     * instance has to see that write too.
     */
    private val tick: Int get() = layoutTick.intValue

    init {
        migrateToV3()
        migrateToV4()
    }

    /**
     * Home v2 rewrite: Continue watching moves to the top and the Upcoming rail
     * leaves the page (it has a dedicated screen now). A saved v2 order is kept
     * for everything else so nobody loses their arrangement.
     */
    private fun migrateToV3() {
        if (prefs.contains(ORDER_V3)) return
        val known = HomeCatalog.sections.map { it.id }
        val savedOrder = prefs.getString(LEGACY_ORDER, null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it in known }
            .orEmpty()
        val order = if (savedOrder.isEmpty()) {
            HomeCatalog.legacyV3Order.filter { it in known }
        } else {
            (listOf("continue") + savedOrder.filter { it != "continue" })
                .distinct()
                .let { ids -> ids + known.filter { it !in ids } }
        }
        val hidden = prefs.getString(LEGACY_HIDDEN, null)
            ?: HomeCatalog.legacyV3Hidden.joinToString(",")
        prefs.edit()
            .putString(ORDER_V3, order.joinToString(","))
            .putString(HIDDEN_V3, hidden)
            .apply()
    }

    /**
     * Home v4: Miruro order. The hero leaves the row stack, Latest Episodes and
     * Top Airing move up, and Top Airing is visible by default. A customised
     * layout is preserved; only the previous defaults are upgraded.
     */
    private fun migrateToV4() {
        if (prefs.contains(ORDER)) return
        val known = HomeCatalog.sections.map { it.id }
        val v3 = prefs.getString(ORDER_V3, null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it in known }
            .orEmpty()
        val order = if (v3.isEmpty() || v3 == HomeCatalog.legacyV3Order.filter { it in known }) {
            known
        } else {
            v3 + known.filter { it !in v3 }
        }
        val v3Hidden = prefs.getString(HIDDEN_V3, null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
        val hidden = if (v3Hidden == null || v3Hidden == HomeCatalog.legacyV3Hidden) {
            HomeCatalog.hiddenByDefault
        } else {
            v3Hidden.filter { it in known }.toSet()
        }
        prefs.edit()
            .putString(ORDER, order.joinToString(","))
            .putString(HIDDEN, hidden.joinToString(","))
            .apply()
    }

    fun sections(): List<HomeSectionState> {
        tick
        val catalog = HomeCatalog.sections
        val known = catalog.map { it.id }
        val hidden = hidden()
        val saved = prefs.getString(ORDER, null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it in known }
            .orEmpty()
        val ids = if (saved.isEmpty()) known else saved + known.filter { it !in saved }
        val titles = catalog.associate { it.id to it.title }
        return ids.map { id ->
            HomeSectionState(id = id, title = titles.getValue(id), enabled = id !in hidden)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        val next = hidden().toMutableSet()
        if (enabled) next.remove(id) else next.add(id)
        prefs.edit().putString(HIDDEN, next.joinToString(",")).apply()
        layoutTick.intValue++
    }

    /** Rows the reader has hidden, in catalogue order — the "hidden sections" list. */
    fun hiddenSections(): List<HomeSectionState> = sections().filter { !it.enabled }

    fun hide(id: String) = setEnabled(id, false)

    fun show(id: String) = setEnabled(id, true)

    fun move(id: String, delta: Int) {
        val ids = sections().map { it.id }.toMutableList()
        val index = ids.indexOf(id)
        val target = index + delta
        if (index < 0 || target !in ids.indices) return
        val displaced = ids[target]
        ids[target] = id
        ids[index] = displaced
        prefs.edit().putString(ORDER, ids.joinToString(",")).apply()
        layoutTick.intValue++
    }

    fun reset() {
        prefs.edit()
            .remove(ORDER)
            .remove(HIDDEN)
            .remove(ORDER_V3)
            .remove(HIDDEN_V3)
            .remove(LEGACY_ORDER)
            .remove(LEGACY_HIDDEN)
            .remove("order_phone")
            .remove("hidden_phone")
            .remove("order_tv")
            .remove("hidden_tv")
            .apply()
        layoutTick.intValue++
    }

    /** Restore a saved order/visibility from a settings export. */
    fun applyLayout(order: List<String>, hidden: Set<String>) {
        val known = HomeCatalog.sections.map { it.id }.toSet()
        val ids = order.filter { it in known } + known.filter { it !in order }
        val hiddenIds = hidden.filter { it in known }
        prefs.edit()
            .putString(ORDER, ids.joinToString(","))
            .putString(HIDDEN, hiddenIds.joinToString(","))
            .apply()
        layoutTick.intValue++
    }

    /** Whether the featured hero carousel rotates on its own. */
    fun heroAutoplay(): Boolean = prefs.getBoolean(KEY_HERO_AUTOPLAY, true)

    fun setHeroAutoplay(on: Boolean) {
        prefs.edit().putBoolean(KEY_HERO_AUTOPLAY, on).apply()
    }

    private fun hidden(): Set<String> {
        val raw = prefs.getString(HIDDEN, null)
        return raw
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
    }

    companion object {
        const val ORDER = "order_v4"
        const val HIDDEN = "hidden_v4"
        const val ORDER_V3 = "order_v3"
        const val HIDDEN_V3 = "hidden_v3"
        const val LEGACY_ORDER = "order_v2"
        const val LEGACY_HIDDEN = "hidden_v2"
        const val KEY_HERO_AUTOPLAY = "hero_autoplay"

        /** Shared by every store instance; see [tick]. */
        private val layoutTick = mutableIntStateOf(0)
    }
}

/** Headings that render a catalogue row under another name. */
private val HOME_TITLE_ALIASES = mapOf(
    "airing today" to "airing",
    "seasonal" to "season",
)

/**
 * Catalogue id for a rendered Home heading, or null when the heading is not a
 * hideable row (a network or collection name, or the Upcoming block that has
 * its own page). Lets a header offer "hide" without the feed passing an id.
 */
internal fun homeSectionIdForTitle(title: String): String? {
    val key = title.trim().lowercase()
    HomeCatalog.sections.firstOrNull { it.title.lowercase() == key }?.let { return it.id }
    return HOME_TITLE_ALIASES[key]
}

/**
 * One process-wide store for the in-page hide / restore controls, so they share
 * the saved layout with the feed's own instance.
 */
private object HomeLayoutHolder {
    @Volatile
    var store: HomeLayoutStore? = null
}

internal fun sharedHomeLayoutStore(context: Context): HomeLayoutStore =
    HomeLayoutHolder.store ?: synchronized(HomeLayoutHolder) {
        HomeLayoutHolder.store ?: HomeLayoutStore(context.applicationContext)
            .also { HomeLayoutHolder.store = it }
    }

@Composable
fun HomeLayoutSettings(store: HomeLayoutStore) {
    val sections = store.sections()
    var heroAuto by remember { mutableStateOf(store.heroAutoplay()) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Rotate the featured hero",
                    color = KittyText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                KittySwitch(
                    checked = heroAuto,
                    onCheckedChange = {
                        heroAuto = it
                        store.setHeroAutoplay(it)
                    },
                )
            }
        }
        // Hidden rows first: the reader who hid one wants it back without hunting
        // through every row below.
        val hidden = sections.filter { !it.enabled }
        if (hidden.isNotEmpty()) {
            SpaceCard {
                Text(
                    "Hidden sections",
                    color = KittyText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                hidden.forEach { section ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            section.title,
                            color = KittyMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { store.show(section.id) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) { Text("Show") }
                    }
                }
            }
        }
        SpaceCard {
            sections.forEachIndexed { index, section ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        section.title,
                        color = if (section.enabled) KittyText else KittyFaint,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { store.move(section.id, -1) },
                        enabled = index > 0,
                    ) { ButtonLeadingIcon(Icons.Outlined.ArrowUpward); Text("Up") }
                    TextButton(
                        onClick = { store.move(section.id, 1) },
                        enabled = index < sections.lastIndex,
                    ) { ButtonLeadingIcon(Icons.Outlined.ArrowDownward); Text("Down") }
                    Spacer(modifier = Modifier.width(4.dp))
                    KittySwitch(
                        checked = section.enabled,
                        onCheckedChange = { store.setEnabled(section.id, it) },
                    )
                }
            }
            OutlinedButton(
                onClick = { store.reset() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMuted),
            ) { ButtonLeadingIcon(Icons.Outlined.RestartAlt); Text("Reset home") }
        }
    }
}
