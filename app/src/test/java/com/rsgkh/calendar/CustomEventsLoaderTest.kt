// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.os.Looper
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.rsgkh.calendar.data.CustomEvent
import com.rsgkh.calendar.ui.CustomEventsState
import com.rsgkh.calendar.ui.rememberCustomEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class CustomEventsLoaderTest {
    @get:Rule val compose = createComposeRule()

    private fun savedEvent() = CustomEvent(
        id = "preserved-event",
        title = "Family appointment",
        date = LocalDate.of(2027, 4, 12),
        time = LocalTime.of(9, 45),
        notes = "Keep these notes",
        zoneId = "Europe/Brussels",
        offsetSeconds = 7200,
        reminderMinutesBefore = 30,
    )

    /** Keeps an actual IO read pending without blocking the Compose/main thread. */
    private class ReadAttempt(private val result: () -> List<CustomEvent>) {
        val started = CountDownLatch(1)
        val released = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val ranOnMain = AtomicBoolean(false)

        fun read(): List<CustomEvent> {
            ranOnMain.set(Thread.currentThread() === Looper.getMainLooper().thread)
            started.countDown()
            return try {
                assertTrue("Test did not release the pending read", released.await(5, TimeUnit.SECONDS))
                result()
            } finally {
                finished.countDown()
            }
        }
    }

    private fun awaitStarted(attempt: ReadAttempt) {
        // A revision change must be applied before polling a background latch;
        // waitUntil alone does not flush pending snapshot/recomposition work.
        compose.waitForIdle()
        compose.waitUntil(timeoutMillis = 5_000) { attempt.started.count == 0L }
        assertFalse("Personal-event storage was read on the main thread", attempt.ranOnMain.get())
    }

    @Test fun initialOpenFailureIsUnavailableAndRetryRestoresTheSavedEvent() {
        val event = savedEvent()
        val attempts = listOf(
            ReadAttempt { throw SQLiteCantOpenDatabaseException("Storage temporarily unavailable") },
            ReadAttempt { listOf(event) },
        )
        val reads = AtomicInteger()
        val revision = mutableStateOf(0)
        lateinit var state: State<CustomEventsState>
        try {
            compose.setContent {
                state = rememberCustomEvents(revision.value) { attempts[reads.getAndIncrement()].read() }
            }
            awaitStarted(attempts[0])
            compose.runOnIdle {
                assertNull(state.value.events)
                assertFalse(state.value.unavailable)
            }

            attempts[0].released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.unavailable }
            compose.runOnIdle { assertNull(state.value.events) }

            compose.runOnIdle { revision.value++ }
            awaitStarted(attempts[1])
            compose.runOnIdle {
                assertNull(state.value.events)
                assertFalse("Retry must clear the previous failure", state.value.unavailable)
            }
            attempts[1].released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.events != null }
            compose.runOnIdle {
                assertEquals(listOf(event), state.value.events)
                assertFalse(state.value.unavailable)
                assertEquals(2, reads.get())
            }
        } finally {
            attempts.forEach { it.released.countDown() }
        }
    }

    @Test fun failedRefreshRetainsTheLastSuccessUntilALaterRetrySucceeds() {
        val event = savedEvent()
        val updated = event.copy(notes = "Updated after storage became available")
        val attempts = listOf(
            ReadAttempt { listOf(event) },
            ReadAttempt { throw SQLiteCantOpenDatabaseException("Storage temporarily unavailable") },
            ReadAttempt { listOf(updated) },
        )
        val reads = AtomicInteger()
        val revision = mutableStateOf(0)
        lateinit var state: State<CustomEventsState>
        try {
            compose.setContent {
                state = rememberCustomEvents(revision.value) { attempts[reads.getAndIncrement()].read() }
            }
            awaitStarted(attempts[0])
            attempts[0].released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.events != null }

            compose.runOnIdle { revision.value++ }
            awaitStarted(attempts[1])
            compose.runOnIdle { assertEquals(listOf(event), state.value.events) }
            attempts[1].released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.unavailable }
            compose.runOnIdle { assertEquals(listOf(event), state.value.events) }

            compose.runOnIdle { revision.value++ }
            awaitStarted(attempts[2])
            compose.runOnIdle {
                assertEquals(listOf(event), state.value.events)
                assertFalse("Retry must clear the previous failure", state.value.unavailable)
            }
            attempts[2].released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.events == listOf(updated) }
            compose.runOnIdle {
                assertFalse(state.value.unavailable)
                assertEquals(3, reads.get())
            }
        } finally {
            attempts.forEach { it.released.countDown() }
        }
    }

    @Test fun successfulEmptyDatabaseIsDistinctFromAnUnloadedOrUnavailableDatabase() {
        val attempt = ReadAttempt { emptyList() }
        lateinit var state: State<CustomEventsState>
        try {
            compose.setContent { state = rememberCustomEvents(0, attempt::read) }
            awaitStarted(attempt)
            compose.runOnIdle {
                assertNull(state.value.events)
                assertFalse(state.value.unavailable)
            }
            attempt.released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { state.value.events != null }
            compose.runOnIdle {
                assertEquals(emptyList<CustomEvent>(), state.value.events)
                assertFalse(state.value.unavailable)
            }
        } finally {
            attempt.released.countDown()
        }
    }

    @Test fun disposingTheLoaderDoesNotPublishAPendingReadAfterItCompletes() {
        val attempt = ReadAttempt { listOf(savedEvent()) }
        val visible = mutableStateOf(true)
        lateinit var disposedState: State<CustomEventsState>
        try {
            compose.setContent {
                if (visible.value) disposedState = rememberCustomEvents(0, attempt::read)
            }
            awaitStarted(attempt)
            compose.runOnIdle { visible.value = false }
            compose.waitForIdle()
            attempt.released.countDown()
            compose.waitUntil(timeoutMillis = 5_000) { attempt.finished.count == 0L }
            compose.waitForIdle()
            compose.runOnIdle {
                assertNull("A disposed loader published its late result", disposedState.value.events)
                assertFalse(disposedState.value.unavailable)
            }
        } finally {
            attempt.released.countDown()
        }
    }
}
