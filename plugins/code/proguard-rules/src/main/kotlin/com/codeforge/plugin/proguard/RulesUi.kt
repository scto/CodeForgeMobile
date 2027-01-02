/**
 * Plugin: ProGuard/R8-Regeln – Seitenleiste (Regeln nach Gruppen, Umschalten, Hinweise) und Vorlagen-Bildschirm.
 */
package com.codeforge.plugin.proguard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Seitenleiste „R8-Regeln“. */
class RulesSidebar(private val state: RulesState) : PluginSidebarView {
    override val id = "rules"
    override val title = "R8-Regeln"
    override val icon: ImageVector = Icons.Filled.Shield

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        LaunchedEffect(scope.projectRoot) { state.reload(scope.projectRoot) }
        RulesView(state, modifier, onTemplates = { scope.openScreen(TemplatesScreen.ID) })
    }
}

/** Vollbild: Regeln und Vorlagen. */
class TemplatesScreen(private val state: RulesState) : PluginScreen {
    override val id = ID
    override val title = "R8-Regeln: Vorlagen"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) = TemplatesView(state, modifier)

    companion object {
        const val ID = "templates"
    }
}

@Composable
private fun RulesView(state: RulesState, modifier: Modifier, onTemplates: () -> Unit) {
    val ui by state.ui.collectAsState()
    val file = ui.file
    val findings = remember(file) { file?.let { ProguardRules.check(it.rules) }.orEmpty() }
    Column(modifier.fillMaxSize()) {
        CfPanelHeader(title = "R8-Regeln") {
            CfIconButton(Icons.Filled.LibraryAdd, "Vorlagen", onTemplates)
            CfIconButton(
                if (ui.showDisabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                if (ui.showDisabled) "Ausgeschaltete ausblenden" else "Ausgeschaltete zeigen",
                { state.toggleShowDisabled() },
            )
            CfIconButton(Icons.Filled.Refresh, "Neu laden", { state.reload(ui.root) })
        }
        if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (ui.files.isEmpty()) {
            if (!ui.loading) {
                CfEmptyState(
                    title = "Keine Regeldateien",
                    message = "Gesucht werden proguard-rules.pro, consumer-rules.pro und weitere *.pro im Projekt. Über „Vorlagen“ lässt sich eine anlegen.",
                    icon = Icons.Filled.Shield,
                    action = { CfPrimaryButton("Vorlagen", onTemplates) },
                )
            }
            return@Column
        }
        FileChips(ui, state)
        if (file == null) return@Column
        CategoryChips(file, ui.category, state)
        val rows = remember(file, ui.category, ui.showDisabled) {
            file.rules.withIndex().filter { (_, r) ->
                (ui.category == null || r.category == ui.category) && (ui.showDisabled || r.enabled)
            }
        }
        Summary(file, findings.values.sumOf { l -> l.count { it.level == FindingLevel.WARNING } })
        LazyColumn(Modifier.fillMaxSize()) {
            rows.groupBy { it.value.category }.toSortedMap().forEach { (category, list) ->
                item(key = "h-${category.name}") { CfSectionHeader(category.title, count = list.size) }
                items(list, key = { "${file.path}:${it.value.startLine}" }) { (index, rule) ->
                    RuleRow(rule, findings[index].orEmpty(), onOpen = { state.open(file, rule) }, onToggle = { state.toggle(file, rule) })
                }
            }
        }
    }
}

@Composable
private fun FileChips(ui: RulesUi, state: RulesState) {
    if (ui.files.size < 2) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        ui.files.forEach { f -> CfChip(f.relativePath, f.path == ui.file?.path, { state.select(f.path) }) }
    }
}

@Composable
private fun CategoryChips(file: RuleFile, selected: RuleCategory?, state: RulesState) {
    val counts = remember(file) { file.rules.groupingBy { it.category }.eachCount() }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        CfChip("Alle ${file.rules.size}", selected == null, { state.filter(null) })
        RuleCategory.entries.filter { (counts[it] ?: 0) > 0 }.forEach { c ->
            CfChip("${c.title} ${counts[c]}", selected == c, { state.filter(c) })
        }
    }
}

// Kurzfassung: wie viel behalten, wie viele Hinweise – was R8 insgesamt noch tun darf.
@Composable
private fun Summary(file: RuleFile, warnings: Int) {
    val active = file.rules.filter { it.enabled }
    val off = active.map { it.directive.lowercase() }
    val shrink = "-dontshrink" !in off
    val obfuscate = "-dontobfuscate" !in off
    val optimize = "-dontoptimize" !in off
    Row(
        Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepBadge("Verkleinern", shrink)
        StepBadge("Umbenennen", obfuscate)
        StepBadge("Optimieren", optimize)
        if (warnings > 0) CfBadge("$warnings Hinweis(e)", CfColors.rating)
    }
}

@Composable
private fun StepBadge(label: String, on: Boolean) = CfBadge(if (on) "$label ✓" else "$label ✕", if (on) CfColors.success else CfColors.error)

