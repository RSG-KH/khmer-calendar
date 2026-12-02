// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import android.database.sqlite.SQLiteCantOpenDatabaseException
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.CustomEvent
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.EventRepository
import com.rsgkh.calendar.data.ThemeMode
import com.rsgkh.calendar.data.TodayTimeZone
import com.rsgkh.calendar.i18n.L
import com.rsgkh.calendar.ui.CalendarApp
import com.rsgkh.calendar.widgets.WidgetEventRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class PersonalEventRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    private val date = LocalDate.of(2026, 9, 24)
    private val event = CustomEvent("existing-event", "Preserved personal event", date, LocalTime.NOON)
    private val settings = AppSettings(khmer = false, theme = ThemeMode.LIGHT, todayTimeZone = TodayTimeZone.CAMBODIA)

    @Test fun unavailableEventsKeepRetryVisibleAcrossImmediateFailuresAndLanguageChanges() {
        val unavailable = mutableStateOf(true)
        val khmer = mutableStateOf(false)
        var retries = 0
        compose.setContent {
            CalendarApp(settings.copy(khmer = khmer.value), date,
                customEventsLoaded = false,
                customEventsUnavailable = unavailable.value,
                // Keep the same unavailable state to model an immediate failed retry.
                onRetryCustomEvents = { retries++ }) { }
        }

        compose.onNodeWithTag("month-grid").assertIsDisplayed()
        compose.onNodeWithText(L.text("personal_events.unavailable", false)).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(60_000)
        compose.onNodeWithText(L.text("personal_events.unavailable", false)).assertIsDisplayed()
        repeat(2) {
            compose.onNodeWithText(L.text("ui.retry", false)).performClick()
            compose.waitForIdle()
            assertEquals(it + 1, retries)
            compose.onNodeWithText(L.text("personal_events.unavailable", false)).assertIsDisplayed()
        }

        compose.onNodeWithText("Events").performClick()
        val retryBounds = compose.onNodeWithText(L.text("ui.retry", false)).getUnclippedBoundsInRoot()
        val addBounds = compose.onNodeWithTag("add-event").getUnclippedBoundsInRoot()
        assertTrue("Retry snackbar overlapped the add-event FAB", retryBounds.bottom <= addBounds.top)
        compose.onNodeWithTag("events-scroll").performScrollToIndex(5)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTag("search-events-fab").fetchSemanticsNodes().isNotEmpty()
        }
        val scrolledRetryBounds = compose.onNodeWithText(L.text("ui.retry", false)).getUnclippedBoundsInRoot()
        val searchBounds = compose.onNodeWithTag("search-events-fab").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Retry snackbar overlapped the search-events FAB", scrolledRetryBounds.bottom <= searchBounds.top)

        compose.runOnIdle { khmer.value = true }
        compose.onNodeWithText(L.text("personal_events.unavailable", false)).assertDoesNotExist()
        compose.onNodeWithText(L.text("personal_events.unavailable", true)).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.retry", true)).assertIsDisplayed()
        compose.runOnIdle { unavailable.value = false }
        compose.onNodeWithText(L.text("personal_events.unavailable", true)).assertDoesNotExist()
    }

    @Test fun customWidgetEventWaitsForPersonalEventsBeforeResolvingItsDialog() {
        val loaded = mutableStateOf(false)
        compose.setContent {
            CalendarApp(settings, date,
                customEvents = if (loaded.value) listOf(event) else emptyList(),
                customEventsLoaded = loaded.value,
                openDateRequest = date to 1L,
                openWidgetEventRequest = WidgetEventRequest(date, "custom:${event.id}", 1L)) { }
        }

        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onNode(hasText(event.title) and hasAnyAncestor(isDialog())).assertDoesNotExist()
        compose.runOnIdle { loaded.value = true }
        waitForEventDialog()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onNode(hasText("Close") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
    }

    @Test fun builtInWidgetEventOpensWhilePersonalEventsAreUnavailable() {
        val holiday = EventRepository.forDate(date).first { it.kind == EventKind.HOLIDAY }
        compose.setContent {
            CalendarApp(settings, date,
                customEventsLoaded = false,
                customEventsUnavailable = true,
                openDateRequest = date to 1L,
                openWidgetEventRequest = WidgetEventRequest(date, holiday.id, 1L)) { }
        }

        val dialog = hasText(holiday.title(false)) and hasAnyAncestor(isDialog())
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(dialog).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(dialog).assertIsDisplayed()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onNode(hasText("Close") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText(L.text("personal_events.unavailable", false)).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.retry", false)).assertIsDisplayed()
    }

    @Test fun existingEditorWaitsForLoadedDataAndKeepsItsDraftWhenSavingFails() {
        val loaded = mutableStateOf(true)
        val unavailable = mutableStateOf(false)
        val requestActive = mutableStateOf(true)
        var failSave = true
        var saved: CustomEvent? = null
        compose.setContent {
            CalendarApp(settings, date,
                customEvents = if (loaded.value) listOf(event) else emptyList(),
                customEventsLoaded = loaded.value,
                customEventsUnavailable = unavailable.value,
                onSaveCustom = {
                    if (failSave) throw SQLiteCantOpenDatabaseException("Simulated unavailable storage")
                    saved = it
                },
                openDateRequest = if (requestActive.value) date to 1L else null,
                openWidgetEventRequest = if (requestActive.value) WidgetEventRequest(date, "custom:${event.id}", 1L) else null) { }
        }
        waitForEventDialog()
        compose.runOnIdle { requestActive.value = false }
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithTag("custom-title").assertTextContains(event.title)

        // The saved editing ID can be restored before the repository's first read.
        compose.runOnIdle { loaded.value = false }
        compose.onNodeWithTag("custom-title").assertDoesNotExist()
        compose.onNodeWithText(L.text("personal_events.loading", false)).assertIsDisplayed()
        compose.runOnIdle { unavailable.value = true }
        compose.onNodeWithText(L.text("personal_events.loading", false)).assertDoesNotExist()
        compose.onAllNodesWithText(L.text("personal_events.unavailable", false)).onFirst().assertIsDisplayed()
        compose.runOnIdle { unavailable.value = false; loaded.value = true }
        compose.onNodeWithTag("custom-title").assertTextContains(event.title)
        compose.onNodeWithTag("custom-title").performTextReplacement("Preserved edited draft")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.onNodeWithText(L.text("ui.could_not_save_changes_please_try_again.140b3e", false))
            .assertIsDisplayed()
        compose.onNodeWithTag("custom-title").assertTextContains("Preserved edited draft")
        compose.runOnIdle { failSave = false }
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertEquals(event.id, saved?.id)
        assertEquals("Preserved edited draft", saved?.title)
    }

    private fun waitForEventDialog() {
        val dialog = hasText(event.title) and hasAnyAncestor(isDialog())
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(dialog).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(dialog).assertIsDisplayed()
    }
}
