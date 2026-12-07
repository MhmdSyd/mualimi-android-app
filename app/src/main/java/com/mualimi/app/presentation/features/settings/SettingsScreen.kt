package com.mualimi.app.presentation.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.theme.AppColors

/**
 * Account card, locations, encrypted backup and logout (with confirmation).
 * TODO(integration): notifications, saved meeting links and profile editing rows.
 */
@Composable
fun SettingsScreen(teacher: Teacher, onSignOut: () -> Unit, onOpenLocations: () -> Unit, onOpenBackup: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        AppHeader(stringResource(R.string.nav_settings))
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                Text(stringResource(R.string.home_greeting, teacher.name), style = MaterialTheme.typography.titleMedium)
                Text(teacher.email, style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            }
            NavRow("المواقع (العناوين)", onOpenLocations, Modifier.testTag("row_locations"))
            NavRow("النسخ الاحتياطي المشفّر", onOpenBackup, Modifier.testTag("row_backup"))
            Column(Modifier.weight(1f)) {}
            AppOutlinedButton(
                text = stringResource(R.string.logout),
                onClick = { confirming = true },
                color = AppColors.LateFg,
                modifier = Modifier.testTag("logout_button"),
            )
        }
    }
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.logout),
            body = stringResource(R.string.logout_confirm_body),
            onConfirm = { confirming = false; onSignOut() },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun NavRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text, style = MaterialTheme.typography.titleMedium)
            Text("›", color = AppColors.TextMuted)
        }
    }
}
