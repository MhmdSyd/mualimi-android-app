package com.teacherapp.muallimi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.teacherapp.muallimi.domain.ApiError
import kotlinx.coroutines.launch

/** First-run profile setup (SCREENS.setup). */
@Composable
fun SetupScreen(st: MuState) {
    val me = st.me
    var name by remember(me) { mutableStateOf(me?.name ?: "") }; var subject by remember(me) { mutableStateOf(me?.subject ?: "") }
    var phone by remember(me) { mutableStateOf(me?.phone ?: "") }; var link by remember { mutableStateOf("") }; var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        MuHeader("إعداد الملف الشخصي")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuField("الاسم الكامل", name, { name = it }); MuField("المادة", subject, { subject = it })
            MuField("رقم الهاتف", phone, { phone = it }, ltr = true, keyboard = KeyboardType.Phone)
            MuField("رابط اجتماع ثابت (اختياري)", link, { link = it }, ltr = true, placeholder = "https://...", keyboard = KeyboardType.Uri)
            Muted("يمكنك إضافة روابط أخرى بأسماء مختلفة لاحقاً من الإعدادات.")
            ErrText(err); Spacer(Modifier.weight(1f))
            BtnPrimary("حفظ والانتقال للرئيسية", {
                scope.launch {
                    try {
                        st.api { updateProfile(st.tid, name, subject, phone); val u = link.trim(); if (u.isNotEmpty() && links(st.tid).isEmpty()) addLink(st.tid, "رابط الاجتماع", u) }
                        st.app.session.setup = false; st.loadMe(); st.go(Scr.HOME)
                    } catch (e: ApiError) { err = e.message ?: "" }
                }
            }, Modifier.fillMaxWidth())
        }
    }
}
