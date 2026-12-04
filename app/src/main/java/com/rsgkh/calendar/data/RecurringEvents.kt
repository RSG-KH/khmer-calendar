// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar.data

import com.rsgkh.calendar.domain.KhmerCalendar
import com.rsgkh.calendar.domain.khmerNumber
import com.rsgkh.calendar.domain.toLocalDate
import com.rsgkh.calendar.engine.RecurrenceRule
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

data class CatalogNames(
    val en: String,
    val km: String,
)

data class CatalogSource(
    val id: String,
    val kind: String,
    val title: String,
    val publisher: String,
    val url: String? = null,
    val reference: String? = null,
    val referenceKm: String? = null,
    val publishedOn: String? = null,
    val notes: String? = null,
)

data class KnowledgeEntry(
    val id: String,
    val category: String,
    val summaryKm: String,
    val summaryEn: String,
)

data class LocalizedText(
    val km: String,
    val en: String,
) {
    fun text(khmer: Boolean): String = if (khmer) km else en
}

data class PublicHolidayNote(
    val km: String,
    val en: String,
    val question: LocalizedText? = null,
)

sealed interface CatalogHolidayNote {
    data class Editorial(val text: String) : CatalogHolidayNote
    data class Public(val note: PublicHolidayNote) : CatalogHolidayNote
}

data class OccurrencePresentation(
    val en: String,
    val km: String,
    val arrivalSourceIds: List<String>,
)

data class CatalogEvent(
    val id: String,
    val kind: String,
    val names: CatalogNames,
    val sourceIds: List<String>,
    val description: CatalogNames? = null,
    val originalDate: String? = null,
    val dates: List<String>? = null,
    val rule: RecurrenceRule? = null,
    val anniversaryBase: Int? = null,
)

data class CatalogHoliday(
    val id: String,
    val names: CatalogNames,
    val dates: List<String>,
    val status: String,
    val sourceIds: List<String>,
    val eventId: String? = null,
    val note: String? = null,
    val noteId: String? = null,
)

data class CatalogHolidayCalendar(
    val year: Int,
    val coverage: String,
    val sourceIds: List<String>,
    val holidays: List<CatalogHoliday>,
)

data class CatalogOverride(
    val eventId: String,
    val year: Int,
    val dates: List<String>,
    val sourceId: String,
    val reason: String,
)

data class CatalogNewYearArrival(
    val year: Int,
    val localDate: String? = null,
    val localTime: String? = null,
    val minuteOfDay: Int? = null,
    val second: Int? = null,
    val status: String,
    val grade: String? = null,
    val sourceIds: List<String>,
    val precision: String? = null,
    val interpretedZone: String? = null,
    val interpretedOffset: String? = null,
    val zoneStated: Boolean = false,
    val zoneBasis: String? = null,
    val role: String? = null,
    val retrieved: String? = null,
    val disputeReason: String? = null,
)

data class ParsedArrivalClock(
    val minuteOfDay: Int,
    val second: Int?,
    val precision: String,
)

internal fun parseArrivalClock(localTime: String): ParsedArrivalClock? {
    val match = Regex("""^([01]\d|2[0-3]):([0-5]\d)(?::([0-5]\d))?$""").matchEntire(localTime) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    val secondStr = match.groupValues[3]
    val second = if (secondStr.isNotEmpty()) secondStr.toInt() else null
    val precision = if (second != null) "second" else "minute"
    return ParsedArrivalClock(hour * 60 + minute, second, precision)
}

data class CalendarCatalog(
    val schemaVersion: Int,
    val dataVersion: String,
    val sources: List<CatalogSource>,
    val events: List<CatalogEvent>,
    val holidayCalendars: List<CatalogHolidayCalendar>,
    val holidayNotes: Map<String, CatalogHolidayNote> = emptyMap(),
    val overrides: List<CatalogOverride>,
    val newYearArrivals: List<CatalogNewYearArrival> = emptyList(),
)

