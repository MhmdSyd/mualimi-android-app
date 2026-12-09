package com.teacherapp.muallimi.ui

import androidx.compose.runtime.*
import com.teacherapp.muallimi.MuallimiApp
import com.teacherapp.muallimi.domain.ApiError
import com.teacherapp.muallimi.domain.Repo
import kotlinx.coroutines.*
import kotlin.coroutines.resume

/** Profile data shown in the app (the web app's /me). */
class Me(val name: String, val subject: String, val phone: String, val email: String, val google: Boolean, val username: String = "")

/** Screens, named like the web app's SCREENS. */
object Scr {
    const val LOGIN = "login"; const val SETUP = "setup"; const val HOME = "home"; const val DAY = "day"; const val LECTURE = "lecture"; const val BUSY = "busy"
    const val STUDENTS = "students"; const val SDET = "sdet"; const val SFORM = "sform"; const val PAY = "pay"; const val SETTINGS = "settings"
    const val NOTIF = "notif"; const val LINK = "link"; const val LOC = "loc"; const val PROFILE = "profile"; const val ACCOUNT = "account"; const val BACKUP = "backup"
    val NO_NAV = setOf(LOGIN, SETUP, LECTURE, BUSY, SFORM, NOTIF, LINK, LOC, PROFILE, ACCOUNT, BACKUP)
    /** tab id -> screens that belong to it (the tab stays highlighted) */
    val TABS = listOf(
        Triple(HOME, "الرئيسية", setOf(HOME)), Triple(DAY, "الجدول", setOf(DAY, LECTURE, BUSY)), Triple(STUDENTS, "الطلاب", setOf(STUDENTS, SFORM, SDET)),
        Triple(PAY, "المدفوعات", setOf(PAY)), Triple(SETTINGS, "الإعدادات", setOf(SETTINGS, NOTIF, LINK, LOC, PROFILE, ACCOUNT, BACKUP))
    )
    /** the Android back button / "‹ رجوع" target of each screen (null = leave the app) */
    val BACK = mapOf(LECTURE to DAY, BUSY to DAY, SDET to STUDENTS, NOTIF to SETTINGS, LINK to SETTINGS, LOC to SETTINGS, PROFILE to SETTINGS, ACCOUNT to SETTINGS, BACKUP to SETTINGS)
}

/** The web app's global state `S` + helpers (go, toast, confirm dialogs, api). */
class MuState(val app: MuallimiApp, val scope: CoroutineScope) {
    var screen by mutableStateOf(if (!app.session.loggedIn) Scr.LOGIN else if (app.session.setup) Scr.SETUP else Scr.HOME)
    var me by mutableStateOf<Me?>(null)
    var late by mutableIntStateOf(0)
    /** الجدول: the selected day and the view ("day" / "week"), kept while moving between screens */
    var day by mutableStateOf(java.time.LocalDate.now())
    var view by mutableStateOf("day")
    /** الطلاب: search text and status filter */
    var q by mutableStateOf("")
    var filter by mutableStateOf("all")
    /** المدفوعات: month shown in the financial summary ("yyyy-MM"; empty = current month) */
    var payMonth by mutableStateOf("")
    var dialog by mutableStateOf<Dlg?>(null)
    val toasts = mutableStateListOf<ToastMsg>()
    private var toastSeq = 0L

    /** screen parameters (cur student, edit, selected day ... added by later points) */
    val params = mutableStateMapOf<String, Any?>()

    val tid get() = app.session.token

    fun go(screen: String, vararg p: Pair<String, Any?>) {
        val keys = p.map { it.first }
        if ((screen == Scr.LECTURE || screen == Scr.BUSY) && "ev" !in keys) params["ev"] = null
        if (screen == Scr.SFORM && "edit" !in keys) params["edit"] = if (params["fromStudent"] == true) params["edit"] else null   // coming back from a lecture opened in the student form
        if ("fromStudent" !in keys) params["fromStudent"] = false
        if ("preStudent" !in keys) params["preStudent"] = null
        p.forEach { params[it.first] = it.second }; this.screen = screen
    }

    fun back(): Boolean {
        if (dialog != null) { cancelDialog(); return true }
        val to = Scr.BACK[screen] ?: if (screen == Scr.SFORM) (if (params["edit"] != null) Scr.SDET else Scr.STUDENTS) else if (screen in listOf(Scr.LOGIN, Scr.SETUP, Scr.HOME)) null else Scr.HOME
        if (to == null) return false
        go(to); return true
    }

