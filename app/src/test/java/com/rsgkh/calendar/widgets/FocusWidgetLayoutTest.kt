// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.FontScale
import java.time.LocalDate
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
class FocusWidgetLayoutTest {
    @Test fun resizingAndFontScalingKeepTodaysEventsReadable() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val baseSnapshot = collectionSnapshot()
        data class Case(val height: Int, val scale: FontScale, val systemScale: Float, val listCount: Int)
        val cases = listOf(
            Case(140, FontScale.PERCENT_100, 1f, 3),
            Case(190, FontScale.PERCENT_100, 1f, 3),
            Case(220, FontScale.PERCENT_100, 1f, 3),
            Case(240, FontScale.PERCENT_100, 1f, 3),
            Case(240, FontScale.PERCENT_150, 1f, 3),
            Case(400, FontScale.PERCENT_200, 1f, 3),
            Case(400, FontScale.PERCENT_150, 1.3f, 3),
        )
        for (khmer in listOf(false, true)) for (case in cases) {
            val context = baseContext.createConfigurationContext(Configuration(baseContext.resources.configuration).apply {
                fontScale = case.systemScale
            })
            val snapshot = baseSnapshot.copy(settings = baseSnapshot.settings.copy(khmer = khmer, widgetFontScale = case.scale))
            val views = FocusWidgetRenderer.build(context, snapshot, 101, 280f, case.height.toFloat())
            val root = NativeWidgetTestHost(context, views, 280, case.height).root
            val density = context.resources.displayMetrics.density
            val lists = root.descendants.filterIsInstance<ListView>().toList()
            val label = "$case, khmer=$khmer"
            assertEquals(label, case.listCount, lists.size)
            val minimumRow = 30 * case.scale.multiplier * case.systemScale * density
            assertTrue("$label: current-day viewport is only ${lists.first().height / density}dp", lists.first().height >= minimumRow)
            assertTrue("$label: adjacent viewport heights ${lists.drop(1).map { it.height / density }}", lists.drop(1).all { it.height >= 20 * density })
        }
    }

    @Test fun tightHeightHidesBothFooterAndGapUntilTheyFit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = collectionSnapshot()
        val largeText = initial.copy(settings = initial.settings.copy(widgetFontScale = FontScale.PERCENT_150))
        fun views(snapshot: WidgetSnapshot) = FocusWidgetRenderer.build(context, snapshot, 101, 280f, 140f)
        val host = NativeWidgetTestHost(context, views(largeText), 280, 140)
        val footer = host.root.findViewById<View>(R.id.focus_footer)
        val gap = host.root.findViewById<View>(R.id.focus_footer_gap)
        assertEquals(View.GONE, footer.visibility)
        assertEquals(View.GONE, gap.visibility)

        host.reapply(views(initial))
        assertEquals(View.VISIBLE, footer.visibility)
        assertEquals(View.VISIBLE, gap.visibility)
    }

    @Test fun focusAndProductivityWidgetsRenderExpectedMoonPhaseEmoji() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cases = listOf(
            LocalDate.of(2026, 10, 12) to "🌒", // 1 កើត (waxing crescent)
            LocalDate.of(2026, 10, 19) to "🌓", // 8 កើត (first quarter)
            LocalDate.of(2026, 10, 31) to "🌖", // 5 រោច (waning gibbous)
            LocalDate.of(2026, 11, 3) to "🌗",  // 8 រោច (last quarter)
            LocalDate.of(2026, 11, 9) to "🌑",  // 14 រោច of 29-day Assoch (new moon)
        )
        for ((date, expectedEmoji) in cases) {
            val snapshot = collectionSnapshot(date) { emptyList() }
            for ((name, build) in listOf(
                "Focus" to FocusWidgetRenderer::build,
                "Productivity" to ProductivityWidgetRenderer::build,
            )) {
                val views = build(context, snapshot, 101, 360f, 180f)
                val root = NativeWidgetTestHost(context, views, 360, 180).root
                val texts = root.descendants.filterIsInstance<TextView>()
                    .filter { it.visibility == View.VISIBLE }.map { it.text.toString() }.toList()
                assertTrue("$name on $date expected $expectedEmoji in $texts",
                    texts.any { it.contains(expectedEmoji) })
            }
        }
    }

    @Test fun realCollectionsReapplyFromPopulatedToEmptyAndBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = collectionSnapshot()
        fun build(snapshot: WidgetSnapshot) = FocusWidgetRenderer.build(context, snapshot, 101, 300f, 280f)
        val host = NativeWidgetTestHost(context, build(initial), 300, 280)
        val root = host.root
        val lists = listOf(R.id.focus_yesterday_list, R.id.focus_today_list, R.id.focus_tomorrow_list)
            .map { root.findViewById<ListView>(it) }
        val statuses = listOf(R.id.focus_yesterday_status, R.id.focus_today_empty, R.id.focus_tomorrow_status)
            .map { root.findViewById<TextView>(it) }
        assertTrue(lists.all { it.visibility == View.VISIBLE && it.count == 1 })
        assertTrue(statuses.all { it.visibility == View.GONE })

        val empty = collectionSnapshot(initial.today) { emptyList() }
        host.reapply(build(empty.copy(yesterday = empty.yesterday.copy(unavailable = true))))
        val strings = WidgetStrings(context, initial.settings.khmer)
        assertTrue(lists.all { it.visibility == View.GONE && it.count == 0 })
        assertEquals(strings(R.string.widget_events_unavailable), statuses[0].text.toString())
        assertTrue(statuses[1].text.contains(strings(R.string.widget_no_events)))
        assertEquals(strings(R.string.widget_no_events), statuses[2].text.toString())
        assertTrue(statuses.all { it.visibility == View.VISIBLE })

        val updated = collectionSnapshot(initial.today.plusDays(2)) { offset ->
            listOf(WidgetItem("Updated $offset", "10:15", EventKind.CUSTOM, "new:$offset"))
        }
        host.reapply(build(updated))
        assertTrue(lists.all { it.visibility == View.VISIBLE && it.count == 1 })
        assertTrue(statuses.all { it.visibility == View.GONE })
        lists.forEachIndexed { index, list ->
            val offset = index - 1
            val rowText = if (offset == 0) R.id.focus_today_event_text else R.id.focus_adjacent_event_text
            val text = list.getChildAt(0).findViewById<TextView>(rowText).text.toString()
            val spacing = if (offset == 0) "  " else " "
            assertTrue(text.contains("10:15${spacing}Updated $offset"))
            host.tapRow(list, 0)
            assertWidgetLaunch(context, updated.today.plusDays(offset.toLong()), "new:$offset")
        }
    }

    @Test fun sizeMapsKeepEveryRowWhenDenseCollectionsNeedASingleLayout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun snapshot(count: Int) = collectionSnapshot { offset ->
            List(count) { index ->
                val title = ("Event $index " + "Calendar entry ".repeat(8)).take(120)
                WidgetItem(title, "09:00", EventKind.CUSTOM, "event:$offset:$index")
            }
        }
        val buckets = arrayListOf(SizeF(280f, 280f), SizeF(460f, 230f), SizeF(300f, 260f), SizeF(520f, 260f))
        val options = Bundle().apply {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, buckets)
        }
        val builtSizes = mutableListOf<SizeF>()
        fun views(snapshot: WidgetSnapshot) = buildSizedRemoteViews(context, options, 280f, 280f) { width, height ->
            builtSizes += SizeF(width, height)
            FocusWidgetRenderer.build(context, snapshot, 101, width, height)
        }
        views(snapshot(12))
        assertEquals(buckets, builtSizes)

        builtSizes.clear()
        val count = 48
        val sizedViews = views(snapshot(count))
        assertEquals(buckets + buckets.first(), builtSizes)
        val roundTripped = sizedViews.withParcel { parcel ->
            assertTrue("Dense widget fallback uses ${parcel.dataSize()} bytes", parcel.dataSize() < 512 * 1024)
            RemoteViews.CREATOR.createFromParcel(parcel)
        }
        val root = NativeWidgetTestHost(context, roundTripped, 280, 280).root
        listOf(R.id.focus_yesterday_list, R.id.focus_today_list, R.id.focus_tomorrow_list).forEach { id ->
            val list = root.findViewById<ListView>(id)
            assertEquals(count, list.count)
            assertFalse(list.adapter.hasStableIds())
            assertEquals(count, (0 until list.count).map(list.adapter::getItemId).toSet().size)
        }
    }
}
