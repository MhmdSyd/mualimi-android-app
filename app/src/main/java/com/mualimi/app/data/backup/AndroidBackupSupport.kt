package com.mualimi.app.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.mualimi.app.data.backup.core.HttpRequest
import com.mualimi.app.data.backup.core.HttpResponse
import com.mualimi.app.data.backup.core.HttpTransport
import com.mualimi.app.data.backup.core.RecoveryCode
import com.mualimi.app.data.backup.core.SyncState
import com.mualimi.app.data.backup.core.SyncStateStore
import com.mualimi.app.data.backup.core.sha256Hex
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface BackupKeyStore {
    fun getOrCreate(teacherId: String): ByteArray
    fun put(teacherId: String, key: ByteArray)
}

/** The backup key is stored only wrapped by a non-exportable Android Keystore key. */
@Singleton
class AndroidBackupKeyStore @Inject constructor(
    @ApplicationContext context: Context,
) : BackupKeyStore {
    private val prefs = context.getSharedPreferences("backup_keys", Context.MODE_PRIVATE)
    private val alias = "mualimi_backup_wrapper"

    private fun wrapper(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    @Synchronized
    override fun getOrCreate(teacherId: String): ByteArray {
        val stored = prefs.getString(sha256Hex(teacherId), null)
            ?: return RecoveryCode.newKey().also { put(teacherId, it) }
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, wrapper(), GCMParameterSpec(128, bytes, 0, 12))
            doFinal(bytes, 12, bytes.size - 12)
        }
    }

    @Synchronized
    override fun put(teacherId: String, key: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, wrapper()) }
        val value = Base64.encodeToString(cipher.iv + cipher.doFinal(key), Base64.NO_WRAP)
        check(prefs.edit().putString(sha256Hex(teacherId), value).commit())
    }
}

/** Per-teacher sync bookkeeping. Holds no tokens and no personal data. */
class PrefsSyncStateStore(context: Context, teacherId: String) : SyncStateStore {
    private val prefs = context.getSharedPreferences("sync_${sha256Hex(teacherId).take(32)}", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).commit() }

    override fun read() = SyncState(
        localChange = prefs.getLong("localChange", 0),
        uploadedChange = prefs.getLong("uploadedChange", 0),
        knownRevision = prefs.getString("knownRevision", null),
        pendingRevision = prefs.getString("pendingRevision", null),
        pendingChange = prefs.getLong("pendingChange", 0),
        lastBackupAt = prefs.getLong("lastBackupAt", 0).takeIf { it > 0 },
    )

    override fun update(transform: (SyncState) -> SyncState) = synchronized(LOCK) {
        val next = transform(read())
        check(
            prefs.edit()
                .putLong("localChange", next.localChange)
                .putLong("uploadedChange", next.uploadedChange)
                .putString("knownRevision", next.knownRevision)
                .putString("pendingRevision", next.pendingRevision)
                .putLong("pendingChange", next.pendingChange)
                .putLong("lastBackupAt", next.lastBackupAt ?: 0)
                .commit(),
        )
    }

    private companion object { val LOCK = Any() }
}

/** HTTPS only; redirects are not followed so the bearer token is never forwarded. */
@Singleton
class UrlConnectionTransport @Inject constructor() : HttpTransport {
    override suspend fun execute(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        require(request.url.startsWith("https://"))
        val connection = URL(request.url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            // HttpURLConnection has no PATCH; Google APIs accept this override.
            if (request.method == "PATCH") {
                connection.requestMethod = "POST"
                connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                connection.requestMethod = request.method
            }
            request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            request.body?.let { body ->
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            val stream = if (code < 400) connection.inputStream else connection.errorStream
            val headers = buildMap {
                connection.getHeaderField("Location")?.let { put("Location", it) }
            }
            HttpResponse(code, stream?.use { it.readBytes() } ?: ByteArray(0), headers)
        } finally {
            connection.disconnect()
        }
    }
}