    /* ---- data access: runs on the data thread; a dead session sends the user back to login ---- */
    suspend fun <T> api(block: Repo.() -> T): T = try { app.store.run(block = block) } catch (e: ApiError) {
        if (e.status == 401) { logout() }
        throw e
    }

    fun logout() {
        app.session.logout(); app.reminders.request(); lastDue = -1; shownEv.clear(); me = null; late = 0; params.clear(); toasts.clear(); screen = Scr.LOGIN
    }

    suspend fun loadMe() {
        val m = api { val t = teacher(tid); Me(t.name, t.subject, t.phone, t.email, t.googleSub.isNotEmpty(), t.username) }
        me = m; app.session.name = m.name
    }

    suspend fun refreshLate() { try { late = api { notifications(tid).late.size } } catch (e: ApiError) { /* ignore */ } }

    /** opens a link in the system browser / dialer */
    fun openUrl(url: String) {
        try {
            val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
        } catch (e: Exception) { toast("تعذر فتح الرابط", "warn") }
    }

    /* ---- Google ---- */
    private val google get() = app.google ?: throw ApiError(400, "تسجيل الدخول بـ Google متاح في تطبيق الأندرويد فقط")

    /** the Google button of the login screen */
    fun googleSignIn(onError: (String) -> Unit) {
        scope.launch {
            try {
                val r = google.signIn()
                val res = api { googleLogin(r.sub, r.email, r.name, r.driveOk) }
                if (!r.driveOk) toast("لم تسمح بالوصول إلى Google Drive، لذلك لن يعمل النسخ الاحتياطي. يمكنك الدخول مرة أخرى وتفعيله.", "warn")
                var offer = ""
                if (r.driveOk && !res.hasLocalData) offer = app.backup.findForOffer(r.email) ?: ""   // new device / reinstall: a backup exists
                app.session.token = res.session.token; app.session.name = res.session.name; app.session.setup = res.isNew; app.session.restoreOffer = offer
                loadMe(); go(if (res.isNew) Scr.SETUP else Scr.HOME)
            } catch (e: ApiError) { onError(e.message ?: "") }
        }
    }

    /** a Drive backup exists on a fresh install: ask once whether to restore it */
    suspend fun offerRestore() {
        val offer = app.session.restoreOffer; if (offer.isEmpty()) return
        app.session.restoreOffer = ""
        if (!confirm("نسخة احتياطية موجودة", "وجدنا نسخة على Google Drive بتاريخ ${Fmt.stamp(offer)}. هل تريد استعادتها؟")) return
        val pw = askPassword("كلمة سر النسخة", "أدخل كلمة السر التي شُفّرت بها النسخة الاحتياطية (اتركها فارغة للنسخ القديمة غير المشفّرة).", optional = true)
        try {
            if (pw == null) throw ApiError(400, "تم إلغاء الاستعادة")
            app.backup.restore(tid, pw); app.session.setup = false; loadMe(); go(Scr.HOME); toast("تمت استعادة النسخة", "ok")
        } catch (e: ApiError) { toast(e.message ?: "", "warn") }
    }

    /** creates a Google Meet link (Google accounts only) */
    suspend fun createMeetLink(): String {
        val m = me
        if (m == null || !m.google) throw ApiError(400, "إنشاء رابط جديد يتطلب تسجيل الدخول بحساب Google")
        return google.withDrive(m.email, true) { com.teacherapp.muallimi.google.DriveClient.createMeet(it) }
    }

