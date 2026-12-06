package com.mualimi.app.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mualimi.app.data.backup.core.HttpRequest
import com.mualimi.app.data.backup.core.HttpResponse
import com.mualimi.app.data.backup.core.HttpTransport
import java.io.IOException
import java.net.URLDecoder
import java.security.MessageDigest
import java.time.Instant

/** In-memory stand-in for the Drive v3 endpoints the app uses. */
class FakeDrive : HttpTransport {
    class DriveFile(var name: String, val props: JsonObject, val created: Long, var data: ByteArray = ByteArray(0))

    val files = linkedMapOf<String, DriveFile>()
    private var next = 0
    /** Return true to simulate a lost connection for this request. */
    var failBefore: (HttpRequest) -> Boolean = { false }
    var failAfter: (HttpRequest) -> Boolean = { false }
    var corruptUploads = false

    fun published() = files.values.filter { it.name.endsWith(".bin") }

    override suspend fun execute(request: HttpRequest): HttpResponse {
        if (failBefore(request)) throw IOException("offline")
        val response = handle(request)
        if (failAfter(request)) throw IOException("response lost")
        return response
    }

    private fun ok(json: String) = HttpResponse(200, json.toByteArray())

    private fun handle(r: HttpRequest): HttpResponse {
        val url = r.url
        val id = url.substringAfter("/files/", "").substringBefore('?')
        return when {
            r.method == "POST" && "uploadType=resumable" in url -> {
                val meta = JsonParser.parseString(String(r.body!!)).asJsonObject
                val newId = "f${++next}"
                files[newId] = DriveFile(meta.get("name").asString, meta.getAsJsonObject("appProperties"), next.toLong())
                HttpResponse(200, headers = mapOf("Location" to "https://upload.test/session/$newId"))
            }
            r.method == "PUT" -> {
                val sessionId = url.substringAfterLast('/')
                files.getValue(sessionId).data = if (corruptUploads) r.body!!.copyOf(r.body!!.size / 2) else r.body!!
                ok("""{"id":"$sessionId"}""")
            }
            r.method == "GET" && "spaces=appDataFolder" in url -> {
                val q = URLDecoder.decode(url.substringAfter("q=").substringBefore('&'), "UTF-8")
                val name = q.substringAfter("name = '").substringBefore('\'')
                val list = files.filterValues { it.name == name }.map { (fileId, f) ->
                    """{"id":"$fileId","createdTime":"${Instant.ofEpochSecond(f.created)}","appProperties":${f.props}}"""
                }
                ok("""{"files":[${list.joinToString(",")}]}""")
            }
            r.method == "GET" && "alt=media" in url -> HttpResponse(200, files.getValue(id).data)
            r.method == "GET" && "md5Checksum" in url -> {
                val md5 = MessageDigest.getInstance("MD5").digest(files.getValue(id).data)
                    .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                ok("""{"md5Checksum":"$md5"}""")
            }
            r.method == "PATCH" -> {
                files.getValue(id).name = JsonParser.parseString(String(r.body!!)).asJsonObject.get("name").asString
                ok("""{"id":"$id"}""")
            }
            r.method == "DELETE" -> { files.remove(id); HttpResponse(204) }
            else -> HttpResponse(404)
        }
    }
}
