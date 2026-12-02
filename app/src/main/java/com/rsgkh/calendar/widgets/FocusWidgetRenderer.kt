// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.widget.RemoteViews
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.i18n.L
import kotlin.math.roundToInt

internal object FocusWidgetRenderer {
    suspend fun update(context: Context, id: Int) = updateNativeWidget(context, id, ::build)

    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        id: Int,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews {
        val strings = WidgetStrings(context, snapshot.settings.khmer)
        val palette = NativeWidgetPalette(snapshot.settings)
        val scale = snapshot.settings.widgetFontScale.multiplier
        val effectiveScale = context.resources.configuration.fontScale * scale
        val compact = heightDp < 200f * effectiveScale
        val sectionGap = if (compact) 4f else 6f
        val badgeVerticalPadding = if (compact) 2 else 4
        val cardVerticalPadding = if (compact) 4 else 6
        val day = snapshot.current
        val details = snapshot.details

        // Keep enough room for a current-day row before allocating height to the footer.
        val spacingHeight = if (compact) 20f else 30f
        val headerHeight = maxOf(30f, 26f * effectiveScale + if (compact) 4f else 8f)
        val footerBudget = heightDp - spacingHeight - headerHeight - 30f * effectiveScale
        val minimumFooterHeight = 58f * effectiveScale
        val preferredFooterHeight = (if (heightDp >= 240f * effectiveScale) 100f else 58f) * effectiveScale
        val footerHeight = minOf(preferredFooterHeight, footerBudget)
        val showFooter = footerHeight >= minimumFooterHeight

        return RemoteViews(context.packageName, R.layout.widget_focus).apply {
            widgetBackgroundTint(android.R.id.background, palette.background)
            widgetDateClick(context, android.R.id.background, id, snapshot.today)
            widgetDateClick(context, R.id.focus_header, id, snapshot.today)
            focusPadding(context, R.id.focus_content, 11, if (compact) 6 else 8, if (compact) 6 else 10)

            widgetVisible(R.id.focus_watermark, details != null)
            setImageViewResource(R.id.focus_watermark, details?.let { zodiacDrawable(it.animalYear) } ?: 0)
            widgetImageTint(R.id.focus_watermark, palette.artworkAccent)
            setInt(R.id.focus_watermark, "setImageAlpha", (resolveAnimalAlpha(context, snapshot) * 255).roundToInt())

            val lunarText = details?.lunar?.let { lunar ->
                val month = L.text("calendar.lunar_month.${lunar.month}", strings.khmer)
                val year = strings(R.string.widget_buddhist_year, strings.number(lunar.buddhistYear))
                moonEmoji(lunar) + month + " · " + lunar.shortLabel(strings.khmer) + " · " + year
            }.orEmpty()
            widgetVisible(R.id.focus_lunar_badge, details != null)
            widgetText(R.id.focus_lunar_badge, lunarText, 13f * scale, palette.text)
            widgetBackgroundTint(R.id.focus_lunar_badge, palette.surfaceVariant)
            focusPadding(context, R.id.focus_lunar_badge, 8, badgeVerticalPadding)

            val showTimezone = widthDp >= 315f
            val emojiOnly = widthDp / scale < 340f
            val timezone = if (showTimezone) WidgetPolicy.timezoneLabel(
                snapshot.settings.todayTimeZone, strings.khmer, emojiOnly,
            ) else ""
            widgetVisible(R.id.focus_timezone_badge, showTimezone)
            widgetText(R.id.focus_timezone_badge, timezone, 13f * scale, palette.secondary)
            widgetBackgroundTint(R.id.focus_timezone_badge, palette.surfaceVariant)
            focusPadding(context, R.id.focus_timezone_badge, if (emojiOnly) 6 else 8, badgeVerticalPadding)
            WidgetRefreshControl.style(this, R.id.focus_refresh, context, id, strings(R.string.widget_refresh), palette)

            widgetHeight(R.id.focus_header_gap, sectionGap)
            widgetHeight(R.id.focus_footer_gap, sectionGap)
            widgetVisible(R.id.focus_footer_gap, showFooter)
            widgetVisible(R.id.focus_today_empty, day.items.isEmpty())
            widgetVisible(R.id.focus_today_list, day.items.isNotEmpty())
            widgetText(R.id.focus_today_empty, "📅  " + strings(R.string.widget_no_events), 13.5f * scale, palette.text)
            widgetBackgroundTint(R.id.focus_today_empty, palette.surfaceVariant)
            widgetDateClick(context, R.id.focus_today_empty, id, day.date)
            widgetEventList(context, R.id.focus_today_list, R.id.focus_today_event_row, id, day.date, day.items) { item ->
                todayRow(context, item, scale, palette)
            }

            widgetVisible(R.id.focus_footer, showFooter)
            widgetHeight(R.id.focus_footer, footerHeight.coerceAtLeast(0f))
            bindAdjacentDay(context, id, yesterday, snapshot.yesterday, showFooter, cardVerticalPadding, strings, scale, palette)
            bindAdjacentDay(context, id, tomorrow, snapshot.tomorrow, showFooter, cardVerticalPadding, strings, scale, palette)
        }
    }

