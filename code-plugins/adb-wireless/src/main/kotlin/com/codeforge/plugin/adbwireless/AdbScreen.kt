/**
 * Plugin: ADB über WLAN – Bildschirm und Seitenleiste (Compose, UI3-Bausteine). Arbeit läuft in [AdbState].
 */
package com.codeforge.plugin.adbwireless

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

/** Seitenleiste „ADB“: Geräte und Schnellaktionen, „Öffnen“ führt zum Bildschirm. */
class AdbSidebar(private val state: AdbState, private val ide: IdeApi) : PluginSidebarView {
    override val id = "adb"
    override val title = "ADB"
    override val icon: ImageVector = Icons.Filled.PhonelinkSetup

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(scope.projectRoot) { state.refresh() }
        Column(modifier) {
            CfPanelHeader(title = "ADB über WLAN") {
                CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.refresh() })
            }
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Devices(ui, state, ide)
            Row(Modifier.padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Koppeln …", onClick = { scope.openScreen(AdbScreen.ID) })
                CfSecondaryButton("Installieren", onClick = { state.installLatest() }, enabled = ui.selectedSerial != null)
            }
            ui.error?.let { ErrorText(it) }
        }
    }
}

/** Vollbild: Anleitung, Kopplung, Verbindung, Geräte, APKs, Protokoll. */
class AdbScreen(private val state: AdbState, private val ide: IdeApi) : PluginScreen {
    override val id = ID
    override val title = "ADB über WLAN"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(Unit) { state.refresh() }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.error?.let { ErrorText(it) }
            Guide()
            PairGroup(ui, state)
            CfGroup(title = "Geräte") { Devices(ui, state, ide) }
            ApkGroup(ui, state)
            LogcatGroup(ui, state, ide)
            LogGroup(ui)
        }
    }

    companion object {
        const val ID = "adb"
    }
}

@Composable
private fun Guide() {
    CfCard(Modifier.padding(CfSpace.L)) {
        Text("So geht's", style = MaterialTheme.typography.titleSmall)
        Text(
            "1. Entwickleroptionen → „Kabelloses Debugging“ einschalten.\n" +
                "2. „Gerät über einen Kopplungscode koppeln“ antippen und Port und Code unten eintragen " +
                "(für dieses Handy die App im geteilten Bildschirm daneben öffnen).\n" +
                "3. Nach dem Koppeln den Port unter „IP-Adresse und Port“ bei „Verbinden“ eintragen.\n" +
                "Gefundene Ports (mDNS) erscheinen als Chips und füllen die Felder.",
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
        )
    }
}

@Composable
private fun PairGroup(ui: AdbUiState, state: AdbState) {
    var pairPort by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var connectPort by rememberSaveable { mutableStateOf("") }
    CfGroup(title = "Koppeln und verbinden (${state.host})") {
        if (ui.services.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(CfSpace.M),
                horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            ) {
                ui.services.forEach { s ->
                    CfChip(
                        label = (if (s.pairing) "Kopplung :" else "Verbinden :") + s.port,
                        selected = (s.pairing && pairPort == s.port.toString()) || (s.connect && connectPort == s.port.toString()),
                        onClick = { if (s.pairing) pairPort = s.port.toString() else connectPort = s.port.toString() },
                    )
                }
            }
        }
        CfField(label = "Kopplungs-Port") { NumberField(pairPort, { pairPort = it }) }
        CfField(label = "Kopplungscode (6 Ziffern)") { NumberField(code, { code = it }) }
        Row(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S)) {
            CfPrimaryButton("Koppeln", onClick = { state.pair(pairPort, code) }, enabled = !ui.busy)
        }
        CfField(label = "Verbindungs-Port") { NumberField(connectPort, { connectPort = it }) }
        Row(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            CfPrimaryButton("Verbinden", onClick = { state.connect(connectPort) }, enabled = !ui.busy)
            CfSecondaryButton("Alle trennen", onClick = { state.disconnectAll() }, enabled = !ui.busy)
        }
    }
}

