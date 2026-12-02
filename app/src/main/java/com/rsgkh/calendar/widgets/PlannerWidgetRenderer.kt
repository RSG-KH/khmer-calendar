// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import com.rsgkh.calendar.MainActivity
import com.rsgkh.calendar.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Opens the calendar's rolling event list at today's position. */
internal object PlannerWidgetRenderer {
    internal data class Rendered(val views: RemoteViews, val scrollToToday: RemoteViews)

    suspend fun update(context: Context, id: Int) {
        var scrollToToday: RemoteViews? = null
        updateNativeWidget(
            context, id,
            build = { widgetContext, snapshot, widgetId, width, height ->
                build(widgetContext, snapshot, widgetId, width, height).let {
                    scrollToToday = it.scrollToToday
                    it.views
                }
            },
            // Use a single layout so the partial scroll action reaches the active ListView.
            useExactSizes = false,
            load = { WidgetDataSource.load(context, id, includePlanner = true) },
        )
        val scroll = scrollToToday ?: return
        // The initial target may already be visible when scrolled down. Once the new
        // collection settles, ensure today's actual row is visible as well.
        delay(400)
        AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(id, scroll)
    }

    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        id: Int,
        widthDp: Float,
        heightDp: Float,
    ): Rendered {
        val days = snapshot.plannerDays
        require(days.isNotEmpty()) { "Planner snapshot must include its date window" }
        val strings = WidgetStrings(context, snapshot.settings.khmer)
        val palette = NativeWidgetPalette(snapshot.settings)
        val scale = snapshot.settings.widgetFontScale.multiplier
        val density = context.resources.displayMetrics.density
        fun textWidthDp(value: String, sizeSp: Float) =
            TextPaint().apply {
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp,
                    context.resources.displayMetrics)
            }.measureText(value) / density
        val rowTextSize = 11.5f * scale
        val rowFontHeightDp = TextPaint().apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, rowTextSize,
                context.resources.displayMetrics)
        }.fontMetrics.run { (bottom - top) / density }
        val weekdayWidth = days.maxOf { textWidthDp(strings.plannerWeekday(it.date), rowTextSize) } + 6f * scale
        val dateWidth = days.maxOf { textWidthDp(strings.plannerListDate(it.date), rowTextSize) } + 8f * scale
        val eventGapWidth = 2f * scale
        val eventsStartWidth = weekdayWidth + dateWidth + eventGapWidth
        val weekDividerColor = palette.secondary.withAlpha(0.38f)
        val regularDividerColor = Color.argb(0x22, 0x6d, 0x74, 0x85)
        val transparent = WidgetColor(Color.TRANSPARENT, Color.TRANSPARENT)
        // Outer and row padding consume 22dp and 8dp. TextViews add 10dp
        // horizontal padding and a 4dp end margin to every visible chip.
        val eventSpaceWidth = (widthDp - 30f - eventsStartWidth).coerceAtLeast(0f)
        fun eventLabel(item: WidgetItem) = listOfNotNull(item.time,
            WidgetPolicy.plannerTitle(item.title, strings.khmer)).joinToString(" ")
        fun eventWidthDp(item: WidgetItem) = textWidthDp(eventLabel(item), rowTextSize) + 14f
        val packageName = context.packageName
        val views = RemoteViews(packageName, R.layout.widget_planner)

        views.widgetBackgroundTint(android.R.id.background, palette.background)
        // The weighted layout and fitEnd keep the full image in the bottom-right 60% of the card.
        views.setImageViewResource(R.id.planner_animal, snapshot.details?.let { zodiacDrawable(it.animalYear) } ?: 0)
        views.widgetImageTint(R.id.planner_animal, palette.accent)
        views.setInt(R.id.planner_animal, "setImageAlpha", (resolveAnimalAlpha(context, snapshot) * 255).roundToInt())
        views.widgetBackgroundTint(R.id.planner_period, palette.surfaceVariant)
        views.widgetBackgroundTint(R.id.planner_timezone, palette.surfaceVariant)
        val period = "${strings.plannerDate(days.first().date)} - ${strings.plannerDate(days.last().date)}"
        val periodSize = 12.5f * scale
        val emojiOnly = widthDp / scale < 340f
        val timezone = WidgetPolicy.timezoneLabel(snapshot.settings.todayTimeZone, strings.khmer, emojiOnly)
        val tzPadding = if (emojiOnly) 6f else 8f
        views.widgetText(R.id.planner_period, period, periodSize, palette.text)

        views.widgetText(R.id.planner_timezone, timezone, periodSize, palette.secondary)
        val tzHorizontalPadding = (tzPadding * density).toInt()
        val tzVerticalPadding = (3f * density).toInt()
        views.setViewPadding(R.id.planner_timezone, tzHorizontalPadding, tzVerticalPadding,
            tzHorizontalPadding, tzVerticalPadding)
        WidgetRefreshControl.style(views, R.id.planner_refresh, context, id,
            strings(R.string.widget_refresh), palette)

        views.widgetDateClick(context, R.id.planner_period, id, snapshot.today)
        val template = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        views.setPendingIntentTemplate(R.id.planner_list, template)
        val collection = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true)
        val slots = intArrayOf(R.id.planner_event_1, R.id.planner_event_2,
            R.id.planner_event_3, R.id.planner_event_4)
        var rowPosition = 0
        var todayPosition = 14
        val rowHeightsDp = mutableListOf<Float>()
        days.forEach { day ->
            val dayIntent = WidgetNavigation.dateIntent(context, id, day.date)
            if (day.date == snapshot.today) todayPosition = rowPosition
            val groups = WidgetPolicy.plannerChipRows(day.items, eventSpaceWidth, ::eventWidthDp)
            groups.forEachIndexed { groupIndex, group ->
                // Each row is at least 27dp. A text chip adds 8dp vertical padding and
                // the row adds 2dp; larger fonts can therefore make event rows taller.
                rowHeightsDp += maxOf(27f, rowFontHeightDp + if (group.isEmpty()) 2f else 10f)
                val row = RemoteViews(packageName, R.layout.widget_planner_row)
                row.widgetBackgroundTint(R.id.planner_row,
                    if (day.date == snapshot.today) palette.plannerToday else transparent)
                row.widgetText(R.id.planner_weekday, if (groupIndex == 0) strings.plannerWeekday(day.date) else "",
                    rowTextSize, palette.weekdayLabelColor(day.date.dayOfWeek))
                row.widgetText(R.id.planner_date, if (groupIndex == 0) strings.plannerListDate(day.date) else "",
                    rowTextSize, palette.text)
                row.widgetWidth(R.id.planner_weekday, weekdayWidth)
                row.widgetWidth(R.id.planner_date, dateWidth)
                row.widgetWidth(R.id.planner_event_gap, eventGapWidth)
                row.widgetWidth(R.id.planner_divider_spacer, eventsStartWidth)
                val lastRowForDay = groupIndex == groups.lastIndex
                val weekBoundary = lastRowForDay &&
                    WidgetPolicy.plannerWeekBoundaryAfter(day.date, snapshot.settings.mondayFirst)
                row.widgetVisible(R.id.planner_divider_row, day.date != days.last().date || !lastRowForDay)
                row.widgetVisible(R.id.planner_divider_spacer, !weekBoundary)
                val dividerHeight = if (weekBoundary) 2f else 1f
                row.widgetHeight(R.id.planner_divider_row, dividerHeight)
                row.widgetHeight(R.id.planner_divider_line, dividerHeight)
                if (weekBoundary) {
                    row.setColorInt(R.id.planner_divider_line, "setBackgroundColor", weekDividerColor.light,
                        weekDividerColor.dark)
                } else {
                    row.setInt(R.id.planner_divider_line, "setBackgroundColor", regularDividerColor)
                }
                row.setOnClickFillInIntent(R.id.planner_row, dayIntent)
                row.setOnClickFillInIntent(R.id.planner_weekday, dayIntent)
                row.setOnClickFillInIntent(R.id.planner_date, dayIntent)
                row.setOnClickFillInIntent(R.id.planner_event_gap, dayIntent)
                row.setOnClickFillInIntent(R.id.planner_blank, dayIntent)
                // ListView can reapply this RemoteViews to a row from another date.
                // Clear unused slots so a recycled row cannot retain an old event's text or tap.
                slots.forEachIndexed { index, slot ->
                    val item = group.getOrNull(index)
                    row.widgetVisible(slot, item != null)
                    if (item == null) {
                        row.setTextViewText(slot, "")
                        row.setOnClickFillInIntent(slot, null)
                    } else {
                        row.widgetText(slot, eventLabel(item), rowTextSize, palette.event(item.kind))
                        row.widgetBackgroundTint(slot, palette.eventBackground(item.kind))
                        row.setOnClickFillInIntent(slot, WidgetNavigation.dateIntent(context, id, day.date, item.eventId))
                    }
                }
                collection.addItem(day.date.toEpochDay() * 1000 + groupIndex, row)
                rowPosition++
            }
        }
        views.setRemoteAdapter(R.id.planner_list, collection.build())

        // ListView brings the target to its bottom edge. Choose a later row based on
        // the visible list height so today opens near the top at 4×2, 4×3 and larger.
        val listHeightDp = (heightDp - 51f).coerceAtLeast(0f) // outer padding + header + list gap
        val scrollPosition = WidgetPolicy.plannerScrollTarget(todayPosition, rowHeightsDp, listHeightDp)
        views.setScrollPosition(R.id.planner_list, scrollPosition)
        val scrollToToday = RemoteViews(packageName, R.layout.widget_planner).apply {
            setScrollPosition(R.id.planner_list, todayPosition)
        }
        return Rendered(views, scrollToToday)
    }
}
