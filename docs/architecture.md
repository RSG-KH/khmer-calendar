# System architecture

Khmer Calendar is an offline Kotlin/Jetpack Compose Android app. It uses a released calculation library and bundles its event data. The installed app has no Internet permission, telemetry or advertising SDKs.

```mermaid
flowchart TD
    Engine[Shared Khmer Calendar Engine] --> Adapters[Android date adapters]
    Catalog[Bundled event catalog JSON] --> Recurring[RecurringEvents]
    Engine --> Recurring
    Adapters --> Events[EventRepository]
    Recurring --> Events
    Events --> UI[Compose UI]
    Adapters --> UI
    Custom[CustomEventRepository: SQLite] --> UI
    Events --> Widgets[Home screen widgets]
    Custom --> Widgets
    Events --> Planner[ReminderPlanner]
    Custom --> Planner
    Preferences[AppPreferences] --> UI
    Preferences --> Planner
    Preferences --> Widgets
    Planner --> Alarms[AlarmManager and notification receivers]
    Widgets --> WidgetRefresh[WorkManager and midnight alarm]
```

## Calendar integration

The [shared engine integration guide](shared-engine.md) describes the pinned dependency, API boundary, Android adapters and upgrade checks. The engine owns lunar conversion, traditional year transitions, holy days, New Year dates and recurrence evaluation across the app's **1800–2200** range, plus Ganzhi pillars and Western zodiac calculations within their supported ranges. Android owns `LocalDate` conversion, localized labels, optional astrology presentation and the date-details time picker. The popup calls each astrology calculator only while its corresponding setting is enabled. The Ganzhi day pillar in `KhmerDateDetails` is lazy, so ordinary date views do not calculate it when Chinese Ganzhi is hidden.

Calculation algorithms and supporting evidence are maintained in the engine project. Android tests verify that the app continues to consume its results correctly when the dependency changes.

`ui/CalendarLayout.kt` owns calendar-tab width constraints, the 1.25× fixed five-row reference-height ratio, the tablet event-list limit of 2.0× calendar width, and column centering. A lightweight sizing slot measures shared headings/standard legend and a spacer for exactly five grid rows before the visible layout is measured and placed. It is independent of the current month and its personal events, keeping column widths constant across four-, five- and six-row months in both orientations. Visible rows retain their natural height and actual count. It replaces the previous `onSizeChanged`/state feedback that resized the tab on a later frame. Both slots have fixed keys and live only with the calendar composition.

`ui/CalendarWeekdayHeader.kt` measures all seven labels in the current font and centers each over its date column. It fits one shared size using neighboring text widths and row edges, allowing long names to use adjacent empty space. `Theme.kt` shares event-color helpers with `WidgetPalette.kt`; its separate artwork palette preserves animal/zodiac tints independently of foreground accents. See the [UI design guide](ui-and-responsive-design.md) for spacing, emphasis and marker shapes.

## Events and storage

`EventRepository` builds every supported year (1800–2200) on demand and retains at most 12 years in a synchronized least-recently-used cache. Event objects carry both Khmer and English titles. Each year is layered from the bundled event catalog (`khmer-calendar-data.json`) and the shared engine: recorded date lists (fixed heritage milestones), engine-evaluated recurrence rules (including dynamic Chinese festivals for 1900–2100) with reviewed per-year date overrides, official government holiday calendars for 2016–2027 that promote matching occurrences to cited public holidays, and Buddhist holy days computed day by day from the engine. The calendar grid and date details use the engine directly. User-created events come from a separate repository and are combined with built-in events by the UI and reminder planner.

| Event kind | Source |
| --- | --- |
| `HOLIDAY` | Date from an official government holiday calendar (2016–2027), carrying the citing subdecree or ministry source |
| `OBSERVANCE` | Recorded date lists, calculated recurrence results, or recurrence dates corrected by a reviewed override |
| `HOLY_DAY` | Shared engine holy-day result, computed per day for the requested year |
| `CUSTOM` | User-created event stored locally |

The [bundled data guide](reference-event-database.md) describes the event catalog: recurrence rules, dated records, official holiday calendars, date overrides and their sources. The [recurrence guide](recurring-event-rules.md) describes how catalog rules map to engine inputs. Engine upgrades do not replace these definitions or records.

`CustomEventRepository.kt` stores events in `custom-events.db`:

| Column | Value |
| --- | --- |
| `id` | UUID primary key |
| `title` | Event name, up to 120 characters |
| `date` | Gregorian date, `YYYY-MM-DD` |
| `time` | Scheduled time, `HH:mm` |
| `notes` | Optional description, up to 2,000 characters |
| `remind` | Reminder eligibility |
| `zone_id` | Saved IANA time zone |
| `offset_seconds` | Saved UTC offset, when available |
| `repeat_frequency` / `repeat_until` | Optional custom series rule and inclusive end date |
| `repeat_interval` | Number of days for a Days series; defaults to 3 |
| `include_thirty` / `include_february` | Independent fallback choices for missing month-end dates |
| `remind_after` | Save instant; earlier occurrences cannot send retrospective reminders |
| `reminder_minutes_before` | Per-event advance reminder, 0–180 minutes; defaults to 0 |

Database version 3 adds nullable recurrence metadata to existing rows, preserving
their dates, saved offsets, notes and reminder eligibility. One row represents a
whole series. `EventRepeat` generates civil dates lazily from the original anchor;
February and 30-day fallbacks never shift later months. All repeat modes require
an end date within 1800–2200. Yearly February 29 series can skip non-leap years or
include February 28.

Database version 4 adds `reminder_minutes_before` with a zero default, preserving
existing event times and reminder behavior. The editor validates this value and
keeps it when editing an event or series; storage also rejects out-of-range values.

Upgrades from database versions 1, 2 and 3 apply the missing migrations in order,
without recreating the event table. Existing IDs, notes, reminder eligibility,
saved time zones/offsets and recurrence rules are retained; version 1 events keep
their original Cambodia-time interpretation. Existing events receive no advance
alert until the user chooses a positive value. App replacement reschedules the
single next alarm using the existing receiver and notification channel, retaining
the stale-alarm and duplicate-delivery guards.

This is forward upgrade compatibility. Installing an older APK over an upgraded
installation is unsupported: older repository helpers have no downgrade handler
and cannot open a version 4 database. Do not clear or recreate user data to work
around that limitation.

Daily and weekly previews use an arithmetic, indexed date list: the editor can
read the exact count, first dates and last date without allocating every occurrence.
Monthly and yearly previews retain only their bounded civil-month candidates.

Calendar and Events expand only the years being viewed, projecting each occurrence
from its saved zone into the selected display zone. Occurrence IDs include the
source date, with a separate series ID for editing and deletion. Both operations
apply to the entire series. Editing a series keeps its original date, wall time and
zone; switching a single event to a series anchors it in the editor's displayed zone.

Database helpers retain the application context. Activity, reminder and widget
access uses scoped helpers, and every query closes its cursor. Invalid stored
event rows are skipped individually without deleting their raw data or hiding
valid neighbors.

## Preferences and locations

`AppPreferences` stores settings in `appearance` SharedPreferences and recovers
invalid values individually. `SavedBirthplaces` stores reusable places in the
`birthplaces` preferences; the default Rising place is stored separately in
`appearance`. Place records include a label, coordinates, IANA time zone and,
for catalog entries, source identity and dataset version. No GPS permission is used.
`BirthplaceCatalog` reads bundled assets on IO threads and keeps at most two
country documents per dialog instance. Compose cancels location-loading effects
when their keys change or the dialog leaves composition.

Android backup and device transfer include events, settings and saved places when
enabled by the device. Both backup rule files exclude `reminder-state.xml`, whose
scheduled/delivered timestamps belong to the current device.

## Reminders and notifications

The application schedules local event notifications without Google Play Services or Firebase Cloud Messaging (FCM). Android notification permissions, alarm access and power restrictions affect delivery.

### Architecture
- **`EventReminderReceiver`** (in `notifications/EventNotifications.kt`): Broadcast receiver triggered by Android's `AlarmManager.setExactAndAllowWhileIdle` for precision alarms.
- Without exact-alarm access, scheduling falls back to `setAndAllowWhileIdle`; Android may defer delivery.
- **`ReminderWork`**: A single background executor serializes scheduling and delivery using the application context. Broadcast receivers use `goAsync()` and finish their pending result in `finally`, including when work fails.
- **`ReminderRestoreReceiver`** (in `notifications/EventNotifications.kt`): Re-calculates and re-registers the next upcoming alarm upon device restart (`ACTION_BOOT_COMPLETED`), package replacement, clock adjustment (`Intent.ACTION_TIME_CHANGED`, whose action string is `android.intent.action.TIME_SET`, or `ACTION_TIMEZONE_CHANGED`), or exact-alarm permission changes.
- **Single Next-Alarm Queue**:
  - Rather than filling Android's alarm table with hundreds of future alarms, the app calculates the immediate next event moment and schedules a single alarm.
  - When that alarm fires, notifications are posted, and the queue automatically schedules the subsequent alarm.
  - Built-in years are loaded only when at least one built-in reminder category is eligible. Custom-only reminders use their saved event schedules directly.

