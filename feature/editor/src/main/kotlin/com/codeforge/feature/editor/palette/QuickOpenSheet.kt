/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.palette

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.QuickOpenState
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfSpace

/**
 * „Datei schnell öffnen“: unscharfe Suche über alle Projektdateien (aus dem Index, ohne Ordner-Durchlauf).
 * Ohne Suchtext erscheinen die offenen Tabs; Enter öffnet den ersten Treffer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickOpenSheet(
    state: QuickOpenState,
    onQueryChange: (String) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CfColors.panel, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = CfSpace.L)) {
            Text(
                stringRes(R.string.quick_open_title),
                style = MaterialTheme.typography.titleMedium,
                color = CfColors.text,
                modifier = Modifier.padding(bottom = CfSpace.S),
            )
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium,
                leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringRes(R.string.quick_open_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { state.items.firstOrNull()?.let { onPick(it.path) } }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = CfSpace.Xs), color = CfColors.brand)
            if (!state.isLoading && state.items.isEmpty()) {
                Text(
                    stringRes(if (state.query.isBlank()) R.string.quick_open_no_tabs else R.string.quick_open_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(vertical = CfSpace.Xl),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(top = CfSpace.S, bottom = CfSpace.L)) {
                items(state.items, key = { it.path }) { item ->
                    CfListRow(
                        title = item.name,
                        subtitle = item.directory.ifEmpty { null },
                        leading = { CfIconTile(Icons.AutoMirrored.Filled.InsertDriveFile) },
                        onClick = { onPick(item.path) },
                    )
                }
            }
        }
    }
}
