// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import com.rsgkh.calendar.R
import kotlin.math.roundToInt

/** A date tile and three detail lines that can fill one or two launcher rows. */
internal object GlanceWidgetRenderer {
    suspend fun update(context: Context, id: Int) =
        updateNativeWidget(context, id, ::build, defaultHeightDp = 60f)

    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        id: Int,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews {
        val strings = WidgetStrings(context, snapshot.settings.khmer)
        val palette = NativeWidgetPalette(snapshot.settings)
        val date = snapshot.today
        val compact = widthDp < 220f
        val appScale = snapshot.settings.widgetFontScale.multiplier
        val labels = glanceLabels(snapshot, strings, compact)
        val metrics = context.resources.displayMetrics
        fun px(dp: Float) = (dp * metrics.density).roundToInt()
        val watermarkSide = (minOf(widthDp, heightDp) - 16f).coerceAtLeast(0f)
        val animal = snapshot.details?.let { zodiacDrawable(it.animalYear) }
        val version = if (labels.showAppVersion) glanceAppVersionLabel(strings.khmer) else ""
        val dayColor = if (WidgetPolicy.isTodayHoliday(snapshot)) palette.holiday else palette.accent
        val weekday = strings.plannerWeekday(date)
        val dayNumber = strings.number(date.dayOfMonth)
        val timezone = WidgetPolicy.timezoneLabel(snapshot.settings.todayTimeZone, strings.khmer, emojiOnly = true)
        val holy = "🪷".takeIf { labels.holy }
        val clashSign = "×".takeIf { labels.clash != null }
        val compactText = (if (labels.showAppVersion) version else labels.traditional).takeIf { compact }
        val showVersion = !compact && labels.showAppVersion
        val solarSize = if (compact) 11.5f else 12.5f
        val lunarSize = if (compact) 11f else 12f
        val holySize = if (compact) 11f else 14f

        // Match the actual label text and typefaces so Khmer and emoji fallback metrics are included.
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun lineHeight(text: String?, sizeSp: Float, typeface: Typeface = Typeface.DEFAULT): Int {
            if (text.isNullOrEmpty()) return 0
            paint.typeface = typeface
            paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp * appScale, metrics)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, Int.MAX_VALUE)
                .setIncludePad(true)
                .setUseLineSpacingFromFallbacks(true)
                .build().height
        }
        val dateTextHeight = lineHeight(weekday, 11f, Typeface.DEFAULT_BOLD) +
            lineHeight(dayNumber, 20f, Typeface.DEFAULT_BOLD) + lineHeight(timezone, 10f)
        val detailTextHeight = lineHeight(labels.solar, solarSize, Typeface.create("sans-serif-medium", Typeface.NORMAL)) +
            lineHeight(labels.lunar, lunarSize)
        val badgeTextHeight = maxOf(lineHeight(holy, holySize), lineHeight(labels.zodiac, 14f),
            lineHeight(labels.ganzhi, 14f), lineHeight(labels.clash, 14f))
        val otherRowHeight = maxOf(lineHeight(compactText, 11f), lineHeight(version.takeIf { showVersion }, 11f),
            lineHeight(clashSign, 14f))
        val normalRowHeight = maxOf(otherRowHeight, badgeTextHeight + if (badgeTextHeight > 0) 2 * px(1f) else 0)
        val horizontalInset = px(if (compact) 6f else 8f)
        val height = px(heightDp)
        val normalHeight = 2 * horizontalInset + maxOf(dateTextHeight, detailTextHeight + normalRowHeight + 2 * px(3f))
        val tighten = heightDp > 0f && normalHeight > height
        val verticalInset = if (tighten) px(4f) else horizontalInset
        val rowGap = px(if (tighten) 1f else 3f)
        val refreshTop = px(if (tighten) 4f else 8f)
        val badgeVerticalPadding = if (tighten) 0 else px(1f)
        val fontFit = if (tighten) {
            val availableHeight = height - 2 * verticalInset
            val rightTextHeight = detailTextHeight + maxOf(otherRowHeight, badgeTextHeight)
            minOf(1f, availableHeight.toFloat() / dateTextHeight,
                (availableHeight - 2 * rowGap).toFloat() / rightTextHeight).coerceAtLeast(0.75f)
        } else 1f
        val scale = appScale * fontFit

        return RemoteViews(context.packageName, R.layout.widget_glance).apply {
            widgetBackgroundTint(android.R.id.background, palette.background)
            widgetDateClick(context, android.R.id.background, id, date)
            setViewPadding(R.id.glance_content, horizontalInset, verticalInset, horizontalInset, verticalInset)
            // Rounded pixels preserve the XML margins at fractional screen densities.
            setViewLayoutMargin(R.id.glance_lunar, RemoteViews.MARGIN_TOP, rowGap.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(R.id.glance_badge_row, RemoteViews.MARGIN_TOP, rowGap.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            setViewLayoutMargin(R.id.glance_refresh, RemoteViews.MARGIN_TOP,
                refreshTop.toFloat(), TypedValue.COMPLEX_UNIT_PX)

            widgetVisible(R.id.glance_watermark, animal != null)
            setImageViewResource(R.id.glance_watermark, animal ?: 0)
            widgetWidth(R.id.glance_watermark, watermarkSide)
            widgetHeight(R.id.glance_watermark, watermarkSide)
            widgetImageTint(R.id.glance_watermark, palette.artworkAccent)
            setInt(R.id.glance_watermark, "setImageAlpha", (resolveAnimalAlpha(context, snapshot) * 255).roundToInt())

            widgetWidth(R.id.glance_date, (widthDp * 0.24f).coerceIn(48f, 96f))
            widgetWidth(R.id.glance_date_gap, if (compact) 7.5f else 8f)
            widgetBackgroundTint(R.id.glance_date, palette.surfaceVariant)
            widgetText(R.id.glance_weekday, weekday, 11f * scale, palette.weekdayLabelColor(date.dayOfWeek))
            widgetText(R.id.glance_day_number, dayNumber, 20f * scale, dayColor)
            widgetText(R.id.glance_timezone, timezone, 10f * scale, palette.secondary)
            widgetText(R.id.glance_solar, labels.solar, solarSize * scale, palette.text)
            widgetText(R.id.glance_lunar, labels.lunar, lunarSize * scale, palette.secondary)

            badge(R.id.glance_holy_badge, holy, holySize * scale, palette.holy, palette.holyBackground)
            setViewLayoutMargin(R.id.glance_holy_badge, RemoteViews.MARGIN_END,
                if (compact) 2f else 4f, TypedValue.COMPLEX_UNIT_DIP)

            val compactColor = if (labels.showAppVersion) palette.secondary else palette.text
            widgetVisible(R.id.glance_compact_text, compact)
            widgetText(R.id.glance_compact_text, compactText.orEmpty(), 11f * scale, compactColor)

            badge(R.id.glance_zodiac_badge, labels.zodiac, 14f * scale, palette.text, palette.surfaceVariant)
            widgetVisible(R.id.glance_zodiac_gap, labels.zodiac != null && labels.ganzhi != null)
            badge(R.id.glance_ganzhi_badge, labels.ganzhi, 14f * scale, palette.text, palette.surfaceVariant)
            widgetVisible(R.id.glance_clash_sign, labels.clash != null)
            widgetText(R.id.glance_clash_sign, clashSign.orEmpty(), 14f * scale, palette.secondary)
            badge(R.id.glance_clash_badge, labels.clash, 14f * scale, palette.text, palette.surfaceVariant)

            for (badge in intArrayOf(R.id.glance_holy_badge, R.id.glance_zodiac_badge,
                R.id.glance_ganzhi_badge, R.id.glance_clash_badge)) {
                val padding = px(if (badge == R.id.glance_holy_badge && compact) 2f else 4f)
                setViewPadding(badge, padding, badgeVerticalPadding, padding, badgeVerticalPadding)
            }
            widgetVisible(R.id.glance_app_version, showVersion)
            widgetText(R.id.glance_app_version, if (showVersion) version else "", 11f * scale, palette.secondary)
            WidgetRefreshControl.style(this, R.id.glance_refresh, context, id, strings(R.string.widget_refresh), palette)
        }
    }

    private fun RemoteViews.badge(
        viewId: Int,
        text: String?,
        sizeSp: Float,
        color: WidgetColor,
        background: WidgetColor,
    ) {
        widgetVisible(viewId, text != null)
        widgetText(viewId, text.orEmpty(), sizeSp, color)
        widgetBackgroundTint(viewId, background)
    }
}
