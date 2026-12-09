package com.teacherapp.muallimi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.ApiError
import kotlinx.coroutines.launch

/** Login / sign-up (index.html). Google sign-in is wired in point 9. */
@Composable
fun LoginScreen(st: MuState) {
    var isSignup by remember { mutableStateOf(false) }
    var local by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }; var user by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }; var gerr by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        err = ""; if (busy) return; busy = true
        scope.launch {
            try {
                val s = st.api { if (isSignup) signup(user, pass, name) else login(user, pass) }
                st.app.session.token = s.token; st.app.session.name = s.name; st.app.session.setup = isSignup
                st.loadMe(); st.go(if (isSignup) Scr.SETUP else Scr.HOME)
            } catch (e: ApiError) { err = e.message ?: "" } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().background(Mu.Bg).verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Logo(96.dp) }
        Text("مُعلّمي", fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Muted("إدارة طلابك وجدولك ومدفوعاتك في مكان واحد", Modifier.fillMaxWidth(), align = TextAlign.Center)
        Row(Modifier.fillMaxWidth().background(Mu.GrayBg, RoundedCornerShape(12.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 44.dp).background(Mu.Pri, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Text("المعلم", color = Color.White, fontWeight = FontWeight.Bold) }
            Box(Modifier.weight(1f).heightIn(min = 44.dp), contentAlignment = Alignment.Center) { Text("الطالب (قريباً)", color = Color(0xFF8AA09D), fontWeight = FontWeight.Bold) }
        }
        // Google button (.gbtn)
        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).background(Color.White, RoundedCornerShape(12.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(12.dp))
            .clickable(enabled = !busy) { gerr = ""; st.googleSignIn { gerr = it } }, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            GoogleG(20.dp); Text("المتابعة باستخدام Google", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        ErrText(gerr)
        LinkBtn("دخول بحساب محلي (تجريبي)", { local = !local }, Modifier.align(Alignment.CenterHorizontally))
        if (local) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (isSignup) MuField("الاسم الكامل", name, { name = it })
            MuField("اسم المستخدم", user, { user = it }, ltr = true)
            MuField("كلمة المرور", pass, { pass = it }, ltr = true, password = true)
            ErrText(err)
            BtnPrimary(if (isSignup) "إنشاء حساب" else "تسجيل الدخول", { submit() }, Modifier.fillMaxWidth(), enabled = !busy)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Muted(if (isSignup) "لديك حساب؟" else "ليس لديك حساب؟"); Spacer(Modifier.width(6.dp))
                LinkBtn(if (isSignup) "تسجيل الدخول" else "إنشاء حساب", { isSignup = !isSignup; err = "" })
            }
        }
    }
}
