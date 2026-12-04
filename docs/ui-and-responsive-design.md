# UI & Responsive Design System

Khmer Calendar uses a custom responsive layout system built on Jetpack Compose and Material 3 design tokens. The interface adapts intelligently across compact phones, foldables, and large-screen tablets in both portrait and landscape orientations.

### Weekday headings

Settings → Calendar offers two independent options: longer names and weekday colors both default to on. Existing saved choices are preserved.

- **Show longer weekday names** uses three-letter English headings and full Khmer names without repeating the word “day.” All seven headings share a measured font size, up to the native `11.readableSp` preference at the current app/system font scale. Labels remain centered over their date columns; a long label can borrow empty space from shorter neighbors while keeping at least 4 dp between labels and 2 dp at the row edges. The actual font is remeasured on width, font, language and week-start changes, including at the reduced size, without clipping or a fixed shrink cap. Both short and long headings use semi-bold weight.
- **Highlight weekday names** colors the calendar headings using the [Cambodian Development Foundation's traditional weekday color mapping](https://cambodiandevelopmentfoundation.org/7-colors-of-the-week/): Monday yellow, Tuesday violet/purple, Wednesday light green, Thursday green, Friday baby blue, Saturday dark purple and Sunday bright red.

`WeekdayColors.kt` defines readable shades for light and dark calendar surfaces. These are app color choices within the cited families; the source does not specify hex values. Colors follow the weekday when the start of the week changes and apply to both short and longer headings. Weekday labels in the date column of the calendar event lists and Events tab always use neutral secondary text, independent of the calendar highlighting settings. Large day numbers retain their existing holiday coloring. The Sunday-column setting independently controls date-number highlighting (“Show Sundays in red like holidays” / “បង្ហាញពណ៌ក្រហមដូចថ្ងៃឈប់សម្រាក”). When weekday colors are off, that setting also controls the Sunday heading as before.

### Today and the selected date

Today keeps its 15% accent background even when another date is selected. Month-grid numbers use medium weight for ordinary dates, semi-bold for holidays (including highlighted Sundays), and extra-bold for today. In-app month-grid lunar labels use `9.readableSp` (`10.readableSp` line height), or `7.readableSp` (`9.readableSp` line height) in phone landscape; today's lunar label is bold, and the row's compact-lunar decision includes that heavier label when measuring available width (falling back in Khmer to spaceless single-letter forms such as `១៣ក` / `១៤រ`). A selected non-Today date has an accent-colored border with its usual background, text and event-marker colors. This distinction applies in every month and year and in both themes; selecting a date still updates the detail view and accessibility selection state.

Swiping, using the month arrows, or choosing a month and year selects day 1 of the destination month. Tapping Today selects the actual current date, returns to its month and animates the calendar list back to the top. In landscape it also resets the calendar pane; this works even when already viewing the current month.

### Calendar palette

The October 2026 color refresh uses more saturated theme accents, weekday labels, holiday red and holy-day amber. Personal events use teal (`#007E80` light / `#55D5CF` dark) for markers, category subtitles, event-detail titles/times and the faint personal-star decoration. Event-list titles and inline times remain normal foreground text. Widgets share these semantic colors while retaining their own layouts and typography.

Observance markers in the calendar, legend and event details use squares with sharp corners, preserving their existing size and accent color. The Month widget also uses square observance markers. Holiday circles, holy-day triangles and personal-event stars retain their shapes.

`artworkAccentColor` and `LocalArtworkAccent` retain the previous light/dark accent shades for every animal and zodiac watermark, including widgets. Lotus artwork, all artwork opacity/placement, native light/dark surfaces, and error colors are unchanged. Calendar dimensions, compact-row spacing, date summaries, astrology tables and interaction feedback retain their native Android behavior.

### Copy feedback

When Show copy buttons is enabled, date and event details display a copy icon aligned with the first text line near the right edge. The button retains a 48 dp tap area. After copying, an accent-colored checkmark appears for two seconds, then returns to the copy icon. Copying again restarts the timer. The confirmation is also exposed to accessibility services using the translated copied message.

Event popup titles resolve wrapping before the first layout, reserving the copy button's width when enabled. A wrapped title therefore opens at its final height instead of adding spacing on a second frame. The title-to-divider gap remains 2 dp for a single-line title with a copy button, and 12 dp otherwise.

### Astrology & Zodiac visibility

The **Enable astrology and zodiac** master switch is on by default. Turning it off hides the subordinate settings and skips optional Western/Ganzhi calculations in date details, the summary and widgets, retaining each saved choice. Individual Western and Ganzhi switches and emoji choices remain independent.

**Set time for past and future** starts at 12:00 and opens the wheel picker directly. OK saves the selected time; Cancel leaves the saved default unchanged. **Set location for rising sign** starts at Sangkat Voat Phnum in Phnom Penh (11.5745158, 104.9241723, Asia/Phnom_Penh). Both defaults persist. Today captures the current clock in **Today follows** when date details opens; other dates use the saved time. Changing the Rising place never shifts that visible clock or the selected date.

The Settings location button limits displayed text to 16 characters for Khmer and 12 characters for English, with three dots (`...`) when longer (e.g. `Sangkat Voat...`), while preserving the full location name in its accessibility content description. Both the location button and dropdown controls (including **Today follows**) render their labels on a single line (`softWrap = false`, `maxLines = 1`) with ellipsis when space is constrained, expanding to fit available space up to the row's dynamic control allocation (`LocalSettingsControlMaxWidth`, `(maxWidth - 148.dp).coerceIn(120.dp, 280.dp)`) without breaking across multiple lines. The bundled catalog is read off the UI thread, with loading scoped to the visible row. Language changes reuse the resolved Khmer/English names without rewriting saved coordinates, time zone or label. Manual names and unavailable catalog entries retain their stored labels.

The date-details header shows the place's country flag and HH:mm with Big 3 enabled, or a clock with Ganzhi alone. With Western zodiac enabled it opens **Time and location for Big 3 & Ganzhi**. With Ganzhi alone it opens the wheel time picker directly; OK applies the time to the open date details and Cancel preserves its previous time. Each whole astrology table, including its heading and rows, opens a dedicated detail popup. Missing values remain em dashes. The place's zone resolves the unchanged civil date/time for the Western engine; skipped daylight-saving times have no Rising result. The Buddhist holy/shaving-day label sits directly beneath the full lunar date, before the astrology divider.

Android keeps its native wheel time dialog, Material buttons, scrolling tables, density scaling and tap targets. The time input reuses the Add event outlined HH:mm field, including direct editing, invalid-time feedback and the Pick button for the wheel selector. The location picker has progressive Country, ADM1, and combined ADM2/ADM3 search with lazy suggestions (178 dp maximum), saved chips, and a custom location mode. Cambodia requires a commune/sangkat with coordinates. Global administrative points require a usable zone. Custom coordinates accept decimal degrees, DMS, decimal minutes and pasted Maps pairs. Saved chips can be reused or deleted; Cancel discards the draft, while Save applies time/place together. Date-popup changes do not rewrite Settings defaults. Administrative labels follow the selected country and language: Cambodia uses Capital / province (រាជធានី / ខេត្ត), other countries use Province / state (ខេត្ត / រដ្ឋ), and Khmer lower divisions use ស្រុក / ខណ្ឌ · ឃុំ / សង្កាត់. Empty catalogs offer custom-location guidance; search aliases and coordinate/time-zone hints match the PWA. The action row adds 10 dp of vertical spacing, matching the native date-details footer. Custom location / Pick location stays on the left with the same text size as Cancel and Save. The right-hand Cancel/Save pair wraps together below when narrow screens or large fonts require it.

**Zodiac · Big 3** (តារានិករ · Big 3) and **Chinese Ganzhi (干支)** (ហោរាសាស្ត្រចិន (干支)) reuse the table values and emoji preferences already displayed in date details. The Big 3 popup adds three emoji/name/element/ruler rows in Sun, Moon, Rising order, using the existing sign catalog and English sign names. These rows use `12.readableSp` text with `20.readableSp` line height and 10 dp between rows; the table and title retain their own typography. Unavailable signs remain em dashes. Its watermark is the calculated Sun sign; the Ganzhi watermark is its table's Year animal, which can differ from the Khmer animal year. No Year watermark is shown outside the supported solar range. Both use the existing accent tint and 7% light/5% dark opacity. The entire watermark fits at the bottom right, within 60% of the available inner width and the available height, preserving its aspect ratio.

Deleting a saved-location chip removes only that shortcut. It leaves the current catalog selection, custom name, coordinates, time zone, clock and unsaved edits untouched, even when deleting the selected place. The deletion persists if the picker is cancelled; Save still applies the current inputs and stores the saved selection as a reusable chip. This applies to the Settings location picker and the combined date-details picker.

The child tables are display-only. In both parent and child tables, horizontal swipes scroll the columns without opening another popup. Both popups have a scrolling body, an **Ask AI** action and Close; narrow action rows can wrap. The calculations are attributed with “Calculations by Khmer Calendar Engine v0.6.0.” in English and “គណនាដោយ Khmer Calendar Engine កំណែ 0.6.0 ។” in Khmer at the bottom of the scrolling content (`10.readableSp`, `16.readableSp` line height). Ask AI opens the same Google AI-mode browser flow as Learn more, with a structured query describing the selected date, time, and displayed signs/pillars and clashes in English and Khmer. To protect user privacy, the specific location name and coordinates are never added to the query; Western Big 3 queries always indicate `(unspecified location)` in English and `(ទីតាំងមិនបានបញ្ជាក់)` in Khmer. Closing a child popup preserves the parent's time, location and scroll state. The time/location picker remains on the date header.

The content determines the height of both astrology popups, with **12 dp from the bottom of the action row to the surface edge**, in portrait and landscape. The watermark sits in a `matchParentSize` background layer, excluded from the parent Box's size measurement, with a 12 dp inset to clear the rounded corners. Its image viewport uses 60% of that layer's inner width and its full inner height; `ContentScale.Fit` and bottom-end alignment keep the entire source artwork visible without distortion. Do not force a square image viewport or rely on clipping: the watermark must shrink to fit a short popup. Previously the square artwork enlarged the Ganzhi dialog; excluding it from measurement alone then left it cropped. Big 3's taller content concealed these errors. Preserve both the complete artwork and the 12 dp footer inset, including short screens and larger fonts.

Opening an event above date details retains the parent's selected time/place and scroll state. Closing the child returns to the parent; editing closes the parent before the editor transition. Native clipboard operations show success only after a successful copy and report failures without dismissing source URLs.

### Grouped event lists and calendar width

Events-tab filter chips display `{title} ({count})` in the selected language, including localized digits. Totals respect the selected year, search text, holy-day/observance visibility and personal events; selecting a filter does not change the other chips' totals. The search field and filter row each have 4 dp bottom spacing, and month headings have an 8 dp gap before their lists. Month names that fit the day/weekday column are centered over it; longer names keep the original left inset. Event-list outer corners use the same 24 dp radius as the calendar card. Swiping horizontally on the Events screen navigates years (swiping left advances to the next year, swiping right goes back to the previous year, within the supported 1800–2200 range with an 80 dp drag threshold), matching the month navigation swipe behavior in the calendar grid.

Calendar monthly/selected-day lists and the Events tab group visible results by day. Within each date: timed personal events in ascending order, untimed personal events, holidays, observances, then enabled Buddhist holy days. Equal-time personal events retain saved order. Only the first row shows the large day and weekday; a visible holiday (or highlighted Sunday) colors that date with the tertiary holiday color, while personal events do not color the big day number (reserving date-number coloring for holidays to maintain visual clarity). Within-day separators begin at the category bar, while date boundaries span the list. Timed events place the start time directly before the title on the title row (`{time} {title}`), with both time and title in the normal text color. Event subtitles use the event-category color for the category label and any time-zone suffix. They display the category label (“Personal” / “ផ្ទាល់ខ្លួន”, “Observance” / “ពិធី និងទិវា”, etc.). Official public holidays display “Observance · Holiday” in English and “ពិធី និងទិវា · ថ្ងៃឈប់សម្រាក” in Khmer, rendered entirely in the tertiary holiday color, reflecting that holidays are government-promoted observances. In the Events tab, filtering by Holidays shows only verified official holidays, while filtering by Observances includes both unpromoted observances and promoted holidays. When local device time differs from Cambodia time (or UTC+7), timed events append time zone clarity to the subtitle (e.g., “Personal · Cambodia time (UTC+7)” / “ផ្ទាល់ខ្លួន · ម៉ោងកម្ពុជា (UTC+7)” when Cambodia time is selected, or “Personal · Local time (UTC+2)” / “ផ្ទាល់ខ្លួន · ម៉ោងក្នុងតំបន់ (UTC+2)” when Local time is selected); matching time zones omit the suffix (e.g., “Personal” / “ផ្ទាល់ខ្លួន”), with the time itself cleanly presented in the title row. Untimed events retain only their category label. Event colors, artwork, ripples and tap actions are preserved. The weekday offset is -3.5 dp, about 2 dp closer to the number. The monthly event list header displays `All events in {month} ({count})` in English and `ព្រឹត្តិការណ៍ទាំងអស់ក្នុងខែ{month} ({count})` in Khmer (with prefix `ខែ` preceding the month name and event count included in parentheses), rendered in `12.readableSp` with semi-bold font weight (`FontWeight.SemiBold`).

The day/weekday column is 42 dp wide through 110% app font size. It grows by 5% of that base for each step from 120%: 44.1 dp at 120%, 46.2 dp at 130%, 48.3 dp at 140%, and 50.4 dp at 150%. Continuation rows reserve the same width, and their inset separators move with the category bar. This applies to every in-app event list.

Today's group in the monthly and Events lists uses only **2% primary accent over the normal surface**. The separate selected-day list stays untinted. Today uses the existing configured-zone foreground refresh.

The calendar tab uses a **fixed five-row reference height** to set its width cap at **1.25× that reference**, including weekday headings, card padding, the divider and the standard legend, and excluding the header/summary. This applies in portrait and landscape. Four-, five- and six-row months keep identical widths and horizontal positions for the calendar, header, summary and event list at the same window size and settings. Only the visible card height changes with the actual week count; no empty week rows are added. A month's personal-event legend item can change visible height but never the reference width. Window size, orientation, language and font/display settings still adapt the layout.

`CalendarContentLayout` resolves width caps and centering during measurement, before placing visible content. Its lightweight, unplaced sizing slot reuses weekday headings, row metrics, padding and the standard legend with a spacer for exactly five rows at the uncapped column width. It does not compose dates or artwork. No measured height is written back into Compose state, so a month change never draws an uncapped frame before shrinking. The sizing and visible slots have fixed identities; cycling months does not accumulate retained layouts. Visible legend wrapping cannot feed back into the width cap, and decorative artwork never determines the card height.

In tablet landscape, the calendar takes no more than half the space between the margins and column gap, subject to its fixed reference cap. The monthly event list expands into the remaining space up to **2.0 times the calendar width**. The gap between columns is 12 dp, and both outer margins are at least 12 dp. Once the event-list cap is reached, the two columns are centered together, sharing any extra space equally between the outer margins. Phone landscape retains its centered equal columns.

### Custom event repeats

The Add/Edit event form places a full-width outlined field labeled **Remind me
before (0–180 minute)** directly after the time input, with no helper text.
Zero means at event time; positive values add an advance alert while retaining
the event-time alert. Invalid or empty values disable Save. The Khmer label is
**រំលឹកជាមុន (០–១៨០ នាទី)**. Its value uses Latin digits, like the date and time
inputs; typed Khmer digits are accepted and converted to Latin digits. Each event
or series retains its own value when reopened. The date label includes the
localized 1800–2200 year range instead of a separate supporting line. Event and
repeat-end date pickers follow the app language, including Khmer month names and
controls. Date/time pickers keep Latin digits for consistent numeric entry.

The Khmer event and repeat-end pickers use distinct weekday headings: **អាទិត្យ,
ចន្ទ, អង្គារ, ពុធ, ព្រហ, សុក្រ, សៅរ៍**. These reuse the catalog's short names;
screen readers receive the full names. `EventDatePicker` supplies the Khmer
calendar grid because Material's built-in row always uses narrow names, producing
duplicate letters. It retains Material date state, localized headers and numeric
input, with month swiping, year selection and the same selectable-date limits.
English uses the standard Material picker. Layout checks cover a 320 dp phone at
120% text and a 360 dp phone at 150% text, including weekday/date alignment.

`SelectionChip` defines the shared appearance for Events filters and Repeat choices:
unselected chips use the theme outline at 45% opacity, and selected chips use a 1 dp
accent border with the accent container and label colors. Both screens use this
component so light and dark theme borders remain consistent.

The event editor uses Material filter chips, switches and date-picker dialogs,
plus the time selection dialog. Date is labeled without a fixed format; manual input still
uses ISO dates, and Pick opens the calendar control. The selected date's
time-zone offset appears in accent color beside the title. Title and End by use an
asterisk; Notes has no optional suffix and occupies two lines,
followed by a divider and Repeat, without an enclosing border.

None hides repeat inputs and the schedule preview. Days defaults to 3 in an outlined
number field with a floating label; every repeat mode shares the required End by field. The
end-date picker excludes dates before the start. Missing month-end options appear
only when affected dates fall within the chosen interval. Independent switches
include day 30 or February's last day; leaving them off skips those missing dates.
These two rows use regular-weight labels and compact spacing while retaining native
switch tap targets. Settings rows keep their existing styling and spacing.
The preview shows the first dates, final date, count and skipped months/years.
Repeat labels and messages match the PWA's English and Khmer text.

Repeat chips stay in one horizontally scrollable row, matching the Events filters.
Preview dates wrap on narrow screens. Series detail actions also wrap to
accommodate Khmer labels. Delete series stays on the left, with Edit series and
Close grouped on the right. Edit series and Delete series apply to all occurrences;
the delete confirmation makes that scope explicit.

### Holy-day lotus artwork

Calendar cells, event lists and date details use the supplied 300×300 PNGs unchanged: `lutos_03_300x300.png` as `holy_day_lotus.png` for day 8 of either lunar phase, and `lutos_03_blossom_300x300.png` as `holy_day_lotus_blossom.png` for the final holy day on day 14 or 15. The engine's holy-day flag controls which dates show a grid lotus, including 14 Roach in short months. Date-details shaving-day icons use the same lotus as the following holy day: closed before day 8 and blossomed before the phase end. In-app grid artwork uses 30% opacity and retains its cell sizing; date-details lotus artwork uses a 24 dp slot within the shared symbol area. Event-list lotus backgrounds use the same phase-appropriate image with its original petal colors. Personal-event stars retain the event tint; both backgrounds sit 29 dp inside the row's right edge.

| Background artwork | Light | Dark |
| --- | --- | --- |
| In-app calendar lotus | 30% | 30% |
| In-app event-list lotus | 20% | 15% |
| In-app event-list personal star | 8% | 10% |
| In-app calendar and popup animal/zodiac | 7% | 5% |
| Home screen widget animal | 9% | 8% |

The Month widget's calendar-cell lotus remains at 25% in both themes.

---

## 1. Adaptive Multi-Form-Factor Layouts

The application uses configuration metrics (`smallestScreenWidthDp` and `orientation`), layout constraints and the actual window size to adapt its layout.

| Form Factor & Orientation | Navigation Structure | Main Content Layout |
| :--- | :--- | :--- |
| **Phone Portrait** | Bottom Navigation Bar (64 dp) | Vertical scroll: Header → Month Grid → Today's Events / Details |
| **Phone Landscape** | Navigation Rail (full vertical distribution) | 2 Columns: Calendar (left, weight 1.0) + Monthly Events list (right, weight 1.0) |
| **Tablet Portrait** | Bottom Navigation Bar (64 dp) | Centered spacious grid with extended event preview cards |
| **Tablet Landscape** | Compact Navigation Rail (top-aligned) | Calendar & Date Info Card capped at left; Month Events list expands at right up to 2.0× calendar width; centered together with at least 12 dp outer margins and a 12 dp gap |

---

### Edge-to-edge and system insets

`MainActivity` calls `WindowCompat.setDecorFitsSystemWindows(window, false)` and sets the display cutout mode to `ALWAYS`, supported throughout the app's API 31+ range. Scaffold explicitly uses `WindowInsets.systemBars`, with 68% of its top padding in landscape and half the bottom navigation-bar inset in portrait. The custom-event editor uses `imePadding()` for the keyboard.

The Compose theme updates system icon brightness with `WindowInsetsControllerCompat`. For Android 12–14, the XML theme sets transparent status/navigation bars and disables status-bar contrast enforcement. The `values-v35` theme inherits the shared light/dark base directly, without those legacy overrides; Android 15+ supplies the edge-to-edge bar backgrounds. Navigation-bar contrast enforcement remains enabled for three-button navigation. This follows [Android's manual setup guidance](https://developer.android.com/develop/ui/views/layout/edge-to-edge-manually) for older versions. See also [Android's Compose inset guidance](https://developer.android.com/develop/ui/compose/system/insets-ui) and [Android 15's edge-to-edge requirements](https://developer.android.com/about/versions/15/behavior-changes-15#edge-to-edge).

#### Play Console deprecation warning

The detailed Play report for release **9 (0.1.8)** names `x00.a` and `w00.b`. The archived release mapping, its matching APK and the mapping embedded in the release bundle identify both callers:

| Play caller | Original AndroidX method | Flagged reference |
| --- | --- | --- |
| `x00.a` | `androidx.activity.EdgeToEdgeApi29.setUp` | `Window.setStatusBarColor`, `Window.setNavigationBarColor` |
| `w00.b` | `androidx.activity.EdgeToEdgeApi28.adjustLayoutInDisplayCutoutMode` | `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` |

The release mapping ID is `13a3eb1d7f4a097f11ad9423f0a4ad077c330751c3d1dccb35667cd12d03f3f3`. Obfuscated names are specific to that build; do not decode this report using a newer build's mapping.

These methods belong to AndroidX Activity 1.10.1, used by `enableEdgeToEdge()`. Its API 30+ implementation overrides the cutout setting with `ALWAYS`; the older `SHORT_EDGES` method remains packaged even though the app's minimum API is 31. The report identifies packaged compatibility code and does not, by itself, demonstrate incorrect Android 15 layout.

The official [Activity 1.13.0 sources](https://dl.google.com/dl/android/maven2/androidx/activity/activity/1.13.0/activity-1.13.0-sources.jar) also contain all three references, including window-color calls in the API 35 implementation. An initial trial with Activity 1.13.0 and Core 1.18.0 retained them while `enableEdgeToEdge()` was still called. Updating dependencies alone does not eliminate the reported references.

On **2026-09-16**, the app replaced Activity's `enableEdgeToEdge()` helper with the API 31+ setup described above. Removing that call allows release optimization to remove its obsolete compatibility implementations. The subsequent lint cleanup updates Activity to 1.13.0 and Core to 1.19.0 while retaining this manual setup.

Local verification after the change:

- Both the optimized release APK and AAB have no DEX method references to `Window.setStatusBarColor` or `Window.setNavigationBarColor`.
- The release mapping contains no `androidx.activity.EdgeToEdge` implementations. The only DEX write to `layoutInDisplayCutoutMode` sets `3` (`ALWAYS`), not `1` (`SHORT_EDGES`); the APK and AAB contain identical DEX bytes.
- `EdgeToEdgeTest` passes six window/theme checks across API 31, 34 and 35 in light and dark mode, covering legacy transparency, navigation contrast, cutout mode and the Android 15 theme's independence from legacy overrides.
- `assembleRelease`, `bundleRelease` and `lintDebug` complete successfully. The subsequent lint cleanup addresses outdated dependencies, Kotlin extension usage and missing monochrome launcher layers.

This verifies removal of the reported bytecode references locally. Clearing the warning in Play Console still requires uploading and scanning a new release; the archived release 9 report is unchanged. Legacy bar-color attributes remain packaged for Android 12–14 and are not applied by the app's Android 15+ theme.

---

### Phone Landscape: Full-Height Navigation Rail

In phone landscape mode, vertical space is constrained (~400 dp). Placing the navigation rail items at the top leaves awkward empty space at the bottom and produces small tap targets.

```kotlin
NavigationRail(
    modifier = Modifier.fillMaxHeight().testTag("navigation-rail"),
    containerColor = MaterialTheme.colorScheme.background,
    windowInsets = WindowInsets(0, 0, 0, 0)
) {
    if (isTablet) {
        Spacer(Modifier.height(8.dp))
    }
    listOf(Calendar, Events, Settings).forEachIndexed { index, title ->
        NavigationRailItem(
            modifier = if (!isTablet) Modifier.weight(1f) else Modifier,
            selected = page == index,
            onClick = { page = index },
            icon = { AppIcon(index) },
            label = { Text(title, fontSize = 11.readableSp) }
        )
    }
}
```

- **Phone Screens (`!isTablet`)**: Each `NavigationRailItem` receives `Modifier.weight(1f)`. The 3 tabs distribute evenly across the full vertical height, providing large, ergonomic thumb targets.
- **Tablet Screens (`isTablet`)**: Items remain unweighted with standard compact height and a top spacer, preserving the conventional tablet desktop rail aesthetic.

At font settings of 130%, 140%, and 150%, navigation grows by 10%, 15%, and 20%, respectively, on phones and tablets alike. Landscape increases only the rail width (80 dp to 88/92/96 dp); portrait increases only the bottom bar height (64 dp to 70.4/73.6/76.8 dp). Font settings of 120% or lower retain their existing dimensions. System insets are not scaled.

---

### Tablet Landscape: 2-Column Date Card

On tablets in landscape mode, the left column displays the month grid followed immediately by the selected date card. Rather than stacking all date attributes vertically, the card uses an efficient 2-column internal layout:

```
┌─────────────────────────────────────────────────────────────┐
│ 15 Koeut (Waxing) · Kattik                November 5, 2025  │
│ Year of the Snake · Saptasak                                │
│ Buddhist Era 2569                  ♏ Scorpio (Water · Pluto) │
└─────────────────────────────────────────────────────────────┘
```

- **Left Side**: Traditional Khmer lunar date, Animal year, Sak, and Buddhist Era rendered in regular font weight (`13.readableSp`, line height `20.readableSp`).
- **Right Side**: Gregorian date in secondary variant (`13.readableSp`) stacked above the Western Zodiac sign styled in the active theme accent color (`12.readableSp, FontWeight.Medium`). When enabled, the Ganzhi animal/clash summary follows at `11.readableSp`, formatted as `☯️ (year/month/day emojis x clash emojis)` without the 干支 text; all three use `20.readableSp` line height.
- **Interaction**: Tapping the card opens date details. Enabled events for the selected date appear below it.

---

### Landscape Month Picker: 6x2 Grid

The Calendar month picker and Events year picker open as centered modal dialogs above the current tab. Cancel, Back, or tapping outside dismisses the dialog; the tab retains its current state. Both year fields include the supported range in the label, `Year (1800–2200)`, with the existing year validation. Picker content scrolls when available height is limited.

When jumping to a specific month in landscape mode:
- Arranged into a clean **6-column by 2-row grid** (January–June in row 1, July–December in row 2).
- Top padding is minimized, ensuring that the entire year selector and all 12 month buttons fit on screen without vertical clipping or awkward dialog scrolling.

### Headers and landscape spacing

The Events header retains its original Android layout: the title is on the left and the previous-year, year-picker, and next-year controls are on the right. Horizontal swiping across the Events screen also navigates across years (swipe left for next year, swipe right for previous year, with an 80 dp activation threshold), providing seamless touch navigation alongside the header buttons and year picker. The add action is a floating button at the bottom-right, inset 32 dp from the content edges, and stays visible while the list scrolls. The Events list keeps enough bottom padding for the final row to scroll above the button. The search box and filter chips scroll with the list; once both have scrolled out of view, a floating search button fades in directly above the add button, matching its 48 dp size and primary color. Tapping it scrolls back to the top and focuses the search box, and it hides again once the search area is visible. Narrow calendar headers use abbreviated English month names (Jan–Dec), including when larger fonts reduce the available space.

Phone landscape calendar rows use a 44 dp base height. Tablet rows remain 52 dp in landscape and 64 dp in portrait; phone portrait rows remain 56 dp. Existing font scaling, cell gaps, and the 12 dp gap between landscape columns are retained. The landscape event list ends with 6 dp of content padding, inside the existing system insets.

### Detail backgrounds, layout and credits

All event details share the date-details zodiac background: the animal illustration occupies 60% of the width at bottom-right; the Western zodiac occupies approximately 20% at bottom-left with a 20 dp inset. Both use the accent tint at 7% opacity in light mode and 5% in dark mode, matching all in-app calendar and astrology-popup animal/zodiac backgrounds.

The Date details popup (`DateDetailsDialog`) uses the selected Gregorian date as its accent-colored title: both languages show the date without a weekday (for example, “September 24, 2026”). In English, the weekday appears on the first line of the body, above the lunar date, traditional year and Buddhist Era. This English block uses 16.readableSp text with 28.readableSp line height; Khmer retains its existing text and 18.readableSp / 32.readableSp sizing. Copying the English date description includes the weekday. The body does not repeat the English Gregorian date. Each enabled event for the selected date is displayed in a dedicated item row: timed events format as `{time} {title}` on the title line using normal text color, and the subtitle uses the event-category color for the kind label and time zone difference (`{kind} · {timezone}`) when local time differs from Cambodia time (or just `{kind}` when matching), omitting redundant time from the subtitle row. Tapping an event opens its full `EventDialog`.

Event detail popups (`EventDialog`) format information in a clear vertical structure:
- **Title**: Styled in the selected app Accent color (`MaterialTheme.colorScheme.primary`) with bold weight (`FontWeight.Bold`).
- **Date & Lunar Block**: Wrapped in a `SelectionContainer` for native long-press text selection and copying. The Gregorian date line displays the full weekday and date in English (e.g., `Tuesday, September 29, 2026`) and the full date with Khmer day number prefix `ទី` in Khmer (e.g., `ថ្ងៃអង្គារ ទី២៩ ខែកញ្ញា ២០២៦`), followed immediately by the traditional Khmer lunar details block (lunar phase, month, animal year, sak, and Buddhist Era).
- **Time**: Event time displayed below date details; custom events highlight time in Red (`CustomEventRed`). Only when the local device time differs from Cambodia time (or UTC+7), two distinct time rows are displayed: the first row displays the local time with its offset (e.g., `09:00 · Local time (UTC+2)` in English or `09:00 · ម៉ោងក្នុងតំបន់ (UTC+2)` in Khmer) and the second row displays Cambodia time (e.g., `14:00 · Cambodia time (UTC+7)` in English or `14:00 · ម៉ោងកម្ពុជា (UTC+7)` in Khmer). When either time crosses midnight relative to the event date, a short day extension is appended (e.g., `04:00 · Cambodia time (UTC+7) · Sep 30` in English, or `04:00 · ម៉ោងកម្ពុជា (UTC+7) · ៣០ កញ្ញា` in Khmer). When local time matches Cambodia time or UTC+7, a single row is displayed as normal.
- **Notes & Repeat Schedule**: Personal notes appear above the repeat schedule row (`Every {x} days · End by {date}` / `រៀងរាល់ {x} ថ្ងៃ · ផុតកំណត់ត្រឹមថ្ងៃ {date}`), rendered in matching `14.readableSp` text size.
- **Category & Translation**: Shows the event kind label and official citation if available, with the translated title, description/engine credit, and citation wrapped in a `SelectionContainer` for native long-press text selection and copying; Buddhist holy days omit the repeated body category label while retaining the header, translated title and description; calculated observances display “Observance (Calculated)” in English and “ពិធី និងទិវា (តាមការគណនា)” in Khmer in the detail popup (while the event list subtitle uses only “Observance” / “ពិធី និងទិវា”); non-custom event translated titles are styled in bold (`FontWeight.Bold`).
- **Learn More Popup**: Built-in event dialogs show a 'Learn more' text button (light-bulb icon) on the left of the bottom action row, matching the day-details button styling. The popup opens with a pinned 💡 'Learn more' / 'ស្វែងយល់បន្ថែម' header and divider, a scrollable body (`weight(1f, fill = false)` with `verticalScrollbar`) wrapped in a `SelectionContainer` for native long-press text selection and copying of the event title and the stacked curated bilingual knowledge summary — the app language first, the other language beneath in a muted tone (resolved per occurrence via `summaryForOccurrence`: catalog knowledge on observances such as April 13–16, 2020, or the supplemental `holidayEntries` article on independent holidays such as August 17–21, 2020) — and a pinned bottom action row (`FlowRow`) holding 'Ask AI' / 'សួរ AI' and Close, retaining the search and external-browser icons. The search query uses the event's localized `holidayNotes` `question` prefixed with the full event date label when present (as on August 17–21, 2020), or otherwise builds a category-aware query (UNESCO heritage, royal ceremony, tradition, or history and significance phrases) appending 'Cambodia' for Cambodia-specific categories in English so generic titles do not collide with other countries' events; events without a knowledge entry (holy days) open the popup with the search action only.
Built-in event popups use the short description “Calculations by Khmer Calendar Engine v0.6.0.” in English and “គណនាដោយ Khmer Calendar Engine កំណែ 0.6.0 ។” in Khmer (`10.readableSp`, `16.readableSp` line height). This credits the calculations without treating the engine as the source of official holiday records. Public holidays, observances and calculated observances retain their body category labels, and official holidays from the bundled government calendars show the citing subdecree or ministry reference as a secondary line in the detail popup; when an occurrence carries a public `holidayNotes` notice (such as April 13–16 postponed leave or August 17–21 compensatory holidays in 2020), the localized notice replaces the raw decree citation in the detail popup, while un-annotated `cancelledLeave` occurrences display the localized leave-cancelled message alongside their amendment citation; detailed event provenance is documented in the [reference event database guide](reference-event-database.md).

Settings shows the version on a separate line and groups clickable Android and PWA repository labels below it. The Sources dialog opens with an orange delivery note (new event years and corrections arrive through app updates), followed by the calculation-coverage summary, then two credited source paragraphs: official government holiday sources and the shared engine. The government source opens its list of calendar URLs in a dialog, while the engine name opens its repository directly. Source URLs in the dialog are displayed as numbered items (`1. https://...`) and when copied via the Copy button, they are placed on the clipboard as numbered lines (`1. url\n2. url...`) for clear external reference. A collapsible “Open-source licenses” header has a leading chevron and trailing divider, all using the selected accent color; expanding it shows partitioned license sections with header attributes for both the app (including Khmer Calendar Manager 0.6.1 catalog curation credit) and the engine (including upstream MIT notices), matching the PWA structure. It starts collapsed and announces its expanded or collapsed state to accessibility services. Calculation details belong in the engine documentation linked from [shared engine integration](shared-engine.md).

**Settings → Calendar → Show copy buttons** is off by default and saved on the device. When enabled, Date details can copy the displayed full date description and Event details can copy the displayed event title, including custom events. Both actions use the current language and Android's clipboard. Android 13+ shows the system clipboard confirmation; Android 12 shows a translated toast.

---

## 2. Custom Components

### Settings row separators

Appearance, Calendar, Astrology & Zodiac, Notifications and Widgets use 1 dp
separators between visible setting rows, matching the event list's
`outlineVariant` color in both themes. Lines align with the card's 16 dp content
inset. Conditional rows bring their separator with them, so collapsed groups
and the single-row time-zone card have no extra top or bottom line. The About
card retains its paragraph spacing.

Row-based settings cards use 16 dp horizontal padding with no extra top/bottom
padding beyond the rows themselves. The About card retains 16 dp vertical
padding and 12 dp between paragraphs. Footer buttons for precise reminders and
adding widgets retain 12 dp top/bottom spacing to clear the rounded card edges.

### Dynamic Vertical Scrollbars (`Scrollbars.kt`)

Dialogs and popups display a vertical scrollbar only when content overflows its container, avoiding visual clutter when content fits naturally.

```kotlin
@Composable
fun Modifier.verticalScrollbar(
    state: ScrollState,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    width: Dp = 4.dp,
    paddingEnd: Dp = 2.dp,
    minThumbHeight: Dp = 24.dp,
): Modifier = this.drawWithContent {
    drawContent()
    val maxValue = state.maxValue
    if (maxValue > 0 && size.height > 0) { // strictly dynamic: only renders on overflow
        val totalHeight = size.height + maxValue
        val thumbHeightPx = (size.height / totalHeight * size.height)
            .coerceIn(minThumbHeight.toPx(), size.height)
        val scrollableRange = size.height - thumbHeightPx
        val thumbOffset = (state.value.toFloat() / maxValue.toFloat()) * scrollableRange
        val widthPx = width.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width - widthPx - paddingEnd.toPx(), thumbOffset.coerceIn(0f, scrollableRange)),
            size = Size(widthPx, thumbHeightPx),
            cornerRadius = CornerRadius(widthPx / 2f, widthPx / 2f)
        )
    }
}
```
- **Zero Recomposition Overhead**: Operates entirely within `drawWithContent`. Scrolling does not cause parent layout recompositions.
- **Support**: Available for standard `Column(Modifier.verticalScroll())` (`ScrollState`) and for `LazyVerticalGrid` / `LazyColumn` (`LazyGridState` / `LazyListState` overloads).

---

### Optical Mark Balancing (`EventMark`)

Calendar cells mark event occurrences with miniature geometric indicators:
- `HOLIDAY`: Filled circle.
- `HOLY_DAY`: Equilateral triangle.
- `OBSERVANCE`: Rounded rectangle.
- `CUSTOM`: 5-pointed star in vibrant red.

To prevent irregular geometries from appearing disproportionate or distorted by parent constraints, all shapes are strictly normalized to `dim = size.minDimension`:
- **Circle**: Radius = $0.44 \times \text{dim}$.
- **Triangle**: Base width = $0.86 \times \text{dim}$, Height = $\frac{\sqrt{3}}{2} \times \text{width} = 0.745 \times \text{dim}$.
- **Rounded Square**: Side = $0.80 \times \text{dim}$, Corner radius = $0.22 \times \text{side}$.
- **5-Pointed Star**: Outer radius $R = 0.48 \times \text{dim}$, Inner radius $r = 0.44 \times R$, optical vertical center offset $+0.035 \times \text{dim}$, 10 alternating radial vertices from angle $-\frac{\pi}{2}$.

All shapes are drawn with balanced optical center and volume, guaranteeing consistent visual weight side-by-side in day cells, event list rows, date details popups, and the calendar month legend. In-app month-grid markers use base sizes of `8.0.dp` (phone portrait), `7.0.dp` (phone landscape), `10.0.dp` (tablet portrait), and `8.25.dp` (tablet landscape), scaling gently above 100% font size while staying capped to available cell width and rounded-corner insets without altering cell or calendar-card dimensions.

---

## 3. Theming, Typography & Accessibility

### Theme selection

**Settings → Appearance → Theme** offers **Light** and **Dark** chips styled like the language choices. Before a manual choice, the app follows the device theme and highlights the chip matching the current appearance. Tapping either chip, including the already highlighted one, saves a persistent override. Later system theme changes do not affect that choice. Existing saved Light or Dark preferences are preserved; the internal System default remains automatic until a chip is tapped.

### Themed launcher icons

Both adaptive launcher icons use `ic_launcher_monochrome.xml` for wallpaper-tinted icons. It wraps `drawable-nodpi/launcher_monochrome.png`, the supplied `khmer_calendar_app_transparent_mono_light_full.png` artwork copied without modification at 1254×1254, matching the full-color artwork's resolution. Its transparent lettering and temple cutouts preserve the app's Khmer calendar design. The wrapper uses the same 20% inset as the full-color foreground, keeping the artwork inside the adaptive-icon safe area.

### Color Palette & Accents
The **Background accent** switch follows **Accent color** under **Settings → Appearance**. It is enabled by default and persists across app restarts. When enabled, Calendar, Events and Settings blend the selected accent over the theme's base background. The bottom navigation bar, its system-navigation padding and the landscape navigation rail use the same opaque color. Changing the switch, accent or theme updates the background immediately; switching it off restores the base background.
- **Dark Mode**: Muted background shades have a subtle boost of approximately 10% in brightness and saturation: blue `#0A0F18`, lavender `#0D0D18`, rose `#110D14`, amber `#110F0F` and lime `#0A120D`. Lime keeps its clearer green shift. These are final background colors, without an additional darkening blend. The neutral background remains `#0C0E12` and card surfaces use `#1A1D24`.
- **Light Mode**: The accent overlays base background `#F3F4F8` at 10% opacity; card surfaces use `#FFFFFF`.
- **Theme Accents**: 5 curated accent colors selectable in Settings:
  - **Blue** (Default)
  - **Lavender**
  - **Rose**
  - **Amber**
  - **Lime** (*បៃតងចាស់*)

### Dynamic Font Size Scaling
Users can adjust the application's base text scaling in **Settings → Appearance → Font size** across eight presets available on all devices:
- **80%** (Very Compact)
- **90%** (Compact)
- **100%** (Standard Default)
- **110%** (Comfortable)
- **120%** (Large)
- **130%** (Extra Large)
- **140%** (Huge)
- **150%** (Maximum)

The picker is identical on phones and tablets; rotating a device does not change its available range. Font choices are saved by enum name in the existing preferences. The 175% and 200% entries exist only in the widget picker below.

A second **Font size** row — same label and subtitle as the Appearance one — sits at the end of the **Widgets** settings card and controls only the home screen widgets (`widgetFontScale`, also saved by enum name). Widgets no longer follow the in-app font size; their picker spans **80%–200%** with no clamping — the adaptive widget layouts drop optional details at large zooms instead of truncating text.

The custom `.readableSp` extension automatically recalculates typographic tokens:
```kotlin
internal val Int.readableSp get() = (this * textScale(toFloat())).sp
```
This ensures legibility for elderly users or small screens while preserving fixed grid proportions and calendar cell alignments.

---

## 4. Home Screen Widgets & Adaptive Layouts

### Widget Design & Responsive Layouts
All five home screen widgets use Android `RemoteViews` with system-provided corner radii. Focus, Productivity, Month and Glance use the launcher size list when available.

- **Month Widget (4×3 Target Size)**:
  - **Header Badges & Quick Action**: Left-aligned solar month name badge (`📅 មេសា` / `📅 Apr`), traditional year & BE year chip (`🐎 ឆ្នាំមមី · អដ្ឋស័ក · ព.ស. ២៥៧០`), mini timezone badge (shows full text on wide displays, collapses to emoji only `🇰🇭` / `🌐` on compact/phone displays to eliminate truncation ellipses), and right-aligned quick refresh action button.
  - **Full Calendar Table**: 7-column grid with traditional Khmer weekday colors (`អា`, `ច`, `អ`, `ពិ`, `ព្រ`, `សុ`, `ស`), Gregorian day numbers, holy-day lotus watermarks (`0.25f` opacity), and optically centered vector event markers (`●` holiday, `▲` holy day, `■` observance, `★` personal) sharing a uniform vertical midline across device fonts.
  - **Today Cell Highlight**: The current date cell features a 20% opacity primary accent background tint (`todayCell` token: `0.20f` alpha) with 10 dp rounded corners, matching the in-app calendar's translucent style. Day numbers retain standard text coloring (or holiday color when today is a holiday or highlighted Sunday), and individual event marker colors (`●` holiday, `▲` holy day, `■` observance, `★` personal) remain preserved rather than converting to a uniform on-accent color.
  - **Year Animal Background**: Mirrors the in-app calendar with a centered animal watermark across standard months, and dual-animal transition watermarks (old animal at top-start, new animal at bottom-end) during April (Khmer New Year).
  - **Footer Footnote Legend**: Centered footnote row (`● ថ្ងៃឈប់សម្រាក`, `▲ ថ្ងៃសីល`, `■ ពិធី និងទិវា`, `★ ផ្ទាល់ខ្លួន`). Automatically hides when available height is $\le 195\,\text{dp}$ to preserve calendar grid legibility.
  - **Aspect Ratio Constraint**: Width is capped at a maximum of $1.25\times$ height (`WidgetPolicy.monthCardMaxWidth`), preventing extreme horizontal stretching in tablet landscape mode. There is no absolute width ceiling — tall portrait widgets widen proportionally like landscape ones; a 456 dp default applies only when the launcher reports no usable height.
  - **Height-Adaptive Layout**: Automatically detects compact landscape heights ($\le 250\,\text{dp}$) to tighten outer padding, dividers, header margins, and day number/marker offsets so numerals and markers never clip or overlap.
  - **Dynamic Zoom Gap**: Starting from 110% widget font size, the vertical gap between the day number and event markers dynamically expands by $+10\%$ per 10% zoom step.
  - **Resizability**: Horizontally and vertically resizable with no fixed row ceiling (`android:resizeMode="horizontal|vertical"`, minimum resize height 180 dp); the height-adaptive compact layout above keeps short heights legible.
- **Productivity Widget (4×2 Target Size)**:
  - **Left Card (Date Details)**: Prominent big day number, short weekday, short month, Khmer lunar month and day, Buddhist Era year, optional Western zodiac sign, and a Holy Day or Shaving Day label when applicable. The weekday and day number are centered in their own left sub-column (56 dp × widget font scale when details are visible), independent of the adjacent detail text. The big day number uses the theme accent color by default, switching dynamically to the tertiary holiday color when today is an official public holiday or highlighted Sunday. Event titles appear in the right card, not in this Buddhist day slot.
  - **Right Card (Events Overview)**: Dual 2-block layout for Today's and Tomorrow's event lists. Personal event titles in both lists are highlighted in the personal event color (`palette.personal`), while public holidays use the holiday color.
  - **Compact Width Adaptation**: When widget width is < 330dp (or height < 120dp), the right detail list (lunar month, zodiac, etc.) is hidden to cleanly display a centered weekday and big day number without text clipping.
  - At 400 dp wide or more and under 125 dp tall, Today and Tomorrow sit side by side so both lists can use the available height. The date card shows the compact weekday and day number in this layout.
  - **Width Freezing on Expansion**: When the details list is visible, the date card freezes at its ideal width ($\approx 152\,\text{dp} \times \text{scale}$), routing all further horizontal resizing width directly to the event lists to display longer event titles without truncation.
- **Focus Widget (4×2 Target Size)**:
  - **Header Badges**: Lunar date, month, and BE year chip, timezone badge, and a quick refresh action button.
  - **Middle Content**: A scrollable Android `ListView` for today's events. Focus binds each day list using `RemoteCollectionItems` with position-based row IDs. Event cards use a compacted row height footprint (~10% reduction via 20 dp icon, 5 dp vertical padding, and 5 dp item spacing). Holiday cards use a neutral `surfaceVariant` card background without red tinting, while preserving category icons and holiday color accents. Personal event titles are styled in the personal accent color.
  - **Footer Sub-Cards**: The Yesterday and Tomorrow sub-cards each have a vertically scrollable `ListView`. Each event item is individually clickable to navigate directly to its date or event details, featuring kind-specific icons (`🪷` holy day, `🎉` holiday, `⏰` personal, `📌` observance) and category foreground colors. Cards use 58–100 dp heights adjusted for app and system font sizes. At the standard 4×2 size, compact header and card padding keep all three day lists visible while reserving a readable row for today. Exceptionally constrained sizes with large fonts may omit the adjacent cards when even the compact layout cannot fit. Rows retain 2 dp vertical padding.
  - **Full Horizontal Expansion**: Width expands dynamically with user resizing handles across all launcher grid widths without arbitrary caps, providing full width for long event titles and yesterday/tomorrow sub-cards.
- **Planner Widget (4×2 Target Size)**:
  - **Header**: The 29-day solar date range, selected timezone, and refresh action.
  - **Day List**: A vertically scrollable agenda with fourteen days before and after today. A faint yearly animal watermark sits at the bottom right with an 8dp inset and scales to 60% of the smaller available widget dimension, so resizing keeps the whole animal visible. Weekday and numeric date occupy separate centered columns; the weekday follows the calendar's color setting, including its Sunday-only fallback, while the numeric date uses the normal text color. A stronger, full-width divider separates weeks after Saturday or Sunday according to **Start week on Monday**. Today's accent highlight has the same rounded corners as event badges; days without events stay empty. Event chips use category colors, show 24-hour times when available, and truncate titles after six characters. Timed events precede untimed events.
  - **Interactions and Resizing**: Event chips open event details; other day-row areas open date details. The widget resizes horizontally and vertically, and additional event chips flow to continuation rows as width changes. Its initial scroll position uses the current orientation's height and estimated row heights to keep today near the top across grid sizes; a resize refreshes that position immediately.
- **Glance Widget (4×1 Target Size, 2×1 Minimum, Up to Two Rows Tall)**:
  - **Today at a Glance** shows a short weekday, large Gregorian day number and time zone emoji in the date tile. On public holidays and highlighted Sundays, the day number uses the holiday color. The detail column adapts to the available width. The tile and outer card use the system inner and outer widget radii respectively. The animal watermark fits inside an 8 dp inset at the bottom end, and the refresh button sits at the top end.
  - **Badges**: A lotus appears on Buddhist holy days when either holy-day setting is on; the Western zodiac glyph follows the astrology master switch and **Show Western zodiac signs**; the Year, Month, and Day animal emojis and their three clash animals follow the master switch and **Show Chinese Ganzhi** for dates in the supported 1900–2100 year/month range. The two Ganzhi badges read `[year month day] × [clash year month day]`, with × outside both badges. Whenever the third row would otherwise be empty, it shows the localized app name and current version.
  - **Width and Height**: The widget can shrink horizontally to two launcher columns and grow vertically to two rows (`android:resizeMode="horizontal|vertical"`, maximum resize height 140dp). At 2×1, the solar line uses a short month, omits the Gregorian year and Buddhist Era prefix, the lunar line shows day and month, and the third line shows traditional animal year and Sak. Western zodiac and Ganzhi badges are hidden at this width; the holy-day lotus remains available.
  - At short one-row heights, Glance measures the rendered text and tightens vertical spacing first. If it needs more room, it scales the text proportionally down to 75% of its usual size. All three detail rows and the time zone emoji remain in the layout.

### App Settings & System Integration
- **Settings → Widgets**: Located directly after Notifications in the main app settings.
- **Master Enablement**: "Enable widgets" switch (`widgetsEnabled`, OFF by default). When toggled off, `PackageManager.setComponentEnabledSetting` disables all five widget receivers (`COMPONENT_ENABLED_STATE_DISABLED`) and cancels their queued, periodic and midnight refreshes.
- **Category & Privacy Controls**: 4 expandable toggles:
  1. *Personal events*
  2. *Public holidays*
  3. *Observances*
  4. *Hide personal event details* (shows event count only, suppressing titles and times)
- **Dedicated Widget Font Size**: All five widgets follow the dedicated **Settings → Widgets → Font size** option (`widgetFontScale`, 100% by default, shown only while widgets are enabled), fully decoupled from the in-app font size. The picker offers the full **80%–200%** range without a font-size cap. Responsive layouts may hide optional details as space gets tight; Planner measures text to pack event chips across available rows.
- **Add Widgets**: A full-width **Add widgets** button at the bottom of the enabled Widgets settings card opens a swipeable chooser. Each page shows a preview, widget name and target size. The Add action requests the selected widget through Android's launcher pinning flow when the launcher supports it.
- **Shared Appearance and Content**: Focus, Productivity, Month, Planner, and Glance reload the app's language, theme, accent color, and selected time zone. The Widgets category and privacy switches filter event lists, badges, and month markers consistently; when enabled, the Productivity widget keeps Western zodiac names in English in both language modes, matching Date details. Changing any setting refreshes installed widgets immediately while the app is open. Turning off widgets also cancels queued, periodic, and midnight refreshes.

### Preview Thumbnails
- Static PNG preview thumbnails for Focus, Productivity, Month, Planner, and Glance are placed in `res/drawable-nodpi/` (Light) and `res/drawable-night-nodpi/` (Dark). Planner and Glance also declare XML preview layouts that display those supplied images on Android 12 and newer, while `previewImage` remains available as a fallback. The Android launcher selects previews using its system theme. The in-app chooser resolves the supplied light/dark image against the current app theme through a configuration-specific resource context, including when app and device themes differ. It preserves the original colors and transparency without an additional dark-mode filter.