@Composable
private fun NumberField(value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValue(v.filter(Char::isDigit).take(MAX_DIGITS)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Devices(ui: AdbUiState, state: AdbState, ide: IdeApi) {
    if (ui.devices.isEmpty()) {
        Text("Kein Gerät verbunden", style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary,
            modifier = Modifier.padding(CfSpace.L))
    }
    ui.devices.forEach { d ->
        CfListRow(
            title = d.model ?: d.serial,
            subtitle = "${d.serial} · ${stateLabel(d.state)}",
            problem = !d.online,
            onClick = { state.select(d.serial) },
        ) {
            if (d.serial == ui.selectedSerial) Text("✓", color = CfColors.brand)
            if (d.online) CfSecondaryButton("Logcat", onClick = {
                ide.navigation.navigate(IdeNavTarget.Terminal("adb -s '${d.serial}' logcat -v color"))
            })
        }
    }
}

@Composable
private fun ApkGroup(ui: AdbUiState, state: AdbState) {
    CfGroup(title = "APKs im Projekt") {
        if (ui.apks.isEmpty()) {
            Text("Keine APK unter build/outputs/apk – zuerst bauen.", style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.L))
        }
        ui.apks.forEach { apk ->
            CfListRow(title = apk.label.substringAfterLast('/'), subtitle = apk.label) {
                CfPrimaryButton("Installieren", onClick = { state.install(apk) }, enabled = ui.selectedSerial != null && !ui.busy)
            }
        }
    }
}

@Composable
private fun LogGroup(ui: AdbUiState) {
    if (ui.log.isEmpty()) return
    CfGroup(title = "Protokoll") {
        Text(
            ui.log.takeLast(LOG_LINES).joinToString("\n"),
            fontFamily = FontFamily.Monospace,
            fontSize = LOG_SP.sp,
            modifier = Modifier.padding(CfSpace.M),
        )
    }
}

@Composable
private fun ErrorText(text: String) {
    Row(Modifier.fillMaxWidth().padding(CfSpace.M), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = CfColors.error, style = MaterialTheme.typography.bodySmall)
    }
}

private fun stateLabel(state: String) = when (state) {
    "device" -> "verbunden"
    "offline" -> "offline"
    "unauthorized" -> "nicht freigegeben – am Gerät bestätigen"
    else -> state
}

private const val MAX_DIGITS = 6
private const val LOG_LINES = 60
private const val LOG_SP = 11

@Composable
private fun LogcatGroup(ui: AdbUiState, state: AdbState, ide: IdeApi) {
    var draft by remember { mutableStateOf(LogcatFilter(name = "")) }
    val problems = Logcat.problems(draft)
    CfGroup(title = "Logcat-Filter") {
        ui.filters.forEach { f ->
            CfListRow(
                title = f.name,
                subtitle = listOfNotNull(f.packageName.ifBlank { null }, f.tag.ifBlank { null }?.let { "Tag $it" }, "ab ${f.level}", f.grep.ifBlank { null })
                    .joinToString(" · "),
                onClick = { draft = f },
            ) {
                val serial = ui.selectedSerial
                CfSecondaryButton("Start", onClick = {
                    if (serial != null) ide.navigation.navigate(IdeNavTarget.Terminal(Logcat.command(serial, f)))
                }, enabled = serial != null)
            }
        }
        Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            FilterField("Name", draft.name) { draft = draft.copy(name = it) }
            FilterField("App (Paketname, optional)", draft.packageName) { draft = draft.copy(packageName = it) }
            FilterField("Tag (optional)", draft.tag) { draft = draft.copy(tag = it) }
            FilterField("Suchtext / RegEx (optional)", draft.grep) { draft = draft.copy(grep = it) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Logcat.LEVELS.forEach { (c, label) -> CfChip(label, selected = draft.level == c, onClick = { draft = draft.copy(level = c) }) }
            }
            problems.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = CfColors.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Speichern", onClick = { state.saveFilter(draft) }, enabled = problems.isEmpty())
                if (ui.filters.any { it.name == draft.name }) CfSecondaryButton("Löschen", onClick = { state.removeFilter(draft); draft = LogcatFilter("") })
            }
        }
    }
}

@Composable
private fun FilterField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    )
}
