// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.data.AppPreferences
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.CustomEvent
import com.rsgkh.calendar.data.CustomEventRepository
import com.rsgkh.calendar.data.TodayTimeZone
import com.rsgkh.calendar.notifications.EventNotifications
import com.rsgkh.calendar.notifications.EventReminderReceiver
import com.rsgkh.calendar.notifications.ReminderPlanner
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class ReminderStorageFailureTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val now = Instant.parse("2026-09-23T21:59:00Z")
    private val settings = AppSettings(notificationsEnabled = true, khmer = false,
        pushHolidays = false, pushObservances = false, pushHolyDays = false,
        todayTimeZone = TodayTimeZone.CAMBODIA, repeatHours = 0)
    private val event = CustomEvent(id = "preserved", title = "Saved appointment",
        date = LocalDate.of(2026, 9, 24), time = LocalTime.of(9, 0))

    private fun seedAlarm() {
        AppPreferences(context).write(settings)
        CustomEventRepository(context).use { it.save(event, now) }
        EventNotifications.reschedule(context, now)
    }

    private fun makeStorageUnreadable() {
        // A future schema fails in SQLiteOpenHelper.onDowngrade without corrupting
        // the file or invoking Android's destructive corruption recovery.
        SQLiteDatabase.openDatabase(context.getDatabasePath("custom-events.db").absolutePath,
            null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 5 }
    }

    private fun scheduledIntent(): PendingIntent = checkNotNull(
        PendingIntent.getBroadcast(context, 0,
            Intent(context, EventReminderReceiver::class.java).setAction(EventNotifications.ACTION_FIRE),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
    )

    @Test fun failedStorageOpenPreservesExistingAlarmExtrasAndSchedulingState() {
        seedAlarm()
        val alarm = Shadows.shadowOf(context.getSystemService(AlarmManager::class.java))
        val previous = alarm.scheduledAlarms.single()
        val previousIntent = scheduledIntent()
        val expectedAt = previous.triggerAtMs
        val state = context.getSharedPreferences("reminder-state", Context.MODE_PRIVATE)
        val previousState = state.all.toMap()
        assertEquals(expectedAt, Shadows.shadowOf(previousIntent).savedIntent.getLongExtra("at", -1))
        makeStorageUnreadable()

        assertThrows(SQLiteException::class.java) {
            EventNotifications.reschedule(context, now.plusSeconds(30))
        }

        val remaining = alarm.scheduledAlarms.single()
        val remainingIntent = scheduledIntent()
        assertSame(previous, remaining)
        assertSame(previousIntent, remainingIntent)
        assertEquals(expectedAt, remaining.triggerAtMs)
        assertEquals(expectedAt, Shadows.shadowOf(remainingIntent).savedIntent.getLongExtra("at", -1))
        assertEquals(previousState, state.all)
        SQLiteDatabase.openDatabase(context.getDatabasePath("custom-events.db").absolutePath,
            null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            assertEquals(5, db.version)
            db.rawQuery("SELECT title FROM events WHERE id = ?", arrayOf(event.id)).use {
                assertTrue(it.moveToFirst())
                assertEquals(event.title, it.getString(0))
            }
            db.version = 4
        }
        CustomEventRepository(context).use { assertEquals(event.id, it.all().single().id) }
    }

    @Test fun disablingNotificationsCancelsEvenWhenStorageCannotOpen() {
        seedAlarm()
        makeStorageUnreadable()
        AppPreferences(context).write(settings.copy(notificationsEnabled = false))

        EventNotifications.reschedule(context, now)

        assertTrue(Shadows.shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
        assertFalse(context.getSharedPreferences("reminder-state", Context.MODE_PRIVATE).contains("scheduled"))
        CustomEventRepository(context).use { repository ->
            assertThrows(SQLiteException::class.java) { repository.all() }
        }
    }

    @Test fun revokedNotificationAccessCancelsEvenWhenStorageCannotOpen() {
        seedAlarm()
        makeStorageUnreadable()
        Shadows.shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)

        EventNotifications.reschedule(context, now)

        assertTrue(Shadows.shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
        assertFalse(context.getSharedPreferences("reminder-state", Context.MODE_PRIVATE).contains("scheduled"))
        CustomEventRepository(context).use { repository ->
            assertThrows(SQLiteException::class.java) { repository.all() }
        }
    }

    @Test fun builtInRemindersDoNotOpenStorageWhenCustomPushIsDisabled() {
        seedAlarm()
        makeStorageUnreadable()
        val builtInOnly = settings.copy(pushCustomEvents = false, pushHolidays = true)
        AppPreferences(context).write(builtInOnly)
        val expected = ReminderPlanner.next(now, builtInOnly, emptyList())!!

        EventNotifications.reschedule(context, now)

        val alarm = Shadows.shadowOf(context.getSystemService(AlarmManager::class.java))
        assertEquals(expected.at.toEpochMilli(), alarm.scheduledAlarms.single().triggerAtMs)
        EventNotifications.deliver(context, expected.at.toEpochMilli(), expected.at)
        assertEquals(1, context.getSystemService(NotificationManager::class.java).activeNotifications.size)
        CustomEventRepository(context).use { repository ->
            assertThrows(SQLiteException::class.java) { repository.all() }
        }
    }
}
