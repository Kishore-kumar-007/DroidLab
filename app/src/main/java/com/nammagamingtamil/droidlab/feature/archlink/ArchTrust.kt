package com.nammagamingtamil.droidlab.feature.archlink

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.math.BigInteger
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.util.Date
import java.util.UUID
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509KeyManager
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

private val Context.archPins by preferencesDataStore("archlink_pins")
internal val archIdPattern = Regex("[a-zA-Z0-9_-]{32,38}")

/** A self-signed identity proves key possession during TLS. Trust requires a saved certificate pin. */
internal class ArchTrust(context: Context) {
    private val store = context.applicationContext.archPins
    private val pins by lazy {
        runBlocking(Dispatchers.IO) {
            store.data.first().asMap().mapNotNull { (key, value) ->
                if (archIdPattern.matches(key.name) && value is String) key.name to value else null
            }.toMap().toMutableMap()
        }
    }
    private val local by lazy { loadCredential() }
    val certificate: X509Certificate get() = local.second
    val deviceId: String get() = archCertificateId(certificate)

    suspend fun receiveFiles() = store.data.first()[receiveFilesKey] == "enabled"

    suspend fun setReceiveFiles(enabled: Boolean) {
        store.edit { prefs ->
            if (enabled) prefs[receiveFilesKey] = "enabled" else prefs.remove(receiveFilesKey)
        }
    }

    suspend fun displayName(): String? = store.data.first()[displayNameKey]

    suspend fun setDisplayName(name: String?) {
        store.edit { prefs ->
            if (name == null) prefs.remove(displayNameKey) else prefs[displayNameKey] = name
        }
    }

    suspend fun addPendingReceiveUri(uri: String) {
        store.edit { prefs ->
            val current = prefs[pendingReceiveUrisKey].orEmpty()
            prefs[pendingReceiveUrisKey] = (current + uri).take(32).toSet()
        }
    }

    suspend fun removePendingReceiveUri(uri: String) {
        store.edit { prefs ->
            val current = prefs[pendingReceiveUrisKey].orEmpty()
            val updated = current - uri
            if (updated.isEmpty()) prefs.remove(pendingReceiveUrisKey) else prefs[pendingReceiveUrisKey] = updated
        }
    }

    suspend fun takePendingReceiveUris(): Set<String> {
        var found = emptySet<String>()
        store.edit { prefs ->
            found = prefs[pendingReceiveUrisKey].orEmpty()
            prefs.remove(pendingReceiveUrisKey)
        }
        return found
    }

    @Synchronized
    fun trustedIds(): Set<String> = pins.keys.toSet()

    @Synchronized
    fun isPinnedId(id: String): Boolean = id in pins

    @Synchronized
    fun isPinned(id: String, cert: X509Certificate): Boolean {
        val saved = pins[id] ?: return false
        return MessageDigest.isEqual(saved.toByteArray(Charsets.US_ASCII), fingerprint(cert).toByteArray(Charsets.US_ASCII))
    }

    @Synchronized
    fun pin(id: String, cert: X509Certificate) {
        validateArchCertificate(id, cert)
        val encoded = fingerprint(cert)
        if (id in pins && !isPinned(id, cert)) throw CertificateException("Device certificate changed")
        val key = stringPreferencesKey(id)
        runBlocking(Dispatchers.IO) { store.edit { prefs -> prefs[key] = encoded } }
        pins[id] = encoded
    }

    @Synchronized
    fun remove(id: String) {
        if (id !in pins) return
        val key = stringPreferencesKey(id)
        runBlocking(Dispatchers.IO) { store.edit { prefs -> prefs.remove(key) } }
        pins.remove(id)
    }

