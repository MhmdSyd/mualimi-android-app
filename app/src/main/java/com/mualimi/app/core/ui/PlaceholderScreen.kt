package com.mualimi.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mualimi.app.R
import com.mualimi.app.presentation.theme.AppColors

/** Integration-ready placeholder: approved header + "قيد التطوير" body. */
@Composable
fun PlaceholderScreen(title: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        AppHeader(title)
        Box(Modifier.weight(1f).fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyState(
                title = stringResource(R.string.placeholder_title),
                body = stringResource(R.string.placeholder_body),
            )
        }
    }
}
