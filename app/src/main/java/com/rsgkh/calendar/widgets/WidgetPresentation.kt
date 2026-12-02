// SPDX-License-Identifier: Apache-2.0
package com.rsgkh.calendar.widgets

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.DrawableRes
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.ThemeMode
import com.rsgkh.calendar.domain.LunarDate

@DrawableRes
internal fun zodiacDrawable(animalYear: Int, compact: Boolean = true): Int = when (Math.floorMod(animalYear, 12)) {
    0 -> if (compact) R.drawable.zodiac_rat_400 else R.drawable.zodiac_rat
    1 -> if (compact) R.drawable.zodiac_ox_400 else R.drawable.zodiac_ox
    2 -> if (compact) R.drawable.zodiac_tiger_400 else R.drawable.zodiac_tiger
    3 -> if (compact) R.drawable.zodiac_rabbit_400 else R.drawable.zodiac_rabbit
    4 -> if (compact) R.drawable.zodiac_dragon_400 else R.drawable.zodiac_dragon
    5 -> if (compact) R.drawable.zodiac_snake_400 else R.drawable.zodiac_snake
    6 -> if (compact) R.drawable.zodiac_horse_400 else R.drawable.zodiac_horse
    7 -> if (compact) R.drawable.zodiac_goat_400 else R.drawable.zodiac_goat
    8 -> if (compact) R.drawable.zodiac_monkey_400 else R.drawable.zodiac_monkey
    9 -> if (compact) R.drawable.zodiac_rooster_400 else R.drawable.zodiac_rooster
    10 -> if (compact) R.drawable.zodiac_dog_400 else R.drawable.zodiac_dog
    11 -> if (compact) R.drawable.zodiac_pig_400 else R.drawable.zodiac_pig
    else -> if (compact) R.drawable.zodiac_rat_400 else R.drawable.zodiac_rat
}

internal fun resolveAnimalAlpha(context: Context, snapshot: WidgetSnapshot): Float {
    val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val isDark = if (snapshot.settings.theme == ThemeMode.SYSTEM) isNight else snapshot.settings.theme == ThemeMode.DARK
    return if (isDark) 0.08f else 0.09f
}

internal fun animalEmoji(year: Int): String = when (Math.floorMod(year, 12)) {
    0 -> "🐀"
    1 -> "🐂"
    2 -> "🐅"
    3 -> "🐇"
    4 -> "🐉"
    5 -> "🐍"
    6 -> "🐴"
    7 -> "🐐"
    8 -> "🐒"
    9 -> "🐓"
    10 -> "🐕"
    11 -> "🐖"
    else -> "🐾"
}

internal fun moonEmoji(lunar: LunarDate?): String {
    if (lunar == null) return "🌙 "
    return when {
        lunar.waxing && lunar.day < 8 -> "🌒 "
        lunar.waxing && lunar.day == 8 -> "🌓 "
        lunar.waxing && lunar.day < 15 -> "🌔 "
        lunar.waxing -> "🌕 "
        lunar.day < 8 -> "🌖 "
        lunar.day == 8 -> "🌗 "
        lunar.day + 15 < lunar.monthLength -> "🌘 "
        else -> "🌑 "
    }
}

internal fun daySummary(day: WidgetDay, s: WidgetStrings): String = when {
    !day.supported -> s(R.string.widget_unsupported_date)
    day.unavailable -> s(R.string.widget_events_unavailable)
    day.eventCount == 0 -> s(R.string.widget_no_events)
    else -> s(if (day.eventCount == 1) R.string.widget_event_count_one else R.string.widget_event_count, s.number(day.eventCount))
}
