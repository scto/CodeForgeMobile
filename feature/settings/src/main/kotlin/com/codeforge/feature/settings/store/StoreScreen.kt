// Modul: :feature:settings
package com.codeforge.feature.settings.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import java.util.Locale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.plugins.icon
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.ui.text.style.TextOverflow
import com.codeforge.core.ui.EmbeddedActionsBar
import com.codeforge.core.ui.SettingsTopBar
import com.codeforge.core.ui.embeddedAwareInsets
import com.codeforge.feature.plugins.PluginType
import com.codeforge.feature.plugins.PluginTypeHeader

/** Route des Stores. */
@Composable
fun StoreRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    embedded: Boolean = false,
    viewModel: StoreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    StoreScreen(modifier = modifier, uiState = uiState, onEvent = viewModel::onEvent, onBack = onBack, embedded = embedded)
}

/** Bildschirm des Stores mit Kategorien und Einträgen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreScreen(
    modifier: Modifier = Modifier,
    uiState: StoreUiState,
    onEvent: (StoreUiEvent) -> Unit,
    onBack: () -> Unit = {},
    embedded: Boolean = false,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            snackbarHostState.showSnackbar(it)
            onEvent(StoreUiEvent.MessageShown)
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = CfColors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = embeddedAwareInsets(embedded),
        topBar = {
            val reloadAction: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                CfIconButton(Icons.Filled.Refresh, stringRes(R.string.store_retry), { onEvent(StoreUiEvent.Reload) })
            }
            if (embedded) EmbeddedActionsBar(actions = reloadAction)
            else SettingsTopBar(title = stringRes(R.string.store_title), onBack = onBack, actions = reloadAction)
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            val catalog = uiState.catalog
            if (catalog != null && uiState.refreshing) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            when {
                catalog == null && uiState.isLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(color = CfColors.brand)
                    Text(stringRes(R.string.store_loading), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = CfSpace.M))
                }
                catalog == null -> CfEmptyState(
                    title = if (uiState.unsupportedSchema) stringRes(R.string.store_unsupported_schema)
                    else stringRes(R.string.store_error, uiState.errorMessage.orEmpty()),
                    icon = Icons.Filled.Refresh,
                    action = { CfPrimaryButton(stringRes(R.string.store_retry), { onEvent(StoreUiEvent.Reload) }) },
                )
                else -> StoreContent(uiState = uiState, catalog = catalog, onEvent = onEvent)
            }
        }
    }
}

@Composable
private fun StoreContent(
    uiState: StoreUiState,
    catalog: StoreCatalog,
    onEvent: (StoreUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = uiState.filter
    val hasTree = catalog.tree.isNotEmpty()
    val titles = remember(catalog) { catalog.tree.associate { it.id to it.title } }
    // Kategoriepfad (Baum) bzw. flache Kategorie-ID älterer Kataloge; null = alle.
    val path = filter.takeIf { it != StoreUiState.FILTER_ALL && it != StoreUiState.FILTER_INSTALLED }
    val base = remember(catalog, path, uiState.query) { StoreQuery.filter(catalog.items, path, emptySet(), uiState.query, titles) }
    val entries = remember(base, uiState.selectedTags, uiState.sort, uiState.stats) {
        StoreQuery.sort(base.filter { item -> uiState.selectedTags.all { it in item.tags } }, uiState.sort, uiState.stats, uiState.query)
    }
    Column(modifier = modifier.fillMaxSize()) {
        StoreSearchBar(
            query = uiState.query,
            sort = uiState.sort,
            onQuery = { onEvent(StoreUiEvent.Search(it)) },
            onSort = { onEvent(StoreUiEvent.SetSort(it)) },
        )
        StoreFilterChips(
            categories = if (hasTree) StoreQuery.children(catalog.tree, catalog.items, null).map { it.first } else catalog.categories,
            selected = if (hasTree && path != null) path.substringBefore('/') else filter,
            onSelect = { onEvent(StoreUiEvent.SelectCategory(it)) },
            problems = installedProblemCount(),
        )
        if (hasTree && path != null) {
            StoreSubCategories(tree = catalog.tree, items = catalog.items, path = path, onSelect = { onEvent(StoreUiEvent.SelectCategory(it)) })
        }
        if (filter != StoreUiState.FILTER_INSTALLED) {
            val tags = remember(base) { StoreQuery.topTags(base) }
            StoreTagChips(tags = tags, selected = uiState.selectedTags, onToggle = { onEvent(StoreUiEvent.ToggleTag(it)) })
        }
        val note = listOfNotNull(
            when {
                uiState.cachedAt != null -> stringRes(R.string.store_offline_cached, uiState.cachedAt)
                catalog.updated.isNotBlank() -> stringRes(R.string.store_updated, catalog.updated)
                else -> null
            },
            stringRes(R.string.store_result_count, entries.size, catalog.items.size).takeIf { filter != StoreUiState.FILTER_INSTALLED },
        ).joinToString(" · ")
        if (note.isNotEmpty()) {
            Text(
                note,
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            )
        }
        uiState.detailId?.let { id ->
            catalog.items.firstOrNull { it.id == id }?.let { item ->
                StoreDetailSheet(
                    item = item,
                    stats = uiState.stats[item.id],
                    titles = titles,
                    ratingUrl = catalog.ratingUrl,
                    onDismiss = { onEvent(StoreUiEvent.ShowDetail(null)) },
                    onTag = { onEvent(StoreUiEvent.ShowDetail(null)); onEvent(StoreUiEvent.ToggleTag(it)) },
                )
            }
        }
        var pendingTool by remember { androidx.compose.runtime.mutableStateOf<StoreItem?>(null) }
        var expandedSections by rememberSaveable { mutableStateOf(listOf<String>()) }
        pendingTool?.let { tool ->
            if (tool.packChoices.isNotEmpty()) {
                StorePackChoiceDialog(
                    item = tool,
                    catalog = catalog.items,
                    onConfirm = { chosen -> pendingTool = null; onEvent(StoreUiEvent.Install(tool, chosen)) },
                    onDismiss = { pendingTool = null },
                )
            } else {
                StoreToolConfirmDialog(tool = tool, onConfirm = { pendingTool = null; onEvent(StoreUiEvent.Install(tool)) }, onDismiss = { pendingTool = null })
            }
        }
        if (filter == StoreUiState.FILTER_INSTALLED) {
            com.codeforge.feature.plugins.InstalledPluginsPanel(onMessage = { onEvent(StoreUiEvent.ShowMessage(it)) })
        } else if (entries.isEmpty()) {
            CfEmptyState(
                title = stringRes(R.string.store_empty_category),
                icon = Icons.Filled.Search,
                action = if (uiState.query.isNotBlank() || uiState.selectedTags.isNotEmpty()) {
                    { CfSecondaryButton(stringRes(R.string.store_clear_filters), { onEvent(StoreUiEvent.ClearFilters) }) }
                } else {
                    null
                },
            )
        } else {
            // Karten-Raster: 1 Spalte am Telefon, ab 600 dp zwei (UI3-Store).
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CARD_MIN_WIDTH.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.L),
                verticalArrangement = Arrangement.spacedBy(CfSpace.M),
                horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
            ) {
                // „Alle“: aufklappbare Bereiche nach Typ; Suche oder Tags öffnen alle Bereiche. Kategorien bleiben flach.
                val sectioned = filter == StoreUiState.FILTER_ALL
                val searching = uiState.query.isNotBlank() || uiState.selectedTags.isNotEmpty()
                val groups = if (sectioned) {
                    PluginType.group(entries) { PluginType.ofStoreCategory(it.categoryId) }
                } else {
                    listOf(null to entries)
                }
                groups.forEach { (type, sectionEntries) ->
                    val open = type == null || searching || type.key in expandedSections
                    if (type != null) {
                        item(key = "section:${type.key}", span = { GridItemSpan(maxLineSpan) }) {
                            PluginTypeHeader(
                                type = type,
                                count = sectionEntries.size,
                                expanded = open,
                                onToggle = {
                                    expandedSections = expandedSections.toggle(type.key)
                                },
                            )
                        }
                    }
                    if (open) storeItems(sectionEntries, uiState, onEvent) { pendingTool = it }
                }
            }
        }
    }
}

private fun LazyGridScope.storeItems(
    entries: List<StoreItem>,
    uiState: StoreUiState,
    onEvent: (StoreUiEvent) -> Unit,
    onConfirmTool: (StoreItem) -> Unit,
) {
    gridItems(entries, key = { it.id }) { entry ->
        StoreItemCard(
            item = entry,
            stats = uiState.stats[entry.id],
            onOpen = { onEvent(StoreUiEvent.ShowDetail(entry.id)) },
            installed = entry.id in uiState.installedPluginIds,
            onUninstall = { onEvent(StoreUiEvent.Uninstall(entry)) },
            serverState = uiState.serverStates[entry.id],
            installingServer = entry.id in uiState.installingServerIds,
            onInstallServer = { onEvent(StoreUiEvent.InstallServer(entry)) },
            installing = uiState.installingId == entry.id,
            progress = uiState.installProgress.takeIf { uiState.installingId == entry.id },
            installBusy = uiState.installingId != null,
            onInstall = { if (entry.needsConfirmation || entry.packChoices.isNotEmpty()) onConfirmTool(entry) else onEvent(StoreUiEvent.Install(entry)) },
        )
    }
}

private fun List<String>.toggle(key: String): List<String> = if (key in this) this - key else this + key

@Composable
private fun StoreItemCard(
    item: StoreItem,
    stats: StoreItemStats,
    onOpen: () -> Unit,
    installed: Boolean,
    onUninstall: () -> Unit,
    serverState: LspServerState?,
    installingServer: Boolean,
    onInstallServer: () -> Unit,
    installing: Boolean,
    progress: Float?,
    installBusy: Boolean,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CfCard(onClick = onOpen, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            val type = PluginType.ofStoreCategory(item.categoryId)
            CfIconTile(type.icon, tint = if (installed) CfColors.success else CfColors.brand)
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(
                    item.version.takeIf { it.isNotBlank() }?.let { stringRes(R.string.store_version, it) },
                    item.author.takeIf { it.isNotBlank() }?.let { stringRes(R.string.store_by_author, it) },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (installed) CfBadge(stringRes(R.string.store_filter_installed), CfColors.success)
        }
        StoreRatingLine(item, stats, Modifier.padding(top = CfSpace.S))
        if (item.summary.isNotBlank()) {
            Text(
                item.summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = SUMMARY_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = CfSpace.Xs),
            )
        }
        if (installing) {
            val bar = Modifier.fillMaxWidth().padding(top = CfSpace.S)
            if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = bar, color = CfColors.brand)
            else LinearProgressIndicator(modifier = bar, color = CfColors.brand)
        }
        // Das Plugin bindet den Server nur ein: Zustand des Programms getrennt ausweisen.
        if (serverState != null && installed) {
            val missing = serverState == LspServerState.MISSING
            CfBadge(
                stringRes(if (missing) R.string.store_server_missing else R.string.store_server_ready),
                if (missing) CfColors.error else CfColors.success,
                Modifier.padding(top = CfSpace.S),
            )
        }
        if (installingServer) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S), color = CfColors.brand)
        StoreItemActions(
            item = item,
            installed = installed,
            serverState = serverState,
            installing = installing,
            installingServer = installingServer,
            installBusy = installBusy,
            onInstall = onInstall,
            onInstallServer = onInstallServer,
            onUninstall = onUninstall,
            modifier = Modifier.padding(top = CfSpace.M),
        )
    }
}

// Knöpfe einer Store-Karte (Installieren/Entfernen/Seite). FlowRow statt Row: Passen die Knöpfe nicht in eine Zeile,
// rutschen sie in die nächste. In einer Row bekam der letzte Knopf keine Breite mehr, sein Text brach Zeichen für
// Zeichen um und blähte die Karte auf.
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoreItemActions(
    item: StoreItem,
    installed: Boolean,
    serverState: LspServerState?,
    installing: Boolean,
    installingServer: Boolean,
    installBusy: Boolean,
    onInstall: () -> Unit,
    onInstallServer: () -> Unit,
    onUninstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val serverBusy = installing || installingServer
    val serverInstall = if (installed) onInstallServer else onInstall
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (storeMainAction(item, installed, serverState)) {
            // Sprachserver: ein Knopf für Plugin + Server-Programm + Voraussetzungen, ein Knopf zum Entfernen.
            StoreMainAction.INSTALL_SERVER ->
                StoreButton(pluginInstallLabel(serverBusy, installed = false), serverInstall, enabled = !serverBusy && !installBusy)
            StoreMainAction.REMOVE_SERVER ->
                StoreButton(R.string.store_remove, onUninstall, enabled = !installingServer && !installBusy, outlined = true)
            StoreMainAction.PLUGIN -> {
                StoreButton(pluginInstallLabel(installing, installed), onInstall, enabled = !installBusy)
                if (installed) StoreButton(R.string.store_remove, onUninstall, enabled = !installBusy, outlined = true)
            }
            StoreMainAction.DOWNLOAD -> item.downloadUrl?.let { url ->
                StoreButton(R.string.store_download, { runCatching { uriHandler.openUri(url) } })
            }
        }
        item.homepageUrl?.let { url ->
            StoreButton(R.string.store_open_page, { runCatching { uriHandler.openUri(url) } }, outlined = true)
        }
    }
}

@Composable
private fun StoreButton(label: Int, onClick: () -> Unit, enabled: Boolean = true, outlined: Boolean = false) {
    if (outlined) CfSecondaryButton(stringRes(label), onClick, enabled = enabled) else CfPrimaryButton(stringRes(label), onClick, enabled = enabled)
}

internal enum class StoreMainAction { INSTALL_SERVER, REMOVE_SERVER, PLUGIN, DOWNLOAD }

internal fun storeMainAction(item: StoreItem, installed: Boolean, serverState: LspServerState?): StoreMainAction {
    val isServer = serverState != null
    val serverReady = installed && serverState != LspServerState.MISSING
    return when {
        isServer && item.isInstallablePlugin && !serverReady -> StoreMainAction.INSTALL_SERVER
        isServer && installed -> StoreMainAction.REMOVE_SERVER
        item.isInstallablePlugin -> StoreMainAction.PLUGIN
        else -> StoreMainAction.DOWNLOAD
    }
}

private fun pluginInstallLabel(installing: Boolean, installed: Boolean): Int = when {
    installing -> R.string.store_installing
    installed -> R.string.store_reinstall
    else -> R.string.store_install
}


// Anzahl installierter Plugins, die nicht in Ordnung sind (gleiches ViewModel wie die Ansicht „Installiert“).
@Composable
internal fun installedProblemCount(): Int {
    val vm: com.codeforge.feature.plugins.PluginsViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val state by vm.uiState.collectAsState()
    return remember(state) { state.problemIds.size }
}

/** Filterleiste: Alle, Installiert und die Kategorien des Katalogs. */
@Composable
private fun StoreFilterChips(
    categories: List<StoreCategory>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    problems: Int = 0,
) {
    val chips = listOf(
        StoreCategory(StoreUiState.FILTER_ALL, stringRes(R.string.store_filter_all)),
        StoreCategory(StoreUiState.FILTER_INSTALLED, stringRes(R.string.store_filter_installed)),
    ) + categories
    androidx.compose.foundation.lazy.LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        items(chips, key = { it.id }) { chip ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CfChip(label = chip.title, selected = chip.id == selected, onClick = { onSelect(chip.id) })
                // Roter Marker an „Installiert“: Plugins, die nicht in Ordnung sind
                if (chip.id == StoreUiState.FILTER_INSTALLED && problems > 0) com.codeforge.feature.plugins.ProblemMarker(problems)
            }
        }
    }
}


