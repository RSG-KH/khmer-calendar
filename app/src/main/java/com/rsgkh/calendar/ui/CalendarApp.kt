// Copyright (c) 2026 RSG-KH | Apache-2.0 License
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.rsgkh.calendar.ui

import android.os.Build
import android.widget.Toast
import com.rsgkh.calendar.i18n.L
import com.rsgkh.calendar.i18n.CalendarWords

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.browser.customtabs.CustomTabsIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.DrawableRes
import androidx.compose.ui.window.DialogProperties
import com.rsgkh.calendar.BuildConfig
import com.rsgkh.calendar.R
import com.rsgkh.calendar.data.*
import com.rsgkh.calendar.domain.*
import com.rsgkh.calendar.engine.ChineseZodiacCalculator
import com.rsgkh.calendar.engine.GanzhiPillar
import com.rsgkh.calendar.engine.western.WesternZodiacSign
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CardCornerRadius = 24.dp
private val CardShape = RoundedCornerShape(CardCornerRadius)
private val EventRowSidePadding = 14.dp
private val EventHeadingSidePadding = 10.dp
internal val DetailSymbolSlot = 24.dp
internal const val CalendarEngineVersion = "0.6.0"
private val DetailSymbolGap = 6.dp
internal val LocalTodayTimeZone = compositionLocalOf { TodayTimeZone.LOCAL }

internal fun isLocalTimeDifferentFromCambodia(
    instant: Instant = Instant.now(),
    localZone: ZoneId = ZoneId.systemDefault()
): Boolean {
    val localOffset = localZone.rules.getOffset(instant)
    val cambodiaOffset = CAMBODIA_ZONE.rules.getOffset(instant)
    return localOffset != cambodiaOffset
}

internal fun localTimeOffsetLabel(
    instant: Instant = Instant.now(),
    localZone: ZoneId = ZoneId.systemDefault()
): String = TodayTimeZone.LOCAL.offsetLabel(instant, localZone)

internal fun eventTitleWithTime(event: CalendarEvent, k: Boolean): String =
    if (event.time != null) "${event.time} ${event.title(k)}" else event.title(k)

internal fun eventTimeZoneSubtitle(
    event: CalendarEvent,
    todayTimeZone: TodayTimeZone,
    k: Boolean,
    localZone: ZoneId = ZoneId.systemDefault()
): String {
    val time = event.time ?: return ""
    val eventInstant = event.instant ?: event.date.atTime(time).atZone(todayTimeZone.zone(localZone)).toInstant()
    if (!isLocalTimeDifferentFromCambodia(eventInstant, localZone)) return ""
    val zoneText = if (todayTimeZone == TodayTimeZone.CAMBODIA) {
        L.text("ui.cambodia_time_utc_7.6b9f2d", k)
    } else {
        "${L.text("ui.local_time.541b44", k)} (${localTimeOffsetLabel(eventInstant, localZone)})"
    }
    return " · $zoneText"
}

internal fun shortDayExtension(date: LocalDate, k: Boolean): String {
    val month = CalendarWords.month(date.monthValue, k, short = true)
    val day = CalendarWords.number(date.dayOfMonth, k)
    return if (k) "$day $month" else "$month $day"
}

internal fun timeZoneLabel(choice: TodayTimeZone, k: Boolean) = if (choice == TodayTimeZone.LOCAL)
    L.text("ui.local_time.541b44", k) else L.text("ui.cambodia_time_utc_7.6b9f2d", k)
internal fun timeSelectionZoneLabel(choice: TodayTimeZone, k: Boolean) = if (choice == TodayTimeZone.LOCAL)
    "${L.text("ui.local_time.541b44", k)} (${choice.offsetLabel()})" else L.text("ui.cambodia_time_utc_7.6b9f2d", k)
private fun number(n: Int, k: Boolean) = if (k) khmerNumber(n) else n.toString()
private fun searchText(text: String) = text.filterNot { it.isWhitespace() || it == '\u200B' }.lowercase(Locale.ROOT)
private fun monthName(month: YearMonth, k: Boolean, short: Boolean = k) = CalendarWords.month(month.monthValue, k, short = short)
private fun dateLabel(date: LocalDate, k: Boolean) = CalendarWords.date(date, k)
private fun fullEventDateLabel(date: LocalDate, k: Boolean): String = if (k) {
    "${dateLabel(date, true)} ${number(date.year, true)}"
} else {
    "${CalendarWords.weekday(date.dayOfWeek.value, false)}, ${L.text("calendar.gregorian_label", false, "month" to CalendarWords.month(date.monthValue, false), "day" to date.dayOfMonth, "year" to date.year)}"
}
private fun kindLabel(kind: EventKind, k: Boolean) = when (kind) {
    EventKind.HOLIDAY -> L.text("ui.public_holiday.5bd66a", k)
    EventKind.OBSERVANCE -> L.text("ui.observance.5b9a87", k)
    EventKind.HOLY_DAY -> L.text("ui.buddhist_holy_day.829195", k)
    EventKind.CUSTOM -> L.text("ui.custom.917053", k)
}
internal fun eventListKindLabel(kind: EventKind, k: Boolean) = when (kind) {
    EventKind.HOLIDAY -> "${L.text("ui.observance.5b9a87", k)} · ${L.text("ui.holiday.253332", k)}"
    EventKind.OBSERVANCE -> L.text("ui.observance.5b9a87", k)
    EventKind.HOLY_DAY -> L.text("ui.buddhist_holy_day.829195", k)
    EventKind.CUSTOM -> L.text("ui.custom.917053", k)
}
@Composable private fun eventColor(kind: EventKind): Color = when (kind) {
    EventKind.HOLIDAY -> MaterialTheme.colorScheme.tertiary
    EventKind.OBSERVANCE -> MaterialTheme.colorScheme.primary
    EventKind.HOLY_DAY -> MaterialTheme.colorScheme.secondary
    EventKind.CUSTOM -> personalEventColor(MaterialTheme.colorScheme.surface.luminance() < .5f)
}

@DrawableRes
private fun holyDayLotusDrawable(lunar: LunarDate): Int =
    // Day 8 and its shaving day use the bud; phase-end holy days and their eves use the blossom.
    if (lunar.day <= 8) R.drawable.holy_day_lotus else R.drawable.holy_day_lotus_blossom

@DrawableRes
internal fun zodiacDrawable(animalYear: Int, compact: Boolean = false): Int = when (Math.floorMod(animalYear, 12)) {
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

@DrawableRes
internal fun westernZodiacDrawable(sign: ZodiacSign): Int = when (sign) {
    ZodiacSign.ARIES -> R.drawable.western_zodiac_aries
    ZodiacSign.TAURUS -> R.drawable.western_zodiac_taurus
    ZodiacSign.GEMINI -> R.drawable.western_zodiac_gemini
    ZodiacSign.CANCER -> R.drawable.western_zodiac_cancer
    ZodiacSign.LEO -> R.drawable.western_zodiac_leo
    ZodiacSign.VIRGO -> R.drawable.western_zodiac_virgo
    ZodiacSign.LIBRA -> R.drawable.western_zodiac_libra
    ZodiacSign.SCORPIO -> R.drawable.western_zodiac_scorpio
    ZodiacSign.SAGITTARIUS -> R.drawable.western_zodiac_sagittarius
    ZodiacSign.CAPRICORN -> R.drawable.western_zodiac_capricorn
    ZodiacSign.AQUARIUS -> R.drawable.western_zodiac_aquarius
    ZodiacSign.PISCES -> R.drawable.western_zodiac_pisces
}

@Composable
internal fun zodiacAlpha(): Float = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.05f else 0.07f

@Composable
private fun BoxScope.DetailsZodiacBackground(info: KhmerDateDetails, showWesternZodiac: Boolean = true) {
    Image(
        painter = painterResource(zodiacDrawable(info.animalYear, compact = true)),
        contentDescription = null,
        modifier = Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.60f).aspectRatio(1f),
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(LocalArtworkAccent.current),
        alpha = zodiacAlpha(),
    )
    if (showWesternZodiac) {
        Image(
            painter = painterResource(westernZodiacDrawable(info.zodiac)),
            contentDescription = null,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp)
                .fillMaxWidth(0.20f).aspectRatio(1f),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(LocalArtworkAccent.current),
            alpha = zodiacAlpha(),
        )
    }
}

@Composable
fun CalendarApp(settings: AppSettings, today: LocalDate,
    customEvents: List<CustomEvent> = emptyList(), onSaveCustom: (CustomEvent) -> Unit = {}, onDeleteCustom: (String) -> Unit = {},
    notificationAccess: NotificationAccess = NotificationAccess(), onOpenNotificationSettings: () -> Unit = {}, onAllowExact: () -> Unit = {},
    openDateRequest: Pair<LocalDate, Long>? = null,
    openWidgetEventRequest: com.rsgkh.calendar.widgets.WidgetEventRequest? = null,
    customEventsLoaded: Boolean = true,
    customEventsUnavailable: Boolean = false,
    onRetryCustomEvents: () -> Unit = {},
    onSettings: (AppSettings) -> Unit) {
    CalendarTheme(settings) {
        CompositionLocalProvider(LocalTodayTimeZone provides settings.todayTimeZone) {
            var page by rememberSaveable { mutableIntStateOf(0) }
        var selectedText by rememberSaveable { mutableStateOf(today.coerceIn(KhmerCalendar.minDate, KhmerCalendar.maxDate).toString()) }
        val selected = LocalDate.parse(selectedText)
        var monthText by rememberSaveable { mutableStateOf(YearMonth.from(selected).toString()) }
        val month = YearMonth.parse(monthText)
        var eventYear by rememberSaveable { mutableIntStateOf(selected.year) }
        var jump by rememberSaveable { mutableStateOf(false) }
        var detail by remember { mutableStateOf<CalendarEvent?>(null) }
        var dateDetailText by rememberSaveable { mutableStateOf<String?>(null) }
        var editingId by rememberSaveable { mutableStateOf<String?>(null) }
        var creating by rememberSaveable { mutableStateOf(false) }
        var customFocus by rememberSaveable { mutableIntStateOf(0) }
        val displayZone = settings.todayTimeZone.zone()
        val allCustom = remember(customEvents, displayZone, month.year, eventYear, selected.year, dateDetailText) {
            val years = setOf(month.year, eventYear, selected.year, dateDetailText?.let { LocalDate.parse(it).year } ?: selected.year)
            years.flatMap { year -> customEvents.flatMap { it.occurrences(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), displayZone) } }
        }
        val widgetEventReady = openWidgetEventRequest?.eventId?.startsWith("custom:") != true || customEventsLoaded
        LaunchedEffect(openDateRequest, openWidgetEventRequest, widgetEventReady) {
            if (!widgetEventReady) return@LaunchedEffect
            openDateRequest?.first?.let { date ->
                if (date in KhmerCalendar.minDate..KhmerCalendar.maxDate) {
                    page = 0; jump = false; creating = false; editingId = null; detail = null
                    selectedText = date.toString(); monthText = YearMonth.from(date).toString(); dateDetailText = null
                    val request = openWidgetEventRequest?.takeIf {
                        it.date == date && it.nonce == openDateRequest.second
                    }
                    if (request != null) {
                        val event = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            runCatching {
                                com.rsgkh.calendar.widgets.WidgetNavigation.resolve(request, customEvents, displayZone)
                            }.getOrNull()
                        }?.takeIf { settings.showObservances || it.kind != EventKind.OBSERVANCE }
                        // An event tap opens only Event details. If the event was removed
                        // since the widget refreshed, show its day as a useful fallback.
                        if (event != null) detail = event else dateDetailText = date.toString()
                    } else {
                        dateDetailText = date.toString()
                    }
                }
            }
        }
        val k = settings.khmer
        val customEventsSnackbarHost = remember { SnackbarHostState() }
        val retryCustomEvents by rememberUpdatedState(onRetryCustomEvents)
        var customEventsRetryRevision by remember { mutableIntStateOf(0) }
        LaunchedEffect(customEventsUnavailable, k, customEventsRetryRevision) {
            customEventsSnackbarHost.currentSnackbarData?.dismiss()
            if (customEventsUnavailable) {
                val result = customEventsSnackbarHost.showSnackbar(
                    message = L.text("personal_events.unavailable", k),
                    actionLabel = L.text("ui.retry", k),
                    duration = SnackbarDuration.Indefinite,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    retryCustomEvents()
                    customEventsRetryRevision++
                }
            }
        }
        BackHandler(enabled = jump || creating || editingId != null) { jump = false; creating = false; editingId = null }
        fun navigate(target: YearMonth) {
            if (target.year in 1800..2200) {
                monthText = target.toString()
                selectedText = target.atDay(1).toString()
            }
        }
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val isTablet = configuration.smallestScreenWidthDp >= 600
        val navigationScale = when (settings.fontScale) {
            FontScale.PERCENT_130 -> 1.10f
            FontScale.PERCENT_140 -> 1.15f
            FontScale.PERCENT_150 -> 1.20f
            else -> 1f
        }
        var eventsSearchFabVisible by remember { mutableStateOf(false) }
        val eventsFabVisible = page == 1 && !creating && editingId == null
        val snackbarBottomPadding = when {
            !eventsFabVisible -> 0.dp
            eventsSearchFabVisible -> 144.dp
            else -> 80.dp
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    customEventsSnackbarHost,
                    modifier = if (snackbarBottomPadding > 0.dp) Modifier.padding(bottom = snackbarBottomPadding) else Modifier,
                )
            },
            // Keep system-bar spacing without reserving a strip for the camera cutout.
            contentWindowInsets = WindowInsets.systemBars,
            bottomBar = {
                if (!isLandscape) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() / 2
                        NavigationBar(modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = navBottom)
                            .height(64.dp * navigationScale)
                            .testTag("bottom-navigation"),
                            windowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                            listOf(L.text("ui.calendar.ee8bd9", k), L.text("ui.events.11d867", k), L.text("ui.settings.0e0a4f", k)).forEachIndexed { index, title ->
                                NavigationBarItem(selected = page == index, onClick = {
                                    jump = false; creating = false; editingId = null
                                    if (index == 1 && page != 1) customFocus = 0
                                    page = index
                                },
                                    icon = { AppIcon(index) }, label = { Text(title, modifier = Modifier.offset(y = (-2).dp), fontSize = 12.readableSp) },
                                    colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }
            },
        ) { padding ->
            val layoutDirection = LocalLayoutDirection.current
            val contentPadding = if (isLandscape) {
                PaddingValues(
                    start = padding.calculateStartPadding(layoutDirection),
                    top = padding.calculateTopPadding() * 0.68f,
                    end = padding.calculateEndPadding(layoutDirection),
                    bottom = padding.calculateBottomPadding()
                )
            } else padding
            Row(Modifier.fillMaxSize().padding(contentPadding)) {
                if (isLandscape) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                            .then(if (navigationScale > 1f) Modifier.width(80.dp * navigationScale) else Modifier)
                            .testTag("navigation-rail"),
                        containerColor = MaterialTheme.colorScheme.background,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        if (isTablet) {
                            Spacer(Modifier.height(8.dp))
                        }
                        listOf(L.text("ui.calendar.ee8bd9", k), L.text("ui.events.11d867", k), L.text("ui.settings.0e0a4f", k)).forEachIndexed { index, title ->
                            NavigationRailItem(
                                modifier = if (!isTablet) Modifier.weight(1f) else Modifier.padding(vertical = 12.dp),
                                selected = page == index,
                                onClick = {
                                    jump = false; creating = false; editingId = null
                                    if (index == 1 && page != 1) customFocus = 0
                                    page = index
                                },
                                icon = { AppIcon(index) },
                                label = { Text(title, fontSize = 11.readableSp) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                if (editingId != null && !customEventsLoaded) {
                    Text(L.text(if (customEventsUnavailable) "personal_events.unavailable" else "personal_events.loading", k), Modifier.padding(20.dp))
                } else if (creating || editingId != null) {
                    val notificationsActive = settings.notificationsEnabled && notificationAccess.canPost
                    val notificationPrompt = when {
                        !notificationsActive -> EventNotificationPrompt(L.text("event.turn_on_notifications", k)) {
                            if (!notificationAccess.canPost) onOpenNotificationSettings()
                            else onSettings(settings.copy(notificationsEnabled = true))
                        }
                        !notificationAccess.exact -> EventNotificationPrompt(L.text("event.allow_reminder", k)) {
                            onAllowExact()
                        }
                        !settings.pushCustomEvents -> EventNotificationPrompt(L.text("event.turn_on_personal_notifications", k)) {
                            onSettings(settings.copy(pushCustomEvents = true))
                        }
                        else -> null
                    }
                    CustomEventEditor(customEvents.firstOrNull { it.id == editingId }, selected, k, settings.todayTimeZone,
                        notificationPrompt = notificationPrompt,
                        onCancel = { creating = false; editingId = null },
                        onSave = { event ->
                            onSaveCustom(event); creating = false; editingId = null; detail = null; dateDetailText = null
                            eventYear = event.asCalendarEvent(displayZone).date.year.coerceIn(1800, 2200)
                            if (page == 1) {
                                customFocus++
                            }
                        })
                } else when (page) {
                    0 -> CalendarScreen(settings, today, month, selected, allCustom,
                        onSelect = { date ->
                            val dateStr = date.toString()
                            if (selectedText == dateStr) {
                                dateDetailText = dateStr
                            } else {
                                selectedText = dateStr
                                if (!isLandscape || !isTablet) dateDetailText = dateStr
                            }
                        }, onPrevious = { navigate(month.minusMonths(1)) },
                        onNext = { navigate(month.plusMonths(1)) }, onJump = { jump = true },
                        onToday = {
                            val date = today.coerceIn(KhmerCalendar.minDate, KhmerCalendar.maxDate)
                            selectedText = date.toString(); monthText = YearMonth.from(date).toString()
                        }, onEvent = { detail = it },
                        onOpenDateDetails = {
                            selectedText = it.toString()
                            dateDetailText = it.toString()
                        })
                    1 -> EventsScreen(settings, today, eventYear, allCustom, customFocus, { eventYear = it }, { detail = it }, {
                        selectedText = it.toString()
                        dateDetailText = it.toString()
                    }, { creating = true }) { eventsSearchFabVisible = it }
                    else -> SettingsScreen(settings, onSettings, notificationAccess, onOpenNotificationSettings, onAllowExact)
                }
            }
        }
    }
        if (jump) MonthPicker(month, today.year, k, { jump = false }) { navigate(it); jump = false }
        dateDetailText?.let { dateString ->
            val date = LocalDate.parse(dateString)
            DateDetailsDialog(
                date = date,
                today = today,
                k = k,
                custom = allCustom,
                showHolyDays = settings.showHolyDaysInEvents,
                showObservances = settings.showObservances,
                showHolyDaysInCalendar = settings.showHolyDaysInCalendar,
                showCopyButtons = settings.showCopyButtons,
                showWesternZodiac = settings.enableAstrologyAndZodiac && settings.showWesternZodiac,
                useEmojiForWesternZodiac = settings.useEmojiForWesternZodiac,
                showGanzhi = settings.enableAstrologyAndZodiac && settings.showGanzhi,
                useEmojiForGanzhiAnimals = settings.useEmojiForGanzhiAnimals,
                todayTimeZone = settings.todayTimeZone,
                defaultTimeMinutes = settings.astrologyMinutes,
                defaultPlace = settings.risingPlace,
                onEvent = { detail = it },
                onAddEvent = {
                    selectedText = date.toString()
                    dateDetailText = null
                    creating = true
                },
                onDismiss = { dateDetailText = null }
            )
        }
        detail?.let { original ->
            val event = if (original.kind == EventKind.CUSTOM) allCustom.firstOrNull { it.id == original.id } ?: original else original
            EventDialog(event, k, timeZoneLabel(settings.todayTimeZone, k), settings.showCopyButtons, settings.enableAstrologyAndZodiac && settings.showWesternZodiac, todayTimeZone = settings.todayTimeZone, onEdit = {
                editingId = event.customSeriesId ?: event.id.removePrefix("custom:"); detail = null; dateDetailText = null
            }, onDelete = {
                onDeleteCustom(event.customSeriesId ?: event.id.removePrefix("custom:")); detail = null
            }) { detail = null }
        }
        }
    }
}

