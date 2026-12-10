// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.net.await
import site.anikitty.app.data.servers.ProviderHttp
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * One chapter saved on the device, ready to read with no connection.
 *
 * [pages] point at files under the app's own files directory, so the reader
 * hands them to the image loader exactly like a remote page.
 */
data class MangaDownload(
    val sourceId: String,
    val mangaId: String,
    val chapterId: String,
    val readerSource: String,
    val chapterNumber: Double,
    val pages: List<MangaPage>,
    val previousChapterId: String? = null,
    val nextChapterId: String? = null,
    val previousReaderSource: String? = null,
    val nextReaderSource: String? = null,
    val savedAtMs: Long = 0L,
) {
    val key: String get() = MangaDownloadStore.key(sourceId, readerSource, chapterId)

    /** The saved chapter as the reader wants it. */
    fun toPages(chapter: MangaChapter): MangaChapterPages = MangaChapterPages(
        chapter = chapter,
        mangaId = mangaId,
        pages = pages,
        previousChapterId = previousChapterId,
        nextChapterId = nextChapterId,
        previousReaderSource = previousReaderSource,
        nextReaderSource = nextReaderSource,
    )
}

/**
 * Chapter downloads for manga.
 *
 * The anime download machinery is keyed on `(anilistId, episode)` and saves a
 * video stream, so it cannot carry a chapter of page images. Manga therefore
 * keeps its own store: the page images land in the app's files directory, one
 * folder per chapter, and a small `index.json` beside them remembers what the
 * chapter was — enough to rebuild the page list, and the prev / next links, with
 * no network at all.
 *
 * Everything is written to a `.part` first and renamed once the whole chapter
 * is on disk, so a half finished save can never be mistaken for a readable one.
 */
