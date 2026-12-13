// Modul: :feature:themebuilder
package com.codeforge.feature.themebuilder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.theme_kit.CodegenOptions
import com.codeforge.libs.theme_kit.ColorHex
import com.codeforge.libs.theme_kit.CustomColorSpec
import com.codeforge.libs.theme_kit.GradientSpec
import com.codeforge.libs.theme_kit.GradientType
import com.codeforge.libs.theme_kit.ThemeDesign
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow
import kotlin.math.roundToInt

private const val MAX_ANGLE = 360f

/** Reiter „Verläufe“: benannte Verläufe aus Rollen, eigenen Farben oder Hex. */
@Composable
internal fun GradientsEditor(state: ThemeBuilderUiState, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val spec = state.spec
    fun edit(list: List<GradientSpec>) = onEvent(ThemeBuilderUiEvent.DesignEdited(spec.copy(gradients = list)))
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        spec.gradients.forEachIndexed { i, g ->
            GradientCard(
                state = state,
                gradient = g,
                onChange = { n -> edit(spec.gradients.toMutableList().also { it[i] = n }) },
                onRemove = { edit(spec.gradients.filterIndexed { j, _ -> j != i }) },
            )
        }
        CfPrimaryButton(
            text = stringRes(R.string.themebuilder_gradient_add),
            onClick = { edit(spec.gradients + GradientSpec(uniqueName("gradient", spec.gradients.map { it.name }), listOf("primary", "secondary"))) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradientCard(state: ThemeBuilderUiState, gradient: GradientSpec, onChange: (GradientSpec) -> Unit, onRemove: () -> Unit) {
    CfCard {
        GradientSwatch(previewBrush(gradient, state.shown, state.spec))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = CfSpace.S)) {
            NameField(gradient.name, Modifier.weight(1f)) { onChange(gradient.copy(name = it)) }
            CfIconButton(Icons.Filled.Delete, stringRes(R.string.themebuilder_remove), onClick = onRemove)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = CfSpace.S)) {
            GradientType.entries.forEach { t -> CfChip(label = t.name.lowercase(), selected = t == gradient.type, onClick = { onChange(gradient.copy(type = t)) }) }
        }
        if (gradient.type == GradientType.LINEAR) {
            DesignLabel(stringRes(R.string.themebuilder_gradient_angle, gradient.angle))
            Slider(value = gradient.angle.toFloat(), onValueChange = { onChange(gradient.copy(angle = it.roundToInt())) }, valueRange = 0f..MAX_ANGLE)
        }
        DesignLabel(stringRes(R.string.themebuilder_gradient_colors))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            gradient.colors.forEachIndexed { i, ref ->
                ColorRefChip(ref, state) { onChange(gradient.copy(colors = gradient.colors.filterIndexed { j, _ -> j != i })) }
            }
            AddColorButton(ThemeDesign.gradientChoices(state.spec)) { onChange(gradient.copy(colors = gradient.colors + it)) }
        }
    }
}

@Composable
private fun ColorRefChip(ref: String, state: ThemeBuilderUiState, onRemove: () -> Unit) {
    val color = ThemeDesign.resolve(ref, state.shown, state.spec)?.let(::Color) ?: Color.Gray
    Row(
        Modifier.background(CfColors.elevated, CircleShape).padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp).background(color, CircleShape))
        Text(ref, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
        CfIconButton(Icons.Filled.Close, stringRes(R.string.themebuilder_remove), onClick = onRemove)
    }
}

@Composable
private fun AddColorButton(choices: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        CfIconButton(Icons.Filled.Add, stringRes(R.string.themebuilder_gradient_add_color), onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { open = false; onPick(c) }) }
        }
    }
}

@Composable
private fun NameField(value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        isError = !ThemeDesign.isIdentifier(value),
        label = { Text(stringRes(R.string.themebuilder_ext_name)) },
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    )
}