/** Suchfeld und Sortierung. */
@Composable
private fun StoreSearchBar(
    query: String,
    sort: StoreSort,
    onQuery: (String) -> Unit,
    onSort: (StoreSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.L, top = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CfSearchField(
            query = query,
            onQuery = onQuery,
            placeholder = stringRes(R.string.store_search_hint),
            leadingIcon = Icons.Filled.Search,
            modifier = Modifier.weight(1f),
        )
        Box {
            CfChip(label = "⇅ " + stringRes(sortLabel(sort)), selected = false, onClick = { menu = true }, modifier = Modifier.padding(start = CfSpace.S))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = CfColors.panel) {
                StoreSort.entries.forEach { s ->
                    DropdownMenuItem(text = { Text(stringRes(sortLabel(s))) }, onClick = { menu = false; onSort(s) })
                }
            }
        }
    }
}

internal fun sortLabel(sort: StoreSort): Int = when (sort) {
    StoreSort.RELEVANCE -> R.string.store_sort_relevance
    StoreSort.DOWNLOADS -> R.string.store_sort_downloads
    StoreSort.RATING -> R.string.store_sort_rating
    StoreSort.NAME -> R.string.store_sort_name
    StoreSort.UPDATED -> R.string.store_sort_updated
    StoreSort.NEWEST -> R.string.store_sort_newest
}