@Composable
private fun CalendarHeaderBackground(
    modifier: Modifier = Modifier,
    fadeHorizontalEdges: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val headerBitmap = rememberCalendarBitmap(
        if (dark) R.drawable.calendar_header_dark else R.drawable.calendar_header_light
    )
    val imageAlpha = if (dark) 0.18f else 0.26f
    val tintColor = lerp(Color.White, LocalArtworkAccent.current, if (dark) 0.55f else 0.38f)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val upwardShift = if (isLandscape) 0.dp else minOf(12.dp, statusBarTop * 0.3f)
    BoxWithConstraints(modifier.fillMaxWidth().testTag("calendar-header-background").offset(y = -upwardShift)) {
        val bannerHeight = (maxWidth / 4.0f).coerceIn(84.dp, 118.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(bannerHeight)
        ) {
            Image(
                bitmap = headerBitmap,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, 0.22f),
                colorFilter = ColorFilter.tint(tintColor, BlendMode.Modulate),
                alpha = imageAlpha,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to colors.background,
                            0.10f to colors.background.copy(alpha = 0.50f),
                            0.24f to Color.Transparent,
                            0.66f to Color.Transparent,
                            1.0f to colors.background,
                        )
                    )
            )
            if (fadeHorizontalEdges) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to colors.background,
                                0.06f to Color.Transparent,
                                0.94f to Color.Transparent,
                                1.0f to colors.background,
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun CalendarHeader(
    month: YearMonth, selected: LocalDate, today: LocalDate, k: Boolean,
    onJump: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit
) {
    val config = LocalConfiguration.current
    val isPhonePortrait = config.orientation == Configuration.ORIENTATION_PORTRAIT && config.smallestScreenWidthDp < 600
    val yearLabel = number(month.year, k)
    val buddhistYearLabel = "${L.text("ui.be.623a78", k)} ${number(KhmerCalendar.fromGregorian(selected).buddhistYear, k)}"
    val measurer = rememberTextMeasurer()
    val yearWidth = measurer.measure(yearLabel, LocalTextStyle.current.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold), maxLines = 1).size.width
    val buddhistYearWidth = measurer.measure(buddhistYearLabel, LocalTextStyle.current.copy(fontSize = 12.readableSp), maxLines = 1).size.width
    val sideWidth = (with(LocalDensity.current) { maxOf(yearWidth, buddhistYearWidth).toDp() } + 15.dp).coerceAtLeast(74.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .testTag("calendar-header")
            .then(if (isPhonePortrait) Modifier.padding(horizontal = 4.dp) else Modifier)
            .padding(bottom = 2.dp)
    ) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val narrowHeader = maxWidth < 400.dp * fontScale
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .width(sideWidth)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onJump)
                .padding(start = 10.dp, top = 4.dp, end = 5.dp, bottom = 4.dp)
                .semantics { contentDescription = L.text("ui.choose_month_and_year.252299", k) }
        ) {
            Text(yearLabel, fontSize = 23.sp, lineHeight = if (k) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                buddhistYearLabel,
                modifier = Modifier.offset(y = if (k) (-5).dp else (-3).dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.readableSp, lineHeight = 13.sp, maxLines = 1
            )
        }
        Row(
            Modifier.align(Alignment.Center).widthIn(max = (maxWidth - sideWidth * 2).coerceAtLeast(0.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArrowButton(false, month > YearMonth.of(1800, 1), L.text("ui.previous_month.c03e1f", k)) { onPrevious() }
            Text(
                monthName(month, k, short = k || narrowHeader),
                Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onJump)
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                textAlign = TextAlign.Center, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            ArrowButton(true, month < YearMonth.of(2200, 12), L.text("ui.next_month.d2d40f", k)) { onNext() }
        }
        val isTodaySelected = (selected == today)
        TextButton(
            onClick = onToday,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(74.dp),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = if (isTodaySelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(L.text("ui.today.d71ac6", k), fontSize = 13.readableSp)
        }
    }
}

@Composable
private fun CalendarMonthBody(settings: AppSettings, hasCustom: Boolean, grid: @Composable () -> Unit) {
    val k = settings.khmer
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(Modifier.padding(start = CalendarHorizontalInset, end = CalendarHorizontalInset, top = if (isLandscape) 8.dp else 16.dp, bottom = if (isLandscape) 6.dp else 10.dp)) {
        grid()
        HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = if (isLandscape) 3.dp else 5.dp), color = MaterialTheme.colorScheme.outlineVariant)
        val spacing = if (hasCustom && settings.showHolyDaysInCalendar) (if (isLandscape) 6.dp else 8.dp) else (if (isLandscape) 10.dp else 14.dp)
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = if (isLandscape) 2.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Legend(EventKind.HOLIDAY, L.text("ui.holiday.253332", k), eventColor(EventKind.HOLIDAY))
            if (settings.showHolyDaysInCalendar) {
                Legend(EventKind.HOLY_DAY, L.text("ui.holy_day.28786d", k), eventColor(EventKind.HOLY_DAY))
            }
            if (settings.showObservances) {
                Legend(EventKind.OBSERVANCE, L.text("ui.observance.5b9a87", k), eventColor(EventKind.OBSERVANCE))
            }
            if (hasCustom) {
                Legend(EventKind.CUSTOM, L.text("ui.custom.917053", k), eventColor(EventKind.CUSTOM))
            }
        }
    }
}

/**
 * Kept above the portrait list so reactivating the month card can reuse these values.
 */
private class MonthCardAssets(
    val zodiac: ImageBitmap,
    val aprilOldZodiac: ImageBitmap?,
    val lotusBud: ImageBitmap?,
    val lotusBlossom: ImageBitmap?,
    val lunarDates: List<LunarDate>,
    val measurer: TextMeasurer,
) {
    fun lotus(lunar: LunarDate): ImageBitmap? =
        if (holyDayLotusDrawable(lunar) == R.drawable.holy_day_lotus) lotusBud else lotusBlossom
}

@Composable
private fun rememberCalendarBitmap(@DrawableRes id: Int): ImageBitmap {
    val resources = LocalResources.current
    return remember(resources, id) { ImageBitmap.imageResource(resources, id) }
}

@Composable
private fun rememberMonthCardAssets(month: YearMonth, showHolyDays: Boolean): MonthCardAssets {
    val april = month.monthValue == 4
    // April shows the new animal full size and the departing one compact.
    val animalYear = remember(month) {
        if (april) Math.floorMod(month.year - 4, 12) else KhmerDateDetails.fromGregorian(month.atDay(15)).animalYear
    }
    val zodiac = rememberCalendarBitmap(zodiacDrawable(animalYear))
    val aprilOldZodiac = if (april) rememberCalendarBitmap(zodiacDrawable(animalYear - 1, compact = true)) else null
    val lotusBud = if (showHolyDays) rememberCalendarBitmap(R.drawable.holy_day_lotus) else null
    val lotusBlossom = if (showHolyDays) rememberCalendarBitmap(R.drawable.holy_day_lotus_blossom) else null
    val lunarDates = remember(month) { (1..month.lengthOfMonth()).map { KhmerCalendar.fromGregorian(month.atDay(it)) } }
    // Room for every weekday-fitting attempt (up to 35 layouts) and every lunar label (31).
    val measurer = rememberTextMeasurer(cacheSize = 72)
    return remember(zodiac, aprilOldZodiac, lotusBud, lotusBlossom, lunarDates, measurer) {
        MonthCardAssets(zodiac, aprilOldZodiac, lotusBud, lotusBlossom, lunarDates, measurer)
    }
}

@Composable
private fun CalendarMonthCard(
    month: YearMonth, selected: LocalDate, today: LocalDate, gridEvents: List<CalendarEvent>,
    settings: AppSettings, assets: MonthCardAssets, gridWidth: Dp, onSelect: (LocalDate) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Surface(modifier = Modifier.padding(bottom = if (isLandscape) 4.dp else 10.dp), shape = CardShape, color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxWidth().testTag("calendar-month-card")) {
            val aprilOldZodiac = assets.aprilOldZodiac
            if (aprilOldZodiac != null) {
                val alpha = zodiacAlpha()
                Box(Modifier.matchParentSize()) {
                    Image(
                        bitmap = aprilOldZodiac,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 10.dp)
                            .fillMaxWidth(3f / 7f)
                            .aspectRatio(1f),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(LocalArtworkAccent.current),
                        alpha = alpha,
                    )
                    Image(
                        bitmap = assets.zodiac,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 10.dp)
                            .fillMaxWidth(4f / 7f)
                            .aspectRatio(1f),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(LocalArtworkAccent.current),
                        alpha = alpha,
                    )
                }
            } else {
                Image(
                    bitmap = assets.zodiac,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().padding(16.dp),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(LocalArtworkAccent.current),
                    alpha = zodiacAlpha(),
                )
            }
            CalendarMonthBody(settings, gridEvents.any { it.kind == EventKind.CUSTOM }) {
                MonthGrid(month, selected, today, gridEvents, settings, assets, gridWidth, onSelect, onPrevious, onNext)
            }
        }
    }
}

