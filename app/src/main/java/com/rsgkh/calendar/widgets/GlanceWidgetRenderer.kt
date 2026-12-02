// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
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
        val scale = snapshot.settings.widgetFontScale.multiplier
        val labels = glanceLabels(snapshot, strings, compact)
        val density = context.resources.displayMetrics.density
        val inset = ((if (compact) 6 else 8) * density).roundToInt()
        val badgePadding = ((if (compact) 2 else 4) * density).roundToInt()
        val watermarkSide = (minOf(widthDp, heightDp) - 16f).coerceAtLeast(0f)
        val animal = snapshot.details?.let { zodiacDrawable(it.animalYear) }
        val version = if (labels.showAppVersion) glanceAppVersionLabel(strings.khmer) else ""
        val dayColor = if (WidgetPolicy.isTodayHoliday(snapshot)) palette.holiday else palette.accent

        return RemoteViews(context.packageName, R.layout.widget_glance).apply {
            widgetBackgroundTint(android.R.id.background, palette.background)
            widgetDateClick(context, android.R.id.background, id, date)
            setViewPadding(R.id.glance_content, inset, inset, inset, inset)

            widgetVisible(R.id.glance_watermark, animal != null)
            setImageViewResource(R.id.glance_watermark, animal ?: 0)
            widgetWidth(R.id.glance_watermark, watermarkSide)
            widgetHeight(R.id.glance_watermark, watermarkSide)
            widgetImageTint(R.id.glance_watermark, palette.artworkAccent)
            setInt(R.id.glance_watermark, "setImageAlpha", (resolveAnimalAlpha(context, snapshot) * 255).roundToInt())

            widgetWidth(R.id.glance_date, (widthDp * 0.24f).coerceIn(48f, 96f))
            widgetWidth(R.id.glance_date_gap, if (compact) 7.5f else 8f)
            widgetBackgroundTint(R.id.glance_date, palette.surfaceVariant)
            widgetText(R.id.glance_weekday, strings.plannerWeekday(date), 11f * scale, palette.weekdayLabelColor(date.dayOfWeek))
            widgetText(R.id.glance_day_number, strings.number(date.dayOfMonth), 20f * scale, dayColor)
            val timezone = WidgetPolicy.timezoneLabel(snapshot.settings.todayTimeZone, strings.khmer, emojiOnly = true)
            widgetText(R.id.glance_timezone, timezone, 10f * scale, palette.secondary)
            widgetText(R.id.glance_solar, labels.solar, (if (compact) 11.5f else 12.5f) * scale, palette.text)
            widgetText(R.id.glance_lunar, labels.lunar, (if (compact) 11f else 12f) * scale, palette.secondary)

            badge(R.id.glance_holy_badge, "🪷".takeIf { labels.holy },
                (if (compact) 11f else 14f) * scale, palette.holy, palette.holyBackground)
            setViewPadding(R.id.glance_holy_badge, badgePadding, density.roundToInt(), badgePadding, density.roundToInt())
            setViewLayoutMargin(R.id.glance_holy_badge, RemoteViews.MARGIN_END,
                if (compact) 2f else 4f, TypedValue.COMPLEX_UNIT_DIP)

            val compactText = if (labels.showAppVersion) version else labels.traditional
            val compactColor = if (labels.showAppVersion) palette.secondary else palette.text
            widgetVisible(R.id.glance_compact_text, compact)
            widgetText(R.id.glance_compact_text, if (compact) compactText else "", 11f * scale, compactColor)

            badge(R.id.glance_zodiac_badge, labels.zodiac, 14f * scale, palette.text, palette.surfaceVariant)
            widgetVisible(R.id.glance_zodiac_gap, labels.zodiac != null && labels.ganzhi != null)
            badge(R.id.glance_ganzhi_badge, labels.ganzhi, 14f * scale, palette.text, palette.surfaceVariant)
            widgetVisible(R.id.glance_clash_sign, labels.clash != null)
            widgetText(R.id.glance_clash_sign, if (labels.clash != null) "×" else "", 14f * scale, palette.secondary)
            badge(R.id.glance_clash_badge, labels.clash, 14f * scale, palette.text, palette.surfaceVariant)

            val showVersion = !compact && labels.showAppVersion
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
