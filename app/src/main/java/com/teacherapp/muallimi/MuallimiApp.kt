package com.teacherapp.muallimi

import android.app.Application
import com.teacherapp.muallimi.data.AppStore
import com.teacherapp.muallimi.data.Session

class MuallimiApp : Application() {
    lateinit var store: AppStore
    lateinit var session: Session
    lateinit var reminders: com.teacherapp.muallimi.data.ReminderScheduler
    lateinit var backup: com.teacherapp.muallimi.data.BackupService
    /** created by MainActivity (it needs the activity for the Google consent screen) */
    /** set by MainActivity: asks for the notification permission (Android 13+), then calls back */
    var requestNotifPermission: (((() -> Unit)) -> Unit)? = null
    var google: com.teacherapp.muallimi.google.GoogleBridge? = null

    override fun onCreate() {
        super.onCreate()
        session = Session(this)
        store = AppStore(this) { session.token }
        backup = com.teacherapp.muallimi.data.BackupService(this)
        reminders = com.teacherapp.muallimi.data.ReminderScheduler(this)
        store.onChanged = { reminders.request() }
    }
}
