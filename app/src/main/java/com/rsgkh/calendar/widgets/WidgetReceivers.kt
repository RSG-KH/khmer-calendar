// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

abstract class CalendarWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context) { appContext ->
            WidgetUpdater.ensureScheduled(appContext)
            WidgetUpdater.refreshIds(appContext, appWidgetIds.asIterable())
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager,
        appWidgetId: Int, newOptions: Bundle) {
        refresh(context) { appContext -> WidgetUpdater.refreshOne(appContext, appWidgetId) }
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        val manager = AppWidgetManager.getInstance(context)
        newWidgetIds.forEach { id ->
            manager.updateAppWidgetOptions(id, Bundle().apply {
                putBoolean(AppWidgetManager.OPTION_APPWIDGET_RESTORE_COMPLETED, true)
            })
        }
        WidgetUpdater.requestUpdate(context)
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.stopIfUnused(context)
    }

    private fun refresh(context: Context, update: suspend (Context) -> Unit) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(7_000) { update(appContext) }
            } catch (_: TimeoutCancellationException) {
                Log.w("CalendarWidgets", "Native widget refresh timed out")
                WidgetUpdater.requestUpdate(appContext)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("CalendarWidgets", "Native widget refresh failed: ${error.javaClass.simpleName}")
                WidgetUpdater.requestUpdate(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}

class FocusWidgetReceiver : CalendarWidgetReceiver()

class ProductivityWidgetReceiver : CalendarWidgetReceiver()

class MonthWidgetReceiver : CalendarWidgetReceiver()

class GlanceWidgetReceiver : CalendarWidgetReceiver()

class PlannerWidgetReceiver : CalendarWidgetReceiver()

/** Not direct-boot aware: the SQLite database and preferences require an unlocked user. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Keep a queued fallback for OEMs that interrupt background receivers.
                WidgetUpdater.enqueue(appContext)?.result?.get(1, TimeUnit.SECONDS)
            } catch (error: Exception) {
                Log.w("CalendarWidgets", "System refresh could not be queued: ${error.javaClass.simpleName}")
            }
            try {
                // A deferred WorkManager job can leave yesterday visible for hours. Refresh
                // within the broadcast window and schedule the next selected-zone midnight.
                withTimeout(7_000) {
                    WidgetUpdater.ensureScheduled(appContext)
                    WidgetUpdater.refreshAll(appContext)
                }
            } catch (error: Exception) {
                Log.w("CalendarWidgets", "System refresh could not finish: ${error.javaClass.simpleName}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val ACTIONS = setOf(
            WidgetRefreshControl.ACTION_MANUAL_REFRESH,
            WidgetUpdater.ACTION_MIDNIGHT,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
        )
    }
}
