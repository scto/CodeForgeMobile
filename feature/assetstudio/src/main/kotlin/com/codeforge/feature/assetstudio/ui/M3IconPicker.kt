package com.codeforge.feature.assetstudio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.assetstudio.IconCatalogIntent
import com.codeforge.feature.assetstudio.IconCatalogUiState
import com.codeforge.feature.assetstudio.IconCatalogViewModel
import com.codeforge.feature.assetstudio.logic.IconNames
import com.codeforge.feature.assetstudio.logic.IconRepo
import com.codeforge.feature.assetstudio.logic.IconRepos
import com.codeforge.feature.assetstudio.logic.M3IconCatalog
import com.codeforge.feature.assetstudio.logic.RepoIcon
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Symbolkatalog: eingebaute Material-Icons (Filled) und vom Nutzer hinzugefügte Icon-Sammlungen aus GitHub
 * (SVG/Vector-XML). Tippen wählt das Icon.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3IconPicker(
    onPick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPickRepo: (IconRepo, RepoIcon) -> Unit = { _, _ -> },
    viewModel: IconCatalogViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val repo = state.selected

    if (state.showAdd) AddRepoDialog(viewModel.presets(), viewModel::onIntent)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                expandedHeight = CfSize.Bar,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CfColors.panel),
                title = { Text(repo?.label ?: stringRes(R.string.assetstudio_m3_icons), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringRes(R.string.common_zurueck))
                    }
                },
                actions = {
                    if (repo != null) {
                        IconButton(onClick = { viewModel.onIntent(IconCatalogIntent.Refresh) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = stringRes(R.string.assetstudio_repo_refresh))
                        }
                        IconButton(onClick = { viewModel.onIntent(IconCatalogIntent.Remove(repo)) }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringRes(R.string.assetstudio_repo_remove))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SourceChips(state, viewModel::onIntent)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringRes(R.string.assetstudio_search_icons)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (repo == null) {
                MaterialGrid(query, onPick)
            } else {
                RepoGrid(state, repo, query, viewModel, onPickRepo)
            }
        }
    }
}

@Composable
private fun SourceChips(state: IconCatalogUiState, onIntent: (IconCatalogIntent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CfChip(label = stringRes(R.string.assetstudio_repo_material), selected = state.selected == null, onClick = { onIntent(IconCatalogIntent.Select(null)) })
        state.sources.forEach { r ->
            CfChip(label = r.label, selected = state.selected?.id == r.id, onClick = { onIntent(IconCatalogIntent.Select(r)) })
        }
        CfChip(label = "+ " + stringRes(R.string.assetstudio_repo_add), selected = false, onClick = { onIntent(IconCatalogIntent.ShowAdd(true)) })
    }
}

@Composable
private fun MaterialGrid(query: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val catalog by produceState(initialValue = emptyList<String>()) {
        value = withContext(Dispatchers.IO) { M3IconCatalog.names(context) }
    }
    val hits = remember(catalog, query) { IconNames.search(catalog, query) }
    IconGrid {
        items(hits, key = { it }) { cls ->
            // Vektor erst beim Sichtbarwerden laden (Reflection, gecacht) – bei ~2000 Icons nie alle auf einmal.
            val vector by produceState<ImageVector?>(initialValue = null, cls) {
                value = withContext(Dispatchers.Default) { M3IconCatalog.load(cls) }
            }
            IconCell(IconNames.displayName(cls), vector, onClick = { onPick(cls) })
        }
    }
}

@Composable
private fun RepoGrid(
    state: IconCatalogUiState,
    repo: IconRepo,
    query: String,
    viewModel: IconCatalogViewModel,
    onPickRepo: (IconRepo, RepoIcon) -> Unit,
) {
    val hits = remember(state.icons, query) { IconRepos.search(state.icons, query) }
    when {
        state.error != null -> {
            CfEmptyState(stringRes(R.string.assetstudio_repo_error), message = state.error, icon = Icons.Filled.SearchOff)
        }
        !state.loading && hits.isEmpty() -> {
            CfEmptyState(stringRes(R.string.assetstudio_repo_empty), icon = Icons.Filled.SearchOff)
        }
        else -> {
            if (repo.license.isNotEmpty()) {
                Text(
                    stringRes(R.string.assetstudio_repo_license, repo.license, hits.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            IconGrid {
                items(hits, key = { it.path }) { icon ->
                    val vector by produceState<ImageVector?>(initialValue = null, repo.id, icon.path) {
                        value = viewModel.preview(repo, icon)
                    }
                    IconCell(icon.name, vector, onClick = { onPickRepo(repo, icon) })
                }
            }
        }
    }
}

@Composable
private fun IconGrid(content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 96.dp),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

@Composable
private fun IconCell(name: String, vector: ImageVector?, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            vector?.let { Icon(it, contentDescription = null, modifier = Modifier.size(28.dp), tint = CfColors.text) }
        }
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddRepoDialog(presets: List<IconRepo>, onIntent: (IconCatalogIntent) -> Unit) {
    var input by remember { mutableStateOf("") }
    val parsed = remember(input) { IconRepos.parse(input) }
    CfDialog(
        title = stringRes(R.string.assetstudio_repo_add_title),
        confirmLabel = stringRes(R.string.assetstudio_repo_add),
        onConfirm = { parsed?.let { onIntent(IconCatalogIntent.Add(it)) } },
        onDismiss = { onIntent(IconCatalogIntent.ShowAdd(false)) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (presets.isNotEmpty()) {
                Text(stringRes(R.string.assetstudio_repo_presets), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p -> CfChip(label = p.label, selected = false, onClick = { onIntent(IconCatalogIntent.Add(p)) }) }
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(stringRes(R.string.assetstudio_repo_input)) },
                placeholder = { Text("owner/repo/icons") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                singleLine = true,
                isError = input.isNotBlank() && parsed == null,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringRes(R.string.assetstudio_repo_input_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}
