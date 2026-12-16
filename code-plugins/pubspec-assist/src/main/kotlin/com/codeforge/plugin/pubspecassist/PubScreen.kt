/**
 * Plugin: Pubspec Assist – Suche, Trefferliste mit Version/Likes/Punkten, Eintragen.
 */
package com.codeforge.plugin.pubspecassist

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

class PubScreen(private val state: PubState) : PluginScreen {
    override val id = ID
    override val title = "Pubspec Assist"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        var pubGet by remember { mutableStateOf(true) }
        Column(modifier.fillMaxSize()) {
            CfSearchField(ui.query, state::search, "Paket auf pub.dev suchen", Icons.Filled.Search, Modifier.padding(CfSpace.L))
            CfSwitchRow(title = "Als dev_dependency", checked = ui.dev, onCheckedChange = state::setDev)
            CfSwitchRow(title = "Danach pub get ausführen", checked = pubGet, onCheckedChange = { pubGet = it })
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L)) }
            LazyColumn {
                items(ui.results, key = { it.name }) { p ->
                    CfListRow(
                        title = "${p.name} ${p.version}",
                        subtitle = "♥ ${p.likes} · ${p.points} Punkte · ${p.downloads} Downloads/30 T.\n${p.description}",
                    ) {
                        CfPrimaryButton("+", onClick = { state.add(p, pubGet) }, enabled = p.version.isNotEmpty())
                    }
                }
            }
        }
    }

    companion object {
        const val ID = "pub"
    }
}
