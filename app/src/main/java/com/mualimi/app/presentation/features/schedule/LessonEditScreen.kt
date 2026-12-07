package com.mualimi.app.presentation.features.schedule

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppChip
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.DateField
import com.mualimi.app.core.ui.DropdownField
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.TimeField
import com.mualimi.app.core.ui.ToggleRow
import androidx.compose.ui.res.stringResource
import com.mualimi.app.presentation.theme.AppColors

private val DURATIONS = listOf(15, 30, 45, 60)

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonEditScreen(
    defaultMeetingLink: String,
    onBack: () -> Unit,
    onManageLocations: () -> Unit,
    vm: LessonEditViewModel = hiltViewModel(),
) {
    val form by vm.form.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    var confirmDelete by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (activity != null && result.resultCode == Activity.RESULT_OK) vm.onAuthResolved(activity, result.data) else vm.onAuthCancelled()
    }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                LessonEvent.Done -> onBack()
                is LessonEvent.Resolve -> authLauncher.launch(IntentSenderRequest.Builder(e.sender).build())
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader(if (vm.isEditing) "تعديل الحصة" else "حصة جديدة", onBack)
        val d = data
        if (d == null || !loaded) { LoadingContent(); return@Column }
        val locations = d.locations
        val location = form.location.ifBlank { locations.firstOrNull().orEmpty() }
        val savedLinks = (listOf(defaultMeetingLink) + d.meetLinks).filter { it.isNotBlank() }.distinct()

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("الطلاب (فردي أو مجموعة)", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            if (d.students.isEmpty()) {
                AppCard { Text("أضف طالباً أولاً من تبويب الطلاب", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted) }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.students.forEach { s -> AppChip(if (s.id in form.studentIds) "${s.name} ✓" else s.name, s.id in form.studentIds, { vm.toggleStudent(s.id) }) }
                }
            }
            if (form.studentError) Text("اختر طالباً واحداً على الأقل", color = AppColors.LateFg, style = MaterialTheme.typography.bodySmall)

            AppTextField("عنوان الحصة", form.title, vm::onTitle)
            Text("طالب واحد: يُملأ العنوان باسمه تلقائياً ويمكنك تعديله.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField("التاريخ", form.date, vm::onDate, Modifier.weight(1f))
                TimeField("البداية", form.time, vm::onTime, Modifier.weight(1f))
            }

            DropdownField(
                label = "المدة",
                valueText = if (form.customDuration) "${form.customText.ifBlank { "؟" }} دقيقة (مخصصة)" else "${form.durationMin} دقيقة",
                options = DURATIONS.map { "$it دقيقة" + if (it == DEFAULT_DURATION_MIN) " (الافتراضي)" else "" },
                onSelect = { vm.onDuration(DURATIONS[it]) },
                extra = listOf("قيمة أخرى…" to vm::onCustomDuration),
            )
            if (form.customDuration) {
                AppTextField("المدة بالدقائق", form.customText, vm::onCustomText, keyboardType = KeyboardType.Number, numberOnly = true,
                    errorText = if (form.durationError) "أدخل مدة بين 1 و720 دقيقة" else null)
            }

            DropdownField(
                label = "العنوان (مكان الحصة)",
                valueText = location.ifBlank { "اختر الموقع" },
                options = locations,
                onSelect = { vm.onLocation(locations[it]) },
                extra = listOf("إدارة المواقع ›" to onManageLocations),
            )

            Text("رابط الاجتماع", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            ToggleRow(listOf("رابط محفوظ", "إنشاء رابط Google Meet"), if (form.createMeet) 1 else 0, { vm.onCreateMeet(it == 1) })
            if (!form.createMeet) {
                AppTextField("رابط الاجتماع (اختياري)", form.link, vm::onLink, keyboardType = KeyboardType.Uri, ltr = true)
                if (savedLinks.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedLinks.forEach { link -> AppChip(link, form.link == link, { vm.onLink(link) }) }
                    }
                }
                Text("يمكن إعادة استخدام الرابط في حصص متعددة.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            } else {
                AppCard {
                    Text("رابط جديد عبر Google Meet", style = MaterialTheme.typography.titleMedium)
                    Text("يُنشأ رابط فريد عند حفظ الحصة ويُحفظ معها، ويمكن إعادة استخدامه لاحقاً. سيطلب التطبيق إذن تقويم Google.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                }
            }
            if (form.errorRes != null) ErrorBanner(stringResource(form.errorRes!!))
        }
        Column(Modifier.navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("حفظ الحصة", { activity?.let(vm::onSave) }, loading = form.saving)
            if (vm.isEditing) AppOutlinedButton("حذف الحصة", { confirmDelete = true }, color = AppColors.LateFg)
        }
        if (confirmDelete) ConfirmDialog("حذف الحصة", "سيتم حذف هذه الحصة من الجدول.", { confirmDelete = false; vm.delete() }, { confirmDelete = false })
    }
}
