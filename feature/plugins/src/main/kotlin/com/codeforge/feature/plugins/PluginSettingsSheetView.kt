/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 */
package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.matchesPattern
import androidx.compose.foundation.layout.Arrangement
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingType
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/** Einstellungsseite eines Plugins aus `contributes.settings`; jede Änderung wird sofort gespeichert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PluginSettingsSheetView(
    sheet: PluginSettingsSheet,
    onEvent: (PluginsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(onDismissRequest = { onEvent(PluginsUiEvent.SettingsDismissed) }, modifier = modifier) {
        PluginSettingsContent(sheet, onEvent, showTitle = true)
    }
}

/** Inhalt der Einstellungen (Blatt in „Installiert“ bzw. eigene Seite unter Einstellungen → Plugin-Einstellungen). */
@Composable
internal fun PluginSettingsContent(
    sheet: PluginSettingsSheet,
    onEvent: (PluginsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (showTitle) Text(sheet.title, style = MaterialTheme.typography.titleLarge)
        sheet.readme?.let { readme ->
            Text(readme, style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
        }
        sheet.items.forEach { item ->
            PluginSettingItemView(item, sheet.values[item.key] ?: item.default) { value ->
                onEvent(PluginsUiEvent.SettingChanged(item.key, value))
            }
        }
        Text(
            stringRes(R.string.plugins_settings_hint),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary
        )
    }
}

/**
 * Eine Einstellung aus `contributes.settings` (Schalter, Auswahl, Text mit Formatprüfung, Zahl/Schieberegler); auch für
 * die Suite-Einstellungen. [onChange] mit `null` setzt auf die Vorgabe zurück.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginSettingItemView(item: PluginSettingItem, value: String, onChange: (String?) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
            }
            if (item.type == PluginSettingType.BOOLEAN) {
                Switch(checked = value.toBooleanStrictOrNull() == true, onCheckedChange = { onChange(it.toString()) })
            }
        }
        when (item.type) {
            PluginSettingType.NUMBER -> if (item.isSlider) SliderSetting(item, value, onChange) else TextSetting(item, value, onChange)
            PluginSettingType.TEXT -> TextSetting(item, value, onChange)
            PluginSettingType.CHOICE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item.options.forEach { option ->
                    CfChip(label = option.label, selected = option.value == value, onClick = { onChange(option.value) })
                }
            }
            PluginSettingType.BOOLEAN -> Unit
        }
        if (value != item.default) {
            TextButton(onClick = { onChange(null) }) { Text(stringRes(R.string.plugins_settings_reset)) }
        }
    }
}

@Composable
private fun SliderSetting(item: PluginSettingItem, value: String, onChange: (String?) -> Unit) {
    val min = item.min ?: return
    val max = item.max ?: return
    val step = item.step ?: return
    // Lokaler Wert beim Ziehen; gespeichert wird beim Loslassen (sonst ein Schreibvorgang je Pixel).
    var draft by remember(item.key, value) { mutableIntStateOf(value.toIntOrNull() ?: min) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Slider(
            value = draft.toFloat(),
            onValueChange = { draft = snapToStep(it, min, max, step) },
            onValueChangeFinished = { onChange(draft.toString()) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = ((max - min) / step - 1).coerceAtLeast(0),
            modifier = Modifier.weight(1f)
        )
        Text(draft.toString(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Rundet [raw] auf das nächste Vielfache von [step] ab [min] und bleibt im Bereich. */
internal fun snapToStep(raw: Float, min: Int, max: Int, step: Int): Int =
    (min + Math.round((raw - min) / step) * step).coerceIn(min, max)

@Composable
private fun TextSetting(item: PluginSettingItem, value: String, onChange: (String?) -> Unit) {
    // Lokaler Entwurf: Zahlen und Text mit `pattern` erst übernehmen, wenn sie gültig sind; sonst bei jeder Eingabe.
    var draft by remember(item.key, value) { mutableStateOf(value) }
    val isNumber = item.type == PluginSettingType.NUMBER
    val invalid = !isNumber && !item.matchesPattern(draft)
    OutlinedTextField(
        value = draft,
        onValueChange = { text ->
            draft = text
            val ok = if (isNumber) text.trim().toIntOrNull() != null else item.matchesPattern(text)
            if (ok) onChange(text)
        },
        singleLine = true,
        isError = invalid,
        supportingText = when {
            invalid -> {
                { Text(stringRes(R.string.plugins_settings_invalid_format)) }
            }
            isNumber && (item.min != null || item.max != null) -> {
                { Text(stringRes(R.string.plugins_settings_range, item.min?.toString() ?: "…", item.max?.toString() ?: "…")) }
            }
            else -> null
        },
        keyboardOptions = if (isNumber) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
    )
}
