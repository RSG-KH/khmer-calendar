// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.EventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerWidgetLayoutTest {
    @Test fun dateBadgeWrapsShortTextAndUsesAvailableHeaderSpaceForLongText() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = LayoutInflater.from(context).inflate(R.layout.widget_planner, null)
        val period = root.findViewById<TextView>(R.id.planner_period)
        val badges = period.parent as LinearLayout
        val slot = badges.parent as FrameLayout
        val timezone = root.findViewById<TextView>(R.id.planner_timezone)
        timezone.text = "🌐 Local"

        period.text = "Sep 2026"
        measure(root, context, 400)
        assertTrue(badges.width < slot.width)
        assertAdjacent(period, timezone, context)

        period.text = "08/08/2026 - 10/03/2026"
        measure(root, context, 400)
        assertTrue(badges.width <= slot.width)
        assertTrue(period.width > 0)
        assertEquals(0, period.layout.getEllipsisCount(0))
        assertTrue(timezone.width > 0)
        assertAdjacent(period, timezone, context)

        measure(root, context, 280)
        assertTrue(badges.width <= slot.width)
        assertTrue(timezone.width > 0)
        assertAdjacent(period, timezone, context)
    }

    @Test fun initialScrollPlacesTodayNearTheTopAndThePartialUpdateTargetsToday() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = collectionSnapshot(items = { emptyList() })
        val days = WidgetPolicy.plannerWindow(snapshot.today).map { date ->
            val items = if (date == snapshot.yesterday.date) {
                // Planner packs at most four chips in one row. Yesterday adds one overflow row.
                List(5) { WidgetItem(it.toString(), null, EventKind.CUSTOM, "test:$it") }
            } else emptyList()
            WidgetDay(date, items, items.size)
        }

        for ((height, expectedInitialPosition) in listOf(154 to 17, 311 to 23)) {
            val rendered = PlannerWidgetRenderer.build(context, snapshot.copy(plannerDays = days),
                42, 400f, height.toFloat())
            val host = NativeWidgetTestHost(context, rendered.views, 400, height)
            val list = host.root.findViewById<ListView>(R.id.planner_list)
            assertEquals(android.R.id.background, host.root.id)
            assertTrue(host.root.clipToOutline)
            assertEquals(30, list.count)
            assertEquals(expectedInitialPosition, shadowOf(list).smoothScrolledPosition)

            host.reapply(rendered.scrollToToday)
            assertEquals(30, list.count)
            assertEquals(15, shadowOf(list).smoothScrolledPosition)
        }
    }

    private fun measure(root: View, context: Context, widthDp: Int) {
        val density = context.resources.displayMetrics.density
        root.measure(View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((200 * density).toInt(), View.MeasureSpec.EXACTLY))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    }

    private fun assertAdjacent(period: TextView, timezone: TextView, context: Context) {
        val gap = timezone.left - period.right
        val sixDp = (6 * context.resources.displayMetrics.density).toInt()
        assertTrue(gap in 0..sixDp)
    }
}
