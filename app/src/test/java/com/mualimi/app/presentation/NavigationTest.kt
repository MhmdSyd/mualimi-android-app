package com.mualimi.app.presentation

import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.fakes.TestData
import com.mualimi.app.presentation.main.MainDestination
import com.mualimi.app.presentation.navigation.Routes
import com.mualimi.app.presentation.navigation.toRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {
    @Test fun `session states map to the right top level route`() {
        assertEquals(Routes.SPLASH, SessionState.Loading.toRoute())
        assertEquals(Routes.LOGIN, SessionState.SignedOut.toRoute())
        assertEquals(Routes.PROFILE_SETUP, SessionState.NeedsProfile(TestData.googleUser).toRoute())
        assertEquals(Routes.MAIN, SessionState.SignedIn(TestData.teacher).toRoute())
    }

    @Test fun `bottom navigation has the five approved destinations in order`() {
        assertEquals(listOf("home", "schedule", "students", "payments", "settings"), MainDestination.entries.map { it.route })
    }
}
