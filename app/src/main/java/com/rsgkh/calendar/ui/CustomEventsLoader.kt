// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar.ui

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import com.rsgkh.calendar.data.CustomEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** A missing snapshot means no read has succeeded; an empty snapshot is a valid database. */
internal data class CustomEventsState(
    val events: List<CustomEvent>? = null,
    val unavailable: Boolean = false,
)

@Composable
internal fun rememberCustomEvents(
    revision: Int,
    read: () -> List<CustomEvent>,
): State<CustomEventsState> {
    val currentRead by rememberUpdatedState(read)
    return produceState(CustomEventsState(), revision) {
        value = value.copy(unavailable = false)
        try {
            val readEvents = currentRead
            val events = withContext(Dispatchers.IO) { readEvents() }
            value = CustomEventsState(events)
        } catch (error: SQLiteException) {
            currentCoroutineContext().ensureActive()
            // Preserve the last successful snapshot and let the user retry. Never
            // turn an inaccessible database into a successful empty read or reset it.
            Log.w("CalendarStorage", "Personal events could not be read", error)
            value = value.copy(unavailable = true)
        }
    }
}
