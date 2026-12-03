// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar.data

import com.rsgkh.calendar.domain.EventRepeat
import com.rsgkh.calendar.domain.KhmerCalendar
import com.rsgkh.calendar.domain.khmerNumber
import com.rsgkh.calendar.domain.toLocalDate
import com.rsgkh.calendar.engine.EventDateOverride
import com.rsgkh.calendar.engine.GregorianDate
import com.rsgkh.calendar.i18n.L
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class EventKind { HOLIDAY, OBSERVANCE, HOLY_DAY, CUSTOM }

/** Stable personal ties keep saved order; untimed personal events follow timed ones. */
val calendarEventOrder: Comparator<CalendarEvent> = compareBy<CalendarEvent> { it.date }
    .thenBy { when (it.kind) { EventKind.CUSTOM -> 0; EventKind.HOLIDAY -> 1; EventKind.OBSERVANCE -> 2; EventKind.HOLY_DAY -> 3 } }
    .thenBy { if (it.kind == EventKind.CUSTOM) it.time ?: LocalTime.MAX else LocalTime.MIN }
    .thenBy { if (it.kind == EventKind.CUSTOM) "" else it.id }
enum class DateBasis {
    OFFICIAL,
    CALCULATED,
    CORRECTED,
    RECORDED,
    KHMER_LUNAR,
    USER;
}

data class CalendarEvent(
    val id: String,
    val date: LocalDate,
    val titleKm: String,
    val titleEn: String,
    val kind: EventKind,
    val basis: DateBasis,
    val time: LocalTime? = null,
    val notes: String = "",
    val officialSourceUrl: String? = null,
    val citation: String? = null,
    val citationEn: String? = null,
    val citationKm: String? = null,
    val sourceIds: List<String> = emptyList(),
    val customSeriesId: String? = null,
    val repeat: EventRepeat? = null,
    val anniversaryBase: Int? = null,
    val instant: Instant? = null,
    val eventId: String? = null,
) {
    fun title(khmer: Boolean) = if (khmer) titleKm else titleEn
    val key get() = "$id:$date"
}

data class SourceInfo(
    val url: String?,
    val citationEn: String?,
    val citationKm: String?,
)

internal class CatalogRepository(private val catalog: CalendarCatalog) {
    private val sourcesMap: Map<String, CatalogSource> = catalog.sources.associateBy { it.id }
    private val eventsMap: Map<String, CatalogEvent> = catalog.events.associateBy { it.id }
    private val staticEvents: List<CatalogEvent> = catalog.events.filter { !it.dates.isNullOrEmpty() }
    private val recurrenceEvents: List<CatalogEvent> = catalog.events.filter { it.rule != null }
    private val holidayCalendars: Map<Int, CatalogHolidayCalendar> = catalog.holidayCalendars.associateBy { it.year }
    private val overridesByEvent: Map<String, Map<Int, CatalogOverride>> =
        catalog.overrides.groupBy { it.eventId }.mapValues { (_, list) -> list.associateBy { it.year } }
    private val arrivalsByYear: Map<Int, CatalogNewYearArrival> =
        catalog.newYearArrivals.filter { it.status == "evidenced" && it.role == "traditional_arrival" && it.localTime != null }
            .associateBy { it.year }

    private fun getSourceInfo(sourceIds: List<String>): SourceInfo {
        val sources = sourceIds.mapNotNull { sourcesMap[it] }
        val govSources = sources.filter { it.kind == "government" }
        if (govSources.isEmpty()) {
            return SourceInfo(url = null, citationEn = null, citationKm = null)
        }
        val withUrl = govSources.firstOrNull { !it.url.isNullOrBlank() }
        val withRef = govSources.firstOrNull { !it.reference.isNullOrBlank() || !it.referenceKm.isNullOrBlank() }
        val primary = withRef ?: govSources.first()

        val url = withUrl?.url ?: primary.url
        val citationEn = primary.reference ?: primary.title
        val citationKm = primary.referenceKm ?: primary.reference ?: primary.title
        return SourceInfo(url = url, citationEn = citationEn, citationKm = citationKm)
    }

    private fun formatEventNamesForYear(event: CatalogEvent, year: Int): CatalogNames {
        val base = event.anniversaryBase
        var names = if (base != null) {
            val anniversary = year - base
            CatalogNames(
                en = event.names.en.replace("{anniversary}", "$anniversary${ordinalSuffix(anniversary)}"),
                km = event.names.km.replace("{anniversary}", khmerNumber(anniversary)),
            )
        } else {
            event.names
        }
        if (event.id == "khmer_new_year_1") {
            val arrival = resolveNewYearArrival(year, arrivalsByYear)
            names = CatalogNames(
                en = "${names.en} ${arrival.titleEn}",
                km = "${names.km} ${arrival.titleKm}",
            )
        }
        return names
    }

