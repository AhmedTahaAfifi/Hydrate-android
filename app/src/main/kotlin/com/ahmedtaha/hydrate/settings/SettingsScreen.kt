package com.ahmedtaha.hydrate.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme

// ponytail: placeholder until its slice (DESIGN.md §6) lands.
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineMedium)
  }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
  HydrateTheme { SettingsScreen() }
}