data class NewYearArrivalDisplay(
    val localDate: LocalDate?,
    val hour24: Int,
    val minute: Int,
    val second: Int?,
    val isOfficial: Boolean,
    val titleKm: String,
    val titleEn: String,
    val sourceIds: List<String>,
)

fun getKhmerPeriod(hour24: Int, minute: Int): String = when {
    hour24 < 3 -> "រំលងអធ្រាត្រ"
    hour24 < 12 -> "ព្រឹក"
    hour24 == 12 && minute == 0 -> "ថ្ងៃត្រង់"
    hour24 < 15 -> "រសៀល"
    hour24 < 20 -> "ល្ងាច"
    else -> "យប់"
}

fun String.toKhmerNumerals(): String =
    map { if (it in '0'..'9') '០' + (it - '0') else it }.joinToString("")

fun formatNewYearArrivalTime(
    hour24: Int,
    minute: Int,
    second: Int? = null,
    isOfficial: Boolean,
    isKhmer: Boolean
): String {
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    return if (isKhmer) {
        val period = getKhmerPeriod(hour24, minute)
        val status = if (isOfficial) "(ម៉ោងផ្លូវការ)" else "(ម៉ោងប៉ាន់ស្មាន)"
        val timeDigits = if (second != null) {
            "%02d:%02d:%02d".format(Locale.ROOT, hour12, minute, second)
        } else {
            "%02d:%02d".format(Locale.ROOT, hour12, minute)
        }.toKhmerNumerals()
        "ម៉ោង $timeDigits $period $status"
    } else {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val status = if (isOfficial) "(Official time)" else "(Estimated time)"
        val timeStr = if (second != null) {
            "%d:%02d:%02d %s".format(Locale.ROOT, hour12, minute, second, amPm)
        } else {
            "%d:%02d %s".format(Locale.ROOT, hour12, minute, amPm)
        }
        "$timeStr $status"
    }
}

fun resolveNewYearArrival(
    year: Int,
    arrivalsByYear: Map<Int, CatalogNewYearArrival> = RecurringEvents.newYearArrivalsByYear,
): NewYearArrivalDisplay {
    val record = arrivalsByYear[year]
    if (record != null && record.status == "evidenced" && record.role == "traditional_arrival" &&
        record.localDate != null && record.localTime != null
    ) {
        val parsed = parseArrivalClock(record.localTime)
        if (parsed != null) {
            val minuteOfDay = record.minuteOfDay ?: parsed.minuteOfDay
            val hour24 = minuteOfDay / 60
            val minute = minuteOfDay % 60
            val second = record.second ?: parsed.second
            return NewYearArrivalDisplay(
                localDate = LocalDate.parse(record.localDate),
                hour24 = hour24,
                minute = minute,
                second = second,
                isOfficial = true,
                titleKm = formatNewYearArrivalTime(hour24, minute, second, isOfficial = true, isKhmer = true),
                titleEn = formatNewYearArrivalTime(hour24, minute, second, isOfficial = true, isKhmer = false),
                sourceIds = record.sourceIds,
            )
        }
    }
    val celebration = KhmerCalendar.engine.newYear(year)
    val arrival = celebration.arrivalEstimate
    val hour24 = arrival.hour
    val minute = arrival.minute
    return NewYearArrivalDisplay(
        localDate = celebration.start.toLocalDate(),
        hour24 = hour24,
        minute = minute,
        second = null,
        isOfficial = false,
        titleKm = formatNewYearArrivalTime(hour24, minute, null, isOfficial = false, isKhmer = true),
        titleEn = formatNewYearArrivalTime(hour24, minute, null, isOfficial = false, isKhmer = false),
        sourceIds = emptyList(),
    )
}

internal fun ordinalSuffix(n: Int): String {
    val hundredRem = n % 100
    val tenRem = n % 10
    if (hundredRem in 11..13) return "th"
    return when (tenRem) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
}

