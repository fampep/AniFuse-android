// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.screenshots

import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Installs the fake keystore before Robolectric builds AnikittyApp. */
class ShotRunner(klass: Class<*>) : RobolectricTestRunner(klass) {
    init {
        FakeAndroidKeyStore.install()
    }
}

/**
 * Renders must not touch the internet: every request except the local
 * fixture server goes to a dead proxy and fails fast. That keeps the install
 * ping, AniList, TMDB and the account API out of the pictures.
 */
object ShotNet {
    @Volatile private var installed = false

    fun blockInternet() {
        if (installed) return
        installed = true
        val dead = Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 9))
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> {
                val host = uri?.host.orEmpty()
                return if (host == "127.0.0.1" || host == "localhost") listOf(Proxy.NO_PROXY) else listOf(dead)
            }

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
        })
    }
}

/**
 * Local stand-in for account.anikitty.moe with fixed demo data, so comments,
 * the profile card and the community cards render real UI with real layouts.
 */
class FixtureServer {
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val origin: String get() = "http://127.0.0.1:${server.address.port}"

    init {
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            val body: String? = when {
                path == "/v1/comments" -> comments()
                path == "/v1/me" -> JSONObject().put("user", user()).toString()
                path == "/v1/stats" -> JSONObject()
                    .put("total_users", 1240)
                    .put("active_users_24h", 318)
                    .put("total_installs", 5210)
                    .put("active_installs_24h", 902)
                    .put("total_downloads", 8840)
                    .toString()
                path == "/v1/chat/history" -> chat()
                else -> null
            }
            val bytes = (body ?: """{"error":"not found"}""").toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (body == null) 404 else 200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    fun stop() = server.stop(0)

    private fun ago(minutes: Long): String =
        OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(minutes).toString()

    fun user(): JSONObject = JSONObject()
        .put("id", 7)
        .put("email", "hana@example.com")
        .put("username", "hana")
        .put("avatar_url", DEMO_COVER + "night")
        .put("banner_url", DEMO_BANNER + "harbor")
        .put("bio", "Late-night watcher. Mystery, drama, anything with a good soundtrack.")

    private fun comment(id: Long, user: String, body: String, likes: Long, minutes: Long, spoiler: Boolean = false) =
        JSONObject()
            .put("id", id)
            .put("user_id", 100 + id)
            .put("username", user)
            .put("anilist_id", 910001)
            .put("episode", 4)
            .put("body", body)
            .put("likes", likes)
            .put("liked", id == 2L)
            .put("spoiler", spoiler)
            .put("created_at", ago(minutes))
            .put("avatar_url", DEMO_COVER + listOf("glass", "tide", "garden", "window", "night")[(id % 5).toInt()])

    private fun comments(): String {
        // Oldest first, like the API. "@name" replies thread under that comment.
        val rows = JSONArray()
            .put(comment(1, "ren", "The harbor shots in this episode are unreal. Every frame is a wallpaper.", 42, 190))
            .put(comment(2, "mio", "@ren the rain scene at the end got me. That soundtrack drop.", 18, 150))
            .put(comment(3, "kaito", "Finally some answers about the lighthouse. Episode 5 can't come soon enough.", 27, 95))
            .put(comment(4, "hana", "@kaito I have a theory about the keeper but I'll wait a week.", 9, 60))
            .put(comment(5, "yui", "So that's who was on the boat the whole time…", 14, 25, spoiler = true))
        return JSONObject().put("comments", rows).toString()
    }

    private fun chat(): String {
        val rows = JSONArray()
        listOf(
            Triple("ren", "anyone else rewatching Paper Harbor before ep 5?", 32L),
            Triple("mio", "yes! halfway through again", 28L),
            Triple("kaito", "Night Market finale tonight, see you in the room", 6L),
        ).forEachIndexed { i, (name, text, min) ->
            rows.put(
                JSONObject()
                    .put("id", i + 1)
                    .put("user_id", 200 + i)
                    .put("username", name)
                    .put("body", text)
                    .put("created_at", ago(min)),
            )
        }
        return JSONObject().put("messages", rows).toString()
    }

    companion object {
        const val DEMO_COVER = "android.resource://site.anikitty.app/drawable/demo_cover_"
        const val DEMO_BANNER = "android.resource://site.anikitty.app/drawable/demo_banner_"
    }
}
