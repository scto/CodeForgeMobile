/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 *
 * Store in der Seitenleiste des Arbeitsbereichs (wie die Erweiterungsansicht von Acode/VS Code): Kopfzeile mit
 * Sortierung, Sideload und „Store öffnen“, Suchfeld, darunter die aufklappbaren Bereiche „Entdecken“ (Katalog) und
 * „Installiert“ – je eine kompakte Zeile pro Paket. Tippen öffnet die Details mit allen Aktionen.
 */
package com.codeforge.feature.settings.store

import androidx.compose.foundation.clickable
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.feature.plugins.PluginDialogs
import com.codeforge.feature.plugins.PluginType
import com.codeforge.feature.plugins.PluginIconTile
import com.codeforge.feature.plugins.PluginsUiEffect
import com.codeforge.feature.plugins.PluginsViewModel
import com.codeforge.feature.plugins.ProblemMarker
import com.codeforge.feature.plugins.compactInstalledPlugins
import com.codeforge.feature.plugins.compactPlugins
import com.codeforge.feature.plugins.rememberPluginArchivePicker
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

/** Store und installierte Plugins als kompakte Seitenleisten-Ansicht. */
@Composable
fun StoreSidebarPanel(
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier,
    onMessage: (String) -> Unit = {},
    storeViewModel: StoreViewModel = hiltViewModel(),
    pluginsViewModel: PluginsViewModel = hiltViewModel(),
) {
    val store by storeViewModel.uiState.collectAsState()
    val plugins by pluginsViewModel.uiState.collectAsState()
    LaunchedEffect(store.message) {
        store.message?.let {
            onMessage(it)
            storeViewModel.onEvent(StoreUiEvent.MessageShown)
        }
    }
    LaunchedEffect(Unit) {
        pluginsViewModel.effect.collectLatest { effect ->
            if (effect is PluginsUiEffect.ShowSnackbar) onMessage(effect.message)
        }
    }
    PluginDialogs(plugins, pluginsViewModel::onEvent)
    val pickArchive = rememberPluginArchivePicker(pluginsViewModel::onEvent)

    var query by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<StoreItem?>(null) }
    val requestInstall: (StoreItem) -> Unit = { item ->
        if (item.needsConfirmation || item.packChoices.isNotEmpty()) {
            pending = item
        } else {
            storeViewModel.onEvent(StoreUiEvent.Install(item))
        }
    }

    Column(modifier.fillMaxSize()) {
        SidebarHeader(
            sort = store.sort,
            onSort = { storeViewModel.onEvent(StoreUiEvent.SetSort(it)) },
            onSideload = pickArchive,
            onReload = { storeViewModel.onEvent(StoreUiEvent.Reload) },
            onOpenStore = onOpenStore,
        )
        SidebarSearch(query = query, onQuery = { query = it })
        if (store.refreshing || store.installingId != null || plugins.installProgressPercent != null) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        } else {
            HorizontalDivider(Modifier.padding(top = 8.dp))
        }
        SidebarLists(store, plugins, query, storeViewModel::onEvent, pluginsViewModel::onEvent, requestInstall, Modifier.weight(1f))
    }
    pending?.let { item ->
        PendingInstallDialog(item, catalog(store), onDone = { pending = null }, onInstall = { chosen -> storeViewModel.onEvent(StoreUiEvent.Install(item, chosen)) })
    }
    StoreSidebarDetail(store, storeViewModel::onEvent, requestInstall, onTag = { query = it })
}

