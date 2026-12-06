package com.mualimi.app.presentation.features.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mualimi.app.R
import com.mualimi.app.core.ui.PlaceholderScreen
import com.mualimi.app.domain.model.Teacher

/** TODO(integration): dashboard (today's lectures, payment overview). Greeting matches the design. */
@Composable
fun HomeScreen(teacher: Teacher) {
    PlaceholderScreen(title = stringResource(R.string.home_greeting, teacher.name))
}
