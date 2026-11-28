# Hydration Day runs wake-to-wake, not midnight-to-midnight

Intakes are grouped by Hydration Day (wake time to next wake time) rather than calendar date, so a user who sleeps at 01:00 doesn't see Progress reset mid-evening. A future reader will expect `LocalDate` grouping; that is deliberately wrong here. Consequence: every Intake must be assigned to its Hydration Day using the Awake Window in force at the time, and changing wake time must not silently re-bucket past days.
