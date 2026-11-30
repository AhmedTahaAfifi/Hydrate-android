# Hydrate — v1 Design

Status: **accepted 2026-11-28**. Vocabulary follows [CONTEXT.md](../CONTEXT.md); key decisions are in [docs/adr](adr/).

## 1. Product scope (v1)

| In | Out (later, maybe) |
|---|---|
| Daily Goal suggested from Body Profile, editable | Weather-adjusted goal |
| Water-only Intakes via Quick Amounts + custom amount | Other beverages / hydration factors |
| Paced Reminders (default) and Interval Reminders | Custom fixed reminder times |
| Record Intake + Snooze from the Reminder notification | Wear OS app / tile |
| Glance widget 2×2 and 4×2 | Accounts, cloud sync, backend |
| Today / History / Settings, onboarding | CSV export, streak freezes |
| Arabic (RTL) + English, ml + fl oz | Ads, billing |
| Local-first + Android Auto Backup | |

Platform: phone, minSdk 26, targetSdk 37, Kotlin + Jetpack Compose (Material 3). Free.

## 2. System design

No server. Everything runs on device (ADR-0001).

```mermaid
flowchart LR
  subgraph UI
    Today[Today screen]
    History[History screen]
    Settings[Settings screen]
    Onb[Onboarding]
    Widget[Glance widget]
    Notif[Reminder notification]
  end
  subgraph Domain
    LogIntake[RecordIntake]
    Pacer[ReminderPlanner]
    DayCalc[HydrationDayResolver]
    GoalCalc[GoalSuggester]
    StreakCalc[StreakCalculator]
  end
  subgraph Data
    IntakeRepo[IntakeRepository → Room]
    SettingsRepo[SettingsRepository → DataStore]
  end
  subgraph Android
    Alarm[AlarmManager]
    Receivers[Alarm / Boot / TimeChange / Action receivers]
  end

  Today & Widget & Notif --> LogIntake
  LogIntake --> DayCalc --> IntakeRepo
  LogIntake --> Pacer
  Pacer --> Alarm --> Receivers --> Notif
  Receivers --> Pacer
  History --> IntakeRepo
  History --> StreakCalc
  Onb & Settings --> SettingsRepo
  Onb --> GoalCalc
  SettingsRepo --> Pacer
```

### 2.1 Core flows

**Record Intake** (from Today, widget, or notification action):
1. Resolve the Hydration Day for `now` (§2.3).
2. `ensureDayRecord` for that day (see **Goal source** below).
3. Insert the Intake.
4. If Progress ≥ goal and it wasn't before → Goal Reached: reschedule (arms the next Hydration Day's first Reminder), post the "Goal reached" notification.
5. Otherwise → ReminderPlanner reschedules the next Reminder.
6. UI updates reactively from Room `Flow`s; `WidgetRefresher` collects Room's invalidation tracker and Quick Amounts to call `updateAll` on both widgets.

**Reminder fires**: AlarmReceiver → check still inside Awake Window and not Goal Reached → post notification with actions **+{default Quick Amount}** and **Snooze 15 min** → schedule next.

