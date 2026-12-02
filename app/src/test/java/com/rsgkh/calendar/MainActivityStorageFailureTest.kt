// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.data.AppPreferences
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.CustomEvent
import com.rsgkh.calendar.data.CustomEventRepository
import com.rsgkh.calendar.data.ThemeMode
import com.rsgkh.calendar.data.TodayTimeZone
import com.rsgkh.calendar.i18n.L
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityStorageFailureTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val settings = AppSettings(khmer = false, theme = ThemeMode.LIGHT,
        widgetsEnabled = false, notificationsEnabled = false, todayTimeZone = TodayTimeZone.CAMBODIA)
    private lateinit var database: File

    private val storage = object : ExternalResource() {
        override fun before() {
            AppPreferences(context).write(settings)
            database = context.getDatabasePath("custom-events.db")
            assertFalse("Expected an isolated test database path", database.exists())
            assertTrue(database.parentFile!!.isDirectory || database.parentFile!!.mkdirs())
            // SQLite cannot open a directory as a database: exercise a real
            // CANTOPEN at activity startup rather than a substituted loader.
            assertTrue(database.mkdir())
        }

        override fun after() {
            if (database.isDirectory) {
                assertTrue("Only the empty test obstruction may be removed", database.delete())
            } else if (database.exists()) {
                assertTrue(context.deleteDatabase(database.name))
            }
        }
    }
    private val compose = createAndroidComposeRule<MainActivity>()

    // Storage must be obstructed before the rule creates the real MainActivity.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(storage).around(compose)

    @Test fun startupOpenFailureKeepsCalendarUsableAndRetryLoadsTheOriginalEvent() {
        val message = L.text("personal_events.unavailable", false)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.retry", false)).assertIsDisplayed()
        compose.onNodeWithTag("month-grid").assertIsDisplayed()
        val today = settings.todayTimeZone.today()
        val anotherDay = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        compose.onNodeWithTag("calendar-cell-$anotherDay").performClick().assertIsSelected()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNode(hasText("Close") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        assertTrue("A failed open must preserve the database path", database.isDirectory)
        assertTrue("A failed open must not write into the obstruction", database.listFiles()!!.isEmpty())

        // Remove only this test's empty obstruction, then restore readable
        // storage containing an existing event with its original details.
        assertTrue(database.delete())
        val original = CustomEvent(id = "original-personal-event", title = "Original family appointment",
            date = today, time = LocalTime.of(9, 45), notes = "Preserve these original notes",
            reminderMinutesBefore = 30)
        val saved = CustomEventRepository(context).use { repository ->
            repository.save(original)
            repository.all().single()
        }

        compose.onNodeWithText(L.text("ui.retry", false)).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("calendar-mark-$today-custom", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(message).assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.retry", false)).assertDoesNotExist()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-search").performTextInput(original.title)
        compose.onNode(hasText(original.title) and !hasSetTextAction()).assertIsDisplayed().performClick()
        val dialogTitle = hasText(original.title) and hasAnyAncestor(isDialog())
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(dialogTitle).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(dialogTitle).assertIsDisplayed()
        compose.onNode(hasText("09:45", substring = true) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithText(original.notes).performScrollTo().assertIsDisplayed()
        CustomEventRepository(context).use { assertEquals(saved, it.all().single()) }
    }
}
