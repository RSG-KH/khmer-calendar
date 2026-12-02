// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Bundle
import android.os.Parcel
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import com.rsgkh.calendar.MainActivity
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.AppPreferences
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.EventKind
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAX_SIZE_VARIANTS = 16
private const val SIZE_MAP_BUDGET_BYTES = 512 * 1024

internal fun buildSizedRemoteViews(
    context: Context,
    options: Bundle,
    defaultWidthDp: Float,
    defaultHeightDp: Float,
    build: (widthDp: Float, heightDp: Float) -> RemoteViews,
): RemoteViews {
    val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        .orEmpty()
        .filter { it.width.isFinite() && it.height.isFinite() && it.width > 0f && it.height > 0f }
        .distinct()
        .take(MAX_SIZE_VARIANTS)
    if (sizes.size == 1) return build(sizes.single().width, sizes.single().height)
    if (sizes.size > 1) {
        val exact = RemoteViews(sizes.associateWith { build(it.width, it.height) })
        val parcel = Parcel.obtain()
        val fits = try {
            exact.writeToParcel(parcel, 0)
            parcel.dataSize() < SIZE_MAP_BUDGET_BYTES
        } finally {
            parcel.recycle()
        }
        // Dense lists can exceed the shared Binder buffer when their rows are repeated per size.
        // Keep the full set of rows and use one layout when the size map is too large.
        if (fits) return exact
    }

    return buildSingleRemoteViews(context, options, defaultWidthDp, defaultHeightDp, build)
}

private fun buildSingleRemoteViews(
    context: Context,
    options: Bundle,
    defaultWidthDp: Float,
    defaultHeightDp: Float,
    build: (widthDp: Float, heightDp: Float) -> RemoteViews,
): RemoteViews {
    val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val widthKey = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
        else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
    val heightKey = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
        else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
    val width = options.getInt(widthKey).takeIf { it > 0 }?.toFloat() ?: defaultWidthDp
    val height = options.getInt(heightKey).takeIf { it > 0 }?.toFloat() ?: defaultHeightDp
    return build(width, height)
}

internal suspend fun updateNativeWidget(
    context: Context,
    id: Int,
    build: (Context, WidgetSnapshot, Int, Float, Float) -> RemoteViews,
    defaultHeightDp: Float = 140f,
    useExactSizes: Boolean = true,
    load: () -> WidgetSnapshot = { WidgetDataSource.load(context, id) },
) {
    val manager = AppWidgetManager.getInstance(context)
    var settings: AppSettings? = null
    try {
        val snapshot = load()
        settings = snapshot.settings
        if (!snapshot.settings.widgetsEnabled) return
        val options = manager.getAppWidgetOptions(id)
        val render: (Float, Float) -> RemoteViews = { width, height ->
            build(context, snapshot, id, width, height)
        }
        val views = if (useExactSizes) buildSizedRemoteViews(context, options, 280f, defaultHeightDp, render)
            else buildSingleRemoteViews(context, options, 280f, defaultHeightDp, render)
        currentCoroutineContext().ensureActive()
        manager.updateAppWidget(id, views)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        currentCoroutineContext().ensureActive()
        // A full replacement also clears collection rows from the last successful render.
        try {
            val errorSettings = settings ?: runCatching { AppPreferences(context).read() }.getOrDefault(AppSettings())
            manager.updateAppWidget(id, widgetErrorViews(context, id, errorSettings))
        } catch (publishError: Exception) {
            if (error !== publishError) error.addSuppressed(publishError)
        }
        throw error // The worker retries without leaving previously visible personal details in the widget.
    }
}

private fun widgetErrorViews(context: Context, id: Int, settings: AppSettings): RemoteViews {
    val colors = NativeWidgetPalette(settings)
    val strings = WidgetStrings(context, settings.khmer)
    return RemoteViews(context.packageName, R.layout.widget_error).apply {
        widgetBackgroundTint(android.R.id.background, colors.background)
        widgetText(R.id.widget_error_message, strings(R.string.widget_load_failed),
            15f * settings.widgetFontScale.multiplier, colors.accent)
        setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
    }
}

internal fun RemoteViews.widgetText(id: Int, text: CharSequence, sizeSp: Float, color: WidgetColor) {
    setTextViewText(id, text)
    setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sizeSp)
    widgetTextColor(id, color)
}

internal fun RemoteViews.widgetTextColor(id: Int, color: WidgetColor) =
    setColorInt(id, "setTextColor", color.light, color.dark)

internal fun RemoteViews.widgetBackgroundTint(id: Int, color: WidgetColor) =
    setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(color.light), ColorStateList.valueOf(color.dark))

internal fun RemoteViews.widgetImageTint(id: Int, color: WidgetColor) =
    setColorInt(id, "setColorFilter", color.light, color.dark)

internal fun RemoteViews.widgetVisible(id: Int, visible: Boolean) =
    setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

internal fun RemoteViews.widgetWidth(id: Int, widthDp: Float) =
    setViewLayoutWidth(id, widthDp, TypedValue.COMPLEX_UNIT_DIP)

internal fun RemoteViews.widgetHeight(id: Int, heightDp: Float) =
    setViewLayoutHeight(id, heightDp, TypedValue.COMPLEX_UNIT_DIP)

internal fun RemoteViews.widgetDateClick(
    context: Context, viewId: Int, widgetId: Int, date: LocalDate, eventId: String? = null,
) = setOnClickPendingIntent(viewId, PendingIntent.getActivity(
    context, widgetId, WidgetNavigation.dateIntent(context, widgetId, date, eventId),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
))

internal fun RemoteViews.widgetEventList(
    context: Context, listViewId: Int, rowClickId: Int, widgetId: Int, date: LocalDate,
    items: List<WidgetItem>, buildRow: (WidgetItem) -> RemoteViews,
) {
    setPendingIntentTemplate(listViewId, PendingIntent.getActivity(
        context, widgetId, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    ))
    val collection = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(false)
    items.forEachIndexed { index, item ->
        val row = buildRow(item)
        row.setOnClickFillInIntent(rowClickId, WidgetNavigation.dateIntent(context, widgetId, date, item.eventId))
        collection.addItem(index.toLong(), row)
    }
    setRemoteAdapter(listViewId, collection.build())
}

internal fun widgetEventIcon(kind: EventKind): String = when (kind) {
    EventKind.HOLY_DAY -> "🪷"
    EventKind.HOLIDAY -> "🎉"
    EventKind.OBSERVANCE -> "📌"
    EventKind.CUSTOM -> "⏰"
}
