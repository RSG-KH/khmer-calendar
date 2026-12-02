// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.util.Log
import androidx.work.WorkManager
import androidx.work.await
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object WidgetLegacyCleanup {
    private const val SESSION_WORKER_TAG = "androidx.glance.session.SessionWorker"
    private const val MARKER = "glance-widget-cleanup-v1"
    private val lock = Mutex()
    private val widgetState = Regex("appWidget-[0-9]+\\.preferences_pb|appWidgetLayout-[0-9]+")

    suspend fun run(context: Context, cancelSessions: suspend () -> Unit = {
        WorkManager.getInstance(context).cancelAllWorkByTag(SESSION_WORKER_TAG).await()
    }): Unit = lock.withLock {
        try {
            // A restored copy of the old widget state needs its own cleanup.
            val marker = File(context.noBackupFilesDir, MARKER)
            if (marker.isFile) return@withLock

            cancelSessions()
            val dataStore = File(context.filesDir, "datastore")
            if (dataStore.exists()) {
                val legacyManagerState = "GlanceAppWidgetManager-${context.packageName}.preferences_pb"
                val files = dataStore.listFiles() ?: throw IOException("Could not list widget state")
                for (file in files) {
                    if (file.isFile && (file.name == legacyManagerState || widgetState.matches(file.name))) {
                        Files.deleteIfExists(file.toPath())
                    }
                }
            }
            marker.createNewFile()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("CalendarWidgets", "Legacy widget cleanup failed: ${error.javaClass.simpleName}")
        }
    }
}