    fun tls(remoteId: String): SSLContext {
        val expected = synchronized(this) { pins[remoteId] }
        val verifier = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = check(chain)
            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = check(chain)

            private fun check(chain: Array<out X509Certificate>) {
                if (chain.size != 1) throw CertificateException("Expected a single self-signed device certificate")
                validateArchCertificate(remoteId, chain[0])
                if (expected != null && !MessageDigest.isEqual(
                        expected.toByteArray(Charsets.US_ASCII), fingerprint(chain[0]).toByteArray(Charsets.US_ASCII)
                    )) throw CertificateException("Device certificate changed")
                if (isPinnedId(remoteId) && !isPinned(remoteId, chain[0])) {
                    throw CertificateException("Device certificate changed")
                }
            }
        }
        val keyManager = object : X509KeyManager {
            override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?) =
                aliases(keyType)
            override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?) =
                aliases(keyType)
            override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: Socket?) =
                if (types.orEmpty().any { it == "EC" }) KEY_ALIAS else null
            override fun chooseServerAlias(type: String?, issuers: Array<out java.security.Principal>?, socket: Socket?) =
                if (type == "EC") KEY_ALIAS else null
            override fun getCertificateChain(alias: String?) = if (alias == KEY_ALIAS) arrayOf(certificate) else null
            override fun getPrivateKey(alias: String?) = if (alias == KEY_ALIAS) local.first else null
            private fun aliases(type: String?) = if (type == "EC") arrayOf(KEY_ALIAS) else null
        }
        return SSLContext.getInstance("TLS").apply {
            init(arrayOf<KeyManager>(keyManager), arrayOf<TrustManager>(verifier), null)
        }
    }

    private fun loadCredential(): Pair<PrivateKey, X509Certificate> = try {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val deviceId = UUID.randomUUID().toString().replace("-", "")
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            val manager = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            manager.initialize(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                    .setCertificateSubject(X500Principal("CN=$deviceId"))
                    .setCertificateSerialNumber(BigInteger.ONE)
                    .setCertificateNotBefore(Date(now - day))
                    .setCertificateNotAfter(Date(now + 3650 * day))
                    .build()
            )
            manager.generateKeyPair()
        }
        val key = keyStore.getKey(KEY_ALIAS, null) as? PrivateKey ?: throw IOException("ArchLink identity unavailable")
        val cert = keyStore.getCertificate(KEY_ALIAS) as? X509Certificate ?: throw IOException("ArchLink identity unavailable")
        validateArchCertificate(archCertificateId(cert), cert)
        key to cert
    } catch (e: java.security.GeneralSecurityException) {
        throw IOException("ArchLink identity unavailable", e)
    }

    private fun fingerprint(cert: X509Certificate): String =
        Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(cert.encoded), Base64.NO_WRAP)

    private companion object {
        val receiveFilesKey = stringPreferencesKey("receive_files")
        val displayNameKey = stringPreferencesKey("display_name")
        val pendingReceiveUrisKey = stringSetPreferencesKey("pending_receive_uris")
        const val KEY_ALIAS = "droidlab_archlink_identity_v2"
    }
}

internal fun archCertificateId(cert: X509Certificate): String {
    val subject = cert.subjectX500Principal.getName(X500Principal.RFC2253)
    val attributes = mutableListOf<String>()
    var start = 0
    var escaped = false
    subject.forEachIndexed { i, c ->
        when {
            escaped -> escaped = false
            c == '\\' -> escaped = true
            c == ',' || c == '+' -> {
                attributes += subject.substring(start, i)
                start = i + 1
            }
        }
    }
    attributes += subject.substring(start)
    return attributes.filter { it.startsWith("CN=") }.singleOrNull()?.removePrefix("CN=")
        ?.takeIf(archIdPattern::matches) ?: throw CertificateException("Missing unique device certificate identity")
}

internal fun validateArchCertificate(id: String, cert: X509Certificate) {
    if (!archIdPattern.matches(id) || archCertificateId(cert) != id ||
        cert.issuerX500Principal != cert.subjectX500Principal) throw CertificateException("Device certificate identity mismatch")
    val supportedKey = when (val key = cert.publicKey) {
        is ECPublicKey -> key.params.order.bitLength() >= 256
        is RSAPublicKey -> key.modulus.bitLength() >= 2048
        else -> false
    }
    if (!supportedKey || cert.sigAlgOID !in setOf("1.2.840.10045.4.3.2", "1.2.840.10045.4.3.3", "1.2.840.10045.4.3.4",
            "1.2.840.113549.1.1.11", "1.2.840.113549.1.1.12", "1.2.840.113549.1.1.13")
    ) throw CertificateException("Unsupported device certificate algorithm")
    cert.checkValidity()
    try {
        cert.verify(cert.publicKey)
    } catch (e: java.security.GeneralSecurityException) {
        throw CertificateException("Invalid self-signed device certificate", e)
    }
}
