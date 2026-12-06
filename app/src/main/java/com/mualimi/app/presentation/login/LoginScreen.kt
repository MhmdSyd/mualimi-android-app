package com.mualimi.app.presentation.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.presentation.theme.AppColors

object LoginTags {
    const val TabTeacher = "tab_teacher"
    const val TabStudent = "tab_student"
    const val GoogleButton = "google_button"
}

@Composable
fun LoginScreen(viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LoginContent(state = state, onGoogleClick = { viewModel.onGoogleSignInClick(context) })
}

/** Stateless login UI (approved design). Student tab is visible but disabled (future phase). */
@Composable
fun LoginContent(state: LoginUiState, onGoogleClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).background(AppColors.Primary, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.logo_letter), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp), color = Color.White)
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.login_tagline), style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted, textAlign = TextAlign.Center)

        Row(
            Modifier.fillMaxWidth().background(AppColors.Tint, RoundedCornerShape(12.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).testTag(LoginTags.TabTeacher)
                    .background(AppColors.Primary, RoundedCornerShape(10.dp))
                    .semantics(mergeDescendants = true) { role = Role.Tab; selected = true },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.tab_teacher), style = MaterialTheme.typography.labelLarge, color = Color.White) }
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).testTag(LoginTags.TabStudent).alpha(0.7f)
                    .semantics(mergeDescendants = true) { role = Role.Tab; disabled() },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.tab_student_soon), style = MaterialTheme.typography.labelLarge, color = AppColors.Disabled) }
        }

        AppOutlinedButton(
            text = stringResource(R.string.continue_with_google),
            onClick = onGoogleClick,
            loading = state.isLoading,
            modifier = Modifier.testTag(LoginTags.GoogleButton),
        )
        if (state.errorRes != null) ErrorBanner(stringResource(state.errorRes))
        Text(stringResource(R.string.login_hint), style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted, textAlign = TextAlign.Center)
    }
}
