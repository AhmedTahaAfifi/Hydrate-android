package com.ahmedtaha.hydrate.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.history.HistoryScreen
import com.ahmedtaha.hydrate.settings.SettingsScreen
import com.ahmedtaha.hydrate.today.TodayScreen
import kotlinx.serialization.Serializable

@Serializable data object TodayKey : NavKey

@Serializable data object HistoryKey : NavKey

@Serializable data object SettingsKey : NavKey

private enum class Tab(val key: NavKey, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
  Today(TodayKey, R.string.tab_today, R.drawable.ic_drop),
  History(HistoryKey, R.string.tab_history, R.drawable.ic_bar_chart),
  Settings(SettingsKey, R.string.tab_settings, R.drawable.ic_gear),
}

/** Bottom-bar shell. Today is always the stack root, so Back from another tab returns to Today. */
@Composable
fun HydrateNavigation() {
  val backStack = rememberNavBackStack(TodayKey)

  Scaffold(
    bottomBar = {
      Column {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
          Tab.entries.forEach { tab ->
            val selected = backStack.lastOrNull() == tab.key
            NavigationBarItem(
              selected = selected,
              onClick = {
                backStack.removeAll { it != TodayKey }
                if (tab.key != TodayKey) backStack.add(tab.key)
              },
              icon = { Icon(painterResource(tab.icon), contentDescription = null) },
              label = { Text(stringResource(tab.label), fontWeight = if (selected) FontWeight.ExtraBold else null) },
              colors = NavigationBarItemDefaults.colors(
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
              ),
            )
          }
        }
      }
    }
  ) { padding ->
    NavDisplay(
      backStack = backStack,
      modifier = Modifier.padding(padding),
      onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
      // Scopes each screen's ViewModel to its back-stack entry.
      entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
      entryProvider =
        entryProvider {
          entry<TodayKey> { TodayScreen() }
          entry<HistoryKey> { HistoryScreen() }
          entry<SettingsKey> { SettingsScreen() }
        },
    )
  }
}