internal fun occurrencePresentation(
    eventId: String,
    names: CatalogNames,
    anniversaryBase: Int?,
    year: Int,
    date: LocalDate,
    arrivalsByYear: Map<Int, CatalogNewYearArrival> = RecurringEvents.newYearArrivalsByYear,
): OccurrencePresentation {
    var en = names.en
    var km = names.km
    if (anniversaryBase != null) {
        val anniversary = year - anniversaryBase
        en = en.replace("{anniversary}", "$anniversary${ordinalSuffix(anniversary)}")
        km = km.replace("{anniversary}", khmerNumber(anniversary))
    }
    if (eventId == "khmer_new_year_1") {
        val arrival = resolveNewYearArrival(year, arrivalsByYear)
        if (date == arrival.localDate) {
            return OccurrencePresentation(
                en = if (en.isNotEmpty()) "$en ${arrival.titleEn}" else arrival.titleEn,
                km = if (km.isNotEmpty()) "$km ${arrival.titleKm}" else arrival.titleKm,
                arrivalSourceIds = arrival.sourceIds,
            )
        }
    }
    return OccurrencePresentation(en = en, km = km, arrivalSourceIds = emptyList())
}

/** Evaluates canonical Schema v4 recurrence rules dynamically for 1800–2200. */
internal object RecurringEvents {
    val catalog: CalendarCatalog by lazy { parseCatalog() }
    val newYearArrivalsByYear: Map<Int, CatalogNewYearArrival> by lazy {
        catalog.newYearArrivals.filter { it.status == "evidenced" && it.role == "traditional_arrival" && it.localTime != null }
            .associateBy { it.year }
    }
    val recurrenceEvents: List<CatalogEvent> by lazy { catalog.events.filter { it.rule != null } }
    val rules: List<RecurrenceRule> by lazy { recurrenceEvents.mapNotNull { it.rule } }
    private val rawKnowledgeText: String by lazy {
        val stream = checkNotNull(RecurringEvents::class.java.getResourceAsStream("/event-knowledge.json")) {
            "event-knowledge.json is missing from the bundled resources"
        }
        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
    val knowledgeById: Map<String, KnowledgeEntry> by lazy { parseKnowledgeText(rawKnowledgeText) }
    val holidaySummaries: Map<String, LocalizedText> by lazy { parseHolidaySummariesText(rawKnowledgeText, catalog) }

    private fun optJsonString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.opt(key) as? String
            ?: throw IllegalArgumentException("Expected JSON string for '$key'.")
    }

    private fun requireJsonString(obj: JSONObject, key: String): String =
        obj.opt(key) as? String
            ?: throw IllegalArgumentException("Expected JSON string for '$key'.")

    private fun optNonBlank(obj: JSONObject, key: String): String? =
        optJsonString(obj, key)?.takeIf { it.isNotBlank() }

