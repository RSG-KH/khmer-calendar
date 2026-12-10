// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import com.rsgkh.calendar.data.*
import com.rsgkh.calendar.domain.KhmerDateDetails
import com.rsgkh.calendar.i18n.L
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.ui.CalendarApp
import com.rsgkh.calendar.ui.NotificationAccess
import com.rsgkh.calendar.widgets.WidgetEventRequest
import java.time.LocalDate
import java.time.LocalTime
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import android.app.Application
import android.content.Intent
import org.robolectric.Shadows
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class CalendarRenderTest : CalendarUiScenarios() {
    @Test fun englishEventPickersKeepLatinNumericEntry() = checkEventPickerLanguage(false)

    @Test fun khmerEventPickersKeepLatinNumericEntry() = checkEventPickerLanguage(true)

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun khmerPickerWeekdaysFitSmallPhone() = checkEventPickerLanguage(true, FontScale.PERCENT_120)

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun khmerPickerWeekdaysFitLargeText() = checkEventPickerLanguage(true, FontScale.PERCENT_150)

    @Test fun advanceReminderInputValidatesAndSurvivesEditing() = checkAdvanceReminder(false)

    @Test fun khmerAdvanceReminderAcceptsKhmerDigitsAndSurvivesEditing() = checkAdvanceReminder(true)

    @Test @Config(qualifiers = "w411dp-h891dp-port-xhdpi")
    fun astrologyPopupFooterInsetsInPhonePortrait() = checkAstrologyPopupFooterInsets("phone-portrait")

    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun astrologyPopupFooterInsetsInPhoneLandscape() = checkAstrologyPopupFooterInsets("phone-landscape")

    @Test @Config(qualifiers = "w640dp-h320dp-land-xhdpi")
    fun astrologyPopupFooterInsetsInShortLandscape() = checkAstrologyPopupFooterInsets("short-landscape")

    @Test @Config(qualifiers = "sw800dp-w1280dp-h800dp-land-xhdpi")
    fun astrologyPopupFooterInsetsInTabletLandscape() = checkAstrologyPopupFooterInsets("tablet-landscape")

    @Test @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun astrologyPopupFooterInsetsInTabletPortrait() = checkAstrologyPopupFooterInsets("tablet-portrait")

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun recurringEditorFitsSmallKhmerPhone() = checkRepeatLayout(FontScale.PERCENT_120, "phone")

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun recurringEditorFitsLargeKhmerTabletText() = checkRepeatLayout(FontScale.PERCENT_150, "tablet")

    private fun checkRepeatLayout(scale: FontScale, name: String) {
        start(AppSettings(khmer = true, theme = ThemeMode.DARK, fontScale = scale))
        compose.onNodeWithText("ព្រឹត្តិការណ៍").performClick()
        compose.onNodeWithContentDescription(L.text("ui.add_event.bf2f10", true)).performClick()
        compose.onNodeWithTag("custom-title").performTextInput("ស៊េរីសាកល្បង")
        compose.onNodeWithTag("custom-date").performTextReplacement("2026-01-31")
        screenshot("repeat-$name-header-khmer")
        compose.onNodeWithTag("custom-repeat").performScrollTo()
        compose.onNodeWithTag("repeat-yearly").performScrollTo().assertIsDisplayed()
        screenshot("repeat-$name-choices-khmer")
        compose.onNodeWithTag("repeat-monthly").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("repeat-end").performScrollTo().performTextReplacement("2026-12-31")
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        for (key in listOf("repeat.include_thirty", "repeat.include_february")) {
            val node = compose.onNodeWithContentDescription(L.text(key, true)).performScrollTo()
            val bounds = node.getUnclippedBoundsInRoot()
            org.junit.Assert.assertTrue(bounds.left >= root.left && bounds.right <= root.right)
            node.performClick().assertIsOn()
        }
        compose.onNodeWithTag("repeat-count").performScrollTo().assertTextContains("១២ លើក", substring = true)
        screenshot("repeat-$name-preview-khmer")
        compose.onNodeWithText(L.text("ui.save.1b0623", true)).performScrollTo().performClick()
        compose.onAllNodesWithText("ស៊េរីសាកល្បង").onFirst().performClick()
        compose.onNodeWithText(L.text("repeat.edit_series", true)).assertIsDisplayed()
        compose.onNodeWithText(L.text("repeat.delete_series", true)).assertIsDisplayed()
        screenshot("repeat-$name-details-khmer")
    }

    @Test fun customEventDetailsDialogShowsAccentColorTimeAndEveryXDaysRepeat() {
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT))
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithContentDescription(L.text("ui.add_event.bf2f10", false)).performClick()
        compose.onNodeWithTag("custom-title").performTextInput("Every 14-day Event")
        compose.onNodeWithTag("custom-date").performTextReplacement("2026-09-19")
        compose.onNodeWithTag("custom-time").performTextReplacement("09:00")
        compose.onNodeWithTag("custom-repeat").performScrollTo()
        compose.onNodeWithTag("repeat-days").performScrollTo().performClick()
        compose.onNodeWithTag("repeat-interval").performScrollTo().performTextReplacement("14")
        compose.onNodeWithTag("repeat-end").performScrollTo().performTextReplacement("2026-12-31")
        compose.onNodeWithText(L.text("ui.save.1b0623", false)).performScrollTo().performClick()
        compose.onAllNodesWithText("Every 14-day Event").onFirst().performClick()
        compose.onNode(hasText("Every 14-day Event") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("09:00 · Local time", substring = true) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithText("Every 14 days · End by Dec 31, 2026", substring = true).assertIsDisplayed()
    }

    @Test fun eventDialogAskAiOpensTheResultsUrlWithTheEventContext() {
        start()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithText("Search events").performTextInput("Constitution")
        compose.onNodeWithText("Constitution Day · 33rd").performClick()
        compose.onNodeWithText("Learn more").performClick()
        compose.onNodeWithText("Ask AI").performClick()
        val intent = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        val query = intent.data!!.getQueryParameter("q")!!
        assertEquals("Constitution Day Cambodia history and significance", query)
        assertEquals("50", intent.data!!.getQueryParameter("udm"))
        assertEquals("en", intent.data!!.getQueryParameter("hl"))
    }

    @Test fun astrologyAskAiUsesDisplayedSignsAndKeepsThePopupOpen() {
        start()
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        for ((tag, title) in listOf("western-zodiac-table" to "Zodiac · Big 3", "ganzhi-table" to "Chinese Ganzhi (干支)")) {
            compose.onNodeWithTag(tag).performClick()
            compose.onNodeWithTag("astrology-ask-ai").performClick()
            val intent = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
            assertEquals(Intent.ACTION_VIEW, intent.action)
            val query = intent.data!!.getQueryParameter("q")!!
            assertTrue(query.contains(if (tag == "western-zodiac-table") "Big 3" else title))
            if (tag == "western-zodiac-table") {
                assertTrue(query.contains("Sun: Libra"))
                assertTrue(query.contains("Moon: Pisces"))
                assertTrue(query.contains("Rising: Sagittarius"))
            } else {
                assertTrue(query.contains("Year:"))
                assertTrue(query.contains("Horse"))
                assertTrue(query.contains("Clash:"))
            }
            assertEquals("50", intent.data!!.getQueryParameter("udm"))
            compose.onNodeWithTag("astrology-details-title").assertTextEquals(title)
            compose.onNodeWithTag("astrology-close").performClick()
        }
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun astrologyPopupsFitNarrowKhmerScreensWithLargeText() {
        checkAstrologyPopupBounds(AppSettings(khmer = true, fontScale = FontScale.PERCENT_150))
    }

    @Test @Config(qualifiers = "w640dp-h320dp-land-xhdpi")
    fun astrologyPopupsScrollInShortLandscapeWindows() {
        checkAstrologyPopupBounds(AppSettings(khmer = false, theme = ThemeMode.DARK, fontScale = FontScale.PERCENT_150))
    }

    private fun checkAstrologyPopupBounds(settings: AppSettings) {
        start(settings)
        val date = LocalDate.of(2026, 9, 24)
        compose.onNode(hasContentDescription(CalendarWords.date(date, settings.khmer), substring = true)
            and hasAnyAncestor(hasTestTag("month-grid"))).performScrollTo().assertIsDisplayed().performClick()
        for (tag in listOf("western-zodiac-table", "ganzhi-table")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            compose.onNodeWithTag("astrology-details-title").assertIsDisplayed()
            compose.onNodeWithTag("astrology-ask-ai").assertIsDisplayed()
            compose.onNodeWithTag("astrology-close").assertIsDisplayed()
            if (tag == "western-zodiac-table") compose.onNodeWithTag("big3-detail-rising").performScrollTo().assertIsDisplayed()
            val expectedCalculations = if (settings.khmer) "គណនាដោយ Khmer Calendar Engine កំណែ 0.6.0 ។" else "Calculations by Khmer Calendar Engine v0.6.0."
            compose.onNodeWithTag("astrology-engine-calculations").performScrollTo().assertIsDisplayed().assertTextEquals(expectedCalculations)
            screenshot("astrology-popup-$tag-${settings.khmer}")
            compose.onNodeWithTag("astrology-close").performClick()
        }
    }

    @Test fun learnMorePopupStacksBothSummariesWithTheAppLanguageFirst() {
        start()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithText("Search events").performTextInput("Constitution")
        compose.onNodeWithText("Constitution Day · 33rd").performClick()
        compose.onNodeWithText("Learn more").performClick()
        compose.onNode(hasText("Learn more") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("Constitution Day · 33rd") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        val entry = RecurringEvents.knowledgeById.getValue("constitution_day")
        val en = compose.onNodeWithText(entry.summaryEn, substring = true).assertIsDisplayed()
        val km = compose.onNodeWithText(entry.summaryKm, substring = true).assertIsDisplayed()
        assertTrue("English summary should lead when the app is English", en.fetchSemanticsNode().positionInRoot.y < km.fetchSemanticsNode().positionInRoot.y)
    }

    @Test fun learnMorePopupExplains2020PostponedLeaveOnAprilObservance() {
        val note = (RecurringEvents.catalog.holidayNotes.getValue("khmer_new_year_leave_2020") as CatalogHolidayNote.Public).note
        val cultural = RecurringEvents.knowledgeById.getValue("khmer_new_year_1")
        val augustSummary = RecurringEvents.holidaySummaries.getValue("2020-08-17/2020_khmer_new_year_compensatory_1")

        // April 13, 2020 observance shows the shared bilingual leave note once in event details,
        // keeps its cultural Learn More summary, and uses the cultural Ask AI query.
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT), now = Instant.parse("2020-04-13T06:00:00Z"))
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithText("Search events").performTextInput("Moha Sankranta")
        compose.onNodeWithText("Khmer New Year – Moha Sankranta 8:48 PM (Official time)").performClick()
        compose.onNodeWithText(note.en).assertIsDisplayed()
        compose.onNodeWithText(note.km).assertDoesNotExist()
        compose.onNodeWithText(L.text("events.leave_cancelled", false)).assertDoesNotExist()
        compose.onNodeWithText("Anukret No. 101", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Learn more").performClick()
        compose.onNodeWithText(note.en).assertDoesNotExist()
        compose.onNodeWithText(augustSummary.en).assertDoesNotExist()
        val aprCulturalEn = compose.onNodeWithText(cultural.summaryEn).performScrollTo().assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        val aprCulturalKm = compose.onNodeWithText(cultural.summaryKm).performScrollTo().assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        assertTrue(aprCulturalEn < aprCulturalKm)
        compose.onNodeWithText("Ask AI").performClick()
        val aprIntent = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals("Khmer New Year – Moha Sankranta Cambodia tradition and history", aprIntent.data!!.getQueryParameter("q"))
        assertEquals("en", aprIntent.data!!.getQueryParameter("hl"))
    }

    @Test fun learnMorePopupExplains2020CompensatoryHolidayInAugust() {
        val note = (RecurringEvents.catalog.holidayNotes.getValue("khmer_new_year_leave_2020") as CatalogHolidayNote.Public).note
        val cultural = RecurringEvents.knowledgeById.getValue("khmer_new_year_1")
        val augustSummary = RecurringEvents.holidaySummaries.getValue("2020-08-17/2020_khmer_new_year_compensatory_1")

        // August 17, 2020 compensatory holiday shows the shared leave note once in Khmer event details,
        // displays the offline August holiday article in Learn More, and prefixes the Ask AI question with the date.
        start(AppSettings(khmer = true, theme = ThemeMode.LIGHT), now = Instant.parse("2020-08-17T06:00:00Z"))
        compose.onNodeWithText("ព្រឹត្តិការណ៍").performClick()
        compose.onNodeWithTag("event-search").performTextInput("សង")
        compose.onAllNodesWithText("ថ្ងៃ\u200bឈប់\u200bសម្រាក\u200bសង សម្រាប់\u200bពិធី\u200bបុណ្យ\u200bចូល\u200bឆ្នាំ\u200bថ្មី ប្រពៃណី\u200bជាតិ").onFirst().performClick()
        compose.onNodeWithText(note.km).assertIsDisplayed()
        compose.onNodeWithText(note.en).assertDoesNotExist()
        compose.onNodeWithText("អនុក្រឹត្យលេខ ១០១", substring = true).assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.learn_more", true)).performClick()
        compose.onNodeWithText(note.km).assertDoesNotExist()
        val augKm = compose.onNodeWithText(augustSummary.km).performScrollTo().assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        val augEn = compose.onNodeWithText(augustSummary.en).performScrollTo().assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        assertTrue(augKm < augEn)
        compose.onNodeWithText(cultural.summaryKm).assertDoesNotExist()
        compose.onNodeWithText(cultural.summaryEn).assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.ask_ai", true)).performClick()
        val augIntent = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals("ថ្ងៃចន្ទ ទី១៧ ខែសីហា ២០២០ — ${note.question!!.km}", augIntent.data!!.getQueryParameter("q"))
        assertEquals("km", augIntent.data!!.getQueryParameter("hl"))
    }

    @Test fun floatingSearchButtonAppearsAfterScrollingPastSearchAndRefocusesIt() {
        start()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-search").assertIsDisplayed()
        compose.onNodeWithTag("search-events-fab").assertDoesNotExist()
        compose.onNodeWithTag("events-scroll").performTouchInput { swipeUp() }
        compose.onNodeWithTag("search-events-fab").assertIsDisplayed()
        compose.onNodeWithTag("search-events-fab").performClick()
        compose.onNodeWithTag("event-search").assertIsDisplayed().assertIsFocused()
        compose.onNodeWithTag("search-events-fab").assertDoesNotExist()
    }

    @Test fun preferencesSurviveRepositoryRecreation() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val defaults = AppSettings(ThemeMode.SYSTEM, Accent.BLUE, khmer = true, mondayFirst = false, showLongerWeekdayNames = true, showCopyButtons = false, showLunar = true,
            highlightWeekdayNames = true, showObservances = true, showHolyDaysInCalendar = true, showHolyDaysInEvents = false,
            highlightSunday = true, notificationsEnabled = false, pushCustomEvents = true, pushHolidays = true,
            pushObservances = true, pushHolyDays = false, pushMinutes = 300, repeatHours = 0, todayTimeZone = TodayTimeZone.LOCAL,
            fontScale = FontScale.PERCENT_100, backgroundAccent = true, headerBackground = true, showWesternZodiac = true)
        assertEquals(defaults, AppSettings())
        assertEquals(defaults, AppPreferences(context).read())
        org.junit.Assert.assertFalse(defaults.useEmojiForWesternZodiac)
        org.junit.Assert.assertFalse(defaults.useEmojiForGanzhiAnimals)
        val expected = AppSettings(ThemeMode.DARK, Accent.LIME, khmer = false, mondayFirst = true, showLongerWeekdayNames = true, showCopyButtons = true, showLunar = false,
            highlightWeekdayNames = true, showObservances = false, showHolyDaysInCalendar = false, showHolyDaysInEvents = true,
            highlightSunday = false, pushCustomEvents = false, pushHolidays = false, pushObservances = false, pushHolyDays = false,
            repeatHours = 6, todayTimeZone = TodayTimeZone.CAMBODIA,
            fontScale = FontScale.PERCENT_110, backgroundAccent = false, headerBackground = false, showWesternZodiac = false,
            useEmojiForWesternZodiac = true,
            useEmojiForGanzhiAnimals = true)
        AppPreferences(context).write(expected)
        assertEquals(expected, AppPreferences(context).read())
        AppPreferences(context).write(expected.copy(showCopyButtons = false, showLongerWeekdayNames = false, highlightWeekdayNames = false, backgroundAccent = true, headerBackground = true, showWesternZodiac = true))
        assertEquals(expected.copy(showCopyButtons = false, showLongerWeekdayNames = false, highlightWeekdayNames = false, backgroundAccent = true, headerBackground = true, showWesternZodiac = true), AppPreferences(context).read())
    }

    @Test fun observanceSettingHidesCalendarDetailsAndEventsFilterAndRestoresThem() {
        val observance = (1..30).asSequence()
            .flatMap { day -> EventRepository.forDate(LocalDate.of(2026, 9, day)).asSequence() }
            .first { it.kind == EventKind.OBSERVANCE }
        val eventTitle = observance.title(false)
        val dateLabel = "${CalendarWords.weekday(observance.date.dayOfWeek.value, false)}, ${observance.date.dayOfMonth} September"
        start(AppSettings(khmer = false))
        compose.onNode(hasContentDescription(dateLabel, substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNode(hasText(eventTitle) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-filter-2").performScrollTo().performClick()
        compose.onNodeWithText("Settings").performClick()
        val title = L.text("ui.show_observances", false)
        assertEquals("Show observances", title)
        assertEquals("In calendar and event list", L.text("ui.show_observances_subtitle", false))
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(title))
        compose.onNodeWithContentDescription(title).assertIsOn().performClick().assertIsOff()
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-filter-2").assertDoesNotExist()
        compose.onNodeWithText("Search events").performTextInput(eventTitle)
        compose.onNodeWithText("No matching events. Try another filter or search.").assertIsDisplayed()
        compose.onNodeWithTag("event-search").performTextReplacement("")
        compose.onNodeWithText("Calendar").performClick()
        compose.onNode(hasContentDescription(dateLabel, substring = true) and hasAnyAncestor(hasTestTag("month-grid")))
            .assert(hasContentDescription(eventTitle, substring = true).not())
            .performClick()
        compose.onNodeWithText(eventTitle).assertDoesNotExist()
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(title))
        compose.onNodeWithContentDescription(title).performClick().assertIsOn()
        compose.onNodeWithText("Calendar").performClick()
        compose.onNode(hasContentDescription(dateLabel, substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNode(hasText(eventTitle) and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test fun systemThemeFollowsDeviceUntilAChipIsChosen() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val state = mutableStateOf(AppPreferences(context).read().copy(khmer = false))
        val configuration = mutableStateOf(Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
        })
        compose.setContent {
            CompositionLocalProvider(LocalConfiguration provides configuration.value) {
                CalendarApp(state.value, LocalDate.of(2026, 9, 10)) {
                    AppPreferences(context).write(it)
                    state.value = it
                }
            }
        }
        fun chip(label: String) = compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("theme-mode")))
        fun systemNight(night: Boolean) = compose.runOnIdle {
            configuration.value = Configuration(configuration.value).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            state.value = AppPreferences(context).read()
        }
        compose.onNodeWithText("Settings").performClick()
        chip("Light").assertIsSelected()
        chip("Dark").assertIsNotSelected()
        compose.onNodeWithText("System", substring = false).assertDoesNotExist()
        compose.onNodeWithContentDescription("Background accent").performScrollTo().performClick()
        assertEquals(ThemeMode.SYSTEM, AppPreferences(context).read().theme)
        systemNight(true)
        chip("Dark").performScrollTo().assertIsSelected()
        chip("Light").assertIsNotSelected()
        assertEquals(ThemeMode.SYSTEM, AppPreferences(context).read().theme)

        // Choosing the already highlighted chip must still create an override.
        chip("Dark").performClick()
        assertEquals(ThemeMode.DARK, AppPreferences(context).read().theme)
        systemNight(false)
        chip("Dark").assertIsSelected()
        chip("Light").assertIsNotSelected().performClick()
        assertEquals(ThemeMode.LIGHT, AppPreferences(context).read().theme)
        systemNight(true)
        chip("Light").assertIsSelected()
        chip("Dark").assertIsNotSelected()
    }

    @Test fun weekdayColorsFollowTheDayAcrossWeekStartLanguageAndThemeChanges() {
        val sampleDates = listOf(LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 13))
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT, highlightSunday = false, highlightWeekdayNames = false, showLongerWeekdayNames = false),
            customEvents = sampleDates.map { CustomEvent(title = "Weekday sample $it", date = it, time = LocalTime.NOON) })
        fun colors(k: Boolean = false): List<androidx.compose.ui.graphics.Color> {
            fun textColor(node: SemanticsNodeInteraction): androidx.compose.ui.graphics.Color {
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                return layouts.single().layoutInput.style.color
            }
            val headerColors = (1..7).map { textColor(compose.onNodeWithTag("weekday-header-$it")) }
            fun checkList(scrollTag: String) {
                for (date in sampleDates) {
                    val column = hasTestTag("event-date-column-$date")
                    compose.onNodeWithTag(scrollTag).performScrollToNode(column)
                    val label = compose.onNode(hasText(CalendarWords.weekday(date.dayOfWeek.value, k, "short"))
                        and hasAnyAncestor(column), useUnmergedTree = true)
                    val neutralText = compose.onAllNodes(hasText("›")
                        and hasAnyAncestor(hasTestTag("event-day-$date")), useUnmergedTree = true).onFirst()
                    assertEquals("List weekday must stay neutral regardless of calendar highlighting for $date",
                        textColor(neutralText), textColor(label))
                }
                if (headerColors.distinct().size == 7) screenshot("event-weekday-neutral-$scrollTag-$k")
            }
            checkList("calendar-scroll")
            compose.onNodeWithText(L.text("ui.events.11d867", k)).performClick()
            checkList("events-scroll")
            compose.onNode(hasText(if (k) "ប្រតិទិន" else "Calendar") and hasClickAction()).performClick()
            compose.onNodeWithTag("calendar-scroll").performScrollToIndex(0)
            return headerColors
        }
        fun toggle(key: String, khmer: Boolean = false) {
            val title = L.text(key, khmer)
            compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText(title))
            compose.onNodeWithContentDescription(title).performClick()
        }
        assertEquals(1, colors().distinct().size)
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Highlight weekday names"))
        compose.onNodeWithContentDescription("Highlight weekday names").assertIsOff().performClick().assertIsOn()
        screenshot("settings-weekday-colors")
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        val lightColors = colors()
        assertEquals(7, lightColors.distinct().size)
        screenshot("weekday-colors-compact-light")

        compose.onNodeWithText("Settings").performClick()
        toggle("ui.start_week_on_monday.5578c3")
        toggle("ui.show_longer_weekday_names")
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        assertEquals(lightColors, colors())
        compose.onNodeWithTag("weekday-header-1").assertTextEquals("Mon")
        screenshot("weekday-colors-long-light")

        compose.onNodeWithText("Settings").performClick()
        compose.onNode(hasText("Dark") and hasAnyAncestor(hasTestTag("theme-mode"))).performScrollTo().performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("ខ្មែរ"))
        compose.onNodeWithText("ខ្មែរ").performClick()
        compose.onNode(hasText("ប្រតិទិន") and hasClickAction()).performClick()
        val darkColors = colors(true)
        assertEquals(7, darkColors.distinct().size)
        org.junit.Assert.assertTrue(lightColors.zip(darkColors).all { (light, dark) -> light != dark })
        compose.onNodeWithTag("weekday-header-4").assertTextEquals("ព្រហស្បតិ៍")
        screenshot("weekday-colors-khmer-dark")
        compose.onNode(hasText(L.text("ui.settings.0e0a4f", true)) and hasClickAction()).performClick()
        toggle("ui.highlight_weekday_names", true)
        compose.onNode(hasText("ប្រតិទិន") and hasClickAction()).performClick()
        assertEquals(1, colors(true).distinct().size)
        compose.onNode(hasText(L.text("ui.settings.0e0a4f", true)) and hasClickAction()).performClick()
        toggle("ui.highlight_sunday_column.549462", true)
        compose.onNode(hasText("ប្រតិទិន") and hasClickAction()).performClick()
        assertEquals(2, colors(true).distinct().size)
        assertEquals(1, colors(true).take(6).distinct().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun longerWeekdaysFollowSettingsLanguageAndWeekStartOnSmallPhones() {
        start(AppSettings(khmer = false, fontScale = FontScale.PERCENT_120, showLongerWeekdayNames = false))
        fun header(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("month-grid")))
        header("M").assertIsDisplayed()
        header("Mon").assertDoesNotExist()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Show longer weekday names"))
        compose.onNodeWithContentDescription("Show longer weekday names").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Start week on Monday"))
        compose.onNodeWithContentDescription("Start week on Monday").performClick()
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { header(it).assertIsDisplayed() }
        org.junit.Assert.assertTrue(header("Mon").getUnclippedBoundsInRoot().left < header("Sun").getUnclippedBoundsInRoot().left)
        screenshot("longer-weekdays-english")
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("ខ្មែរ"))
        compose.onNodeWithText("ខ្មែរ").performClick()
        compose.onNode(hasText("ប្រតិទិន") and hasClickAction()).performClick()
        listOf("ចន្ទ", "អង្គារ", "ពុធ", "ព្រហស្បតិ៍", "សុក្រ", "សៅរ៍", "អាទិត្យ").forEach { name ->
            header(name).assertIsDisplayed()
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            header(name).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            org.junit.Assert.assertFalse("Weekday must fit: $name", layouts.single().hasVisualOverflow)
        }
        screenshot("longer-weekdays-khmer")
        compose.onNode(hasText(L.text("ui.settings.0e0a4f", true)) and hasClickAction()).performClick()
        val title = L.text("ui.show_longer_weekday_names", true)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText(title))
        compose.onNodeWithContentDescription(title).assertIsOn().performClick().assertIsOff()
        compose.onNode(hasText("ប្រតិទិន") and hasClickAction()).performClick()
        header("ច").assertIsDisplayed()
        header("ចន្ទ").assertDoesNotExist()
    }

    @Test fun copyButtonsToggleControlsDateAndEventDetails() {
        start()
        fun openDate() {
            compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
            compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        }
        fun openEvent() {
            compose.onNode(hasText("Constitution Day · 33rd") and hasAnyAncestor(isDialog())).performClick()
        }
        fun toggleCopyButtons(enabled: Boolean) {
            compose.onNodeWithText("Settings").performClick()
            compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Show copy buttons"))
            val toggle = compose.onNodeWithContentDescription("Show copy buttons")
            if (enabled) toggle.assertIsOff() else toggle.assertIsOn()
            toggle.performClick()
            if (enabled) toggle.assertIsOn() else toggle.assertIsOff()
            if (enabled) screenshot("settings-copy-buttons")
            compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        }
        fun assertHiddenInBothDialogs() {
            openDate()
            compose.onNodeWithContentDescription("Copy full date description").assertDoesNotExist()
            openEvent()
            compose.onNodeWithContentDescription("Copy event title").assertDoesNotExist()
            compose.onAllNodesWithText("Close").onLast().performClick()
            compose.onAllNodesWithText("Close").onLast().performClick()
        }

        assertHiddenInBothDialogs()
        toggleCopyButtons(true)
        openDate()
        pressCopyButton("Copy full date description", "date-copy-buttons-english")
        assertClipboardText("Thursday\n" + KhmerDateDetails.fromGregorian(LocalDate.of(2026, 9, 24)).fullEnglishDate())
        assertCopyConfirmation("Copy full date description", "Date description copied", "date-copy-buttons-english", retry = true)
        openEvent()
        pressCopyButton("Copy event title", "event-copy-buttons-english")
        assertClipboardText("Constitution Day · 33rd")
        assertCopyConfirmation("Copy event title", "Event title copied", "event-copy-buttons-english")
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onAllNodesWithText("Close").onLast().performClick()
        toggleCopyButtons(false)
        assertHiddenInBothDialogs()
    }

    @Test fun copyButtonsPreserveKhmerDateAndCustomEventTitle() {
        val event = CustomEvent(title = "ជួបគ្រួសារ · Family meeting", date = LocalDate.of(2026, 9, 10),
            time = LocalTime.NOON, notes = "Notes must not be copied with the title")
        start(AppSettings(khmer = true, theme = ThemeMode.DARK, showCopyButtons = true, todayTimeZone = TodayTimeZone.CAMBODIA),
            customEvents = listOf(event))
        compose.onNode(hasContentDescription("១៣រោច", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        pressCopyButton(L.text("ui.copy_full_date", true), "date-copy-buttons-khmer")
        assertClipboardText("ថ្ងៃព្រហស្បតិ៍ ១៣រោច ខែស្រាពណ៍ ឆ្នាំមមី អដ្ឋស័ក ពុទ្ធសករាជ ២៥៧០ ត្រូវនឹងថ្ងៃទី១០ ខែកញ្ញា ឆ្នាំ២០២៦")
        assertCopyConfirmation(L.text("ui.copy_full_date", true), L.text("ui.full_date_copied", true), "date-copy-buttons-khmer")
        compose.onNode(hasText(event.title) and hasAnyAncestor(isDialog())).performScrollTo().performClick()
        pressCopyButton(L.text("ui.copy_event_title", true), "event-copy-buttons-khmer")
        assertClipboardText(event.title)
        assertCopyConfirmation(L.text("ui.copy_event_title", true), L.text("ui.event_title_copied", true), "event-copy-buttons-khmer")
        compose.onNodeWithText(L.text("ui.edit.bbdcac", true)).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.delete.4708f4", true)).assertIsDisplayed()
    }

    private fun assertCopyButtonCentered(label: String) {
        val button = compose.onNodeWithContentDescription(label).assertIsDisplayed()
        val buttonBounds = button.fetchSemanticsNode().boundsInRoot
        val iconBounds = compose.onNodeWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("Copy icon and touch feedback must share their horizontal center", buttonBounds.center.x, iconBounds.center.x, 0.5f)
        assertEquals("Copy icon and touch feedback must share their vertical center", buttonBounds.center.y, iconBounds.center.y, 0.5f)
        button.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
    }

    private fun pressCopyButton(label: String, screenshotName: String) {
        assertCopyButtonCentered(label)
        val button = compose.onNodeWithContentDescription(label)
        compose.mainClock.autoAdvance = false
        try {
            button.performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(300)
            screenshot("$screenshotName-pressed")
            button.performTouchInput { up() }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
    }

    private fun assertCopyConfirmation(label: String, message: String, screenshotName: String, retry: Boolean = false) {
        val button = compose.onNodeWithContentDescription(label)
        val copied = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, message)
        button.assert(copied)
        assertCopyButtonCentered(label)
        screenshot("$screenshotName-check")
        if (retry) {
            compose.mainClock.advanceTimeBy(1_000)
            button.performClick()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1_500)
            button.assert(copied)
            compose.mainClock.advanceTimeBy(600)
        } else compose.mainClock.advanceTimeBy(2_100)
        button.assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.StateDescription))
        screenshot(screenshotName)
    }

    private fun assertClipboardText(expected: String) {
        compose.runOnIdle {
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
            assertEquals(expected, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
    }

    @Test fun fontSizeSettingCanBeChanged() {
        start()
        val height100 = compose.onNodeWithText("International Literacy Day").fetchSemanticsNode().size.height

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Font size").assertIsDisplayed()
        compose.onNodeWithTag("font-scale").assertTextContains("100%")

        compose.onNodeWithTag("font-scale").performClick()
        listOf("130%", "140%", "150%").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNode(hasText("120%") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("font-scale").assertTextContains("120%")
        val phoneNavigation = compose.onNodeWithTag("bottom-navigation").getUnclippedBoundsInRoot()
        assertEquals(64f, (phoneNavigation.bottom - phoneNavigation.top).value, .5f)
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        val height120 = compose.onNodeWithText("International Literacy Day").fetchSemanticsNode().size.height

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("font-scale").performClick()
        compose.onNode(hasText("80%") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("font-scale").assertTextContains("80%")
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        val height80 = compose.onNodeWithText("International Literacy Day").fetchSemanticsNode().size.height

        org.junit.Assert.assertTrue("120% ($height120) should be > 100% ($height100)", height120 > height100)
        org.junit.Assert.assertTrue("80% ($height80) should be < 100% ($height100)", height80 < height100)

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("font-scale").performClick()
        compose.onNode(hasText("150%") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("font-scale").assertTextContains("150%")
        val scaledNavigation = compose.onNodeWithTag("bottom-navigation").getUnclippedBoundsInRoot()
        assertEquals(76.8f, (scaledNavigation.bottom - scaledNavigation.top).value, .5f)
    }

    @Test fun widgetFontSizeInWidgetSectionIsSeparateFromAppFontSize() {
        start(AppSettings(khmer = false, widgetsEnabled = true))
        compose.onNodeWithText("Settings").performClick()

        // The Appearance "Font size" stops at 150%.
        compose.onNodeWithTag("font-scale").assertTextContains("100%")
        compose.onNodeWithTag("font-scale").performClick()
        listOf("175%", "200%").forEach { compose.onNode(hasText(it) and hasAnyAncestor(isPopup())).assertDoesNotExist() }
        compose.onNode(hasText("80%") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("font-scale").assertTextContains("80%")

        // The Widgets-section "Font size" row offers the full range up to 200%.
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasTestTag("widget-font-scale"))
        compose.onNodeWithTag("widget-font-scale").assertTextContains("100%")
        compose.onNodeWithTag("widget-font-scale").performClick()
        listOf("140%", "150%", "175%", "200%").forEach { compose.onNode(hasText(it) and hasAnyAncestor(isPopup())).assertExists() }
        compose.onNode(hasText("200%") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("widget-font-scale").assertTextContains("200%")

        // The two settings persist independently.
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        AppPreferences(context).write(AppSettings(fontScale = FontScale.PERCENT_80, widgetFontScale = FontScale.PERCENT_200))
        val persisted = AppPreferences(context).read()
        assertEquals(FontScale.PERCENT_80, persisted.fontScale)
        assertEquals(FontScale.PERCENT_200, persisted.widgetFontScale)
    }

    @Test fun holyDaysInCalendarOnlyShowsLotusAndDetailsWithoutListingInCalendarEventList() {
        start(AppSettings(khmer = false, showHolyDaysInCalendar = true, showHolyDaysInEvents = false))
        // Verify calendar has holy day legend
        compose.onNodeWithText("Buddhist holy day").assertIsDisplayed()
        // Verify lotus/holy day marker exists in calendar grid
        compose.onAllNodes(hasContentDescription("Buddhist Holy Day", substring = true)).onFirst().assertIsDisplayed()
        // Verify Buddhist Holy Day is NOT listed as an event card in the calendar-scroll list below
        compose.onAllNodes(hasText("Buddhist Holy Day") and hasAnyAncestor(hasTestTag("calendar-scroll")) and hasClickAction()).assertCountEquals(0)
        // Open date details for a holy day (Sept 11, 2026 is 14 Roach / Buddhist Holy Day)
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithText("Buddhist Holy Day", substring = true).assertIsDisplayed()
        screenshot("date-details-holy-day-blossom")
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNode(hasContentDescription("Saturday, 5 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        screenshot("date-details-holy-day-closed-lotus")
        compose.onAllNodesWithText("Close").onLast().performClick()
        // Open date details for a shaving day (Sept 10, 2026 is 13 Roach / Shaving Day)
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithText("Buddhist Shaving Day").assertIsDisplayed()
        compose.onNodeWithText("🙏").assertIsDisplayed()
        screenshot("date-details-shaving-day-praying-hands")
        compose.onAllNodesWithText("Close").onLast().performClick()

        // Disable "Buddhist holy days in calendar" in Settings
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Buddhist holy days in calendar"))
        compose.onNode(hasContentDescription("Buddhist holy days in calendar") and isToggleable()).performClick()
        compose.onNodeWithText("Calendar").performClick()

        // Verify lotus marker does NOT exist in calendar grid
        compose.onAllNodes(hasContentDescription("Buddhist Holy Day", substring = true)).assertCountEquals(0)

        // Open date details for Holy Day (Sept 11) - should NOT show Buddhist Holy Day
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithText("Buddhist Holy Day", substring = true).assertDoesNotExist()
        screenshot("date-details-holy-day-disabled")
        compose.onAllNodesWithText("Close").onLast().performClick()

        // Open date details for Shaving Day (Sept 10) - should NOT show Shaving Day or 🙏
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithText("Buddhist Shaving Day").assertDoesNotExist()
        compose.onNodeWithText("🙏").assertDoesNotExist()
        screenshot("date-details-shaving-day-disabled")
        compose.onAllNodesWithText("Close").onLast().performClick()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun notificationCategoriesPreserveHolyDayChoiceWhenHiddenInBothLanguages() {
        start(AppSettings(khmer = false, notificationsEnabled = true, fontScale = FontScale.PERCENT_120))
        compose.onNodeWithText("Settings").performClick()
        val categories = listOf("notifications.push_custom", "notifications.push_holidays", "notifications.push_observances")
        val holyVisibility = "ui.buddhist_holy_days_in_events.53e502"
        val holyPush = "notifications.push_holy_days"
        for (k in listOf(false, true)) {
            if (k) {
                compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("ខ្មែរ"))
                compose.onNodeWithText("ខ្មែរ").performClick()
            }
            fun toggle(key: String): SemanticsNodeInteraction {
                val title = L.text(key, k)
                compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText(title))
                return compose.onNodeWithContentDescription(title)
            }
            categories.forEach { key ->
                val option = toggle(key)
                if (!k) option.assertIsOn().performClick().assertIsOff() else option.assertIsOff()
            }
            compose.onNodeWithContentDescription(L.text(holyPush, k)).assertDoesNotExist()
            toggle(holyVisibility).assertIsOff().performClick().assertIsOn()
            toggle(holyPush).assertIsOff().performClick().assertIsOn()
            compose.onNodeWithTag("choose-push-time").performScrollTo()
            screenshot("notification-categories-$k")

            toggle(holyVisibility).performClick().assertIsOff()
            toggle(categories.last()).assertIsOff()
            compose.onNodeWithContentDescription(L.text(holyPush, k)).assertDoesNotExist()
            toggle(holyVisibility).performClick().assertIsOn()
            toggle(holyPush).assertIsOn().performClick().assertIsOff()
            toggle(holyVisibility).performClick().assertIsOff()
            toggle(holyVisibility).performClick().assertIsOn()
            toggle(holyPush).assertIsOff() // Both on and off choices survive hiding the option.
            toggle(holyVisibility).performClick().assertIsOff()
        }
    }

    @Test fun preciseRemindersPromptShowsWhenNotificationsEnabledAndExactPermissionNotGranted() {
        start(AppSettings(khmer = false, notificationsEnabled = true, repeatHours = 0), notificationAccess = NotificationAccess(canPost = true, exact = false))
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText(L.text("ui.allow_precise_reminders.733d9d", false)))
        compose.onNodeWithText(L.text("ui.allow_precise_reminders.733d9d", false)).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.the_app_won_t_guarantee_to_fire_notifications_correctly.b4cad2", false)).assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.push_time.8421c3", false)).assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.remind_every.a38a5d", false)).assertDoesNotExist()

        // If notifications are turned off, the prompt disappears
        compose.onNodeWithContentDescription(L.text("ui.enable_event_notifications.b4d4f8", false)).performScrollTo().performClick()
        compose.onNodeWithText(L.text("ui.allow_precise_reminders.733d9d", false)).assertDoesNotExist()
    }

    @Test fun timePickerWheelsRotateCyclicallyBeyondMinAndMax() {
        start()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Enable event notifications"))
        compose.onNodeWithContentDescription("Enable event notifications").performClick().assertIsOn()
        compose.onNodeWithTag("choose-push-time").performScrollTo().performClick()
        compose.onNodeWithText("Select time").assertIsDisplayed()

        // Push time starts at 05:00.
        // For minute (starts at 00):
        // In cyclic mode, the top slot above 00 is 59!
        compose.onNode(hasText("59") and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()
        // Now 59 is centered. Above 59 is 58:
        compose.onNode(hasText("58") and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()
        // Now rotate forward: 58 -> 59 -> 00 -> 01
        compose.onNode(hasText("59") and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()
        compose.onNode(hasText("00") and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()
        compose.onNode(hasText("01") and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()

        // For hour: scroll to 23
        compose.onNodeWithTag("wheel-hour").performScrollToNode(hasText("23"))
        compose.onNode(hasText("23") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        // In cyclic mode, the bottom slot below 23 is 00!
        compose.onNode(hasText("00") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        // Below 00 is 01!
        compose.onNode(hasText("01") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        // Now rotate backward: 01 -> 00 -> 23 -> 22
        compose.onNode(hasText("00") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        compose.onNode(hasText("23") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        compose.onNode(hasText("22") and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()

        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("22:01").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "sw800dp-w1600dp-h800dp-land-xhdpi")
    fun monthNavigationDoesNotResizeAgainOnFollowingFrames() =
        checkMonthNavigationLayoutFrames(AppSettings(khmer = false))

    @Test
    @Config(qualifiers = "sw800dp-w1280dp-h800dp-land-xhdpi")
    fun khmerMonthNavigationKeepsFirstFrameLayoutWithLargeFonts() =
        checkMonthNavigationLayoutFrames(AppSettings(khmer = true, fontScale = FontScale.PERCENT_150,
            mondayFirst = true, showLongerWeekdayNames = true, theme = ThemeMode.DARK))

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun portraitMonthNavigationKeepsFirstFrameLayout() =
        checkMonthNavigationLayoutFrames(AppSettings(khmer = false))

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun phoneLandscapeMonthNavigationKeepsFirstFrameLayout() =
        checkMonthNavigationLayoutFrames(AppSettings(khmer = false))

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun landscapeTodayReturnsCalendarToTopFromSameAndOtherMonths() = checkTodayReturnsCalendarToTop()

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun landscapeCalendarScreenshot() {
        start()
        screenshot("landscape-calendar")
    }

    @Test
    @Config(qualifiers = "sw800dp-w1280dp-h800dp-land-xhdpi")
    fun tabletLandscapeEventsOnTheDayRespectsHolyDaysToggle() {
        start(AppSettings(khmer = false, showHolyDaysInCalendar = true, showHolyDaysInEvents = false))
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithText("Events on the day").assertDoesNotExist()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Buddhist holy days in events"))
        compose.onNode(hasContentDescription("Buddhist holy days in events") and isToggleable()).performClick()
        compose.onNodeWithText("Calendar").performClick()
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithText("Events on the day").assertIsDisplayed()
        compose.onAllNodes(hasText("Buddhist Holy Day", substring = true) and hasClickAction()).onFirst().assertIsDisplayed()
    }

    @Test
    fun dateDetailsPopupRespectsHolyDaysToggle() {
        start(AppSettings(khmer = false, showHolyDaysInCalendar = true, showHolyDaysInEvents = false))
        // Click 11 September once to select, second time to open Date details dialog
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        // Event section in Date details should NOT exist when toggle is false
        compose.onNodeWithTag("date-details-events").assertDoesNotExist()
        compose.onAllNodesWithText("Close").onLast().performClick()

        // Turn toggle ON in Settings
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText("Buddhist holy days in events"))
        compose.onNode(hasContentDescription("Buddhist holy days in events") and isToggleable()).performClick()
        compose.onNodeWithText("Calendar").performClick()

        // Reopen Date details dialog for 11 September
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        // Event section in Date details should now exist
        compose.onNodeWithTag("date-details-events").assertIsDisplayed()
        val holyDayEventRow = compose.onNode(
            hasAnyAncestor(hasTestTag("date-details-events")) and
                hasText("Buddhist holy day", substring = true) and
                hasClickAction()
        )
        holyDayEventRow.assertIsDisplayed()
        holyDayEventRow.performClick()
        // Clicking should open EventDialog with description
        compose.onNodeWithText(L.text("ui.a_buddhist_observance_on_the_8th_and_15th_waxing_days_t.4bac2c", false)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "sw800dp-w1600dp-h800dp-land-xhdpi")
    fun tabletLandscapeDateInfoBlockDisplaysGregorianZodiacAndGanzhiBesideLunarDate() {
        start(AppSettings(khmer = false))
        val content = compose.onNodeWithTag("calendar-content").getUnclippedBoundsInRoot()
        val card = compose.onNodeWithTag("calendar-month-card").getUnclippedBoundsInRoot()
        val monthlyEvents = compose.onNodeWithTag("calendar-scroll").getUnclippedBoundsInRoot()
        assertTrue("Keep the calendar width/height cap", (card.right - card.left).value <= (card.bottom - card.top).value * 1.25f + 1f)
        assertTrue("Monthly events should use the spare tablet width", monthlyEvents.right - monthlyEvents.left > card.right - card.left)
        assertEquals("Monthly events stop at twice the calendar width on wide tablets",
            (card.right - card.left).value * 2f, (monthlyEvents.right - monthlyEvents.left).value, 1f)
        assertTrue("Keep at least 12 dp at the outer edges", (card.left - content.left).value >= 11.5f)
        assertEquals(12f, (monthlyEvents.left - card.right).value, 1f)
        assertEquals("Center the columns when the monthly events width is capped",
            (card.left - content.left).value, (content.right - monthlyEvents.right).value, 1f)
        compose.onNode(hasContentDescription("Saturday, 5 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithText("September 5, 2026").assertIsDisplayed()
        compose.onNode(hasText("Virgo (Earth · Mercury)", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("8 Roach (Waning) · Srapon\nYear of the Horse · Atthasak\nBuddhist Era 2570").assertIsDisplayed()

        compose.onNode(hasContentDescription("Friday, 11 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        val ganzhi = compose.onNodeWithTag("date-summary-ganzhi", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertTextEquals("☯️ (🐴🐔🐭 x 🐭🐰🐴)")
        val zodiac = compose.onNode(hasText("Virgo (Earth · Mercury)", substring = true), useUnmergedTree = true).assertIsDisplayed()
        assertTrue(ganzhi.getUnclippedBoundsInRoot().top >= zodiac.getUnclippedBoundsInRoot().bottom)
        screenshot("tablet-landscape-summary-ganzhi")

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(L.text("ui.show_chinese_ganzhi", false)))
        compose.onNodeWithContentDescription(L.text("ui.show_chinese_ganzhi", false)).performClick().assertIsOff()
        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithTag("date-summary-ganzhi", useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(hasText("Virgo (Earth · Mercury)", substring = true)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h400dp-land-xhdpi")
    fun phoneLandscapeNavigationRailItemsExpandAcrossVerticalSpace() {
        start(AppSettings(khmer = false))
        val rail = compose.onNodeWithTag("navigation-rail")
        rail.assertIsDisplayed()
        val railHeight = rail.fetchSemanticsNode().size.height
        val calendarNode = compose.onNode(hasText("Calendar") and hasAnyAncestor(hasTestTag("navigation-rail")) and hasClickAction())
        val eventsNode = compose.onNode(hasText("Events") and hasAnyAncestor(hasTestTag("navigation-rail")) and hasClickAction())
        val settingsNode = compose.onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("navigation-rail")) and hasClickAction())

        val calHeight = calendarNode.fetchSemanticsNode().size.height
        val eventsHeight = eventsNode.fetchSemanticsNode().size.height
        val settingsHeight = settingsNode.fetchSemanticsNode().size.height

        org.junit.Assert.assertTrue("calHeight ($calHeight) should take approx 1/3 of railHeight ($railHeight)", calHeight > railHeight / 4)
        org.junit.Assert.assertEquals(calHeight, eventsHeight)
        org.junit.Assert.assertEquals(calHeight, settingsHeight)
    }

    @Test
    @Config(qualifiers = "sw800dp-w1280dp-h800dp-land-xhdpi")
    fun tabletLandscapeNavigationRailItemsRemainCompact() {
        start(AppSettings(khmer = false))
        val rail = compose.onNodeWithTag("navigation-rail")
        rail.assertIsDisplayed()
        val railHeight = rail.fetchSemanticsNode().size.height
        val calendarNode = compose.onNode(hasText("Calendar") and hasAnyAncestor(hasTestTag("navigation-rail")) and hasClickAction())
        val calHeight = calendarNode.fetchSemanticsNode().size.height

        org.junit.Assert.assertTrue("calHeight ($calHeight) should be compact, much less than railHeight / 4 ($railHeight)", calHeight < railHeight / 4)
    }

    @Test
    fun customEventDisplaysStarMarkerAndLegendWhenPresent() {
        val customEvent = CustomEvent(
            title = "Family Celebration",
            date = LocalDate.of(2026, 9, 15),
            time = LocalTime.of(18, 30),
            notes = "Special dinner"
        )
        start(AppSettings(khmer = false), customEvents = listOf(customEvent))
        compose.onNodeWithText("Personal").assertIsDisplayed()
        screenshot("custom-event-calendar-grid")

        // Click September 15 date cell
        compose.onNode(hasContentDescription("Tuesday, 15 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        // Event should appear in the events list below calendar
        compose.onNode(hasText("Family Celebration") and hasAnyAncestor(hasTestTag("calendar-scroll"))).assertIsDisplayed()

        // Click date again to open Date details dialog
        compose.onNode(hasContentDescription("Tuesday, 15 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-events").assertIsDisplayed()
        compose.onNode(
            hasAnyAncestor(hasTestTag("date-details-events")) and
                hasText("Family Celebration")
        ).assertIsDisplayed()
        screenshot("custom-event-preview")
        compose.onAllNodesWithText("Close").onLast().performClick()
    }

    @Test
    fun customEventDarkThemeDisplaysStarMarkerAndLegend() {
        val customEvent = CustomEvent(
            title = "Family Celebration with a Very Long Title Across the Entire Event Card",
            date = LocalDate.of(2026, 9, 15),
            time = LocalTime.of(18, 30),
            notes = "Special dinner"
        )
        start(AppSettings(khmer = false, theme = ThemeMode.DARK), customEvents = listOf(customEvent))
        compose.onNodeWithText("Personal").assertIsDisplayed()
        screenshot("custom-event-calendar-dark")
        compose.onNode(hasContentDescription("Tuesday, 15 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onAllNodesWithText("Close").onLast().performClick()
        screenshot("calendar-today-and-selected-custom-dark")
    }

    @Test
    fun customEventPopupDialogDisplaysZodiacBackground() {
        val customEvent = CustomEvent(
            title = "This is a custom event that I manually added to test if everything is ok.",
            date = LocalDate.of(2026, 9, 14),
            time = LocalTime.of(9, 0),
            notes = ""
        )
        start(AppSettings(khmer = true, theme = ThemeMode.DARK), customEvents = listOf(customEvent))
        compose.onNode(hasContentDescription("This is a custom event", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onAllNodes(hasText("This is a custom event that I manually added to test if everything is ok.") and hasClickAction()).onFirst().performClick()
        screenshot("custom-event-dialog-popup")
    }

    @Test
    fun noMatchingEventsTextNotDisplayedOnCalendarTabWhenNoEvents() {
        start()
        // Jump to March 1994 on Calendar tab
        compose.onNodeWithContentDescription("Choose month and year").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("1994")
        compose.onNodeWithText("Mar").performClick()
        compose.onNodeWithText("Go").performClick()
        compose.onNodeWithText("1994").assertIsDisplayed()
        compose.onNodeWithText("March").assertIsDisplayed()
        screenshot("calendar-selected-other-year")

        // Verify "No matching events. Try another filter or search." does NOT exist on Calendar tab
        compose.onNodeWithText(L.text("ui.no_matching_events_try_another_filter_or_search.57812b", false)).assertDoesNotExist()

        // Switch to Events tab and filter by Personal (no personal events exist)
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-filter-4").performClick()

        // Verify "No matching events. Try another filter or search." DOES exist on Events tab
        compose.onNodeWithText(L.text("ui.no_matching_events_try_another_filter_or_search.57812b", false)).assertIsDisplayed()
    }

    @Test
    fun addEventFromDateDetailsPopupOpensEditorWithSelectedDate() {
        start()
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()

        // "Add event" button should be displayed inside Date details popup
        val addEventText = L.text("ui.add_event.bf2f10", false)
        compose.onNodeWithText(addEventText).assertIsDisplayed().performClick()

        // "Date details" popup should close and Custom Event Editor should open with 2026-09-10 pre-filled
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onNodeWithTag("custom-title").assertIsDisplayed()
        compose.onNodeWithTag("custom-date").assertTextContains("2026-09-10")
    }

    @Test
    fun secondClickOnSameDateOpensDateDetailsPopup() {
        start()
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()

        // Clicking the same selected date again re-opens Date details popup
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
    }

    @Test fun widgetEventOpensOnlyEventDetails() {
        val date = LocalDate.of(2026, 9, 24)
        val event = EventRepository.forDate(date).first { it.kind == EventKind.HOLIDAY }
        val nonce = 1L
        compose.setContent {
            CalendarApp(AppSettings(khmer = false, theme = ThemeMode.LIGHT), date,
                openDateRequest = date to nonce,
                openWidgetEventRequest = WidgetEventRequest(date, event.id, nonce)) { }
        }
        val eventDialog = hasText(event.title(false)) and hasAnyAncestor(isDialog())
        // Resolving a widget event runs off the UI thread, so wait for its dialog to arrive.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(eventDialog).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(eventDialog).assertIsDisplayed()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onNode(hasText("Close") and hasAnyAncestor(isDialog())).performClick()
        // Dismissing an event opened from a widget must not reveal Date details underneath.
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun tabletPortraitSupportsLargerFontSizes() = checkTabletFontSizes("portrait")

    @Test
    @Config(qualifiers = "sw800dp-w1280dp-h800dp-land-xhdpi")
    fun tabletLandscapeSupportsLargerFontSizes() = checkTabletFontSizes("landscape")

    private fun checkTabletFontSizes(orientation: String) {
        start()
        compose.onNodeWithText("Settings").performClick()
        val landscape = orientation == "landscape"
        val navigationTag = if (landscape) "navigation-rail" else "bottom-navigation"
        val baselineNavigation = compose.onNodeWithTag(navigationTag).getUnclippedBoundsInRoot()
        for ((scale, expectedSize) in listOf(
            FontScale.PERCENT_120 to if (landscape) 80f else 64f,
            FontScale.PERCENT_130 to if (landscape) 88f else 70.4f,
            FontScale.PERCENT_140 to if (landscape) 92f else 73.6f,
            FontScale.PERCENT_150 to if (landscape) 96f else 76.8f,
        )) {
            compose.onNodeWithTag("font-scale").performClick()
            compose.onNode(hasText(scale.label) and hasAnyAncestor(isPopup())).performClick()
            compose.onNodeWithTag("font-scale").assertTextContains(scale.label)
            val navigation = compose.onNodeWithTag(navigationTag).getUnclippedBoundsInRoot()
            if (landscape) {
                assertEquals(expectedSize, (navigation.right - navigation.left).value, .5f)
                assertEquals((baselineNavigation.bottom - baselineNavigation.top).value, (navigation.bottom - navigation.top).value, .5f)
            } else {
                assertEquals(expectedSize, (navigation.bottom - navigation.top).value, .5f)
                assertEquals((baselineNavigation.right - baselineNavigation.left).value, (navigation.right - navigation.left).value, .5f)
            }
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            AppPreferences(context).write(AppSettings(fontScale = scale))
            assertEquals(scale, AppPreferences(context).read().fontScale)
        }
        screenshot("tablet-$orientation-settings-150")
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        screenshot("tablet-$orientation-calendar-150")
        compose.onNodeWithContentDescription("Choose month and year").performClick()
        compose.onNodeWithTag("month-picker").assert(hasAnyAncestor(isDialog()))
        compose.onNodeWithTag("month-grid").assertExists()
        compose.onNodeWithText("Year (1800–2200)").assertIsDisplayed()
        compose.onNodeWithText("Dec").performScrollTo().assertIsDisplayed()
        screenshot("tablet-$orientation-month-picker-150")
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        compose.onNode(hasText("Events") and hasClickAction()).performClick()
        val header = compose.onNodeWithTag("events-header").getUnclippedBoundsInRoot()
        val nextYear = compose.onNodeWithContentDescription("Next year").getUnclippedBoundsInRoot()
        val add = compose.onNodeWithTag("add-event").getUnclippedBoundsInRoot()
        val content = compose.onNodeWithTag("events-content").getUnclippedBoundsInRoot()
        assertEquals(10f, (header.right - nextYear.right).value, .5f)
        assertEquals(32f, (content.right - add.right).value, .5f)
        assertEquals(32f, (content.bottom - add.bottom).value, .5f)
        org.junit.Assert.assertTrue(add.top > header.bottom)
        screenshot("tablet-$orientation-events-150")
        compose.onNodeWithTag("event-year").performClick()
        compose.onNodeWithTag("event-year-options").assert(hasAnyAncestor(isDialog()))
        compose.onNodeWithText("Year (1800–2200)").assertIsDisplayed()
        screenshot("tablet-$orientation-year-picker-150")
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
    }

    @Test
    fun showWesternZodiacSettingTogglesZodiacInDateDetailsAndBanner() {
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT))
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-zodiac-label", useUnmergedTree = true).assertTextEquals("Big 3")
        compose.onNodeWithTag("western-zodiac-table").assertIsDisplayed()
        compose.onNodeWithTag("date-details-time-chip").assertIsDisplayed()
        compose.onNodeWithTag("western-header-sun", useUnmergedTree = true).assertTextEquals("Sun")
        compose.onNodeWithTag("western-header-moon", useUnmergedTree = true).assertTextEquals("Moon")
        compose.onNodeWithTag("western-header-rising", useUnmergedTree = true).assertTextEquals("Rising")
        compose.onAllNodesWithText("Close").onLast().performClick()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(L.text("ui.show_western_zodiac", false)))
        compose.onNodeWithContentDescription(L.text("ui.show_western_zodiac", false)).assertIsOn().performClick().assertIsOff()

        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()

        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-zodiac-label", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("western-zodiac-table").assertDoesNotExist()
        compose.onNodeWithTag("date-details-time-chip").assertIsDisplayed()
        compose.onAllNodesWithText("Close").onLast().performClick()

        // 2026-09-12 has neither a Buddhist holy day/shaving day nor western zodiac when hidden
        compose.onNode(hasContentDescription("Saturday, 12 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-zodiac-label", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("western-zodiac-table").assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.thngai_sil_buddhist_holy_day.89de73", false)).assertDoesNotExist()
        compose.onNodeWithText(L.text("ui.thngai_kaor_before_a_holy_day.d02977", false)).assertDoesNotExist()
        // The Ganzhi table stays visible regardless of the Western zodiac setting.
        compose.onNodeWithTag("ganzhi-table").assertIsDisplayed()
        compose.onNodeWithTag("ganzhi-sign-day", useUnmergedTree = true).assertExists()
        compose.onAllNodesWithText("Close").onLast().performClick()

        // Its own toggle in the Astrology & Zodiac card hides it.
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasText(L.text("ui.astrology_zodiac", false)))
        compose.onNodeWithText(L.text("ui.astrology_zodiac", false)).assertIsDisplayed()
        compose.onNodeWithContentDescription(L.text("ui.show_western_zodiac", false)).assertIsOff()
        compose.onNodeWithContentDescription(L.text("ui.show_chinese_ganzhi", false)).assertIsOn().performClick().assertIsOff()
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        compose.onNode(hasContentDescription("Saturday, 12 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("ganzhi-table").assertDoesNotExist()
        compose.onNodeWithTag("date-details-time-chip").assertDoesNotExist()
        compose.onAllNodesWithText("Close").onLast().performClick()
    }

    @Test fun dateDetailsSymbolLabelsAlignInKhmer() {
        start(AppSettings(khmer = true, theme = ThemeMode.LIGHT))
        compose.onNode(hasContentDescription("១៣រោច", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        val holy = compose.onNodeWithTag("date-details-holy-label").getUnclippedBoundsInRoot()
        val zodiac = compose.onNodeWithTag("date-details-zodiac-label", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val ganzhi = compose.onNodeWithTag("ganzhi-heading-label", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(holy.left, zodiac.left)
        assertEquals(holy.left, ganzhi.left)
        compose.onNodeWithTag("date-details-zodiac-label", useUnmergedTree = true).assertTextEquals("Big 3")
        compose.onNodeWithTag("western-header-rising", useUnmergedTree = true).assertTextEquals("រះ")
        screenshot("date-details-symbol-label-alignment-khmer")
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun dateDetailsTimeEmojiHasRoomInKhmerPopup() {
        start(AppSettings(khmer = true, theme = ThemeMode.LIGHT, fontScale = FontScale.PERCENT_120))
        val date = LocalDate.of(2026, 9, 18)
        compose.onNode(hasContentDescription(CalendarWords.date(date, true), substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        val westernClock = compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertHasNoClickAction()
        val ganzhiClock = compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertHasNoClickAction()
        val westernBounds = westernClock.getUnclippedBoundsInRoot()
        val ganzhiBounds = ganzhiClock.getUnclippedBoundsInRoot()
        assertTrue(westernBounds.bottom - westernBounds.top > 24.dp)
        assertTrue(ganzhiBounds.bottom - ganzhiBounds.top > 24.dp)
        screenshot("date-details-time-emoji-khmer")
        westernClock.performScrollTo().assertIsDisplayed()
        ganzhiClock.performScrollTo().assertIsDisplayed()
        screenshot("date-details-time-emoji-khmer-scrolled")
    }

    @Test fun pastDateUsesDefaultNoonAndOnlyHeaderOpensTimeAndLocation() {
        start(AppSettings(khmer = false))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("western-sign-sun", useUnmergedTree = true).assertTextEquals("Libra")
        compose.onNodeWithTag("western-sign-moon", useUnmergedTree = true).assertTextEquals("Pisces")
        compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertTextEquals("Sagittarius").assertHasNoClickAction()
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertTextEquals("Horse").assertHasNoClickAction()
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("12:00", substring = true).performClick()
        compose.onNodeWithText("Time and location for Big 3 & Ganzhi").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("12:00", substring = true)
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("western-sign-sun", useUnmergedTree = true).assertTextEquals("Virgo")
        compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertHasNoClickAction()
    }

    @Test fun astrologyTimeInputValidatesTypedValuesAndSavesWheelChanges() {
        start(AppSettings(khmer = false))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.onNodeWithTag("location-time").assertTextContains(L.text("ui.time_hh_mm.8cf351", false))
        for (invalid in listOf("25:00", "12:60", "", "8:35")) {
            compose.onNodeWithTag("location-time").performTextReplacement(invalid)
            compose.onNodeWithTag("location-save").assertIsNotEnabled()
        }
        compose.onNodeWithTag("location-time").performTextReplacement("08:35")
        compose.onNodeWithTag("location-save").assertIsEnabled().performClick()
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("08:35", substring = true)
        chooseDateTime("09", "40")
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("09:40", substring = true)
    }

    private fun chooseDateTime(hour: String, minute: String) {
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.onNodeWithTag("location-time").onChildren().filter(hasClickAction()).onFirst().performClick()
        compose.onNodeWithTag("wheel-hour").performScrollToNode(hasText(hour))
        compose.onNode(hasText(hour) and hasAnyAncestor(hasTestTag("wheel-hour"))).performClick()
        compose.onNodeWithTag("wheel-minute").performScrollToNode(hasText(minute))
        compose.onNode(hasText(minute) and hasAnyAncestor(hasTestTag("wheel-minute"))).performClick()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithTag("location-save").performClick()
    }

    @Test fun todayUsesTodayZoneClockAndNestedEventClosePreservesTheOverride() {
        val zone = TodayTimeZone.CAMBODIA.zone()
        val format = DateTimeFormatter.ofPattern("HH:mm")
        start(AppSettings(khmer = false, todayTimeZone = TodayTimeZone.CAMBODIA),
            customEvents = listOf(CustomEvent(title = "Nested personal event", date = LocalDate.of(2026, 9, 10), time = LocalTime.of(9, 0))))
        val before = LocalTime.now(zone).truncatedTo(ChronoUnit.MINUTES)
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        val shown = compose.onNodeWithTag("date-details-time-chip").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { it.text }
        val after = LocalTime.now(zone).truncatedTo(ChronoUnit.MINUTES)
        assertTrue(shown.contains(before.format(format)) || shown.contains(after.format(format)))
        chooseDateTime("06", "15")
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("06:15", substring = true)
        val morning = compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        chooseDateTime("18", "15")
        val evening = compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        assertTrue(morning != evening)
        compose.onNode(hasText("Nested personal event") and hasAnyAncestor(hasTestTag("date-details-events"))).performScrollTo().performClick()
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("18:15", substring = true)
        screenshot("date-details-after-nested-event")
    }

    @Test fun locationPickerRestoresCatalogAndKeepsManualOverrideLocalToTheDate() {
        start(AppSettings(khmer = false))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("location-lower").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("location-country").assertTextContains("Cambodia")
        compose.onNodeWithTag("location-adm1").assertTextContains("Capital / province")
        compose.onNodeWithTag("location-lower").assertTextContains("ADM 2 · ADM 3")
        compose.onNodeWithTag("location-lower").assertTextContains("Voat Phnum", substring = true)
        assertLocationActions(false, false)
        screenshot("location-picker-catalog-default")
        compose.onNodeWithText("Custom location").performClick()
        assertLocationActions(false, true)
        compose.onNodeWithTag("location-name").performTextInput("Brussels test")
        compose.onNodeWithTag("location-latitude").performTextInput("50.8503, 4.3517")
        compose.onNodeWithTag("location-longitude").assertTextContains("4.3517")
        compose.onNodeWithTag("location-zone").performScrollTo().performTextInput("Europe/Brussels")
        compose.onNode(hasText("Europe/Brussels") and hasAnyAncestor(isPopup())).performClick()
        screenshot("location-picker-manual")
        compose.onNodeWithTag("location-save").assertIsEnabled().performClick()
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("12:00", substring = true)
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.onNodeWithTag("location-name").assertTextContains("Brussels test")
        compose.onNodeWithContentDescription("Delete Brussels test").performClick()
        compose.onNodeWithTag("location-name").assertTextContains("Brussels test")
        compose.onNodeWithTag("location-save").assertIsEnabled().performClick()
        compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertTextContains("Scorpio")
        compose.onNodeWithTag("date-details-time-chip").assertTextContains("12:00", substring = true)
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.onNodeWithText("Custom location").assertExists()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("location-lower").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("location-lower").assertTextContains("Voat Phnum", substring = true)
    }

    @Test fun settingsLocationSearchSavesAdministrativePointAndRestoresHierarchy() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val preferences = AppPreferences(context)
        val state = mutableStateOf(AppSettings(khmer = false))
        compose.setContent {
            CalendarApp(state.value, LocalDate.of(2026, 9, 10)) {
                preferences.write(it)
                state.value = it
            }
        }
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasTestTag("today-time-zone"))
        val timeZoneLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNode(hasAnyAncestor(hasTestTag("today-time-zone")), useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(timeZoneLayouts) }
        assertEquals(1, timeZoneLayouts.single().lineCount)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasTestTag("astrology-default-location"))
        val locationLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNode(hasText("Sangkat Voat...") and hasAnyAncestor(hasTestTag("astrology-default-location")), useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(locationLayouts) }
        assertEquals(1, locationLayouts.single().lineCount)
        compose.onNodeWithTag("astrology-default-location").performClick()
        compose.onNodeWithTag("location-time").assertDoesNotExist()
        compose.onNodeWithTag("location-country").performTextReplacement("Belgium")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Belgium") and hasAnyAncestor(isPopup())).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Belgium") and hasAnyAncestor(isPopup())).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("location-adm1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("location-adm1").assertTextContains("Province / state")
        compose.onNodeWithTag("location-adm1").performTextReplacement("Bruxelles")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Bruxelles-Capitale") and hasAnyAncestor(isPopup())).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Bruxelles-Capitale") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("location-save").assertIsEnabled().performClick()
        assertEquals("BE", AppPreferences(context).read().risingPlace.countryCode)
        assertEquals("Europe/Brussels", AppPreferences(context).read().risingPlace.timeZone)
        compose.onNodeWithTag("astrology-default-location").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("location-lower").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("location-country").assertTextContains("Belgium")
        compose.onNodeWithTag("location-adm1").assertTextContains("Bruxelles-Capitale")
        compose.onNodeWithTag("location-lower").performClick()
        compose.onNodeWithTag("location-lower-options").assertIsDisplayed()
        screenshot("location-picker-belgium-suggestions")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun locationPickerFitsSmallKhmerPhone() = checkLocationPickerLayout(FontScale.PERCENT_120, "small-phone")

    @Test @Config(qualifiers = "w800dp-h360dp-xhdpi")
    fun locationPickerFitsLargeKhmerTextInLandscape() = checkLocationPickerLayout(FontScale.PERCENT_150, "landscape")

    private fun checkLocationPickerLayout(scale: FontScale, name: String) {
        start(AppSettings(khmer = true, theme = ThemeMode.DARK, fontScale = scale))
        val date = LocalDate.of(2026, 9, 24)
        compose.onNode(hasContentDescription(CalendarWords.date(date, true), substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("location-lower").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("location-save").assertIsDisplayed()
        compose.onNodeWithTag("location-adm1").assertTextContains("រាជធានី / ខេត្ត")
        compose.onNodeWithTag("location-lower").assertTextContains("ស្រុក / ខណ្ឌ · ឃុំ / សង្កាត់")
        assertLocationActions(true, false)
        compose.onNodeWithTag("location-lower").performScrollTo().assertIsDisplayed()
        screenshot("location-picker-$name-khmer")
        compose.onNodeWithText("ទីកន្លែងផ្ទាល់ខ្លួន").performClick()
        assertLocationActions(true, true)
        compose.onNodeWithTag("location-zone").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("location-save").assertIsDisplayed().assertIsNotEnabled()
        screenshot("location-picker-$name-manual-khmer")
        compose.onNodeWithText(L.text("ui.cancel.5bf834", true)).performClick()
        compose.onNodeWithTag("date-details-time-chip").assertIsDisplayed()
    }

    @Test fun emptyLocationCatalogShowsGuidanceAndCountryClearHidesSuggestions() {
        start(AppSettings(khmer = false))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-time-chip").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("location-lower").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Clear Country / territory").performClick()
        compose.onNodeWithTag("location-country-options").assertDoesNotExist()
        compose.onNodeWithTag("location-adm1").assertDoesNotExist()
        compose.onNodeWithTag("location-country").performTextReplacement("Singapore")
        compose.onNode(hasText("Singapore") and hasAnyAncestor(isPopup())).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(L.text("location.no_points", false)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("location-adm1").assertDoesNotExist()
        compose.onNodeWithTag("location-save").assertIsNotEnabled()
        compose.onNodeWithText("Custom location").performClick()
        compose.onNodeWithTag("location-zone").assertTextContains("Time zone (city or country)")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    fun groupedTodayEventsKeepTimeOrderAndCalendarWidthCap() {
        val date = LocalDate.of(2026, 9, 27)
        start(AppSettings(khmer = false, theme = ThemeMode.DARK),
            now = Instant.parse("2026-09-27T12:00:00Z"),
            customEvents = listOf(CustomEvent(title = "Later personal", date = date, time = LocalTime.of(17, 0)),
                CustomEvent(title = "First personal", date = date, time = LocalTime.of(9, 0))))
        val card = compose.onNodeWithTag("calendar-month-card").getUnclippedBoundsInRoot()
        assertTrue("Calendar width must be at most 1.25 times its height", (card.right - card.left).value <= (card.bottom - card.top).value * 1.25f + 1f)
        val group = compose.onAllNodesWithTag("event-day-2026-09-27").onLast()
        group.performScrollTo()
        val early = compose.onAllNodesWithText("First personal").onLast().getUnclippedBoundsInRoot()
        val late = compose.onAllNodesWithText("Later personal").onLast().getUnclippedBoundsInRoot()
        assertTrue(early.top < late.top)
        screenshot("grouped-today-events-dark")
        compose.onNode(hasText("Events") and hasClickAction()).performClick()
        compose.onNodeWithTag("event-search").performTextInput("personal")
        compose.onNodeWithTag("event-day-2026-09-27").assertExists()
        assertTrue(compose.onNodeWithText("First personal").getUnclippedBoundsInRoot().top < compose.onNodeWithText("Later personal").getUnclippedBoundsInRoot().top)
        screenshot("grouped-filtered-events")
    }

    @Test fun westernZodiacTableRespectsEmojiSettingAndPersistsChoice() {
        start(AppSettings(khmer = false, useEmojiForWesternZodiac = true))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("western-zodiac-table").assertIsDisplayed()
        compose.onNodeWithTag("western-sign-sun", useUnmergedTree = true).assertTextEquals("♎")
        compose.onNodeWithTag("western-sign-moon", useUnmergedTree = true).assertTextEquals("♓")
        compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertHasNoClickAction()
        screenshot("western-zodiac-table-emoji")
        compose.onAllNodesWithText("Close").onLast().performClick()

        compose.onNodeWithText("Settings").performClick()
        val westernToggle = L.text("ui.show_western_zodiac", false)
        val emojiToggle = L.text("ui.western_emoji_toggle", false)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(westernToggle))
        assertEquals("Show western zodiac", westernToggle)
        assertEquals("Choose between Emoji and name", L.text("ui.western_emoji_subtitle", false))
        assertEquals("ជ្រើសរើសរវាង Emoji និងឈ្មោះ", L.text("ui.western_emoji_subtitle", true))
        assertEquals("ប្រើ Emoji សម្រាប់តារានិករ", L.text("ui.western_emoji_toggle", true))
        compose.onNodeWithText(westernToggle).assertIsDisplayed()
        compose.onNodeWithContentDescription(emojiToggle).performScrollTo().assertIsOn().performClick().assertIsOff()
        screenshot("settings-western-emoji")
        compose.onNodeWithContentDescription(westernToggle).performClick().assertIsOff()
        compose.onNodeWithContentDescription(emojiToggle).assertDoesNotExist()
        // Re-enabling Western zodiac must not override the user's emoji choice.
        compose.onNodeWithContentDescription(westernToggle).performClick().assertIsOn()
        compose.onNodeWithContentDescription(emojiToggle).assertIsOff()

        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("western-sign-sun", useUnmergedTree = true).assertTextEquals("Libra")
        compose.onNodeWithTag("western-sign-moon", useUnmergedTree = true).assertTextEquals("Pisces")
        compose.onNodeWithTag("western-sign-rising", useUnmergedTree = true).assertHasNoClickAction()
        screenshot("western-zodiac-table-names")
        compose.onAllNodesWithText("Close").onLast().performClick()
    }

    @Test fun ganzhiTableStartsWithAnHourForTodayAndRespectsEmojiSetting() {
        start(AppSettings(khmer = false, useEmojiForGanzhiAnimals = true))
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-table").assertIsDisplayed()
        compose.onNodeWithTag("ganzhi-header-year", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-header-month", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-header-day", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithTag("ganzhi-clash-hour", useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithTag("ganzhi-sign-day", useUnmergedTree = true).assertTextEquals("🐮")
        compose.onNodeWithTag("ganzhi-clash-day", useUnmergedTree = true).assertTextEquals("🐐")
        screenshot("ganzhi-table-emoji")
        compose.onAllNodesWithText("Close").onLast().performClick()

        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-clash-hour", useUnmergedTree = true).assertExists()
        screenshot("ganzhi-table-today-hour")
        compose.onAllNodesWithText("Close").onLast().performClick()

        compose.onNodeWithText("Settings").performClick()
        val ganzhiToggle = L.text("ui.show_chinese_ganzhi", false)
        val emojiToggle = L.text("ui.ganzhi_emoji_toggle", false)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(ganzhiToggle))
        assertEquals("Show Chinese Ganzhi (干支)", ganzhiToggle)
        assertEquals("បង្ហាញហោរាសាស្ត្រចិន (干支)", L.text("ui.show_chinese_ganzhi", true))
        for (language in listOf(false, true)) {
            assertEquals(L.text("ui.show_western_zodiac_subtitle", language), L.text("ui.show_chinese_ganzhi_subtitle", language))
            assertEquals(L.text("ui.western_emoji_subtitle", language), L.text("ui.ganzhi_emoji_subtitle", language))
        }
        compose.onNodeWithText(ganzhiToggle).assertIsDisplayed()
        compose.onNodeWithContentDescription(emojiToggle).performScrollTo().assertIsOn().performClick().assertIsOff()
        screenshot("settings-ganzhi-emoji")
        compose.onNodeWithContentDescription(ganzhiToggle).performClick().assertIsOff()
        compose.onNodeWithContentDescription(emojiToggle).assertDoesNotExist()
        // Re-enabling Ganzhi must not override the user's emoji choice.
        compose.onNodeWithContentDescription(ganzhiToggle).performClick().assertIsOn()
        compose.onNodeWithContentDescription(emojiToggle).assertIsOff()
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        compose.onNode(hasContentDescription("Thursday, 24 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-sign-day", useUnmergedTree = true).assertTextEquals("Ox")
        compose.onNodeWithTag("ganzhi-clash-day", useUnmergedTree = true).assertTextEquals("Goat")
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithTag("ganzhi-clash-hour", useUnmergedTree = true).assertHasNoClickAction()
        screenshot("ganzhi-table-english-names")
    }

    @Test fun ganzhiAnimalNamesUseKhmerWhenEmojiIsOff() {
        start(AppSettings(khmer = true, theme = ThemeMode.LIGHT, useEmojiForGanzhiAnimals = false))
        compose.onNode(hasContentDescription("១៣កើត", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-sign-day", useUnmergedTree = true).assertTextEquals("ឆ្លូវ")
        compose.onNodeWithTag("ganzhi-clash-day", useUnmergedTree = true).assertTextEquals("មមែ")
        compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithTag("ganzhi-clash-hour", useUnmergedTree = true).assertHasNoClickAction()
        screenshot("ganzhi-table-khmer-names")
        compose.onNodeWithText(L.text("ui.close.7df7dc", true)).performClick()
        compose.onNodeWithText(L.text("ui.settings.0e0a4f", true)).performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(L.text("ui.show_chinese_ganzhi", true)))
        compose.onNodeWithText(L.text("ui.show_chinese_ganzhi", true)).assertIsDisplayed()
        assertEquals("ប្រើ Emoji សម្រាប់សត្វ 干支", L.text("ui.ganzhi_emoji_toggle", true))
        compose.onNodeWithText(L.text("ui.ganzhi_emoji_toggle", true)).performScrollTo().assertIsDisplayed()
        screenshot("settings-ganzhi-khmer")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun ganzhiEmojiColumnsFitNarrowPhoneWithoutScrolling() {
        start(AppSettings(khmer = false, useEmojiForGanzhiAnimals = true))
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        val columns = compose.onNodeWithTag("ganzhi-columns", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val hour = compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).getUnclippedBoundsInRoot()
        screenshot("ganzhi-table-narrow-emoji")
        assertTrue("hour=$hour columns=$columns", hour.right <= columns.right)
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun ganzhiHourScrollsWhileRowLabelsStayVisibleOnNarrowPhone() {
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT, useEmojiForGanzhiAnimals = false))
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-columns", useUnmergedTree = true).assert(hasScrollAction())
        val labelsBefore = compose.onNodeWithTag("ganzhi-row-labels", useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithTag("ganzhi-columns", useUnmergedTree = true).performTouchInput { swipeLeft() }
        compose.onNodeWithTag("astrology-details-dialog").assertDoesNotExist()
        assertTrue(compose.onNodeWithTag("ganzhi-columns", useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value() > 0f)
        compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ganzhi-sign-hour", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("ganzhi-clash-hour", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(labelsBefore, compose.onNodeWithTag("ganzhi-row-labels", useUnmergedTree = true).getUnclippedBoundsInRoot())
        screenshot("ganzhi-table-narrow-names-scrolled")
        // Header taps share the same action as the sign and clash rows.
        compose.onNodeWithTag("ganzhi-header-hour", useUnmergedTree = true).performTouchInput { click() }
        compose.onNodeWithTag("astrology-details-title").assertTextEquals("Chinese Ganzhi (干支)")
    }

    @Test fun ganzhiTableKeepsDayOutsideTheSolarTermRange() {
        val date = LocalDate.of(1800, 9, 10)
        start(now = Instant.parse("1800-09-10T12:00:00Z"))
        compose.onNode(hasContentDescription(CalendarWords.date(date, false), substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("ganzhi-sign-year", useUnmergedTree = true).assertTextEquals("—")
        compose.onNodeWithTag("ganzhi-sign-month", useUnmergedTree = true).assertTextEquals("—")
        compose.onNodeWithTag("ganzhi-sign-day", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(L.text("ui.ganzhi_solar_range", false)).assertIsDisplayed()
    }

    @Test fun clickingDateColumnInEventsListOpensDateDetailsDialog() {
        start(AppSettings(khmer = false), now = Instant.parse("2026-01-07T12:00:00Z"))
        compose.onNodeWithText("Events").performClick()
        // 1. Clicking date column opens date details dialog
        compose.onNodeWithTag("event-date-column-2026-01-07").performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onAllNodesWithText("Close").onLast().performClick()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()

        // 2. Clicking the event row opens the event details dialog
        compose.onNodeWithText("Victory Over Genocide Day · 47th").performClick()
        compose.onNodeWithTag("date-details-title").assertDoesNotExist()
        compose.onAllNodesWithText("Victory Over Genocide Day · 47th").onLast().assertIsDisplayed()
    }

    @Test fun addingEventFromCalendarTabStaysOnCalendarTabAndEventsTabDefaultsToAllFilter() {
        start(AppSettings(khmer = false), now = Instant.parse("2026-09-10T12:00:00Z"))
        // 1. Open date details on calendar tab and click Add event
        compose.onNode(hasContentDescription("Thursday, 10 September", substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithText(L.text("ui.add_event.bf2f10", false)).performClick()

        // 2. Custom event editor opens
        compose.onNodeWithTag("custom-title").performTextInput("My Calendar Event")
        compose.onNodeWithText(L.text("ui.save.1b0623", false)).performScrollTo().performClick()

        // 3. Must stay on the Calendar tab, not auto switch to Events tab
        compose.onNodeWithTag("month-grid").assertIsDisplayed()
        compose.onNodeWithTag("events-content").assertDoesNotExist()

        // 4. When switching to Events tab, filter must default to "All" (0), NOT "Personal" (4)
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("events-content").assertIsDisplayed()
        compose.onNodeWithTag("event-filter-0").assertIsSelected()
        compose.onNodeWithTag("event-filter-4").assertIsNotSelected()

        // 5. Clicking personal filter displays the newly created custom event
        compose.onNodeWithTag("event-filter-4").performClick().assertIsSelected()
        compose.onAllNodesWithText("My Calendar Event").onFirst().assertIsDisplayed()
    }

    @Test fun personalEventDisplaysTimeInTitleAndKeepsTimezoneInSubtitle() {
        val date = LocalDate.of(2026, 9, 10)
        val customEvent = CustomEvent(
            id = "custom-test-1",
            title = "Test",
            date = date,
            time = LocalTime.of(9, 0),
            zoneId = "Europe/Paris"
        )
        start(AppSettings(khmer = true, todayTimeZone = TodayTimeZone.LOCAL), customEvents = listOf(customEvent), now = Instant.parse("2026-09-10T07:00:00Z"))
        compose.onNodeWithText(L.text("ui.events.11d867", true)).performClick()
        compose.onNodeWithTag("event-filter-4").performClick().assertIsSelected()

        // 1. Title displays "Test" and time "09:00" in title row
        compose.onAllNodesWithText("Test").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("09:00").onFirst().assertIsDisplayed()

        // 2. Subtitle displays "ផ្ទាល់ខ្លួន · ម៉ោងក្នុងតំបន់ (UTC+2)"
        compose.onNode(hasText("ផ្ទាល់ខ្លួន · ម៉ោងក្នុងតំបន់ (UTC+2)", substring = true)).assertIsDisplayed()
    }

    @Test fun dateDetailsPopupDisplaysTimeInTitleAndKeepsTimezoneInSubtitle() {
        val date = LocalDate.of(2026, 9, 10)
        val customEvent = CustomEvent(
            id = "custom-test-popup",
            title = "PopupTest",
            date = date,
            time = LocalTime.of(9, 0),
            zoneId = "Europe/Paris"
        )
        start(AppSettings(khmer = true, todayTimeZone = TodayTimeZone.LOCAL), customEvents = listOf(customEvent), now = Instant.parse("2026-09-10T07:00:00Z"))
        // Open Date Details popup by clicking 10 September cell
        compose.onNode(hasContentDescription(CalendarWords.date(date, true), substring = true) and hasAnyAncestor(hasTestTag("month-grid"))).performClick()
        compose.onNodeWithTag("date-details-title").assertIsDisplayed()
        compose.onNodeWithTag("date-details-events").assertIsDisplayed()

        // 1. Title displays "PopupTest" and time "09:00" in date details event item
        compose.onNode(hasText("PopupTest") and hasAnyAncestor(hasTestTag("date-details-events"))).assertIsDisplayed()
        compose.onNode(hasText("09:00") and hasAnyAncestor(hasTestTag("date-details-events"))).assertIsDisplayed()

        // 2. Subtitle displays "ផ្ទាល់ខ្លួន · ម៉ោងក្នុងតំបន់ (UTC+2)"
        compose.onNode(hasText("ផ្ទាល់ខ្លួន · ម៉ោងក្នុងតំបន់ (UTC+2)", substring = true) and hasAnyAncestor(hasTestTag("date-details-events"))).assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi")
    fun lunarLabelsRefitWhenFontSizeChangesWithoutChangingMonth() {
        val settings = mutableStateOf(AppSettings(khmer = true, fontScale = FontScale.PERCENT_80))
        val date = LocalDate.of(2026, 10, 10)
        compose.setContent { CalendarApp(settings.value, date) { settings.value = it } }
        val lunarDates = (1..31).map { com.rsgkh.calendar.domain.KhmerCalendar.fromGregorian(date.withDayOfMonth(it)) }
        for (scale in listOf(FontScale.PERCENT_80, FontScale.PERCENT_150, FontScale.PERCENT_80)) {
            compose.runOnIdle { settings.value = settings.value.copy(fontScale = scale) }
            val compact = scale == FontScale.PERCENT_150
            val expected = lunarDates.map { if (compact) it.compactLabel(true) else it.shortLabel(true) }.toSet()
            for (label in expected) {
                val nodes = compose.onAllNodes(hasText(label) and hasAnyAncestor(hasTestTag("month-grid")), useUnmergedTree = true)
                assertTrue("Missing lunar label $label at $scale", nodes.fetchSemanticsNodes().isNotEmpty())
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                nodes.onFirst().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertTrue("Clipped lunar label $label at $scale", layouts.none { it.isLineEllipsized(0) })
            }
        }
    }

    @Test fun holidayAndPersonalColorsReachCalendarEventRowsAndDialogs() {
        val settings = AppSettings(khmer = false, theme = ThemeMode.LIGHT)
        val holidayDate = LocalDate.of(2026, 1, 7)
        val personalDate = holidayDate.plusDays(1)
        val custom = listOf(
            CustomEvent(id = "holiday-meeting", title = "Holiday meeting", date = holidayDate, time = LocalTime.NOON),
            CustomEvent(id = "regular-meeting", title = "Regular meeting", date = personalDate, time = LocalTime.NOON),
        )
        lateinit var colors: androidx.compose.material3.ColorScheme
        compose.setContent {
            com.rsgkh.calendar.ui.CalendarTheme(settings) { colors = androidx.compose.material3.MaterialTheme.colorScheme }
            CalendarApp(settings, holidayDate, customEvents = custom) {}
        }
        fun textColor(matcher: SemanticsMatcher): androidx.compose.ui.graphics.Color {
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onAllNodes(matcher, useUnmergedTree = true).onLast()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts.single().layoutInput.style.color
        }
        for ((date, expected) in listOf(holidayDate to colors.tertiary, personalDate to colors.onSurface)) {
            val cell = hasContentDescription(CalendarWords.date(date, false), substring = true)
            assertEquals(expected, textColor(hasText(date.dayOfMonth.toString()) and hasAnyAncestor(cell) and hasAnyAncestor(hasTestTag("month-grid"))))
        }
        compose.onNodeWithText("Events").performClick()
        for ((date, expected) in listOf(holidayDate to colors.tertiary, personalDate to colors.onSurface)) {
            compose.onNodeWithTag("events-scroll").performScrollToNode(hasTestTag("event-date-column-$date"))
            assertEquals(expected, textColor(hasText(date.dayOfMonth.toString()) and hasAnyAncestor(hasTestTag("event-date-column-$date"))))
        }
        compose.onNodeWithText("Regular meeting").performClick()
        assertEquals(androidx.compose.ui.graphics.Color(0xFF007E80), textColor(hasText("Regular meeting")))
        compose.onAllNodesWithText("Close").onLast().performClick()
        val holidayTitle = EventRepository.forDate(holidayDate).first { it.kind == EventKind.HOLIDAY }.title(false)
        compose.onNodeWithTag("events-scroll").performScrollToNode(hasText(holidayTitle))
        compose.onNodeWithText(holidayTitle).performClick()
        assertEquals(colors.tertiary, textColor(hasText(holidayTitle)))
    }

    @Test fun eventsTabSwipeLeftAndRightNavigatesYears() {
        start(AppSettings(khmer = false), now = Instant.parse("2026-09-10T07:00:00Z"))
        compose.onNodeWithText("Events").performClick()
        compose.onNodeWithTag("event-year").assertTextEquals("2026")

        // Swipe left -> advance to 2027
        compose.onNodeWithTag("events-content").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("event-year").assertTextEquals("2027")

        // Swipe right -> return to 2026
        compose.onNodeWithTag("events-content").performTouchInput { swipeRight() }
        compose.onNodeWithTag("event-year").assertTextEquals("2026")

        // Swipe right again -> go back to 2025
        compose.onNodeWithTag("events-content").performTouchInput { swipeRight() }
        compose.onNodeWithTag("event-year").assertTextEquals("2025")
        compose.onNodeWithTag("events-scroll").performTouchInput { swipeUp() }
        compose.onNodeWithTag("event-year").assertTextEquals("2025")
        for (year in listOf(1800, 2200)) {
            compose.onNodeWithContentDescription("Choose year").performClick()
            compose.onNodeWithTag("event-year-input").performTextReplacement(year.toString())
            compose.onNodeWithText("Go").performClick()
            compose.onNodeWithTag("events-content").performTouchInput {
                if (year == 1800) swipeRight() else swipeLeft()
            }
            compose.onNodeWithTag("event-year").assertTextEquals(year.toString())
        }
    }

    @Test fun calendarHeaderArtworkRendersInLightAndDarkModes() {
        val state = mutableStateOf(AppSettings(khmer = true, theme = ThemeMode.LIGHT, accent = Accent.AMBER))
        val today = LocalDate.of(2026, 12, 10)
        compose.setContent { CalendarApp(state.value, today) { state.value = it } }
        for (dark in listOf(false, true)) {
            for (khmer in listOf(true, false)) {
                compose.runOnIdle {
                    state.value = state.value.copy(
                        khmer = khmer,
                        theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                    )
                }
                val labels = if (khmer) listOf("២០២៦", "ព.ស. ២៥៧០", "ធ្នូ", "ថ្ងៃនេះ") else listOf("2026", "BE 2570", "December", "Today")
                for (label in labels) {
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("calendar-header")))
                        .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    val layout = layouts.single()
                    assertEquals(1, layout.lineCount)
                    assertFalse("Ellipsized header label: $label", layout.isLineEllipsized(0))
                }
                screenshot("calendar-header-${if (khmer) "km" else "en"}-${if (dark) "dark" else "light"}")
            }
        }
    }

    @Test fun headerBackgroundSettingTogglesArtworkFromSettings() {
        start(AppSettings(khmer = false, theme = ThemeMode.LIGHT))
        compose.onNodeWithTag("calendar-header-background").assertExists()

        compose.onNodeWithText("Settings").performClick()
        val label = L.text("ui.header_background", false)
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(label))
        compose.onNodeWithContentDescription(label).assertIsOn().performClick().assertIsOff()

        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithTag("calendar-header-background").assertDoesNotExist()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithTag("settings-scroll").performScrollToNode(hasContentDescription(label))
        compose.onNodeWithContentDescription(label).assertIsOff().performClick().assertIsOn()

        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithTag("calendar-header-background").assertExists()
    }

    @Test fun customEventEditorShowsNotificationActionWhenDisabledOrMissingAccess() {
        val state = mutableStateOf(
            AppSettings(
                khmer = true,
                theme = ThemeMode.DARK,
                accent = Accent.AMBER,
                notificationsEnabled = false,
                pushCustomEvents = false,
            )
        )
        val access = mutableStateOf(NotificationAccess(canPost = false, exact = false))
        var openedSystemSettings = 0
        var openedExactSettings = 0
        compose.setContent {
            CalendarApp(
                settings = state.value,
                today = LocalDate.of(2026, 12, 10),
                notificationAccess = access.value,
                onOpenNotificationSettings = {
                    openedSystemSettings++
                    access.value = access.value.copy(canPost = true)
                    state.value = state.value.copy(notificationsEnabled = true)
                },
                onAllowExact = {
                    openedExactSettings++
                    access.value = access.value.copy(exact = true)
                },
            ) { state.value = it }
        }

        compose.onNodeWithText("ព្រឹត្តិការណ៍").performClick()
        compose.onNodeWithTag("add-event").performClick()
        compose.onNodeWithTag("custom-title").performTextInput("កិច្ចប្រជុំ")

        // 1. Both app toggle and OS notification access are off -> prompts to turn on notifications.
        val action = compose.onNodeWithTag("custom-notification-action")
        action.performScrollTo().assertIsDisplayed().assertTextEquals(L.text("event.turn_on_notifications", true))
        screenshot("custom-editor-turn-on-notifications-km-dark")
        action.performClick()
        assertEquals(1, openedSystemSettings)
        assertTrue(state.value.notificationsEnabled)

        // 2. Notifications enabled, exact alarm permission missing -> prompts to allow reminder.
        action.performScrollTo().assertIsDisplayed().assertTextEquals(L.text("event.allow_reminder", true))
        val actionBounds = action.getUnclippedBoundsInRoot()
        val saveBounds = compose.onNodeWithText(L.text("ui.save.1b0623", true)).getUnclippedBoundsInRoot()
        assertTrue("Expected compact reminder button on the same row as Save", actionBounds.top < saveBounds.bottom && saveBounds.top < actionBounds.bottom)
        screenshot("custom-editor-allow-precise-km-dark")
        action.performClick()
        assertEquals(1, openedExactSettings)

        // 3. Exact alarm granted, personal alerts toggled off -> prompts to enable personal alerts.
        action.performScrollTo().assertIsDisplayed().assertTextEquals(L.text("event.turn_on_personal_notifications", true))
        action.performClick()
        assertTrue(state.value.pushCustomEvents)

        // 4. All notification requirements met -> action disappears and typed draft stays intact.
        action.assertDoesNotExist()
        compose.onNodeWithTag("custom-title").assertTextContains("កិច្ចប្រជុំ")

        // 5. Disabling notifications in-place with OS permission already granted re-enables immediately without OS settings.
        compose.runOnIdle {
            state.value = state.value.copy(khmer = false, notificationsEnabled = false)
        }
        action.performScrollTo().assertIsDisplayed().assertTextEquals(L.text("event.turn_on_notifications", false))
        screenshot("custom-editor-turn-on-notifications-en-dark")
        action.performClick()
        assertEquals(1, openedSystemSettings)
        assertTrue(state.value.notificationsEnabled)
        action.assertDoesNotExist()
    }
}

