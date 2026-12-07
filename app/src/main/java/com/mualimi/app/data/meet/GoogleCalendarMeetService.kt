package com.mualimi.app.data.meet

import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.meet.MeetAuthResult
import com.mualimi.app.domain.meet.MeetLinkService
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Generates a unique Google Meet link by creating a Google Calendar event with Meet conferencing
 * (Calendar API, scope calendar.events). The OAuth access token is short-lived, kept in memory
 * only, and never persisted. See docs/FIREBASE_SETUP.md ("Google Meet") for the Cloud setup.
 */
@Singleton
class GoogleCalendarMeetService @Inject constructor() : MeetLinkService {

    override suspend fun authorize(activity: Activity): MeetAuthResult = try {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(CALENDAR_EVENTS_SCOPE))).build()
        val result = Identity.getAuthorizationClient(activity).authorize(request).await()
        val pending = result.pendingIntent
        when {
            result.hasResolution() && pending != null -> MeetAuthResult.Resolution(pending.intentSender)
            result.accessToken != null -> MeetAuthResult.Token(result.accessToken!!)
            else -> MeetAuthResult.Failed(AppError.MeetUnavailable)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MeetAuthResult.Failed(AppError.MeetUnavailable)
    }

    override fun tokenFromResolution(activity: Activity, data: Intent?): String? = try {
        if (data == null) null else Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data).accessToken
    } catch (e: Exception) {
        null
    }

    override suspend fun createMeetLink(
        accessToken: String,
        title: String,
        start: LocalDateTime,
        durationMin: Int,
    ): AppResult<String> = withContext(Dispatchers.IO) {
        try {
            val zone = ZoneId.systemDefault()
            val fmt = DateTimeFormatter.ISO_OFFSET_DATE_TIME
            fun time(t: LocalDateTime) = JSONObject().put("dateTime", t.atZone(zone).format(fmt)).put("timeZone", zone.id)
            val body = JSONObject()
                .put("summary", title)
                .put("start", time(start))
                .put("end", time(start.plusMinutes(durationMin.toLong())))
                .put(
                    "conferenceData",
                    JSONObject().put(
                        "createRequest",
                        JSONObject().put("requestId", UUID.randomUUID().toString())
                            .put("conferenceSolutionKey", JSONObject().put("type", "hangoutsMeet")),
                    ),
                )
            val (code, text) = call("POST", "$EVENTS_URL?conferenceDataVersion=1", accessToken, body.toString())
            if (code !in 200..299) return@withContext AppResult.Failure(AppError.MeetUnavailable)
            val event = JSONObject(text)
            var link = event.optString("hangoutLink")
            var attempts = 0
            while (link.isBlank() && attempts < 3) { // Meet creation can be asynchronous
                delay(1500)
                val (c2, t2) = call("GET", "$EVENTS_URL/${event.getString("id")}?conferenceDataVersion=1", accessToken, null)
                if (c2 in 200..299) link = JSONObject(t2).optString("hangoutLink")
                attempts++
            }
            if (link.isBlank()) AppResult.Failure(AppError.MeetUnavailable) else AppResult.Success(link)
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            AppResult.Failure(AppError.Network)
        } catch (e: Exception) {
            AppResult.Failure(AppError.MeetUnavailable)
        }
    }

    private fun call(method: String, url: String, token: String, body: String?): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            if (body != null) {
                c.doOutput = true
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val CALENDAR_EVENTS_SCOPE = "https://www.googleapis.com/auth/calendar.events"
        const val EVENTS_URL = "https://www.googleapis.com/calendar/v3/calendars/primary/events"
    }
}
