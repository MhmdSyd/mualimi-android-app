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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.*
import kotlinx.coroutines.launch

/** الإعدادات: menu */
@Composable
fun SettingsScreen(st: MuState) {
    val me = st.me
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        MuHeader("الإعدادات")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (me != null) MuCard(Modifier.fillMaxWidth()) {
                Text("أ. ${me.name}", fontWeight = FontWeight.Bold)
                Row { Muted(me.subject + (if (me.subject.isNotEmpty()) " · " else "")); Text(if (me.google) me.email else me.username, color = Mu.Mut, fontSize = 13.sp, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr, fontSize = 13.sp, color = Mu.Mut)) }
            }
            val items = listOf(Scr.NOTIF to "الإشعارات", Scr.LINK to "روابط الاجتماعات المحفوظة", Scr.LOC to "خيارات العنوان", Scr.BACKUP to "النسخ الاحتياطي (Google Drive)", Scr.PROFILE to "الملف الشخصي") +
                (if (me?.google == true) emptyList() else listOf(Scr.ACCOUNT to "الحساب (اسم المستخدم وكلمة المرور)"))
            items.forEach { (k, l) ->
                MuCard(Modifier.fillMaxWidth(), onClick = { st.go(k) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(l, fontWeight = FontWeight.Bold); Text("›") }
                }
            }
            Spacer(Modifier.weight(1f))
            BtnSecondary("تسجيل الخروج", { scope.launch { if (st.confirm("تسجيل الخروج", "هل تريد تسجيل الخروج من حسابك؟")) st.logout() } }, Modifier.fillMaxWidth(), danger = true)
        }
    }
}

/** الإشعارات: default reminder + device notification permission */
@Composable
fun NotifScreen(st: MuState) {
    var rem by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { rem = st.api { settings(st.tid).defaultReminder } }
    var perm by remember { mutableStateOf(st.notificationsEnabled()) }
    Column(Modifier.fillMaxSize()) {
        MuHeader("الإشعارات", back = { st.go(Scr.SETTINGS) })
        val r = rem ?: return@Column
        var v by remember(r) { mutableIntStateOf(r) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuCard(Modifier.fillMaxWidth()) {
                Text("التذكير قبل الحصة", fontWeight = FontWeight.Bold)
                Muted("التنبيه الافتراضي للمواعيد الجديدة. يظهر الوقت المتبقي (مثل «الاجتماع بعد 30 دقيقة») ويتحدّث تلقائياً، وعند بداية الموعد تظهر «Now – الآن».")
                MuSelect(null, v, REMINDERS.map { (m, t) -> t to m }, { v = it })
            }
            MuCard(Modifier.fillMaxWidth()) {
                Text("إشعارات الجهاز", fontWeight = FontWeight.Bold)
                Muted(if (perm) "مفعّلة" else "غير مفعّلة")
                BtnSecondary("تفعيل الإشعارات", { st.askNotificationPermission { perm = st.notificationsEnabled() } }, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            if (android.os.Build.VERSION.SDK_INT >= 31 && !st.canExactAlarms()) MuCard(Modifier.fillMaxWidth()) {
                Text("التنبيه في الوقت بالضبط", fontWeight = FontWeight.Bold)
                Muted("لكي يصل تنبيه «الآن» في لحظة بدء الموعد بالضبط، اسمح للتطبيق بـ «التنبيهات والتذكيرات» من إعدادات الجهاز. بدون ذلك قد تتأخر التنبيهات بضع دقائق.")
                BtnSecondary("فتح الإعداد", { st.openExactAlarmSettings() }, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            MuCard(Modifier.fillMaxWidth()) { Muted("يتم تنبيهك تلقائياً بالطلاب المتأخرين في الدفع وبالحصة القادمة قبل موعدها.") }
            Spacer(Modifier.weight(1f))
            BtnPrimary("حفظ", { scope.launch { st.api { setDefaultReminder(st.tid, v) }; st.toast("تم الحفظ", "ok") } }, Modifier.fillMaxWidth())
        }
    }
}

/** روابط الاجتماعات المحفوظة */
@Composable
fun LinksScreen(st: MuState) {
    var items by remember { mutableStateOf<List<SavedLink>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tick) { items = st.api { links(st.tid).map { SavedLink(it.id, it.teacherId, it.name, it.url) } } }
    Column(Modifier.fillMaxSize()) {
        MuHeader("روابط الاجتماعات", back = { st.go(Scr.SETTINGS) })
        val ls = items ?: return@Column
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ls.isEmpty()) MuCard(Modifier.fillMaxWidth()) {
                Text("لا توجد روابط محفوظة", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Muted("أضف روابط اجتماعاتك الثابتة (لكل رابط اسم) لتختارها بسرعة عند إضافة حصة.", Modifier.fillMaxWidth(), align = TextAlign.Center)
            }
            ls.forEach { l ->
                MuCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(l.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinkBtn("✎ تعديل", {
                                scope.launch { if (st.linkDialog("تعديل الرابط", l.name, l.url) { n, u -> tryApi { st.api { updateLink(st.tid, l.id, n, u) } } }) { st.toast("تم تعديل الرابط", "ok"); tick++ } }
                            })
                            Text("✕ حذف", color = Mu.Red, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                                scope.launch {
                                    if (!st.confirm("حذف الرابط", "سيتم حذف \"${l.name}\" من الروابط المحفوظة. الحصص التي استخدمته لا تتأثر.")) return@launch
                                    try { st.api { deleteLink(st.tid, l.id) }; st.toast("تم حذف الرابط"); tick++ } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                                }
                            }.padding(vertical = 6.dp))
                        }
                    }
                    Text(l.url, color = Mu.Mut, fontSize = 13.sp, textAlign = TextAlign.Right, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr, textAlign = TextAlign.Right, fontSize = 13.sp, color = Mu.Mut), modifier = Modifier.fillMaxWidth())
                }
            }
            MuCard(Modifier.fillMaxWidth()) { Muted("تظهر هذه الروابط في نموذج الحصة عند الضغط على «روابطي المحفوظة».") }
            Spacer(Modifier.weight(1f))
            BtnPrimary("+ إضافة رابط", { scope.launch { if (st.linkDialog("إضافة رابط", "", "") { n, u -> tryApi { st.api { addLink(st.tid, n, u) } } }) { st.toast("تمت إضافة الرابط", "ok"); tick++ } } }, Modifier.fillMaxWidth())
        }
    }
}

