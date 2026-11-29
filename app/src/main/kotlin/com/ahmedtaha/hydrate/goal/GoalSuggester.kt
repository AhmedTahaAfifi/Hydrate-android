package com.ahmedtaha.hydrate.goal

import com.ahmedtaha.hydrate.settings.ActivityLevel

/** Pure Daily Goal suggestion from Body Profile (DESIGN.md §2.4). */
object GoalSuggester {
  private const val MIN_GOAL_ML = 1500
  private const val MAX_GOAL_ML = 4500
  private const val ROUND_STEP_ML = 50

  fun suggest(weightKg: Int, activityLevel: ActivityLevel): Int {
    val bonus =
      when (activityLevel) {
        ActivityLevel.LOW -> 0
        ActivityLevel.MODERATE -> 350
        ActivityLevel.HIGH -> 700
      }
    val raw = weightKg * 33 + bonus
    val rounded = ((raw + ROUND_STEP_ML / 2).coerceAtLeast(0) / ROUND_STEP_ML) * ROUND_STEP_ML
    return rounded.coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
  }
}