/** Zweite Ebene des Kategorienbaums: zurück zur Elternkategorie und die Unterkategorien des gewählten Knotens. */
@Composable
private fun StoreSubCategories(
    tree: List<StoreCategory>,
    items: List<StoreItem>,
    path: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kids = remember(tree, items, path) { StoreQuery.children(tree, items, path) }
    val parent = path.substringBeforeLast('/', "")
    // Blatt: Geschwister zeigen, damit man seitlich wechseln kann.
    val shown = if (kids.isEmpty() && parent.isNotEmpty()) StoreQuery.children(tree, items, parent) else kids
    if (shown.isEmpty() && parent.isEmpty()) return
    val title = tree.firstOrNull { it.id == path }?.title ?: path
    androidx.compose.foundation.lazy.LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (parent.isNotEmpty()) {
            item(key = "up") {
                CfChip(label = "‹ " + (tree.firstOrNull { it.id == parent }?.title ?: parent), selected = false, onClick = { onSelect(parent) })
            }
        } else if (kids.isNotEmpty()) {
            item(key = "self") { CfChip(label = title, selected = true, onClick = {}) }
        }
        items(shown, key = { it.first.id }) { (node, count) ->
            CfChip(label = "${node.title} ($count)", selected = node.id == path, onClick = { onSelect(node.id) })
        }
    }
}