/** runs an operation and returns "" on success or the error message (used by dialogs that show errors inside) */
private suspend fun tryApi(f: suspend () -> Unit): String = try { f(); "" } catch (x: ApiError) { x.message ?: "" }

/** خيارات العنوان (places) */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LocationsScreen(st: MuState) {
    var locs by remember { mutableStateOf<List<Location>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var newName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tick) { locs = st.api { locations(st.tid).map { Location(it.id, it.teacherId, it.name) } } }
    Column(Modifier.fillMaxSize()) {
        MuHeader("خيارات العنوان", back = { st.go(Scr.SETTINGS) })
        val ls = locs ?: return@Column
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ls.isEmpty()) Muted("لا توجد خيارات")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ls.forEach { l ->
                    Row(Modifier.background(Color.White, RoundedCornerShape(99.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(99.dp)).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(l.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("✎", color = Mu.Pri, modifier = Modifier.clickable {
                            scope.launch {
                                val n = st.prompt("تعديل اسم العنوان", initial = l.name)?.trim() ?: return@launch
                                if (n.isEmpty() || n == l.name) return@launch
                                try { st.api { renameLocation(st.tid, l.id, n) }; st.toast("تم التعديل", "ok"); tick++ } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                            }
                        }.padding(horizontal = 6.dp, vertical = 8.dp))
                        Text("✕", color = Mu.Red, modifier = Modifier.clickable {
                            scope.launch { if (st.confirm("حذف الخيار", "المواعيد القديمة لن تتأثر.")) { st.api { deleteLocation(st.tid, l.id) }; tick++ } }
                        }.padding(horizontal = 6.dp, vertical = 8.dp))
                    }
                }
            }
            MuField("إضافة خيار جديد", newName, { newName = it }, placeholder = "مثال: اسم مدينة")
            BtnPrimary("إضافة", {
                val n = newName.trim(); if (n.isEmpty()) return@BtnPrimary
                scope.launch { try { st.api { addLocation(st.tid, n) }; st.toast("تمت الإضافة", "ok"); newName = ""; tick++ } catch (x: ApiError) { st.toast(x.message ?: "", "warn") } }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** الملف الشخصي */
@Composable
fun ProfileScreen(st: MuState) {
    val me = st.me
    var name by remember(me) { mutableStateOf(me?.name ?: "") }; var subject by remember(me) { mutableStateOf(me?.subject ?: "") }; var phone by remember(me) { mutableStateOf(me?.phone ?: "") }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        MuHeader("الملف الشخصي", back = { st.go(Scr.SETTINGS) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuField("الاسم الكامل", name, { name = it }); MuField("المادة", subject, { subject = it }); MuField("رقم الهاتف", phone, { phone = it }, ltr = true, keyboard = KeyboardType.Phone)
            ErrText(err); Spacer(Modifier.weight(1f))
            BtnPrimary("حفظ", {
                scope.launch { try { st.api { updateProfile(st.tid, name, subject, phone) }; st.loadMe(); st.toast("تم الحفظ", "ok"); st.go(Scr.SETTINGS) } catch (x: ApiError) { err = x.message ?: "" } }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** الحساب (local accounts only) */
@Composable
fun AccountScreen(st: MuState) {
    val me = st.me
    var user by remember(me) { mutableStateOf(me?.username ?: "") }; var cur by remember { mutableStateOf("") }; var new by remember { mutableStateOf("") }; var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        MuHeader("الحساب", back = { st.go(Scr.SETTINGS) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuField("اسم المستخدم", user, { user = it }, ltr = true); MuField("كلمة المرور الحالية", cur, { cur = it }, ltr = true, password = true)
            MuField("كلمة المرور الجديدة (اتركها فارغة بدون تغيير)", new, { new = it }, ltr = true, password = true)
            ErrText(err); Spacer(Modifier.weight(1f))
            BtnPrimary("حفظ بيانات الحساب", {
                scope.launch { try { st.api { updateAccount(st.tid, user.trim(), cur, new) }; st.loadMe(); st.toast("تم تحديث بيانات الحساب", "ok"); st.go(Scr.SETTINGS) } catch (x: ApiError) { err = x.message ?: "" } }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** النسخ الاحتياطي (Google Drive): encrypted backup, password, nightly auto backup, restore */
@Composable
fun BackupScreen(st: MuState) {
    val me = st.me
    var info by remember { mutableStateOf<com.teacherapp.muallimi.domain.Repo.BackupInfo?>(null) }
    var remote by remember { mutableStateOf<com.teacherapp.muallimi.data.BackupService.Remote?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tick) {
        if (me?.google == true) {
            info = st.app.backup.status(st.tid).second
            remote = null; remote = st.app.backup.remote(st.tid)
        }
    }
    Column(Modifier.fillMaxSize()) {
        MuHeader("النسخ الاحتياطي", back = { st.go(Scr.SETTINGS) })
        if (me == null) return@Column
        if (!me.google) { Column(Modifier.padding(16.dp)) { MuCard(Modifier.fillMaxWidth()) { Text("يتطلب النسخ الاحتياطي تسجيل الدخول بحساب Google. سجّل الخروج ثم ادخل بحساب Google.") } }; return@Column }
        val i = info ?: return@Column
        val ready = i.canBackup && i.hasKey
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuCard(Modifier.fillMaxWidth()) {
                Muted("الحساب")
                Text(me.email, fontWeight = FontWeight.Bold, textAlign = TextAlign.Right, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr, textAlign = TextAlign.Right, fontWeight = FontWeight.Bold), modifier = Modifier.fillMaxWidth())
                Muted("آخر نسخة من هذا الجهاز: " + (if (i.last.isNotEmpty()) Fmt.stamp(i.last) else "—"))
                Muted("النسخة على Google Drive: " + (remote?.let { if (it.exists) Fmt.stamp(it.modified) else "لا توجد" } ?: "…"))
            }
            MuCard(Modifier.fillMaxWidth()) {
                Text("كلمة سر النسخة الاحتياطية", fontWeight = FontWeight.Bold)
                Muted(if (i.hasKey) "مفعّلة: تُشفَّر النسخة قبل رفعها إلى Google Drive، ولا يمكن فتحها أو استعادتها بدون كلمة السر." else "مطلوبة: تُشفَّر بها النسخة قبل رفعها إلى Google Drive.")
                Muted("احتفظ بها في مكان آمن. إذا نسيتها لا يمكن استعادة النسخة.", color = Mu.Red)
                BtnSecondary(if (i.hasKey) "تغيير كلمة السر" else "تعيين كلمة السر", {
                    scope.launch {
                        val pw = st.askPassword(if (i.hasKey) "تغيير كلمة السر" else "تعيين كلمة السر",
                            if (i.hasKey) "النسخ القادمة تُشفَّر بالكلمة الجديدة. النسخة الحالية على Drive تبقى بكلمة السر القديمة حتى تُستبدل بنسخة جديدة." else "ستُستخدم لتشفير النسخة قبل رفعها وتُطلب عند الاستعادة. 8 أحرف على الأقل.", confirm = true) ?: return@launch
                        try { st.api { setBackupPassword(st.tid, pw) }; st.toast("تم حفظ كلمة السر", "ok"); tick++ } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                    }
                }, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            if (!i.canBackup) MuCard(Modifier.fillMaxWidth(), bg = Mu.RedBg) { Text("لا يوجد تصريح من Google. سجّل الخروج ثم ادخل بحساب Google مرة أخرى.", color = Mu.RedFg) }
            if (i.error.isNotEmpty()) MuCard(Modifier.fillMaxWidth(), bg = Mu.RedBg) { Text("آخر خطأ: ${i.error}", color = Mu.RedFg) }
            remote?.let { if (it.error.isNotEmpty() && i.canBackup) MuCard(Modifier.fillMaxWidth(), bg = Mu.RedBg) { Text(it.error, color = Mu.RedFg) } }
            MuCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("نسخ احتياطي تلقائي يومياً", fontWeight = FontWeight.Bold); Muted("يتم كل ليلة بعد الساعة ${i.hour}:00 ويحدّث نفس الملف") }
                    androidx.compose.material3.Checkbox(i.auto, { on ->
                        scope.launch {
                            try { st.app.backup.setAuto(st.tid, on); st.toast(if (on) "تم تفعيل النسخ التلقائي" else "تم إيقاف النسخ التلقائي", "ok") } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                            tick++
                        }
                    }, enabled = ready, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Mu.Pri))
                }
            }
            Spacer(Modifier.weight(1f))
            BtnPrimary(if (busy) "جارٍ الحفظ…" else "نسخ احتياطي الآن", {
                scope.launch {
                    busy = true
                    try { st.app.backup.backupNow(st.tid); st.toast("تم حفظ النسخة المشفّرة على Google Drive", "ok") } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                    busy = false; tick++
                }
            }, Modifier.fillMaxWidth(), enabled = ready && !busy)
            BtnSecondary("استعادة من Google Drive", {
                scope.launch {
                    if (!st.confirm("استعادة النسخة", "سيتم استبدال الطلاب والمواعيد والمدفوعات الحالية بما في النسخة. لا يمكن التراجع.")) return@launch
                    val pw = st.askPassword("كلمة سر النسخة", "أدخل كلمة السر التي شُفّرت بها النسخة الاحتياطية (اتركها فارغة للنسخ القديمة غير المشفّرة).", optional = true) ?: return@launch
                    try { st.app.backup.restore(st.tid, pw); st.loadMe(); st.toast("تمت الاستعادة", "ok"); st.go(Scr.HOME) } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                }
            }, Modifier.fillMaxWidth(), enabled = remote?.exists == true)
        }
    }
}
