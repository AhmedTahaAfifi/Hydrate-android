package com.ahmedtaha.hydrate.navigation

import androidx.compose.runtime.Composable

/**
 * Onboarding until it is finished, then the app (DESIGN.md §4.1). [onboarded] is null while settings
 * load: nothing is composed then, so the app's screens can't snapshot a Day Record before onboarding.
 */
@Composable
fun AppGate(onboarded: Boolean?, onboarding: @Composable () -> Unit, app: @Composable () -> Unit) {
  when (onboarded) {
    null -> Unit
    false -> onboarding()
    true -> app()
  }
}
