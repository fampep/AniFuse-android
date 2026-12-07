// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * mkissa.to locks episode queries behind the site's aa-crypto lane.
 *
 * A boot token is two HMAC-SHA256 steps over a mask derived from the site
 * build. The bootstrap reply's partB is XOR'd with that mask to make the
 * AES-256-GCM key. The episode query is then sealed, and the reply is sealed
 * the same way.
 *
 * The numbers and fragments here were read out of the site's own bundle, not
 * guessed: the mask is `frag ^ buildId ^ ((i*178+186)&255) ^ ((piece*102+g*196)&255)`,
 * the boot message is `lane/group/epoch/buildId/host`, and the epoch is a
 * ten-year bucket (`floor(now / 315360000000)`), not a week. A token built this
 * way is accepted by the live endpoint. A new mask still needs a code change;
 * the build id and epoch are read at runtime.
 */
internal object MkissaCrypto {
    const val BUILD_ID = "194"
    const val LANE = "k7"
    /** The site's epoch is a ten-year bucket, measured from the Unix epoch. */
    const val EPOCH_MS = 315_360_000_000L
    const val QUERY_BUCKET_MS = 300_000L
    /** 1-day grace window: a freshly turned epoch still accepts the one before it. */
    const val EPOCH_GRACE_MS = 86_400_000L
    /** `episode(showId, translationType, episodeString)` as the site persists it. */
    const val EPISODE_HASH = "670bbf38d0868f446e2346c1e956ca2c40c416e733ca248fd54e04f1c8b99145"

    private const val BOOT_PREFIX = "5QBMvTG:"
    private const val SALT_MUL = 178
    private const val SALT_ADD = 186
    private const val FRAG_MUL = 102
    private const val FRAG_ADD = 196
    private val MASKS = arrayOf(
        "NKe0NQ0FK68=",
        "3Lk7k/fAQC8=",
        "444mAPtxkZ0=",
        "FQ4enDwLmf8=",
    )

    /**
     * Boot-token epochs to try, newest first.
     *
     * The bucket the site is in always opens. For the first day of a bucket the
     * one before it still does, which covers a site that rotated late and a
     * phone whose clock runs behind.
     */
    fun epochCandidates(nowMs: Long): List<Long> {
        val epoch = nowMs / EPOCH_MS
        if (epoch < 0) return emptyList()
        val inGrace = nowMs % EPOCH_MS < EPOCH_GRACE_MS
        return if (inGrace && epoch > 0) listOf(epoch, epoch - 1) else listOf(epoch)
    }

    fun queryTimestamp(nowMs: Long): Long = nowMs / QUERY_BUCKET_MS * QUERY_BUCKET_MS

    fun maskKey(buildId: String = BUILD_ID): ByteArray {
        val id = buildId.toByteArray(Charsets.UTF_8)
        require(id.isNotEmpty())
        val out = ByteArray(32)
        for (i in 0 until 32) {
            val piece = i / 8
            val slot = i % 8
            val frag = Base64.getDecoder().decode(MASKS[piece])
            val idStream = id[i % id.size].toInt() xor ((i * SALT_MUL + SALT_ADD) and 0xFF)
            val fragSalt = (piece * FRAG_MUL + slot * FRAG_ADD) and 0xFF
            out[i] = (frag[slot].toInt() xor idStream xor fragSalt).toByte()
        }
        return out
    }

    fun bootToken(
        epoch: Long,
        host: String,
        group: String,
        lane: String = LANE,
        buildId: String = BUILD_ID,
    ): String {
        val first = hmac(maskKey(buildId), (BOOT_PREFIX + buildId).toByteArray(Charsets.UTF_8))
        // The site signs lane/group/epoch/buildId/host, in that order.
        val message = listOf(lane, group, epoch.toString(), buildId, host).joinToString("/")
        return hmac(first, message.toByteArray(Charsets.UTF_8)).toHex()
    }

    fun aesKey(partB: String, buildId: String = BUILD_ID): ByteArray {
        val raw = Base64.getDecoder().decode(partB)
        require(raw.size >= 32) { "mkissa could not open this episode." }
        val mask = maskKey(buildId)
        return ByteArray(32) { i -> (raw[i].toInt() xor mask[i % mask.size].toInt()).toByte() }
    }

    fun seal(
        key: ByteArray,
        queryHash: String,
        epoch: Long,
        timestampMs: Long,
        lane: String = LANE,
        buildId: String = BUILD_ID,
    ): String {
        val payload = payload(queryHash, epoch, timestampMs, lane, buildId)
        val iv = sha256("$epoch:$buildId:$queryHash:$timestampMs:$lane").copyOf(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val body = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        val wire = ByteArray(1 + iv.size + body.size)
        wire[0] = 1
        iv.copyInto(wire, destinationOffset = 1)
        body.copyInto(wire, destinationOffset = 13)
        return Base64.getEncoder().encodeToString(wire)
    }

    fun open(key: ByteArray, packed: String): String {
        val blob = Base64.getDecoder().decode(packed)
        require(blob.size > 13 + 16 && blob[0] == 1.toByte()) { "mkissa could not open this episode." }
        val iv = blob.copyOfRange(1, 13)
        val body = blob.copyOfRange(13, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(body).toString(Charsets.UTF_8)
    }

    fun sha256Hex(text: String): String = sha256(text).toHex()

    /**
     * mkissa hides allanime-internal source URLs behind a `--`/`#-`/`##`/`-#`/`#`
     * prefix plus hex whose bytes are XOR'd with one of five baked keys.
     * A value that does not carry a prefix is already the URL.
     */
    fun decodeSource(raw: String): String {
        val match = SOURCE_RE.find(raw.trim()) ?: return raw
        val hex = match.groupValues[2].let { if (it.length % 2 == 0) it else it.dropLast(1) }
        if (hex.isEmpty()) return raw
        val mask = SOURCE_XOR_MASKS[when (match.groupValues[1]) {
            "--" -> 3
            "#-" -> 2
            "##" -> 1
            "-#" -> 4
            else -> 0
        }]
        val bytes = ByteArray(hex.length / 2) { i ->
            (hex.substring(i * 2, i * 2 + 2).toInt(16) xor mask).toByte()
        }
        return bytes.toString(Charsets.UTF_8)
    }

    fun payload(
        queryHash: String,
        epoch: Long,
        timestampMs: Long,
        lane: String,
        buildId: String,
    ): String = """{"v":1,"ts":$timestampMs,"epoch":$epoch,"buildId":"$buildId","qh":"$queryHash","k":"$lane"}"""

    private fun sha256(text: String): ByteArray =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))

    private fun hmac(key: ByteArray, message: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(message)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private val SOURCE_RE = Regex("""^(--|#-|##|-#|#)([0-9a-f]+)$""", RegexOption.IGNORE_CASE)
    private val SOURCE_XOR_MASKS = arrayOf(
        "allanimenews",
        "1234567890123456789",
        "1234567890123456789012345",
        "s5feqxw21",
        "feqx1",
    ).map { key -> key.fold(0) { acc, c -> acc xor c.code } }
}