### Event-type controls

Notification settings provide separate **Push custom**, **Push holidays**, **Push observances**, and **Push Buddhist holy days** switches before **Push time**. Custom, holiday and observance choices default to on; the master notification switch and holy-day reminders default to off. Turning off **Buddhist holy days in events** hides **Push Buddhist holy days** and suppresses its reminders while preserving the saved on/off choice. Showing holy days again restores that choice. Holy-day reminders require both switches to be on. The planner applies these choices to initial reminders and repeats, and alarm delivery rechecks current settings before posting. Disabling every eligible category leaves no alarm scheduled.

Settings changes reschedule alarms only when reminder enablement, event categories, holy-day event visibility, push time, repeat interval or **Today follows** changes. Appearance and calendar display settings leave the existing alarm in place. Language changes update the channel labels; delivery reads the current language. Custom-event edits, permission changes, app resume and system restore broadcasts still refresh the next alarm.

### Time-Zone Intelligence

- **"Today Follows" Setting**:
  - `Local Time`: Follows the device's current time zone and adjusts automatically during travel or daylight saving time.
  - `Cambodia (UTC+7)`: Fixed to Phnom Penh time regardless of device location.
- **Built-in Events**: Reminders trigger at the configured daily push time in the zone selected by **Today follows**: the device's local zone or Cambodia (UTC+7). Changing this setting or the device time zone reschedules the next alarm.
- **Custom Events**: Every eligible event has an event-time alert. A positive **Remind me before** value adds one alert 1–180 elapsed minutes earlier, converting cleanly if the user switches display time zones. Zero means only at event time. Event dates and times in lists, notifications and navigation remain the original appointment time, even when an advance alert falls on the previous day. An advance time that has already passed is skipped; the event-time alert remains. Messages use localized “Starts in X minutes” and “Starting now” wording. Delayed delivery uses the remaining minutes, or a neutral “Event reminder” once the event is more than a minute past, instead of making an inaccurate countdown claim.
- **Custom series**: Each date resolves in the saved zone, keeping its wall time across DST. Future gaps move forward by the gap; future folds choose the first offset. The original occurrence retains its saved offset. The planner lazily searches from the current day for the next eligible occurrence, including distant leap years, while retaining the single-alarm queue. Past anchors can have future reminders, but occurrences at or before the save instant are suppressed.
- **Repeats**: Configurable periodic repeats (**Off**, 2, 4, 6, 8, or 12 hours) use elapsed hours from the daily push time for built-ins or the event time for custom events, and stop at midnight ending the event day in the corresponding zone. An advance alert is sent once and does not shift this repeat schedule. Daylight-saving gaps move a nonexistent push time forward by the gap; repeated clock times use the first occurrence for the initial reminder.

The UI reads today's date immediately when the activity becomes visible and every 30 seconds while its lifecycle is at least `STARTED`, including visible multi-window use. Polling stops when the activity is hidden and restarts with an immediate read when it returns. This keeps the Today marker current across midnight or device clock changes without hidden UI polling. Date details takes a separate one-time current-time snapshot on opening Today's popup and does not refresh it while open. Reminder delivery is independent: `AlarmManager` invokes its receiver, and the manifest-registered restore receiver recalculates the next alarm after system date/time or time-zone changes, reboot, app replacement and exact-alarm access changes.

---

## Home Screen Widgets

Khmer Calendar renders all five home screen widgets with Android `RemoteViews`. The manifest provider names stay stable across app updates so launcher placements and widget IDs can carry over.

- **Month (`MonthWidgetRenderer`)** displays an interactive four-, five-, or six-week grid with Gregorian and Khmer lunar dates, Buddhist holy days, traditional weekday colors, event markers and a legend. The width stays within $1.25\times$ the height and the translucent today highlight preserves marker colors.
- **Productivity (`ProductivityWidgetRenderer`)** shows Khmer lunar and Gregorian details next to the Today and Tomorrow lists. Narrow widths hide optional detail rows. Zodiac names remain in English in Khmer mode.
- **Focus (`FocusWidgetRenderer`)** shows lunar date and Buddhist Era badges with scrollable Today, Yesterday and Tomorrow lists. Each row opens its own event or date.
- **Planner (`PlannerWidgetRenderer`)** shows a 29-day agenda centered on today. It draws week dividers from the first-day-of-week setting, lists timed events first, and lets taps open events or date details.
- **Glance (`GlanceWidgetRenderer`)** fits a date tile and the current Gregorian, lunar and traditional year details into a resizable 4×1 widget. The last detail row adapts from a compact traditional year to optional badges and shows the app version when space allows.

