package com.mualimi.app.presentation.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
 * Account card + logout (with confirmation) as in the approved design.
 * TODO(integration): notifications, saved meeting links and profile editing rows.
 */
@Composable
fun SettingsScreen(teacher: Teacher, onSignOut: () -> Unit, extraSections: @Composable () -> Unit = {}) {
    var confirming by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        AppHeader(stringResource(R.string.nav_settings))
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                Text(stringResource(R.string.home_greeting, teacher.name), style = MaterialTheme.typography.titleMedium)
                Text(teacher.email, style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { extraSections() }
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
