// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.color.ColorProvider as DayNightColor
import androidx.glance.unit.ColorProvider
import com.rsgkh.calendar.data.AppSettings
import com.rsgkh.calendar.data.EventKind
import com.rsgkh.calendar.data.ThemeMode
import com.rsgkh.calendar.ui.accentColor
import com.rsgkh.calendar.ui.artworkAccentColor
import com.rsgkh.calendar.ui.holidayColor
import com.rsgkh.calendar.ui.holyDayColor
import com.rsgkh.calendar.ui.personalEventColor
import com.rsgkh.calendar.ui.weekdayNameColor
import java.time.DayOfWeek
import kotlin.math.roundToInt

internal data class WidgetColor(val light: Int, val dark: Int) {
    fun resolve(context: Context): Int =
        if (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES) dark else light

    fun withAlpha(alpha: Float): WidgetColor {
        val mask = (alpha.coerceIn(0f, 1f) * 255f).roundToInt() shl 24
        return WidgetColor((light and 0x00FFFFFF) or mask, (dark and 0x00FFFFFF) or mask)
    }
}

/** Day/night colors using translucent matte foreground containers so the background animal is visible. */
internal class NativeWidgetPalette(settings: AppSettings) {
    private val mode = settings.theme
    private val highlightWeekdayNames = settings.highlightWeekdayNames
    private val highlightSunday = settings.highlightSunday
    private val lightAccent = accentColor(settings.accent, false)
    private val darkAccent = accentColor(settings.accent, true)

    // Calendar container background from the app
    val background = token(
        Color.White,
        Color(0xFF1A1D24),
    )

    // Semi-transparent matte for foreground elements (so background animal shines through)
    val surfaceVariant = token(
        Color(0xFFF0F2F7).copy(alpha = 0.70f),
        Color(0xFF252932).copy(alpha = 0.55f),
    )

    val text = token(Color(0xFF222632), Color(0xFFE9EAF0))
    val secondary = token(Color(0xFF6D7485), Color(0xFFA2A8B7))
    val accent = token(lightAccent, darkAccent)
    val artworkAccent = token(artworkAccentColor(settings.accent, false), artworkAccentColor(settings.accent, true))
    val plannerToday = token(lightAccent.copy(alpha = 0.10f), darkAccent.copy(alpha = 0.10f))
    val todayCell = token(lightAccent.copy(alpha = 0.20f), darkAccent.copy(alpha = 0.20f))

    // Content on top of a filled accent cell (the today highlight). Light accents are deep
    // enough for white; dark accents are pastels, so use dark text there.
    val onAccent = token(Color.White, Color(0xFF1A1D24))

    // Holiday colors with matte background
    val holiday = token(holidayColor(false), holidayColor(true))
    val holidayBackground = token(
        Color(0xFFFDE8EF).copy(alpha = 0.75f),
        Color(0xFF382329).copy(alpha = 0.60f),
    )

    // Holy Day colors with matte background
    val holy = token(holyDayColor(false), holyDayColor(true))
    val holyBackground = token(
        Color(0xFFFFF3E4).copy(alpha = 0.75f),
        Color(0xFF382C24).copy(alpha = 0.60f),
    )

    val personal = token(personalEventColor(false), personalEventColor(true))
    val personalBackground = token(
        personalEventColor(false).copy(alpha = 0.16f), personalEventColor(true).copy(alpha = 0.20f),
    )
    val observanceBackground = token(
        lightAccent.copy(alpha = 0.16f), darkAccent.copy(alpha = 0.20f),
    )

    fun eventBackground(kind: EventKind): WidgetColor = when (kind) {
        EventKind.HOLIDAY -> holidayBackground
        EventKind.OBSERVANCE -> observanceBackground
        EventKind.HOLY_DAY -> holyBackground
        EventKind.CUSTOM -> personalBackground
    }

    fun weekdayColor(day: DayOfWeek): WidgetColor =
        token(weekdayNameColor(day, false), weekdayNameColor(day, true))

    fun weekdayLabelColor(day: DayOfWeek): WidgetColor = when {
        highlightWeekdayNames -> weekdayColor(day)
        highlightSunday && day == DayOfWeek.SUNDAY -> holiday
        else -> secondary
    }

    fun event(kind: EventKind): WidgetColor = when (kind) {
        EventKind.HOLIDAY -> holiday
        EventKind.OBSERVANCE -> accent
        EventKind.HOLY_DAY -> holy
        EventKind.CUSTOM -> personal
    }

    private fun token(day: Color, night: Color): WidgetColor = when (mode) {
        ThemeMode.SYSTEM -> WidgetColor(day.toArgb(), night.toArgb())
        ThemeMode.LIGHT -> WidgetColor(day.toArgb(), day.toArgb())
        ThemeMode.DARK -> WidgetColor(night.toArgb(), night.toArgb())
    }
}

/** Bridge for the remaining Glance widgets and Planner's existing renderer. */
internal class WidgetPalette(settings: AppSettings) {
    private val colors = NativeWidgetPalette(settings)

    val background = colors.background.asGlanceColor()
    val surfaceVariant = colors.surfaceVariant.asGlanceColor()
    val text = colors.text.asGlanceColor()
    val secondary = colors.secondary.asGlanceColor()
    val accent = colors.accent.asGlanceColor()
    val artworkAccent = colors.artworkAccent.asGlanceColor()
    val plannerToday = colors.plannerToday.asGlanceColor()
    val todayCell = colors.todayCell.asGlanceColor()
    val onAccent = colors.onAccent.asGlanceColor()
    val holiday = colors.holiday.asGlanceColor()
    val holidayBackground = colors.holidayBackground.asGlanceColor()
    val holy = colors.holy.asGlanceColor()
    val holyBackground = colors.holyBackground.asGlanceColor()
    val personal = colors.personal.asGlanceColor()
    val personalBackground = colors.personalBackground.asGlanceColor()
    val observanceBackground = colors.observanceBackground.asGlanceColor()

    fun eventBackground(kind: EventKind) = colors.eventBackground(kind).asGlanceColor()
    fun weekdayColor(day: DayOfWeek) = colors.weekdayColor(day).asGlanceColor()
    fun weekdayLabelColor(day: DayOfWeek) = colors.weekdayLabelColor(day).asGlanceColor()
    fun event(kind: EventKind) = colors.event(kind).asGlanceColor()

    private fun WidgetColor.asGlanceColor(): ColorProvider =
        if (light == dark) ColorProvider(Color(light)) else DayNightColor(Color(light), Color(dark))
}
