# Bundled event data

The Android app packages its event catalog in [`khmer-calendar-data.json`](../app/src/main/resources/khmer-calendar-data.json) — one versioned JSON resource (`schemaVersion: 4`) holding recurrence rules, recorded date lists, official holiday calendars, reviewed date overrides, verified New Year arrival records, and their sources. It is app data, separate from the [shared calculation engine](shared-engine.md). Version 0.4.0 replaced the former three-resource pipeline (the 3,246-row captured snapshot, the precomputed engine date cache and the runtime rules TSV) with this single catalog.

`dataVersion` inside the file tracks catalog data revisions independently of the app version. Titles for catalog events are stored in the catalog itself, including `{anniversary}` placeholders resolved per year; only the holy-day label comes from the shared app translations.

## Catalog structure

| Top-level field | Contents |
| --- | --- |
| `schemaVersion` | Catalog schema major version; the current bundle is `4` |
| `dataVersion` | Data revision of this bundle (`0.6.1`, Manager `497c7de` workspace revision `40`) |
| `sources` | Provenance records referenced by `sourceIds` elsewhere (with optional `referenceKm` for Khmer citations) |
| `events` | 142 event definitions: 115 recurring rules and 27 recorded historical/heritage dates |
| `holidayNotes` | Optional shared holiday note dictionary referenced by `holiday.noteId` (plain editorial strings or public `{ km, en, question? }` notices) |
| `holidayCalendars` | Official public-holiday calendars, one per year (2016–2027) |
| `overrides` | Reviewed per-year date replacements for specific events |
| `newYearArrivals` | 19 verified traditional Moha Sangkran arrival records (1997, 2009, 2010–2026 unbroken) |

### Sources

