// Modul: :feature:themebuilder
package com.codeforge.feature.themebuilder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.theme_kit.ColorRoles
import com.codeforge.libs.theme_kit.CornerStyle
import com.codeforge.libs.theme_kit.FontChoice
import com.codeforge.libs.theme_kit.GradientSpec
import com.codeforge.libs.theme_kit.GradientType
import com.codeforge.libs.theme_kit.ShapeSpec
import com.codeforge.libs.theme_kit.ThemeDesign
import com.codeforge.libs.theme_kit.ThemeSpec
import com.codeforge.libs.theme_kit.TypographySpec
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSpace
import kotlin.math.roundToInt

private const val TEXT_STYLE_COUNT_HEADING = 9

/** Compose-Schrift einer [FontChoice]. */
internal fun FontChoice.family(): FontFamily = when (this) {
    FontChoice.DEFAULT -> FontFamily.Default
    FontChoice.SANS -> FontFamily.SansSerif
    FontChoice.SERIF -> FontFamily.Serif
    FontChoice.MONO -> FontFamily.Monospace
    FontChoice.CURSIVE -> FontFamily.Cursive
}

/** Typografie wie in der erzeugten `Theme.kt`. */
internal fun TypographySpec.toTypography(): Typography {
    val base = Typography()
    fun TextStyle.styled(heading: Boolean) = copy(
        fontFamily = (if (heading) headingFont else bodyFont).family(),
        fontWeight = FontWeight(if (heading) headingWeight else bodyWeight),
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
        letterSpacing = if (this@toTypography.letterSpacing != 0f) this@toTypography.letterSpacing.em else letterSpacing,
    )
    val styles = listOf(
        base.displayLarge, base.displayMedium, base.displaySmall, base.headlineLarge, base.headlineMedium, base.headlineSmall,
        base.titleLarge, base.titleMedium, base.titleSmall, base.bodyLarge, base.bodyMedium, base.bodySmall,
        base.labelLarge, base.labelMedium, base.labelSmall,
    ).mapIndexed { i, s -> s.styled(i < TEXT_STYLE_COUNT_HEADING) }
    return Typography(
        styles[0], styles[1], styles[2], styles[3], styles[4], styles[5], styles[6], styles[7],
        styles[8], styles[9], styles[10], styles[11], styles[12], styles[13], styles[14],
    )
}

/** Formen wie in der erzeugten `Theme.kt`. */
internal fun ShapeSpec.toShapes(): Shapes {
    val s = values.map { corner(it, style) }
    return Shapes(extraSmall = s[0], small = s[1], medium = s[2], large = s[3], extraLarge = s[4])
}

private fun corner(radius: Int, style: CornerStyle) =
    if (style == CornerStyle.CUT) CutCornerShape(radius.dp) else RoundedCornerShape(radius.dp)

/** Vorschau eines Verlaufs (Farben aus Rollen, eigenen Farben oder Hex). */
internal fun previewBrush(g: GradientSpec, roles: ColorRoles, spec: ThemeSpec): Brush {
    val colors = g.colors.mapNotNull { ThemeDesign.resolve(it, roles, spec)?.let(::Color) }.ifEmpty { listOf(Color.Gray, Color.Gray) }
    val list = if (colors.size == 1) colors + colors else colors
    return when (g.type) {
        GradientType.RADIAL -> Brush.radialGradient(list)
        GradientType.SWEEP -> Brush.sweepGradient(list)
        GradientType.LINEAR -> object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val (s, e) = ThemeDesign.linearPoints(g.angle)
                return LinearGradientShader(Offset(s.first * size.width, s.second * size.height), Offset(e.first * size.width, e.second * size.height), list)
            }
        }
    }
}