/** Reiter „Erweiterungen“: eigene Farben und Optionen der erzeugten `Theme.kt`. */
@Composable
internal fun ExtensionsEditor(state: ThemeBuilderUiState, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val spec = state.spec
    fun editColors(list: List<CustomColorSpec>) = onEvent(ThemeBuilderUiEvent.DesignEdited(spec.copy(customColors = list)))
    fun editCode(o: CodegenOptions) = onEvent(ThemeBuilderUiEvent.DesignEdited(spec.copy(codegen = o)))
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        DesignLabel(stringRes(R.string.themebuilder_ext_colors))
        spec.customColors.forEachIndexed { i, c ->
            CustomColorCard(
                color = c,
                onChange = { n -> editColors(spec.customColors.toMutableList().also { it[i] = n }) },
                onRemove = { editColors(spec.customColors.filterIndexed { j, _ -> j != i }) },
            )
        }
        SuggestionRow(spec.customColors) { editColors(spec.customColors + it) }
        CodegenCard(spec.codegen, ::editCode) { onEvent(ThemeBuilderUiEvent.ShowExport(ExportFormat.THEME_KT)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionRow(existing: List<CustomColorSpec>, onAdd: (CustomColorSpec) -> Unit) {
    val names = existing.map { it.name }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ThemeDesign.SUGGESTED_COLORS.filter { it.name !in names }.forEach { s -> CfChip(label = "+ ${s.name}", selected = false, onClick = { onAdd(s) }) }
        CfChip(label = stringRes(R.string.themebuilder_ext_color_add), selected = false, onClick = { onAdd(CustomColorSpec(uniqueName("brandAccent", names), "#7C3AED")) })
    }
}

@Composable
private fun CustomColorCard(color: CustomColorSpec, onChange: (CustomColorSpec) -> Unit, onRemove: () -> Unit) {
    CfCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Box(Modifier.size(32.dp).background(ColorHex.parse(color.hex)?.let(::Color) ?: Color.Gray, CircleShape))
            NameField(color.name, Modifier.weight(1f)) { onChange(color.copy(name = it)) }
            CfIconButton(Icons.Filled.Delete, stringRes(R.string.themebuilder_remove), onClick = onRemove)
        }
        OutlinedTextField(
            value = color.hex,
            onValueChange = { onChange(color.copy(hex = it.trim())) },
            singleLine = true,
            isError = ColorHex.parse(color.hex) == null,
            label = { Text("Hex") },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S),
        )
        CfSwitchRow(
            title = stringRes(R.string.themebuilder_ext_harmonize),
            subtitle = stringRes(R.string.themebuilder_ext_harmonize_hint),
            checked = color.harmonize,
            onCheckedChange = { onChange(color.copy(harmonize = it)) },
        )
    }
}

@Composable
private fun CodegenCard(o: CodegenOptions, onChange: (CodegenOptions) -> Unit, onShow: () -> Unit) {
    CfCard {
        Text(stringRes(R.string.themebuilder_ext_code), style = MaterialTheme.typography.titleSmall)
        TypeNameField(stringRes(R.string.themebuilder_ext_theme_name), o.themeName) { onChange(o.copy(themeName = it)) }
        TypeNameField(stringRes(R.string.themebuilder_ext_object_name), o.extensionName) { onChange(o.copy(extensionName = it)) }
        CfSwitchRow(stringRes(R.string.themebuilder_ext_dynamic), o.dynamicColor, { onChange(o.copy(dynamicColor = it)) })
        CfSwitchRow(stringRes(R.string.themebuilder_tab_typography), o.typography, { onChange(o.copy(typography = it)) })
        CfSwitchRow(stringRes(R.string.themebuilder_tab_shapes), o.shapes, { onChange(o.copy(shapes = it)) })
        CfSwitchRow(stringRes(R.string.themebuilder_tab_gradients), o.gradients, { onChange(o.copy(gradients = it)) })
        CfSwitchRow(stringRes(R.string.themebuilder_ext_colors), o.customColors, { onChange(o.copy(customColors = it)) })
        CfPrimaryButton(text = stringRes(R.string.themebuilder_ext_show_code), onClick = onShow, modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S))
    }
}

@Composable
private fun TypeNameField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.trim()) },
        singleLine = true,
        isError = !ThemeDesign.isTypeName(value),
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S),
    )
}

private fun uniqueName(base: String, taken: List<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base$it" }.first { it !in taken }
