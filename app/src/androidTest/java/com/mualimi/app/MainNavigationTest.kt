package com.mualimi.app

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.main.MainDestination
import com.mualimi.app.presentation.main.MainShell
import com.mualimi.app.presentation.theme.MualimiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MainNavigationTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var nav: TestNavHostController
    private var signedOut = false
    private val teacher = Teacher("u1", "حذيفة", "hodhaifa@gmail.com", null, "الرياضيات")

    @Before fun setUp() {
        rule.setContent {
            nav = TestNavHostController(LocalContext.current).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            MualimiTheme { MainShell(teacher, onSignOut = { signedOut = true }, navController = nav) }
        }
    }

    @Test fun startsOnHome() {
        rule.runOnIdle { assertEquals(MainDestination.Home.route, nav.currentDestination?.route) }
    }

    @Test fun everyBottomTabNavigatesToItsDestination() {
        MainDestination.entries.forEach { dest ->
            rule.onNodeWithTag("nav_${dest.route}").performClick()
            rule.runOnIdle { assertEquals(dest.route, nav.currentDestination?.route) }
        }
    }

    @Test fun logoutAsksForConfirmationThenSignsOut() {
        rule.onNodeWithTag("nav_settings").performClick()
        rule.onNodeWithTag("logout_button").performClick()
        rule.runOnIdle { assertTrue(!signedOut) }
        rule.onNodeWithText("تأكيد").performClick()
        rule.runOnIdle { assertTrue(signedOut) }
    }
}