Focus, Productivity, Month and Glance use launcher-reported size buckets with an orientation-based fallback. Focus, Productivity and Planner pass their lists directly to Android as `RemoteCollectionItems`. Planner uses one layout for the current size so the delayed scroll-to-today update reaches its list. Oversized size maps use a single layout to keep the complete event list within Binder limits where possible.

Focus and Productivity order each day's events like the app: timed personal events in chronological order, untimed personal events, holidays, observances, then holy days. Equal-time personal events retain their saved order. This also applies to yesterday/tomorrow cards; hiding personal details keeps the combined personal-event count first.

All widgets follow the dedicated **Font size** setting in the Widgets section of app settings (`widgetFontScale`, 80%–200%), decoupled from the in-app font size. At large zoom levels the adaptive layouts drop optional detail rows and collapse non-essential text to safeguard against home screen clipping.

The **Add widgets** action in settings opens a swipeable in-app chooser with widget names, target sizes and previews matching the current app theme. `WidgetAddDialog` loads the supplied light/dark PNG through a resource context whose night mode matches the app appearance, independently of the device theme. No color-inversion filter is applied. It uses Android's widget pinning request for the selected widget when the launcher supports that flow.

`WidgetDataSource` builds the full-month lunar grid only for Month. Each snapshot reads personal events once, expands the necessary date window and groups occurrences by date. Month markers reuse that snapshot, including yesterday and tomorrow across month and year boundaries. The snapshot records today's public-holiday flag before filtering events so Glance and Productivity preserve holiday date coloring when those event details are hidden.

### Lifecycle & Background Refresh
- **`WidgetUpdater`**: Manages WorkManager (`WidgetRefreshWorker`) periodic hourly updates, immediate background updates, and `AlarmManager`'s inexact midnight triggers (`RTC_WAKEUP`). Every refresh path re-reads the **Enable widgets** setting and skips work while it is off; turning it off cancels the queued, periodic and midnight refreshes. A refresh failure on one widget does not stop the remaining widgets.
- **`WidgetReceivers`** handles pinning, restore and resize through the shared `CalendarWidgetReceiver`. `WidgetRefreshReceiver` handles refresh taps, midnight and system changes including package replacement. Receivers attempt a refresh within the broadcast window and use queued work as a fallback.
- **In-app refresh**: A changed setting starts an immediate refresh of enabled, installed widgets; saving unchanged settings does no work. A newer settings change cancels the previous activity refresh, and activity destruction cancels its remaining work. Rendering is serialized by `WidgetUpdater`'s mutex; the queued worker remains as a fallback.

### Master Enable/Disable Control
- **`PackageManager` State Management**: When **Enable widgets** is toggled off in App Settings, `WidgetUpdater.setWidgetsEnabled(context, false)` sets `COMPONENT_ENABLED_STATE_DISABLED` on all five widget receivers and cancels their queued, periodic and midnight refreshes.
- **Global Event Filtering**: Expandable switches in App Settings control Personal events, Public holidays, Observances, and Hide personal event details across all widgets.

---

## UI layer

The in-app UI is built using Jetpack Compose with Material 3 design tokens:

- **State and local controls**: Screens receive settings and date/event models (`AppSettings`, `KhmerDateDetails`, `CalendarEvent`); dialogs also keep short-lived UI state such as the selected date-details time and whether its picker is open.
- **Astrology details**: Date details memoizes its enabled Big 3 and Ganzhi calculations. Tapping either whole table opens `AstrologyDetailsDialog` with those same values; closing it preserves the parent's time, place and scroll state. `domain/Zodiac.kt` supplies sign names, elements and rulers. Ask AI passes a structured prompt to the browser only when tapped, including the selected date and time formatted line-by-line while keeping the location unspecified (`(unspecified location)` / `(ទីតាំងមិនបានបញ្ជាក់)`) for privacy.
- **Adaptive Scaffolding**: Detects screen dimensions, smallest width (`sw600dp`), and orientation (`ORIENTATION_LANDSCAPE`) to dynamically switch between compact phone layouts, phone landscape rails, and tablet 2-column widescreen experiences.
- **Dynamic Text Scaling**: Custom `readableSp` extension scales typography dynamically based on user-selected font scaling preferences without disrupting fixed grid geometry.