@Composable
private fun SidebarLists(
    store: StoreUiState,
    plugins: com.codeforge.feature.plugins.PluginsUiState,
    query: String,
    onStoreEvent: (StoreUiEvent) -> Unit,
    onPluginsEvent: (com.codeforge.feature.plugins.PluginsUiEvent) -> Unit,
    requestInstall: (StoreItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var exploreOpen by rememberSaveable { mutableStateOf(false) }
    var installedOpen by rememberSaveable { mutableStateOf(true) }
    val searching = query.isNotBlank()
    val catalog = store.catalog
    val titles = remember(catalog) { catalog?.tree.orEmpty().associate { it.id to it.title } }
    val explore = remember(catalog, query, store.sort, store.stats) {
        catalog?.let { StoreQuery.sort(StoreQuery.filter(it.items, null, emptySet(), query, titles), store.sort, store.stats, query) }
            .orEmpty()
    }
    val installed = remember(plugins, query) { plugins.compactPlugins(query) }
    val recommended = remember(catalog, store.recommendedIds) {
        store.recommendedIds.mapNotNull { id -> catalog?.items?.firstOrNull { it.id == id } }
    }
    LazyColumn(modifier.fillMaxWidth()) {
        if (recommended.isNotEmpty() && !searching) {
            item(key = "head:recommended") {
                SectionHeader(title = stringRes(R.string.store_recommended_project), count = recommended.size, open = true, onToggle = {})
            }
            items(recommended, key = { "rec:" + it.id }) { item ->
                ExploreRow(item, store, onOpen = { onStoreEvent(StoreUiEvent.ShowDetail(item.id)) }, onEvent = onStoreEvent, requestInstall = requestInstall)
            }
        }
        item(key = "head:explore") {
            SectionHeader(
                title = stringRes(R.string.sidebar_explore),
                count = explore.size,
                open = exploreOpen || searching,
                onToggle = { exploreOpen = !exploreOpen },
            )
        }
        if (exploreOpen || searching) exploreSection(store, explore, onStoreEvent, requestInstall)
        item(key = "head:installed") {
            SectionHeader(
                title = stringRes(R.string.store_filter_installed),
                count = installed.size,
                open = installedOpen || searching,
                onToggle = { installedOpen = !installedOpen },
                problems = plugins.problemIds.size,
            )
        }
        if (installedOpen || searching) compactInstalledPlugins(installed, plugins, onPluginsEvent)
    }
}

@Composable
private fun PendingInstallDialog(item: StoreItem, catalog: List<StoreItem>, onDone: () -> Unit, onInstall: (List<String>) -> Unit) {
    if (item.packChoices.isNotEmpty()) {
        StorePackChoiceDialog(item = item, catalog = catalog, onConfirm = { chosen -> onDone(); onInstall(chosen) }, onDismiss = onDone)
    } else {
        StoreToolConfirmDialog(item, onConfirm = { onDone(); onInstall(emptyList()) }, onDismiss = onDone)
    }
}

private fun catalog(state: StoreUiState): List<StoreItem> = state.catalog?.items.orEmpty()

@Composable
private fun StoreSidebarDetail(
    store: StoreUiState,
    onEvent: (StoreUiEvent) -> Unit,
    requestInstall: (StoreItem) -> Unit,
    onTag: (String) -> Unit,
) {
    val catalog = store.catalog ?: return
    val item = store.detailId?.let { id -> catalog.items.firstOrNull { it.id == id } } ?: return
    val titles = remember(catalog) { catalog.tree.associate { it.id to it.title } }
    StoreDetailSheet(
        item = item,
        stats = store.stats[item.id],
        titles = titles,
        ratingUrl = catalog.ratingUrl,
        onDismiss = { onEvent(StoreUiEvent.ShowDetail(null)) },
        onTag = { tag -> onEvent(StoreUiEvent.ShowDetail(null)); onTag(tag) },
    ) {
        StoreItemActions(
            item = item,
            installed = item.id in store.installedPluginIds,
            serverState = store.serverStates[item.id],
            installing = store.installingId == item.id,
            installingServer = item.id in store.installingServerIds,
            installBusy = store.installingId != null,
            onInstall = { requestInstall(item) },
            onInstallServer = { onEvent(StoreUiEvent.InstallServer(item)) },
            onUninstall = { onEvent(StoreUiEvent.Uninstall(item)) },
        )
    }
}

@Composable
private fun SidebarHeader(
    sort: StoreSort,
    onSort: (StoreSort) -> Unit,
    onSideload: () -> Unit,
    onReload: () -> Unit,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMenu by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringRes(R.string.drawer_plugins), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Box {
            TooltipIconButton(onClick = { sortMenu = true }, label = stringRes(R.string.store_sort)) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringRes(R.string.store_sort))
            }
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                StoreSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringRes(sortLabel(option))) },
                        leadingIcon = if (option == sort) {
                            { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                        onClick = { sortMenu = false; onSort(option) },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.store_retry)) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = { sortMenu = false; onReload() },
                )
            }
        }
        TooltipIconButton(onClick = onSideload, label = stringRes(R.string.plugins_plugin_installieren)) {
            Icon(Icons.Filled.Add, contentDescription = stringRes(R.string.plugins_plugin_installieren))
        }
        TooltipIconButton(onClick = onOpenStore, label = stringRes(R.string.store_open_full)) {
            Icon(Icons.Filled.Storefront, contentDescription = stringRes(R.string.store_open_full))
        }
    }
}

@Composable
private fun SidebarSearch(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    CfSearchField(
        query = query,
        onQuery = onQuery,
        placeholder = stringRes(R.string.sidebar_plugins_search),
        leadingIcon = Icons.Filled.Search,
        modifier = modifier.fillMaxWidth().padding(horizontal = CfSpace.M),
    )
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    problems: Int = 0,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (open) Icons.Filled.ArrowDropDown else Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = null,
            tint = CfColors.textSecondary,
        )
        Text(
            stringRes(R.string.sidebar_section_count, title, count),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        if (problems > 0) ProblemMarker(problems)
    }
}

