package com.mualimi.app.presentation.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors

/** إدارة المواقع: add / rename / delete the selectable lesson locations. */
@Composable
fun LocationsScreen(onBack: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<String?>(null) }   // old name being renamed
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        BackHeader("المواقع", onBack)
        val d = data
        if (d == null) { LoadingContent(); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("مكان إقامة الحصة. يمكنك إضافة وتعديل وحذف المواقع.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            d.locations.forEach { name ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("تعديل", Modifier.clickable { editing = name }.padding(4.dp), color = AppColors.Primary, style = MaterialTheme.typography.labelSmall)
                            Text("حذف", Modifier.clickable { deleting = name }.padding(4.dp), color = AppColors.LateFg, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        AppButton("+ إضافة موقع", { adding = true }, Modifier.navigationBarsPadding().padding(16.dp))
    }

    if (adding || editing != null) {
        var text by remember(adding, editing) { mutableStateOf(editing.orEmpty()) }
        val taken = data?.locations.orEmpty().any { it == text.trim() && it != editing }
        AlertDialog(
            onDismissRequest = { adding = false; editing = null },
            title = { Text(if (editing == null) "إضافة موقع" else "تعديل الموقع", style = MaterialTheme.typography.titleMedium) },
            text = { AppTextField("اسم الموقع", text, { text = it }, errorText = if (taken) "الموقع موجود بالفعل" else null) },
            confirmButton = {
                TextButton(onClick = {
                    val old = editing
                    if (text.isNotBlank() && !taken) {
                        if (old == null) vm.addLocation(text) else vm.renameLocation(old, text)
                        adding = false; editing = null
                    }
                }) { Text("حفظ", color = AppColors.Primary) }
            },
            dismissButton = { TextButton({ adding = false; editing = null }) { Text("إلغاء", color = AppColors.TextMuted) } },
            containerColor = Color.White,
        )
    }
    deleting?.let { name ->
        ConfirmDialog("حذف الموقع", "سيتم حذف «$name» من القائمة. الحصص السابقة تحتفظ بمكانها.", { vm.deleteLocation(name); deleting = null }, { deleting = null })
    }
}
