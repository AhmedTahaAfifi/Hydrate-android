# Reminders use inexact idle-allowed alarms, not exact alarms or WorkManager

Reminders are scheduled with `AlarmManager.setAndAllowWhileIdle` (one alarm at a time, recomputed after every Intake, Snooze, boot, time or time-zone change). Exact alarms were rejected because Android 14+ gates them behind the `SCHEDULE_EXACT_ALARM` special permission and Play policy scrutiny, which a few minutes of precision doesn't justify. WorkManager was rejected because its 15-minute floor and loose timing suit background sync, not user-facing nudges.