Each source records `id`, `kind` (`government`, `calendar`, `other` or `historical`), `title`, `publisher` and optional `url`, `reference`, `referenceKm`, `publishedOn` and `notes`. The bundle carries 72 sources: 29 `government` — the annual and standalone amendment holiday subdecrees for 2016–2027, the [2025 Ministry of Economy and Finance calendar](https://mef.gov.kh/calendar-holiday-2025/), the [2026 Legal Reform Committee calendar](https://lrc.gov.kh/en/annual-holiday-calendar-2026/) and the [Ministry of Culture and Fine Arts intangible heritage list](https://mcfa.gov.kh/intangible-cultural-heritage/), plus TVK Moha Sangkran broadcasts and AKP reports for the New Year arrival records and Population Day — 10 `calendar` sources (the [Khmer Lunar Calendar website](https://khmer-lunar-calendar.com/) capture of 10 September 2026 that reviewed the event definitions, and pagoda calendars from Wat Ratanarangsey and Wat Kiryvongsa Bopharam), 31 `other` sources (news, ILO, MPWT, and travel articles backing arrival and observance records, plus UNESCO element pages, World Heritage entries, MOWCAP Memory of the World register records, member-state profiles, Committee decisions and announcements covering Cambodia's UNESCO heritage and membership entries), and 2 `historical` sources: the research dossier set establishing event origin years and UNESCO's record of the 2001–2005 Masterpieces proclamations. Official holiday details cite the first government source carrying `referenceKm`/`reference` or `url` (`notes` are internal metadata, never shown as citations); other events keep their `sourceIds` without a displayed citation.

### Events

Each event has `id`, `kind` (`observance`, `traditional` or `historical`), bilingual `names`, `sourceIds`, and one of two date carriers:

- **`rule`** (115 events): engine `RecurrenceRule` fields (inheriting the event's `id` and omitting default values such as `offset: 0`, `duration: 1`, `fromYear: 1800`, `throughYear: 2200`, `monthPolicy: "exact"`) — 75 `solar` (including the 2026 split into `world_population_day` for 1990–2025 and `national_population_day` from 2026 onward), 25 `khmer_lunar`, 3 `solar_nth_weekday`, the 3 Khmer New Year stages, and 9 traditional Chinese festivals (`chinese_festival` with `monthPolicy: "cn-reference-utc8"` across 1900–2100). Optional `anniversaryBase` inserts `year − anniversaryBase` into the `{anniversary}` title placeholder (English renders an ordinal suffix, e.g. `· 47th`; Khmer renders Khmer numerals, e.g. `ខួបលើកទី៤៧`). `historical` events may set `originalDate`, before which occurrences are suppressed.
- **`dates`** (27 events): explicit ISO date lists for fixed heritage and historical origin milestones (1886–2026). These are emitted as `DateBasis.RECORDED` without calculation.

### New Year arrival records

`newYearArrivals` carries 19 verified Moha Sangkran arrival times (1997, 2009, and 2010–2026 unbroken) from TVK national broadcasts, pagoda calendar proclamations and contemporaneous press coverage. Each record pins `year`, `localDate`, `localTime` (with optional `precision` and `interpretedOffset`), an evidence `status`/`grade` (only `status: "evidenced"` and `role: "traditional_arrival"` are promoted as official broadcast times; `disputed` entries fall back to the engine estimate), `sourceIds`, and zone attribution fields (`zoneStated`, `interpretedZone`, `zoneBasis`) recording how the printed time was interpreted.

At runtime the repository prefers a verified `evidenced` record — tagged official, `ម៉ោងផ្លូវការ` — on its `localDate` and otherwise falls back to the engine's traditional `arrivalEstimate` on the calculated start date, tagged estimated, `ម៉ោងប៉ាន់ស្មាន`. The resolved phrase uses Khmer 12-hour period descriptors (`ព្រឹក`, `រសៀល`, `ល្ងាច`, `យប់`, `រំលងអធ្រាត្រ`) and is appended to the Moha Sangkran title only on that arrival date; the record's sources are merged solely into that matching occurrence.

### Holiday calendars and overrides

Each `holidayCalendars` year carries `coverage` (`complete` for all bundled years), calendar-level `sourceIds`, and `holidays` with `id`, `dates`, optional `eventId` (linking a catalog event so `names`, `sourceIds`, and `{anniversary}` counts inherit cleanly unless overridden), optional `status` (defaults to `active`; `cancelled` entries annotate matching `(OBSERVANCE, eventId, date)` rows with `cancelledLeave` metadata and are skipped as active holidays), and optional `noteId` referencing `holidayNotes`. Years 2016–2027 are bundled with 290 records total: 286 `active` off-days across 281 distinct dates (including May 20, 2018 Remembrance Day via Sub-Decree No. 19, December 29, 2024 Peace Day via Sub-Decree No. 01, and August 17–21, 2020 compensatory leave via Sub-Decree No. 101) plus 4 `cancelled` leave entries on April 13–16, 2020.

`overrides` pin a specific `eventId`/`year` to explicit `dates`, with a mandatory `sourceId` and `reason`. They preserve reviewed differences between captured records and the calculation — the 2005–2019 three-day King Sihamoni birthday holiday blocks (where the rule yields only May 14), 3 Chinese festival parity overrides (Qingming 2009 & 2029, Zongzi 2013) and 4 International Day of Peace overrides (1998–2001), where UN General Assembly opening dates moved the observance off its third-Tuesday rule. Overridden occurrences use `DateBasis.CORRECTED`.

### Event knowledge companion

The companion `event-knowledge.json` resource (`formatVersion: 2`) bundles the manager's curated knowledge dataset (`117,044` bytes, SHA-256 `afbc4963bd80c112217e46006c89d41fa260114e495aab376345712ffe60aa2e`) alongside `khmer-calendar-data.json` (`135,353` bytes, SHA-256 `60fb4e956dc5d574daae4271205b355de523607e12a27b22224c726efee550ee`). It holds 142 bilingual event summaries keyed by `id`, plus supplemental `holidayEntries` (`year`, `holidayIds`, `summary_km`, `summary_en`) for independent holidays — specifically the five August 17–21, 2020 compensatory holidays. `RecurringEvents.summaryForOccurrence` resolves each occurrence to either its catalog summary (such as April 13–16, 2020 observances) or its independent holiday article, while `holidayNotes` supplies the localized public postponement notice on all nine affected 2020 dates and the date-prefixed Ask AI question for August 17–21. `RecurringEventsTest` and `EventRepositoryTest` enforce complete 1:1 coverage, checksums, and 401-year parity (`30,605` catalog occurrences and `19,839` holy days across 1800–2200).

## Runtime loading and precedence

`RecurringEvents` parses the catalog lazily on first use. For each requested year, `EventRepository.buildYear` layers:

1. Recorded `dates` entries falling in the year (`RECORDED`).
2. Rule events within `fromYear`..`throughYear`, evaluated by the engine with any year override passed as an `EventDateOverride` (`CALCULATED`, or `CORRECTED` when the override supplies the dates).
3. The year's official holiday calendar, which promotes matching calculated occurrences — or adds new events — to `EventKind.HOLIDAY` with `DateBasis.OFFICIAL`, merging citations, source references, and optional `displayNote`; `cancelled` entries keep the occurrence as an observance while attaching `cancelledLeave` metadata.
4. Buddhist holy days, computed day by day from the engine (`KHMER_LUNAR`).

For the first New Year stage (`khmer_new_year_1`), both the calculated occurrence and any official holiday promotion append the resolved Moha Sangkran arrival time to the title and merge the arrival record's sources, as described above.

Every supported year 1800–2200 is built this way on demand, with at most 12 years retained in a synchronized least-recently-used cache. Outside 2016–2027 no event is marked as an official holiday; a calculated festival date alone never establishes government leave.

Normal builds package the committed catalog; there is no on-device database, precaching job or network request for built-in events.

## Provenance and limits

The catalog's event definitions were compiled by reviewing the publicly rendered Khmer Lunar Calendar website, captured on 10 September 2026 across 372 months and 11,323 consecutive dates (3,246 event occurrences). Full provenance, validation datasets and curation tools are maintained in the [Khmer Calendar Manager](https://github.com/RSG-KH/khmer-calendar-manager) repository. The review established what the website displayed, not independent historical validation: ceremony occurrence, cancellations and future holiday decisions require year-specific government records, which is exactly what the official holiday calendars and overrides carry, with their limits stated above.

Chinese festivals are evaluated dynamically via `ChineseLunisolarEngine` for years 1900–2100 (`DateBasis.CALCULATED`), with 3 explicit overrides for historical parity. Anniversaries and other counts inherit the catalog's `anniversaryBase` values and are only as accurate as the reviewed definitions.

## Maintenance

Edit `khmer-calendar-data.json` directly, keeping event IDs stable and recording sources for any new or changed dates:

- Adding an official holiday year: append a `holidayCalendars` entry with its subdecree source, then extend `EventRepositoryTest`'s expectations.
- Correcting a calculated date: add an `overrides` entry with `sourceId` and `reason`; tests will then expect the corrected dates.
- Changing a rule: update the event's `rule`, then re-run the tests below.

`RecurringEventsTest` compares every rule against the committed captured-occurrence fixture [`recurrence-reference.tsv`](../app/src/test/resources/recurrence-reference.tsv) for 2000–2030, allowing exactly the documented King Sihamoni birthday differences (which the repository layer resolves through overrides). `EventRepositoryTest` re-checks catalog coverage, engine parity for calculated events and holy days across sampled years, the recorded Chinese festival and milestone dates, and every official calendar's day counts, URLs and citations. Run `.\gradlew.bat testDebugUnitTest` after any catalog change.

Website capture and curation tools are maintained in the [Khmer Calendar Manager](https://github.com/RSG-KH/khmer-calendar-manager).
Android's retired local capture receiver and duplicate 2025/2026 government-date
file have been removed; their history remains in Git. Government citations remain
in the catalog and beside the festival-date assertions in `CalendarReferenceTest`.
The independent `tools/generate-calendar-reference.cjs` tool is retained solely
to regenerate the pinned MomentKH calculation fixture, not event captures.