// Häufigste Tags der aktuellen Auswahl als aufklappbarer Bereich; gewählte Tags bleiben zugeklappt sichtbar.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreTagChips(tags: List<Pair<String, Int>>, selected: Set<String>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    if (tags.isEmpty() && selected.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = selected.map { it to 0 } + if (open) tags.filter { it.first !in selected } else emptyList()
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        StoreTagHeader(count = tags.size, selectedCount = selected.size, open = open, onToggle = { open = !open })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.forEach { (tag, count) ->
                CfChip(label = if (count > 0) "#$tag $count" else "#$tag", selected = tag in selected, onClick = { onToggle(tag) })
            }
        }
    }
}

@Composable
private fun StoreTagHeader(count: Int, selectedCount: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringRes(R.string.store_tags_bereich, count).uppercase(), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        if (selectedCount > 0) {
            Text(
                "  ·  " + stringRes(R.string.store_tags_gewaehlt, selectedCount),
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
            )
        }
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = CfColors.textSecondary,
        )
    }
}

/** Sterne, Downloads und Sideload-Hinweis einer Karte. */
@Composable
private fun StoreRatingLine(item: StoreItem, stats: StoreItemStats, modifier: Modifier = Modifier) {
    val parts = listOfNotNull(
        if (stats.ratings > 0) "${stars(stats.rating)} ${String.format(Locale.ROOT, "%.1f", stats.rating)} (${stats.ratings})" else null,
        "⤓ ${stats.downloads}",
        stringRes(R.string.store_sideload_badge).takeIf { item.needsSideload },
        stringRes(R.string.store_code_badge).takeIf { item.isStoreCodePlugin },
        stringRes(R.string.store_sandbox_badge).takeIf { item.isSandboxPlugin },
    )
    Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary, modifier = modifier)
}

