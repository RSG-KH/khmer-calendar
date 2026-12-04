// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar.data

import com.rsgkh.calendar.domain.EventRepeat
import com.rsgkh.calendar.domain.KhmerCalendar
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

data class CancelledLeave(
    val citationEn: String?,
    val citationKm: String?,
    val displayNote: PublicHolidayNote? = null,
)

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
    val displayNote: PublicHolidayNote? = null,
    val cancelledLeave: CancelledLeave? = null,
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

    private fun eventDates(event: CatalogEvent, year: Int): Map<LocalDate, Pair<DateBasis, List<String>>> {
        val dateEntries = linkedMapOf<LocalDate, Pair<DateBasis, List<String>>>()
        val yearPrefix = "$year-"
        for (dateStr in event.dates.orEmpty()) {
            if (dateStr.startsWith(yearPrefix)) {
                dateEntries[LocalDate.parse(dateStr)] = DateBasis.RECORDED to event.sourceIds
            }
        }

        val rule = event.rule ?: return dateEntries
        val eventOverrides = overridesByEvent[event.id].orEmpty()
        val anchorStart = maxOf(KhmerCalendar.engine.minYear, year - 2)
        val anchorEnd = minOf(KhmerCalendar.engine.maxYear, year + 2)
        val anchors = sortedSetOf<Int>()
        for (a in anchorStart..anchorEnd) {
            if (a in rule.fromYear..rule.throughYear) anchors.add(a)
        }
        for ((anchorYear, ov) in eventOverrides) {
            if (anchorYear in rule.fromYear..rule.throughYear && ov.dates.any { it.startsWith(yearPrefix) }) {
                anchors.add(anchorYear)
            }
        }
        if (anchors.isEmpty()) return dateEntries

        val origDate = if (event.kind == "historical" && event.originalDate != null) LocalDate.parse(event.originalDate) else null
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
                val sourceId = occ.sourceId
                if (occ.basis == "source_override" && !sourceId.isNullOrEmpty()) {
                    val occSources = if (event.id == "khmer_new_year_1") {
                        (event.sourceIds + sourceId).distinct()
                    } else {
                        listOf(sourceId)
                    }
                    dateEntries[date] = DateBasis.CORRECTED to occSources
                } else if (!dateEntries.containsKey(date)) {
                    dateEntries[date] = DateBasis.CALCULATED to event.sourceIds
                }
            }
        }
        return dateEntries
    }

    fun buildYear(year: Int): List<CalendarEvent> {
        val events = mutableListOf<CalendarEvent>()

        // 1. Catalog events (recorded dates, recurrences, and source-backed overrides)
        for (event in catalog.events) {
            for ((date, detail) in eventDates(event, year)) {
                val (basis, baseSources) = detail
                val display = occurrencePresentation(event.id, event.names, event.anniversaryBase, year, date, arrivalsByYear)
                val sourceIds = if (display.arrivalSourceIds.isNotEmpty()) {
                    (baseSources + display.arrivalSourceIds).distinct()
                } else {
                    baseSources
                }
                events.add(
                    CalendarEvent(
                        id = event.id,
                        date = date,
                        titleKm = display.km,
                        titleEn = display.en,
                        kind = EventKind.OBSERVANCE,
                        basis = basis,
                        anniversaryBase = event.anniversaryBase,
                        sourceIds = sourceIds,
                        eventId = event.id,
                    )
                )
            }
        }

        // 2. Official public holiday calendars (2016–2027); only active leave overlays cultural occurrences.
        val holidayCalendar = holidayCalendars[year]
        if (holidayCalendar != null) {
            for (h in holidayCalendar.holidays) {
                if (h.status != "active" && h.status != "cancelled") continue
                val (url, citationEn, citationKm) = getSourceInfo(h.sourceIds)
                val displayNote = (h.noteId?.let { catalog.holidayNotes[it] } as? CatalogHolidayNote.Public)?.note
                val targetEventId = h.eventId ?: h.id
                val linked = eventsMap[targetEventId]

                for (dateStr in h.dates) {
                    val date = LocalDate.parse(dateStr)
                    if (h.status == "cancelled") {
                        val obsIdx = if (h.eventId != null) {
                            events.indexOfFirst { it.kind == EventKind.OBSERVANCE && it.eventId == h.eventId && it.date == date }
                        } else -1
                        if (obsIdx >= 0) {
                            events[obsIdx] = events[obsIdx].copy(
                                cancelledLeave = CancelledLeave(citationEn, citationKm, displayNote)
                            )
                        }
                        continue
                    }
                    val display = occurrencePresentation(targetEventId, h.names, linked?.anniversaryBase, year, date, arrivalsByYear)
                    val existingIndex = events.indexOfFirst { it.date == date && it.id == h.id }
                        .takeIf { it >= 0 }
                        ?: h.eventId?.let { linkedId -> events.indexOfFirst { it.date == date && it.eventId == linkedId } }
                        ?: -1
                    if (existingIndex >= 0) {
                        val existing = events[existingIndex]
                        events[existingIndex] = existing.copy(
                            kind = EventKind.HOLIDAY,
                            basis = DateBasis.OFFICIAL,
                            displayNote = displayNote,
                            titleKm = display.km.ifBlank { existing.titleKm },
                            titleEn = display.en.ifBlank { existing.titleEn },
                            anniversaryBase = existing.anniversaryBase ?: linked?.anniversaryBase,
                            sourceIds = (existing.sourceIds + h.sourceIds + display.arrivalSourceIds).distinct(),
                            officialSourceUrl = url ?: existing.officialSourceUrl,
                            citation = citationEn ?: existing.citation,
                            citationEn = citationEn ?: existing.citationEn,
                            citationKm = citationKm ?: existing.citationKm,
                            eventId = existing.eventId ?: h.eventId,
                        )
                    } else {
                        events.add(
                            CalendarEvent(
                                id = h.id,
                                date = date,
                                titleKm = display.km,
                                titleEn = display.en,
                                kind = EventKind.HOLIDAY,
                                anniversaryBase = linked?.anniversaryBase,
                                basis = DateBasis.OFFICIAL,
                                officialSourceUrl = url,
                                citation = citationEn,
                                citationEn = citationEn,
                                citationKm = citationKm,
                                displayNote = displayNote,
                                sourceIds = (h.sourceIds + display.arrivalSourceIds).distinct(),
                                eventId = h.eventId,
                            )
                        )
                    }
                }
            }
        }

        // 3. Buddhist Holy Days (Thngai Sil)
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

    internal fun evaluateCatalog(catalog: CalendarCatalog, year: Int): List<CalendarEvent> =
        CatalogRepository(catalog).buildYear(year)

    fun forMonth(month: YearMonth): List<CalendarEvent> =
        forYear(month.year).filter { it.date.month == month.month }

    fun forDate(date: LocalDate): List<CalendarEvent> =
        forYear(date.year).filter { it.date == date }

    @Synchronized fun forYear(year: Int): List<CalendarEvent> {
        require(year in coveredYears) { "Supported years: 1800–2200." }
        return cache.getOrPut(year) { defaultRepository.buildYear(year) }
    }
}
