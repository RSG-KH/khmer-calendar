// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.RemoteViews
import com.rsgkh.calendar.R
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.i18n.L
import java.time.DayOfWeek
import java.time.YearMonth
import kotlin.math.roundToInt

internal object MonthWidgetRenderer {
    suspend fun update(context: Context, id: Int) = updateNativeWidget(
        context, id, ::build, defaultHeightDp = 210f,
        load = { WidgetDataSource.load(context, id, includeMonth = true) },
    )

    fun build(context: Context, snapshot: WidgetSnapshot, id: Int, widthDp: Float, heightDp: Float): RemoteViews {
        val settings = snapshot.settings
        val strings = WidgetStrings(context, settings.khmer)
        val palette = NativeWidgetPalette(settings)
        val scale = settings.widgetFontScale.multiplier
        val month = YearMonth.from(snapshot.today)
        val compact = heightDp in 1f..250f
        val showLegend = heightDp !in 1f..195f
        val maxWidth = WidgetPolicy.monthCardMaxWidth(heightDp)
        val effectiveWidth = if (widthDp > 0f) minOf(widthDp, maxWidth) else maxWidth
        val outerHorizontal = if (effectiveWidth < 380f) 10f else 14f
        val outerVertical = if (compact) 4f else 10f
        val dividerVertical = if (compact) 2f else 6f
        val density = context.resources.displayMetrics.density

        return RemoteViews(context.packageName, R.layout.widget_month).apply {
            if (widthDp > maxWidth) widgetWidth(android.R.id.background, maxWidth)
            else setViewLayoutWidth(android.R.id.background, ViewGroup.LayoutParams.MATCH_PARENT.toFloat(),
                TypedValue.COMPLEX_UNIT_PX)
            widgetBackgroundTint(android.R.id.background, palette.background)
            widgetDateClick(context, android.R.id.background, id, snapshot.today)
            dpPadding(R.id.month_content, density, outerHorizontal, outerVertical)
            bindWatermark(context, snapshot, month, palette.artworkAccent)
            bindHeader(context, snapshot, id, month, effectiveWidth, compact, strings, palette, scale)

            dpPadding(R.id.month_header_divider, density, 0f, dividerVertical)
            widgetBackgroundTint(R.id.month_header_divider_line, palette.secondary)
            dpPadding(R.id.month_weekdays, density, 0f, 0f, if (compact) 1f else 3f)
            val firstWeekday = if (settings.mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
            val weekdayStyle = if (settings.showLongerWeekdayNames) "grid_long" else "grid"
            weekdayLabels.forEachIndexed { offset, label ->
                val weekday = firstWeekday.plus(offset.toLong())
                widgetText(label, CalendarWords.weekday(weekday.value, strings.khmer, weekdayStyle),
                    (if (compact) 10f else 11f) * scale, palette.weekdayLabelColor(weekday))
            }

            // Retain the marker budget from the calendar grid, including Android's font scale.
            val gapMultiplier = if (scale >= 1.05f) 1f + ((scale - 1f) / 0.10f) * 0.10f else 1f
            val rawFontScale = scale * context.resources.configuration.fontScale.coerceAtLeast(0.85f)
            val markerScale = if (rawFontScale > 1f) 1f + (rawFontScale - 1f) * 0.65f else rawFontScale
            val cell = CellMetrics(
                numberSp = (if (compact) 11.5f else 13f) * scale,
                numberBottom = (if (compact) 6.5f else 8f) * gapMultiplier,
                markerTop = (if (compact) 13f else 14f) * gapMultiplier,
                markerSize = (if (compact) 6f else 7.5f) * markerScale,
                width = ((effectiveWidth - 2f * outerHorizontal) / 7f).coerceAtLeast(16f),
            )
            bindGrid(context, id, snapshot, month, firstWeekday, strings, palette, cell)

            widgetVisible(R.id.month_footer_divider, showLegend)
            widgetVisible(R.id.month_legend, showLegend)
            dpPadding(R.id.month_footer_divider, density, 0f, dividerVertical)
            widgetBackgroundTint(R.id.month_footer_divider_line, palette.secondary)
            if (showLegend) bindLegend(snapshot, strings, palette, compact, scale, effectiveWidth)
        }
    }

    private fun RemoteViews.bindWatermark(context: Context, snapshot: WidgetSnapshot, month: YearMonth, tint: WidgetColor) {
        val april = month.monthValue == 4
        val currentAnimal = Math.floorMod(month.year - 4, 12)
        val alpha = (resolveAnimalAlpha(context, snapshot) * 255).roundToInt()
        watermark(R.id.month_watermark, if (april) 0 else zodiacDrawable(
            snapshot.details?.animalYear ?: currentAnimal, compact = false), alpha, tint)
        watermark(R.id.month_watermark_old,
            if (april) zodiacDrawable(Math.floorMod(currentAnimal - 1, 12)) else 0, alpha, tint)
        watermark(R.id.month_watermark_new,
            if (april) zodiacDrawable(currentAnimal, compact = false) else 0, alpha, tint)
    }

    private fun RemoteViews.watermark(view: Int, drawable: Int, alpha: Int, tint: WidgetColor) {
        widgetVisible(view, drawable != 0)
        setImageViewResource(view, drawable)
        setInt(view, "setImageAlpha", alpha)
        widgetImageTint(view, tint)
    }

    private fun RemoteViews.bindHeader(context: Context, snapshot: WidgetSnapshot, id: Int, month: YearMonth,
        width: Float, compact: Boolean, strings: WidgetStrings, palette: NativeWidgetPalette, scale: Float) {
        val density = context.resources.displayMetrics.density
        val badgeHorizontal = if (width >= 380f) 8f else 5f
        val badgeVertical = if (compact) 1f else 2f
        val gap = if (width >= 380f) 5f else 3.5f
        val size = (if (compact) 11f else if (width >= 380f) 12f else 11.5f) * scale
        dpPadding(R.id.month_header, density, 0f, 0f, if (compact) 1f else 2f)

        widgetText(R.id.month_solar_badge,
            "📅 ${CalendarWords.month(month.monthValue, strings.khmer, short = true)}", size, palette.text)
        val year = snapshot.details?.let { details ->
            val sak = L.text("calendar.sak.${details.sak}", strings.khmer)
            val traditional = strings(R.string.widget_traditional_year, details.animalLabel(strings.khmer), sak)
            val buddhist = strings(R.string.widget_buddhist_year, strings.number(details.lunar.buddhistYear))
            "${animalEmoji(details.animalYear)} $traditional · $buddhist"
        }
        widgetVisible(R.id.month_year_badge, year != null)
        widgetText(R.id.month_year_badge, year.orEmpty(), size, palette.text)
        val timezone = width >= 315f
        val emojiOnly = width / scale < 355f
        widgetVisible(R.id.month_timezone_badge, timezone)
        widgetText(R.id.month_timezone_badge, if (timezone) WidgetPolicy.timezoneLabel(
            snapshot.settings.todayTimeZone, strings.khmer, emojiOnly) else "", size, palette.secondary)
        for (badge in listOf(R.id.month_solar_badge, R.id.month_year_badge, R.id.month_timezone_badge)) {
            widgetBackgroundTint(badge, palette.surfaceVariant)
            val horizontal = if (badge == R.id.month_timezone_badge && emojiOnly) 6f else badgeHorizontal
            dpPadding(badge, density, horizontal, badgeVertical)
        }
        setViewLayoutMargin(R.id.month_year_badge, RemoteViews.MARGIN_START, gap, TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutMargin(R.id.month_timezone_badge, RemoteViews.MARGIN_START, gap, TypedValue.COMPLEX_UNIT_DIP)
        widgetDateClick(context, R.id.month_badges, id, snapshot.today)
        WidgetRefreshControl.style(this, R.id.month_refresh, context, id, strings(R.string.widget_refresh), palette)
    }

    private fun RemoteViews.bindGrid(context: Context, id: Int, snapshot: WidgetSnapshot, month: YearMonth,
        firstWeekday: DayOfWeek, strings: WidgetStrings, palette: NativeWidgetPalette, metrics: CellMetrics) {
        val startOffset = Math.floorMod(month.atDay(1).dayOfWeek.value - firstWeekday.value, 7)
        val daysInMonth = month.lengthOfMonth()
        val weekCount = (startOffset + daysInMonth + 6) / 7
        val days = snapshot.monthDays.associateBy { it.dayNumber }
        weekRows.forEachIndexed { week, row ->
            widgetVisible(row, week < weekCount)
            removeAllViews(row)
            if (week >= weekCount) return@forEachIndexed
            repeat(7) { column ->
                val number = week * 7 + column - startOffset + 1
                val cell = if (number in 1..daysInMonth) {
                    val day = days[number]
                    val date = day?.date ?: month.atDay(number)
                    val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
                    val holiday = day?.hasHoliday == true || (snapshot.settings.highlightSunday && sunday)
                    buildCell(context, id, date, strings.number(number), day, date == snapshot.today,
                        holiday, palette, metrics)
                } else RemoteViews(context.packageName, R.layout.widget_month_empty_cell)
                addView(row, cell)
            }
        }
    }

    private fun buildCell(context: Context, id: Int, date: java.time.LocalDate, number: String,
        day: MonthDayInfo?, today: Boolean, holiday: Boolean, palette: NativeWidgetPalette,
        metrics: CellMetrics): RemoteViews = RemoteViews(context.packageName, R.layout.widget_month_cell).apply {
        val density = context.resources.displayMetrics.density
        val transparent = WidgetColor(Color.TRANSPARENT, Color.TRANSPARENT)
        widgetBackgroundTint(R.id.month_cell, if (today) palette.todayCell else transparent)
        widgetDateClick(context, R.id.month_cell, id, date)
        val lotus = day?.lotusRes ?: 0
        widgetVisible(R.id.month_cell_lotus, lotus != 0)
        setImageViewResource(R.id.month_cell_lotus, lotus)
        setInt(R.id.month_cell_lotus, "setImageAlpha", (0.25f * 255).roundToInt())

        val label = if (today) SpannableString(number).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        } else number
        widgetText(R.id.month_cell_day, label, metrics.numberSp, if (holiday) palette.holiday else palette.text)
        dpPadding(R.id.month_cell_day, density, 0f, 0f, metrics.numberBottom)

        val markers = buildList {
            if (day?.hasHoliday == true) add(R.drawable.widget_mark_holiday to palette.holiday)
            if (day?.isHolyDay == true) add(R.drawable.widget_mark_holy_day to palette.holy)
            if (day?.hasObservance == true) add(R.drawable.widget_mark_observance to palette.accent)
            if (day?.hasPersonal == true) add(R.drawable.widget_mark_personal to palette.personal)
        }
        widgetVisible(R.id.month_cell_markers, markers.isNotEmpty())
        if (markers.isNotEmpty()) {
            val size = minOf(metrics.markerSize, (metrics.width - 2f) / markers.size)
            dpPadding(R.id.month_cell_markers, density, 0f, metrics.markerTop, 0f)
            markers.forEach { (drawable, color) ->
                val marker = RemoteViews(context.packageName, R.layout.widget_month_marker).apply {
                    setImageViewResource(R.id.month_cell_marker, drawable)
                    widgetImageTint(R.id.month_cell_marker, color)
                    widgetWidth(R.id.month_cell_marker, size)
                    widgetHeight(R.id.month_cell_marker, size)
                }
                addView(R.id.month_cell_markers, marker)
            }
        }
    }

    private fun RemoteViews.bindLegend(snapshot: WidgetSnapshot, strings: WidgetStrings, palette: NativeWidgetPalette,
        compact: Boolean, scale: Float, width: Float) {
        val settings = snapshot.settings
        val visible = listOf(settings.widgetShowHolidays, settings.showHolyDaysInCalendar,
            settings.showObservances && settings.widgetShowObservances, settings.widgetShowPersonal)
        val colors = listOf(palette.holiday, palette.holy, palette.accent, palette.personal)
        val gap = if (width < 380f) 5f else 8f
        val labelSize = (if (compact) 9.5f else 10.5f) * scale
        legend.forEachIndexed { index, item ->
            widgetVisible(item.container, visible[index])
            val markerSize = if (index == 0) {
                if (compact) 10f else 13f
            } else if (compact) 8f else 10f
            widgetText(item.marker, item.symbol, markerSize * scale, colors[index])
            widgetText(item.label, L.text(item.translationKey, strings.khmer), labelSize, palette.secondary)
            setViewLayoutMargin(item.container, RemoteViews.MARGIN_START,
                if (index == visible.indexOf(true)) 0f else gap, TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    private fun RemoteViews.dpPadding(view: Int, density: Float, horizontal: Float, top: Float, bottom: Float = top) {
        val horizontalPx = (horizontal * density).roundToInt()
        setViewPadding(view, horizontalPx, (top * density).roundToInt(), horizontalPx, (bottom * density).roundToInt())
    }

    private data class CellMetrics(val numberSp: Float, val numberBottom: Float, val markerTop: Float,
        val markerSize: Float, val width: Float)

    private data class LegendItem(val container: Int, val marker: Int, val label: Int,
        val symbol: String, val translationKey: String)

    private val legend = listOf(
        LegendItem(R.id.month_legend_holiday, R.id.month_legend_holiday_mark, R.id.month_legend_holiday_text,
            "●", "ui.holiday.253332"),
        LegendItem(R.id.month_legend_holy, R.id.month_legend_holy_mark, R.id.month_legend_holy_text,
            "▲", "ui.holy_day.28786d"),
        LegendItem(R.id.month_legend_observance, R.id.month_legend_observance_mark, R.id.month_legend_observance_text,
            "■", "ui.observance.5b9a87"),
        LegendItem(R.id.month_legend_personal, R.id.month_legend_personal_mark, R.id.month_legend_personal_text,
            "★", "ui.custom.917053"),
    )

    private val weekRows = intArrayOf(R.id.month_week_0, R.id.month_week_1, R.id.month_week_2, R.id.month_week_3,
        R.id.month_week_4, R.id.month_week_5)
    private val weekdayLabels = intArrayOf(R.id.month_weekday_0, R.id.month_weekday_1, R.id.month_weekday_2,
        R.id.month_weekday_3, R.id.month_weekday_4, R.id.month_weekday_5, R.id.month_weekday_6)
}
