# Hydrate

A personal drink-water reminder: it sets a daily water target, nudges the user to drink across their waking hours, and records what they drink.

## Language

### Goal

**Hydration Day**:
The period from one wake time to the next wake time; every Intake belongs to exactly one Hydration Day. Not the calendar day.
_Avoid_: Day, date, today (when the calendar day is meant)

**Daily Goal**:
The amount of water the user aims to drink in one Hydration Day (stored in ml, displayed in the user's Display Unit). Suggested from Body Profile, editable by the user.
_Avoid_: Target, quota, limit

**Display Unit**:
The unit used to show and enter water amounts (ml or US fl oz, whole numbers); stored values stay ml.
_Avoid_: Measurement system

**Body Profile**:
The user's weight and Activity Level, used only to suggest a Daily Goal.
_Avoid_: User profile, account

**Activity Level**:
A coarse self-reported label for how physically active the user is (e.g. low / moderate / high).
_Avoid_: Exercise score

### Intake

**Intake**:
One recorded act of drinking: an amount of water at a point in time.
_Avoid_: Drink, log entry, record, sip

**Quick Amount**:
A preset Intake size the user can record with one tap (e.g. 250 ml, 500 ml).
_Avoid_: Cup, preset, shortcut

**Progress**:
The sum of Intakes in the current Hydration Day relative to the Daily Goal.
_Avoid_: Total, score

**Goal Reached**:
The moment Progress first meets the Daily Goal in a Hydration Day; Reminders stop for the rest of that day.
_Avoid_: Done, complete

### History

**Day Record**:
A past or current Hydration Day together with the Daily Goal that was in force for it; success is judged against that goal, never the current one. Only the current day's goal can still change.
_Avoid_: Daily summary, entry

**Streak**:
The count of consecutive Hydration Days that reached Goal Reached, ending at the most recent completed day; the in-progress day never breaks it.
_Avoid_: Chain, run

### Reminders

**Awake Window**:
The daily span between wake time and sleep time during which Reminders may fire.
_Avoid_: Active hours, schedule

**Reminder**:
A notification prompting the user to drink, from which they can record an Intake directly.
_Avoid_: Alarm, alert, nudge

**Paced Reminders**:
Reminder mode where the remaining Daily Goal is spread over the rest of the Awake Window, so recording an Intake pushes the next Reminder later.
_Avoid_: Smart reminders, adaptive

**Interval Reminders**:
Reminder mode where Reminders fire every fixed N minutes inside the Awake Window, regardless of Intake.
_Avoid_: Fixed reminders, timer

**Snooze**:
A user action on a Reminder that delays the next Reminder by a fixed short time without recording an Intake.
_Avoid_: Dismiss, postpone
