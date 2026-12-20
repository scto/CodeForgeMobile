/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

/** Symbolnamen der Werkbank-Beiträge (`ViewContribution.icon`, `ActionContribution.icon`) → Material-Symbole. */
object WorkbenchIcons {
    private val ICONS: Map<String, ImageVector> = mapOf(
        "analytics" to Icons.Filled.Analytics, "android" to Icons.Filled.Android, "build" to Icons.Filled.Build,
        "bug" to Icons.Filled.BugReport, "cloud" to Icons.Filled.Cloud, "code" to Icons.Filled.Code,
        "dashboard" to Icons.Filled.Dashboard, "description" to Icons.Filled.Description, "extension" to Icons.Filled.Extension,
        "folder" to Icons.Filled.Folder, "palette" to Icons.Filled.Palette, "play" to Icons.Filled.PlayArrow,
        "search" to Icons.Filled.Search, "settings" to Icons.Filled.Settings, "storage" to Icons.Filled.Storage,
        "terminal" to Icons.Filled.Terminal, "translate" to Icons.Filled.Translate, "widgets" to Icons.Filled.Widgets,
    )

    /** Material-Symbol zu [name]; `null` bei unbekanntem oder fehlendem Namen. */
    fun byName(name: String?): ImageVector? = name?.lowercase()?.let(ICONS::get)
}
