package com.ahmedtaha.hydrate.goal

/** Goal Reached (CONTEXT.md): Progress meets the Hydration Day's goal. The one rule every caller shares. */
fun isGoalReached(progressMl: Int, goalMl: Int): Boolean = progressMl >= goalMl
