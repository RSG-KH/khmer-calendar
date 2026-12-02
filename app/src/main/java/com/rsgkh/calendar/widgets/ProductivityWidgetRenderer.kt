// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.RemoteViews
import com.rsgkh.calendar.R
import com.rsgkh.calendar.domain.Zodiac
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.i18n.L
import kotlin.math.roundToInt

internal object ProductivityWidgetRenderer {
    suspend fun update(context: Context, id: Int) = updateNativeWidget(context, id, ::build)

    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        id: Int,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews {
        val settings = snapshot.settings
        val strings = WidgetStrings(context, settings.khmer)
        val palette = NativeWidgetPalette(settings)
        val scale = settings.widgetFontScale.multiplier
        val date = snapshot.today
        val details = snapshot.details
        val lunar = details?.lunar

        val shortLayout = widthDp >= 400f && heightDp < 125f
        val showDetailsList = !shortLayout && widthDp >= 330f && heightDp >= 120f
        val scaledWidth = scale.coerceAtLeast(1f)
        val compactWidth = ((if (widthDp > 0f) widthDp - 24f else 334f) * 0.36f)
            .coerceIn(0f, 105f * scaledWidth)
        // After the two 11dp edges and the 8dp gap, leave enough room for an event
        // icon and title even when the preferred left card grows at large font scales.
        val bodyWidth = (widthDp - 30f).coerceAtLeast(0f)
        val minimumEventWidth = minOf(maxOf(96f, 64f * scaledWidth), bodyWidth / 2f)
        val leftWidth = if (showDetailsList) minOf(152f * scaledWidth, bodyWidth - minimumEventWidth)
            else compactWidth

        val traditional = details?.let {
            strings(R.string.widget_traditional_year, it.animalLabel(strings.khmer),
                L.text("calendar.sak.${it.sak}", strings.khmer))
        }.orEmpty()
        val beYear = lunar?.let { " · " + strings(R.string.widget_buddhist_year, strings.number(it.buddhistYear)) }.orEmpty()
        val animal = details?.let { animalEmoji(it.animalYear) } ?: "🐾"
        val emojiOnly = widthDp / scale < 340f
        val timezone = WidgetPolicy.timezoneLabel(settings.todayTimeZone, strings.khmer, emojiOnly)
        val density = context.resources.displayMetrics.density
        val timezoneHorizontalPadding = ((if (emojiOnly) 6 else 8) * density).roundToInt()
        val timezoneVerticalPadding = (3 * density).roundToInt()

        val weekday = CalendarWords.weekday(date.dayOfWeek.value, strings.khmer, style = "short")
        val month = CalendarWords.month(date.monthValue, strings.khmer, short = true)
        val lunarMonth = lunar?.let { L.text("calendar.lunar_month.${it.month}", strings.khmer) }
        val lunarDay = lunar?.let { "${it.shortLabel(strings.khmer)} ${moonEmoji(it).trim()}" }
        val holy = when {
            settings.showHolyDaysInCalendar && lunar?.isHolyDay == true -> "${strings(R.string.widget_holy_day)} 🪷"
            settings.showHolyDaysInCalendar && lunar?.isShavingDay == true -> "${strings(R.string.widget_shaving_day)} 🙏"
            else -> null
        }
        val zodiac = if (settings.enableAstrologyAndZodiac && settings.showWesternZodiac) {
            strings.zodiac(details?.zodiac ?: Zodiac.forDate(date))
        } else null

        val layout = if (shortLayout) R.layout.widget_productivity_short else R.layout.widget_productivity
        return RemoteViews(context.packageName, layout).apply {
            widgetBackgroundTint(android.R.id.background, palette.background)
            widgetDateClick(context, android.R.id.background, id, date)
            widgetVisible(R.id.productivity_watermark, details != null)
            setImageViewResource(R.id.productivity_watermark, details?.let { zodiacDrawable(it.animalYear) } ?: 0)
            widgetImageTint(R.id.productivity_watermark, palette.artworkAccent)
            setInt(R.id.productivity_watermark, "setImageAlpha",
                (resolveAnimalAlpha(context, snapshot) * 255).roundToInt())

            widgetBackgroundTint(R.id.productivity_year, palette.surfaceVariant)
            widgetText(R.id.productivity_year, "$animal $traditional$beYear", 12.5f * scale, palette.text)
            widgetBackgroundTint(R.id.productivity_timezone, palette.surfaceVariant)
            widgetVisible(R.id.productivity_timezone, widthDp >= 315f)
            widgetText(R.id.productivity_timezone, timezone, 12.5f * scale, palette.secondary)
            setViewPadding(R.id.productivity_timezone, timezoneHorizontalPadding, timezoneVerticalPadding,
                timezoneHorizontalPadding, timezoneVerticalPadding)
            WidgetRefreshControl.style(this, R.id.productivity_refresh, context, id,
                strings(R.string.widget_refresh), palette)

            widgetBackgroundTint(R.id.productivity_left_card, palette.surfaceVariant)
            widgetWidth(R.id.productivity_left_card, leftWidth)
            if (showDetailsList) {
                widgetWidth(R.id.productivity_day, 56f * scale)
            } else {
                setViewLayoutWidth(R.id.productivity_day, ViewGroup.LayoutParams.MATCH_PARENT.toFloat(),
                    TypedValue.COMPLEX_UNIT_PX)
            }
            widgetText(R.id.productivity_weekday, if (strings.khmer) weekday.removePrefix("ថ្ងៃ") else weekday,
                (if (showDetailsList) 13.5f else 15f) * scale, palette.secondary)
            widgetText(R.id.productivity_day_number, strings.number(date.dayOfMonth),
                (if (showDetailsList) 30f else 36f) * scale,
                if (WidgetPolicy.isTodayHoliday(snapshot)) palette.holiday else palette.accent)
            widgetVisible(R.id.productivity_details, showDetailsList)
            widgetText(R.id.productivity_month, if (strings.khmer) month.removePrefix("ខែ") else month,
                12f * scale, palette.text)
            widgetVisible(R.id.productivity_lunar_month, lunarMonth != null)
            widgetText(R.id.productivity_lunar_month, lunarMonth.orEmpty(), 11.5f * scale, palette.secondary)
            widgetVisible(R.id.productivity_lunar_day, lunarDay != null)
            widgetText(R.id.productivity_lunar_day, lunarDay.orEmpty(), 11.5f * scale, palette.accent)
            widgetVisible(R.id.productivity_holy_day, holy != null)
            widgetText(R.id.productivity_holy_day, holy.orEmpty(), 11.5f * scale, palette.holy)
            widgetVisible(R.id.productivity_zodiac, zodiac != null)
            widgetText(R.id.productivity_zodiac, zodiac.orEmpty(), 11.5f * scale, palette.text)

            if (shortLayout) {
                val horizontal = (10 * density).roundToInt()
                val vertical = (3 * density).roundToInt()
                setViewPadding(R.id.productivity_today_card, horizontal, vertical, horizontal, vertical)
                setViewPadding(R.id.productivity_tomorrow_card, horizontal, vertical, horizontal, vertical)
            }
            val noEvents = strings(R.string.widget_no_events)
            eventCard(context, id, snapshot.current, strings(R.string.widget_today_heading), noEvents, palette, scale,
                R.id.productivity_today_card, R.id.productivity_today_heading, R.id.productivity_today_empty,
                R.id.productivity_today_list)
            eventCard(context, id, snapshot.tomorrow, strings(R.string.widget_tomorrow), noEvents, palette, scale,
                R.id.productivity_tomorrow_card, R.id.productivity_tomorrow_heading, R.id.productivity_tomorrow_empty,
                R.id.productivity_tomorrow_list)
        }
    }