class MangaDownloadStore(
    context: Context,
    private val http: OkHttpClient = defaultClient(),
) {
    private val root = File(context.applicationContext.filesDir, "manga-chapters")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _saved = MutableStateFlow<Map<String, MangaDownload>>(emptyMap())

    /** Every chapter on disk, by [key]. */
    val saved: StateFlow<Map<String, MangaDownload>> = _saved.asStateFlow()

    private val _saving = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Chapters being written right now, by [key], with how far along they are. */
    val saving: StateFlow<Map<String, Int>> = _saving.asStateFlow()

    init {
        scope.launch { reload() }
    }

    /** The store key for [chapter]: source, reader source and chapter id. */
    fun keyOf(chapter: MangaChapter): String =
        key(chapter.sourceId, chapter.readerSource, chapter.id)

    fun isSaved(chapter: MangaChapter): Boolean = keyOf(chapter) in _saved.value

    /**
     * The saved pages for [chapter], or null when it is not on the device.
     *
     * A chapter whose files went missing (a cleared cache, a removed SD card)
     * reads as not saved, so the reader falls back to the network instead of
     * opening a blank chapter.
     */
    fun savedPages(chapter: MangaChapter): MangaChapterPages? {
        val row = _saved.value[keyOf(chapter)] ?: return null
        if (row.pages.isEmpty()) return null
        if (row.pages.any { !localFile(it.url).isFile }) return null
        return row.toPages(chapter)
    }

    /**
     * Saves every page of [chapter] from [source].
     *
     * A chapter already being saved is left alone: the second tap must not
     * restart the first one half way through.
     */
    suspend fun download(source: MangaSource, chapter: MangaChapter): Result<MangaDownload> {
        val key = keyOf(chapter)
        if (key in _saving.value) return Result.failure(IllegalStateException("Already saving"))
        return withContext(Dispatchers.IO) {
            _saving.value = _saving.value + (key to 0)
            try {
                val loaded = source.pages(chapter)
                if (loaded.pages.isEmpty()) error("This chapter has no pages.")
                val dir = dirFor(key)
                dir.deleteRecursively()
                dir.mkdirs()
                val pages = ArrayList<MangaPage>(loaded.pages.size)
                loaded.pages.forEachIndexed { position, page ->
                    val file = File(dir, pageFileName(position, page.url))
                    fetch(page, file)
                    pages += page.copy(
                        url = file.toURI().toString(),
                        referer = null,
                        // The file on disk is the full page; a saved chapter
                        // has no smaller copy to fetch, so the data saver must
                        // never send the reader back to the network for one.
                        smallUrl = null,
                    )
                    val percent = ((position + 1) * 100) / loaded.pages.size
                    _saving.value = _saving.value + (key to percent)
                }
                val row = MangaDownload(
                    sourceId = chapter.sourceId,
                    mangaId = loaded.mangaId,
                    chapterId = chapter.id,
                    readerSource = chapter.readerSource,
                    chapterNumber = chapter.number,
                    pages = pages,
                    previousChapterId = loaded.previousChapterId,
                    nextChapterId = loaded.nextChapterId,
                    previousReaderSource = loaded.previousReaderSource,
                    nextReaderSource = loaded.nextReaderSource,
                    savedAtMs = System.currentTimeMillis(),
                )
                writeIndex(dir, row)
                _saved.value = _saved.value + (key to row)
                Result.success(row)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Result.failure(error)
            } finally {
                _saving.value = _saving.value - key
            }
        }
    }

    /** Drops a saved chapter and the bytes it holds. */
    suspend fun remove(chapter: MangaChapter) {
        val key = keyOf(chapter)
        withContext(Dispatchers.IO) {
            dirFor(key).deleteRecursively()
            _saved.value = _saved.value - key
        }
    }

    private suspend fun reload() {
        val rows = LinkedHashMap<String, MangaDownload>()
        root.listFiles().orEmpty().forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val row = readIndex(dir) ?: return@forEach
            rows[row.key] = row
        }
        _saved.value = rows
    }

    private suspend fun fetch(page: MangaPage, dest: File) {
        val request = Request.Builder()
            .url(page.url)
            .header("User-Agent", USER_AGENT)
            .apply { page.referer?.takeIf { it.isNotBlank() }?.let { header("Referer", it) } }
            .get()
            .build()
        http.newCall(request).await().use { response ->
            if (!response.isSuccessful) error("The source refused page ${page.index + 1}.")
            val body = response.body ?: error("Page ${page.index + 1} came back empty.")
            val part = File(dest.path + ".part")
            body.byteStream().use { input ->
                part.outputStream().use { output -> input.copyTo(output) }
            }
            if (!part.renameTo(dest)) {
                part.copyTo(dest, overwrite = true)
                part.delete()
            }
        }
    }

    private fun writeIndex(dir: File, row: MangaDownload) {
        val pages = JSONArray()
        row.pages.forEach { page ->
            pages.put(
                JSONObject()
                    .put("index", page.index)
                    .put("path", localFile(page.url).absolutePath)
                    .put("width", page.width)
                    .put("height", page.height),
            )
        }
        val json = JSONObject()
            .put("sourceId", row.sourceId)
            .put("mangaId", row.mangaId)
            .put("chapterId", row.chapterId)
            .put("readerSource", row.readerSource)
            .put("chapterNumber", row.chapterNumber)
            .put("previousChapterId", row.previousChapterId ?: JSONObject.NULL)
            .put("nextChapterId", row.nextChapterId ?: JSONObject.NULL)
            .put("previousReaderSource", row.previousReaderSource ?: JSONObject.NULL)
            .put("nextReaderSource", row.nextReaderSource ?: JSONObject.NULL)
            .put("savedAtMs", row.savedAtMs)
            .put("pages", pages)
        val index = File(dir, INDEX)
        val part = File(dir, "$INDEX.part")
        part.writeText(json.toString())
        if (!part.renameTo(index)) {
            part.copyTo(index, overwrite = true)
            part.delete()
        }
    }

    private fun readIndex(dir: File): MangaDownload? = runCatching {
        val json = JSONObject(File(dir, INDEX).readText())
        val sourceId = json.optString("sourceId")
        val chapterId = json.optString("chapterId")
        if (sourceId.isBlank() || chapterId.isBlank()) return@runCatching null
        val rows = json.optJSONArray("pages") ?: return@runCatching null
        val pages = ArrayList<MangaPage>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val path = row.optString("path")
            if (path.isBlank()) continue
            pages += MangaPage(
                index = row.optInt("index", i),
                url = File(path).toURI().toString(),
                width = row.optInt("width", 0),
                height = row.optInt("height", 0),
            )
        }
        MangaDownload(
            sourceId = sourceId,
            mangaId = json.optString("mangaId"),
            chapterId = chapterId,
            readerSource = json.optString("readerSource"),
            chapterNumber = json.optDouble("chapterNumber", 0.0),
            pages = pages,
            previousChapterId = json.optStringOrNull("previousChapterId"),
            nextChapterId = json.optStringOrNull("nextChapterId"),
            previousReaderSource = json.optStringOrNull("previousReaderSource"),
            nextReaderSource = json.optStringOrNull("nextReaderSource"),
            savedAtMs = json.optLong("savedAtMs", 0L),
        )
    }.getOrNull()

    private fun JSONObject.optStringOrNull(key: String): String? =
        optString(key).takeIf { it.isNotBlank() && it != "null" }

    /** `/data/…/page-0001.jpg` for a `file://` url the reader was handed. */
    private fun localFile(url: String): File = File(java.net.URI(url))

    private fun dirFor(key: String): File {
        val leaf = key.replace(UNSAFE, "_").take(48)
        return File(root, "$leaf-${key.hashCode().toUInt().toString(16)}")
    }

    private fun pageFileName(index: Int, url: String): String {
        val leaf = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val ext = leaf.substringAfterLast('.', "").lowercase()
        val safe = if (ext.length in 1..4 && ext.all { it.isLetterOrDigit() }) ext else "jpg"
        return String.format(Locale.US, "page-%04d.%s", index, safe)
    }

    companion object {
        private const val INDEX = "index.json"
        private val UNSAFE = Regex("[^A-Za-z0-9._-]")

        /** Image hosts answer 403 to a request that does not look like a browser. */
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun key(sourceId: String, readerSource: String, chapterId: String): String =
            "$sourceId\u0001$readerSource\u0001$chapterId"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .build()
    }
}
