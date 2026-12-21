/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/**
 * Beherbergt Editor- und Preview-Tab nebeneinander (Skill-Abschnitt 4: "zusätzliches
 * Tab namens Preview"). Komposition auf :app-Ebene, da :feature:editor und
 * :feature:composepreview laut Dependency-Regel nicht direkt voneinander abhängen dürfen.
 */
@Composable
fun EditorWithPreviewHost(
    modifier: Modifier = Modifier,
    hasComposables: Boolean,
    editorContent: @Composable () -> Unit,
    previewContent: @Composable () -> Unit,
    showPreviewRequests: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow()
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Randsymbol neben @Preview im Editor: zum Vorschau-Tab wechseln.
    LaunchedEffect(showPreviewRequests) {
        showPreviewRequests.collect { selectedTab = 1 }
    }

    LaunchedEffect(hasComposables) {
        if (!hasComposables) selectedTab = 0
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (hasComposables) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringRes(R.string.common_editor)) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringRes(R.string.common_preview)) })
            }
        }

        when {
            selectedTab == 1 && hasComposables -> previewContent()
            else -> editorContent()
        }
    }
}