    private fun parseNames(obj: JSONObject): CatalogNames =
        CatalogNames(en = requireJsonString(obj, "en"), km = requireJsonString(obj, "km"))

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { idx ->
            arr.opt(idx) as? String
                ?: throw IllegalArgumentException("Expected JSON string at index $idx.")
        }
    }

    internal fun parseRule(obj: JSONObject, eventId: String): RecurrenceRule {
        val type = requireJsonString(obj, "type")
        val defaultMonthDay = if (type.startsWith("new_year_") || type == "chinese_festival") 1 else 0
        val month = obj.optInt("month", defaultMonthDay)
        val day = obj.optInt("day", defaultMonthDay)
        val waxing = obj.optBoolean("waxing", true)
        val offset = obj.optInt("offset", 0)
        val duration = obj.optInt("duration", 1)
        val fromYear = obj.optInt("fromYear", 1800)
        val throughYear = obj.optInt("throughYear", 2200)
        val monthPolicy = optNonBlank(obj, "monthPolicy") ?: "exact"
        val occurrence = obj.optInt("occurrence", 1)
        return RecurrenceRule(
            id = eventId,
            type = type,
            month = month,
            day = day,
            waxing = waxing,
            offset = offset,
            duration = duration,
            fromYear = fromYear,
            throughYear = throughYear,
            monthPolicy = monthPolicy,
            occurrence = occurrence,
        )
    }

    private fun parseHoliday(
        obj: JSONObject,
        parentSourceIds: List<String>,
        eventsById: Map<String, CatalogEvent>,
        holidayNotes: Map<String, CatalogHolidayNote>,
    ): CatalogHoliday {
        val id = requireJsonString(obj, "id")
        val eventId = optNonBlank(obj, "eventId")
        val names = if (obj.has("names") && !obj.isNull("names")) {
            val namesObj = obj.optJSONObject("names")
                ?: throw IllegalArgumentException("Invalid names on holiday $id.")
            parseNames(namesObj)
        } else {
            eventId?.let { eventsById[it]?.names }
                ?: error("Holiday $id is missing names and valid eventId")
        }
        val sourceIds = if (obj.has("sourceIds") && !obj.isNull("sourceIds")) {
            parseStringList(obj.getJSONArray("sourceIds"))
        } else {
            parentSourceIds
        }
        val noteId = if (obj.has("noteId") && !obj.isNull("noteId")) {
            val rawNoteId = requireJsonString(obj, "noteId")
            require(rawNoteId in holidayNotes) { "Holiday $id references unknown noteId: $rawNoteId" }
            rawNoteId
        } else {
            null
        }
        return CatalogHoliday(
            id = id,
            names = names,
            dates = parseStringList(obj.getJSONArray("dates")),
            status = optNonBlank(obj, "status") ?: "active",
            sourceIds = sourceIds,
            eventId = eventId,
            note = optNonBlank(obj, "note"),
            noteId = noteId,
        )
    }

    private fun parseBilingualPair(obj: JSONObject, context: String): LocalizedText {
        val km = optNonBlank(obj, "km")
        val en = optNonBlank(obj, "en")
        require(km != null && en != null) { "$context requires non-blank km and en text." }
        return LocalizedText(km = km, en = en)
    }

    private fun parseHolidayNotes(root: JSONObject): Map<String, CatalogHolidayNote> {
        if (!root.has("holidayNotes") || root.isNull("holidayNotes")) return emptyMap()
        val notesObj = root.optJSONObject("holidayNotes")
            ?: throw IllegalArgumentException("Invalid catalog holidayNotes.")
        return buildMap {
            for (noteId in notesObj.keys()) {
                val raw = notesObj.get(noteId)
                when (raw) {
                    is String -> put(noteId, CatalogHolidayNote.Editorial(raw))
                    is JSONObject -> {
                        val body = parseBilingualPair(raw, "holidayNotes.$noteId")
                        val question = if (raw.has("question") && !raw.isNull("question")) {
                            val qObj = raw.optJSONObject("question")
                                ?: throw IllegalArgumentException("Invalid bilingual holiday note $noteId.")
                            parseBilingualPair(qObj, "holidayNotes.$noteId.question")
                        } else {
                            null
                        }
                        put(noteId, CatalogHolidayNote.Public(PublicHolidayNote(body.km, body.en, question)))
                    }
                    else -> throw IllegalArgumentException("Invalid bilingual holiday note $noteId.")
                }
            }
        }
    }

    internal fun parseKnowledgeText(text: String): Map<String, KnowledgeEntry> {
        val root = JSONObject(text)
        val formatVersion = root.getInt("formatVersion")
        require(formatVersion == 2) { "Unsupported event-knowledge formatVersion: $formatVersion (expected 2)" }
        val entriesArr = root.getJSONArray("entries")
        return (0 until entriesArr.length()).map { index ->
            val obj = entriesArr.getJSONObject(index)
            KnowledgeEntry(
                id = requireJsonString(obj, "id"),
                category = requireJsonString(obj, "category"),
                summaryKm = requireJsonString(obj, "summary_km"),
                summaryEn = requireJsonString(obj, "summary_en"),
            )
        }.associateBy { it.id }
    }

    internal fun parseHolidaySummariesText(
        text: String,
        catalog: CalendarCatalog = this.catalog,
    ): Map<String, LocalizedText> {
        val root = JSONObject(text)
        if (!root.has("holidayEntries") || root.isNull("holidayEntries")) return emptyMap()
        val entriesArr = root.optJSONArray("holidayEntries")
            ?: throw IllegalArgumentException("Knowledge holidayEntries must be an array.")
        val summaries = linkedMapOf<String, LocalizedText>()
        for (index in 0 until entriesArr.length()) {
            val article = entriesArr.optJSONObject(index)
                ?: throw IllegalArgumentException("A holiday summary needs a calendar year, holiday IDs and Khmer and English text.")
            val yearNum = article.opt("year") as? Number
            require(yearNum != null && yearNum.toDouble() == yearNum.toInt().toDouble()) {
                "A holiday summary needs a calendar year, holiday IDs and Khmer and English text."
            }
            val year = yearNum.toInt()
            val idsArr = article.optJSONArray("holidayIds")
            require(idsArr != null && idsArr.length() > 0) {
                "A holiday summary needs a calendar year, holiday IDs and Khmer and English text."
            }
            val holidayIds = (0 until idsArr.length()).map { idx ->
                (idsArr.opt(idx) as? String)?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("A holiday summary needs a calendar year, holiday IDs and Khmer and English text.")
            }.toSet()
            val summaryKm = optNonBlank(article, "summary_km")
            val summaryEn = optNonBlank(article, "summary_en")
            require(summaryKm != null && summaryEn != null) {
                "A holiday summary needs a calendar year, holiday IDs and Khmer and English text."
            }
            val summary = LocalizedText(km = summaryKm, en = summaryEn)
            val calendar = catalog.holidayCalendars.find { it.year == year } ?: continue
            val yearPrefix = "${calendar.year}-"
            for (holiday in calendar.holidays) {
                if (holiday.status != "active" || holiday.eventId != null || holiday.id !in holidayIds) continue
                for (date in holiday.dates) {
                    if (!date.startsWith(yearPrefix)) continue
                    val key = "$date/${holiday.id}"
                    require(key !in summaries) { "Duplicate holiday summary for $key." }
                    summaries[key] = summary
                }
            }
        }
        return summaries
    }

    internal fun knowledgeForOccurrence(
        event: CalendarEvent,
        knowledgeById: Map<String, KnowledgeEntry> = this.knowledgeById,
    ): KnowledgeEntry? =
        if (event.kind == EventKind.OBSERVANCE || (event.kind == EventKind.HOLIDAY && event.eventId != null)) {
            knowledgeById[event.eventId ?: event.id]
        } else {
            null
        }

    internal fun summaryForOccurrence(
        event: CalendarEvent,
        knowledgeById: Map<String, KnowledgeEntry> = this.knowledgeById,
        holidaySummaries: Map<String, LocalizedText> = this.holidaySummaries,
    ): LocalizedText? {
        if (event.kind == EventKind.HOLIDAY && event.eventId == null) {
            return holidaySummaries["${event.date}/${event.id}"]
        }
        return knowledgeForOccurrence(event, knowledgeById)?.let { LocalizedText(it.summaryKm, it.summaryEn) }
    }

    internal fun parseCatalogText(text: String): CalendarCatalog {
        val root = JSONObject(text)
        val schemaVersion = root.getInt("schemaVersion")
        require(schemaVersion == 4) { "Unsupported calendar schemaVersion: $schemaVersion (expected 4)" }

        val sourcesArr = root.optJSONArray("sources") ?: JSONArray()
        val sources = (0 until sourcesArr.length()).map { i ->
            val obj = sourcesArr.getJSONObject(i)
            CatalogSource(
                id = requireJsonString(obj, "id"),
                kind = requireJsonString(obj, "kind"),
                title = requireJsonString(obj, "title"),
                publisher = requireJsonString(obj, "publisher"),
                url = optNonBlank(obj, "url"),
                reference = optNonBlank(obj, "reference"),
                referenceKm = optNonBlank(obj, "referenceKm"),
                publishedOn = optNonBlank(obj, "publishedOn"),
                notes = optNonBlank(obj, "notes"),
            )
        }

        val eventsArr = root.getJSONArray("events")
        val events = (0 until eventsArr.length()).map { i ->
            val obj = eventsArr.getJSONObject(i)
            val id = requireJsonString(obj, "id")
            val descObj = if (obj.has("description") && !obj.isNull("description")) {
                obj.optJSONObject("description") ?: throw IllegalArgumentException("Invalid description on event $id.")
            } else {
                null
            }
            val ruleObj = obj.optJSONObject("rule")
            CatalogEvent(
                id = id,
                kind = requireJsonString(obj, "kind"),
                names = parseNames(obj.optJSONObject("names") ?: throw IllegalArgumentException("Missing names on event $id.")),
                sourceIds = parseStringList(obj.optJSONArray("sourceIds")),
                description = descObj?.let(::parseNames),
                originalDate = optNonBlank(obj, "originalDate"),
                dates = if (obj.has("dates") && !obj.isNull("dates")) parseStringList(obj.getJSONArray("dates")) else null,
                rule = if (ruleObj != null) parseRule(ruleObj, id) else null,
                anniversaryBase = if (obj.has("anniversaryBase") && !obj.isNull("anniversaryBase")) obj.getInt("anniversaryBase") else null,
            )
        }
        val eventsById = events.associateBy { it.id }
        val holidayNotes = parseHolidayNotes(root)

        val holidayCalendarsArr = root.optJSONArray("holidayCalendars") ?: JSONArray()
        val holidayCalendars = (0 until holidayCalendarsArr.length()).map { i ->
            val obj = holidayCalendarsArr.getJSONObject(i)
            val parentSourceIds = parseStringList(obj.optJSONArray("sourceIds"))
            val holidaysArr = obj.getJSONArray("holidays")
            val holidays = (0 until holidaysArr.length()).map { h ->
                parseHoliday(holidaysArr.getJSONObject(h), parentSourceIds, eventsById, holidayNotes)
            }
            CatalogHolidayCalendar(
                year = obj.getInt("year"),
                coverage = optNonBlank(obj, "coverage") ?: "complete",
                sourceIds = parentSourceIds,
                holidays = holidays,
            )
        }

        val overridesArr = root.optJSONArray("overrides") ?: JSONArray()
        val overrides = (0 until overridesArr.length()).map { i ->
            val obj = overridesArr.getJSONObject(i)
            CatalogOverride(
                eventId = requireJsonString(obj, "eventId"),
                year = obj.getInt("year"),
                dates = parseStringList(obj.getJSONArray("dates")),
                sourceId = requireJsonString(obj, "sourceId"),
                reason = optJsonString(obj, "reason") ?: "",
            )
        }

        val arrivalsArr = root.optJSONArray("newYearArrivals") ?: JSONArray()
        val newYearArrivals = (0 until arrivalsArr.length()).map { i ->
            val obj = arrivalsArr.getJSONObject(i)
            val status = requireJsonString(obj, "status")
            val role = optNonBlank(obj, "role")
            val interpretedZone = optNonBlank(obj, "interpretedZone")
            val interpretedOffset = optNonBlank(obj, "interpretedOffset")
                ?: if (interpretedZone == "Asia/Phnom_Penh") "+07:00" else null
            val localTime = optNonBlank(obj, "localTime")
            if (status == "evidenced" && localTime != null) {
                val parsedClock = parseArrivalClock(localTime)
                    ?: error("Invalid localTime on newYearArrivals[${obj.getInt("year")}]: $localTime")
                val minuteOfDay = if (obj.has("minuteOfDay") && !obj.isNull("minuteOfDay")) obj.getInt("minuteOfDay") else parsedClock.minuteOfDay
                val second = if (obj.has("second") && !obj.isNull("second")) obj.getInt("second") else parsedClock.second
                val precision = optNonBlank(obj, "precision") ?: parsedClock.precision
                CatalogNewYearArrival(
                    year = obj.getInt("year"),
                    localDate = optNonBlank(obj, "localDate") ?: error("Missing localDate on newYearArrivals[${obj.getInt("year")}]"),
                    localTime = localTime,
                    minuteOfDay = minuteOfDay,
                    second = second,
                    status = status,
                    grade = optNonBlank(obj, "grade") ?: "",
                    sourceIds = parseStringList(obj.optJSONArray("sourceIds")),
                    precision = precision,
                    interpretedZone = interpretedZone,
                    interpretedOffset = interpretedOffset,
                    zoneStated = obj.optBoolean("zoneStated", false),
                    zoneBasis = optNonBlank(obj, "zoneBasis"),
                    role = role,
                    retrieved = optNonBlank(obj, "retrieved"),
                )
            } else {
                if (status == "evidenced" && role == "traditional_arrival") {
                    error("Missing localTime on evidenced traditional_arrival newYearArrivals[${obj.getInt("year")}]")
                }
                CatalogNewYearArrival(
                    year = obj.getInt("year"),
                    localDate = optNonBlank(obj, "localDate"),
                    status = status,
                    sourceIds = parseStringList(obj.optJSONArray("sourceIds")),
                    interpretedZone = interpretedZone,
                    interpretedOffset = interpretedOffset,
                    zoneStated = obj.optBoolean("zoneStated", false),
                    zoneBasis = optNonBlank(obj, "zoneBasis"),
                    role = role,
                    retrieved = optNonBlank(obj, "retrieved"),
                    disputeReason = optNonBlank(obj, "disputeReason"),
                )
            }
        }

        return CalendarCatalog(
            schemaVersion = schemaVersion,
            dataVersion = requireJsonString(root, "dataVersion"),
            sources = sources,
            events = events,
            holidayCalendars = holidayCalendars,
            holidayNotes = holidayNotes,
            overrides = overrides,
            newYearArrivals = newYearArrivals,
        )
    }

    private fun parseCatalog(): CalendarCatalog {
        val stream = checkNotNull(RecurringEvents::class.java.getResourceAsStream("/khmer-calendar-data.json")) {
            "Canonical calendar data JSON bundle is missing"
        }
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseCatalogText(text)
    }

    internal fun dates(year: Int): Map<CatalogEvent, List<LocalDate>> {
        require(year in KhmerCalendar.engine.minYear..KhmerCalendar.engine.maxYear)
        val anchorStart = maxOf(KhmerCalendar.engine.minYear, year - 2)
        val anchorEnd = minOf(KhmerCalendar.engine.maxYear, year + 2)
        return recurrenceEvents
            .filter { event ->
                val rule = event.rule!!
                rule.fromYear <= anchorEnd && rule.throughYear >= anchorStart
            }
            .associateWith { event ->
                val rule = event.rule!!
                val collected = linkedSetOf<LocalDate>()
                for (anchor in anchorStart..anchorEnd) {
                    if (anchor !in rule.fromYear..rule.throughYear) continue
                    for (occ in KhmerCalendar.engine.evaluateRule(anchor, rule)) {
                        val d = occ.date.toLocalDate()
                        if (d.year == year && (event.kind != "historical" || event.originalDate == null || !d.isBefore(LocalDate.parse(event.originalDate)))) {
                            collected.add(d)
                        }
                    }
                }
                collected.sorted()
            }
            .filterValues { it.isNotEmpty() }
    }

    fun forYear(year: Int): List<CalendarEvent> = fromDates(year, dates(year))

    internal fun fromDates(year: Int, dates: Map<CatalogEvent, List<LocalDate>>): List<CalendarEvent> =
        dates.flatMap { (event, eventDates) ->
            eventDates.map { date ->
                val presentation = occurrencePresentation(event.id, event.names, event.anniversaryBase, year, date)
                val sourceIds = if (presentation.arrivalSourceIds.isNotEmpty()) {
                    (event.sourceIds + presentation.arrivalSourceIds).distinct()
                } else {
                    event.sourceIds
                }
                CalendarEvent(
                    id = event.id,
                    date = date,
                    titleKm = presentation.km,
                    titleEn = presentation.en,
                    kind = EventKind.OBSERVANCE,
                    basis = DateBasis.CALCULATED,
                    sourceIds = sourceIds,
                    anniversaryBase = event.anniversaryBase,
                    eventId = event.id,
                )
            }
        }
}
