// Modul: :feature:git
package com.codeforge.feature.git.github

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.github.GitHubRateLimit
import com.codeforge.core.domain.github.GitHubRepo
import com.codeforge.core.domain.github.GitHubTokenKind
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace

/** Inhalt der Übersicht; nach unten ziehen aktualisiert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubDashboard(state: GitHubUiState, onEvent: (GitHubEvent) -> Unit, modifier: Modifier = Modifier) {
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { onEvent(GitHubEvent.Refresh) }, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.L),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M),
        ) {
            state.error?.let { err -> item { Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) } }
            item { ProfileCard(state) }
            item { SnapshotCard(state) }
            item { QuickActionsCard(state, onEvent) }
            item { RecentHeader(state) }
            items(state.repos, key = { it.fullName }) { RepoCard(it, state.loadedAtMillis) }
            state.rateLimit?.let { rate -> item { RateLimitCard(rate, state.loadedAtMillis, onEvent) } }
            item { ComingSoonCard() }
        }
    }
}

/** Profilbild (oder Initiale) des angemeldeten Nutzers. */
@Composable
fun GitHubAvatar(state: GitHubUiState, size: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    val avatar = state.avatar
    Box(modifier.size(size).clip(shape).background(CfColors.elevated), contentAlignment = Alignment.Center) {
        if (avatar != null) {
            Image(bitmap = avatar, contentDescription = state.session?.user?.login, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(state.session?.user?.login?.take(1)?.uppercase().orEmpty(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ProfileCard(state: GitHubUiState) {
    val session = state.session ?: return
    val user = session.user
    val uri = LocalUriHandler.current
    CfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GitHubAvatar(state, size = 56.dp)
            Column(Modifier.weight(1f).padding(start = CfSpace.M)) {
                Text(user.name ?: user.login, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("@${user.login}", style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
            }
            CfIconButton(Icons.AutoMirrored.Filled.OpenInNew, stringRes(R.string.github_open_profile), onClick = { uri.openUri(user.htmlUrl) })
        }
        user.bio?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = CfSpace.S)) }
        if (session.scopes.isNotEmpty()) {
            Row(Modifier.padding(top = CfSpace.S).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                session.scopes.forEach { CfBadge(it, CfColors.brand) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = CfSpace.M), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat(user.totalRepos, stringRes(R.string.github_repos))
            Stat(user.followers, stringRes(R.string.github_followers))
            Stat(user.following, stringRes(R.string.github_following))
        }
    }
}

@Composable
private fun Stat(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
    }
}

@Composable
private fun SnapshotCard(state: GitHubUiState) {
    val user = state.session?.user ?: return
    CfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringRes(R.string.github_snapshot), style = MaterialTheme.typography.titleMedium)
                Text(stringRes(R.string.github_snapshot_live), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            Icon(Icons.Filled.Group, contentDescription = null, tint = CfColors.textSecondary)
        }
        Spacer(Modifier.size(CfSpace.S))
        TileRow(
            Tile(Icons.Filled.Folder, user.totalRepos, stringRes(R.string.github_repositories)),
            Tile(Icons.Filled.Public, user.publicRepos, stringRes(R.string.github_public)),
        )
        Spacer(Modifier.size(CfSpace.S))
        TileRow(
            Tile(Icons.Filled.Lock, user.privateRepos, stringRes(R.string.github_private)),
            Tile(Icons.Filled.Group, user.followers, stringRes(R.string.github_followers)),
        )
    }
}

private class Tile(val icon: ImageVector, val value: Int, val label: String)

@Composable
private fun TileRow(first: Tile, second: Tile) {
    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        listOf(first, second).forEach { t ->
            CfCard(modifier = Modifier.weight(1f)) {
                Icon(t.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = CfColors.textSecondary)
                Text("${t.value}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(t.label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
            }
        }
    }
}

@Composable
private fun QuickActionsCard(state: GitHubUiState, onEvent: (GitHubEvent) -> Unit) {
    val uri = LocalUriHandler.current
    val login = state.session?.user?.login.orEmpty()
    CfCard {
        Text(stringRes(R.string.github_quick_actions), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(CfSpace.S))
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            QuickAction(Icons.Filled.Add, stringRes(R.string.github_new_repo), Modifier.weight(1f)) { uri.openUri(GitHubFormat.NEW_REPO_URL) }
            QuickAction(Icons.Filled.Folder, stringRes(R.string.github_repositories), Modifier.weight(1f)) { uri.openUri(GitHubFormat.reposUrl(login)) }
        }
        Spacer(Modifier.size(CfSpace.S))
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            QuickAction(Icons.Filled.Search, stringRes(R.string.github_search), Modifier.weight(1f)) { uri.openUri(GitHubFormat.SEARCH_URL) }
            QuickAction(Icons.Filled.Refresh, stringRes(R.string.github_refresh), Modifier.weight(1f)) { onEvent(GitHubEvent.Refresh) }
        }
        Text(stringRes(R.string.github_pull_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(top = CfSpace.S))
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    CfCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(CfColors.elevated), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = CfSpace.S))
        }
    }
}

