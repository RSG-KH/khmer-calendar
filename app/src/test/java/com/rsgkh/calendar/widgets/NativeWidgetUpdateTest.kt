// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.res.Configuration
import android.view.View
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rsgkh.calendar.MainActivity
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.AppPreferences
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.ThemeMode
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34])
class NativeWidgetUpdateTest {
    @Test fun everyProviderAcknowledgesRestoredWidgetIds() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = AppWidgetManager.getInstance(context)
        val packages = shadowOf(manager)
        val receivers = listOf(FocusWidgetReceiver(), ProductivityWidgetReceiver(), MonthWidgetReceiver(),
            GlanceWidgetReceiver(), PlannerWidgetReceiver())
        receivers.forEachIndexed { index, receiver ->
            val id = 70 + index
            packages.addBoundWidget(id, AppWidgetProviderInfo().apply { provider = ComponentName(context, receiver.javaClass) })
            receiver.onRestored(context, intArrayOf(index + 1), intArrayOf(id))
            assertTrue(manager.getAppWidgetOptions(id).getBoolean(AppWidgetManager.OPTION_APPWIDGET_RESTORE_COMPLETED))
        }
    }

    @Test fun failedRefreshReplacesPrivateRowsAndRethrowsForRetry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = AppWidgetManager.getInstance(context)
        val published = shadowOf(manager)
        val id = 54
        published.addBoundWidget(id, AppWidgetProviderInfo().apply {
            provider = ComponentName(context, FocusWidgetReceiver::class.java)
        })

        val settings = AppSettings(widgetsEnabled = true, khmer = false)
        val date = LocalDate.of(2026, 12, 2)
        val privateItem = WidgetItem("Personal appointment", "10:00", EventKind.CUSTOM, "custom:appointment")
        val snapshot = WidgetSnapshot(
            settings, date, details = null,
            yesterday = WidgetDay(date.minusDays(1), emptyList(), 0),
            current = WidgetDay(date, listOf(privateItem), 1),
            tomorrow = WidgetDay(date.plusDays(1), emptyList(), 0), holidayTitle = null,
        )
        updateNativeWidget(context, id, FocusWidgetRenderer::build) { snapshot }
        val previous = published.getViewFor(id).findViewById<ListView>(R.id.focus_today_list)
        val row = previous.adapter.getView(0, null, previous)
        assertTrue(row.findViewById<TextView>(R.id.focus_today_event_text).text.contains(privateItem.title))

        AppPreferences(context).write(settings.copy(widgetHidePersonalDetails = true))
        val loadFailure = IllegalStateException("Snapshot unavailable")
        val thrown = runCatching {
            updateNativeWidget(context, id, FocusWidgetRenderer::build) { throw loadFailure }
        }.exceptionOrNull()
        assertSame(loadFailure, thrown)

        val replacement = published.getViewFor(id)
        assertNull(replacement.findViewById<ListView>(R.id.focus_today_list))
        assertEquals(WidgetStrings(context, false)(R.string.widget_load_failed),
            replacement.findViewById<TextView>(R.id.widget_error_message).text.toString())
        assertTrue(replacement.findViewById<View>(android.R.id.background).performClick())
        val intent = shadowOf(context).nextStartedActivity
        assertEquals(ComponentName(context, MainActivity::class.java), intent.component)
        assertNull(intent.data)
        assertNull(intent.getStringExtra(WidgetNavigation.EXTRA_EVENT_ID))
    }

    @Test fun nativeTextTintFollowsTheHostTheme() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val settings = AppSettings(theme = ThemeMode.SYSTEM)
        val color = NativeWidgetPalette(settings).text
        val views = RemoteViews(context.packageName, R.layout.widget_error).apply {
            widgetText(R.id.widget_error_message, "Theme test", 15f, color)
        }
        for (nightMode in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
            val themed = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
            })
            val text = views.apply(themed, null).findViewById<TextView>(R.id.widget_error_message)
            assertEquals(color.resolve(themed), text.currentTextColor)
        }
    }
}
