// Modul: :feature:settings
package com.codeforge.feature.settings.store

import androidx.compose.foundation.clickable
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/**
 * Fragt vor der Installation eines Bundles die Auswahlgruppen ab (z. B. welcher Java- und Kotlin-Sprachserver,
 * XML-Server ja/nein). Vorauswahl ist jeweils `default`. [onConfirm] erhält die gewählten Plugin-IDs.
 */
@Composable
fun StorePackChoiceDialog(
    item: StoreItem,
    catalog: List<StoreItem>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var picks by rememberSaveable(item.id) {
        mutableStateOf(item.packChoices.map { it.default.orEmpty() })
    }
    val names = catalog.associate { it.id to it.name }
    AlertDialog(
        containerColor = com.codeforge.ui3.CfColors.panel,
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringRes(R.string.store_bundle_auswahl), style = MaterialTheme.typography.bodyMedium)
                item.packChoices.forEachIndexed { index, choice ->
                    PackChoiceGroup(
                        choice = choice,
                        names = names,
                        picked = picks[index],
                        onPick = { id -> picks = picks.toMutableList().also { it[index] = id } },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picks.filter { it.isNotEmpty() }) }) { Text(stringRes(R.string.store_install)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) } },
    )
}

@Composable
private fun PackChoiceGroup(
    choice: StorePackChoice,
    names: Map<String, String>,
    picked: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (choice.optional && choice.options.size == 1) {
            val id = choice.options.single()
            ChoiceRow(text = choice.label, onClick = { onPick(if (picked == id) "" else id) }) {
                Checkbox(checked = picked == id, onCheckedChange = null)
            }
        } else {
            PackChoiceRadios(choice, names, picked, onPick)
        }
    }
}

@Composable
private fun PackChoiceRadios(choice: StorePackChoice, names: Map<String, String>, picked: String, onPick: (String) -> Unit) {
    Text(choice.label, style = MaterialTheme.typography.titleSmall, color = CfColors.brand)
    val options = if (choice.optional) choice.options + "" else choice.options
    options.forEach { id ->
        val label = if (id.isEmpty()) stringRes(R.string.store_bundle_keiner) else names[id] ?: id
        ChoiceRow(text = label, onClick = { onPick(id) }) {
            RadioButton(selected = picked == id, onClick = null)
        }
    }
}

@Composable
private fun ChoiceRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, control: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        control()
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
}
