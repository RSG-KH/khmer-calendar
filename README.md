<div align="center">

<img src="docs/images/app-logo.png" alt="Khmer Calendar app icon" width="160" />

# Khmer Calendar

[![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031%E2%80%9337)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Offline](https://img.shields.io/badge/Core%20Calendar-Offline-success)](docs/architecture.md)
[![Privacy](https://img.shields.io/badge/Privacy-0%20Ads%20%7C%200%20Trackers-blue)](PRIVACY_POLICY.md)

A privacy-first, ad-free Android calendar built with Kotlin and Jetpack Compose. Browse Khmer lunar dates, Buddhist holy days, holidays and observances, and manage personal events with local reminders.

<a href="https://play.google.com/store/apps/details?id=com.rsgkh.calendar">
  <img src="docs/images/playstore_download.png" alt="Get Khmer Calendar on Google Play" width="220" />
</a>

**[Live Web (PWA) Calendar](https://rsg-kh.github.io/khmer-calendar-pwa/)** — Open the web version in your browser on phones, tablets, and desktops.

<img src="docs/images/cover.jpg" alt="Khmer Calendar Cover" />

</div>

## Key Features

### 📅 Shared Khmer Calendar Engine (1800–2200)

- Gregorian and Khmer lunar dates, Buddhist Era, animal year, Sak, New Year dates, traditional Moha Sangkran arrival estimates, traditional Chinese festivals, and Ganzhi (干支) year/month/day/hour pillars are provided by [Khmer Calendar Engine](https://github.com/RSG-KH/khmer-calendar-engine).
- Calendar algorithms, source references and validation are documented in the [engine project](https://github.com/RSG-KH/khmer-calendar-engine#verification-and-accuracy). Android supplies the interface, translations, personal events and reminders.
- Date details can show Western zodiac signs, elements and ruling bodies, plus a Chinese Ganzhi (干支) table with Year, Month and Day signs and clash animals. The Rising sign and Hour pillar use the selected time; Today starts with the current time in the Today follows zone; other dates start at the saved time (12:00 initially).
- Tapping either astrology table opens its own detail popup. Big 3 adds Sun/Moon/Rising sign descriptions; both popups include matching sign artwork and an **Ask AI** browser action.
- Rising sign uses a chosen location and its IANA time zone. The offline picker includes Cambodian provinces/districts/communes and GeoNames administrative divisions worldwide, with saved places and a custom coordinate/time-zone option. The initial location is Sangkat Voat Phnum, Phnom Penh. Changing location does not shift the displayed clock. Deleting a saved-location chip leaves the current location inputs and edits untouched.

### 🌸 Buddhist Holy Days (*Thngai Seil*)

- Shows Buddhist holy days and Buddhist Shaving Day (*Thngai Kaor*) using the engine's results.
- Lotus artwork marks holy days, with separate visibility settings for the calendar and event lists.

### 🏛️ Holidays & Cultural Observances

- **Unified Moha Sangkran Arrival Time**: Displays verified official arrival times (TVK broadcasts and government decrees, 1997, 2009, 2010–2026 unbroken) and traditional astronomical estimates (2027+) directly in event titles with authentic Khmer 12-hour period descriptors (`ព្រឹក`, `រសៀល`, `ល្ងាច`, `យប់`, `រំលងអធ្រាត្រ`).
- **Official Holiday Calendars (2016–2027)**: Bundled government calendars mark public holidays with their citing subdecree or ministry source, shown in event details.
- **Anniversary Counts**: Commemorations display their anniversary count in both languages, rendered per year from the catalog — ខួបលើកទី៤៧ in Khmer and · 47th with English ordinal suffixes (1st, 2nd, 3rd … 11th–13th, 21st) — alongside official holiday titles from the citing subdecree.
- **Learn More Knowledge**: Each catalog event carries a curated bilingual knowledge summary (bundled from the Khmer Calendar Manager dataset), shown in a Learn more popup that stacks both languages — the app language first. Supplemental holiday articles cover independent public holidays such as the August 17–21, 2020 compensatory leave with date-specific Ask AI questions from `holidayNotes`, while shared public notices in the event details dialog explain postponed or cancelled leave directly on affected dates (April 13–16 and August 17–21, 2020). Calculated Buddhist holy days have an Ask AI action without a bundled summary.
- **On-Device Event Calculation (1800–2200)**: Observances, traditional Cambodian festivals, Chinese festivals and Buddhist holy days are calculated on the device from bundled rules for every supported year, with reviewed date corrections where captured records differ.
- **Cambodian Holidays & Festivals**: Browse public holidays and traditional festivals, including Khmer New Year, Pchum Ben, Water Festival and Royal Ploughing.
- **National & International Observances**: Includes commemorations and UN observances alongside Buddhist holy days.

Same-day event lists show timed personal events first (with start time placed directly in the title row as `{time} {title}`), then untimed personal events, holidays, observances and enabled Buddhist holy days. Each day has one date label; today has a 2% accent tint without changing event-type colors. In the calendar lists and Events tab, titles and times use normal text color while subtitles carry the event-category color. The Events tab supports horizontal swipe gestures to browse between years. Events-tab filters show matching totals for the selected year, search and visibility settings, using localized digits.

### ⏰ Personal Events & Precision Notifications
- **Local SQLite Persistence**: Create, edit, and delete personal events with titles, dates, times, and notes.
- **Advance Reminders**: Set **Remind me before** to 0–180 minutes for each personal event or series. Zero alerts at event time; a positive value adds an earlier alert and still alerts at event time, including across midnight and daylight-saving changes. Messages distinguish upcoming events from events starting now. Khmer labels and notification counts use Khmer numerals; the input uses English digits. Event notifications must be enabled in Settings.
- **Repeating Events**: Repeat every X days, weekly, monthly or yearly, with a required end date and a preview. Choose whether to skip missing month-end or leap-day dates or include the available date. Edit or delete the whole series together.
- **Time Zone Intelligence**:
  - **Display Time Zone**: Choose device local time or Cambodia time (UTC+7) for Today, event display and the daily reminder clock.
  - **Repeating Event Time Zone**: Each series keeps its saved time zone and wall-clock time across daylight saving changes; occurrences are shown in the selected display zone.
- **Local Alarms**: Android's `AlarmManager` schedules reminders on-device. With exact-alarm access it uses precise alarms; otherwise it falls back to inexact alarms that Android may defer. Notification access is required. No remote push server is used.
- **Repeat Reminders**: Configure the daily reminder time and optional additional reminders every 2, 4, 6, 8 or 12 hours. These are separate from an event's repeat schedule.
- **Event-Type Controls**: Choose reminders for personal events, holidays, observances, and Buddhist holy days independently.

Updating from an older version preserves existing events with **0 minutes** of
advance reminder. Returning to an older APK after the database upgrade is
unsupported; see [storage compatibility](docs/architecture.md#events-and-storage).

### 📱 Home Screen Widgets

All five widgets use Android's native `RemoteViews` rendering on Android 12 and newer.

- **Month Widget (4×3)**: Full-month calendar grid with Gregorian and Khmer lunar dates, Buddhist holy days, traditional weekday heading colors, 20% translucent today cell highlight preserving marker colors, event markers row (● holiday, ▲ holy, ■ observance, ★ personal), legend footnote, and interactive date-cell tapping that launches the app directly into that day's date details.
- **Productivity Widget (4×2)**: Date details card featuring a prominent day number (holiday-colored on public holidays/highlighted Sundays), short weekday, short Gregorian month, Khmer lunar month and day, Buddhist Era year, optional Western zodiac sign, and a Holy Day or Shaving Day label when applicable. Today/Tomorrow event lists sit beside the date card, with personal event titles highlighted in personal color. Zodiac names remain in English in either app language. The card adapts to compact widths by hiding detail rows.
- **Focus Widget (4×2)**: Daily events overview featuring full lunar date and BE year badges, a compacted scrollable list of today's events, and scrollable sub-cards for yesterday and tomorrow with individual event click navigation and category colors. Compact spacing keeps all three day lists visible at the standard 4×2 size; larger widgets give the lists more room.
- **Planner Widget (4×2)**: Resizable 29-day agenda centered on today, with a date-range header, timezone and refresh badges, a scrollable day list, weekday-aware week dividers, and color-coded event chips. Timed events come first; tapping a chip opens its event, while tapping the rest of a row opens date details.
- **Glance Widget (4×1, down to 2×1, up to two rows tall)**: Compact view of today's Gregorian and lunar dates, traditional animal year and Sak, timezone, and optional holy-day, Western zodiac and Ganzhi badges. The date tile places the weekday, day number (holiday-colored on public holidays/highlighted Sundays), and timezone emoji on separate lines. It has one refresh button and a yearly animal watermark; compact width keeps the date and traditional year details.
- **App Settings Integration**: Master **Enable widgets** toggle switch under Settings → Widgets. Toggling off uses `PackageManager.setComponentEnabledSetting` to disable all five widget receivers and removes them from the widget picker; it also cancels queued, periodic and midnight widget refreshes. **Add widgets** opens a swipeable chooser with a preview, name and size for each widget, then asks the launcher to add the selected widget when supported.
- **Shared Appearance**: Widgets follow the app's language, theme, accent color, selected time zone and widget font size; changing any setting refreshes installed widgets immediately while the app is open.
- **Global Event Filtering**: Expandable switches in App Settings control Personal events, Public holidays, Observances, and Hide personal event details across all widgets. Buddhist holy days follow app-wide Calendar and Event settings.
- **Dynamic Light & Dark Previews**: Embedded PNG preview thumbnails (`res/drawable-nodpi/` and `res/drawable-night-nodpi/`) reflect the system theme in the Android widget picker. The in-app chooser adjusts its previews to the current app theme.

### 📱 Adaptive Multi-Form-Factor UI
- **Return to Today**: The calendar header selects today, returns to its month, and scrolls the calendar and event list back to the top, including when already viewing the current month.
- **Stable Calendar Width**: Four-, five- and six-row months keep the same calendar and event-list widths in portrait and landscape. Only calendar height changes; screen size and font settings still adapt the layout.
- **Phone Landscape Experience**: Navigation rail tabs dynamically expand across the entire vertical height (`weight(1f)`), delivering ergonomic tap targets without empty dead space.
- **Tablet Landscape 2-Column Layout**: Left column uses a fixed five-row reference width and a consolidated lunar/Gregorian date card. The monthly event list expands up to 2.0× the calendar width. Both columns stay centered together, with small outer margins and a gap between them.
- **Responsive Month Picker**: Jump between months with a 6-column by 2-row layout in landscape mode.
- **Intelligent Scrollbars**: Clean, canvas-based vertical scrollbars appear strictly when content overflows dialog containers.
- **Optical Geometry Balancing**: Event markers (holiday circles, holy day triangles, observance squares) are normalized by minimum dimension for uniform visual balance.

### 🎨 Personalization & Accessibility

- **Astrology defaults**: A master switch hides and skips both optional astrology features while retaining their individual choices. Save separate default time and Rising location preferences; date-popup overrides apply only to that popup.
- **Longer Weekday Names**: Optional calendar headings show Sun–Sat in English and full weekday names in Khmer. Semi-bold headings share a measured size and use available space between neighbors while staying centered over their date columns. On by default under Settings → Calendar.
- **Weekday Colors**: Traditional weekday heading colors, with shades adapted for light and dark themes. On by default under Settings → Calendar; existing saved choices are preserved.
- **Calendar Emphasis**: Ordinary day numbers use medium weight, holidays use semi-bold, and today uses extra-bold with a bold lunar label. Observance markers are squares with sharp corners.
- **Western Zodiac Signs**: The selected-date card, date details and event details show the Western zodiac sign, element and ruling body. On by default under Settings → Astrology & Zodiac.
- **Chinese Ganzhi (干支) Table**: Date details show Year, Month and Day signs and clash animals, plus the Hour pillar when a time is set, with an emoji/name toggle. Date details opens at the current time for Today and uses the saved default time for other dates. Its date header opens the time and location picker when Western zodiac is enabled, or the time wheel when only Ganzhi is enabled. Tapping the table opens the Ganzhi detail popup. On by default under Settings → Astrology & Zodiac.
- **Curated Theme Accents**: Choose from **Blue** (Default), **Lavender**, **Rose**, **Amber**, and **Lime** (*បៃតងចាស់*).
- **Shared Event Colors**: The app and widgets use richer accent and event colors, with teal for personal events. Lotus artwork and the softer animal/zodiac backgrounds retain their original appearance. See the [calendar palette](docs/ui-and-responsive-design.md#calendar-palette).
- **Theme Modes**: Initially follows the system theme; choosing Light or Dark saves that preference. Background accent is on by default, tinting pages and navigation with the chosen accent; turning it off restores neutral backgrounds.
- **Dynamic Font Scaling**: Choose 80%–150% on all devices. Home screen widgets have their own separate 80%–200% font size setting.
- **Bilingual Experience**: Instant switching between Khmer and English with full localization.

---

## Project Structure

```
KhmerCalendar/
├── app/
│   ├── src/main/
│   │   ├── java/com/rsgkh/calendar/
│   │   │   ├── MainActivity.kt          # Entry point
│   │   │   ├── TodayRefresh.kt          # Visible-only today-date refresh polling
│   │   │   ├── data/
│   │   │   │   ├── AppPreferences.kt    # Settings (theme, accent, font scale, timezone, widgets)
│   │   │   │   ├── Birthplaces.kt       # Offline location catalogs and saved places
│   │   │   │   ├── CustomEventRepository.kt # Personal event CRUD (local persistence)
│   │   │   │   ├── EventRepository.kt   # Catalog/engine event models & bounded year cache
│   │   │   │   └── RecurringEvents.kt   # Built-in observance recurrence rules
│   │   │   ├── domain/
│   │   │   │   ├── EventRepeat.kt       # Personal event repeat schedules & fallbacks
│   │   │   │   ├── KhmerCalendar.kt     # Shared-engine date adapter & lunar labels
│   │   │   │   ├── KhmerDateDetails.kt  # Engine results & Android formatting
│   │   │   │   ├── WesternBig3.kt       # Selected time/place adapter for Sun, Moon and Rising
│   │   │   │   ├── Coordinates.kt       # Decimal/DMS coordinate parsing
│   │   │   │   └── Zodiac.kt            # Western zodiac signs & elements
│   │   │   ├── i18n/
│   │   │   │   ├── CalendarWords.kt     # Khmer/English month, day & number words
│   │   │   │   └── L.kt                 # Offline localization dictionary access
│   │   │   ├── notifications/
│   │   │   │   ├── EventNotifications.kt # Exact alarm scheduling & grouping
│   │   │   │   ├── ReminderPlanner.kt   # Push time & repeat interval planning
│   │   │   │   └── ReminderWork.kt      # Background executor for reminder work
│   │   │   ├── widgets/
│   │   │   │   ├── FocusWidgetRenderer.kt # Three-day event widget
│   │   │   │   ├── GlanceWidgetRenderer.kt # Compact date widget and badges
│   │   │   │   ├── MonthWidgetRenderer.kt # Month grid and event markers
│   │   │   │   ├── PlannerWidgetRenderer.kt # Native 29-day agenda widget
│   │   │   │   ├── ProductivityWidgetRenderer.kt # Date details and two event lists
│   │   │   │   ├── WidgetDataSource.kt  # IO snapshot loading & filtering
│   │   │   │   ├── WidgetNavigation.kt  # Widget tap intents into app date/event details
│   │   │   │   ├── WidgetPalette.kt     # Day/night widget color providers
│   │   │   │   ├── WidgetPolicy.kt      # Pure date & event-filtering policies
│   │   │   │   ├── WidgetRefreshControl.kt # Shared refresh button and press feedback
│   │   │   │   ├── WidgetRefreshWorker.kt # WorkManager scheduled refresh worker
│   │   │   │   ├── WidgetRemoteViews.kt # Shared sizing, rendering and click actions
│   │   │   │   ├── WidgetUpdater.kt     # WorkManager & AlarmManager scheduler
│   │   │   │   ├── WidgetReceivers.kt   # Receiver components & system restores
│   │   │   │   └── WidgetStrings.kt     # Localized string formatters & Khmer time
│   │   │   └── ui/
│   │   │       ├── AstrologyDetails.kt  # Big 3/Ganzhi popups, sign details and AI queries
│   │   │       ├── BirthplaceLabels.kt  # Catalog location names in the current language
│   │   │       ├── CalendarApp.kt       # Main screens, responsive nav & widget settings
│   │   │       ├── CalendarLayout.kt    # Stable month widths, column caps & grid sizing
│   │   │       ├── CalendarWeekdayHeader.kt # Font-aware weekday fitting & column alignment
│   │   │       ├── CopyTextButton.kt    # Copy icon with copied confirmation feedback
│   │   │       ├── CustomEventEditor.kt # Personal event editor with native pickers
│   │   │       ├── EventRepeatEditor.kt # Repeat choices, end date, switches & preview
│   │   │       ├── NotificationSettings.kt # Notification preference screens
│   │   │       ├── Previews.kt          # Compose previews
│   │   │       ├── RequiredFieldLabel.kt # Accent asterisk label for required fields
│   │   │       ├── Scrollbars.kt        # Zero-recomposition dynamic scrollbar
│   │   │       ├── SelectionChip.kt     # Shared filter-chip for filters & repeat choices
│   │   │       ├── SettingsControls.kt  # Reusable settings rows & dropdowns
│   │   │       ├── Theme.kt             # Material 3 tokens, accents, & readableSp
│   │   │       ├── TimeAndLocationDialog.kt # Time, catalog and custom-location picker
│   │   │       ├── TimeInput.kt         # Shared HH:mm input and picker action
│   │   │       ├── LocationChoices.kt   # Administrative choices and search ranking
│   │   │       ├── SavedLocationChips.kt # Reusable saved-location controls
│   │   │       ├── WeekdayColors.kt     # Traditional weekday colors for light & dark
│   │   │       └── WidgetAddDialog.kt   # Swipeable widget chooser and add request
│   │   ├── resources/
│   │   │   ├── event-knowledge.json     # Offline event background and reading links
│   │   │   ├── khmer-calendar-data.json # Event catalog: rules, dated records, official calendars, overrides & sources
│   │   │   └── translations.tsv         # Offline localization dictionary
│   │   └── assets/
│   │       ├── birthplaces/             # Offline administrative points, zones and attribution
│   │       ├── NOTICE.txt               # App & data catalog attribution notices
│   │       ├── app-LICENSE.txt          # App's Apache 2.0 license
│   │       ├── engine-LICENSE.txt       # Shared engine's Apache 2.0 license
│   │       └── engine-NOTICE.txt        # Engine's upstream attribution notices
│   ├── src/test/
│   │   └── java/com/rsgkh/calendar/     # Robolectric & JUnit unit test suites
│   ├── src/sharedTest/
│   │   └── java/com/rsgkh/calendar/     # Shared Compose UI scenario tests (unit + device)
│   └── src/androidTest/
│       └── java/com/rsgkh/calendar/     # Instrumentation tests (device/emulator)
├── docs/                                # In-depth technical architecture & guides
├── tools/                               # Event audit scripts & translation editor
└── translations/
    └── catalog.json                     # Primary translation catalog
```

---

## Building the Project

### Prerequisites
- **JDK 25** (auto-provisioned by Gradle toolchain resolution if absent)
- **Android SDK Platform 37.2** (targetSdk 37, minSdk 31)
- **Gradle 9.9.3** (bundled via `gradlew`)

Gradle downloads the pinned shared engine release and verifies its checksum during the build. See [Shared Calendar Engine](docs/shared-engine.md) for updates and offline builds. The installed app needs no network access.

### Build Commands
```powershell
# Build Debug APK
.\gradlew.bat assembleDebug

# Build Unsigned Release APK
.\gradlew.bat assembleRelease

# Run Unit & Robolectric UI Tests
.\gradlew.bat testDebugUnitTest

# Run Connected Instrumentation Tests (on Device/Emulator)
.\gradlew.bat connectedDebugAndroidTest

# Run Android Lint
.\gradlew.bat lintDebug
```

Output APKs:
- **Debug**: `app/build/outputs/apk/debug/app-debug.apk`
- **Release**: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## Technical Documentation

Android architecture, integration and developer guides are maintained in the [`docs/`](docs/README.md) directory:

- 📦 **[Shared Calendar Engine](docs/shared-engine.md)**: Release dependency, checksum verification, upgrades and migration behavior.
- 📖 **[System Architecture](docs/architecture.md)**: Engine adapters, event repository pipeline and exact alarm subsystem.
- 🎨 **[UI & Responsive Design](docs/ui-and-responsive-design.md)**: Phone vs. tablet layouts, landscape navigation rail distribution, dynamic scrollbar modifier, and font scaling architecture.
- 🛠️ **[Development & Testing Guide](docs/development-and-testing.md)**: Environment configuration, test suite details, translation tool setup, and dataset generation pipelines.
- **[Stability & Performance](docs/stability-and-performance.md)**: Runtime safeguards, verification coverage and remaining measurement limits.
- 📜 **[Recurring Event Rules](docs/recurring-event-rules.md)**: App recurrence definitions, engine mapping and reviewed date overrides.
- 🗃️ **[Bundled Event Data](docs/reference-event-database.md)**: Event catalog schema, official holiday calendars, provenance and maintenance.

---

## Translation & Localization

UI text and calendar vocabulary are managed through [`translations/catalog.json`](translations/catalog.json). Built-in event titles, citations and background information are maintained in the bundled event JSON resources; license and notice assets retain their original text.

A local web editor is included for seamless translation maintenance:
```cmd
cd tools\translation
Start.cmd
```
For detailed workflow instructions, consult the [Translation Tool Guide](tools/translation/README.md).

---

## Privacy & Open Source Philosophy

- **Zero Network Permissions**: The application does not request the Android `INTERNET` permission. Library permissions merged from dependencies (`ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`) are explicitly stripped in the manifest. The **Ask AI** action in Learn more and astrology details opens the browser in Google AI mode (Custom Tab), with event context or the displayed astrology signs. These queries are passed to the browser only when tapped; the app holds no network permission.
- **Zero Advertising or Telemetry**: No third-party SDKs, analytics, or tracking services are bundled.
- **Local Data Ownership**: Personal events and repeat schedules are stored in app-private SQLite; settings and saved location labels, coordinates and time zones use Android SharedPreferences. No device location access is requested. Android may back up these files or transfer them to a new device when device backup is enabled; reminder delivery state is excluded. See the [Privacy Policy](PRIVACY_POLICY.md).

For complete details on our data practices and user controls, read our [Privacy Policy](PRIVACY_POLICY.md).

### Credits & Attribution
- Calculations use [Khmer Calendar Engine](https://github.com/RSG-KH/khmer-calendar-engine). The bundled [engine notices](app/src/main/assets/engine-NOTICE.txt) retain its upstream attribution.
- Dated events and government holiday sources are documented in [Bundled event data](docs/reference-event-database.md).

### License
Released under the open-source [Apache 2.0 License](LICENSE). The app [license](app/src/main/assets/app-LICENSE.txt), the engine's [license](app/src/main/assets/engine-LICENSE.txt) and [upstream notices](app/src/main/assets/engine-NOTICE.txt), and the app & catalog [notices](app/src/main/assets/NOTICE.txt) are bundled with the app.