    private fun todayRow(context: Context, item: WidgetItem, scale: Float, palette: NativeWidgetPalette): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_focus_today_row).apply {
            val color = palette.event(item.kind)
            val background = if (item.kind == EventKind.HOLY_DAY) palette.holyBackground else palette.surfaceVariant
            widgetBackgroundTint(R.id.focus_today_event_card, background)
            widgetBackgroundTint(R.id.focus_today_event_icon, palette.surfaceVariant)
            widgetText(R.id.focus_today_event_icon, widgetEventIcon(item.kind), 11.5f * scale, color)
            widgetText(R.id.focus_today_event_text, listOfNotNull(item.time, item.title).joinToString("  "), 12.5f * scale, color)
        }

    private fun RemoteViews.bindAdjacentDay(
        context: Context,
        id: Int,
        views: AdjacentViews,
        day: WidgetDay,
        showFooter: Boolean,
        verticalPadding: Int,
        strings: WidgetStrings,
        scale: Float,
        palette: NativeWidgetPalette,
    ) {
        val dateLabel = strings.number(day.date.dayOfMonth) + " " +
            CalendarWords.month(day.date.monthValue, strings.khmer, short = true)
        val unavailable = !day.supported || day.unavailable
        val items = if (showFooter && !unavailable) day.items else emptyList()
        val status = when {
            unavailable -> daySummary(day, strings)
            items.isEmpty() -> strings(R.string.widget_no_events)
            else -> ""
        }
        widgetBackgroundTint(views.card, palette.surfaceVariant)
        widgetDateClick(context, views.card, id, day.date)
        focusPadding(context, views.card, 10, verticalPadding)
        widgetText(views.label, dateLabel, 12.5f * scale, palette.accent)
        widgetVisible(views.status, items.isEmpty())
        widgetText(views.status, status, 11.5f * scale, if (unavailable) palette.text else palette.secondary)
        widgetVisible(views.list, items.isNotEmpty())
        widgetEventList(context, views.list, R.id.focus_adjacent_event_row, id, day.date, items) { item ->
            RemoteViews(context.packageName, R.layout.widget_focus_adjacent_row).apply {
                val text = widgetEventIcon(item.kind) + " " + listOfNotNull(item.time, item.title).joinToString(" ")
                widgetText(R.id.focus_adjacent_event_text, text, 11.5f * scale, palette.event(item.kind))
            }
        }
    }

    private fun RemoteViews.focusPadding(context: Context, viewId: Int, horizontal: Int, top: Int, bottom: Int = top) {
        val density = context.resources.displayMetrics.density
        val sides = (horizontal * density).roundToInt()
        setViewPadding(viewId, sides, (top * density).roundToInt(), sides, (bottom * density).roundToInt())
    }

    private data class AdjacentViews(val card: Int, val label: Int, val status: Int, val list: Int)

    private val yesterday = AdjacentViews(
        R.id.focus_yesterday_card, R.id.focus_yesterday_date, R.id.focus_yesterday_status, R.id.focus_yesterday_list,
    )
    private val tomorrow = AdjacentViews(
        R.id.focus_tomorrow_card, R.id.focus_tomorrow_date, R.id.focus_tomorrow_status, R.id.focus_tomorrow_list,
    )
}
