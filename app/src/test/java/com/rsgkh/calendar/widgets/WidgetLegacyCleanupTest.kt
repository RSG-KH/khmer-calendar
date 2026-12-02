// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class WidgetLegacyCleanupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dataStore = File(context.filesDir, "datastore").apply { mkdirs() }
    private val marker = File(context.noBackupFilesDir, "glance-widget-cleanup-v1")

    @Test fun removesOnlyLegacyWidgetFilesAndRecordsCompletionOutsideBackup() = runBlocking {
        val legacy = listOf(
            "appWidget-42.preferences_pb",
            "appWidgetLayout-42",
            "GlanceAppWidgetManager-${context.packageName}.preferences_pb",
        ).map(::writeState)
        val unrelated = listOf("settings.preferences_pb", "appWidgetLayout-42.backup", "appWidget-preview.preferences_pb")
            .map(::writeState)
        val nested = File(dataStore, "nested/appWidgetLayout-42").apply {
            parentFile!!.mkdirs()
            writeText("unrelated")
        }
        var calls = 0

        repeat(2) { WidgetLegacyCleanup.run(context) { calls++ } }

        assertEquals(1, calls)
        assertTrue(legacy.none { it.exists() })
        assertTrue((unrelated + nested).all { it.exists() })
        assertTrue(marker.isFile)
    }

    @Test fun retriesWhenCancellationFailedBeforeCleanup() = runBlocking {
        val state = writeState("appWidget-7.preferences_pb")
        WidgetLegacyCleanup.run(context) { throw IOException("Cancellation unavailable") }

        assertFalse(marker.exists())
        assertTrue(state.isFile)

        WidgetLegacyCleanup.run(context) {}

        assertTrue(marker.isFile)
        assertFalse(state.exists())
    }

    private fun writeState(name: String) = File(dataStore, name).apply { writeText("state") }
}