/** Reiter „Typografie“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TypographyEditor(state: ThemeBuilderUiState, scheme: ColorScheme, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val t = state.spec.typography
    fun edit(n: TypographySpec) = onEvent(ThemeBuilderUiEvent.DesignEdited(state.spec.copy(typography = n)))
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        DesignLabel(stringRes(R.string.themebuilder_type_heading_font))
        FontChips(t.headingFont) { edit(t.copy(headingFont = it)) }
        DesignLabel(stringRes(R.string.themebuilder_type_body_font))
        FontChips(t.bodyFont) { edit(t.copy(bodyFont = it)) }
        DesignLabel(stringRes(R.string.themebuilder_type_scale, (t.scale * PERCENT).roundToInt()))
        Slider(value = t.scale, onValueChange = { edit(t.copy(scale = (it * PERCENT).roundToInt() / PERCENT)) }, valueRange = TypographySpec.SCALE_RANGE)
        DesignLabel(stringRes(R.string.themebuilder_type_heading_weight, t.headingWeight))
        WeightSlider(t.headingWeight) { edit(t.copy(headingWeight = it)) }
        DesignLabel(stringRes(R.string.themebuilder_type_body_weight, t.bodyWeight))
        WeightSlider(t.bodyWeight) { edit(t.copy(bodyWeight = it)) }
        DesignLabel(stringRes(R.string.themebuilder_type_spacing, "%.2f".format(t.letterSpacing)))
        Slider(value = t.letterSpacing, onValueChange = { edit(t.copy(letterSpacing = (it * HUNDREDTHS).roundToInt() / HUNDREDTHS)) }, valueRange = SPACING_RANGE)
        TypographySample(t, scheme)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontChips(selected: FontChoice, onPick: (FontChoice) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FontChoice.entries.forEach { f -> CfChip(label = f.composeName, selected = f == selected, onClick = { onPick(f) }) }
    }
}

@Composable
private fun WeightSlider(weight: Int, onChange: (Int) -> Unit) {
    val weights = TypographySpec.WEIGHTS
    Slider(
        value = weights.indexOf(weight).coerceAtLeast(0).toFloat(),
        onValueChange = { onChange(weights[it.roundToInt().coerceIn(0, weights.lastIndex)]) },
        valueRange = 0f..weights.lastIndex.toFloat(),
        steps = weights.size - 2,
    )
}

@Composable
private fun TypographySample(t: TypographySpec, scheme: ColorScheme) {
    MaterialTheme(colorScheme = scheme, typography = t.toTypography()) {
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Display", style = MaterialTheme.typography.displaySmall)
                Text("Headline Medium", style = MaterialTheme.typography.headlineMedium)
                Text("Title Large", style = MaterialTheme.typography.titleLarge)
                Text(stringRes(R.string.themebuilder_type_sample_body), style = MaterialTheme.typography.bodyLarge)
                Text("Label Medium", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Reiter „Formen“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShapesEditor(state: ThemeBuilderUiState, scheme: ColorScheme, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val s = state.spec.shapes
    fun edit(n: ShapeSpec) = onEvent(ThemeBuilderUiEvent.DesignEdited(state.spec.copy(shapes = n)))
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CfChip(label = stringRes(R.string.themebuilder_shape_rounded), selected = s.style == CornerStyle.ROUNDED, onClick = { edit(s.copy(style = CornerStyle.ROUNDED)) })
            CfChip(label = stringRes(R.string.themebuilder_shape_cut), selected = s.style == CornerStyle.CUT, onClick = { edit(s.copy(style = CornerStyle.CUT)) })
        }
        ShapeSpec.NAMES.forEachIndexed { i, name ->
            val value = s.values[i]
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ShapeSwatch(corner(value, s.style), scheme.primaryContainer)
                Column(Modifier.padding(start = CfSpace.M).weight(1f)) {
                    Text("$name · $value dp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = value.toFloat(), onValueChange = { edit(ThemeDesign.withRadius(s, i, it.roundToInt())) }, valueRange = 0f..ShapeSpec.MAX_RADIUS.toFloat())
                }
            }
        }
    }
}

@Composable
private fun ShapeSwatch(shape: Shape, color: Color) {
    Box(Modifier.size(48.dp).background(color, shape).border(1.dp, CfColors.border, shape))
}

@Composable
internal fun DesignLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = CfColors.textSecondary, modifier = Modifier.padding(top = 4.dp))
}

/** Verlaufsfläche für Vorschau und Auswahl. */
@Composable
internal fun GradientSwatch(brush: Brush, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(56.dp).background(brush, RoundedCornerShape(12.dp)))
}

private const val PERCENT = 100f
private const val HUNDREDTHS = 100f
private val SPACING_RANGE = -0.05f..0.15f
