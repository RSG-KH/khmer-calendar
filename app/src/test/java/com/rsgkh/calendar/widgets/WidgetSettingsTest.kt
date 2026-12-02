// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.Accent
import com.rsgkh.calendar.data.AppPreferences
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.CustomEvent
import com.rsgkh.calendar.data.CustomEventRepository
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.FontScale
import com.rsgkh.calendar.data.ThemeMode
import com.rsgkh.calendar.data.TodayTimeZone
import com.rsgkh.calendar.domain.ZodiacSign
import com.rsgkh.calendar.ui.accentColor
import com.rsgkh.calendar.ui.weekdayNameColor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetSettingsTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun dailyWidgetListsKeepPersonalEventsFirstInBothLanguagesAndPrivacyModes() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val date = LocalDate.of(2026, 10, 10)
        val events = (-1L..1L).flatMap { offset ->
            listOf(9, 7).map { hour ->
                CustomEvent(id = "widget-order-$offset-$hour", title = "Personal $hour",
                    date = date.plusDays(offset), time = LocalTime.of(hour, 0))
            }
        }
        try {
            CustomEventRepository(context).use { repository -> events.forEach(repository::save) }
            for (khmer in listOf(false, true)) for (private in listOf(false, true)) {
                preferences.write(original.copy(khmer = khmer, todayTimeZone = TodayTimeZone.CAMBODIA,
                    widgetShowPersonal = true, widgetHidePersonalDetails = private,
                    widgetShowHolidays = true, widgetShowObservances = true,
                    showObservances = true, showHolyDaysInEvents = true))
                val snapshot = WidgetDataSource.load(context, now = Instant.parse("2026-10-10T05:00:00Z"))
                assertTrue(snapshot.current.items.any { it.kind == EventKind.HOLIDAY })
                for (day in listOf(snapshot.yesterday, snapshot.current, snapshot.tomorrow)) {
                    val personal = day.items.takeWhile { it.kind == EventKind.CUSTOM }
                    assertTrue(day.items.drop(personal.size).none { it.kind == EventKind.CUSTOM })
                    if (private) {
                        assertEquals(1, personal.size)
                        assertEquals(2, personal.single().representedEvents)
                        assertNull(personal.single().time)
                        assertNull(personal.single().eventId)
                    } else {
                        val expected = events.filter { it.date == day.date }.sortedBy { it.time }
                        assertEquals(expected.map { "custom:${it.id}" }, personal.map { it.eventId })
                    }
                }
            }
        } finally {
            CustomEventRepository(context).use { repository -> events.forEach { repository.delete(it.id) } }
            preferences.write(original)
        }
    }

    @Test fun monthSnapshotIncludesPersonalMarkersAndAdjacentDaysAcrossYearBoundaries() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val event = CustomEvent(title = "Boundary series", date = LocalDate.of(2026, 12, 1), time = LocalTime.NOON,
            repeat = com.rsgkh.calendar.domain.EventRepeat(com.rsgkh.calendar.domain.RepeatFrequency.DAYS,
                LocalDate.of(2027, 2, 1), interval = 1))
        try {
            preferences.write(original.copy(todayTimeZone = TodayTimeZone.CAMBODIA, widgetShowPersonal = true))
            CustomEventRepository(context).use { it.save(event) }
            for (now in listOf(Instant.parse("2026-12-31T08:00:00Z"), Instant.parse("2027-01-01T08:00:00Z"))) {
                val snapshot = WidgetDataSource.load(context, now = now, includeMonth = true)
                assertEquals(31, snapshot.monthDays.size)
                assertTrue(snapshot.monthDays.all { it.hasPersonal })
                for (day in listOf(snapshot.yesterday, snapshot.current, snapshot.tomorrow)) {
                    assertTrue("Missing series on ${day.date}", day.items.any { it.eventId == "custom:${event.id}@${day.date}" })
                }
            }
        } finally {
            CustomEventRepository(context).use { it.delete(event.id) }
            preferences.write(original)
        }
    }

    @Test fun globalObservanceChoiceOverridesWidgetChoiceAndRestoresIt() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val observanceDate = (1..30).map { LocalDate.of(2026, 9, it) }
            .first { date -> com.rsgkh.calendar.data.EventRepository.forDate(date).any { it.kind == EventKind.OBSERVANCE } }
        val now = observanceDate.atTime(15, 0).atZone(com.rsgkh.calendar.data.CAMBODIA_ZONE).toInstant()
        try {
            val enabled = original.copy(khmer = false, todayTimeZone = TodayTimeZone.CAMBODIA,
                widgetShowObservances = true, showObservances = true)
            preferences.write(enabled)
            val visible = WidgetDataSource.load(context, now = now, includeMonth = true)
            assertTrue(visible.current.items.any { it.kind == EventKind.OBSERVANCE })
            assertTrue(visible.monthDays.first { it.date == observanceDate }.hasObservance)
            preferences.write(enabled.copy(showObservances = false))
            val hidden = WidgetDataSource.load(context, now = now, includeMonth = true)
            assertFalse(hidden.current.items.any { it.kind == EventKind.OBSERVANCE })
            assertFalse(hidden.monthDays.any { it.hasObservance })
            assertTrue(preferences.read().widgetShowObservances)
            preferences.write(enabled)
            assertTrue(WidgetDataSource.load(context, now = now).current.items.any { it.kind == EventKind.OBSERVANCE })
        } finally {
            preferences.write(original)
        }
    }

    @Test fun savedWidgetChoicesControlSnapshotAndHolidayVisibility() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val now = Instant.parse("2026-09-24T08:00:00Z")
        try {
            val hiddenSettings = original.copy(
                khmer = false, theme = ThemeMode.DARK, accent = Accent.ROSE,
                todayTimeZone = TodayTimeZone.CAMBODIA,
                widgetFontScale = FontScale.PERCENT_150,
                widgetShowPersonal = false, widgetShowHolidays = false,
                widgetShowObservances = false, showHolyDaysInEvents = false,
            )
            preferences.write(hiddenSettings)
            val hidden = WidgetDataSource.load(context, now = now, includeMonth = true)
            assertEquals(hiddenSettings, hidden.settings)
            assertEquals(LocalDate.of(2026, 9, 24), hidden.today)
            assertNull(hidden.holidayTitle)
            assertTrue(hidden.current.items.isEmpty())
            assertTrue(hidden.isPublicHoliday)
            assertTrue(WidgetPolicy.isTodayHoliday(hidden))
            assertFalse(hidden.monthDays.any { it.hasHoliday || it.hasObservance || it.hasPersonal })

            preferences.write(hiddenSettings.copy(widgetShowHolidays = true))
            val visible = WidgetDataSource.load(context, now = now, includeMonth = true)
            assertNotNull(visible.holidayTitle)
            assertTrue(visible.isPublicHoliday)
            assertTrue(WidgetPolicy.isTodayHoliday(visible))
            assertTrue(visible.current.items.any { it.kind == EventKind.HOLIDAY })
            assertTrue(visible.monthDays.first { it.dayNumber == 24 }.hasHoliday)
        } finally {
            preferences.write(original)
        }
    }

    @Test fun paletteUsesAppearanceThemeAndAccent() {
        val light = NativeWidgetPalette(AppSettings(theme = ThemeMode.LIGHT, accent = Accent.AMBER))
        val dark = NativeWidgetPalette(AppSettings(theme = ThemeMode.DARK, accent = Accent.AMBER))
        assertEquals(accentColor(Accent.AMBER, false).toArgb(), light.accent.resolve(context))
        assertEquals(accentColor(Accent.AMBER, true).toArgb(), dark.accent.resolve(context))
        assertEquals(accentColor(Accent.AMBER, false).copy(alpha = 0.20f).toArgb(), light.todayCell.resolve(context))
        assertEquals(accentColor(Accent.AMBER, true).copy(alpha = 0.20f).toArgb(), dark.todayCell.resolve(context))
        assertFalse(light.background.resolve(context) == dark.background.resolve(context))
    }

    @Test fun widgetWeekdayLabelsFollowCalendarColorSettings() {
        val colored = NativeWidgetPalette(AppSettings(theme = ThemeMode.LIGHT,
            highlightWeekdayNames = true, highlightSunday = false))
        assertEquals(weekdayNameColor(DayOfWeek.MONDAY, false).toArgb(),
            colored.weekdayLabelColor(DayOfWeek.MONDAY).resolve(context))
        assertEquals(weekdayNameColor(DayOfWeek.SUNDAY, false).toArgb(),
            colored.weekdayLabelColor(DayOfWeek.SUNDAY).resolve(context))

        val sundayOnly = NativeWidgetPalette(AppSettings(theme = ThemeMode.DARK,
            highlightWeekdayNames = false, highlightSunday = true))
        assertEquals(sundayOnly.secondary.resolve(context),
            sundayOnly.weekdayLabelColor(DayOfWeek.MONDAY).resolve(context))
        assertEquals(sundayOnly.holiday.resolve(context),
            sundayOnly.weekdayLabelColor(DayOfWeek.SUNDAY).resolve(context))

        val plain = NativeWidgetPalette(AppSettings(theme = ThemeMode.LIGHT,
            highlightWeekdayNames = false, highlightSunday = false))
        assertEquals(plain.secondary.resolve(context),
            plain.weekdayLabelColor(DayOfWeek.SUNDAY).resolve(context))
    }

    @Test fun westernZodiacNameStaysEnglishInKhmerMode() {
        assertEquals("Virgo ♍️", WidgetStrings(context, false).zodiac(ZodiacSign.VIRGO))
        assertEquals("Virgo ♍️", WidgetStrings(context, true).zodiac(ZodiacSign.VIRGO))
        assertEquals("Libra ♎️", WidgetStrings(context, true).zodiac(ZodiacSign.LIBRA))
    }

    @Test fun languageChangeIsReadForAFreshProductivitySnapshot() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val date = Instant.parse("2026-09-24T08:00:00Z")
        try {
            val settings = original.copy(
                khmer = false, todayTimeZone = TodayTimeZone.CAMBODIA,
                widgetShowHolidays = true, widgetShowPersonal = false,
                widgetShowObservances = false, showHolyDaysInEvents = false,
            )
            preferences.write(settings)
            val english = WidgetDataSource.load(context, now = date)
            preferences.write(settings.copy(khmer = true))
            val khmer = WidgetDataSource.load(context, now = date)

            assertFalse(english.settings.khmer)
            assertTrue(khmer.settings.khmer)
            assertNotNull(english.holidayTitle)
            assertNotNull(khmer.holidayTitle)
            assertNotEquals(english.holidayTitle, khmer.holidayTitle)
            assertEquals("Today", WidgetStrings(context, english.settings.khmer)(R.string.widget_today_heading))
            assertEquals("ថ្ងៃនេះ", WidgetStrings(context, khmer.settings.khmer)(R.string.widget_today_heading))
        } finally {
            preferences.write(original)
        }
    }

    @Test fun plannerReadsTwentyNineDaysAndRespectsTimezonePrivacyAndWidgetFilters() {
        val preferences = AppPreferences(context)
        val original = preferences.read()
        val event = CustomEvent(id = "planner-widget-test", title = "Breakfast meeting",
            date = LocalDate.of(2026, 1, 15), time = LocalTime.of(7, 15))
        CustomEventRepository(context).use { it.save(event) }
        val now = Instant.parse("2026-01-14T17:30:00Z") // 00:30 on Jan 15 in Cambodia.
        try {
            val settings = original.copy(khmer = false, todayTimeZone = TodayTimeZone.CAMBODIA,
                widgetShowPersonal = true, widgetHidePersonalDetails = false,
                widgetShowHolidays = false, widgetShowObservances = false,
                showHolyDaysInEvents = false)
            preferences.write(settings)
            val visible = WidgetDataSource.load(context, now = now, includePlanner = true)
            assertEquals(LocalDate.of(2026, 1, 15), visible.today)
            assertEquals(29, visible.plannerDays.size)
            assertEquals(LocalDate.of(2026, 1, 1), visible.plannerDays.first().date)
            assertEquals(LocalDate.of(2026, 1, 29), visible.plannerDays.last().date)
            val item = visible.plannerDays[14].items.single { it.eventId == "custom:planner-widget-test" }
            assertEquals("7:15", item.time)
            assertEquals("Breakfast meeting", item.title)

            preferences.write(settings.copy(widgetHidePersonalDetails = true))
            val private = WidgetDataSource.load(context, now = now, includePlanner = true)
            assertTrue(private.plannerDays[14].items.none { it.title.contains("Breakfast") || it.time == "7:15" })
            assertTrue(private.plannerDays[14].items.any { it.kind == EventKind.CUSTOM && it.eventId == null })

            preferences.write(settings.copy(widgetShowPersonal = false))
            val hidden = WidgetDataSource.load(context, now = now, includePlanner = true)
            assertTrue(hidden.plannerDays.all { it.items.none { item -> item.kind == EventKind.CUSTOM } })
        } finally {
            CustomEventRepository(context).use { it.delete(event.id) }
            preferences.write(original)
        }
    }
}
