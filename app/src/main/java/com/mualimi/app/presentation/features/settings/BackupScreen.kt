package com.mualimi.app.presentation.features.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.domain.backup.BackupCrypto
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDate

/**
 * Encrypted backup. The file is encrypted on the device with a key derived from the password the
 * teacher types, then saved wherever the teacher picks in the system file picker (choose Google
 * Drive there). Restoring requires the same key; a wrong key or a tampered file is rejected.
 */
@Composable
fun BackupScreen(onBack: () -> Unit, vm: BackupViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreKey by remember { mutableStateOf("") }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { vm.backup(uri, password); password = ""; confirm = "" }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { restoreUri = uri; restoreKey = "" }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        BackHeader("النسخ الاحتياطي", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                Text(
                    "تُشفَّر بياناتك على جهازك قبل حفظها، ولا يمكن لأي شخص يحصل على الملف فتحه أو قراءته بدون مفتاح التشفير. عند اختيار مكان الحفظ يمكنك اختيار Google Drive.",
                    style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                )
            }
            AppTextField("مفتاح التشفير (كلمة مرور)", password, { password = it }, password = true)
            AppTextField("تأكيد المفتاح", confirm, { confirm = it }, password = true)
            AppCard {
                Text("احتفظ بالمفتاح", style = MaterialTheme.typography.titleMedium, color = AppColors.DueFg)
                Text("لا يمكن استعادة النسخة بدونه، ولا يمكن استرجاع المفتاح إذا نسيته.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            }
            state.messageRes?.let { res ->
                if (state.isError) ErrorBanner(stringResource(res))
                else Text(stringResource(res), color = AppColors.PaidFg, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Column(Modifier.navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("نسخ احتياطي مشفّر الآن", {
                when {
                    password.length < BackupCrypto.MIN_PASSWORD_LENGTH -> vm.showError(R.string.err_weak_password)
                    password != confirm -> vm.showError(R.string.err_password_mismatch)
                    else -> createLauncher.launch("mualimi-backup-${LocalDate.now()}.mbk")
                }
            }, loading = state.busy)
            AppOutlinedButton("استعادة من نسخة", { openLauncher.launch(arrayOf("*/*")) }, enabled = !state.busy)
        }
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("استعادة نسخة احتياطية", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل مفتاح التشفير لفك تشفير النسخة. بدون المفتاح الصحيح لا يمكن استعادتها، واستعادتها تستبدل البيانات الحالية.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                    AppTextField("مفتاح التشفير", restoreKey, { restoreKey = it }, password = true)
                }
            },
            confirmButton = { TextButton({ vm.restore(uri, restoreKey); restoreUri = null; restoreKey = "" }) { Text("استعادة", color = AppColors.Primary) } },
            dismissButton = { TextButton({ restoreUri = null; restoreKey = "" }) { Text("إلغاء", color = AppColors.TextMuted) } },
            containerColor = Color.White,
        )
    }
}
