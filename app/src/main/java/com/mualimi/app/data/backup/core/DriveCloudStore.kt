package com.mualimi.app.data.backup.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant

class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
)

class HttpResponse(val code: Int, val body: ByteArray = ByteArray(0), val headers: Map<String, String> = emptyMap())

fun interface HttpTransport {
    suspend fun execute(request: HttpRequest): HttpResponse
}

class DriveAuthException : IOException("Drive authorization expired or missing")
class DriveHttpException(val code: Int) : IOException("Drive request failed: HTTP $code")

/** Google Drive v3 REST, restricted to the hidden appDataFolder (scope drive.appdata). */
class DriveCloudStore(
    private val transport: HttpTransport,
    private val accessToken: suspend () -> String,
) : CloudStore {

    private val api = "https://www.googleapis.com/drive/v3"
    private val uploadApi = "https://www.googleapis.com/upload/drive/v3"

    private fun finalName(teacherKey: String) = "mualimi-$teacherKey.bin"
    private fun tempName(teacherKey: String) = "mualimi-$teacherKey.tmp"

    private suspend fun call(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
    ): HttpResponse {
        val auth = mapOf("Authorization" to "Bearer ${accessToken()}")
        val response = transport.execute(HttpRequest(method, url, headers + auth, body))
        if (response.code == 401) throw DriveAuthException()
        if (response.code !in 200..299) throw DriveHttpException(response.code)
        return response
    }

    private fun HttpResponse.json(): JsonObject = JsonParser.parseString(String(body)).asJsonObject

    /** Email of the account that granted access. */
    suspend fun accountEmail(): String = call("GET", "$api/about?fields=user(emailAddress)")
        .json().getAsJsonObject("user").get("emailAddress").asString

    private suspend fun list(name: String): List<JsonObject> {
        val query = URLEncoder.encode("name = '$name' and trashed = false", "UTF-8")
        val fields = URLEncoder.encode("files(id,createdTime,appProperties)", "UTF-8")
        return call("GET", "$api/files?spaces=appDataFolder&q=$query&fields=$fields&pageSize=100")
            .json().getAsJsonArray("files").map { it.asJsonObject }
    }

    private fun JsonObject.toBackup(): RemoteBackup? {
        val props = getAsJsonObject("appProperties") ?: return null
        return RemoteBackup(
            fileId = get("id").asString,
            revision = props.get("revision")?.asString ?: return null,
            version = props.get("version")?.asString?.toLongOrNull() ?: return null,
            createdAt = get("createdTime")?.asString?.let { Instant.parse(it).toEpochMilli() } ?: 0,
            schemaVersion = props.get("schema")?.asString?.toIntOrNull() ?: return null,
        )
    }

    private suspend fun published(teacherKey: String): List<RemoteBackup> =
        list(finalName(teacherKey)).mapNotNull { it.toBackup() }
            .sortedWith(compareByDescending<RemoteBackup> { it.version }.thenByDescending { it.createdAt })

    override suspend fun latest(teacherKey: String): RemoteBackup? = published(teacherKey).firstOrNull()

    override suspend fun upload(
        teacherKey: String,
        data: ByteArray,
        revision: String,
        version: Long,
        schemaVersion: Int,
        expectedRevision: String?,
    ): RemoteBackup? {
        // Leftovers of interrupted uploads.
        list(tempName(teacherKey)).forEach { delete(it.get("id").asString) }

        val metadata = JsonObject().apply {
            addProperty("name", tempName(teacherKey))
            add("parents", JsonParser.parseString("[\"appDataFolder\"]"))
            add("appProperties", JsonObject().apply {
                addProperty("revision", revision)
                addProperty("version", version.toString())
                addProperty("schema", schemaVersion.toString())
            })
        }
        val session = call(
            "POST", "$uploadApi/files?uploadType=resumable",
            mapOf("Content-Type" to "application/json; charset=UTF-8", "X-Upload-Content-Type" to "application/octet-stream"),
            metadata.toString().toByteArray(),
        ).headers.entries.firstOrNull { it.key.equals("Location", ignoreCase = true) }?.value
            ?: throw IOException("Drive did not return an upload session")

        val fileId = call("PUT", session, mapOf("Content-Type" to "application/octet-stream"), data)
            .json().get("id").asString

        val md5 = MessageDigest.getInstance("MD5").digest(data).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        val stored = call("GET", "$api/files/$fileId?fields=md5Checksum").json().get("md5Checksum")?.asString
        if (stored != md5) throw IOException("Uploaded backup is incomplete")

        if (latest(teacherKey)?.revision != expectedRevision) {
            delete(fileId)
            return null
        }
        val rename = JsonObject().apply { addProperty("name", finalName(teacherKey)) }
        call(
            "PATCH", "$api/files/$fileId?fields=id",
            mapOf("Content-Type" to "application/json; charset=UTF-8"),
            rename.toString().toByteArray(),
        )

        // Keep the new backup and the one before it. Cleanup failure must not fail the sync.
        try {
            published(teacherKey).drop(2).forEach { delete(it.fileId) }
        } catch (_: IOException) {
        }
        return RemoteBackup(fileId, revision, version, Instant.now().toEpochMilli(), schemaVersion)
    }

    override suspend fun download(backup: RemoteBackup): ByteArray =
        call("GET", "$api/files/${backup.fileId}?alt=media").body

    private suspend fun delete(fileId: String) {
        call("DELETE", "$api/files/$fileId")
    }
}
