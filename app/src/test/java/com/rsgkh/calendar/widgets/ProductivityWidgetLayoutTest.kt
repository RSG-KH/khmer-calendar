// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.CalendarEvent
import com.rsgkh.calendar.data.DateBasis
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.FontScale
import com.rsgkh.calendar.notifications.EventNotifications
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProductivityWidgetLayoutTest {
    @Test fun detailsAndTimezoneRespondToWidthAndHeightBreakpoints() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = collectionSnapshot()
        val strings = WidgetStrings(context, snapshot.settings.khmer)
        data class Layout(val width: Int, val height: Int, val details: Boolean, val timezone: Boolean)
        val cases = listOf(
            Layout(314, 160, details = false, timezone = false),
            Layout(315, 160, details = false, timezone = true),
            Layout(329, 160, details = false, timezone = true),
            Layout(330, 119, details = false, timezone = true),
            Layout(330, 120, details = true, timezone = true),
        )
        cases.forEach { (width, height, details, timezone) ->
            val views = ProductivityWidgetRenderer.build(context, snapshot, 102, width.toFloat(), height.toFloat())
            val root = NativeWidgetTestHost(context, views, width, height).root
            assertEquals(details, root.findViewById<View>(R.id.productivity_details).visibility == View.VISIBLE)
            assertEquals(timezone, root.findViewById<View>(R.id.productivity_timezone).visibility == View.VISIBLE)
            assertEquals(strings(R.string.widget_refresh), root.findViewById<View>(R.id.productivity_refresh).contentDescription)
        }
    }

    @Test fun cardsAndCollectionRowsKeepIndependentDatesAcrossReapply() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun build(snapshot: WidgetSnapshot) = ProductivityWidgetRenderer.build(context, snapshot, 102, 360f, 260f)
        val initial = collectionSnapshot()
        val host = NativeWidgetTestHost(context, build(initial), 360, 260)
        val todayCard = host.root.findViewById<View>(R.id.productivity_today_card)
        val tomorrowCard = host.root.findViewById<View>(R.id.productivity_tomorrow_card)
        val todayList = host.root.findViewById<ListView>(R.id.productivity_today_list)
        val tomorrowList = host.root.findViewById<ListView>(R.id.productivity_tomorrow_list)
        val todayEmpty = host.root.findViewById<TextView>(R.id.productivity_today_empty)
        val tomorrowEmpty = host.root.findViewById<TextView>(R.id.productivity_tomorrow_empty)

        assertClick(context, todayCard, initial.current)
        assertClick(context, tomorrowCard, initial.tomorrow)
        assertClick(context, host.root.findViewById(R.id.productivity_today_heading), initial.current)
        assertClick(context, host.root.findViewById(R.id.productivity_tomorrow_heading), initial.tomorrow)
        for ((list, day) in listOf(todayList to initial.current, tomorrowList to initial.tomorrow)) {
            assertEquals(View.VISIBLE, list.visibility)
            assertEquals(1, list.count)
            repeat(2) {
                host.tapRow(list, 0)
                assertWidgetLaunch(context, day.date, day.items.single().eventId)
            }
        }

        val empty = collectionSnapshot(initial.today.plusDays(1)) { emptyList() }
        host.reapply(build(empty))
        val noEvents = WidgetStrings(context, empty.settings.khmer)(R.string.widget_no_events)
        assertTrue(listOf(todayList, tomorrowList).all { it.visibility == View.GONE && it.count == 0 })
        for (status in listOf(todayEmpty, tomorrowEmpty)) {
            assertEquals(View.VISIBLE, status.visibility)
            assertEquals(noEvents, status.text.toString())
        }
        assertClick(context, todayCard, empty.current)
        assertClick(context, tomorrowCard, empty.tomorrow)
        assertClick(context, todayEmpty, empty.current)
        assertClick(context, tomorrowEmpty, empty.tomorrow)

        val restored = collectionSnapshot(empty.today) { offset ->
            listOf(WidgetItem("New $offset", null, EventKind.OBSERVANCE, "new:$offset"))
        }
        host.reapply(build(restored))
        assertTrue(listOf(todayEmpty, tomorrowEmpty).all { it.visibility == View.GONE })
        for ((list, day) in listOf(todayList to restored.current, tomorrowList to restored.tomorrow)) {
            assertEquals(View.VISIBLE, list.visibility)
            assertEquals(day.items.single().title,
                list.getChildAt(0).findViewById<TextView>(R.id.productivity_event_text).text.toString())
            host.tapRow(list, 0)
            assertWidgetLaunch(context, day.date, day.items.single().eventId)
        }
    }

    @Test fun redactedRowsShowOnlyACountAndOpenOnlyTheDate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = collectionSnapshot()
        val strings = WidgetStrings(context, initial.settings.khmer)
        val privateEvent = CalendarEvent("secret-id", initial.today, "Private meeting", "Private meeting",
            EventKind.CUSTOM, DateBasis.USER, LocalTime.of(9, 15))
        fun snapshot(redact: Boolean) = collectionSnapshot(initial.today,
            initial.settings.copy(widgetHidePersonalDetails = redact)) { offset ->
            WidgetDataSource.displayItems(listOf(privateEvent.copy(date = initial.today.plusDays(offset))), redact, strings)
        }
        fun build(snapshot: WidgetSnapshot) = ProductivityWidgetRenderer.build(context, snapshot, 102, 360f, 260f)
        val host = NativeWidgetTestHost(context, build(snapshot(false)), 360, 260)
        val list = host.root.findViewById<ListView>(R.id.productivity_today_list)
        assertTrue(list.getChildAt(0).findViewById<TextView>(R.id.productivity_event_text).text.contains("Private meeting"))

        host.reapply(build(snapshot(true)))
        assertEquals(1, list.count)
        val text = list.getChildAt(0).findViewById<TextView>(R.id.productivity_event_text).text.toString()
        assertEquals(strings(R.string.widget_personal_count_one, strings.number(1)), text)
        assertFalse(text.contains("Private meeting"))
        assertFalse(text.contains("9:15"))
        host.tapRow(list, 0)
        val intent = assertWidgetLaunch(context, initial.today, null)
        assertEquals(setOf(EventNotifications.EXTRA_DATE), intent.extras?.keySet())
        assertFalse(intent.dataString.orEmpty().contains("secret-id"))
    }

    @Test fun shortLandscapeGivesBothEventListsAFullyVisibleRow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = collectionSnapshot()
        val density = context.resources.displayMetrics.density
        data class Case(val width: Int, val height: Int, val scale: FontScale)
        val cases = listOf(
            Case(620, 84, FontScale.PERCENT_100),
            Case(420, 122, FontScale.PERCENT_100),
            Case(400, 122, FontScale.PERCENT_150),
        )
        for (case in cases) {
            val snapshot = initial.copy(settings = initial.settings.copy(widgetFontScale = case.scale))
            val views = ProductivityWidgetRenderer.build(context, snapshot, 102, case.width.toFloat(), case.height.toFloat())
            val host = NativeWidgetTestHost(context, views, case.width, case.height)
            val today = host.root.findViewById<View>(R.id.productivity_today_card)
            val tomorrow = host.root.findViewById<View>(R.id.productivity_tomorrow_card)
            assertEquals("$case", View.GONE, host.root.findViewById<View>(R.id.productivity_details).visibility)
            assertEquals("$case", today.top, tomorrow.top)
            assertTrue("$case: Tomorrow should be beside Today", tomorrow.left >= today.right)
            for ((id, day) in listOf(R.id.productivity_today_list to snapshot.current,
                R.id.productivity_tomorrow_list to snapshot.tomorrow)) {
                val list = host.root.findViewById<ListView>(id)
                assertEquals("$case: ${day.date}", View.VISIBLE, list.visibility)
                assertTrue("$case: ${day.date} list is only ${list.width / density}dp wide", list.width >= 90 * density)
                val row = requireNotNull(list.getChildAt(0)) { "$case: ${day.date} has no visible row" }
                assertTrue("$case: ${day.date} row bottom is ${row.bottom}px in a ${list.height}px list",
                    row.height > 0 && row.bottom <= list.height)
                host.tapRow(list, 0)
                assertWidgetLaunch(context, day.date, day.items.single().eventId)
            }
        }
    }

    private fun assertClick(context: Context, card: View, day: WidgetDay) {
        assertTrue(card.performClick())
        assertWidgetLaunch(context, day.date, null)
    }
}
