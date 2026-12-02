// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.AppSettings
import java.time.LocalDate
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34], qualifiers = "xhdpi")
class GlanceWidgetLayoutTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun compactWidthChangesTheLunarLineAndBadgeLayoutInBothLanguages() {
        val date = LocalDate.of(2026, 9, 23)
        val density = context.resources.displayMetrics.density
        for (khmer in listOf(false, true)) {
            val snapshot = collectionSnapshot(date, AppSettings(khmer = khmer,
                enableAstrologyAndZodiac = true, showWesternZodiac = true, showGanzhi = true,
                showHolyDaysInCalendar = false, showHolyDaysInEvents = false,
            )) { emptyList() }
            val strings = WidgetStrings(context, khmer)
            for (width in listOf(219, 220)) {
                val compact = width == 219
                val root = host(snapshot, width, 90).root
                val labels = glanceLabels(snapshot, strings, compact)
                val tileWidth = (width * 0.24f).coerceIn(48f, 96f)
                assertEquals((tileWidth * density).roundToInt(), root.findViewById<View>(R.id.glance_date).width)
                val inset = if (compact) 6 else 8
                assertEquals((inset * density).roundToInt(), root.findViewById<View>(R.id.glance_content).paddingStart)
                assertEquals((74 * density).roundToInt(), root.findViewById<ImageView>(R.id.glance_watermark).height)
                assertEquals(strings.plannerWeekday(date), root.label(R.id.glance_weekday).text.toString())
                assertEquals(strings.number(date.dayOfMonth), root.label(R.id.glance_day_number).text.toString())
                assertEquals(labels.solar, root.label(R.id.glance_solar).text.toString())
                assertEquals(labels.lunar, root.label(R.id.glance_lunar).text.toString())

                assertLabel(root, R.id.glance_compact_text, labels.traditional.takeIf { compact })
                assertLabel(root, R.id.glance_zodiac_badge, labels.zodiac)
                assertLabel(root, R.id.glance_ganzhi_badge, labels.ganzhi)
                assertLabel(root, R.id.glance_clash_badge, labels.clash)
                assertLabel(root, R.id.glance_clash_sign, "×".takeUnless { compact })
                assertEquals(View.GONE, root.findViewById<View>(R.id.glance_app_version).visibility)
            }
        }
    }

    @Test fun parcelAndReapplyClearOldBadgesAndUpdateTheRootTapAndRefreshLabel() {
        val date = LocalDate.of(2026, 12, 2)
        val snapshot = collectionSnapshot(date, AppSettings(khmer = false,
            enableAstrologyAndZodiac = true, showWesternZodiac = true, showGanzhi = true,
            showHolyDaysInCalendar = true,
        )) { emptyList() }
        val host = host(snapshot, 320, 90, parcel = true)
        val root = host.root
        val refresh = root.findViewById<ImageView>(R.id.glance_refresh)
        assertLabel(root, R.id.glance_holy_badge, "🪷")
        assertEquals(View.VISIBLE, root.label(R.id.glance_ganzhi_badge).visibility)
        assertEquals(View.GONE, root.label(R.id.glance_app_version).visibility)
        assertNotNull(root.findViewById<ImageView>(R.id.glance_watermark).drawable)
        assertTrue(root.performClick())
        assertWidgetLaunch(context, date, eventId = null)

        val later = collectionSnapshot(date.plusDays(1), snapshot.settings.copy(khmer = true)) { emptyList() }
            .copy(details = null)
        host.reapply(GlanceWidgetRenderer.build(context, later, WIDGET_ID, 320f, 90f))
        val strings = WidgetStrings(context, khmer = true)
        assertEquals(strings(R.string.widget_lunar_unavailable), root.label(R.id.glance_lunar).text.toString())
        assertLabel(root, R.id.glance_app_version, glanceAppVersionLabel(khmer = true))
        assertLabel(root, R.id.glance_holy_badge, null)
        assertLabel(root, R.id.glance_zodiac_badge, null)
        assertLabel(root, R.id.glance_ganzhi_badge, null)
        assertLabel(root, R.id.glance_clash_badge, null)
        assertLabel(root, R.id.glance_clash_sign, null)
        val watermark = root.findViewById<ImageView>(R.id.glance_watermark)
        assertEquals(View.GONE, watermark.visibility)
        assertNull(watermark.drawable)
        assertTrue(root.performClick())
        assertWidgetLaunch(context, later.today, eventId = null)

        assertEquals(strings(R.string.widget_refresh), refresh.contentDescription.toString())
        assertTrue(refresh.performClick())
        val broadcast = shadowOf(RuntimeEnvironment.getApplication()).broadcastIntents
            .last { it.action == WidgetRefreshControl.ACTION_MANUAL_REFRESH }
        assertEquals(ComponentName(context, WidgetRefreshReceiver::class.java), broadcast.component)
        assertEquals(WIDGET_ID, broadcast.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
    }

    private fun host(snapshot: WidgetSnapshot, width: Int, height: Int, parcel: Boolean = false): NativeWidgetTestHost {
        val remoteViews = GlanceWidgetRenderer.build(context, snapshot, WIDGET_ID, width.toFloat(), height.toFloat())
        val views = if (parcel) remoteViews.withParcel(RemoteViews.CREATOR::createFromParcel) else remoteViews
        return NativeWidgetTestHost(context, views, width, height)
    }

    private fun ViewGroup.label(id: Int): TextView = findViewById(id)

    private fun assertLabel(root: ViewGroup, id: Int, expected: String?) {
        val label = root.label(id)
        assertEquals(if (expected == null) View.GONE else View.VISIBLE, label.visibility)
        assertEquals(expected.orEmpty(), label.text.toString())
    }

    private companion object {
        const val WIDGET_ID = 103
    }
}