@Composable
private fun RecentHeader(state: GitHubUiState) {
    val uri = LocalUriHandler.current
    Row(Modifier.fillMaxWidth().padding(top = CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
        Text(stringRes(R.string.github_recent), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = { uri.openUri(GitHubFormat.reposUrl(state.session?.user?.login.orEmpty())) }) {
            Text(stringRes(R.string.github_view_all))
        }
    }
}

@Composable
private fun RepoCard(repo: GitHubRepo, now: Long) {
    val uri = LocalUriHandler.current
    CfCard(onClick = { uri.openUri(repo.htmlUrl) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (repo.isPrivate) Icons.Filled.Lock else Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp), tint = CfColors.textSecondary)
            Text(repo.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (repo.isFork) Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = stringRes(R.string.github_fork), modifier = Modifier.size(16.dp), tint = CfColors.textSecondary)
        }
        repo.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repo.language?.let { lang ->
                Box(Modifier.size(10.dp).clip(CircleShape).background(GitHubFormat.languageColor(lang)))
                Text(lang, style = MaterialTheme.typography.labelMedium)
            }
            Counter(Icons.Filled.StarOutline, repo.stars)
            Counter(Icons.AutoMirrored.Filled.CallSplit, repo.forks)
            Text("● ${repo.openIssues}", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
            Spacer(Modifier.weight(1f))
            repo.updatedAtMillis?.let { Text(ageText(it, now), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary) }
        }
    }
}

@Composable
private fun Counter(icon: ImageVector, value: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = CfColors.textSecondary)
        Spacer(Modifier.width(2.dp))
        Text("$value", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
    }
}

@Composable
private fun ageText(millis: Long, now: Long): String {
    val (unit, n) = GitHubFormat.age(millis, now)
    val v = n.toInt()
    return when (unit) {
        GitHubFormat.AgeUnit.NOW -> stringRes(R.string.github_age_now)
        GitHubFormat.AgeUnit.MINUTES -> stringRes(R.string.github_age_minutes, v)
        GitHubFormat.AgeUnit.HOURS -> stringRes(R.string.github_age_hours, v)
        GitHubFormat.AgeUnit.DAYS -> stringRes(R.string.github_age_days, v)
        GitHubFormat.AgeUnit.MONTHS -> stringRes(R.string.github_age_months, v)
        GitHubFormat.AgeUnit.YEARS -> stringRes(R.string.github_age_years, v)
    }
}

@Composable
private fun RateLimitCard(rate: GitHubRateLimit, now: Long, onEvent: (GitHubEvent) -> Unit) {
    CfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringRes(R.string.github_rate_limit), style = MaterialTheme.typography.titleMedium)
                Text(stringRes(R.string.github_rate_core), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            Text("${rate.remaining} / ${rate.limit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { 1f - GitHubFormat.usedFraction(rate.used, rate.limit) },
            modifier = Modifier.fillMaxWidth().padding(vertical = CfSpace.S),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringRes(R.string.github_rate_resets, GitHubFormat.minutesUntil(rate.resetEpochSeconds, now).toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.TextButton(onClick = { onEvent(GitHubEvent.Refresh) }) { Text(stringRes(R.string.github_refresh)) }
        }
    }
}

@Composable
private fun ComingSoonCard() {
    CfCard {
        Row {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CfColors.brand)
            Column(Modifier.padding(start = CfSpace.S)) {
                Text(stringRes(R.string.github_more_title), style = MaterialTheme.typography.titleMedium)
                Text(stringRes(R.string.github_more_text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
        }
    }
}

/** Beschriftung der Verbindungsart („Classic-Token · 21 Scopes“). */
@Composable
fun connectionLabel(kind: GitHubTokenKind, scopes: Int): String = when (kind) {
    GitHubTokenKind.CLASSIC -> stringRes(R.string.github_connected_classic, scopes)
    GitHubTokenKind.FINE_GRAINED -> stringRes(R.string.github_connected_fine)
    GitHubTokenKind.OTHER -> stringRes(R.string.github_connected_other)
}
