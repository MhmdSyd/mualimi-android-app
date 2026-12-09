package com.teacherapp.muallimi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.MuallimiApp
import kotlinx.coroutines.delay

/** Root of the app: current screen + bottom bar + dialogs + messages. */
@Composable
fun MuApp(app: MuallimiApp) {
    val scope = rememberCoroutineScope()
    val st = remember { MuState(app, scope) }
    val showNav = st.screen !in Scr.NO_NAV

    // load the profile when a session exists (cold start)
    LaunchedEffect(st.screen == Scr.LOGIN) {
        if (st.screen != Scr.LOGIN && st.me == null) try { st.loadMe() } catch (e: Exception) { /* a dead session already went to login */ }
    }
    // a Drive backup exists on a fresh install -> offer to restore it; then keep the daily auto backup current (also every 30 minutes)
    LaunchedEffect(st.me != null) {
        if (st.me != null) {
            st.offerRestore()
            while (st.screen != Scr.LOGIN) { try { app.backup.autoBackupIfDue() } catch (e: Exception) { /* ignore */ }; delay(30 * 60_000L) }
        }
    }
    // every 30 s: late-payment counter + alerts, due alerts, countdown messages of the next meetings
    LaunchedEffect(st.screen == Scr.LOGIN) {
        while (st.screen != Scr.LOGIN) { try { st.checkNotifs() } catch (e: Exception) { /* ignore */ }; delay(30_000) }
    }
    // plan the device reminders (and ask for the notification permission once the profile is loaded)
    LaunchedEffect(st.me != null) {
        if (st.me != null) { app.requestNotifPermission?.invoke { app.reminders.request() }; app.reminders.request() }
    }
    BackHandler(enabled = st.screen != Scr.LOGIN) { st.back() }

    Box(Modifier.fillMaxSize().background(Mu.Bg)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            Box(Modifier.fillMaxWidth().background(Mu.Pri).windowInsetsTopHeight(WindowInsets.statusBars))
            Box(Modifier.weight(1f)) {
                when (st.screen) {
                    Scr.LOGIN -> LoginScreen(st)
                    Scr.SETUP -> SetupScreen(st)
                    Scr.HOME -> HomeScreen(st)
                    Scr.DAY -> ScheduleScreen(st)
                    Scr.LECTURE -> LectureScreen(st)
                    Scr.BUSY -> BusyScreen(st)
                    Scr.STUDENTS -> StudentsScreen(st)
                    Scr.SDET -> StudentDetailScreen(st)
                    Scr.SFORM -> StudentFormScreen(st)
                    Scr.PAY -> PaymentsScreen(st)
                    Scr.SETTINGS -> SettingsScreen(st)
                    Scr.NOTIF -> NotifScreen(st)
                    Scr.LINK -> LinksScreen(st)
                    Scr.LOC -> LocationsScreen(st)
                    Scr.PROFILE -> ProfileScreen(st)
                    Scr.ACCOUNT -> AccountScreen(st)
                    Scr.BACKUP -> BackupScreen(st)
                    else -> Placeholder(st)
                }
            }
            if (showNav) BottomNav(st)
        }
        ToastHost(st.toasts, bottomPadding = if (showNav) 96.dp else 28.dp, modifier = Modifier.align(Alignment.BottomCenter))
        DialogHost(st.dialog)
    }
}

@Composable
private fun BottomNav(st: MuState) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Mu.Line))
    Row(Modifier.fillMaxWidth().background(Color.White).padding(top = 4.dp, bottom = 8.dp)) {
        Scr.TABS.forEach { (id, label, screens) ->
            val on = st.screen in screens; val c = if (on) Mu.Pri else Mu.Mut
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.go(id) }, contentAlignment = Alignment.TopCenter) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    StrokeIcon(when (id) { Scr.HOME -> IconPaths.home; Scr.DAY -> IconPaths.day; Scr.STUDENTS -> IconPaths.students; Scr.PAY -> IconPaths.pay; else -> IconPaths.settings }, c)
                    Text(label, color = c, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold)
                }
                if (id == Scr.PAY && st.late > 0) Text(st.late.toString(), color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.offset(x = 22.dp).background(Color(0xFFDC2626), RoundedCornerShape(99.dp)).defaultMinSize(minWidth = 18.dp).padding(horizontal = 6.dp))
            }
        }
    }
}

/** Tabs that are built in the next points. */
@Composable
private fun Placeholder(st: MuState) {
    val title = Scr.TABS.firstOrNull { st.screen in it.third }?.second ?: "مُعلّمي"
    Column(Modifier.fillMaxSize()) {
        MuHeader(title)
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("هذه الشاشة قيد البناء", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp)); Muted("مرحباً ${st.me?.name ?: ""}")
            Spacer(Modifier.height(16.dp)); BtnSecondary("تسجيل الخروج", { st.logout() }, Modifier.widthIn(min = 180.dp))
        }
    }
}
