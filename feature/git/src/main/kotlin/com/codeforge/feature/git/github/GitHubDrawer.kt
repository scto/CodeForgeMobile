// Modul: :feature:git
package com.codeforge.feature.git.github

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSpace

private val SECTION_ICONS: Map<GitHubSection, Pair<ImageVector, Int>> = mapOf(
    GitHubSection.OVERVIEW to (Icons.Filled.Dashboard to R.string.github_section_overview),
    GitHubSection.NOTIFICATIONS to (Icons.Filled.Notifications to R.string.github_notifications),
    GitHubSection.ORGANIZATIONS to (Icons.Filled.Apartment to R.string.github_section_orgs),
    GitHubSection.COLLABORATORS to (Icons.Filled.Group to R.string.github_section_collaborators),
    GitHubSection.PROJECTS to (Icons.Filled.ViewKanban to R.string.github_section_projects),
    GitHubSection.DISCUSSIONS to (Icons.Filled.Forum to R.string.github_section_discussions),
    GitHubSection.PACKAGES to (Icons.Filled.Inventory2 to R.string.github_section_packages),
    GitHubSection.PAGES to (Icons.Filled.Language to R.string.github_section_pages),
    GitHubSection.SECURITY to (Icons.Filled.Security to R.string.github_section_security),
    GitHubSection.WEBHOOKS to (Icons.Filled.Webhook to R.string.github_section_webhooks),
    GitHubSection.ACCESS_KEYS to (Icons.Filled.Key to R.string.github_section_keys),
    GitHubSection.SEARCH to (Icons.Filled.Search to R.string.github_section_search),
    GitHubSection.ANALYTICS to (Icons.Filled.Analytics to R.string.github_section_analytics),
    GitHubSection.SETTINGS to (Icons.Filled.Settings to R.string.github_section_settings),
)

/** Seitenleiste: Konto, Bereiche (noch nicht fertige mit „Bald“), Verbindung, Versionskontrolle, Abmelden. */
@Composable
fun GitHubDrawer(
    state: GitHubUiState,
    onSection: (GitHubSection) -> Unit,
    onOpenVersionControl: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalDrawerSheet(modifier = modifier.width(300.dp), drawerContainerColor = CfColors.panel) {
        Column(Modifier.fillMaxHeight()) {
            DrawerHeader(state)
            HorizontalDivider(color = CfColors.border)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = CfSpace.S)) {
                GitHubSection.entries.forEach { section ->
                    val (icon, label) = SECTION_ICONS.getValue(section)
                    val ready = section == GitHubSection.OVERVIEW
                    NavigationDrawerItem(
                        label = { Text(stringRes(label)) },
                        icon = { Icon(icon, contentDescription = null) },
                        badge = { if (!ready) Text(stringRes(R.string.github_soon), style = MaterialTheme.typography.labelMedium) },
                        selected = ready,
                        onClick = { onSection(section) },
                        modifier = Modifier.padding(horizontal = CfSpace.S),
                    )
                }
            }
            HorizontalDivider(color = CfColors.border)
            DrawerFooter(state, onOpenVersionControl, onSignOut)
        }
    }
}

@Composable
private fun DrawerHeader(state: GitHubUiState) {
    val user = state.session?.user
    Column(Modifier.padding(CfSpace.L)) {
        Text(stringRes(R.string.github_manager_label), style = MaterialTheme.typography.labelLarge, color = CfColors.textSecondary)
        Row(Modifier.padding(top = CfSpace.M), verticalAlignment = Alignment.CenterVertically) {
            GitHubAvatar(state, size = 48.dp)
            Column(Modifier.weight(1f).padding(start = CfSpace.M)) {
                Text(user?.name ?: user?.login.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("@${user?.login.orEmpty()}", style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
            }
            Box(Modifier.size(10.dp).background(CfColors.success, CircleShape))
        }
    }
}

@Composable
private fun DrawerFooter(state: GitHubUiState, onOpenVersionControl: () -> Unit, onSignOut: () -> Unit) {
    Column(Modifier.padding(CfSpace.M)) {
        state.session?.let { s ->
            Text(connectionLabel(s.tokenKind, s.scopes.size), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
        TextButton(onClick = onOpenVersionControl) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringRes(R.string.github_open_vcs), modifier = Modifier.padding(start = CfSpace.S))
        }
        TextButton(onClick = onSignOut) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(stringRes(R.string.github_disconnect), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = CfSpace.S))
        }
    }
}
