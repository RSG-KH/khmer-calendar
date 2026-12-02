// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.TypedValue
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34], qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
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

    @Test
    @Config(qualifiers = "420dpi")
    fun oneRowKeepsEveryLabelVisibleAtDenseAndNormalHeightsInBothLanguages() {
        for (khmer in listOf(false, true)) {
            val snapshot = holyDaySnapshot(khmer)
            for (height in listOf(68, 74, 90)) {
                val root = host(snapshot, 320, height).root
                val name = "${height}dp, khmer=$khmer"
                assertVerticalFit(root, name)
                if (height == 90) {
                    assertSpacing(root, inset = 8, rowGap = 3, badgePadding = 1)
                    assertFitsAtFontScale(root, name, 1f..1f)
                } else if (height == 74 && !khmer) {
                    assertFitsAtFontScale(root, name, 1f..1f)
                } else {
                    assertFitsAtFontScale(root, name, 0.75f..1f)
                }
            }
        }
    }

    @Test fun reapplyRestoresNormalSpacingAndTextSizesAndTightensThemAgain() {
        for (khmer in listOf(false, true)) {
            val snapshot = holyDaySnapshot(khmer)
            val host = host(snapshot, 320, 72)
            val root = host.root
            val tightSizes = FULL_TEXT_SIZES.keys.map { root.label(it).textSize }
            assertSpacing(root, inset = 4, rowGap = 1, badgePadding = 0)
            assertVerticalFit(root, "initial 72dp, khmer=$khmer")

            host.reapply(GlanceWidgetRenderer.build(context, snapshot, WIDGET_ID, 320f, 90f), heightDp = 90)
            assertSpacing(root, inset = 8, rowGap = 3, badgePadding = 1)
            assertFitsAtFontScale(root, "reapplied 90dp, khmer=$khmer", 1f..1f)
            assertVerticalFit(root, "reapplied 90dp, khmer=$khmer")

            host.reapply(GlanceWidgetRenderer.build(context, snapshot, WIDGET_ID, 320f, 72f), heightDp = 72)
            assertSpacing(root, inset = 4, rowGap = 1, badgePadding = 0)
            assertEquals(tightSizes, FULL_TEXT_SIZES.keys.map { root.label(it).textSize })
            assertVerticalFit(root, "reapplied 72dp, khmer=$khmer")
        }
    }

    private fun holyDaySnapshot(khmer: Boolean) = collectionSnapshot(LocalDate.of(2026, 12, 2),
        AppSettings(khmer = khmer, enableAstrologyAndZodiac = true, showWesternZodiac = true,
            showGanzhi = true, showHolyDaysInCalendar = true),
    ) { emptyList() }

    private fun assertVerticalFit(root: ViewGroup, name: String) {
        val row = root.findViewById<View>(R.id.glance_badge_row)
        val timezone = root.label(R.id.glance_timezone)
        assertEquals(name, View.VISIBLE, row.visibility)
        assertTrue("$name: badge row overflows", row.bottom <= (row.parent as View).height)
        assertTrue("$name: timezone overflows", timezone.bottom <= (timezone.parent as View).height)
        FULL_TEXT_SIZES.keys.forEach { id ->
            val label = root.label(id)
            val labelName = "$name: ${root.resources.getResourceEntryName(id)}"
            assertEquals(labelName, View.VISIBLE, label.visibility)
            assertTrue(labelName, label.text.isNotBlank())
            val textHeight = label.height - label.totalPaddingTop - label.totalPaddingBottom
            assertTrue("$labelName clipped: ${label.layout.height}px in ${textHeight}px",
                label.layout.height <= textHeight)
        }
    }

    private fun assertSpacing(root: ViewGroup, inset: Int, rowGap: Int, badgePadding: Int) {
        fun px(dp: Int) = (dp * context.resources.displayMetrics.density).roundToInt()
        fun topMargin(id: Int) = (root.findViewById<View>(id).layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val content = root.findViewById<View>(R.id.glance_content)
        assertEquals(px(8), content.paddingStart)
        assertEquals(px(8), content.paddingEnd)
        assertEquals(px(inset), content.paddingTop)
        assertEquals(px(inset), content.paddingBottom)
        assertEquals(px(rowGap), topMargin(R.id.glance_lunar))
        assertEquals(px(rowGap), topMargin(R.id.glance_badge_row))
        assertEquals(px(inset), topMargin(R.id.glance_refresh))
        for (id in listOf(R.id.glance_holy_badge, R.id.glance_zodiac_badge, R.id.glance_ganzhi_badge,
            R.id.glance_clash_badge)) {
            assertEquals(px(4), root.label(id).paddingStart)
            assertEquals(px(badgePadding), root.label(id).paddingTop)
            assertEquals(px(badgePadding), root.label(id).paddingBottom)
        }
    }

    private fun assertFitsAtFontScale(root: ViewGroup, name: String, range: ClosedFloatingPointRange<Float>) {
        val fit = root.label(R.id.glance_day_number).textSize /
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f, context.resources.displayMetrics)
        assertTrue("$name: font factor $fit outside $range", fit in range)
        FULL_TEXT_SIZES.forEach { (id, size) ->
            val expected = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size * fit,
                context.resources.displayMetrics)
            assertEquals(name, expected, root.label(id).textSize, 0.01f)
        }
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
        val FULL_TEXT_SIZES = mapOf(
            R.id.glance_weekday to 11f,
            R.id.glance_day_number to 20f,
            R.id.glance_timezone to 10f,
            R.id.glance_solar to 12.5f,
            R.id.glance_lunar to 12f,
            R.id.glance_holy_badge to 14f,
            R.id.glance_zodiac_badge to 14f,
            R.id.glance_ganzhi_badge to 14f,
            R.id.glance_clash_sign to 14f,
            R.id.glance_clash_badge to 14f,
        )
    }
}
