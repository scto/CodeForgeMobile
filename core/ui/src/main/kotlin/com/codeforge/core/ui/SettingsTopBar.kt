/**
 * Modul: :core:ui
 * @author Thomas Schmid
 *
 * Gemeinsame TopBar für alle Einstellungsseiten mit automatischem Zurück-Pfeil
 * (AutoMirrored für RTL) und konsistenter Lokalisierung.
 */
package com.codeforge.core.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.LocalCfDensity

/** Obere Leiste für Einstellungsseiten mit Titel, Zurück-Pfeil und optionalen Aktionen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringRes(R.string.common_zurueck),
                )
            }
        },
        actions = actions,
        expandedHeight = LocalCfDensity.current.barHeight,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = CfColors.panel),
        modifier = modifier,
    )
}

/** Wie oben, mit eigenen Farben. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    colors: TopAppBarColors,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringRes(R.string.common_zurueck),
                )
            }
        },
        actions = actions,
        expandedHeight = LocalCfDensity.current.barHeight,
        colors = colors,
        modifier = modifier,
    )
}
