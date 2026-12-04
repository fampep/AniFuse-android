// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.screenshots

import org.json.JSONArray
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import java.io.BufferedInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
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
 * ping, TMDB, extension hosts and the account API out of the pictures.
 * Exceptions: AniList's public GraphQL + image CDN (real titles and artwork go
 * through the app's own client and Coil pipeline) and Maven Central, which
 * Robolectric itself uses to fetch its android-all runtime jar.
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
                val allowed = host == "127.0.0.1" || host == "localhost" || host == "repo1.maven.org" ||
                    host == "anilist.co" || host.endsWith(".anilist.co")
                return if (allowed) listOf(Proxy.NO_PROXY) else listOf(dead)
            }

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
        })
    }
}

/**
 * Local stand-in for account.anikitty.moe with fixed demo data, so comments,
 * the profile card and the community cards render real UI with real layouts.
 */
class ShotTitle(val id: Int, val title: String, val cover: String, val banner: String?)

/** Real AniList titles and art (fetched at render time) that the account fixtures point at. */
class ShotData(val hero: ShotTitle, val others: List<ShotTitle>) {
    val avatar: String get() = others.first().cover
    val banner: String get() = hero.banner ?: hero.cover
    fun cover(i: Int): String = others[i % others.size].cover
    fun other(i: Int): ShotTitle = others[i % others.size]
}

class FixtureServer(private val data: ShotData) {
    // A tiny HTTP/1.1 server on a plain socket: com.sun.net.httpserver is not
    // on the Android unit-test compile classpath.
    private val server = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
    val origin: String get() = "http://127.0.0.1:${server.localPort}"