    private fun RemoteViews.eventCard(
        context: Context,
        id: Int,
        day: WidgetDay,
        heading: String,
        noEvents: String,
        palette: NativeWidgetPalette,
        scale: Float,
        cardId: Int,
        headingId: Int,
        emptyId: Int,
        listId: Int,
    ) {
        widgetBackgroundTint(cardId, palette.surfaceVariant)
        widgetText(headingId, heading, 12.5f * scale, palette.accent)
        widgetText(emptyId, noEvents, 11.5f * scale, palette.secondary)
        widgetVisible(emptyId, day.items.isEmpty())
        widgetVisible(listId, day.items.isNotEmpty())
        widgetDateClick(context, cardId, id, day.date)
        widgetDateClick(context, headingId, id, day.date)
        widgetDateClick(context, emptyId, id, day.date)
        widgetEventList(context, listId, R.id.productivity_event_row, id, day.date, day.items) { item ->
            val color = palette.event(item.kind)
            RemoteViews(context.packageName, R.layout.widget_productivity_row).apply {
                widgetText(R.id.productivity_event_icon, widgetEventIcon(item.kind), 12f * scale, color)
                widgetText(R.id.productivity_event_text, listOfNotNull(item.time, item.title).joinToString(" "),
                    12f * scale, color)
            }
        }
    }
}