**Reschedule triggers**: Intake recorded/deleted, Snooze, settings change, `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, app start (keeps and re-arms a still-future Reminder rather than replanning from now). Exactly one pending alarm at any time (ADR-0004).

**Goal source (single rule)**: anything that compares Progress to a goal — Today screen, Goal Reached, Streak, History, *and* ReminderPlanner — uses the `goalMl` of the current Hydration Day's Day Record, never the Daily Goal setting directly. Settings supplies only the *default* for a new Day Record.
- Day Record creation is lazy and shared: whoever first needs today's goal (Record Intake, a reschedule trigger, opening Today) calls `ensureDayRecord(hydrationDay)`, which inserts `goalMl = current Daily Goal` if none exists. So a morning Reminder before any Intake still has a goal.
- **Editing the Daily Goal** (Settings or "recalculate from profile") writes the setting **and** updates `goalMl` on the *current* Hydration Day's Day Record, then reschedules. Past Day Records are never touched (ADR-0003). If the new goal is ≤ today's Progress, Goal Reached fires immediately.

### 2.2 Reminder planning

Pure function, unit-tested: `nextReminderAt(now, progress, goal, awakeWindow, mode, settings): Instant?`

Inputs: `goal` = today's Day Record `goalMl` (§2.1 Goal source), **not** the Daily Goal setting; `progress` = sum of today's Intakes; `awakeWindow`, `mode`, interval and default Quick Amount come from Settings. The caller (RecordIntake, receivers) loads these and passes them in; the planner reads no repository.

- **Paced** (default): `remaining = goal − progress`; `sips = ceil(remaining / defaultQuickAmount)`; `gap = (sleepTime − now) / sips`, clamped to **[30 min, 120 min]**. Next = `now + gap`. Null if Goal Reached or past sleep time.
- **Interval**: next multiple of N minutes (default 60) after `now` inside the Awake Window.
- Outside the Awake Window → first Reminder = wake time + 30 min of the next Hydration Day.
- Snooze → `now + 15 min`, still bounded by sleep time.

### 2.3 Hydration Day resolution

Intake at instant `t` belongs to the Hydration Day whose wake time `W` satisfies `W ≤ t < W_next` (ADR-0003). The resolved day (a `LocalDate` naming the day it started) is **stored on the Intake at write time**; changing wake time later never re-buckets past Intakes.

### 2.4 Goal suggestion

`goalMl = weightKg × 33 ml + activityBonus` where bonus = low 0 / moderate 350 / high 700, rounded to the nearest 50 ml, clamped [1500, 4500]. Suggestion only; user value wins.

### 2.5 Data model

**Room — `IntakeEntity`**
| field | type | note |
|---|---|---|
| id | Long PK | auto |
| amountMl | Int | always ml (display converts) |
| recordedAt | Instant (epoch ms) | |
| hydrationDay | LocalDate (epoch day) | indexed; set at write time |
| source | enum APP / WIDGET / NOTIFICATION | analytics-free, for debugging |

**Room — `DayRecordEntity`**
| field | type | note |
|---|---|---|
| hydrationDay | LocalDate PK | |
| goalMl | Int | goal snapshot for that day |

Progress and Goal Reached are **derived** (`SUM(amountMl) GROUP BY hydrationDay` vs `goalMl`), never stored.

**DataStore (Preferences) — settings**: `onboarded`, `weightKg`, `activityLevel`, `dailyGoalMl`, `wakeTime`, `sleepTime`, `reminderMode`, `intervalMinutes`, `remindersEnabled`, `quickAmountsMl` (default 250/500/750; first is the notification default), `unit` (ML / FL_OZ; US fl oz, whole numbers for display and entry), `dynamicColor`, `remindersBannerDismissed`.

Backup: Auto Backup includes the Room DB and DataStore files (explicit `data_extraction_rules.xml`).

## 3. Architecture

Per ADR-0005: single `app` module, packages by feature, MVVM + unidirectional data flow, Hilt, Navigation 3, Coroutines/Flow.

```
com.ahmedtaha.hydrate
├── HydrateApp.kt            @HiltAndroidApp, notification channel
├── MainActivity.kt          edge-to-edge, NavDisplay
├── navigation/              Nav3 keys + entries
├── core/
│   ├── db/                  HydrateDatabase, converters
│   ├── datastore/           SettingsDataSource
│   ├── time/                Clock injection (testable "now")
│   └── designsystem/        theme, colors, type, WaterGlass composable
├── intake/                  IntakeRepository, RecordIntake, DAO, entity
├── goal/                    GoalSuggester, DayRecord DAO
├── reminder/                ReminderPlanner (pure), ReminderScheduler (AlarmManager),
│                            AlarmReceiver, RescheduleReceiver (boot, time, time zone), NotificationActionReceiver
├── today/                   TodayScreen, TodayViewModel
├── history/                 HistoryScreen, HistoryViewModel, StreakCalculator, charts
├── settings/                SettingsScreen, SettingsViewModel
├── onboarding/              OnboardingScreen(s), OnboardingViewModel
└── widget/                  Glance widgets (2×2, 4×2), RecordIntake action callback
```

Rules:
- Pure logic (`ReminderPlanner`, `HydrationDayResolver`, `GoalSuggester`, `StreakCalculator`) has **no Android imports** and takes a `Clock` → unit-testable.
- ViewModels expose one `StateFlow<UiState>` + event functions; screens are stateless composables + previews.
- Receivers and widget reach repositories via Hilt `@AndroidEntryPoint` / `EntryPointAccessors`.
- Template's `DataRepository` / `MainScreen` are replaced, not extended.

Planned dependencies (beyond template): Hilt (+ hilt-navigation-compose), Room (+ KSP), DataStore Preferences, Glance AppWidget, Roborazzi (test). No chart library, no networking library.

## 4. UI / UX

### 4.1 Navigation

```
First launch → Onboarding (≤4 steps) → Today
Bottom bar:  Today | History | Settings
```

### 4.2 Onboarding (each step skippable → default)
1. **You** — weight + Activity Level (default 70 kg, moderate).
2. **Your day** — wake / sleep time (default 07:00 / 23:00); units auto from locale.
3. **Reminders** — explainer screen → `POST_NOTIFICATIONS` request (Android 13+). Denied → app works, Today shows a dismissible "Reminders off" banner.
4. **Your goal** — suggested Daily Goal, editable → Start.

### 4.3 Today
- **WaterGlass**: glass silhouette, animated wave fill = Progress (static fill if system animations off). Center text "1,250 / 2,500 ml", sub-text "Next reminder ~14:30".
- Row of Quick Amount chips + "Custom" (bottom sheet number input).
- Today's Intakes list: time + amount, swipe-to-delete.
- Every record: haptic tick, wave rises, snackbar "Added 250 ml · Undo".
- Goal Reached: coral pulse + one strong haptic; Reminders stop.

### 4.4 History
- Header stats: current Streak, 7-day average, best day.
- Week bar chart (7 bars vs each day's own goal line), Compose Canvas.
- Month calendar heat-map (intensity = % of that day's goal); tap a day → that day's Intakes (read-only).

### 4.5 Settings
Daily Goal (with "recalculate from profile"), Body Profile, Awake Window, Reminder mode + interval, reminders on/off, Quick Amounts (edit 3), units, dynamic color toggle, language follows system (per-app language via Android 13 locale picker), about.

### 4.6 Notifications
- Channel "Reminders" (default importance), channel "Goal reached" (low).
- Body: rotating ~8 friendly lines per language, with remaining amount: "Halfway there — 1,250 ml to go 💧". No guilt-tripping.
- Actions: **+250 ml** (first Quick Amount), **Snooze 15 min**. Action records without opening the app, then updates the notification to "Added 250 ml ✓" and auto-cancels.

### 4.7 Widget
- 2×2: mini progress ring/fill + "+250 ml".
- 4×2: progress + three Quick Amount buttons.
- Actions write directly via `RecordIntake`; no app launch. Tap progress → opens Today.

### 4.8 Visual system
- Palette: primary deep water blue, secondary aqua, accent coral **only** for Goal Reached; full light + dark schemes; dynamic color opt-in.
- Type: Nunito (Latin) + IBM Plex Sans Arabic, via downloadable Google Fonts.
- Shapes: Material 3 rounded; generous spacing; edge-to-edge.

### 4.9 Accessibility & i18n
- TalkBack labels everywhere; WaterGlass announces "1,250 of 2,500 millilitres".
- 48 dp touch targets, text scale to 200 %, WCAG AA contrast in both themes.
- All strings in resources (`values/`, `values-ar/`); layout uses start/end only; numbers formatted with locale.

## 5. Testing & CI

| Layer | Tool | Covers |
|---|---|---|
| Unit | JUnit + kotlinx-coroutines-test | ReminderPlanner, HydrationDayResolver, GoalSuggester, StreakCalculator |
| DAO | Room in-memory | queries, day grouping, goal snapshot, `ensureDayRecord` idempotent, goal edit updates only today |
| UI | Compose UI test | Today record/undo, onboarding flow |
| Screenshot | Roborazzi | Today + History × light/dark × LTR/RTL |
| E2E (pre-release) | ARTEMIS journeys on device | notification actions, widget, reboot reschedule |

CI: GitHub Actions on PR → `assembleDebug`, unit + Roborazzi verify, lint. Gitea is a mirror (push both remotes).

## 6. Delivery plan (proposed slices)

1. Foundation: minSdk 26, Hilt, Room, DataStore, theme + fonts, nav shell, CI.
2. Intake core: RecordIntake, Today screen with WaterGlass, undo/delete.
3. Onboarding + Settings + GoalSuggester.
4. Reminders: planner, scheduler, receivers, notification actions.
5. History: Day Records, Streak, charts.
6. Widget.
7. Arabic strings, accessibility pass, screenshot tests, ARTEMIS journeys, release build.

## 7. Assumed defaults — confirm or change

| Item | Default |
|---|---|
| Goal formula | 33 ml/kg + activity bonus (0/350/700), clamp 1500–4500 |
| Paced gap clamp | 30–120 min |
| Interval default | 60 min |
| Snooze | 15 min |
| First Reminder of day | wake + 30 min |
| Quick Amounts | 250 / 500 / 750 ml |
| Awake Window | 07:00–23:00 |
