// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import com.rsgkh.calendar.data.*
import com.rsgkh.calendar.domain.KhmerCalendar
import com.rsgkh.calendar.i18n.CalendarWords
import com.rsgkh.calendar.i18n.L
import com.rsgkh.calendar.ui.buildOnlineSearchQuery
import org.json.JSONObject
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class EventRepositoryTest {
    @Test fun yearCacheEvictsOldYearsAndKeepsRecentlyUsedYears() {
        EventRepository.clearCache()
        try {
            val first = EventRepository.forYear(2000)
            val second = EventRepository.forYear(2001)
            (2002..2011).forEach { EventRepository.forYear(it) }
            assertSame(first, EventRepository.forYear(2000))
            EventRepository.forYear(2012)
            assertSame(first, EventRepository.forYear(2000))
            val rebuilt = EventRepository.forYear(2001)
            assertNotSame(second, rebuilt)
            assertEquals(second, rebuilt)
        } finally {
            EventRepository.clearCache()
        }
    }

    @Test fun dynamicCatalogCoverageSpansAllSupportedYearsFrom1800To2200() {
        assertEquals(1800..2200, EventRepository.coveredYears)
        for (year in listOf(1800, 1900, 1975, 2000, 2025, 2050, 2100, 2200)) {
            val events = EventRepository.forYear(year)
            assertTrue(events.isNotEmpty())
            assertEquals("Unique keys in $year", events.size, events.map { it.key }.distinct().size)
            assertTrue(events.all { it.date.year == year })
            assertTrue(events.any { it.kind == EventKind.HOLY_DAY && it.basis == DateBasis.KHMER_LUNAR })
        }
        for (year in listOf(2000, 2024, 2027, 2030)) {
            assertTrue(EventRepository.forDate(LocalDate.of(year, 1, 1)).any { it.titleEn == "New Year's Day" })
        }
    }

    @Test fun anniversaryCountsRenderWithEnglishOrdinalInEventAndHolidayNames() {
        // Holiday layer (2026 sub-decree): English placeholder resolves to an ordinal, Khmer keeps the printed count.
        val jan7 = EventRepository.forDate(LocalDate.of(2026, 1, 7)).single { it.id == "victory_over_genocide" }
        assertEquals("Victory Over Genocide Day · 47th", jan7.titleEn)
        assertTrue(jan7.titleKm.contains("ខួបលើកទី៤៧"))
        // Holiday layer with placeholder on both sides (2016): 2016 − 1948 = 68th.
        val rights2016 = EventRepository.forDate(LocalDate.of(2016, 12, 10)).single { it.id == "international_human_rights_day" }
        assertEquals("International Human Rights Day · 68th", rights2016.titleEn)
        assertTrue(rights2016.titleKm.contains("ខួបលើកទី៦៨"))
        // Rule layer outside official calendars (2028): 2028 − 1953 = 75th.
        val nov9 = EventRepository.forDate(LocalDate.of(2028, 11, 9)).single { it.id == "independence_day" }
        assertEquals("Independence Day · 75th", nov9.titleEn)
        assertTrue(nov9.titleKm.contains("ខួបលើកទី៧៥"))
        assertEquals(1979, jan7.anniversaryBase)
        assertEquals(1948, rights2016.anniversaryBase)
        assertEquals(1953, nov9.anniversaryBase)
    }

    @Test fun ordinalSuffixFollowsEnglishConvention() {
        val expected = listOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 11 to "11th", 12 to "12th",
            13 to "13th", 21 to "21st", 22 to "22nd", 23 to "23rd", 47 to "47th", 101 to "101st", 111 to "111th")
        for ((n, label) in expected) assertEquals(label, "$n${ordinalSuffix(n)}")
    }

    @Test fun holyDaysAndCalculatedEventsMatchEngineAcrossYears() {
        for (year in listOf(1800, 1980, 2024, 2026, 2031, 2200)) {
            val events = EventRepository.forYear(year)
            val expectedHolyDays = generateSequence(LocalDate.of(year, 1, 1)) { it.plusDays(1) }
                .takeWhile { it.year == year }.filter { KhmerCalendar.fromGregorian(it).isHolyDay }.toList()
            assertEquals("Holy days in $year", expectedHolyDays, events.filter { it.kind == EventKind.HOLY_DAY }.map { it.date })
            assertEquals("Unique keys in $year", events.size, events.map { it.key }.distinct().size)
        }
    }

    @Test fun staticEventsIncludeChineseFestivalsAndUnescoMilestones() {
        val events2027 = EventRepository.forYear(2027)
        assertEquals(listOf(6, 7, 8), events2027.filter { it.titleEn == "Chinese New Year" }.map { it.date.dayOfMonth })
        assertEquals(LocalDate.of(2027, 2, 5), events2027.single { it.titleEn == "Chinese New Year's Eve" }.date)
        assertTrue(events2027.filter { it.id.startsWith("chinese_") }.all { it.basis == DateBasis.CALCULATED })

        // UNESCO static milestone in 2023: Koh Ker inscribed on World Heritage List
        val events2023 = EventRepository.forYear(2023)
        val kohKer = events2023.single { it.id == "static_koh_ker_inscribed_on_the_unesco_world_heritage_lis" }
        assertEquals(LocalDate.of(2023, 9, 17), kohKer.date)
        assertEquals(DateBasis.RECORDED, kohKer.basis)
    }

    @Test fun officialHolidayCalendarsStandardizeOffDaysWithSubDecreeCitationsAcrossTwelveYears() {
        assertEquals("0.6.1", RecurringEvents.catalog.dataVersion)
        assertEquals(4, RecurringEvents.catalog.schemaVersion)
        // 12 official holiday calendars (2016–2027) totaling 286 active off-day records across 281 distinct dates
        val annualCounts = listOf(28, 27, 28, 28, 23, 21, 21, 21, 23, 22, 22, 22)
        var totalOfficialDays = 0
        val activeDates = linkedSetOf<LocalDate>()
        for (year in 2016..2027) {
            val holidays = EventRepository.forYear(year).filter { it.kind == EventKind.HOLIDAY }
            assertEquals("Active holiday count in $year", annualCounts[year - 2016], holidays.size)
            assertTrue(holidays.all { it.basis == DateBasis.OFFICIAL })
            assertTrue(holidays.all { it.citation?.startsWith("📜 Anukret No. ") == true })
            for (h in holidays) {
                activeDates.add(h.date)
                val expectedManet = year >= 2025 || (year == 2024 && h.date == LocalDate.of(2024, 12, 29))
                val expectedSigner = if (expectedManet) "signed by Prime Minister Hun Manet" else "signed by Prime Minister Hun Sen"
                assertTrue("${h.date} citation expected $expectedSigner", h.citation?.contains(expectedSigner) == true)
            }
            totalOfficialDays += holidays.size
        }
        assertEquals(286, totalOfficialDays)
        assertEquals(281, activeDates.size)

        // 2016 Sub-decree No. 137
        val official2016 = EventRepository.forYear(2016).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(28, official2016.size)
        assertTrue(official2016.all { it.citation?.contains("Anukret No. 137") == true })

        // 2017 Sub-decree No. 223
        val official2017 = EventRepository.forYear(2017).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(27, official2017.size)
        assertTrue(official2017.all { it.citation?.contains("Anukret No. 223") == true })

        // 2018 Sub-decree No. 202 + No. 19 amendment (May 20 Remembrance Day)
        val official2018 = EventRepository.forYear(2018).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(28, official2018.size)
        assertTrue(official2018.filter { it.date != LocalDate.of(2018, 5, 20) }.all { it.citation?.contains("Anukret No. 202") == true })
        val remembrance2018 = official2018.single { it.date == LocalDate.of(2018, 5, 20) }
        assertTrue(remembrance2018.citationEn?.contains("Anukret No. 19") == true)
        assertTrue(remembrance2018.citationKm?.contains("អនុក្រឹត្យលេខ ១៩") == true)

        // 2019 Sub-decree No. 126
        val official2019 = EventRepository.forYear(2019).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(28, official2019.size)
        assertTrue(official2019.all { it.citation?.contains("Anukret No. 126") == true })

        // 2024 Sub-decree No. 230 (signed 07 August 2023) + No. 01 amendment (Dec 29 Peace Day)
        val official2024 = EventRepository.forYear(2024).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(23, official2024.size)
        assertTrue(official2024.filter { it.date != LocalDate.of(2024, 12, 29) }.all { it.citation?.contains("Anukret No. 230 ANKr.BK, 07 August 2023") == true })
        val peace2024 = official2024.single { it.date == LocalDate.of(2024, 12, 29) }
        assertTrue(peace2024.citationEn?.contains("Anukret No. 01") == true)
        assertTrue(peace2024.citationKm?.contains("អនុក្រឹត្យលេខ ០១") == true)

        // 2025 MEF official calendar
        val official2025 = EventRepository.forYear(2025).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(22, official2025.size)
        assertEquals(22, official2025.map { it.date }.distinct().size)
        assertTrue(official2025.all { it.basis == DateBasis.OFFICIAL && it.officialSourceUrl == "https://mef.gov.kh/calendar-holiday-2025/" })
        assertTrue(official2025.all { it.citation?.contains("Anukret No. 204") == true })

        // 2026 Legal Reform Committee calendar
        val official2026 = EventRepository.forYear(2026).filter { it.kind == EventKind.HOLIDAY }
        assertEquals(22, official2026.size)
        assertTrue(official2026.all { it.basis == DateBasis.OFFICIAL && it.officialSourceUrl == "https://lrc.gov.kh/en/annual-holiday-calendar-2026/" })
        assertTrue(official2026.all { it.citation?.contains("Anukret No. 167") == true })

        // Royal Ploughing Ceremony dates
        fun ploughing(year: Int) = EventRepository.forYear(year).single { it.titleEn == "Royal Ploughing Ceremony" }.date
        assertEquals(LocalDate.of(2025, 5, 15), ploughing(2025))
        assertEquals(LocalDate.of(2026, 5, 5), ploughing(2026))
        assertEquals(LocalDate.of(2027, 5, 24), ploughing(2027))
    }

    @Test fun historicalKingSihamoniBirthdayOverridesApplyFor2005To2019() {
        // 2005–2015: Historical 3-day observances from website capture
        for (year in 2005..2015) {
            val bday = EventRepository.forYear(year).filter { it.id == "king_sihamoni_birthday" }
            assertEquals(3, bday.size)
            assertEquals(listOf(LocalDate.of(year, 5, 13), LocalDate.of(year, 5, 14), LocalDate.of(year, 5, 15)), bday.map { it.date })
            assertTrue(bday.all { it.basis == DateBasis.CORRECTED && it.kind == EventKind.OBSERVANCE })
        }
        // 2016–2019: 3-day official public holidays confirmed by Royal Government Sub-Decrees
        for (year in 2016..2019) {
            val bday = EventRepository.forYear(year).filter { it.id == "king_sihamoni_birthday" }
            assertEquals(3, bday.size)
            assertEquals(listOf(LocalDate.of(year, 5, 13), LocalDate.of(year, 5, 14), LocalDate.of(year, 5, 15)), bday.map { it.date })
            assertTrue(bday.all { it.basis == DateBasis.OFFICIAL && it.kind == EventKind.HOLIDAY })
        }
        // From 2020 onward: 1-day official holiday (2020–2027) or recurrence (2028+)
        val bday2020 = EventRepository.forYear(2020).filter { it.id == "king_sihamoni_birthday" }
        assertEquals(listOf(LocalDate.of(2020, 5, 14)), bday2020.map { it.date })
        assertEquals(EventKind.HOLIDAY, bday2020.single().kind)

        val bday2031 = EventRepository.forYear(2031).filter { it.id == "king_sihamoni_birthday" }
        assertEquals(listOf(LocalDate.of(2031, 5, 14)), bday2031.map { it.date })
        assertEquals(EventKind.OBSERVANCE, bday2031.single().kind)
        assertEquals(DateBasis.CALCULATED, bday2031.single().basis)
    }

    @Test fun newYearArrivalCatalogAndUnifiedTitleDisplay() {
        assertEquals(4, RecurringEvents.catalog.schemaVersion)
        assertEquals("0.6.1", RecurringEvents.catalog.dataVersion)
        val arrivals = RecurringEvents.catalog.newYearArrivals
        assertEquals(19, arrivals.size)
        val expectedYears = listOf(1997, 2009) + (2010..2026).toList()
        assertEquals(expectedYears, arrivals.map { it.year }.sorted())
        assertTrue(arrivals.all { it.status == "evidenced" })

        // 2024 with seconds precision derived from localTime on Schema v4
        val arrival2024 = arrivals.single { it.year == 2024 }
        assertEquals("22:17:24", arrival2024.localTime)
        assertEquals(24, arrival2024.second)
        assertEquals("second", arrival2024.precision)
        assertEquals(1337, arrival2024.minuteOfDay)
        val ny2024 = EventRepository.forYear(2024).single { it.id == "khmer_new_year_1" || it.id == "2024_khmer_new_year_1" }
        assertEquals("Khmer New Year – Moha Sankranta 10:17:24 PM (Official time)", ny2024.titleEn)
        assertEquals("ពិធី​បុណ្យ​ចូល​ឆ្នាំ​ថ្មី ប្រពៃណី​ជាតិ – មហា​សង្ក្រាន្ត ម៉ោង ១០:១៧:២៤ យប់ (ម៉ោងផ្លូវការ)", ny2024.titleKm)
        assertNull(ny2024.time)

        // 2026 official arrival from AKP / TVK
        val arrival2026 = arrivals.single { it.year == 2026 }
        assertEquals("10:48", arrival2026.localTime)
        assertNull(arrival2026.second)
        val ny2026 = EventRepository.forYear(2026).single { it.id == "khmer_new_year_1" || it.id == "2026_khmer_new_year_1" }
        assertEquals("Khmer New Year – Moha Sankranta 10:48 AM (Official time)", ny2026.titleEn)
        assertEquals("ពិធី​បុណ្យ​ចូល​ឆ្នាំ​ថ្មី ប្រពៃណី​ជាតិ – មហា​សង្ក្រាន្ត ម៉ោង ១០:៤៨ ព្រឹក (ម៉ោងផ្លូវការ)", ny2026.titleKm)
        assertNull(ny2026.time)

        // 2027 calculated estimate fallback
        val ny2027 = EventRepository.forYear(2027).single { it.id == "khmer_new_year_1" || it.id == "2027_khmer_new_year_1" }
        assertEquals("Khmer New Year – Moha Sankranta 4:48 PM (Estimated time)", ny2027.titleEn)
        assertEquals("ពិធី​បុណ្យ​ចូល​ឆ្នាំ​ថ្មី ប្រពៃណី​ជាតិ – មហា​សង្ក្រាន្ត ម៉ោង ០៤:៤៨ ល្ងាច (ម៉ោងប៉ាន់ស្មាន)", ny2027.titleKm)
        assertNull(ny2027.time)

        // Helper functions for Khmer period descriptors
        assertEquals("រំលងអធ្រាត្រ", getKhmerPeriod(0, 0))
        assertEquals("រំលងអធ្រាត្រ", getKhmerPeriod(2, 59))
        assertEquals("ព្រឹក", getKhmerPeriod(3, 0))
        assertEquals("ព្រឹក", getKhmerPeriod(11, 59))
        assertEquals("ថ្ងៃត្រង់", getKhmerPeriod(12, 0))
        assertEquals("រសៀល", getKhmerPeriod(12, 1))
        assertEquals("រសៀល", getKhmerPeriod(14, 59))
        assertEquals("ល្ងាច", getKhmerPeriod(15, 0))
        assertEquals("ល្ងាច", getKhmerPeriod(19, 59))
        assertEquals("យប់", getKhmerPeriod(20, 0))
        assertEquals("យប់", getKhmerPeriod(23, 59))
    }

    @Test fun bundledJsonResourcesEnforceSchemaV4AndKnowledgeV2AndCleanSearchQueries() {
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        val rawCatalogBytes = RecurringEvents::class.java.getResourceAsStream("/khmer-calendar-data.json")!!.readBytes()
        assertEquals(135353, rawCatalogBytes.size)
        assertEquals("60fb4e956dc5d574daae4271205b355de523607e12a27b22224c726efee550ee", sha256(rawCatalogBytes))
        val catalogRoot = JSONObject(rawCatalogBytes.toString(Charsets.UTF_8))
        assertEquals(4, catalogRoot.getInt("schemaVersion"))
        assertEquals("0.6.1", catalogRoot.getString("dataVersion"))
        assertEquals(142, RecurringEvents.catalog.events.size)
        assertEquals(115, RecurringEvents.rules.size)
        assertEquals(72, RecurringEvents.catalog.sources.size)
        assertEquals(15, RecurringEvents.catalog.sources.count { !it.referenceKm.isNullOrBlank() })
        assertFalse(catalogRoot.has("eventCalendars"))
        assertTrue(RecurringEvents.catalog.holidayNotes["pchum"] is CatalogHolidayNote.Editorial)
        val leaveNote = (RecurringEvents.catalog.holidayNotes["khmer_new_year_leave_2020"] as CatalogHolidayNote.Public).note
        assertEquals(
            "Why did Cambodia postpone Khmer New Year leave for April 13–16, 2020, and grant compensatory leave on August 17–21?",
            leaveNote.question?.en,
        )

        val rawKnowledgeBytes = RecurringEvents::class.java.getResourceAsStream("/event-knowledge.json")!!.readBytes()
        assertEquals(117044, rawKnowledgeBytes.size)
        assertEquals("afbc4963bd80c112217e46006c89d41fa260114e495aab376345712ffe60aa2e", sha256(rawKnowledgeBytes))
        val knowledgeRoot = JSONObject(rawKnowledgeBytes.toString(Charsets.UTF_8))
        assertEquals(2, knowledgeRoot.getInt("formatVersion"))
        assertEquals("0.6.1", knowledgeRoot.getJSONObject("provenance").getString("catalogDataVersion"))
        val firstKnowledge = knowledgeRoot.getJSONArray("entries").getJSONObject(0)
        assertFalse(firstKnowledge.has("name_km"))
        assertFalse(firstKnowledge.has("name_en"))

        // Reject legacy schemaVersion / formatVersion cleanly
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseCatalogText("""{"schemaVersion":3,"dataVersion":"0.5.2","sources":[],"events":[],"holidayCalendars":[],"overrides":[],"newYearArrivals":[]}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseKnowledgeText("""{"formatVersion":1,"entries":[]}""")
        }

        // Clean online search queries omit anniversary ordinals and arrival clocks
        val constitution2026 = EventRepository.forYear(2026).single { it.date == LocalDate.of(2026, 9, 24) && it.kind == EventKind.HOLIDAY }
        assertEquals("Constitution Day Cambodia history and significance", buildOnlineSearchQuery(constitution2026, false))
        assertFalse(buildOnlineSearchQuery(constitution2026, false)!!.contains("33rd"))
        val kny2026 = EventRepository.forYear(2026).single { it.id == "khmer_new_year_1" }
        assertEquals("Khmer New Year – Moha Sankranta Cambodia tradition and history", buildOnlineSearchQuery(kny2026, false))
        assertFalse(buildOnlineSearchQuery(kny2026, false)!!.contains("10:48"))

        // Schema v4 regression fixture: disputed arrival fallback, citation without notes fallback,
        // 2012->2026 cross-year override, empty override cancellation, and shifted holiday Learn More lookup.
        val fixtureJson = """
        {
          "schemaVersion": 4,
          "dataVersion": "0.6.0",
          "holidayNotes": { "pchum": "Shared audit note" },
          "sources": [
            { "id": "gov-no-km", "kind": "government", "title": "Official Notice", "publisher": "RGC", "reference": "Sub-Decree 99", "notes": "DO NOT LEAK EDITORIAL NOTES" },
            { "id": "cal-src", "kind": "other", "title": "Research Src", "publisher": "Research", "reference": "Ref 1" }
          ],
          "events": [
            { "id": "constitution_day", "kind": "observance", "anniversaryBase": 1993, "names": { "en": "Constitution Day · {anniversary}", "km": "ទិវា​រដ្ឋ​ធម្មនុញ្ញ ខួបលើកទី{anniversary}" }, "sourceIds": ["cal-src"], "rule": { "type": "solar", "month": 9, "day": 24, "fromYear": 1994 } },
            { "id": "cancelled_lent", "kind": "traditional", "names": { "en": "Cancelled Lent", "km": "ចូលវស្សា" }, "sourceIds": ["cal-src"], "rule": { "type": "khmer_lunar", "month": 7, "day": 1, "waxing": false, "monthPolicy": "ordinary_or_second_asadh" } },
            { "id": "shifted_lent", "kind": "traditional", "names": { "en": "Shifted Lent", "km": "វស្សា" }, "sourceIds": ["cal-src"], "rule": { "type": "khmer_lunar", "month": 7, "day": 1, "waxing": false, "monthPolicy": "ordinary_or_second_asadh" } }
          ],
          "holidayCalendars": [
            {
              "year": 2026,
              "coverage": "partial",
              "sourceIds": ["gov-no-km"],
              "holidays": [
                { "id": "2026_shifted_constitution", "eventId": "constitution_day", "names": { "en": "Constitution Replacement Day · {anniversary}", "km": "ថ្ងៃឈប់សម្រាកជំនួស" }, "dates": ["2026-09-25"], "noteId": "pchum" }
              ]
            }
          ],
          "overrides": [
            { "eventId": "shifted_lent", "year": 2012, "dates": ["2026-07-29"], "sourceId": "cal-src", "reason": "Cross-year override test" },
            { "eventId": "cancelled_lent", "year": 2026, "dates": [], "sourceId": "cal-src", "reason": "Cancelled via empty override" }
          ],
          "newYearArrivals": [
            { "year": 2024, "status": "disputed", "zoneStated": false, "interpretedZone": "Asia/Phnom_Penh", "retrieved": "2026-09-19", "sourceIds": ["cal-src"], "disputeReason": "Conflicting claims", "claims": [{ "localDate": "2024-04-13", "localTime": "22:17", "role": "ceremony", "sourceIds": ["cal-src"] }] }
          ]
        }
        """.trimIndent()

        val parsed = RecurringEvents.parseCatalogText(fixtureJson)
        val repo = CatalogRepository(parsed)

        // Disputed 2024 falls back safely to Estimated time
        assertFalse(resolveNewYearArrival(2024, parsed.newYearArrivals.associateBy { it.year }).isOfficial)

        val events2026 = repo.buildYear(2026)
        // Cancelled lent removed cleanly by empty override
        assertTrue(events2026.none { it.id == "cancelled_lent" })
        // Cross-year 2012 -> 2026-07-29 override appears in 2026 alongside 2026 calculated occurrence
        assertTrue(events2026.any { it.id == "shifted_lent" && it.date == LocalDate.of(2026, 7, 29) && it.basis == DateBasis.CORRECTED })
        // Shifted holiday preserves eventId for Learn More + uses referenceKm fallback without notes
        val shiftedHoliday = events2026.single { it.id == "2026_shifted_constitution" && it.date == LocalDate.of(2026, 9, 25) }
        assertEquals("Constitution Replacement Day · 33rd", shiftedHoliday.titleEn)
        assertEquals("constitution_day", shiftedHoliday.eventId)
        assertEquals("Sub-Decree 99", shiftedHoliday.citationKm)
        assertNotNull(RecurringEvents.knowledgeById[shiftedHoliday.eventId])
    }

    @Test fun postponed2020LeaveKeepsAprilObservancesAndGivesAugustIndependentHolidaysAndArticleKnowledge() {
        val events = EventRepository.forYear(2020)
        val cal2020 = RecurringEvents.catalog.holidayCalendars.single { it.year == 2020 }
        val cancelled = cal2020.holidays.filter { it.status == "cancelled" }
        val aprilDates = listOf("2020-04-13", "2020-04-14", "2020-04-15", "2020-04-16").map(LocalDate::parse)
        assertEquals(aprilDates, cancelled.flatMap { it.dates }.map(LocalDate::parse).sorted())
        val decree = "subdecree-101-ankr-bk-2020"
        assertTrue(cancelled.all { decree in it.sourceIds && "subdecree-112-ankr-bk-2020" in it.sourceIds })
        assertTrue(events.none { it.date in aprilDates && it.kind == EventKind.HOLIDAY })

        val april = events.filter { it.eventId?.startsWith("khmer_new_year_") == true }
        assertEquals(aprilDates, april.map { it.date })
        assertEquals(listOf("khmer_new_year_1", "khmer_new_year_2", "khmer_new_year_2", "khmer_new_year_3"), april.map { it.id })
        assertTrue(april.all { it.kind == EventKind.OBSERVANCE && it.citation == null && decree !in it.sourceIds })
        assertEquals("Khmer New Year – Moha Sankranta 8:48 PM (Official time)", april[0].titleEn)
        assertTrue(april[0].titleKm.contains("៨:៤៨") && april[0].titleKm.contains("ម៉ោងផ្លូវការ"))
        assertTrue("arrival-tvk-2020" in april[0].sourceIds)
        assertTrue(april.drop(1).all { e -> e.sourceIds.none { it.startsWith("arrival-") } })

        val decreeSource = RecurringEvents.catalog.sources.single { it.id == decree }
        val august = (17..21).map { day ->
            val rows = events.filter { it.date == LocalDate.of(2020, 8, day) && it.kind == EventKind.HOLIDAY }
            assertEquals(1, rows.size)
            val holiday = rows.single()
            assertEquals("2020_khmer_new_year_compensatory_${day - 16}", holiday.id)
            assertNull(holiday.eventId)
            assertEquals("Khmer New Year Compensatory Holiday", holiday.titleEn)
            assertEquals("ថ្ងៃ\u200bឈប់\u200bសម្រាក\u200bសង សម្រាប់\u200bពិធី\u200bបុណ្យ\u200bចូល\u200bឆ្នាំ\u200bថ្មី ប្រពៃណី\u200bជាតិ", holiday.titleKm)
            assertEquals(listOf(decree), holiday.sourceIds)
            assertEquals(decreeSource.reference, holiday.citationEn)
            assertEquals(decreeSource.referenceKm, holiday.citationKm)
            holiday
        }

        val note = (RecurringEvents.catalog.holidayNotes.getValue("khmer_new_year_leave_2020") as CatalogHolidayNote.Public).note
        val noteQuestion = requireNotNull(note.question)
        val augustSummary = RecurringEvents.holidaySummaries.getValue("2020-08-17/2020_khmer_new_year_compensatory_1")
        for (event in april) {
            assertEquals(note, event.cancelledLeave?.displayNote)
            assertEquals(LocalizedText(RecurringEvents.knowledgeById.getValue(event.id).summaryKm, RecurringEvents.knowledgeById.getValue(event.id).summaryEn), RecurringEvents.summaryForOccurrence(event))
            val baseNames = RecurringEvents.catalog.events.single { it.id == event.id }.names
            assertEquals("${baseNames.en} Cambodia tradition and history", buildOnlineSearchQuery(event, false))
            assertEquals("${baseNames.km} ប្រវត្តិ និងទំនៀមទម្លាប់", buildOnlineSearchQuery(event, true))
        }
        for ((index, event) in august.withIndex()) {
            assertEquals(note, event.displayNote)
            assertNull(event.cancelledLeave)
            assertEquals(augustSummary, RecurringEvents.summaryForOccurrence(event))
            val day = 17 + index
            assertEquals("Monday, August $day, 2020".let {
                "${CalendarWords.weekday(event.date.dayOfWeek.value, false)}, August $day, 2020 — ${noteQuestion.en}"
            }, buildOnlineSearchQuery(event, false))
            assertEquals("${CalendarWords.date(event.date, true)} ២០២០ — ${noteQuestion.km}", buildOnlineSearchQuery(event, true))
        }

        val ordinary2021 = EventRepository.forYear(2021).single { it.id == "khmer_new_year_1" }
        val holy2020 = events.single { it.kind == EventKind.HOLY_DAY && it.date == LocalDate.of(2020, 4, 15) }
        val pchum2020 = events.single { it.id == "pchum_ben_festival" && it.kind == EventKind.HOLIDAY }
        assertNull(pchum2020.displayNote) // Editorial holidayNotes.pchum string never leaks as displayNote.
        val wrongYearAug = august[0].copy(date = LocalDate.of(2021, 8, 17))
        assertNull(RecurringEvents.summaryForOccurrence(wrongYearAug))
        val customAug = august[0].copy(kind = EventKind.CUSTOM, basis = DateBasis.USER)
        val customApr = april[0].copy(kind = EventKind.CUSTOM, basis = DateBasis.USER)
        for (other in listOf(ordinary2021, holy2020, pchum2020, wrongYearAug.copy(displayNote = null), customAug, customApr)) {
            assertFalse(RecurringEvents.summaryForOccurrence(other) == augustSummary)
            assertFalse((buildOnlineSearchQuery(other, false) ?: "").contains(noteQuestion.en))
            assertFalse((buildOnlineSearchQuery(other, true) ?: "").contains(noteQuestion.km))
        }
        val regularFestival = RecurringEvents.knowledgeById.getValue(ordinary2021.id)
        assertEquals(LocalizedText(regularFestival.summaryKm, regularFestival.summaryEn), RecurringEvents.summaryForOccurrence(ordinary2021))

        // Public note / JSON string validation guards: unknown noteId, malformed holidayNotes/holidayEntries/names/knowledge.
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseCatalogText(
                """{"schemaVersion":4,"dataVersion":"0.6.1","sources":[],"events":[],"holidayCalendars":[{"year":2026,"coverage":"partial","sourceIds":[],"holidays":[{"id":"h1","names":{"en":"X","km":"ក"},"dates":["2026-01-01"],"noteId":"missing"}]}],"overrides":[]}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseHolidaySummariesText("""{"formatVersion":2,"entries":[],"holidayEntries":[{"year":2020,"holidayIds":[],"summary_km":"ក","summary_en":"A"}]}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseCatalogText(
                """{"schemaVersion":4,"dataVersion":"0.6.1","holidayNotes":{"bad":{"km":{},"en":123}},"sources":[],"events":[],"holidayCalendars":[],"overrides":[]}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseCatalogText(
                """{"schemaVersion":4,"dataVersion":"0.6.1","holidayNotes":{"ok":{"km":"ក","en":"A","question":{"km":{},"en":123}}},"sources":[],"events":[],"holidayCalendars":[],"overrides":[]}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseCatalogText(
                """{"schemaVersion":4,"dataVersion":"0.6.1","sources":[],"events":[{"id":"bad","kind":"observance","names":{"km":{},"en":123},"sourceIds":[]}],"holidayCalendars":[],"overrides":[]}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseHolidaySummariesText(
                """{"formatVersion":2,"entries":[],"holidayEntries":[{"year":2020,"holidayIds":["2020_khmer_new_year_compensatory_1"],"summary_km":{},"summary_en":123}]}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecurringEvents.parseKnowledgeText(
                """{"formatVersion":2,"entries":[{"id":"bad","category":"tradition","summary_km":{},"summary_en":123}]}"""
            )
        }
    }

    @Test fun populationDaySwitchesIn2026AndChildLabourStartsWith2002RecordedMilestone() {
        fun popEvents(year: Int) = EventRepository.forYear(year).filter { it.id.endsWith("_population_day") }
        assertTrue(popEvents(1989).isEmpty())
        for (year in listOf(1990, 2025, 2026, 2027)) {
            val event = popEvents(year).single()
            assertEquals(if (year <= 2025) "world_population_day" else "national_population_day", event.id)
            assertEquals(if (year <= 2025) "World Population Day" else "National Population Day and World Population Day", event.titleEn)
            assertEquals(if (year <= 2025) "ទិវា\u200bប្រជាជន\u200bពិភព\u200bលោក" else "ទិវា\u200bជាតិ\u200bប្រជាជន និង\u200bទិវា\u200bប្រជាជន\u200bពិភព\u200bលោក", event.titleKm)
            assertEquals(LocalDate.of(year, 7, 11), event.date)
            assertTrue("un-world-population-day" in event.sourceIds)
            assertEquals(year >= 2026, "cambodia-national-population-day-2026" in event.sourceIds)
            assertEquals(year >= 2026, "akp-national-population-day-2026" in event.sourceIds)
        }

        fun childLabour(year: Int) = EventRepository.forYear(year).filter { it.id.endsWith("world_day_against_child_labour") }
        assertTrue(childLabour(2001).isEmpty())
        for (year in listOf(2002, 2003, 2026)) {
            val event = childLabour(year).single()
            assertEquals(if (year == 2002) "static_happy_world_day_against_child_labour" else "world_day_against_child_labour", event.id)
            assertEquals(if (year == 2002) DateBasis.RECORDED else DateBasis.CALCULATED, event.basis)
            assertEquals(LocalDate.of(year, 6, 12), event.date)
            assertEquals("World Day Against Child Labour", event.titleEn)
            assertEquals("ទិវា\u200bពិភព\u200bលោក\u200bប្រឆាំង\u200bពលកម្ម\u200bកុមារ", event.titleKm)
            assertTrue("ilo-world-day-against-child-labour-2002" in event.sourceIds)
        }
    }

    @Test fun sangkranClockAndSourcesFollowRecordedDateAcrossOverridesAndRelocatedLeave() {
        val raw = RecurringEvents.catalog
        val dayOne = raw.events.single { it.id == "khmer_new_year_1" }
        val arrival = raw.newYearArrivals.single { it.year == 2026 }
        val recorded = "2026-04-14"
        val earlier = "2026-04-13"
        val moved = "2026-08-17"
        val correction = "research-event-origins-2026-09-18"
        val decree = "subdecree-167-ankr-bk-2026"

        fun occurrences(dates: List<String>, holidayDates: List<String>, record: CatalogNewYearArrival = arrival): List<CalendarEvent> {
            val fixture = raw.copy(
                events = listOf(dayOne),
                newYearArrivals = listOf(record),
                overrides = listOf(CatalogOverride(dayOne.id, 2026, dates, correction, "Test date correction")),
                holidayCalendars = listOf(
                    CatalogHolidayCalendar(
                        year = 2026,
                        coverage = "partial",
                        sourceIds = listOf(decree),
                        holidays = listOf(CatalogHoliday("2026_khmer_new_year_1", dayOne.names, holidayDates, "active", listOf(decree), dayOne.id)),
                    )
                ),
            )
            return EventRepository.evaluateCatalog(fixture, 2026).filter { it.eventId == dayOne.id }
        }

        val rows = occurrences(listOf(earlier, recorded), listOf(recorded, moved))
        assertEquals(
            listOf(
                Triple(LocalDate.parse(earlier), dayOne.id, DateBasis.CORRECTED),
                Triple(LocalDate.parse(recorded), dayOne.id, DateBasis.OFFICIAL),
                Triple(LocalDate.parse(moved), "2026_khmer_new_year_1", DateBasis.OFFICIAL),
            ),
            rows.map { Triple(it.date, it.id, it.basis) },
        )
        assertEquals(dayOne.names.en, rows[0].titleEn)
        assertEquals((dayOne.sourceIds + correction).sorted(), rows[0].sourceIds.sorted())
        assertEquals("${dayOne.names.en} 10:48 AM (Official time)", rows[1].titleEn)
        assertEquals((dayOne.sourceIds + correction + arrival.sourceIds + decree).sorted(), rows[1].sourceIds.sorted())
        assertEquals(dayOne.names.en, rows[2].titleEn)
        assertEquals(listOf(decree), rows[2].sourceIds)

        val ceremony = arrival.copy(role = "ceremony", localDate = moved, localTime = "09:01")
        val estimated = occurrences(listOf(earlier, recorded), listOf(moved), ceremony)
        assertEquals(listOf(LocalDate.parse(recorded)), estimated.filter { it.titleEn.contains("(Estimated time)") }.map { it.date })
        assertTrue(estimated.none { it.titleEn.contains("(Official time)") || it.sourceIds.any { id -> id in arrival.sourceIds } })

        // Cross-year override wins a Sangkran date collision and retains cultural + override + arrival sources
        val crossYearOverride = CatalogOverride(dayOne.id, 2027, listOf(recorded), correction, "Cross-year collision test")
        for ((ev, ovs, expectedBasis) in listOf(
            Triple(dayOne, listOf(crossYearOverride), DateBasis.CORRECTED),
            Triple(dayOne.copy(dates = listOf(recorded)), emptyList(), DateBasis.RECORDED),
            Triple(dayOne.copy(dates = listOf(recorded)), listOf(crossYearOverride), DateBasis.CORRECTED),
        )) {
            val fixture = raw.copy(events = listOf(ev), overrides = ovs, holidayCalendars = emptyList(), newYearArrivals = listOf(arrival))
            val result = EventRepository.evaluateCatalog(fixture, 2026).single { it.eventId == dayOne.id }
            assertEquals(expectedBasis, result.basis)
            assertEquals(EventKind.OBSERVANCE, result.kind)
            val expectedSources = (ev.sourceIds + arrival.sourceIds + if (expectedBasis == DateBasis.CORRECTED) listOf(correction) else emptyList()).sorted()
            assertEquals(expectedSources, result.sourceIds.sorted())
            assertTrue(result.titleEn.endsWith("10:48 AM (Official time)"))
        }
        // Insertion-ordered anchor evaluation matches Manager and PWA when 2012 and 2026 overrides both target June 10, 2026.
        val collidingEvent = CatalogEvent(
            id = "colliding_festival",
            kind = "traditional",
            names = CatalogNames(en = "Colliding Festival", km = "ពិធីសាកល្បង"),
            sourceIds = listOf("base-src"),
            rule = RecurringEvents.parseRule(JSONObject("""{"type":"solar","month":6,"day":10,"fromYear":1800,"throughYear":2200}"""), "colliding_festival"),
        )
        val override2012 = CatalogOverride("colliding_festival", 2012, listOf("2026-06-10"), "override-2012", "Anchored in 2012")
        val override2026 = CatalogOverride("colliding_festival", 2026, listOf("2026-06-10"), "override-2026", "Anchored in 2026")
        for (orderedOverrides in listOf(listOf(override2012, override2026), listOf(override2026, override2012))) {
            val collisionFixture = raw.copy(
                events = listOf(collidingEvent),
                overrides = orderedOverrides,
                holidayCalendars = emptyList(),
                newYearArrivals = emptyList(),
            )
            val resolved = EventRepository.evaluateCatalog(collisionFixture, 2026)
                .single { it.eventId == "colliding_festival" && it.date == LocalDate.of(2026, 6, 10) }
            assertEquals(DateBasis.CORRECTED, resolved.basis)
            assertEquals(listOf("override-2012"), resolved.sourceIds)
        }
    }

    private fun canonicalCatalogRow(row: CalendarEvent): String =
        listOf(
            row.date.toString(),
            row.id,
            row.eventId.orEmpty(),
            row.titleEn,
            row.titleKm,
            row.kind.name,
            row.basis.name.lowercase(),
            row.sourceIds.distinct().sorted().joinToString(","),
        ).joinToString("\u001f")

    @Test fun full401YearCatalogAndHolyDayCountsMatchManagerPreview() {
        val us = "\u001f"
        val rs = "\u001e"
        val gs = "\u001d"
        fun fmtNote(note: PublicHolidayNote?): String =
            if (note == null) "" else listOf(note.km, note.en, note.question?.km.orEmpty(), note.question?.en.orEmpty()).joinToString(rs)
        fun fmtCancelled(cancelled: CancelledLeave?): String =
            if (cancelled == null) "" else listOf(cancelled.citationEn.orEmpty(), cancelled.citationKm.orEmpty(), fmtNote(cancelled.displayNote)).joinToString(gs)

        val catalogDigest = MessageDigest.getInstance("SHA-256")
        val fullDigest = MessageDigest.getInstance("SHA-256")
        var catalogCount = 0
        var holyCount = 0
        for (year in 1800..2200) {
            val all = EventRepository.forYear(year)
            val catalogRows = all.filter { it.kind != EventKind.HOLY_DAY }
            holyCount += all.size - catalogRows.size
            catalogCount += catalogRows.size

            catalogRows.map(::canonicalCatalogRow).sorted().forEach { line ->
                catalogDigest.update((line + "\n").toByteArray(Charsets.UTF_8))
            }

            all.map { row ->
                val summary = RecurringEvents.summaryForOccurrence(row)
                listOf(
                    row.date.toString(),
                    row.id,
                    row.eventId.orEmpty(),
                    row.kind.name,
                    row.basis.name.lowercase(),
                    row.titleEn,
                    row.titleKm,
                    row.sourceIds.distinct().sorted().joinToString(","),
                    row.officialSourceUrl.orEmpty(),
                    row.citationEn.orEmpty(),
                    row.citationKm.orEmpty(),
                    fmtNote(row.displayNote),
                    fmtCancelled(row.cancelledLeave),
                    summary?.km.orEmpty(),
                    summary?.en.orEmpty(),
                ).joinToString(us)
            }.sorted().forEach { line ->
                fullDigest.update((line + "\n").toByteArray(Charsets.UTF_8))
            }
        }
        assertEquals(30605, catalogCount)
        assertEquals(19839, holyCount)
        // Cross-repo parity digests across 1800–2200: 30,605 catalog rows matching Manager & PWA, plus all 50,444 occurrences matching PWA (HOLY_DAY id normalized as "sil").
        assertEquals(
            "27c15b66ca6f98e5579b642b050b0d383d8cb93e39d421ca09931062d21a9127",
            catalogDigest.digest().joinToString("") { "%02x".format(it) },
        )
        assertEquals(
            "f8908c82b16af2c585e43397647758ad98fff15ea31d5e169a94a243b0c82e85",
            fullDigest.digest().joinToString("") { "%02x".format(it) },
        )
    }

    @Test fun newYearArrivalClockRemainsAsciiAndKhmerUnderArabicLocale() {
        val previous = Locale.getDefault(Locale.Category.FORMAT)
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG"))
            assertEquals("8:48 PM (Official time)", formatNewYearArrivalTime(20, 48, null, isOfficial = true, isKhmer = false))
            assertEquals("ម៉ោង ០៨:៤៨ យប់ (ម៉ោងផ្លូវការ)", formatNewYearArrivalTime(20, 48, null, isOfficial = true, isKhmer = true))
            assertEquals("10:17:24 PM (Official time)", formatNewYearArrivalTime(22, 17, 24, isOfficial = true, isKhmer = false))
            assertEquals("ម៉ោង ១០:១៧:២៤ យប់ (ម៉ោងផ្លូវការ)", formatNewYearArrivalTime(22, 17, 24, isOfficial = true, isKhmer = true))
            assertEquals("4:48 PM (Estimated time)", formatNewYearArrivalTime(16, 48, null, isOfficial = false, isKhmer = false))
            assertEquals("ម៉ោង ០៤:៤៨ ល្ងាច (ម៉ោងប៉ាន់ស្មាន)", formatNewYearArrivalTime(16, 48, null, isOfficial = false, isKhmer = true))

            val april2020 = EventRepository.evaluateCatalog(RecurringEvents.catalog, 2020)
                .single { it.id == "khmer_new_year_1" }
            assertEquals("Khmer New Year – Moha Sankranta 8:48 PM (Official time)", april2020.titleEn)
            assertEquals("ពិធី​បុណ្យ​ចូល​ឆ្នាំ​ថ្មី ប្រពៃណី​ជាតិ – មហា​សង្ក្រាន្ត ម៉ោង ០៨:៤៨ យប់ (ម៉ោងផ្លូវការ)", april2020.titleKm)

            val repo = CatalogRepository(RecurringEvents.catalog)
            val digest = MessageDigest.getInstance("SHA-256")
            for (year in 1800..2200) {
                repo.buildYear(year)
                    .filter { it.kind != EventKind.HOLY_DAY }
                    .map(::canonicalCatalogRow)
                    .sorted()
                    .forEach { digest.update((it + "\n").toByteArray(Charsets.UTF_8)) }
            }
            assertEquals(
                "27c15b66ca6f98e5579b642b050b0d383d8cb93e39d421ca09931062d21a9127",
                digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) },
            )
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous)
        }
    }
}
