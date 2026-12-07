package com.mualimi.app.domain.meet

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import java.time.LocalDateTime

sealed interface MeetAuthResult {
    data class Token(val value: String) : MeetAuthResult
    /** The user must grant Calendar access: launch this IntentSender, then call tokenFromResolution. */
    data class Resolution(val intentSender: IntentSender) : MeetAuthResult
    data class Failed(val error: AppError) : MeetAuthResult
}

/** Creates a unique Google Meet link (through a Google Calendar event with Meet conferencing). */
interface MeetLinkService {
    suspend fun authorize(activity: Activity): MeetAuthResult
    fun tokenFromResolution(activity: Activity, data: Intent?): String?
    suspend fun createMeetLink(accessToken: String, title: String, start: LocalDateTime, durationMin: Int): AppResult<String>
}
