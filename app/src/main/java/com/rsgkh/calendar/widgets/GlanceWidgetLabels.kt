// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import com.rsgkh.calendar.BuildConfig
import com.rsgkh.calendar.R
import com.rsgkh.calendar.domain.ganzhiAnimalLabel
import com.rsgkh.calendar.engine.ChineseZodiacCalculator
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.i18n.L

internal fun glanceAppVersionLabel(khmer: Boolean): String =
    "${L.text("app.name", khmer)} ${BuildConfig.VERSION_NAME}"

internal data class GlanceLabels(
    val solar: String,
    val lunar: String,
    val traditional: String,
    val holy: Boolean,
    val zodiac: String?,
    val ganzhi: String?,
    val clash: String?,
    val showAppVersion: Boolean,
)

internal fun glanceLabels(snapshot: WidgetSnapshot, strings: WidgetStrings, compact: Boolean): GlanceLabels {
    val date = snapshot.today
    val details = snapshot.details
    val khmer = strings.khmer
    val rawMonth = CalendarWords.month(date.monthValue, khmer, short = compact)
    val month = if (compact) {
        if (khmer) rawMonth.removePrefix("ខែ") else rawMonth.take(3)
    } else rawMonth
    val solar = buildString {
        append(month)
        if (!compact) {
            append(' ')
            append(strings.number(date.year))
        }
        details?.let {
            append(" · ")
            val beYear = strings.number(it.lunar.buddhistYear)
            append(if (compact) beYear else strings(R.string.widget_buddhist_year, beYear))
        }
    }
    val sak = details?.let { L.text("calendar.sak.${it.sak}", khmer) }.orEmpty()
    val animal = details?.animalLabel(khmer).orEmpty()
    val traditional = if (details == null) "" else if (khmer) "ឆ្នាំ$animal · $sak" else "$animal · $sak"
    val lunar = details?.let {
        val monthName = L.text("calendar.lunar_month.${it.lunar.month}", khmer)
        val dayAndMonth = "${it.lunar.shortLabel(khmer)} · $monthName"
        if (compact) dayAndMonth else "$dayAndMonth · $traditional"
    } ?: strings(R.string.widget_lunar_unavailable)
    val holy = (snapshot.settings.showHolyDaysInCalendar || snapshot.settings.showHolyDaysInEvents) &&
        details?.lunar?.isHolyDay == true
    val zodiac = if (!compact && (snapshot.settings.enableAstrologyAndZodiac && snapshot.settings.showWesternZodiac)) details?.zodiac?.emoji?.trim() else null
    val animalPillars = if (!compact && (snapshot.settings.enableAstrologyAndZodiac && snapshot.settings.showGanzhi) && details != null && date.year in 1900..2100) {
        runCatching {
            val yearPillar = ChineseZodiacCalculator.getYearPillar(date.year, date.monthValue, date.dayOfMonth)
            val monthPillar = ChineseZodiacCalculator.getMonthPillar(date.year, date.monthValue, date.dayOfMonth)
            val pillars = listOf(yearPillar, monthPillar, details.ganzhiDay)
            val animals = pillars.joinToString("") {
                it.branch.ganzhiAnimalLabel(khmer, useEmoji = true)
            }
            val clashes = pillars.joinToString("") {
                it.clashBranch.ganzhiAnimalLabel(khmer, useEmoji = true)
            }
            animals to clashes
        }.getOrNull()
    } else null
    return GlanceLabels(solar, lunar, traditional, holy, zodiac,
        animalPillars?.first, animalPillars?.second,
        !holy && (if (compact) traditional.isBlank() else zodiac == null && animalPillars == null))
}
