package com.mualimi.app

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.mualimi.app.presentation.login.LoginContent
import com.mualimi.app.presentation.login.LoginTags
import com.mualimi.app.presentation.login.LoginUiState
import com.mualimi.app.presentation.theme.MualimiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun teacherTabEnabled_studentTabDisabled() {
        rule.setContent { MualimiTheme { LoginContent(LoginUiState(), onGoogleClick = {}) } }
        rule.onNodeWithTag(LoginTags.TabTeacher).assertIsEnabled()
        rule.onNodeWithTag(LoginTags.TabStudent).assertIsNotEnabled()
    }

    @Test fun googleButtonInvokesCallback() {
        var clicked = false
        rule.setContent { MualimiTheme { LoginContent(LoginUiState(), onGoogleClick = { clicked = true }) } }
        rule.onNodeWithTag(LoginTags.GoogleButton).performClick()
        assertTrue(clicked)
    }

    @Test fun googleButtonDisabledWhileLoading() {
        rule.setContent { MualimiTheme { LoginContent(LoginUiState(isLoading = true), onGoogleClick = {}) } }
        rule.onNodeWithTag(LoginTags.GoogleButton).assertIsNotEnabled()
    }
}
