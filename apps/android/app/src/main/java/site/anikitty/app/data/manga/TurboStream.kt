// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import org.json.JSONArray
import org.json.JSONObject

/**
 * Decoder for the payload React Router serves on its `.data` routes.
 *
 * MangaDot renders the reader on the server and hands the page list to the
 * browser as a flattened graph instead of JSON: one array where every object
 * and array is a list of *indices* into that same array.
 *
 * ```
 * [{"_1":2}, "root", {"_5":6}, "data", {"_7":8}, "og", {...}]
 *  ^ object      ^ key at 1  ^ value at 6
 * ```
 *
 * A key written as `"_12"` means "the key is the string at index 12"; the value
 * beside it is an index too. Negative indices are the encoder's markers for
 * values that are not there (`undefined`), so they decode to `null`.
 *
 * The payload can be several newline separated chunks. The reader data always
 * arrives in the first one, so later chunks are ignored rather than guessed at.
 */
internal class TurboStream(payload: String) {

    private val flat: JSONArray = JSONArray(
        payload.lineSequence().firstOrNull { it.isNotBlank() } ?: "[]",
    )

    private val resolved = HashMap<Int, Any?>()
    private val visiting = HashSet<Int>()

    /** The whole payload: a map of route id to that route's data. */
    fun root(): Any? = decode(0)

    fun decode(index: Int): Any? {
        if (index < 0) return null
        if (resolved.containsKey(index)) return resolved[index]
        // A cycle would otherwise recurse until the stack gives out.
        if (!visiting.add(index)) return null
        val decoded = when (val raw = flat.opt(index)) {
            is JSONObject -> decodeObject(raw)
            is JSONArray -> decodeArray(raw)
            JSONObject.NULL -> null
            else -> raw
        }
        visiting.remove(index)
        resolved[index] = decoded
        return decoded
    }

    private fun decodeObject(obj: JSONObject): Map<String, Any?> {
        val keys = ArrayList<String>(obj.length())
        val iterator = obj.keys()
        while (iterator.hasNext()) keys += iterator.next()
        // Every object in this format is a reference map. A literal object is
        // still possible, so keys that are not "_<index>" keep their own name.
        val references = keys.isNotEmpty() && keys.all { it.isIndexKey() }
        val out = LinkedHashMap<String, Any?>(keys.size)
        for (key in keys) {
            val name = if (references) {
                val keyIndex = key.drop(1).toIntOrNull()
                (keyIndex?.let { flat.opt(it) } as? String) ?: key
            } else {
                key
            }
            val raw = obj.opt(key)
            out[name] = if (references) decodeReference(raw) else decodeInline(raw)
        }
        return out
    }

    private fun decodeArray(arr: JSONArray): List<Any?> {
        val out = ArrayList<Any?>(arr.length())
        for (i in 0 until arr.length()) out += decodeReference(arr.opt(i))
        return out
    }

    /** A number inside a container points at another entry in the flat table. */
    private fun decodeReference(raw: Any?): Any? = when (raw) {
        is Int -> decode(raw)
        is Long -> decode(raw.toInt())
        is JSONObject -> decodeObject(raw)
        is JSONArray -> decodeArray(raw)
        JSONObject.NULL -> null
        else -> raw
    }

    private fun decodeInline(raw: Any?): Any? = when (raw) {
        is JSONObject -> decodeObject(raw)
        is JSONArray -> decodeArray(raw)
        JSONObject.NULL -> null
        else -> raw
    }

    private fun String.isIndexKey(): Boolean =
        length > 1 && this[0] == '_' && drop(1).all { it.isDigit() }
}

/**
 * First map anywhere under [root] that has [key].
 *
 * Route ids change with every deploy, so the reader looks for the payload by
 * shape ("the map that carries `images`") instead of by path.
 */
internal fun Any?.findMapWith(key: String, maxDepth: Int = 12): Map<String, Any?>? {
    if (this == null) return null
    val seen = HashSet<Int>()
    var level: List<Any?> = listOf(this)
    var depth = 0
    while (level.isNotEmpty() && depth <= maxDepth) {
        val next = ArrayList<Any?>()
        for (node in level) {
            when (node) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    val map = node as Map<String, Any?>
                    if (map.containsKey(key)) return map
                    for (value in map.values) {
                        if (value is Map<*, *> || value is List<*>) {
                            if (seen.add(System.identityHashCode(value))) next += value
                        }
                    }
                }
                is List<*> -> for (value in node) {
                    if (value is Map<*, *> || value is List<*>) {
                        if (seen.add(System.identityHashCode(value))) next += value
                    }
                }
            }
        }
        level = next
        depth++
    }
    return null
}
