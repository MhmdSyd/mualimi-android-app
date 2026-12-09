package com.teacherapp.muallimi.google

import android.accounts.Account
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.api.Scope
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Google Drive / Meet REST calls (plain HTTPS). BLOCKING: call from a background thread only. */
object DriveClient {
    const val FILE_NAME = "muallimi-backup.json"
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val MEET_SCOPE = "https://www.googleapis.com/auth/meetings.space.created"
    const val USERINFO = "https://www.googleapis.com/oauth2/v3/userinfo"
    private const val DRIVE = "https://www.googleapis.com/drive/v3"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    private const val MEET = "https://meet.googleapis.com/v2/spaces"

    class DriveException(val code: Int, msg: String) : Exception(msg)

    fun scopes(withMeet: Boolean): List<Scope> {
        val l = mutableListOf(Scope("openid"), Scope("email"), Scope("profile"), Scope(DRIVE_FILE_SCOPE))
        if (withMeet) l.add(Scope(MEET_SCOPE))
        return l
    }

    fun request(email: String?, withMeet: Boolean): AuthorizationRequest {
        val b = AuthorizationRequest.builder().setRequestedScopes(scopes(withMeet))
        if (!email.isNullOrEmpty()) b.setAccount(Account(email, "com.google"))
        return b.build()
    }

    fun http(method: String, url: String, token: String, contentType: String? = null, body: ByteArray? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        val patch = method == "PATCH"        // HttpURLConnection has no PATCH; Google honours the override header
        c.requestMethod = if (patch) "POST" else method
        if (patch) c.setRequestProperty("X-HTTP-Method-Override", "PATCH")
        c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", contentType); c.outputStream.use { it.write(body) } }
        val code = c.responseCode
        val stream = if (code >= 400) c.errorStream else c.inputStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        c.disconnect()
        if (code >= 400) {
            var msg = if (text.length > 150) text.substring(0, 150) else text
            try { msg = JSONObject(text).getJSONObject("error").getString("message") } catch (e: Exception) { /* keep raw */ }
            throw DriveException(code, "Google: $msg")
        }
        return text
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    class Remote(val id: String, val modified: String)

    /** newest backup file, or null */
    fun find(token: String): Remote? {
        val q = enc("name='$FILE_NAME' and trashed=false")
        val url = "$DRIVE/files?q=$q&fields=${enc("files(id,modifiedTime)")}&orderBy=${enc("modifiedTime desc")}&pageSize=1&spaces=drive"
        val files = JSONObject(http("GET", url, token)).getJSONArray("files")
        if (files.length() == 0) return null
        val f = files.getJSONObject(0); return Remote(f.getString("id"), f.optString("modifiedTime", ""))
    }

    fun upload(token: String, json: String) {
        val f = find(token)
        val id = if (f == null) {
            val meta = JSONObject().put("name", FILE_NAME).put("mimeType", "application/json")
            JSONObject(http("POST", "$DRIVE/files", token, "application/json", meta.toString().toByteArray())).getString("id")
        } else f.id
        http("PATCH", "$UPLOAD/files/$id?uploadType=media", token, "application/json", json.toByteArray(Charsets.UTF_8))
    }

    /** file text, or null when no backup exists */
    fun download(token: String): String? {
        val f = find(token) ?: return null
        return http("GET", "$DRIVE/files/${f.id}?alt=media", token)
    }

    /** a new Google Meet space that anyone with the link can join; returns its meetingUri */
    fun createMeet(token: String): String {
        val res = try { http("POST", MEET, token, "application/json", "{\"config\":{\"accessType\":\"OPEN\"}}".toByteArray()) }
        catch (e: DriveException) { if (e.code != 400) throw e; http("POST", MEET, token, "application/json", "{}".toByteArray()) }   // accessType not allowed for this account
        return JSONObject(res).getString("meetingUri")
    }

    class UserInfo(val sub: String, val email: String, val name: String)
    fun userInfo(token: String): UserInfo { val u = JSONObject(http("GET", USERINFO, token)); return UserInfo(u.getString("sub"), u.optString("email", ""), u.optString("name", "")) }
}

class GoogleException(val code: String, msg: String) : IOException(msg)