    /** device notification permission (the full request flow + reminders arrive in point 10) */
    fun notificationsEnabled(): Boolean = androidx.core.app.NotificationManagerCompat.from(app).areNotificationsEnabled()
    fun askNotificationPermission(done: () -> Unit) {
        val h = app.requestNotifPermission
        if (h == null) { openNotificationSettings(); return }
        h { app.reminders.request(); done(); if (!notificationsEnabled()) openNotificationSettings() }   // still blocked: the user must allow it in the device settings
    }
    fun canExactAlarms(): Boolean = com.teacherapp.muallimi.reminders.MeetingReminders.canExact(app)
    fun openExactAlarmSettings() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 31) app.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + app.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { toast("تعذر فتح الإعدادات", "warn") }
    }

    /* ---- the 30-second check: late-payment counter + alerts, due alerts, live countdown messages of the next meetings ---- */
    private var lastDue = -1
    private val shownEv = mutableMapOf<String, Int>()
    suspend fun checkNotifs() {
        val n = try { api { notifications(tid) } } catch (e: ApiError) { return }
        late = n.late.size
        // late-payment alert (in-app message + device notification): once per calendar day, however often the app is opened
        val today = java.time.LocalDate.now().toString()
        if (n.late.isNotEmpty() && app.session.lateAlertDay != today) {
            app.session.lateAlertDay = today
            val m = "لديك ${n.late.size} طالب متأخر في الدفع"; toast(m, "warn"); com.teacherapp.muallimi.reminders.MeetingReminders.notifyNow(app, "تنبيه الدفع", m)
        }
        if (n.due.size > lastDue && lastDue >= 0) { val m = "لديك ${n.due.size} طالب مستحق للدفع"; toast(m, "warn"); com.teacherapp.muallimi.reminders.MeetingReminders.notifyNow(app, "تنبيه الدفع", m) }
        lastDue = n.due.size
        n.upcoming.forEach { (e, mins) ->   // live countdown: a newer message replaces the previous one of the same meeting at every step, "Now – الآن" at the start
            val key = "${e.id}|${e.start}"; val step = Fmt.stepOf(mins, e.reminder)
            if (shownEv[key] == step) return@forEach
            shownEv[key] = step
            val who = if (e.kind == "busy") e.title.ifEmpty { "وقت مشغول" } else e.students.joinToString("، ") { it.name }.ifEmpty { e.title.ifEmpty { "حصة" } }
            toast("${Fmt.meetingIn(mins)} · $who", if (mins <= 0) "ok" else "", key)
        }
    }
    fun openNotificationSettings() {
        try {
            app.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, app.packageName).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { toast("تعذر فتح الإعدادات", "warn") }
    }

    /** opens a link in the system browser / dialer */
    fun openUrl(url: String) {
        try {
            val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
        } catch (e: Exception) { toast("تعذر فتح الرابط", "warn") }
    }

    /* ---- toasts: key = replaces the previous message of the same meeting (live countdown) ---- */
    fun toast(text: String, type: String = "", key: String = "") {
        if (key.isNotEmpty()) toasts.removeAll { it.key == key }
        while (toasts.size >= 3) toasts.removeAt(0)
        val t = ToastMsg(++toastSeq, text, type, key); toasts.add(t)
        scope.launch { delay(if (type == "ok" && key.isNotEmpty()) 9000 else 5000); toasts.remove(t) }
    }

    /* ---- dialogs ---- */
    private fun cancelDialog() { when (val d = dialog) { is Dlg.Confirm -> d.done(false); is Dlg.Password -> d.done(null); is Dlg.Choice -> d.done(null); is Dlg.Input -> d.done(null); is Dlg.Link -> d.done(false); null -> {} } }
    suspend fun confirm(title: String, body: String): Boolean = suspendCancellableCoroutine { c -> dialog = Dlg.Confirm(title, body) { dialog = null; c.resume(it) } }
    suspend fun askPassword(title: String, body: String, confirm: Boolean = false, optional: Boolean = false): String? =
        suspendCancellableCoroutine { c -> dialog = Dlg.Password(title, body, confirm, optional) { dialog = null; c.resume(it) } }
    suspend fun prompt(title: String, placeholder: String = "", initial: String = ""): String? = suspendCancellableCoroutine { c -> dialog = Dlg.Input(title, placeholder, initial) { dialog = null; c.resume(it) } }
    suspend fun linkDialog(title: String, name0: String, url0: String, submit: suspend (String, String) -> String): Boolean =
        suspendCancellableCoroutine { c -> dialog = Dlg.Link(title, name0, url0, submit) { dialog = null; c.resume(it) } }
    /** opts: label, value, primary. Returns the chosen value or null (cancel). */
    suspend fun choice(title: String, body: String, opts: List<Triple<String, String, Boolean>>): String? =
        suspendCancellableCoroutine { c -> dialog = Dlg.Choice(title, body, opts) { dialog = null; c.resume(it) } }
}
