package com.teacherapp.muallimi.data

import android.content.Context

/** What the web version kept in localStorage: token (= teacher id), name, setup flag, restore offer, late-alert day. */
class Session(context: Context) {
    private val p = context.getSharedPreferences("muallimi_session", Context.MODE_PRIVATE)

    var token: Int
        get() = p.getInt("token", 0)
        set(v) { p.edit().putInt("token", v).apply() }
    var name: String
        get() = p.getString("name", "") ?: ""
        set(v) { p.edit().putString("name", v).apply() }
    var setup: Boolean
        get() = p.getBoolean("setup", false)
        set(v) { p.edit().putBoolean("setup", v).apply() }
    var restoreOffer: String
        get() = p.getString("restore_offer", "") ?: ""
        set(v) { p.edit().putString("restore_offer", v).apply() }
    var lateAlertDay: String
        get() = p.getString("lateAlertDay", "") ?: ""
        set(v) { p.edit().putString("lateAlertDay", v).apply() }

    val loggedIn get() = token != 0

    fun logout() { p.edit().clear().apply() }
}
