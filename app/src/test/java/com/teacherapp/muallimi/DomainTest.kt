package com.teacherapp.muallimi

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DomainTest {
    private val dir = File("../parity")
    private val v by lazy { JSONObject(File(dir, "vectors.json").readText()) }

    @Test fun monthlyStatusMatchesJs() = assertEquals(0, ParityChecks.monthly(v))
    @Test fun monthSummaryMatchesJs() = assertEquals(0, ParityChecks.summary(v))
    @Test fun eventsMatchJs() = assertEquals(0, ParityChecks.events(v))
    @Test fun cryptoMatchesJs() = assertEquals(0, ParityChecks.crypto(dir))
    @Test fun scheduleTextMatchesJs() = assertEquals(0, SchedChecks.run(dir))
    @Test fun reminderLogicMatchesJs() = assertEquals(0, ReminderChecks.run(dir))
    @Test fun scenarios() = assertEquals(0, ScenarioChecks.run())
}
