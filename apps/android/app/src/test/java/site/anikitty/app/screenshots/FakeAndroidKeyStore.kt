// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.screenshots

import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

/**
 * The JVM has no "AndroidKeyStore", so EncryptedSharedPreferences (AccountStore,
 * AniListAuthStore, SessionStore) cannot open under Robolectric. This in-memory
 * stand-in holds AES keys for the screenshot renders only. It never ships.
 */
object FakeAndroidKeyStore {
    val keys = ConcurrentHashMap<String, Key>()

    fun install() {
        if (Security.getProvider(NAME) != null) return
        Security.addProvider(FakeKeyStoreProvider())
    }

    const val NAME = "AndroidKeyStore"
}

@Suppress("DEPRECATION")
class FakeKeyStoreProvider : Provider(FakeAndroidKeyStore.NAME, 1.0, "In-memory AndroidKeyStore for JVM screenshot tests") {
    init {
        put("KeyStore.AndroidKeyStore", FakeKeyStoreSpi::class.java.name)
        put("KeyGenerator.AES", FakeAesKeyGeneratorSpi::class.java.name)
    }
}

class FakeKeyStoreSpi : KeyStoreSpi() {
    private val keys get() = FakeAndroidKeyStore.keys
    override fun engineGetKey(alias: String, password: CharArray?): Key? = keys[alias]
    override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
    override fun engineGetCertificate(alias: String): Certificate? = null
    override fun engineGetCreationDate(alias: String): Date = Date(0)
    override fun engineSetKeyEntry(alias: String, key: Key, password: CharArray?, chain: Array<out Certificate>?) {
        keys[alias] = key
    }
    override fun engineSetKeyEntry(alias: String, key: ByteArray, chain: Array<out Certificate>?) =
        throw UnsupportedOperationException()
    override fun engineSetCertificateEntry(alias: String, cert: Certificate) =
        throw UnsupportedOperationException()
    override fun engineDeleteEntry(alias: String) {
        keys.remove(alias)
    }
    override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys.toList())
    override fun engineContainsAlias(alias: String): Boolean = keys.containsKey(alias)
    override fun engineSize(): Int = keys.size
    override fun engineIsKeyEntry(alias: String): Boolean = keys.containsKey(alias)
    override fun engineIsCertificateEntry(alias: String): Boolean = false
    override fun engineGetCertificateAlias(cert: Certificate): String? = null
    override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
    override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    override fun engineLoad(param: KeyStore.LoadStoreParameter?) = Unit
    override fun engineGetEntry(alias: String, protParam: KeyStore.ProtectionParameter?): KeyStore.Entry? {
        val key = keys[alias] as? SecretKey ?: return null
        return KeyStore.SecretKeyEntry(key)
    }
}

class FakeAesKeyGeneratorSpi : KeyGeneratorSpi() {
    private val delegate: KeyGenerator = KeyGenerator.getInstance("AES", "SunJCE")
    private var alias: String? = null

    override fun engineInit(random: SecureRandom?) {
        delegate.init(256)
    }

    override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
        // Reflection, not a cast: the runner may load this class outside the
        // Robolectric sandbox, where android.* is a different class instance.
        alias = runCatching {
            params?.javaClass?.getMethod("getKeystoreAlias")?.invoke(params) as? String
        }.getOrNull()
        val size = runCatching {
            params?.javaClass?.getMethod("getKeySize")?.invoke(params) as? Int
        }.getOrNull()?.takeIf { it > 0 } ?: 256
        delegate.init(size)
    }

    override fun engineInit(keysize: Int, random: SecureRandom?) {
        delegate.init(keysize)
    }

    override fun engineGenerateKey(): SecretKey {
        val key = delegate.generateKey()
        alias?.let { FakeAndroidKeyStore.keys[it] = key }
        return key
    }
}
