package com.teacherapp.muallimi.google

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.teacherapp.muallimi.domain.ApiError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }.addOnFailureListener { c.resumeWithException(it) }
}

/**
 * Google sign-in + Drive/Meet access without any server: uses the on-device Google Authorization API, so no client secret
 * and no public URL are needed (only the Android OAuth client: package name + signing SHA-1). Must be created in Activity.onCreate.
 */
class GoogleBridge(private val activity: ComponentActivity) {
    private var pending: ((ActivityResult) -> Unit)? = null
    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r -> pending?.invoke(r); pending = null }

    class SignIn(val sub: String, val email: String, val name: String, val driveOk: Boolean)

    private suspend fun authorize(email: String, interactive: Boolean, withMeet: Boolean): AuthorizationResult {
        val client = Identity.getAuthorizationClient(activity)
        val r = try { client.authorize(DriveClient.request(email, withMeet)).await() } catch (e: Exception) { throw GoogleException("ERROR", e.message ?: "فشل الاتصال بـ Google") }
        if (!r.hasResolution()) return r
        if (!interactive) throw GoogleException("NEEDS_CONSENT", "يلزم تجديد تصريح Google")
        val res = suspendCancellableCoroutine<ActivityResult> { c ->
            pending = { c.resume(it) }
            try { launcher.launch(IntentSenderRequest.Builder(r.pendingIntent!!.intentSender).build()) } catch (e: Exception) { pending = null; c.resumeWithException(GoogleException("ERROR", e.message ?: "")) }
        }
        if (res.resultCode != Activity.RESULT_OK) throw GoogleException("CANCELLED", "تم إلغاء تسجيل الدخول")
        return try { client.getAuthorizationResultFromIntent(res.data) } catch (e: Exception) { throw GoogleException("ERROR", e.message ?: "") }
    }

    suspend fun signIn(): SignIn {
        val r = try { authorize("", true, false) } catch (e: GoogleException) { throw ApiError(400, if (e.code == "CANCELLED") "تم إلغاء تسجيل الدخول" else e.message ?: "تعذر تسجيل الدخول") }
        val token = r.accessToken ?: throw ApiError(400, "تعذر تسجيل الدخول")
        val u = try { withContext(Dispatchers.IO) { DriveClient.userInfo(token) } } catch (e: Exception) { throw ApiError(400, e.message ?: "تعذر تسجيل الدخول") }
        return SignIn(u.sub, u.email, u.name, r.grantedScopes.contains(DriveClient.DRIVE_FILE_SCOPE))
    }

    /** runs a Drive/Meet call silently first; if Google needs the user's consent again, asks once interactively */
    suspend fun <T> withDrive(email: String, withMeet: Boolean = false, work: (String) -> T): T {
        suspend fun attempt(interactive: Boolean): T {
            val r = authorize(email, interactive, withMeet)
            val token = r.accessToken ?: throw GoogleException("ERROR", "تعذر الحصول على تصريح Google")
            return withContext(Dispatchers.IO) { work(token) }
        }
        try {
            return try { attempt(false) } catch (e: GoogleException) { if (e.code == "NEEDS_CONSENT") attempt(true) else throw e }
        } catch (e: ApiError) { throw e }
        catch (e: Exception) { throw ApiError(400, e.message ?: "فشل الاتصال بـ Google") }
    }

    companion object {
        /** background token (no UI): throws GoogleException("NEEDS_CONSENT") when the user must grant access again */
        fun silentToken(ctx: Context, email: String): String {
            val r = Tasks.await(Identity.getAuthorizationClient(ctx).authorize(DriveClient.request(email, false)), 30, TimeUnit.SECONDS)
            if (r.hasResolution()) throw GoogleException("NEEDS_CONSENT", "NEEDS_CONSENT")
            return r.accessToken ?: throw GoogleException("ERROR", "no token")
        }
    }
}