private fun LazyListScope.exploreSection(
    store: StoreUiState,
    entries: List<StoreItem>,
    onEvent: (StoreUiEvent) -> Unit,
    requestInstall: (StoreItem) -> Unit,
) {
    val catalog = store.catalog
    when {
        catalog == null && store.isLoading -> item(key = "explore:loading") {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringRes(R.string.store_loading), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 12.dp))
            }
        }
        catalog == null -> item(key = "explore:error") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                val error = if (store.unsupportedSchema) {
                    stringRes(R.string.store_unsupported_schema)
                } else {
                    stringRes(R.string.store_error, store.errorMessage.orEmpty())
                }
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.error,
                )
                TextButton(onClick = { onEvent(StoreUiEvent.Reload) }) { Text(stringRes(R.string.store_retry)) }
            }
        }
        entries.isEmpty() -> item(key = "explore:empty") {
            Text(
                stringRes(R.string.store_empty_category),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        else -> items(entries, key = { "explore:" + it.id }) { item ->
            ExploreRow(item, store, onOpen = { onEvent(StoreUiEvent.ShowDetail(item.id)) }, onEvent = onEvent, requestInstall = requestInstall)
        }
    }
}

@Composable
private fun ExploreRow(
    item: StoreItem,
    store: StoreUiState,
    onOpen: () -> Unit,
    onEvent: (StoreUiEvent) -> Unit,
    requestInstall: (StoreItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloads = store.stats[item.id].downloads
    val meta = listOfNotNull(
        item.version.takeIf { it.isNotBlank() }?.let { "v$it" },
        downloads.takeIf { it > 0 }?.let { "↓ " + compactCount(it) },
    ).joinToString(" · ")
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PluginIconTile(item.id, PluginType.ofStoreCategory(item.categoryId), size = 32.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                meta.ifEmpty { item.summary },
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            ExploreAction(item, store, onEvent, requestInstall)
        }
    }
}

// Rechter Knopf einer Zeile: Fortschritt, Installieren, Server nachinstallieren, installiert (✓) oder im Browser öffnen.
@Composable
private fun ExploreAction(item: StoreItem, store: StoreUiState, onEvent: (StoreUiEvent) -> Unit, requestInstall: (StoreItem) -> Unit) {
    val uri = LocalUriHandler.current
    val installed = item.id in store.installedPluginIds
    val serverState = store.serverStates[item.id]
    val busy = store.installingId != null
    if (store.installingId == item.id || item.id in store.installingServerIds) {
        RowProgress(store.installProgress.takeIf { store.installingId == item.id })
        return
    }
    when (storeMainAction(item, installed, serverState)) {
        StoreMainAction.INSTALL_SERVER -> IconButton(
            onClick = { if (installed) onEvent(StoreUiEvent.InstallServer(item)) else requestInstall(item) },
            enabled = !busy,
        ) {
            Icon(
                Icons.Filled.Download,
                contentDescription = stringRes(R.string.store_install),
                tint = if (installed) CfColors.error else CfColors.text,
            )
        }
        StoreMainAction.REMOVE_SERVER -> InstalledMark()
        StoreMainAction.PLUGIN -> PluginAction(installed, enabled = !busy) { requestInstall(item) }
        StoreMainAction.DOWNLOAD -> item.downloadUrl?.let { url ->
            IconButton(onClick = { runCatching { uri.openUri(url) } }) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = stringRes(R.string.store_download))
            }
        }
    }
}

@Composable
private fun RowProgress(progress: Float?) {
    if (progress != null) {
        CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    } else {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun PluginAction(installed: Boolean, enabled: Boolean, onInstall: () -> Unit) {
    if (installed) {
        InstalledMark()
    } else {
        IconButton(onClick = onInstall, enabled = enabled) {
            Icon(Icons.Filled.Download, contentDescription = stringRes(R.string.store_install))
        }
    }
}

@Composable
private fun InstalledMark() {
    Icon(
        Icons.Filled.CheckCircle,
        contentDescription = stringRes(R.string.store_filter_installed),
        tint = CfColors.brand,
        modifier = Modifier.size(20.dp),
    )
}

/** Kurze Zahl für Downloads: 950, 16.7K, 1.07M. */
internal fun compactCount(n: Long): String = when {
    n < THOUSAND -> n.toString()
    n < MILLION -> trimmed(n / THOUSAND.toDouble()) + "K"
    else -> trimmed(n / MILLION.toDouble()) + "M"
}

private fun trimmed(value: Double): String {
    val digits = if (value >= HUNDRED) 0 else if (value >= TEN) 1 else 2
    return String.format(Locale.ROOT, "%.${digits}f", value).trimEnd('0').trimEnd('.')
}

private const val THOUSAND = 1_000L
private const val MILLION = 1_000_000L
private const val HUNDRED = 100.0
private const val TEN = 10.0