@Composable
private fun CalendarScreen(
    settings: AppSettings, today: LocalDate, month: YearMonth, selected: LocalDate, custom: List<CalendarEvent>,
    onSelect: (LocalDate) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onJump: () -> Unit, onToday: () -> Unit, onEvent: (CalendarEvent) -> Unit,
    onOpenDateDetails: (LocalDate) -> Unit = {},
) {
    val k = settings.khmer
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isTablet = configuration.smallestScreenWidthDp >= 600
    val calendarListState = rememberLazyListState()
    val calendarPaneScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val returnToToday: () -> Unit = {
        onToday()
        scope.launch { calendarListState.animateScrollToItem(0) }
        if (isLandscape) scope.launch { calendarPaneScroll.animateScrollTo(0) }
    }
    val allMonthEvents = remember(month, custom) {
        (EventRepository.forMonth(month) + custom.filter { YearMonth.from(it.date) == month })
            .sortedWith(calendarEventOrder)
    }
    val gridEvents = remember(allMonthEvents, settings.showHolyDaysInCalendar, settings.showObservances) {
        allMonthEvents.filter {
            (settings.showHolyDaysInCalendar || it.kind != EventKind.HOLY_DAY) &&
                (settings.showObservances || it.kind != EventKind.OBSERVANCE)
        }
    }
    val listEvents = remember(allMonthEvents, settings.showHolyDaysInEvents, settings.showObservances) {
        allMonthEvents.filter {
            (settings.showHolyDaysInEvents || it.kind != EventKind.HOLY_DAY) &&
                (settings.showObservances || it.kind != EventKind.OBSERVANCE)
        }
    }
    val monthCardAssets = rememberMonthCardAssets(month, settings.showHolyDaysInCalendar)
    CalendarContentLayout(isLandscape, isTablet, referenceCard = {
        // Personal events can add a visible legend item, but must not change column widths.
        CalendarMonthBody(settings, hasCustom = false) {
            Column {
                CalendarWeekdayHeader(settings, includeTestTags = false)
                Spacer(Modifier.height(calendarReferenceGridHeight()))
            }
        }
    }) { calendarWidth, contentWidth, gridWidth ->
        if (isLandscape) {
            Row(Modifier.width(contentWidth).fillMaxHeight().padding(horizontal = if (isTablet) CalendarSideMargin else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(CalendarColumnGap)) {
                Box(Modifier.width(calendarWidth).fillMaxHeight().verticalScroll(calendarPaneScroll).testTag("calendar-pane-scroll")) {
                    if (settings.headerBackground) {
                        CalendarHeaderBackground(fadeHorizontalEdges = true)
                    }
                    Column(Modifier.fillMaxWidth()) {
                        CalendarHeader(month, selected, today, k, onJump, onPrevious, onNext, returnToToday)
                        CalendarMonthCard(month, selected, today, gridEvents, settings, monthCardAssets, gridWidth, onSelect, onPrevious, onNext)
                        if (isTablet) {
                        val selectedEvents = remember(selected, listEvents) { listEvents.filter { it.date == selected } }
                        val selectedInfo = remember(selected) { KhmerDateDetails.fromGregorian(selected) }
                        Spacer(Modifier.height(4.dp))
                        Surface(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                            Row(
                                modifier = Modifier
                                    .clickable { onOpenDateDetails(selected) }
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    if (k) selectedInfo.fullKhmerDate() else selectedInfo.fullEnglishDate(),
                                    modifier = Modifier.weight(1f),
                                    fontSize = 13.readableSp,
                                    lineHeight = 20.readableSp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    Text(
                                        selectedInfo.gregorianLabel,
                                        fontSize = 13.readableSp,
                                        lineHeight = 20.readableSp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End
                                    )
                                    if (settings.enableAstrologyAndZodiac && settings.showWesternZodiac) {
                                        Text(
                                            selectedInfo.zodiac.label,
                                            fontSize = 12.readableSp,
                                            lineHeight = 20.readableSp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                    if (settings.enableAstrologyAndZodiac && settings.showGanzhi) {
                                        selectedInfo.ganzhiEmojiSummary()?.let { summary ->
                                            Text(
                                                summary,
                                                modifier = Modifier.testTag("date-summary-ganzhi"),
                                                fontSize = 11.readableSp,
                                                lineHeight = 20.readableSp,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.End
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (selectedEvents.isNotEmpty()) {
                            Text(L.text("ui.events_on_the_day.a174fc", k), Modifier.padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                                fontSize = 12.readableSp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            EventDayGroup(selectedEvents, settings, selected == today, true, true, onEvent, onOpenDateDetails)
                        }
                    }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("calendar-scroll"), state = calendarListState, contentPadding = PaddingValues(top = 4.dp, end = if (isTablet) 0.dp else 12.dp, bottom = 6.dp)) {
                    if (listEvents.isNotEmpty()) {
                        item(key = "month-heading", contentType = "month-heading") {
                            Text(L.text("ui.all_events_in_month.ab923a", k, "month" to monthName(month, k), "count" to number(listEvents.size, k)), Modifier.padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                                fontSize = 12.readableSp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val days = listEvents.groupBy { it.date }.values.toList()
                        val todayInDays = days.any { it.first().date == today }
                        val isTodayMonth = YearMonth.from(today) == month
                        itemsIndexed(days, key = { _, events -> events.first().date }, contentType = { _, _ -> "event-day" }) { index, events ->
                            val nextDate = days.getOrNull(index + 1)?.first()?.date
                            EventDayGroup(events, settings, events.first().date == today, index == 0, index == days.lastIndex, onEvent, onOpenDateDetails,
                                highlightBottomDivider = shouldHighlightBottomDivider(events.first().date, nextDate, today, todayInDays, isTodayMonth),
                                showDividerNode = shouldShowDividerNode(events.first().date, nextDate, today, todayInDays, isTodayMonth))
                        }
                    }
                }
            }
        } else {
            Box(Modifier.width(contentWidth).fillMaxHeight()) {
                if (settings.headerBackground) {
                    CalendarHeaderBackground(fadeHorizontalEdges = isTablet)
                }
                Column(Modifier.fillMaxSize()) {
                    CalendarHeader(month, selected, today, k, onJump, onPrevious, onNext, returnToToday)
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("calendar-scroll"), state = calendarListState, contentPadding = PaddingValues(start = CalendarHorizontalInset, end = CalendarHorizontalInset, bottom = 24.dp)) {
                        // A separate content type keeps the card's slot from being reused for event days.
                        item(key = "month-card", contentType = "month-card") {
                            CalendarMonthCard(month, selected, today, gridEvents, settings, monthCardAssets, gridWidth, onSelect, onPrevious, onNext)
                        }
                        val days = listEvents.groupBy { it.date }.values.toList()
                        val todayInDays = days.any { it.first().date == today }
                        val isTodayMonth = YearMonth.from(today) == month
                        itemsIndexed(days, key = { _, events -> events.first().date }, contentType = { _, _ -> "event-day" }) { index, events ->
                            val nextDate = days.getOrNull(index + 1)?.first()?.date
                            EventDayGroup(events, settings, events.first().date == today, index == 0, index == days.lastIndex, onEvent, onOpenDateDetails,
                                highlightBottomDivider = shouldHighlightBottomDivider(events.first().date, nextDate, today, todayInDays, isTodayMonth),
                                showDividerNode = shouldShowDividerNode(events.first().date, nextDate, today, todayInDays, isTodayMonth))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, selected: LocalDate, today: LocalDate, events: List<CalendarEvent>, settings: AppSettings, assets: MonthCardAssets, gridWidth: Dp, onSelect: (LocalDate) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    val k = settings.khmer
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isTablet = config.smallestScreenWidthDp >= 600
    val isPhoneLandscape = isLandscape && !isTablet
    val cellHeight = calendarCellHeight()
    val firstOffset = calendarFirstDayOffset(month, settings.mondayFirst)
    val byDate = remember(events) { events.groupBy { it.date } }
    val lunarDates = assets.lunarDates
    val gridModifier = Modifier.testTag("month-grid").pointerInput(month) {
        var drag = 0f
        detectHorizontalDragGestures(onDragStart = { drag = 0f }, onHorizontalDrag = { change, amount -> change.consume(); drag += amount }, onDragEnd = {
            if (abs(drag) > 80.dp.toPx()) { if (drag < 0) onNext() else onPrevious() }
        })
    }
    val density = LocalDensity.current
    val cellAvailableWidth = gridWidth / 7 - CalendarCellPadding * 2
    val cellAvailableWidthPx = with(density) { cellAvailableWidth.toPx() }
    val baseMarkSize = when {
        isTablet && isLandscape -> 8.25.dp
        isTablet -> 10.0.dp
        isLandscape -> 7.0.dp
        else -> 8.0.dp
    }
    val markSpacing = when {
        isTablet -> 2.5.dp
        cellAvailableWidth < 42.dp -> 1.5.dp
        else -> 2.0.dp
    }
    val markScale = 1f + (density.fontScale.coerceAtLeast(1f) - 1f) * 0.4f
    val cornerSafeInset = if (isPhoneLandscape) 3.25.dp else 4.0.dp
    val maxGridMarkSize = ((cellAvailableWidth - cornerSafeInset * 2 - markSpacing * 2) / 3).coerceAtLeast(0.dp)
    val markSize = minOf(baseMarkSize * markScale, maxGridMarkSize)
    val markRowHeight = markSize + 0.5.dp
    val lunarMeasurer = assets.measurer
    val lunarFontSize = (if (isPhoneLandscape) 7 else 9).readableSp
    val lunarLineHeight = (if (isPhoneLandscape) 9 else 10).readableSp
    val lunarTextStyle = LocalTextStyle.current.copy(fontSize = lunarFontSize, lineHeight = lunarLineHeight)
    val safetyPaddingPx = with(density) { 1.dp.toPx() }
    val useCompactLunar = remember(lunarDates, month, today, k, settings.showLunar, cellAvailableWidthPx, lunarTextStyle, density, lunarMeasurer) {
        settings.showLunar && k && lunarDates.withIndex().any { (index, lunar) ->
            lunarMeasurer.measure(
                lunar.shortLabel(true),
                lunarTextStyle.copy(fontWeight = if (month.atDay(index + 1) == today) FontWeight.Bold else lunarTextStyle.fontWeight),
                softWrap = false, maxLines = 1
            ).size.width > cellAvailableWidthPx - safetyPaddingPx
        }
    }
    Column(gridModifier) {
        CalendarWeekdayHeader(settings, availableWidth = gridWidth, measurer = assets.measurer)
        repeat(calendarWeekCount(month, settings.mondayFirst)) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = week * 7 + column - firstOffset + 1
                    if (day !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f)) else {
                        val date = month.atDay(day)
                        val lunar = lunarDates[day - 1]
                        val entries = byDate[date].orEmpty()
                        val active = date == selected
                        val isToday = date == today
                        val holiday = entries.any { it.kind == EventKind.HOLIDAY }
                        val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY
                        val isHoliday = holiday || (settings.highlightSunday && isSunday)
                        val colors = MaterialTheme.colorScheme
                        Box(
                            Modifier.weight(1f).padding(CalendarCellPadding).clip(RoundedCornerShape(if (isPhoneLandscape) 8.dp else 11.dp))
                                .background(if (isToday) colors.primary.copy(alpha = 0.15f) else Color.Transparent)
                                .then(if (active) Modifier.border(1.dp, colors.primary, RoundedCornerShape(if (isPhoneLandscape) 8.dp else 11.dp)) else Modifier)
                                .clickable { onSelect(date) }
                                .testTag("calendar-cell-$date")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = if (k) {
                                        "${dateLabel(date, true)} ${lunar.fullLabel(true)}. ${entries.joinToString(" ") { it.title(true) }}"
                                    } else {
                                        "${dateLabel(date, false)}, ${lunar.fullLabel(false)}. ${entries.joinToString { it.title(false) }}"
                                    }
                                    this.selected = active
                                }
                                .height(cellHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            val lotus = if (settings.showHolyDaysInCalendar && lunar.isHolyDay) assets.lotus(lunar) else null
                            if (lotus != null) {
                                Image(lotus, contentDescription = null,
                                    modifier = Modifier.matchParentSize().padding(1.dp).scale(if (isPhoneLandscape) 0.90f else 1.0f), contentScale = ContentScale.Fit, alpha = 0.30f)
                            }
                            Column(Modifier.fillMaxWidth().offset(y = if (isPhoneLandscape) (-0.5).dp else (-1.0).dp).padding(vertical = if (isLandscape) 0.dp else 0.5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                Text(number(day, k), color = if (isHoliday) colors.tertiary else colors.onSurface,
                                    fontSize = (if (isPhoneLandscape) 13 else 16).readableSp, lineHeight = (if (isPhoneLandscape) 15 else 17).sp, maxLines = 1,
                                    fontWeight = when {
                                        isToday -> FontWeight.ExtraBold
                                        isHoliday -> FontWeight.SemiBold
                                        else -> FontWeight.Medium
                                    })
                                if (settings.showLunar) {
                                    Text(
                                        if (useCompactLunar) lunar.compactLabel(k) else lunar.shortLabel(k),
                                        modifier = Modifier.offset(y = if (isPhoneLandscape) (-1.5).dp else (-1).dp),
                                        color = colors.onSurfaceVariant,
                                        fontSize = lunarFontSize,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        lineHeight = lunarLineHeight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val markKinds = entries.map { it.kind }.distinct().take(4)
                                val cellMarkSpacing = if (markKinds.size == 4 && cellAvailableWidth < 46.dp) 1.0.dp else markSpacing
                                val cellMarkSize = if (markKinds.size <= 3) {
                                    markSize
                                } else {
                                    minOf(markSize, ((cellAvailableWidth - cornerSafeInset * 2 - cellMarkSpacing * 3) / 4).coerceAtLeast(0.dp))
                                }
                                Row(Modifier.height(markRowHeight), horizontalArrangement = Arrangement.spacedBy(cellMarkSpacing), verticalAlignment = Alignment.CenterVertically) {
                                    markKinds.forEach {
                                        EventMark(it, eventColor(it), sizeDp = cellMarkSize, modifier = Modifier.testTag("calendar-mark-$date-${it.name.lowercase()}"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun matchesEventFilter(kind: EventKind, filter: Int): Boolean = when (filter) {
    0 -> true
    1 -> kind == EventKind.HOLIDAY
    2 -> kind == EventKind.OBSERVANCE || kind == EventKind.HOLIDAY
    3 -> kind == EventKind.HOLY_DAY
    4 -> kind == EventKind.CUSTOM
    else -> false
}

@Composable
private fun EventsScreen(settings: AppSettings, today: LocalDate, year: Int, custom: List<CalendarEvent>, customFocus: Int, onYear: (Int) -> Unit, onEvent: (CalendarEvent) -> Unit, onOpenDateDetails: (LocalDate) -> Unit, onAdd: () -> Unit, onSearchFabVisible: (Boolean) -> Unit = {}) {
    val k = settings.khmer
    var query by rememberSaveable(customFocus) { mutableStateOf("") }
    var filter by rememberSaveable(customFocus) { mutableIntStateOf(if (customFocus > 0) 4 else 0) }
    var showYearPicker by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showYearPicker) { showYearPicker = false }
    val filterScroll = rememberScrollState()
    val eventsListState = rememberLazyListState()
    val searchFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val searchScrolledPast by remember { derivedStateOf { eventsListState.firstVisibleItemIndex >= 2 } }
    LaunchedEffect(searchScrolledPast) { onSearchFabVisible(searchScrolledPast) }
    DisposableEffect(Unit) { onDispose { onSearchFabVisible(false) } }
    LaunchedEffect(filter) { if (filter == 4) filterScroll.scrollTo(0) }
    LaunchedEffect(settings.showHolyDaysInEvents) { if (!settings.showHolyDaysInEvents && filter == 3) filter = 0 }
    LaunchedEffect(settings.showObservances) { if (!settings.showObservances && filter == 2) filter = 0 }
    val builtInEvents = remember(year) { EventRepository.forYear(year) }
    val normalizedQuery = remember(query) { searchText(query) }
    val matchingEvents = remember(year, normalizedQuery, settings.showHolyDaysInEvents, settings.showObservances, custom) {
        (builtInEvents + custom.filter { it.date.year == year }).filter { event ->
            (settings.showHolyDaysInEvents || event.kind != EventKind.HOLY_DAY) &&
                (settings.showObservances || event.kind != EventKind.OBSERVANCE) &&
                (normalizedQuery.isEmpty() || searchText("${event.titleEn} ${event.titleKm} ${event.date} ${event.notes}").contains(normalizedQuery))
        }.sortedWith(calendarEventOrder)
    }
    val filterCounts = remember(matchingEvents) {
        (0..4).associateWith { id -> matchingEvents.count { matchesEventFilter(it.kind, id) } }
    }
    val events = remember(matchingEvents, filter) { matchingEvents.filter { matchesEventFilter(it.kind, filter) } }
    val dateColumnWidth = eventDateColumnWidth()
    val dateColumnWidthPx = with(LocalDensity.current) { dateColumnWidth.roundToPx() }
    val monthTitleStyle = LocalTextStyle.current.copy(fontSize = 18.readableSp, fontWeight = FontWeight.SemiBold)
    val monthTitleMeasurer = rememberTextMeasurer()
    if (showYearPicker) {
        EventYearPicker(year, today.year, k, onDismiss = { showYearPicker = false }) {
            onYear(it)
            showYearPicker = false
        }
    }
    Box(
        Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .testTag("events-content")
            .pointerInput(year) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                    onDragEnd = {
                        if (abs(drag) > 80.dp.toPx()) {
                            if (drag < 0) {
                                if (year < 2200) onYear(year + 1)
                            } else {
                                if (year > 1800) onYear(year - 1)
                            }
                        }
                    },
                    onDragCancel = { drag = 0f }
                )
            }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().testTag("events-header").padding(10.dp, 2.dp, 10.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(L.text("ui.events.11d867", k), Modifier.padding(start = 10.dp).weight(1f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                ArrowButton(false, year > 1800, L.text("ui.previous_year.a0618a", k)) { onYear(year - 1) }
                Text(number(year, k), Modifier.widthIn(min = 64.dp).testTag("event-year").clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { showYearPicker = true }.padding(vertical = 8.dp)
                    .semantics { contentDescription = L.text("ui.choose_year.0853a0", k) },
                    textAlign = TextAlign.Center, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                ArrowButton(true, year < 2200, L.text("ui.next_year.1f632d", k)) { onYear(year + 1) }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("events-scroll"), state = eventsListState, contentPadding = PaddingValues(10.dp, 0.dp, 10.dp, 112.dp)) {
                item {
                    MaterialTheme(typography = MaterialTheme.typography.copy(bodyLarge = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.readableSp, lineHeight = 16.readableSp))) {
                        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().testTag("event-search").focusRequester(searchFocus).padding(bottom = 4.dp), singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.readableSp, lineHeight = 16.readableSp),
                            label = { Text(L.text("ui.search_events.08c608", k)) }, shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text(L.text("ui.clear.7d76fd", k)) } })
                    }
                }
                item {
                    Row(Modifier.padding(bottom = 4.dp).testTag("event-filters").horizontalScroll(filterScroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val filters = listOf(0 to L.text("ui.all.c10205", k), 4 to L.text("ui.custom.917053", k), 1 to L.text("ui.holidays.8a894c", k), 2 to L.text("ui.observances.e4454c", k), 3 to L.text("ui.holy_days.9569a6", k))
                        filters.forEach { (id, text) ->
                            if ((settings.showHolyDaysInEvents || id != 3) && (settings.showObservances || id != 2)) SelectionChip(
                                selected = filter == id,
                                onClick = { filter = id },
                                modifier = Modifier.testTag("event-filter-$id"),
                                label = { Text("$text (${number(filterCounts.getValue(id), k)})") },
                            )
                        }
                    }
                }
                if (events.isEmpty()) item { EmptyEvents(k) }
                events.groupBy { it.date.month }.values.forEachIndexed { index, monthEvents ->
                    item(key = "month:${monthEvents.first().date.monthValue}") {
                        val monthTitle = monthName(YearMonth.from(monthEvents.first().date), k)
                        val fitsDateColumn = monthTitleMeasurer.measure(monthTitle, monthTitleStyle, softWrap = false).size.width <= dateColumnWidthPx
                        Row(
                            Modifier.fillMaxWidth().padding(start = EventHeadingSidePadding, end = EventHeadingSidePadding, top = if (index == 0) 8.dp else 16.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(monthTitle,
                                modifier = if (fitsDateColumn) Modifier.padding(start = EventRowSidePadding - EventHeadingSidePadding).width(dateColumnWidth) else Modifier,
                                textAlign = if (fitsDateColumn) TextAlign.Center else TextAlign.Start,
                                style = monthTitleStyle)
                            Text(number(monthEvents.size, k), fontSize = 14.readableSp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val month = YearMonth.from(monthEvents.first().date)
                    val days = monthEvents.groupBy { it.date }.values.toList()
                    val todayInDays = days.any { it.first().date == today }
                    val isTodayMonth = YearMonth.from(today) == month
                    itemsIndexed(days, key = { _, events -> events.first().date }) { index, events ->
                        val nextDate = days.getOrNull(index + 1)?.first()?.date
                        EventDayGroup(events, settings, events.first().date == today, index == 0, index == days.lastIndex, onEvent, onOpenDateDetails,
                            highlightBottomDivider = shouldHighlightBottomDivider(events.first().date, nextDate, today, todayInDays, isTodayMonth),
                            showDividerNode = shouldShowDividerNode(events.first().date, nextDate, today, todayInDays, isTodayMonth))
                    }
                }
            }
        }
        AnimatedVisibility(visible = searchScrolledPast, modifier = Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
            FloatingActionButton(
                onClick = {
                    scope.launch {
                        eventsListState.animateScrollToItem(0)
                        searchFocus.requestFocus()
                    }
                },
                modifier = Modifier.padding(end = 32.dp, bottom = 96.dp).size(48.dp).testTag("search-events-fab")
                    .semantics { contentDescription = L.text("ui.search_events.08c608", k) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { SearchRightHandleIcon(Modifier.size(24.dp)) }
        }
        FloatingActionButton(onClick = onAdd, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = 32.dp)
            .size(48.dp).testTag("add-event").semantics { contentDescription = L.text("ui.add_event.bf2f10", k) },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
            Text("+", fontSize = 24.sp)
        }
    }
}

@Composable
private fun eventDateColumnWidth(): Dp {
    val zoomSteps = ((LocalFontScaleMultiplier.current * 100).roundToInt() - 110).coerceAtLeast(0) / 10
    return 42.dp * (1f + zoomSteps * .05f)
}

internal fun shouldHighlightBottomDivider(
    date: LocalDate,
    nextDate: LocalDate?,
    today: LocalDate,
    todayInDays: Boolean,
    isTodayMonth: Boolean,
): Boolean {
    if (nextDate == null) return false
    if (nextDate == today) return true
    return !todayInDays && isTodayMonth && date < today && nextDate > today
}

internal fun shouldShowDividerNode(
    date: LocalDate,
    nextDate: LocalDate?,
    today: LocalDate,
    todayInDays: Boolean,
    isTodayMonth: Boolean,
): Boolean {
    if (nextDate == null || todayInDays || !isTodayMonth) return false
    return date < today && nextDate > today
}

private val TimelineLineWidth = 3.dp
private val TimelineNodeSize = 13.dp
private val TimelineLeftSpacing = 12.dp
private val TimelineRightSpacing = 16.dp
private val TimelineCenterOffsetFromDate = TimelineLeftSpacing + TimelineLineWidth / 2
private val TimelineCenterOffsetToEvent = TimelineLineWidth / 2 + TimelineRightSpacing

@Composable
private fun EventDayGroup(events: List<CalendarEvent>, settings: AppSettings, today: Boolean, first: Boolean, last: Boolean, onEvent: (CalendarEvent) -> Unit, onOpenDateDetails: (LocalDate) -> Unit, highlightBottomDivider: Boolean = false, showDividerNode: Boolean = false) {
    if (events.isEmpty()) return
    val k = settings.khmer
    val dateColumnWidth = eventDateColumnWidth()
    val colors = MaterialTheme.colorScheme
    val background = if (today) colors.primary.copy(alpha = .02f).compositeOver(colors.surface)
        else colors.surface
    val holiday = events.any { it.kind == EventKind.HOLIDAY }
    val dayDate = events.first().date
    val dateColor = if (holiday) colors.tertiary else colors.onSurface
    val topRadius = if (first) CardCornerRadius else 0.dp
    val bottomRadius = if (last) CardCornerRadius else 0.dp
    val timelineStartOffset = EventRowSidePadding + dateColumnWidth + TimelineLeftSpacing
    val dateColumnTotalWidth = timelineStartOffset + TimelineLineWidth / 2
    val timelineNodeOffset = dateColumnTotalWidth - TimelineNodeSize / 2
    val timelineLineColor = colors.primary.copy(alpha = 0.5f)

    Surface(shape = RoundedCornerShape(topStart = topRadius, topEnd = topRadius,
        bottomStart = bottomRadius, bottomEnd = bottomRadius), color = background,
        modifier = Modifier.fillMaxWidth().testTag("event-day-$dayDate").semantics { isTraversalGroup = true }) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left column: Big day number and weekday name vertically centered (covers up to timeline line)
                    Column(
                        Modifier
                            .width(dateColumnTotalWidth)
                            .fillMaxHeight()
                            .testTag("event-date-column-$dayDate")
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (k) "មើលព័ត៌មានលម្អិតនៃថ្ងៃ" else "View date details"
                            ) { onOpenDateDetails(dayDate) }
                            .padding(start = EventRowSidePadding, end = TimelineCenterOffsetFromDate)
                            .semantics {
                                contentDescription = "${dateLabel(dayDate, k)}, ${number(dayDate.year, k)}"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(number(dayDate.dayOfMonth, k), color = dateColor, fontSize = 21.readableSp, lineHeight = 21.readableSp, fontWeight = FontWeight.SemiBold)
                        Text(CalendarWords.weekday(dayDate.dayOfWeek.value, k, "short"), modifier = Modifier.offset(y = (-3.5).dp),
                            fontSize = 10.readableSp, lineHeight = 12.readableSp, color = colors.onSurfaceVariant)
                    }

                    // Right column: Events for this day (covers from timeline line to end)
                    Column(Modifier.weight(1f)) {
                        events.forEachIndexed { index, event ->
                            if (index > 0) {
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                            EventRow(event, k) { onEvent(event) }
                        }
                    }
                }

                // Continuous vertical timeline line across this day group (drawn on top of ripple surfaces)
                Box(
                    Modifier
                        .padding(start = timelineStartOffset)
                        .width(TimelineLineWidth)
                        .fillMaxHeight()
                        .background(timelineLineColor)
                )
                if (today) {
                    Box(
                        Modifier
                            .padding(start = timelineNodeOffset)
                            .size(TimelineNodeSize)
                            .align(Alignment.CenterStart)
                            .background(colors.primary, CircleShape)
                    )
                }
            }

            // Bottom horizontal divider between days
            if (!last) {
                val dividerColor = if (today || highlightBottomDivider) timelineLineColor else colors.outlineVariant
                if (showDividerNode) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(TimelineNodeSize),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // 1. Horizontal divider (underneath)
                        HorizontalDivider(
                            Modifier.align(Alignment.Center),
                            color = dividerColor
                        )
                        // 2. Vertical timeline line (on top of horizontal divider)
                        Box(
                            Modifier
                                .padding(start = timelineStartOffset)
                                .width(TimelineLineWidth)
                                .fillMaxHeight()
                                .background(timelineLineColor)
                        )
                        // 3. Circle node (on top of timeline line and divider)
                        Box(
                            Modifier
                                .padding(start = timelineNodeOffset)
                                .size(TimelineNodeSize)
                                .background(colors.primary, CircleShape)
                        )
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // 1. Horizontal divider (underneath)
                        HorizontalDivider(color = dividerColor)
                        // 2. Vertical timeline line (on top of horizontal divider)
                        Box(
                            Modifier
                                .padding(start = timelineStartOffset)
                                .width(TimelineLineWidth)
                                .height(1.dp)
                                .background(timelineLineColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: CalendarEvent, k: Boolean, modifier: Modifier = Modifier, todayTimeZone: TodayTimeZone = LocalTodayTimeZone.current, onClick: () -> Unit) {
    val color = eventColor(event.kind)
    val timeSubtitle = eventTimeZoneSubtitle(event, todayTimeZone, k)
    val titleText = eventTitleWithTime(event, k)
    val titleColor = MaterialTheme.colorScheme.onSurface
    Surface(onClick = onClick, modifier = modifier.semantics { contentDescription = listOf(titleText, dateLabel(event.date, k), number(event.date.year, k), (eventListKindLabel(event.kind, k) + timeSubtitle).trim()).filter { it.isNotBlank() }.joinToString(", ") }, shape = RectangleShape, color = Color.Transparent) {
        Box(Modifier.fillMaxWidth()) {
            val backgroundDrawable = when (event.kind) {
                EventKind.CUSTOM -> R.drawable.custom_event_star
                EventKind.HOLY_DAY -> remember(event.date) { holyDayLotusDrawable(KhmerCalendar.fromGregorian(event.date)) }
                else -> null
            }
            if (backgroundDrawable != null) {
                Image(
                    painter = painterResource(backgroundDrawable),
                    contentDescription = null,
                    alignment = Alignment.CenterEnd,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 2.dp, bottom = 2.dp, end = 29.dp),
                    // Keep the lotus's petal colors and detail visible; only personal stars use the event tint.
                    colorFilter = if (event.kind == EventKind.CUSTOM) ColorFilter.tint(color) else null,
                    alpha = when {
                        event.kind == EventKind.CUSTOM -> if (MaterialTheme.colorScheme.surface.luminance() < .5f) 0.10f else 0.08f
                        MaterialTheme.colorScheme.surface.luminance() < .5f -> 0.15f
                        else -> 0.20f
                    }
                )
            }
            Row(Modifier.fillMaxWidth().padding(start = TimelineCenterOffsetToEvent, end = EventRowSidePadding, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (event.time != null) {
                            Text("${event.time}", color = titleColor, fontWeight = FontWeight.Medium, fontSize = 13.readableSp, lineHeight = 19.readableSp)
                        }
                        Text(event.title(k), modifier = Modifier.weight(1f, fill = false), color = titleColor, fontWeight = FontWeight.Medium, fontSize = 13.readableSp, lineHeight = 19.readableSp)
                    }
                    Text(eventListKindLabel(event.kind, k) + timeSubtitle, color = color, fontSize = 10.readableSp, lineHeight = 12.readableSp)
                }
                Text("›", Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(settings: AppSettings, onChange: (AppSettings) -> Unit, access: NotificationAccess, onSystemSettings: () -> Unit, onAllowExact: () -> Unit) {
    val k = settings.khmer
    val fontScales = FontScale.entries.filter { it.multiplier <= 1.5f }
    var showSources by remember { mutableStateOf(false) }
    var astrologyPicker by remember { mutableStateOf<LocationPickerMode?>(null) }
    LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("settings-scroll"), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            SettingsCard(L.text("ui.appearance.23e609", k)) {
                SettingsRow(L.text("ui.language.b03320", k), L.text("ui.language_subtitle", k)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingChoice(L.text("language.khmer", k), settings.khmer) { onChange(settings.copy(khmer = true)) }
                        SettingChoice(L.text("language.english", k), !settings.khmer) { onChange(settings.copy(khmer = false)) }
                    }
                }
                val fontSizeTitle = if (k) "ទំហំអក្សរ" else "Font size"
                SettingsDivider()
                SettingsRow(fontSizeTitle, L.text("ui.font_size_subtitle", k)) {
                    SettingDropdown(settings.fontScale, fontScales,
                        { it.label },
                        "font-scale", fontSizeTitle) { onChange(settings.copy(fontScale = it)) }
                }
                SettingsDivider()
                SettingsRow(L.text("ui.theme.99ca72", k), L.text("ui.theme_subtitle", k)) {
                    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
                    Row(Modifier.testTag("theme-mode"), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingChoice(L.text("ui.light.aa790e", k), !dark) { onChange(settings.copy(theme = ThemeMode.LIGHT)) }
                        SettingChoice(L.text("ui.dark.4ae267", k), dark) { onChange(settings.copy(theme = ThemeMode.DARK)) }
                    }
                }
                fun accentName(accent: Accent) = when (accent) { Accent.BLUE -> L.text("ui.blue.cf6f1f", k); Accent.LAVENDER -> L.text("ui.lavender.b7c95a", k); Accent.ROSE -> L.text("ui.rose.ea1e14", k); Accent.AMBER -> L.text("ui.amber.195385", k); Accent.LIME -> L.text("ui.lime.46ea65", k) }
                SettingsDivider()
                SettingsRow(L.text("ui.accent_color.97e2af", k), L.text("ui.accent_color_subtitle", k)) {
                    SettingDropdown(settings.accent, Accent.entries,
                        ::accentName,
                        "accent-color", L.text("ui.accent_color.97e2af", k),
                        itemColor = ::accentColor) { onChange(settings.copy(accent = it)) }
                }
                SettingsDivider()
                SettingSwitch(L.text("ui.background_accent", k), L.text("ui.background_accent_subtitle", k), settings.backgroundAccent) {
                    onChange(settings.copy(backgroundAccent = it))
                }
                SettingsDivider()
                SettingSwitch(L.text("ui.header_background", k), L.text("ui.header_background_subtitle", k), settings.headerBackground) {
                    onChange(settings.copy(headerBackground = it))
                }
            }
        }
        item {
            SettingsCard(L.text("ui.timezone.72f68d", k)) {
                SettingsRow(L.text("ui.today_follows.b52168", k), L.text("ui.set_timezone.cdea40", k)) {
                    SettingDropdown(settings.todayTimeZone, TodayTimeZone.entries,
                        { if (it == TodayTimeZone.LOCAL) "${L.text("ui.local_time.541b44", k)} (${it.offsetLabel()})" else L.text("ui.cambodia_time_utc_7.6b9f2d", k) },
                        "today-time-zone", L.text("ui.today_follows.b52168", k)) { onChange(settings.copy(todayTimeZone = it)) }
                }
            }
        }
        item {
            SettingsCard(L.text("ui.calendar.beb873", k)) {
                SettingSwitch(L.text("ui.show_copy_buttons", k), L.text("ui.show_copy_buttons_subtitle", k), settings.showCopyButtons) { onChange(settings.copy(showCopyButtons = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.show_longer_weekday_names", k), L.text("ui.show_longer_weekday_names_subtitle", k), settings.showLongerWeekdayNames) { onChange(settings.copy(showLongerWeekdayNames = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.show_observances", k), L.text("ui.show_observances_subtitle", k), settings.showObservances) { onChange(settings.copy(showObservances = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.highlight_weekday_names", k), L.text("ui.highlight_weekday_names_subtitle", k), settings.highlightWeekdayNames) { onChange(settings.copy(highlightWeekdayNames = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.highlight_sunday_column.549462", k), L.text("ui.show_sundays_in_red_like_holidays.245681", k), settings.highlightSunday) { onChange(settings.copy(highlightSunday = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.lunar_dates_in_calendar.4dffed", k), L.text("ui.koeut_and_roach_under_each_date.f23bd7", k), settings.showLunar) { onChange(settings.copy(showLunar = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.buddhist_holy_days_in_calendar.d1e9b6", k), L.text("ui.show_lotus_markers_and_holy_days.c9d0bc", k), settings.showHolyDaysInCalendar) { onChange(settings.copy(showHolyDaysInCalendar = it)) }
                SettingsDivider()
                SettingSwitch(L.text("ui.buddhist_holy_days_in_events.53e502", k), L.text("ui.show_in_the_events_list_and_filters.425758", k), settings.showHolyDaysInEvents) {
                    onChange(settings.copy(showHolyDaysInEvents = it))
                }
                SettingsDivider()
                SettingSwitch(L.text("ui.start_week_on_monday.5578c3", k), L.text("ui.sunday_when_turned_off.e40816", k), settings.mondayFirst) { onChange(settings.copy(mondayFirst = it)) }
            }
        }
        item {
            SettingsCard(L.text("ui.astrology_zodiac", k)) {
                SettingSwitch(L.text("ui.enable_astrology_zodiac", k), L.text("ui.enable_astrology_zodiac_subtitle", k), settings.enableAstrologyAndZodiac) {
                    onChange(settings.copy(enableAstrologyAndZodiac = it))
                }
                if (settings.enableAstrologyAndZodiac) {
                    SettingsDivider()
                    SettingsRow(L.text("ui.set_time_for_past_future", k), L.text("ui.set_time_for_past_future_subtitle", k)) {
                        TextButton(onClick = { astrologyPicker = LocationPickerMode.TIME }, modifier = Modifier.testTag("astrology-default-time")) {
                            Text(LocalTime.of(settings.astrologyMinutes / 60, settings.astrologyMinutes % 60).format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)))
                        }
                    }
                    SettingsDivider()
                    SettingSwitch(L.text("ui.show_western_zodiac", k), L.text("ui.show_western_zodiac_subtitle", k), settings.showWesternZodiac) {
                        onChange(settings.copy(showWesternZodiac = it))
                    }
                    if (settings.enableAstrologyAndZodiac && settings.showWesternZodiac) {
                        SettingsDivider()
                        SettingSwitch(L.text("ui.western_emoji_toggle", k), L.text("ui.western_emoji_subtitle", k), settings.useEmojiForWesternZodiac) {
                            onChange(settings.copy(useEmojiForWesternZodiac = it))
                        }
                    }
                    if (settings.showWesternZodiac) {
                        SettingsDivider()
                        SettingsRow(L.text("ui.location_for_rising_sign", k), L.text("ui.location_for_rising_sign_subtitle", k)) {
                            val birthplaceLabel = rememberBirthplaceLabel(settings.risingPlace, k)
                            TextButton(
                                onClick = { astrologyPicker = LocationPickerMode.LOCATION },
                                modifier = Modifier.widthIn(max = LocalSettingsControlMaxWidth.current).testTag("astrology-default-location")
                                    .semantics { contentDescription = birthplaceLabel },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    truncateSettingLabel(birthplaceLabel, k),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    SettingsDivider()
                    SettingSwitch(L.text("ui.show_chinese_ganzhi", k), L.text("ui.show_chinese_ganzhi_subtitle", k), settings.showGanzhi) {
                        onChange(settings.copy(showGanzhi = it))
                    }
                    if (settings.enableAstrologyAndZodiac && settings.showGanzhi) {
                        SettingsDivider()
                        SettingSwitch(L.text("ui.ganzhi_emoji_toggle", k), L.text("ui.ganzhi_emoji_subtitle", k), settings.useEmojiForGanzhiAnimals) {
                            onChange(settings.copy(useEmojiForGanzhiAnimals = it))
                        }
                    }
                }
            }
        }
        item { NotificationSettingsCard(settings, onChange, access, onSystemSettings, onAllowExact) }
        item { WidgetSettingsCard(settings, onChange) }
        item {
            SettingsCard(L.text("ui.for_everyone.b68901", k), spacedContent = true) {
                Text(L.text("ui.free_ad_free_yours.885c91", k), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(L.text("ui.no_account_no_internet_no_tracking_just_your_calendar_a.9bc7bf", k), fontSize = 14.readableSp, lineHeight = 23.readableSp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { showSources = true }, contentPadding = PaddingValues(0.dp)) { Text(L.text("ui.calendar_sources_licenses.c2bdb3", k)) }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("RSG-KH · ${L.text("app.name", k)}", fontSize = 11.readableSp, lineHeight = 16.readableSp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(L.text("about.version", k, "version" to BuildConfig.VERSION_NAME), fontSize = 11.readableSp, lineHeight = 16.readableSp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SourceLink("https://github.com/RSG-KH/khmer-calendar", "Android · RSG-KH/khmer-calendar", compact = true)
                        SourceLink("https://github.com/RSG-KH/khmer-calendar-pwa", "PWA · RSG-KH/khmer-calendar-pwa", compact = true)
                    }
                }
            }
        }
    }
    if (showSources) SourcesDialog(k) { showSources = false }
    astrologyPicker?.let { picker ->
        val initialTime = LocalTime.of(settings.astrologyMinutes / 60, settings.astrologyMinutes % 60)
        if (picker == LocationPickerMode.TIME) {
            TimeSelectionDialog(initialTime, k, onDismiss = { astrologyPicker = null }, zoneLabel = null) { time ->
                onChange(settings.copy(astrologyMinutes = time.hour * 60 + time.minute))
                astrologyPicker = null
            }
        } else {
            TimeAndLocationDialog(initialTime, settings.risingPlace, k, picker,
                onDismiss = { astrologyPicker = null }, onSave = { _, place ->
                    onChange(settings.copy(risingPlace = place ?: settings.risingPlace))
                    astrologyPicker = null
                })
        }
    }
}

@Composable internal fun SettingsCard(title: String, spacedContent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.padding(start = 10.dp), fontSize = 11.readableSp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = CardShape, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (spacedContent) 16.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (spacedContent) 12.dp else 0.dp), content = content)
        }
    }
}

@Composable
internal fun WidgetSettingsCard(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
) {
    val k = settings.khmer
    var showWidgetChooser by remember { mutableStateOf(false) }
    val cardTitle = if (k) "ធាតុក្រាហ្វិក (វីដជិត)" else "WIDGETS"
    val title = if (k) "បើកដំណើរការវីដជិត" else "Enable widgets"
    val subtitle = if (k) "នៅលើអេក្រង់ដើម" else "On home screen"

    val personalTitle = if (k) "ព្រឹត្តិការណ៍ផ្ទាល់ខ្លួន" else "Personal events"
    val personalSubtitle = if (k) "បង្ហាញព្រឹត្តិការណ៍ផ្ទាល់ខ្លួន" else "Show personal events"

    val holidaysTitle = if (k) "ថ្ងៃឈប់សម្រាកផ្លូវការ" else "Public holidays"
    val holidaysSubtitle = if (k) "បង្ហាញថ្ងៃឈប់សម្រាកផ្លូវការ" else "Show official public holidays"

    val observancesTitle = if (k) "ទិវា និងពិធីបុណ្យ" else "Observances"
    val observancesSubtitle = if (k) "បង្ហាញទិវា និងពិធីបុណ្យនានា" else "Show festivals and others"

    val privacyTitle = if (k) "លាក់ព័ត៌មានលម្អិតនៃព្រឹត្តិការណ៍ផ្ទាល់ខ្លួន" else "Hide personal event details"
    val privacySubtitle = if (k) "បង្ហាញតែចំនួន ដោយលាក់មាតិកា" else "Show count with hidden contents"

    SettingsCard(cardTitle) {
        SettingSwitch(
            title = title,
            subtitle = subtitle,
            checked = settings.widgetsEnabled,
        ) { enabled ->
            onChange(settings.copy(widgetsEnabled = enabled))
        }

        if (settings.widgetsEnabled) {
            SettingsDivider()
            SettingSwitch(
                title = personalTitle,
                subtitle = personalSubtitle,
                checked = settings.widgetShowPersonal,
            ) { onChange(settings.copy(widgetShowPersonal = it)) }

            SettingsDivider()
            SettingSwitch(
                title = holidaysTitle,
                subtitle = holidaysSubtitle,
                checked = settings.widgetShowHolidays,
            ) { onChange(settings.copy(widgetShowHolidays = it)) }

            if (settings.showObservances) {
                SettingsDivider()
                SettingSwitch(
                    title = observancesTitle,
                    subtitle = observancesSubtitle,
                    checked = settings.widgetShowObservances,
                ) { onChange(settings.copy(widgetShowObservances = it)) }
            }

            if (settings.widgetShowPersonal) {
                SettingsDivider()
                SettingSwitch(
                    title = privacyTitle,
                    subtitle = privacySubtitle,
                    checked = settings.widgetHidePersonalDetails,
                ) { onChange(settings.copy(widgetHidePersonalDetails = it)) }
            }

            val fontSizeTitle = if (k) "ទំហំអក្សរ" else "Font size"
            SettingsDivider()
            SettingsRow(fontSizeTitle, L.text("ui.font_size_subtitle", k)) {
                SettingDropdown(settings.widgetFontScale, FontScale.entries,
                    { it.label },
                    "widget-font-scale", fontSizeTitle) { onChange(settings.copy(widgetFontScale = it)) }
            }
            SettingsDivider()
            OutlinedButton(
                onClick = { showWidgetChooser = true },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("browse-widgets"),
            ) {
                Text(if (k) "បន្ថែមវីដជិត" else "Add widgets")
            }
        }
    }
    if (showWidgetChooser) {
        WidgetAddDialog(k) { showWidgetChooser = false }
    }
}

@Composable private fun EventYearPicker(year: Int, thisYear: Int, k: Boolean, onDismiss: () -> Unit, onChoose: (Int) -> Unit) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var yearText by rememberSaveable { mutableStateOf(year.toString()) }
    val valid = yearText.toIntOrNull()?.let { it in 1800..2200 } == true
    val scrollState = rememberScrollState()
    CalendarBasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            .widthIn(max = if (isLandscape) 680.dp else 640.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = CardShape, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().verticalScrollbar(scrollState).verticalScroll(scrollState)
                .padding(if (isLandscape) 18.dp else 24.dp).testTag("event-year-options"),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 12.dp else 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L.text("ui.choose_year.0853a0", k), fontSize = if (isLandscape) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { onChoose(thisYear) }) { Text(L.text("ui.this_year.02e981", k)) }
                }
                OutlinedTextField(value = yearText, onValueChange = { yearText = it.filter(Char::isDigit).take(4) }, modifier = Modifier.fillMaxWidth().testTag("event-year-input"), singleLine = true, label = { Text("${L.text("ui.year.61d597", k)} (1800–2200)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !valid)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(L.text("ui.cancel.5bf834", k)) }
                    TextButton(enabled = valid, onClick = { onChoose(yearText.toInt()) }) { Text(L.text("ui.go.ba4f19", k)) }
                }
            }
        }
    }
}

@Composable private fun MonthPicker(month: YearMonth, thisYear: Int, k: Boolean, onDismiss: () -> Unit, onConfirm: (YearMonth) -> Unit) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var year by rememberSaveable { mutableStateOf(month.year.toString()) }
    var chosen by rememberSaveable { mutableIntStateOf(month.monthValue) }
    val valid = year.toIntOrNull()?.let { it in 1800..2200 } == true
    val scrollState = rememberScrollState()
    val columns = if (isLandscape) 6 else 3
    CalendarBasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            .widthIn(max = if (isLandscape) 680.dp else 640.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = CardShape, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().verticalScrollbar(scrollState).verticalScroll(scrollState)
                .padding(if (isLandscape) 18.dp else 24.dp).testTag("month-picker"),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 12.dp else 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L.text("ui.jump_to_month.b37571", k), fontSize = if (isLandscape) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { year = thisYear.toString() }) { Text(L.text("ui.this_year.02e981", k)) }
                }
                OutlinedTextField(value = year, onValueChange = { year = it.filter(Char::isDigit).take(4) }, modifier = Modifier.fillMaxWidth().testTag("month-year-input"), singleLine = true, label = { Text("${L.text("ui.year.61d597", k)} (1800–2200)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !valid)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..12).chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { m ->
                                Surface(onClick = { chosen = m }, modifier = Modifier.weight(1f).semantics { selected = chosen == m }, shape = RoundedCornerShape(10.dp),
                                    color = if (chosen == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(CalendarWords.month(m, k, short = true),
                                        Modifier.padding(vertical = if (isLandscape) 10.dp else 14.dp), textAlign = TextAlign.Center, fontSize = 12.readableSp,
                                        fontWeight = if (chosen == m) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        color = if (chosen == m) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(L.text("ui.cancel.5bf834", k)) }
                    TextButton(enabled = valid, onClick = { onConfirm(YearMonth.of(year.toInt(), chosen)) }) { Text(L.text("ui.go.ba4f19", k)) }
                }
            }
        }
    }
}

@Composable private fun DateDetailsDialog(
    date: LocalDate, today: LocalDate, k: Boolean, custom: List<CalendarEvent>,
    showHolyDays: Boolean, showObservances: Boolean, showHolyDaysInCalendar: Boolean, showCopyButtons: Boolean, showWesternZodiac: Boolean = true,
    showGanzhi: Boolean = true, useEmojiForGanzhiAnimals: Boolean = false,
    useEmojiForWesternZodiac: Boolean = false,
    todayTimeZone: TodayTimeZone,
    defaultTimeMinutes: Int = 720, defaultPlace: Birthplace = Birthplace.DEFAULT,
    onEvent: (CalendarEvent) -> Unit, onAddEvent: () -> Unit, onDismiss: () -> Unit
) {
    val hasAstrology = showWesternZodiac || showGanzhi
    var customTimeMinutes by rememberSaveable(date, today, todayTimeZone, hasAstrology) {
        val openingTime = if (!hasAstrology) null else if (date == today) LocalTime.now(todayTimeZone.zone()) else LocalTime.of(defaultTimeMinutes / 60, defaultTimeMinutes % 60)
        mutableStateOf(openingTime?.let { it.hour * 60 + it.minute })
    }
    val customTime = customTimeMinutes?.let { LocalTime.of(it / 60, it % 60) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var risingPlaceJson by rememberSaveable(date) { mutableStateOf<String?>(defaultPlace.toJson()) }
    val risingPlace = remember(risingPlaceJson) { Birthplace.fromJson(risingPlaceJson) }
    val info = remember(date) { KhmerDateDetails.fromGregorian(date) }
    var astrologyDetail by rememberSaveable(date) { mutableStateOf<AstrologyDetail?>(null) }
    val displayZone = todayTimeZone.zone()
    val horoscope = remember(date, customTime, todayTimeZone, displayZone, risingPlace, showWesternZodiac) {
        if (showWesternZodiac) westernBig3Signs(date, customTime, todayTimeZone, displayZone, risingPlace) else null
    }
    val pillars = remember(info, customTime, k, showGanzhi) {
        if (showGanzhi) ganzhiColumns(info, customTime, k) else emptyList()
    }
    val hasHolyDay = showHolyDaysInCalendar && (info.lunar.isHolyDay || info.lunar.isShavingDay)
    val symbolMeasurer = rememberTextMeasurer()
    val symbolStyle = LocalTextStyle.current.copy(fontSize = 15.readableSp)
    val symbolSlot = with(LocalDensity.current) {
        // Keep the compact default English table fitting narrow phones.
        if ((!hasAstrology && !hasHolyDay) || (!k && fontScale <= 1f)) DetailSymbolSlot else {
            val symbols = listOf("🙏", "☸️", "☯️").map {
                symbolMeasurer.measure(it, symbolStyle, maxLines = 1, softWrap = false).size
            }
            maxOf(DetailSymbolSlot, symbols.maxOf { it.width }.toDp() + 4.dp,
                symbols.maxOf { it.height }.toDp() + 4.dp)
        }
    }
    val title = info.gregorianLabel
    val events = remember(date, custom, showHolyDays, showObservances) {
        (EventRepository.forDate(date) + custom.filter { it.date == date })
            .filter { (showHolyDays || it.kind != EventKind.HOLY_DAY) && (showObservances || it.kind != EventKind.OBSERVANCE) }
            .sortedWith(calendarEventOrder)
    }
    CalendarBasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 20.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
                DetailsZodiacBackground(info, showWesternZodiac)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 16.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            Modifier.weight(1f).testTag("date-details-title"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.readableSp,
                            lineHeight = 22.readableSp,
                        )
                        if (hasAstrology) {
                            val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH) }
                            Surface(
                                onClick = { showTimePicker = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.testTag("date-details-time-chip")
                                    .semantics {
                                        contentDescription = (if (showWesternZodiac) timeAndLocationTitle(k) else L.text("ui.select_time.eacac3", k)) +
                                            (customTime?.let { ", " + it.format(timeFormatter) } ?: "")
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(if (showWesternZodiac) placeFlag(risingPlace?.countryCode.orEmpty()) else "🕒", fontSize = 12.readableSp)
                                    if (customTime != null) {
                                        Text(
                                            text = customTime.format(timeFormatter),
                                            fontSize = 12.readableSp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScrollbar(scrollState)
                            .verticalScroll(scrollState)
                            // Leave room inside the viewport for the copy button's full tap area.
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val fullDate = if (k) info.fullKhmerDate()
                            else "${CalendarWords.weekday(date.dayOfWeek.value, false)}\n${info.fullEnglishDate()}"
                        val dateFontSize = (if (k) 18 else 16).readableSp
                        val dateLineHeight = (if (k) 32 else 28).readableSp
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SelectionContainer(Modifier.weight(1f)) {
                                Text(fullDate, fontSize = dateFontSize, lineHeight = dateLineHeight, color = MaterialTheme.colorScheme.onSurface)
                            }
                            if (showCopyButtons) CopyTextButton(fullDate, L.text("ui.copy_full_date", k), L.text("ui.full_date_copied", k),
                                firstLineHeight = dateLineHeight, errorMessage = L.text("ui.could_not_copy_date", k))
                        }
                        if (hasHolyDay || hasAstrology) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (hasHolyDay) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(DetailSymbolGap)
                                    ) {
                                        if (info.lunar.isHolyDay) {
                                            Box(Modifier.size(symbolSlot), contentAlignment = Alignment.Center) {
                                                Image(
                                                    painter = painterResource(holyDayLotusDrawable(info.lunar)),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(DetailSymbolSlot).padding(2.dp),
                                                    contentScale = ContentScale.Fit
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier.size(symbolSlot),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("🙏", fontSize = 15.readableSp)
                                            }
                                        }
                                        Text(
                                            if (info.lunar.isHolyDay) L.text("ui.thngai_sil_buddhist_holy_day.89de73", k)
                                            else L.text("ui.thngai_kaor_before_a_holy_day.d02977", k),
                                            modifier = Modifier.testTag("date-details-holy-label"),
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.readableSp
                                        )
                                    }
                                }
                                if (hasAstrology) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                if (showWesternZodiac) {
                                    WesternZodiacTable(
                                        info = info,
                                        horoscope = horoscope,
                                        khmer = k,
                                        useEmoji = useEmojiForWesternZodiac,
                                        symbolSlot = symbolSlot,
                                        onOpen = { astrologyDetail = AstrologyDetail.BIG_3 }
                                    )
                                }
                                if (showGanzhi) {
                                    GanzhiTable(
                                        info = info,
                                        khmer = k,
                                        useEmoji = useEmojiForGanzhiAnimals,
                                        symbolSlot = symbolSlot,
                                        columns = pillars,
                                        onOpen = { astrologyDetail = AstrologyDetail.GANZHI }
                                    )
                                }
                            }
                        }
                        if (events.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(Modifier.testTag("date-details-events"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                events.forEach { event ->
                                    Surface(
                                        onClick = { onEvent(event) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            EventMark(event.kind, eventColor(event.kind), small = false)
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                val eventTitleColor = MaterialTheme.colorScheme.onSurface
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    if (event.time != null) {
                                                        Text("${event.time}", color = eventTitleColor, fontWeight = FontWeight.Medium, fontSize = 14.readableSp, lineHeight = 20.readableSp)
                                                    }
                                                    Text(event.title(k), modifier = Modifier.weight(1f, fill = false), color = eventTitleColor, fontWeight = FontWeight.Medium, fontSize = 14.readableSp, lineHeight = 20.readableSp)
                                                }
                                                Text(eventListKindLabel(event.kind, k) + eventTimeZoneSubtitle(event, todayTimeZone, k), fontSize = 12.readableSp, lineHeight = 16.readableSp, color = eventColor(event.kind))
                                            }
                                            Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onAddEvent) {
                            Text(L.text("ui.add_event.bf2f10", k))
                        }
                        TextButton(onClick = onDismiss) {
                            Text(L.text("ui.close.7df7dc", k))
                        }
                    }
                }
            }
        }
    }
    astrologyDetail?.takeIf { if (it == AstrologyDetail.BIG_3) showWesternZodiac else showGanzhi }?.let { kind ->
        AstrologyDetailsDialog(kind, info, horoscope, pillars, k,
            useEmojiForWesternZodiac, useEmojiForGanzhiAnimals, symbolSlot, time = customTime) { astrologyDetail = null }
    }
    if (hasAstrology && showTimePicker) {
        val initialTime = customTime ?: LocalTime.now(todayTimeZone.zone()).truncatedTo(ChronoUnit.MINUTES)
        if (showWesternZodiac) {
            TimeAndLocationDialog(initialTime, risingPlace, k,
                onDismiss = { showTimePicker = false }, onSave = { time, place ->
                    customTimeMinutes = time.hour * 60 + time.minute
                    risingPlaceJson = place?.toJson()
                    showTimePicker = false
                })
        } else {
            TimeSelectionDialog(initialTime, k, onDismiss = { showTimePicker = false }, zoneLabel = null) { time ->
                customTimeMinutes = time.hour * 60 + time.minute
                showTimePicker = false
            }
        }
    }
}

private data class WesternColumn(val key: String, val label: String, val sign: WesternZodiacSign?)

@Composable internal fun WesternZodiacTable(
    info: KhmerDateDetails, horoscope: WesternBig3Signs?, khmer: Boolean, useEmoji: Boolean = false,
    symbolSlot: Dp, onOpen: (() -> Unit)? = null,
) {
    val date = info.date
    val westernSupported = date.year in 1800..2200
    val openDetails = Modifier.openAstrologyDetails(L.text("ui.zodiac_big3_title", khmer), onOpen)
    val columns = listOf(
        WesternColumn("sun", L.text("ui.western_sun", khmer), horoscope?.sun),
        WesternColumn("moon", L.text("ui.western_moon", khmer), horoscope?.moon),
        WesternColumn("rising", L.text("ui.western_rising_sign", khmer), horoscope?.rising),
    )
    val heading = L.text("ui.western_big3", khmer)
    val signLabel = L.text("ui.western_sign", khmer)
    val signs = columns.map { column ->
        column.sign?.let { if (useEmoji) it.symbol else it.englishName } ?: "—"
    }
    val headingStyle = LocalTextStyle.current.copy(fontSize = 12.readableSp, fontWeight = FontWeight.Medium)
    val labelStyle = LocalTextStyle.current.copy(fontSize = 11.readableSp)
    val headerStyle = labelStyle.copy(fontWeight = FontWeight.Medium)
    val signStyle = LocalTextStyle.current.copy(fontSize = (if (useEmoji) 19 else 12).readableSp)
    val boldSignStyle = signStyle.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun textSize(value: String, style: TextStyle) =
        measurer.measure(value, style, maxLines = 1, softWrap = false).size
    val labelWidth = with(density) {
        maxOf(symbolSlot + DetailSymbolGap + textSize(heading, headingStyle).width.toDp(),
            textSize(signLabel, labelStyle).width.toDp()) + 4.dp
    }
    val columnWidthFactor = if (khmer) 1.2f else 1f
    val columnWidths = columns.indices.map { index ->
        val style = if (columns[index].key == "sun") boldSignStyle else signStyle
        with(density) {
            val contentWidth = textSize(signs[index], style).width.toDp()
            maxOf(textSize(columns[index].label, headerStyle).width.toDp(), contentWidth) + 8.dp
        } * columnWidthFactor
    }
    val headerHeight = with(density) {
        maxOf(textSize("☸️", LocalTextStyle.current.copy(fontSize = 15.readableSp)).height,
            textSize(heading, headingStyle).height,
            columns.maxOf { textSize(it.label, headerStyle).height }).toDp() + 4.dp
    }.coerceAtLeast(24.dp)
    val signRowHeight = with(density) {
        maxOf(textSize(signLabel, labelStyle).height,
            signs.maxOf { textSize(it, signStyle).height }).toDp() + (if (useEmoji) 8.dp else 4.dp)
    }.coerceAtLeast(if (useEmoji) 34.dp else 26.dp)
    Column(Modifier.fillMaxWidth().testTag("western-zodiac-table").then(openDetails), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(labelWidth).testTag("western-zodiac-row-labels")) {
                Row(Modifier.fillMaxWidth().height(headerHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DetailSymbolGap)) {
                    Box(Modifier.size(symbolSlot), contentAlignment = Alignment.Center) {
                        Text("☸️", fontSize = 15.readableSp)
                    }
                    Text(heading, Modifier.testTag("date-details-zodiac-label"),
                        fontSize = 12.readableSp, maxLines = 1, softWrap = false,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(signLabel, Modifier.fillMaxWidth().height(signRowHeight).wrapContentHeight(),
                    fontSize = 11.readableSp, maxLines = 1, softWrap = false,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("western-zodiac-columns")) {
                columns.forEachIndexed { index, column ->
                    val isSun = column.key == "sun"
                    Column(Modifier.width(columnWidths[index])) {
                        Text(column.label, Modifier.fillMaxWidth().height(headerHeight)
                            .wrapContentHeight().testTag("western-header-${column.key}"),
                            fontSize = 11.readableSp, maxLines = 1, softWrap = false,
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(signs[index], Modifier.fillMaxWidth().height(signRowHeight)
                            .wrapContentHeight().testTag("western-sign-${column.key}"),
                            fontSize = (if (useEmoji && column.sign != null) 19 else 12).readableSp,
                            fontWeight = if (isSun && column.sign != null) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                            color = if (isSun && column.sign != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (!westernSupported) {
            Text(L.text("ui.western_range", khmer), fontSize = 10.readableSp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal data class GanzhiColumn(val key: String, val label: String, val pillar: GanzhiPillar?)

internal fun ganzhiColumns(info: KhmerDateDetails, customTime: LocalTime?, khmer: Boolean): List<GanzhiColumn> {
    val date = info.date
    val solarSupported = date.year in 1900..2100
    val effectiveHour = customTime?.hour
    return listOf(
        GanzhiColumn("year", L.text("ui.ganzhi_year", khmer),
            if (solarSupported) ChineseZodiacCalculator.getYearPillar(date.year, date.monthValue, date.dayOfMonth) else null),
        GanzhiColumn("month", L.text("ui.ganzhi_month", khmer),
            if (solarSupported) ChineseZodiacCalculator.getMonthPillar(date.year, date.monthValue, date.dayOfMonth) else null),
        GanzhiColumn("day", L.text("ui.ganzhi_day_column", khmer), info.ganzhiDay),
        GanzhiColumn("hour", L.text("ui.ganzhi_hour_column", khmer),
            if (effectiveHour != null) ChineseZodiacCalculator.getHourPillarForDate(date.year, date.monthValue, date.dayOfMonth, effectiveHour) else null),
    )
}

private fun Modifier.openAstrologyDetails(label: String, onOpen: (() -> Unit)?): Modifier =
    if (onOpen == null) this else clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onOpen)

@Composable internal fun GanzhiTable(
    info: KhmerDateDetails, columns: List<GanzhiColumn>, khmer: Boolean, useEmoji: Boolean,
    symbolSlot: Dp, onOpen: (() -> Unit)? = null,
) {
    val solarSupported = info.date.year in 1900..2100
    val openDetails = Modifier.openAstrologyDetails(L.text("ui.chinese_ganzhi_title", khmer), onOpen)
    val heading = "干支"
    val signLabel = L.text("ui.ganzhi_sign", khmer)
    val clashLabel = L.text("ui.ganzhi_clash", khmer)
    val animals = columns.map { column ->
        (column.pillar?.branch?.ganzhiAnimalLabel(khmer, useEmoji) ?: "—") to
            (column.pillar?.clashBranch?.ganzhiAnimalLabel(khmer, useEmoji) ?: "—")
    }
    val headingStyle = LocalTextStyle.current.copy(fontSize = 12.readableSp, fontWeight = FontWeight.Medium)
    val labelStyle = LocalTextStyle.current.copy(fontSize = 11.readableSp)
    val headerStyle = labelStyle.copy(fontWeight = FontWeight.Medium)
    val animalStyle = LocalTextStyle.current.copy(fontSize = (if (useEmoji) 19 else 12).readableSp)
    val boldAnimalStyle = animalStyle.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun textSize(value: String, style: TextStyle) =
        measurer.measure(value, style, maxLines = 1, softWrap = false).size
    val labelWidth = with(density) {
        maxOf(symbolSlot + DetailSymbolGap + textSize(heading, headingStyle).width.toDp(),
            textSize(signLabel, labelStyle).width.toDp(),
            textSize(clashLabel, labelStyle).width.toDp()) + 4.dp
    }
    val columnWidthFactor = if (khmer) 1.2f else 1f
    val columnWidths = columns.indices.map { index ->
        val style = if (columns[index].key == "year") boldAnimalStyle else animalStyle
        with(density) {
            val contentWidth = maxOf(textSize(animals[index].first, style).width.toDp(),
                textSize(animals[index].second, style).width.toDp())
            maxOf(textSize(columns[index].label, headerStyle).width.toDp(), contentWidth) + 8.dp
        } * columnWidthFactor
    }
    val headerHeight = with(density) {
        maxOf(textSize("☯️", LocalTextStyle.current.copy(fontSize = 15.readableSp)).height,
            textSize(heading, headingStyle).height,
            columns.maxOf { textSize(it.label, headerStyle).height }).toDp() + 8.dp
    }.coerceAtLeast(28.dp)
    val animalRowHeight = with(density) {
        maxOf(textSize(signLabel, labelStyle).height, textSize(clashLabel, labelStyle).height,
            animals.maxOf { maxOf(textSize(it.first, animalStyle).height,
                textSize(it.second, animalStyle).height) }).toDp() + 8.dp
    }.coerceAtLeast(34.dp)
    Column(Modifier.fillMaxWidth().testTag("ganzhi-table").then(openDetails), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(labelWidth).testTag("ganzhi-row-labels")) {
                Row(Modifier.fillMaxWidth().height(headerHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DetailSymbolGap)) {
                    Box(Modifier.size(symbolSlot), contentAlignment = Alignment.Center) {
                        Text("☯️", fontSize = 15.readableSp)
                    }
                    Text(heading, Modifier.testTag("ganzhi-heading-label"),
                        fontSize = 12.readableSp, maxLines = 1, softWrap = false,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(signLabel, Modifier.fillMaxWidth().height(animalRowHeight).wrapContentHeight(),
                    fontSize = 11.readableSp, maxLines = 1, softWrap = false,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(clashLabel, Modifier.fillMaxWidth().height(animalRowHeight).wrapContentHeight(),
                    fontSize = 11.readableSp, maxLines = 1, softWrap = false,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("ganzhi-columns")) {
                columns.forEachIndexed { index, column ->
                    val isYear = column.key == "year"
                    Column(Modifier.width(columnWidths[index])) {
                        Text(column.label, Modifier.fillMaxWidth().height(headerHeight)
                            .wrapContentHeight().testTag("ganzhi-header-${column.key}"),
                            fontSize = 11.readableSp, maxLines = 1, softWrap = false,
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(animals[index].first, Modifier.fillMaxWidth().height(animalRowHeight)
                            .wrapContentHeight().testTag("ganzhi-sign-${column.key}"),
                            fontSize = (if (useEmoji && column.pillar != null) 19 else 12).readableSp,
                            fontWeight = if (isYear && column.pillar != null) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                            color = if (isYear && column.pillar != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(animals[index].second, Modifier.fillMaxWidth().height(animalRowHeight)
                            .wrapContentHeight().testTag("ganzhi-clash-${column.key}"),
                            fontSize = (if (useEmoji && column.pillar != null) 19 else 12).readableSp,
                            fontWeight = if (isYear && column.pillar != null) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                            color = if (isYear && column.pillar != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (!solarSupported) {
            Text(L.text("ui.ganzhi_solar_range", khmer), fontSize = 10.readableSp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun eventDialogTitleColor(kind: EventKind): Color = when (kind) {
    EventKind.CUSTOM, EventKind.HOLIDAY -> eventColor(kind)
    else -> MaterialTheme.colorScheme.primary
}

@Composable
internal fun EventDialogTitle(
    title: String,
    k: Boolean,
    showCopyButtons: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val titleStyle = LocalTextStyle.current.copy(
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 18.readableSp,
        lineHeight = 26.readableSp,
    )
    val measurer = rememberTextMeasurer()
    val copyButtonGap = 4.dp
    val copyButtonWidth = with(LocalDensity.current) {
        if (showCopyButtons) CopyTextButtonSize.roundToPx() + copyButtonGap.roundToPx() else 0
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val titleWidth = (constraints.maxWidth - copyButtonWidth).coerceAtLeast(0)
        // Resolve wrapping before laying out the header. Updating state in onTextLayout
        // would increase the spacer by 10 dp on the next frame while the dialog opens.
        val isSingleLine = !showCopyButtons || measurer.measure(title, titleStyle,
            constraints = Constraints(maxWidth = titleWidth)).lineCount == 1
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(copyButtonGap)) {
                SelectionContainer(Modifier.weight(1f)) {
                    Text(title, style = titleStyle)
                }
                if (showCopyButtons) CopyTextButton(title, L.text("ui.copy_event_title", k), L.text("ui.event_title_copied", k),
                    firstLineHeight = titleStyle.lineHeight, errorMessage = L.text("ui.could_not_copy_event_title", k))
            }
            Spacer(Modifier.height(if (showCopyButtons && isSingleLine) 2.dp else 12.dp))
        }
    }
}

@Composable private fun EventDialog(
    event: CalendarEvent,
    k: Boolean,
    zoneLabel: String,
    showCopyButtons: Boolean,
    showWesternZodiac: Boolean = true,
    todayTimeZone: TodayTimeZone = LocalTodayTimeZone.current,
    localZone: ZoneId = ZoneId.systemDefault(),
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = remember(event.date) { KhmerDateDetails.fromGregorian(event.date) }
    val lunar = info.lunar
    var deletePrompt by rememberSaveable(event.id) { mutableStateOf(false) }
    var showLearnMore by rememberSaveable(event.id) { mutableStateOf(false) }
    if (showLearnMore) {
        LearnMoreDialog(event, k) { showLearnMore = false }
        return
    }
    var deleteError by remember(event.id) { mutableStateOf(false) }
    if (deletePrompt && event.kind == EventKind.CUSTOM) {
        val scrollState = rememberScrollState()
        CalendarAlertDialog(onDismissRequest = { deletePrompt = false }, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
            title = { Text(L.text(if (event.repeat != null) "repeat.delete_confirm" else "ui.delete_this_event.925263", k)) },
            text = {
                Column(
                    modifier = Modifier.verticalScrollbar(scrollState).verticalScroll(scrollState).padding(end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(event.title(k))
                    if (deleteError) Text(L.text("ui.could_not_delete_the_event_please_try_again.c02587", k), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deletePrompt = false }) { Text(L.text("ui.cancel.5bf834", k)) } },
            confirmButton = { TextButton(onClick = { runCatching(onDelete).onFailure { deleteError = true } }) { Text(L.text("ui.delete.4708f4", k), color = MaterialTheme.colorScheme.error) } })
        return
    }
    CalendarBasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 20.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
                DetailsZodiacBackground(info, showWesternZodiac)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    EventDialogTitle(event.title(k), k, showCopyButtons, color = eventDialogTitleColor(event.kind))
                    HorizontalDivider()
                    Spacer(Modifier.height(14.dp))
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScrollbar(scrollState)
                            .verticalScroll(scrollState)
                            .padding(end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(if (event.kind == EventKind.CUSTOM) 14.dp else 4.dp)) {
                                Text(fullEventDateLabel(event.date, k), fontWeight = FontWeight.Medium)
                                Text(
                                    "${info.lunarSummary(k)}\n${L.text("ui.buddhist_era.ea617c", k)} ${number(lunar.buddhistYear, k)}",
                                    lineHeight = 22.readableSp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                event.time?.let { time ->
                                    val eventInstant = event.instant ?: event.date.atTime(time).atZone(todayTimeZone.zone(localZone)).toInstant()
                                    val isDiff = isLocalTimeDifferentFromCambodia(eventInstant, localZone)
                                    if (isDiff) {
                                        val localZoned = eventInstant.atZone(localZone)
                                        val localDate = localZoned.toLocalDate()
                                        val localTime = localZoned.toLocalTime().withSecond(0).withNano(0)
                                        val localOffset = localTimeOffsetLabel(eventInstant, localZone)
                                        val localDaySuffix = if (localDate != event.date) " · ${shortDayExtension(localDate, k)}" else ""

                                        val cambodiaZoned = eventInstant.atZone(CAMBODIA_ZONE)
                                        val cambodiaDate = cambodiaZoned.toLocalDate()
                                        val cambodiaTime = cambodiaZoned.toLocalTime().withSecond(0).withNano(0)
                                        val cambodiaDaySuffix = if (cambodiaDate != event.date) " · ${shortDayExtension(cambodiaDate, k)}" else ""

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "$localTime · ${L.text("ui.local_time.541b44", k)} ($localOffset)$localDaySuffix",
                                                fontWeight = FontWeight.Medium,
                                                color = if (event.kind == EventKind.CUSTOM) eventColor(event.kind) else LocalContentColor.current
                                            )
                                            Text(
                                                "$cambodiaTime · ${L.text("ui.cambodia_time_utc_7.6b9f2d", k)}$cambodiaDaySuffix",
                                                fontWeight = FontWeight.Medium,
                                                color = if (event.kind == EventKind.CUSTOM) eventColor(event.kind) else LocalContentColor.current
                                            )
                                        }
                                    } else {
                                        Text(
                                            "$time · $zoneLabel",
                                            fontWeight = FontWeight.Medium,
                                            color = if (event.kind == EventKind.CUSTOM) eventColor(event.kind) else LocalContentColor.current
                                        )
                                    }
                                }
                                if (event.notes.isNotBlank()) Text(event.notes)
                                event.repeat?.let { repeat ->
                                    val frequencyLabel = if (repeat.frequency == RepeatFrequency.DAYS) {
                                        val count = CalendarWords.number(repeat.interval.toInt(), k)
                                        if (k) "រៀងរាល់ $count ថ្ងៃ" else "Every $count day${if (repeat.interval > 1) "s" else ""}"
                                    } else {
                                        L.text("repeat.${repeat.frequency.key}", k)
                                    }
                                    Text(
                                        "$frequencyLabel · ${L.text("repeat.end", k)} ${repeatDateLabel(repeat.until, k)}",
                                        fontSize = 14.readableSp,
                                        lineHeight = 20.readableSp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                        if (event.kind != EventKind.HOLY_DAY) {
                            Text(if (event.basis == DateBasis.CALCULATED) L.text("rules.calculated_label", k) else kindLabel(event.kind, k),
                                color = eventColor(event.kind), fontWeight = FontWeight.SemiBold)
                        }
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (event.kind != EventKind.CUSTOM) {
                                    val translatedTitle = if (k) event.titleEn else event.titleKm
                                    val titleWithOriginYear = event.anniversaryBase
                                        ?.let { "$translatedTitle (${number(it, !k)})" } ?: translatedTitle
                                    Text(
                                        titleWithOriginYear,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.readableSp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                val (description, isEngine) = when {
                                    event.kind == EventKind.CUSTOM ->
                                        L.text("ui.a_custom_event_saved_on_your_device.96d6e7", k) to false
                                    event.kind == EventKind.HOLY_DAY ->
                                        L.text("ui.a_buddhist_observance_on_the_8th_and_15th_waxing_days_t.4bac2c", k) to false
                                    event.kind == EventKind.HOLIDAY && event.basis == DateBasis.OFFICIAL ->
                                        L.text("ui.listed_in_cambodia_s_official_year_holiday_calendar.044398", k, "year" to number(event.date.year, k)) to false
                                    else ->
                                        L.text("events.engine_calculations", k, "version" to CalendarEngineVersion) to true
                                }
                                Text(
                                    description,
                                    fontSize = if (isEngine) 10.readableSp else 14.readableSp,
                                    lineHeight = if (isEngine) 16.readableSp else 23.readableSp,
                                    color = if (isEngine) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current,
                                )
                                val cancelledLeave = if (event.kind == EventKind.OBSERVANCE) event.cancelledLeave else null
                                val notice = if (event.kind == EventKind.HOLIDAY) event.displayNote else cancelledLeave?.displayNote
                                val citationSourceKm = if (event.kind == EventKind.HOLIDAY) (event.citationKm ?: event.citation ?: event.citationEn) else cancelledLeave?.citationKm
                                val citationSourceEn = if (event.kind == EventKind.HOLIDAY) (event.citationEn ?: event.citation ?: event.citationKm) else cancelledLeave?.citationEn
                                val citation = notice?.let { if (k) it.km else it.en }
                                    ?: if (k) (citationSourceKm ?: citationSourceEn) else (citationSourceEn ?: citationSourceKm)
                                if (cancelledLeave != null && notice == null) {
                                    Text(L.text("events.leave_cancelled", k), fontSize = 14.readableSp, lineHeight = 23.readableSp)
                                }
                                if (!citation.isNullOrBlank()) {
                                    Text(citation, fontSize = 12.readableSp, lineHeight = 18.readableSp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    if (event.kind == EventKind.CUSTOM) {
                        if (event.repeat != null) {
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { deleteError = false; deletePrompt = true }) { Text(L.text("repeat.delete_series", k), color = MaterialTheme.colorScheme.error) }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                                    TextButton(onClick = onEdit) { Text(L.text("repeat.edit_series", k)) }
                                    TextButton(onClick = onDismiss) { Text(L.text("ui.close.7df7dc", k)) }
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { deleteError = false; deletePrompt = true }) { Text(L.text("ui.delete.4708f4", k), color = MaterialTheme.colorScheme.error) }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = onEdit) { Text(L.text("ui.edit.bbdcac", k)) }
                                TextButton(onClick = onDismiss) { Text(L.text("ui.close.7df7dc", k)) }
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showLearnMore = true }) {
                                LightBulbIcon(Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(L.text("ui.learn_more", k))
                            }
                            TextButton(onClick = onDismiss) { Text(L.text("ui.close.7df7dc", k)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun SourceLink(url: String, label: String = url, compact: Boolean = false) {
    val uriHandler = LocalUriHandler.current
    Text(
        label,
        modifier = Modifier.clickable(role = Role.Button) { uriHandler.openUri(url) },
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        fontSize = (if (compact) 11 else 14).readableSp,
        lineHeight = (if (compact) 17 else 22).readableSp,
    )
}

@Composable private fun SourcesDialog(k: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var license by rememberSaveable { mutableStateOf(false) }
    var urlDialogData by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    val appLicenseText = remember {
        val notice = context.assets.open("NOTICE.txt").bufferedReader().use { it.readText() }
        val license = context.assets.open("app-LICENSE.txt").bufferedReader().use { it.readText() }
        "$notice\n\n$license"
    }
    val engineLicenseText = remember {
        val license = context.assets.open("engine-LICENSE.txt").bufferedReader().use { it.readText() }
        val notice = context.assets.open("engine-NOTICE.txt").bufferedReader().use { it.readText() }
        "$license\n\n$notice"
    }
    val orangeColor = if (MaterialTheme.colorScheme.surface.luminance() > .5f) Color(0xFFC45E00) else Color(0xFFFFB36B)
    val holidayText = L.text("about.public_holiday_source", k)
    val holidayCandidates = if (k) listOf("ឯកសារផ្លូវការរបស់រដ្ឋ", "គេហទំព័រផ្លូវការរបស់រដ្ឋាភិបាល") else listOf("official government publications", "official government websites")
    val holidayName = holidayCandidates.firstOrNull { holidayText.contains(it) } ?: holidayCandidates[0]
    val holidayTitle = L.text("about.government_websites_title", k)
    val holidayUrls = listOf(
        "https://library.ncdd.gov.kh/",
        "https://www.ocm.gov.kh/",
        "https://www.nbc.gov.kh/",
    )
    val engineText = L.text("about.calendar_engine", k)
    val engineName = "Khmer Calendar Engine"
    val engineUrl = "https://github.com/RSG-KH/khmer-calendar-engine"
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val holidaySourceAnnotated = remember(holidayText, holidayName, holidayTitle, linkColor) {
        buildAnnotatedString {
            val index = holidayText.indexOf(holidayName)
            if (index < 0) {
                append(holidayText)
            } else {
                append(holidayText.substring(0, index))
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "holiday_source_url",
                        styles = TextLinkStyles(style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )),
                        linkInteractionListener = { urlDialogData = holidayTitle to holidayUrls }
                    )
                ) {
                    append(holidayName)
                }
                append(holidayText.substring(index + holidayName.length))
            }
        }
    }
    val engineSourceAnnotated = remember(engineText, linkColor, uriHandler) {
        buildAnnotatedString {
            val index = engineText.indexOf(engineName)
            if (index < 0) {
                append(engineText)
            } else {
                append(engineText.substring(0, index))
                withLink(
                    LinkAnnotation.Url(
                        url = engineUrl,
                        styles = TextLinkStyles(style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )),
                        linkInteractionListener = { uriHandler.openUri(engineUrl) }
                    )
                ) {
                    append(engineName)
                }
                append(engineText.substring(index + engineName.length))
            }
        }
    }
    val locationText = L.text("about.location_sources", k)
    val locationLink = L.text("about.view_source_urls", k)
    val locationTitle = L.text("about.source_urls_title", k)
    val locationSourceAnnotated = remember(locationText, locationLink, locationTitle, linkColor, k) {
        buildAnnotatedString {
            append(locationText)
            append(" ")
            withLink(LinkAnnotation.Clickable(
                tag = "location_source_urls",
                styles = TextLinkStyles(style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = if (k) FontWeight.Bold else FontWeight.Medium
                )),
                linkInteractionListener = {
                    urlDialogData = locationTitle to listOf(
                        "https://www.geonames.org/", "https://creativecommons.org/licenses/by/4.0/",
                        "https://en.wikipedia.org/wiki/Provinces_of_Cambodia",
                        "https://en.wikipedia.org/wiki/List_of_districts,_municipalities_and_sections_in_Cambodia",
                        "https://en.wikipedia.org/wiki/List_of_communes_in_Cambodia", "https://openadmindata.org/api/kh/"
                    )
                }
            )) { append(locationLink) }
            append(if (k) "។" else ".")
        }
    }
    val scrollState = rememberScrollState()
    CalendarAlertDialog(onDismissRequest = onDismiss, title = { Text(L.text("ui.calendar_sources.7f962e", k)) }, text = {
        Column(
            modifier = Modifier
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(L.text("ui.new_event_years_and_corrections_are_delivered_through_a.a6af2d", k), fontSize = 12.readableSp, color = orangeColor)
            Text(L.text("rules.source_summary", k), fontSize = 14.readableSp)
            Text(holidaySourceAnnotated, fontSize = 14.readableSp, lineHeight = 22.readableSp)
            Text(engineSourceAnnotated, fontSize = 14.readableSp, lineHeight = 22.readableSp)
            Text(locationSourceAnnotated, Modifier.testTag("location-source-paragraph"), fontSize = 14.readableSp, lineHeight = 22.readableSp)

            val licenseState = L.text(if (license) "ui.expanded" else "ui.collapsed", k)
            val headerColor = MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { license = !license }
                    .semantics {
                        heading()
                        stateDescription = licenseState
                        if (license) collapse { license = false; true }
                        else expand { license = true; true }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val chevron = Path().apply {
                        if (license) {
                            moveTo(size.width * .25f, size.height * .375f)
                            lineTo(size.width * .5f, size.height * .625f)
                            lineTo(size.width * .75f, size.height * .375f)
                        } else {
                            moveTo(size.width * .375f, size.height * .25f)
                            lineTo(size.width * .625f, size.height * .5f)
                            lineTo(size.width * .375f, size.height * .75f)
                        }
                    }
                    drawPath(chevron, headerColor, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
                }
                Text(L.text("ui.open_source_license.ab00af", k), color = headerColor,
                    fontSize = 14.readableSp, fontWeight = FontWeight.Medium)
                HorizontalDivider(Modifier.weight(1f), color = headerColor)
            }
            if (license) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${L.text("app.name", k)} · Apache-2.0",
                        fontSize = 13.readableSp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = appLicenseText,
                                fontSize = 11.readableSp,
                                lineHeight = 16.readableSp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp).testTag("app-license-text")
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        "Khmer Calendar Engine · Apache-2.0 / MIT",
                        fontSize = 13.readableSp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = engineLicenseText,
                                fontSize = 11.readableSp,
                                lineHeight = 16.readableSp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp).testTag("engine-license-text")
                            )
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(L.text("ui.close.7df7dc", k)) } })

    urlDialogData?.let { (title, urls) ->
        val numericUrlText = remember(urls) {
            urls.mapIndexed { index, url -> "${index + 1}. $url" }.joinToString("\n")
        }
        CalendarAlertDialog(
            onDismissRequest = { urlDialogData = null },
            title = { Text(title, fontSize = 16.sp, lineHeight = 22.sp) },
            text = {
                SelectionContainer {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        urls.forEachIndexed { index, url ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    "${index + 1}.",
                                    fontSize = 14.readableSp,
                                    lineHeight = 20.readableSp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    url,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 14.readableSp,
                                    lineHeight = 20.readableSp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (copyToClipboard(context, title, numericUrlText)) {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, L.text("ui.url_copied", k), Toast.LENGTH_SHORT).show()
                        }
                        urlDialogData = null
                    } else Toast.makeText(context, L.text("ui.could_not_copy_urls", k), Toast.LENGTH_SHORT).show()
                }) {
                    Text(L.text("ui.copy", k))
                }
            },
            dismissButton = {
                TextButton(onClick = { urlDialogData = null }) {
                    Text(L.text("ui.close.7df7dc", k))
                }
            },
        )
    }
}

@Composable private fun EmptyEvents(k: Boolean) {
    Text(L.text("ui.no_matching_events_try_another_filter_or_search.57812b", k), Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun ArrowButton(next: Boolean, enabled: Boolean, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(32.dp).semantics { contentDescription = description }) {
        Text(if (next) "›" else "‹", fontSize = 18.sp, lineHeight = 18.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.offset(y = (-1.5).dp))
    }
}
@Composable private fun EventMark(kind: EventKind, color: Color, small: Boolean = false, sizeDp: Dp = if (small) 7.5.dp else 9.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp)) {
        val dim = size.minDimension
        when (kind) {
            EventKind.HOLIDAY -> {
                drawCircle(color = color, radius = dim * 0.44f, center = Offset(size.width / 2f, size.height / 2f))
            }
            EventKind.HOLY_DAY -> {
                val triWidth = dim * 0.86f
                val triHeight = triWidth * 0.866f
                val xLeft = (size.width - triWidth) / 2f
                val yTop = (size.height - triHeight) / 2f
                val path = Path().apply {
                    moveTo(size.width / 2f, yTop)
                    lineTo(xLeft + triWidth, yTop + triHeight)
                    lineTo(xLeft, yTop + triHeight)
                    close()
                }
                drawPath(path, color = color)
            }
            EventKind.OBSERVANCE -> {
                val side = dim * 0.80f
                drawRect(
                    color = color,
                    topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                    size = Size(side, side)
                )
            }
            EventKind.CUSTOM -> {
                val cx = size.width / 2f
                val cy = size.height / 2f + dim * 0.035f
                val outerR = dim * 0.48f
                val innerR = outerR * 0.44f
                val path = Path().apply {
                    for (i in 0 until 10) {
                        val angle = (-PI / 2.0 + i * PI / 5.0).toFloat()
                        val r = if (i % 2 == 0) outerR else innerR
                        val x = cx + r * cos(angle)
                        val y = cy + r * sin(angle)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(path, color = color)
            }
        }
    }
}
@Composable private fun Legend(kind: EventKind, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { EventMark(kind, color, small = false); Text(label, fontSize = 10.readableSp, lineHeight = 14.readableSp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun LearnMoreDialog(event: CalendarEvent, k: Boolean, onDismiss: () -> Unit) {
    val summary = remember(event.id, event.eventId, event.date, event.kind) {
        RecurringEvents.summaryForOccurrence(event)
    }
    val context = LocalContext.current
    CalendarBasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            Column(Modifier.fillMaxWidth().padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().testTag("learn-more-header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LightBulbIcon(Modifier.size(18.dp), color = MaterialTheme.colorScheme.primary)
                    Text(
                        L.text("ui.learn_more", k),
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 18.readableSp,
                        lineHeight = 26.readableSp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScrollbar(scrollState)
                        .verticalScroll(scrollState)
                        .padding(end = 10.dp)
                        .testTag("learn-more-scroll"),
                ) {
                    SelectionContainer {
                        Column {
                            Text(event.title(k), fontSize = 16.readableSp, lineHeight = 22.readableSp, fontWeight = FontWeight.Medium)
                            if (summary != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(summary.text(k), fontSize = 14.readableSp, lineHeight = 23.readableSp)
                                Spacer(Modifier.height(12.dp))
                                Text(summary.text(!k), fontSize = 14.readableSp, lineHeight = 23.readableSp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().testTag("learn-more-actions"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AskAiButton(k, Modifier.testTag("learn-more-ask-ai")) { launchOnlineSearch(context, event, k) }
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("learn-more-close")) { Text(L.text("ui.close.7df7dc", k)) }
                }
            }
        }
    }
}

@Composable internal fun AskAiButton(k: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier) {
        SearchIcon(Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(L.text("ui.ask_ai", k))
        Spacer(Modifier.width(5.dp))
        OpenInNewIcon(Modifier.size(14.dp), contentDescription = L.text("ui.opens_in_external_browser", k))
    }
}

@Composable
private fun LightBulbIcon(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val s = size.width / 24
        drawCircle(color, radius = 5.4f * s, center = Offset(12f * s, 9f * s), style = Stroke(width = 1.9f * s, cap = StrokeCap.Round))
        drawLine(color, Offset(9.9f * s, 15.4f * s), Offset(9.9f * s, 17f * s), 1.9f * s, StrokeCap.Round)
        drawLine(color, Offset(14.1f * s, 15.4f * s), Offset(14.1f * s, 17f * s), 1.9f * s, StrokeCap.Round)
        drawLine(color, Offset(10.3f * s, 19.2f * s), Offset(13.7f * s, 19.2f * s), 1.9f * s, StrokeCap.Round)
        drawLine(color, Offset(11f * s, 9f * s), Offset(13f * s, 9f * s), 1.5f * s, StrokeCap.Round)
    }
}

internal fun buildOnlineSearchQuery(
    event: CalendarEvent,
    k: Boolean,
    catalog: CalendarCatalog = RecurringEvents.catalog,
    knowledgeById: Map<String, KnowledgeEntry> = RecurringEvents.knowledgeById,
): String? {
    // Independent holiday public notes supply their own contextual question anchored by the full date.
    if (event.kind == EventKind.HOLIDAY && event.eventId == null && event.displayNote?.question != null) {
        return "${fullEventDateLabel(event.date, k)} — ${event.displayNote.question.text(k)}"
    }
    // Semantic, category-aware query: no raw dates, anniversary ordinals, or arrival clocks.
    val category = RecurringEvents.knowledgeForOccurrence(event, knowledgeById)?.category
    val baseNames = if (event.kind == EventKind.OBSERVANCE || event.eventId != null) {
        catalog.events.find { it.id == (event.eventId ?: event.id) }?.names
    } else {
        null
    }
    val normalize: (String) -> String = { it.replace(Regex("\\s+"), " ").trim() }
    return if (k) {
        val rawTitle = baseNames?.km ?: event.titleKm
        val title = normalize(rawTitle.replace(Regex("""\s*ខួបលើកទី\s*\{anniversary\}"""), "").replace("{anniversary}", ""))
        val suffix = when (category) {
            "unesco" -> "បេតិកភណ្ឌយូណេស្កូ ប្រវត្តិ"
            "national_history", "milestone" -> "ប្រវត្តិ សារៈសំខាន់"
            "royal" -> "ព្រះរាជពិធី ប្រវត្តិ"
            "lunar_buddhist", "cultural" -> "ប្រវត្តិ និងទំនៀមទម្លាប់"
            else -> "ប្រវត្តិ និងអត្ថន័យ"
        }
        if (title.isEmpty()) null else "$title $suffix"
    } else {
        val rawTitle = baseNames?.en ?: event.titleEn
        val title = normalize(rawTitle.replace(Regex("""\s*·\s*\{anniversary\}"""), "").replace("{anniversary}", ""))
        if (title.isEmpty()) return null
        val cambodiaSpecific = category in setOf("national_history", "royal", "unesco", "cultural", "lunar_buddhist", "milestone")
        val anchor = if (cambodiaSpecific) "Cambodia" else ""
        val suffix = when (category) {
            "unesco" -> "UNESCO heritage history"
            "national_history", "milestone" -> "history and significance"
            "royal" -> "royal ceremony history"
            "lunar_buddhist", "cultural" -> "tradition and history"
            else -> "history and significance"
        }
        listOf(title, anchor, suffix).filter { it.isNotBlank() }.joinToString(" ")
    }
}

/** Opens the search in a full-screen browser Custom Tab forced to Google AI (Gemini) mode; never opens a network connection inside this app. */
private fun launchOnlineSearch(context: Context, event: CalendarEvent, k: Boolean) {
    val query = buildOnlineSearchQuery(event, k) ?: return
    launchAiSearch(context, query, k)
}

internal fun launchAiSearch(context: Context, query: String, k: Boolean) {
    val searchUri = "https://www.google.com/search".toUri()
        .buildUpon()
        .appendQueryParameter("q", query)
        .appendQueryParameter("hl", if (k) "km" else "en") // Enforce the app's selected language for the UI and the AI summary.
        .appendQueryParameter("udm", "50")
        .build()
    val customTabsIntent = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setShareState(CustomTabsIntent.SHARE_STATE_ON)
        .build()
    if (context !is android.app.Activity) {
        customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        customTabsIntent.launchUrl(context, searchUri)
    } catch (e: Exception) {
        try {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(fallbackIntent)
        } catch (ex: Exception) {
            Toast.makeText(context, L.text("ui.no_browser_or_search_app", k), Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun OpenInNewIcon(modifier: Modifier = Modifier, color: Color = LocalContentColor.current, contentDescription: String? = null) {
    Canvas(modifier.semantics { contentDescription?.let { this.contentDescription = it } }) {
        val s = size.width / 24
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), 1.9f * s, StrokeCap.Round)
        line(4f, 11f, 4f, 20f)
        line(4f, 20f, 13f, 20f)
        line(10.5f, 13.5f, 19.2f, 4.8f)
        line(13.6f, 4.8f, 19.2f, 4.8f)
        line(19.2f, 4.8f, 19.2f, 10.4f)
    }
}

@Composable
private fun SearchRightHandleIcon(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val scale = size.width / 24
        drawCircle(color, radius = 6.2f * scale, center = Offset(10.2f * scale, 10.2f * scale), style = Stroke(width = 2.5f * scale, cap = StrokeCap.Round))
        drawLine(color, Offset(14.58f * scale, 14.58f * scale), Offset(19.5f * scale, 19.5f * scale), strokeWidth = 2.5f * scale, cap = StrokeCap.Round)
    }
}

@Composable
private fun SearchIcon(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val scale = size.width / 24
        drawCircle(color, radius = 6.2f * scale, center = Offset(13.8f * scale, 10.2f * scale), style = Stroke(width = 1.9f * scale, cap = StrokeCap.Round))
        drawLine(color, Offset(9.42f * scale, 14.58f * scale), Offset(4.5f * scale, 19.5f * scale), strokeWidth = 1.9f * scale, cap = StrokeCap.Round)
    }
}

/** Small original vector marks, with no icon font or image download. */
@Composable private fun AppIcon(index: Int, color: Color = LocalContentColor.current) {
    Canvas(Modifier.size(22.dp)) {
        val scale = size.width / 24
        fun line(x: Float, y: Float, x2: Float, y2: Float) = drawLine(color, Offset(x * scale, y * scale), Offset(x2 * scale, y2 * scale), 1.7f * scale, StrokeCap.Round)
        when (index) {
            0 -> {
                drawRoundRect(color, Offset(3 * scale, 5 * scale), Size(18 * scale, 16 * scale), CornerRadius(3 * scale), style = Stroke(1.7f * scale))
                line(3f, 10f, 21f, 10f); line(8f, 3f, 8f, 7f); line(16f, 3f, 16f, 7f)
                drawCircle(color, 1.5f * scale, Offset(8 * scale, 15 * scale)); line(13f, 15f, 17f, 15f)
            }
            1 -> { for (y in listOf(6f, 12f, 18f)) { drawCircle(color, 1.3f * scale, Offset(4 * scale, y * scale)); line(9f, y, 21f, y) } }
            else -> {
                line(4f, 6f, 20f, 6f); line(4f, 12f, 20f, 12f); line(4f, 18f, 20f, 18f)
                drawCircle(color, 2.8f * scale, Offset(9 * scale, 6 * scale)); drawCircle(color, 2.8f * scale, Offset(16 * scale, 12 * scale)); drawCircle(color, 2.8f * scale, Offset(9 * scale, 18 * scale))
            }
        }
    }
}