private fun stars(rating: Double): String {
    val full = Math.round(rating).toInt().coerceIn(0, 5)
    return "★".repeat(full) + "☆".repeat(5 - full)
}

/** Detailansicht: Angaben, Kategorien und Tags, Bewertungen, „Bewerten“. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StoreDetailSheet(
    item: StoreItem,
    stats: StoreItemStats,
    titles: Map<String, String>,
    ratingUrl: String,
    onDismiss: () -> Unit,
    onTag: (String) -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    val uri = LocalUriHandler.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
        containerColor = CfColors.panel,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(item.name, style = MaterialTheme.typography.titleLarge)
            Text(item.id, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            StoreRatingLine(item, stats)
            actions()
            if (item.summary.isNotBlank()) Text(item.summary, style = MaterialTheme.typography.bodyMedium)
            val facts = listOfNotNull(
                stringRes(R.string.store_version, item.version).takeIf { item.version.isNotBlank() },
                item.author.takeIf { it.isNotBlank() }?.let { stringRes(R.string.store_by_author, it) },
                item.size.takeIf { it > 0 }?.let { stringRes(R.string.store_detail_size, formatSize(it)) },
                item.updated.takeIf { it.isNotBlank() }?.let { stringRes(R.string.store_detail_updated, it) },
                stringRes(R.string.store_detail_permissions, item.permissions.joinToString().ifEmpty { "–" }),
            )
            Text(facts.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
            if (item.categories.isNotEmpty() || item.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.categories.forEach { c ->
                        val label = c.split('/').indices.joinToString(" › ") { i -> titles[c.split('/').take(i + 1).joinToString("/")] ?: c.split('/')[i] }
                        CfBadge(label, CfColors.blueprint)
                    }
                    item.tags.forEach { t -> CfChip(label = "#$t", selected = false, onClick = { onTag(t) }) }
                }
            }
            if (item.isSandboxPlugin) {
                Text(stringRes(R.string.store_sandbox_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            if (item.isCodePlugin) {
                val hint = if (item.isStoreCodePlugin) R.string.store_code_hint else R.string.store_sideload_hint
                Text(stringRes(hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            if (stats.ratings > 0) {
                Text(stringRes(R.string.store_ratings_title, stats.ratings), style = MaterialTheme.typography.titleSmall)
                (5 downTo 1).forEach { n ->
                    val count = stats.stars.getOrElse(n - 1) { 0 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$n★", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                        Box(Modifier.weight(1f).height(6.dp).background(CfColors.elevated, RoundedCornerShape(3.dp))) {
                            Box(Modifier.fillMaxWidth(count.toFloat() / stats.ratings).height(6.dp).background(CfColors.rating, RoundedCornerShape(3.dp)))
                        }
                        Text("$count", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp).width(24.dp))
                    }
                }
                stats.reviews.forEach { r ->
                    CfCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.M)) {
                        Column {
                            Text("${stars(r.stars.toDouble())}  ${r.user} · ${r.date}", style = MaterialTheme.typography.labelMedium)
                            if (r.text.isNotBlank()) Text(r.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                Text(stringRes(R.string.store_no_ratings), style = MaterialTheme.typography.bodySmall)
            }
            CfSecondaryButton(stringRes(R.string.store_rate), {
                val url = ratingUrl + "&title=" + java.net.URLEncoder.encode("Bewertung: ${item.id}", "UTF-8") + "&plugin=" + java.net.URLEncoder.encode(item.id, "UTF-8")
                runCatching { uri.openUri(url) }
            })
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
}

@Composable
internal fun StoreToolConfirmDialog(tool: StoreItem, onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.AlertDialog(
        modifier = modifier,
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = { Text(tool.name) },
        text = { Text(stringRes(if (tool.isStoreCodePlugin) R.string.store_code_confirm else R.string.store_tool_confirm)) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onConfirm) { Text(stringRes(R.string.store_install)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) } },
    )
}

private const val CARD_MIN_WIDTH = 300
private const val SUMMARY_LINES = 2
