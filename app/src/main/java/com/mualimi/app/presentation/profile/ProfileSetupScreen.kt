package com.mualimi.app.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.presentation.theme.AppColors

@Composable
fun ProfileSetupScreen(viewModel: ProfileSetupViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().imePadding()) {
        AppHeader(stringResource(R.string.setup_title))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (s.photoUrl != null || s.email.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsyncImage(
                        model = s.photoUrl,
                        contentDescription = stringResource(R.string.profile_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(AppColors.Tint),
                    )
                    Text(s.email, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted)
                }
            }
            AppTextField(stringResource(R.string.field_name), s.name, viewModel::onNameChange, errorText = s.nameError?.let { stringResource(it) })
            AppTextField(stringResource(R.string.field_subject), s.subject, viewModel::onSubjectChange, errorText = s.subjectError?.let { stringResource(it) })
            AppTextField(stringResource(R.string.field_phone), s.phone, viewModel::onPhoneChange, errorText = s.phoneError?.let { stringResource(it) }, keyboardType = KeyboardType.Phone, ltr = true)
            AppTextField(stringResource(R.string.field_meeting_link), s.meetingLink, viewModel::onMeetingLinkChange, keyboardType = KeyboardType.Uri, ltr = true)
            if (s.generalError != null) ErrorBanner(stringResource(s.generalError!!))
        }
        AppButton(
            text = stringResource(R.string.save_and_continue),
            onClick = viewModel::onSave,
            loading = s.isSaving,
            modifier = Modifier.navigationBarsPadding().padding(16.dp),
        )
    }
}
