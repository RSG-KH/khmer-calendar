// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rsgkh.calendar.data.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
class WidgetRefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        withContext(Dispatchers.IO) {
            WidgetLegacyCleanup.run(applicationContext)
            if (!AppPreferences(applicationContext).read().widgetsEnabled) {
                WidgetUpdater.stopScheduled(applicationContext)
            } else if (WidgetUpdater.installedIds(applicationContext).isEmpty()) {
                WidgetUpdater.stopIfUnused(applicationContext)
            } else {
                WidgetUpdater.ensureScheduled(applicationContext)
                WidgetUpdater.refreshAll(applicationContext)
            }
        }
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("CalendarWidgets", "Refresh failed: ${error.javaClass.simpleName}")
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