    init {
        Thread({
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: IOException) { break }
                Thread({ serve(socket) }, "fixture-conn").apply { isDaemon = true }.start()
            }
        }, "fixture-server").apply { isDaemon = true }.start()
    }

    private fun serve(socket: Socket) = socket.use { s ->
        try {
            val input = BufferedInputStream(s.getInputStream())
            fun line(): String {
                val sb = StringBuilder()
                while (true) {
                    val c = input.read()
                    if (c < 0 || c == '\n'.code) break
                    if (c != '\r'.code) sb.append(c.toChar())
                }
                return sb.toString()
            }
            val request = line()
            var length = 0
            while (true) {
                val h = line()
                if (h.isEmpty()) break
                if (h.startsWith("content-length:", ignoreCase = true)) length = h.substringAfter(':').trim().toIntOrNull() ?: 0
            }
            repeat(length) { input.read() }
            val path = request.split(' ').getOrNull(1).orEmpty().substringBefore('?')
            val body = route(path)
            val bytes = (body ?: """{"error":"not found"}""").toByteArray()
            val status = if (body == null) "404 Not Found" else "200 OK"
            val out = s.getOutputStream()
            out.write(
                ("HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(),
            )
            out.write(bytes)
            out.flush()
        } catch (_: IOException) {
        }
    }

    private fun route(path: String): String? = when {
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
        path == "/v1/rooms" -> rooms()
        path == "/v1/users/hana" -> publicProfile()
        path == "/v1/users/hana/activity" -> activity()
        else -> null
    }

    fun stop() = server.close()

    private fun ago(minutes: Long): String =
        OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(minutes).toString()

    fun user(): JSONObject = JSONObject()
        .put("id", 7)
        .put("email", "")
        .put("username", "hana")
        .put("avatar_url", data.avatar)
        .put("banner_url", data.banner)
        .put("bio", "Late-night watcher. Mystery, drama, anything with a good soundtrack.")

    private fun comment(
        id: Long,
        user: String,
        body: String,
        likes: Long,
        minutes: Long,
        spoiler: Boolean = false,
        parent: Long? = null,
        replies: Long = 0,
    ) =
        JSONObject()
            .put("id", id)
            .put("user_id", 100 + id)
            .put("username", user)
            .put("anilist_id", data.hero.id)
            .put("episode", 4)
            .put("body", body)
            .put("likes", likes)
            .put("liked", id == 2L)
            .put("spoiler", spoiler)
            .put("created_at", ago(minutes))
            .put("avatar_url", data.cover(id.toInt()))
            .put("parent_id", parent ?: JSONObject.NULL)
            .put("reply_count", replies)

    private fun comments(): String {
        // Oldest first, like the API. "@name" replies thread under that comment.
        val rows = JSONArray()
            .put(comment(1, "ren", "The opening scene alone is worth the rewatch. Every frame is a wallpaper.", 42, 190, replies = 1))
            .put(comment(2, "mio", "@ren the music in the last minute got me.", 18, 150, parent = 1))
            .put(comment(3, "kaito", "Finally some answers about the old mage. Episode 5 can't come soon enough.", 27, 95, replies = 1))
            .put(comment(4, "hana", "@kaito I have a theory about her master but I'll wait a week.", 9, 60, parent = 3))
            .put(comment(5, "yui", "So that's who was in the photo the whole time…", 14, 25, spoiler = true))
        return JSONObject().put("comments", rows).toString()
    }

    private fun chat(): String {
        val rows = JSONArray()
        listOf(
            Triple("ren", "anyone else rewatching before ep 5?", 32L),
            Triple("mio", "yes! halfway through again", 28L),
            Triple("kaito", "new episode tonight, see you in the room", 6L),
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

    private fun room(
        id: String,
        name: String,
        cover: String,
        author: String,
        body: String,
        minutes: Long,
        members: Long,
        unread: Long?,
        online: Int,
        anilistId: Long? = null,
    ) = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("kind", if (anilistId == null) "global" else "anime")
        .put("anilist_id", anilistId ?: JSONObject.NULL)
        .put("cover_url", cover)
        .put(
            "last_message",
            JSONObject().put("id", 1000 + minutes).put("username", author).put("body", body).put("created_at", ago(minutes)),
        )
        .put("message_count", members * 7)
        .put("member_count", members)
        .put("joined", true)
        .put("unread", unread ?: JSONObject.NULL)
        .put("online", online)

    private fun rooms(): String {
        val arr = JSONArray()
            .put(room("global", "AniFuse Community", "", "kaito", "new episode tonight, see you in the room", 6, 1240, 3, 128))
        val msgs = listOf("anyone else rewatching before ep 5?", "that last shot though…", "new key visual just dropped", "opening is so good")
        val who = listOf("ren", "mio", "yui", "kaito")
        for (i in 0 until 3) {
            val t = data.other(i)
            arr.put(
                room(
                    "anime-${t.id}", t.title, t.cover, who[i], msgs[i], listOf(32L, 900L, 4000L)[i],
                    listOf(214L, 88L, 41L)[i], if (i == 1) null else listOf(12L, 0L, 1L)[i], listOf(46, 9, 4)[i], t.id.toLong(),
                ),
            )
        }
        return JSONObject().put("rooms", arr).toString()
    }

    private fun publicProfile(): String = JSONObject().put(
        "user",
        JSONObject()
            .put("id", 7)
            .put("username", "hana")
            .put("avatar_url", data.avatar)
            .put("banner_url", data.banner)
            .put("bio", "Late-night watcher. Mystery, drama, anything with a good soundtrack.")
            .put(
                "top_genres",
                JSONArray()
                    .put(JSONObject().put("name", "Mystery").put("count", 34))
                    .put(JSONObject().put("name", "Drama").put("count", 29))
                    .put(JSONObject().put("name", "Fantasy").put("count", 21))
                    .put(JSONObject().put("name", "Action").put("count", 17))
                    .put(JSONObject().put("name", "Slice of Life").put("count", 11)),
            )
            .put("activity_public", true)
            .put("comment_count", 48)
            .put("forum_post_count", 6)
            .put("room_message_count", 312)
            .put("likes_received", 205),
    ).toString()

    private fun activity(): String {
        fun row(type: String, id: Long, minutes: Long, body: String, title: String?, episode: Int?, roomId: String? = null, roomName: String? = null) =
            JSONObject()
                .put("type", type)
                .put("id", id)
                .put("created_at", ago(minutes))
                .put("body", body)
                .put("spoiler", false)
                .put("anilist_id", if (title == null) JSONObject.NULL else data.hero.id)
                .put("episode", episode ?: JSONObject.NULL)
                .put("room_id", roomId ?: JSONObject.NULL)
                .put("room_name", roomName ?: JSONObject.NULL)
                .put("title", title ?: JSONObject.NULL)
        return JSONObject().put(
            "activity",
            JSONArray()
                .put(row("comment", 4, 60, "@kaito I have a theory about her master but I'll wait a week.", data.hero.title, 4))
                .put(row("room_message", 91, 140, "halfway through the rewatch, no spoilers please", null, null, "anime-${data.hero.id}", data.hero.title))
                .put(row("forum_post", 12, 1500, "Best soundtrack of the season? My list inside", null, null)),
        ).toString()
    }

}
