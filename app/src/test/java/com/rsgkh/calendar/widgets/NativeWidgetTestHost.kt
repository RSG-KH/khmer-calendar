// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.appwidget.AppWidgetHostView
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.RemoteViews
import com.rsgkh.calendar.MainActivity
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.domain.KhmerDateDetails
import com.rsgkh.calendar.notifications.EventNotifications
import java.time.LocalDate
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

internal class NativeWidgetTestHost(
    private val context: Context,
    views: RemoteViews,
    private val widthDp: Int,
    private var heightDp: Int,
) {
    private val host = AppWidgetHostView(context)

    // Applying with a widget host as the parent enables Android's actual collection adapter.
    // Robolectric's updateAppWidget shadow reapplies before attaching, which skips that adapter.
    val root: ViewGroup = (views.apply(context, host) as ViewGroup).also(host::addView)

    init {
        layout()
    }

    fun reapply(views: RemoteViews, heightDp: Int = this.heightDp) {
        views.reapply(context, root)
        this.heightDp = heightDp
        layout()
    }

    fun tapRow(list: ListView, position: Int) {
        val child = list.getChildAt(position - list.firstVisiblePosition)
        assertNotNull("Expected row $position to be visible", child)
        assertTrue(list.performItemClick(child, position, list.adapter.getItemId(position)))
    }

    private fun layout() {
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).roundToInt()
        val height = (heightDp * density).roundToInt()
        host.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, width, height)
    }
}

internal fun collectionSnapshot(
    date: LocalDate = LocalDate.of(2026, 10, 10),
    settings: AppSettings = AppSettings(khmer = false),
    items: (Long) -> List<WidgetItem> = { offset ->
        listOf(WidgetItem("Meeting $offset", "09:00", EventKind.CUSTOM, "meeting:$offset"))
    },
): WidgetSnapshot {
    fun day(offset: Long): WidgetDay {
        val rows = items(offset)
        return WidgetDay(date.plusDays(offset), rows, rows.sumOf(WidgetItem::representedEvents))
    }
    return WidgetSnapshot(settings, date, KhmerDateDetails.fromGregorian(date), day(-1), day(0), day(1), null)
}

internal fun assertWidgetLaunch(context: Context, date: LocalDate, eventId: String?): Intent {
    val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
    assertNotNull("Expected a widget click to open the calendar", intent)
    requireNotNull(intent)
    assertEquals(ComponentName(context, MainActivity::class.java), intent.component)
    assertEquals(date.toString(), intent.getStringExtra(EventNotifications.EXTRA_DATE))
    assertEquals(eventId, intent.getStringExtra(WidgetNavigation.EXTRA_EVENT_ID))
    assertEquals(eventId != null, intent.hasExtra(WidgetNavigation.EXTRA_EVENT_ID))
    return intent
}

internal fun <T> RemoteViews.withParcel(read: (Parcel) -> T): T {
    val parcel = Parcel.obtain()
    return try {
        writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        read(parcel)
    } finally {
        parcel.recycle()
    }
}