    private fun formatHolidayNames(h: CatalogHoliday, year: Int, includeArrival: Boolean): CatalogNames {
        var km = h.names.km
        var en = h.names.en
        if (km.contains("{anniversary}") || en.contains("{anniversary}")) {
            val ev = eventsMap[h.eventId ?: h.id]
            val base = ev?.anniversaryBase
            if (base != null) {
                val anniversary = year - base
                km = km.replace("{anniversary}", khmerNumber(anniversary))
                en = en.replace("{anniversary}", "$anniversary${ordinalSuffix(anniversary)}")
            }
        }
        if (includeArrival && (h.eventId == "khmer_new_year_1" || h.id == "khmer_new_year_1")) {
            val arrival = resolveNewYearArrival(year, arrivalsByYear)
            km = "$km ${arrival.titleKm}"
            en = "$en ${arrival.titleEn}"
        }
        return CatalogNames(en = en, km = km)
    }

    fun buildYear(year: Int): List<CalendarEvent> {
        val events = mutableListOf<CalendarEvent>()

        // 1. Static date-backed events (Chinese festivals & UNESCO milestones)
        for (event in staticEvents) {
            val dates = event.dates ?: continue
            for (dateStr in dates) {
                if (!dateStr.startsWith("$year-")) continue
                val date = LocalDate.parse(dateStr)
                events.add(
                    CalendarEvent(
                        id = event.id,
                        date = date,
                        titleKm = event.names.km,
                        titleEn = event.names.en,
                        kind = EventKind.OBSERVANCE,
                        basis = DateBasis.RECORDED,
                        anniversaryBase = event.anniversaryBase,
                        sourceIds = event.sourceIds,
                        eventId = event.id,
                    )
                )
            }
        }

        // 2. Recurring events evaluated across anchor window [year - 2 .. year + 2] + overrides landing in year
        val anchorStart = maxOf(KhmerCalendar.engine.minYear, year - 2)
        val anchorEnd = minOf(KhmerCalendar.engine.maxYear, year + 2)
        val arrivalForYear by lazy { resolveNewYearArrival(year, arrivalsByYear) }

        for (event in recurrenceEvents) {
            val rule = event.rule ?: continue
            val eventOverrides = overridesByEvent[event.id].orEmpty()
            val anchors = sortedSetOf<Int>()
            for (a in anchorStart..anchorEnd) {
                if (a in rule.fromYear..rule.throughYear) anchors.add(a)
            }
            for ((anchorYear, ov) in eventOverrides) {
                if (anchorYear in rule.fromYear..rule.throughYear && ov.dates.any { it.startsWith("$year-") }) {
                    anchors.add(anchorYear)
                }
            }
            if (anchors.isEmpty()) continue

            val origDate = if (event.kind == "historical" && event.originalDate != null) LocalDate.parse(event.originalDate) else null
            val dateEntries = linkedMapOf<LocalDate, Pair<DateBasis, List<String>>>()
            for (anchor in anchors) {
                val override = eventOverrides[anchor]
                val replacement = override?.let { o ->
                    EventDateOverride(
                        o.eventId,
                        anchor,
                        o.dates.map { iso ->
                            val parts = iso.split('-').map { it.toInt() }
                            GregorianDate(parts[0], parts[1], parts[2])
                        }.toTypedArray(),
                        o.sourceId,
                        o.reason,
                    )
                }
                val occurrences = KhmerCalendar.engine.evaluateRule(anchor, rule, replacement)
                for (occ in occurrences) {
                    if (occ.date.year != year) continue
                    val date = LocalDate.of(occ.date.year, occ.date.month, occ.date.day)
                    if (origDate != null && date < origDate) continue
                    val isCorrected = occ.basis == "source_override"
                    if (isCorrected || !dateEntries.containsKey(date)) {
                        val occSources = if (isCorrected && !occ.sourceId.isNullOrEmpty()) listOf(occ.sourceId!!) else event.sourceIds
                        dateEntries[date] = (if (isCorrected) DateBasis.CORRECTED else DateBasis.CALCULATED) to occSources
                    }
                }
            }
            if (dateEntries.isEmpty()) continue

            val names = formatEventNamesForYear(event, year)
            for ((date, pair) in dateEntries) {
                val (basis, baseSources) = pair
                val sourceIds = if (event.id == "khmer_new_year_1") {
                    (baseSources + arrivalForYear.sourceIds).distinct()
                } else {
                    baseSources
                }
                events.add(
                    CalendarEvent(
                        id = event.id,
                        date = date,
                        titleKm = names.km,
                        titleEn = names.en,
                        kind = EventKind.OBSERVANCE,
                        basis = basis,
                        anniversaryBase = event.anniversaryBase,
                        sourceIds = sourceIds,
                        eventId = event.id,
                    )
                )
            }
        }

        // 3. Official public holiday calendars (2016–2027)
        val holidayCalendar = holidayCalendars[year]
        if (holidayCalendar != null) {
            val newYearStartDate by lazy { KhmerCalendar.engine.newYear(year).start.toLocalDate() }
            for (h in holidayCalendar.holidays) {
                if (h.status != "active") continue
                val (url, citationEn, citationKm) = getSourceInfo(h.sourceIds)
                val candidateIds = setOfNotNull(h.id, h.eventId)
                val isNewYearDay1 = h.eventId == "khmer_new_year_1" || h.id == "khmer_new_year_1"

                for (dateStr in h.dates) {
                    val date = LocalDate.parse(dateStr)
                    val includeArrival = isNewYearDay1 && date == newYearStartDate
                    val holidayNames = formatHolidayNames(h, year, includeArrival)
                    val existingIndex = events.indexOfFirst { it.date == date && it.id in candidateIds }
                    if (existingIndex >= 0) {
                        val existing = events[existingIndex]
                        events[existingIndex] = existing.copy(
                            kind = EventKind.HOLIDAY,
                            basis = DateBasis.OFFICIAL,
                            titleKm = holidayNames.km.ifBlank { existing.titleKm },
                            titleEn = holidayNames.en.ifBlank { existing.titleEn },
                            anniversaryBase = existing.anniversaryBase ?: eventsMap[h.eventId ?: h.id]?.anniversaryBase,
                            sourceIds = (existing.sourceIds + h.sourceIds).distinct(),
                            officialSourceUrl = url ?: existing.officialSourceUrl,
                            citation = citationEn ?: existing.citation,
                            citationEn = citationEn ?: existing.citationEn,
                            citationKm = citationKm ?: existing.citationKm,
                            eventId = h.eventId ?: existing.eventId ?: existing.id,
                        )
                    } else {
                        val holidaySources = if (includeArrival) {
                            (h.sourceIds + resolveNewYearArrival(year, arrivalsByYear).sourceIds).distinct()
                        } else {
                            h.sourceIds
                        }
                        events.add(
                            CalendarEvent(
                                id = h.id,
                                date = date,
                                titleKm = holidayNames.km,
                                titleEn = holidayNames.en,
                                kind = EventKind.HOLIDAY,
                                anniversaryBase = eventsMap[h.eventId ?: h.id]?.anniversaryBase,
                                basis = DateBasis.OFFICIAL,
                                officialSourceUrl = url,
                                citation = citationEn,
                                citationEn = citationEn,
                                citationKm = citationKm,
                                sourceIds = holidaySources,
                                eventId = h.eventId,
                            )
                        )
                    }
                }
            }
        }

        // 4. Buddhist Holy Days (Thngai Sil)
        val holyDays = generateSequence(LocalDate.of(year, 1, 1)) { it.plusDays(1) }
            .takeWhile { it.year == year }
            .filter { KhmerCalendar.fromGregorian(it).isHolyDay }
        for (date in holyDays) {
            events.add(
                CalendarEvent(
                    id = "sil",
                    date = date,
                    titleKm = L.text("event.holy_day", true),
                    titleEn = L.text("event.holy_day", false),
                    kind = EventKind.HOLY_DAY,
                    basis = DateBasis.KHMER_LUNAR,
                )
            )
        }

        return events.sortedWith(calendarEventOrder)
    }
}

object EventRepository {
    val coveredYears = 1800..2200
    private val cache = object : LinkedHashMap<Int, List<CalendarEvent>>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, List<CalendarEvent>>?) = size > 12
    }

    private val defaultRepository by lazy { CatalogRepository(RecurringEvents.catalog) }

    /** Reset retained years between cache and concurrency regression tests. */
    @Synchronized internal fun clearCache() {
        cache.clear()
    }

    fun forMonth(month: YearMonth): List<CalendarEvent> =
        forYear(month.year).filter { it.date.month == month.month }

    fun forDate(date: LocalDate): List<CalendarEvent> =
        forYear(date.year).filter { it.date == date }

    @Synchronized fun forYear(year: Int): List<CalendarEvent> {
        require(year in coveredYears) { "Supported years: 1800–2200." }
        return cache.getOrPut(year) { defaultRepository.buildYear(year) }
    }
}