@Composable
private fun RuleRow(rule: ProguardRule, findings: List<RuleFinding>, onOpen: () -> Unit, onToggle: () -> Unit) {
    val warn = findings.any { it.level == FindingLevel.WARNING }
    val alpha = if (rule.enabled) 1f else DISABLED_ALPHA
    Column {
        CfListRow(
            title = "${rule.title} ${rule.spec}".trim(),
            subtitle = ProguardRules.describe(rule),
            leading = {
                Icon(iconOf(rule.category), contentDescription = rule.category.title, tint = colorOf(rule.category).copy(alpha = alpha))
            },
            problem = warn,
            onClick = onOpen,
            trailing = { Switch(checked = rule.enabled, onCheckedChange = { onToggle() }) },
        )
        if (rule.body.isNotEmpty()) {
            Text(
                rule.body.joinToString("\n"),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = CfColors.textSecondary.copy(alpha = alpha),
                modifier = Modifier.padding(start = 64.dp, end = CfSpace.L, bottom = CfSpace.Xs).horizontalScroll(rememberScrollState()),
            )
        }
        findings.forEach { f ->
            Row(Modifier.padding(start = 64.dp, end = CfSpace.L, bottom = CfSpace.Xs), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = if (f.level == FindingLevel.WARNING) CfColors.rating else CfColors.textSecondary,
                    modifier = Modifier.padding(end = CfSpace.Xs),
                )
                Text(f.message, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.45f

private fun iconOf(c: RuleCategory): ImageVector = when (c) {
    RuleCategory.KEEP -> Icons.Filled.Lock
    RuleCategory.MEMBERS -> Icons.Filled.Tune
    RuleCategory.NAMES -> Icons.Filled.Label
    RuleCategory.CONDITIONAL -> Icons.Filled.Rule
    RuleCategory.WARNINGS -> Icons.Filled.Block
    RuleCategory.ASSUME -> Icons.Filled.Bolt
    RuleCategory.ATTRIBUTES -> Icons.Filled.Label
    RuleCategory.OPTIONS -> Icons.Filled.Settings
}

@Composable
private fun colorOf(c: RuleCategory): Color = when (c) {
    RuleCategory.KEEP, RuleCategory.MEMBERS -> CfColors.brand
    RuleCategory.NAMES, RuleCategory.ATTRIBUTES -> CfColors.blueprint
    RuleCategory.CONDITIONAL -> CfColors.success
    RuleCategory.WARNINGS -> CfColors.rating
    RuleCategory.ASSUME -> CfColors.error
    RuleCategory.OPTIONS -> CfColors.textSecondary
}

// Vorlagen auswählen und in eine Regeldatei einfügen; schon vorhandene sind markiert und gesperrt.
@Composable
private fun TemplatesView(state: RulesState, modifier: Modifier) {
    val ui by state.ui.collectAsState()
    LaunchedEffect(Unit) { if (ui.files.isEmpty()) state.reload() }
    val defaultTarget = ui.file?.path ?: ui.root?.let { "$it/app/proguard-rules.pro" }
    var target by rememberSaveable(defaultTarget) { mutableStateOf(defaultTarget) }
    var picked by rememberSaveable { mutableStateOf(setOf<String>()) }
    val present by produceState(emptySet<String>(), target, ui.files) { value = target?.let { state.presentIn(it) }.orEmpty() }
    LaunchedEffect(ui.message) { if (ui.message != null) picked = emptySet() }
    Column(modifier.fillMaxSize()) {
        ui.message?.let { msg ->
            Text(msg, style = MaterialTheme.typography.labelMedium, color = CfColors.success, modifier = Modifier.padding(CfSpace.L))
        }
        if (ui.files.isNotEmpty()) {
            CfSectionHeader("Ziel-Datei")
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L),
                horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            ) {
                ui.files.forEach { f -> CfChip(f.relativePath, f.path == target, { target = f.path }) }
            }
        } else if (target != null) {
            Text("Neue Datei: app/proguard-rules.pro", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(CfSpace.L))
        }
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            items(RuleTemplates.ALL, key = { it.id }) { t ->
                val done = t.id in present
                CfCard(onClick = if (done) null else { { picked = if (t.id in picked) picked - t.id else picked + t.id } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = done || t.id in picked, onCheckedChange = null, enabled = !done)
                        Column(Modifier.weight(1f).padding(start = CfSpace.S)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text(t.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                        }
                        if (done) CfBadge("vorhanden", CfColors.success)
                    }
                    Text(
                        t.lines.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = CfColors.textSecondary,
                        modifier = Modifier.padding(top = CfSpace.S).horizontalScroll(rememberScrollState()),
                    )
                }
            }
        }
        CfPrimaryButton(
            text = if (picked.isEmpty()) "Vorlagen auswählen" else "${picked.size} einfügen",
            onClick = {
                val path = target ?: return@CfPrimaryButton
                state.addTemplates(path, RuleTemplates.ALL.filter { it.id in picked })
            },
            enabled = picked.isNotEmpty() && target != null,
            modifier = Modifier.fillMaxWidth().padding(CfSpace.L),
        )
    }
}
