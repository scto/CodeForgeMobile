// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import java.util.Locale

/**
 * Erzeugt eine vollständige `Theme.kt` für Compose: Farbschemata, Typografie, Formen, eigene Farben und Verläufe als
 * Erweiterung (`CompositionLocal` + Objekt [CodegenOptions.extensionName] + `MaterialTheme`-Erweiterungen) und die
 * Theme-Funktion [CodegenOptions.themeName]. Welche Teile entstehen, bestimmen die [CodegenOptions] der [ThemeSpec].
 */
object ThemeKotlinCodegen {

    private const val INDENT = "    "
    private const val CLOSE_INNER = "    }"
    private const val LIGHT = "Light"
    private const val DARK = "Dark"
    private val TEXT_STYLES = listOf(
        "displayLarge", "displayMedium", "displaySmall", "headlineLarge", "headlineMedium", "headlineSmall",
        "titleLarge", "titleMedium", "titleSmall", "bodyLarge", "bodyMedium", "bodySmall",
        "labelLarge", "labelMedium", "labelSmall",
    )
    private const val HEADING_STYLES = 9

    /** Quelltext der Datei für [packageName]. */
    fun themeFile(packageName: String, spec: ThemeSpec): String {
        val o = spec.codegen
        val light = ThemeEngine.roles(spec, isDark = false)
        val dark = ThemeEngine.roles(spec, isDark = true)
        val custom = o.customColors && spec.customColors.isNotEmpty()
        val gradients = o.gradients && spec.gradients.isNotEmpty()
        val extended = custom || gradients
        return buildString {
            appendLine(ComposeThemeCodegen.header(spec))
            appendLine("package $packageName")
            appendLine()
            imports(o, extended, gradients).forEach { appendLine("import $it") }
            appendLine()
            scheme(LIGHT, "lightColorScheme", light)
            scheme(DARK, "darkColorScheme", dark)
            if (o.typography) typography(spec.typography)
            if (o.shapes) shapes(spec.shapes)
            if (custom) customColors(spec)
            if (gradients) gradients(spec, custom)
            themeFunction(o, custom, gradients)
            if (extended) extensionObject(o, custom, gradients)
        }
    }

    private fun imports(o: CodegenOptions, extended: Boolean, gradients: Boolean): List<String> = buildList {
        add("android.os.Build")
        add("androidx.compose.foundation.isSystemInDarkTheme")
        add("androidx.compose.material3.MaterialTheme")
        add("androidx.compose.material3.darkColorScheme")
        add("androidx.compose.material3.dynamicDarkColorScheme")
        add("androidx.compose.material3.dynamicLightColorScheme")
        add("androidx.compose.material3.lightColorScheme")
        add("androidx.compose.runtime.Composable")
        add("androidx.compose.ui.graphics.Color")
        add("androidx.compose.ui.platform.LocalContext")
        if (o.typography) {
            addAll(listOf("androidx.compose.material3.Typography", "androidx.compose.ui.text.TextStyle", "androidx.compose.ui.text.font.FontFamily"))
            addAll(listOf("androidx.compose.ui.text.font.FontWeight", "androidx.compose.ui.unit.em"))
        }
        if (o.shapes) addAll(listOf("androidx.compose.material3.Shapes", "androidx.compose.ui.unit.dp"))
        if (extended) {
            addAll(listOf("androidx.compose.runtime.CompositionLocalProvider", "androidx.compose.runtime.Immutable"))
            addAll(listOf("androidx.compose.runtime.ReadOnlyComposable", "androidx.compose.runtime.staticCompositionLocalOf"))
        }
        if (gradients) {
            addAll(listOf("androidx.compose.material3.ColorScheme", "androidx.compose.ui.geometry.Offset", "androidx.compose.ui.geometry.Size"))
            addAll(listOf("androidx.compose.ui.graphics.Brush", "androidx.compose.ui.graphics.Shader", "androidx.compose.ui.graphics.ShaderBrush"))
            add("androidx.compose.ui.graphics.LinearGradientShader")
        }
    }.distinct().sorted()

    private fun StringBuilder.scheme(suffix: String, factory: String, roles: ColorRoles) {
        appendLine("private val ${suffix}Colors = $factory(")
        ColorRole.entries.forEach { appendLine("$INDENT${it.key} = Color(${ColorHex.kotlinLiteral(roles[it])}),") }
        appendLine(")")
        appendLine()
    }

    private fun StringBuilder.typography(t: TypographySpec) {
        appendLine("private val HeadingFont: FontFamily = FontFamily.${t.headingFont.composeName}")
        appendLine("private val BodyFont: FontFamily = FontFamily.${t.bodyFont.composeName}")
        appendLine("private const val TYPE_SCALE = ${fmt(t.scale)}f")
        appendLine()
        appendLine("private fun TextStyle.styled(family: FontFamily, weight: FontWeight): TextStyle = copy(")
        appendLine("${INDENT}fontFamily = family,")
        appendLine("${INDENT}fontWeight = weight,")
        appendLine("${INDENT}fontSize = fontSize * TYPE_SCALE,")
        appendLine("${INDENT}lineHeight = lineHeight * TYPE_SCALE,")
        if (t.letterSpacing != 0f) appendLine("${INDENT}letterSpacing = ${fmt(t.letterSpacing)}.em,")
        appendLine(")")
        appendLine()
        appendLine("private val BaseTypography = Typography()")
        appendLine()
        appendLine("/** Typografie des Themes (Material-Größen × TYPE_SCALE). */")
        appendLine("val AppTypography = Typography(")
        TEXT_STYLES.forEachIndexed { i, name ->
            val heading = i < HEADING_STYLES
            val font = if (heading) "HeadingFont" else "BodyFont"
            val weight = if (heading) t.headingWeight else t.bodyWeight
            appendLine("${INDENT}$name = BaseTypography.$name.styled($font, FontWeight.W$weight),")
        }
        appendLine(")")
        appendLine()
    }

    private fun StringBuilder.shapes(s: ShapeSpec) {
        val factory = if (s.style == CornerStyle.CUT) "CutCornerShape" else "RoundedCornerShape"
        insertImport("androidx.compose.foundation.shape.$factory")
        appendLine("/** Formen des Themes. */")
        appendLine("val AppShapes = Shapes(")
        ShapeSpec.NAMES.zip(s.values).forEach { (n, v) -> appendLine("${INDENT}$n = $factory($v.dp),") }
        appendLine(")")
        appendLine()
    }

    private fun StringBuilder.customColors(spec: ThemeSpec) {
        val seed = ColorHex.parse(spec.seed) ?: 0
        val fields = spec.customColors.flatMap { ThemeDesign.customRefs(it.name) }
        appendLine("/** Eigene Farben (hell/dunkel) – Zugriff über `${spec.codegen.extensionName}.colors`. */")
        appendLine("@Immutable")
        appendLine("data class ExtendedColors(")
        fields.forEach { appendLine("${INDENT}val $it: Color,") }
        appendLine(")")
        appendLine()
        for (dark in listOf(false, true)) {
            appendLine("private val ${if (dark) DARK else LIGHT}ExtendedColors = ExtendedColors(")
            spec.customColors.forEach { c ->
                val r = ThemeDesign.customRoles(c, seed, dark) ?: CustomColorRoles(0, 0, 0, 0)
                ThemeDesign.customRefs(c.name).zip(listOf(r.color, r.onColor, r.container, r.onContainer)).forEach { (n, v) ->
                    appendLine("${INDENT}$n = Color(${ColorHex.kotlinLiteral(v)}),")
                }
            }
            appendLine(")")
            appendLine()
        }
        appendLine("private val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }")
        appendLine()
    }

    private fun StringBuilder.gradients(spec: ThemeSpec, custom: Boolean) {
        val customNames = spec.customColors.flatMap { ThemeDesign.customRefs(it.name) }.toSet()
        appendLine("/** Verläufe des Themes – Zugriff über `${spec.codegen.extensionName}.gradients`. */")
        appendLine("@Immutable")
        appendLine("data class AppGradients(")
        spec.gradients.forEach { appendLine("${INDENT}val ${it.name}: Brush,") }
        appendLine(")")
        appendLine()
        appendLine("// Linearer Verlauf unter einem Winkel (0° = links → rechts, 90° = oben → unten), passend zur Fläche.")
        appendLine("private fun angledGradient(colors: List<Color>, angle: Float): Brush = object : ShaderBrush() {")
        appendLine("${INDENT}override fun createShader(size: Size): Shader {")
        appendLine("${INDENT}${INDENT}val rad = Math.toRadians(angle.toDouble())")
        appendLine("${INDENT}${INDENT}val dx = (kotlin.math.cos(rad) * size.width / 2).toFloat()")
        appendLine("${INDENT}${INDENT}val dy = (kotlin.math.sin(rad) * size.height / 2).toFloat()")
        appendLine("${INDENT}${INDENT}val c = Offset(size.width / 2, size.height / 2)")
        appendLine("${INDENT}${INDENT}return LinearGradientShader(Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), colors)")
        appendLine(CLOSE_INNER)
        appendLine("}")
        appendLine()
        val extParam = if (custom) ", extended: ExtendedColors" else ""
        appendLine("private fun gradientsFor(scheme: ColorScheme$extParam): AppGradients = AppGradients(")
        spec.gradients.forEach { g ->
            val colors = g.colors.joinToString(", ") { colorExpr(it, customNames) }
            val brush = when (g.type) {
                GradientType.LINEAR -> "angledGradient(listOf($colors), ${g.angle}f)"
                GradientType.RADIAL -> "Brush.radialGradient(listOf($colors))"
                GradientType.SWEEP -> "Brush.sweepGradient(listOf($colors))"
            }
            appendLine("${INDENT}${g.name} = $brush,")
        }
        appendLine(")")
        appendLine()
        val init = if (custom) "gradientsFor(LightColors, LightExtendedColors)" else "gradientsFor(LightColors)"
        appendLine("private val LocalAppGradients = staticCompositionLocalOf { $init }")
        appendLine()
    }

    private fun colorExpr(ref: String, customNames: Set<String>): String = when {
        ref.startsWith("#") -> "Color(${ColorHex.parse(ref)?.let(ColorHex::kotlinLiteral) ?: "0xFF000000"})"
        ref in customNames -> "extended.$ref"
        else -> "scheme.$ref"
    }

    private fun StringBuilder.themeFunction(o: CodegenOptions, custom: Boolean, gradients: Boolean) {
        appendLine("/** Theme der App; `dynamicColor` nutzt ab Android 12 die Farben des Hintergrundbilds. */")
        appendLine("@Composable")
        appendLine("fun ${o.themeName}(")
        appendLine("${INDENT}darkTheme: Boolean = isSystemInDarkTheme(),")
        appendLine("${INDENT}dynamicColor: Boolean = ${o.dynamicColor},")
        appendLine("${INDENT}content: @Composable () -> Unit,")
        appendLine(") {")
        appendLine("${INDENT}val colorScheme = when {")
        appendLine("${INDENT}${INDENT}dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {")
        appendLine("${INDENT}${INDENT}${INDENT}val context = LocalContext.current")
        appendLine("${INDENT}${INDENT}${INDENT}if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)")
        appendLine("${INDENT}${INDENT}}")
        appendLine("${INDENT}${INDENT}darkTheme -> DarkColors")
        appendLine("${INDENT}${INDENT}else -> LightColors")
        appendLine(CLOSE_INNER)
        val material = "MaterialTheme(colorScheme = colorScheme" +
            (if (o.typography) ", typography = AppTypography" else "") +
            (if (o.shapes) ", shapes = AppShapes" else "") + ", content = content)"
        if (!custom && !gradients) {
            appendLine("$INDENT$material")
            appendLine("}")
            appendLine()
            return
        }
        if (custom) appendLine("${INDENT}val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors")
        val providers = listOfNotNull(
            "LocalExtendedColors provides extended".takeIf { custom },
            ("LocalAppGradients provides gradientsFor(colorScheme" + (if (custom) ", extended" else "") + ")").takeIf { gradients },
        )
        appendLine("${INDENT}CompositionLocalProvider(${providers.joinToString(", ")}) {")
        appendLine("$INDENT$INDENT$material")
        appendLine(CLOSE_INNER)
        appendLine("}")
        appendLine()
    }

    private fun StringBuilder.extensionObject(o: CodegenOptions, custom: Boolean, gradients: Boolean) {
        appendLine("/** Erweiterungen des Themes neben `MaterialTheme`. */")
        appendLine("object ${o.extensionName} {")
        if (custom) {
            appendLine("${INDENT}val colors: ExtendedColors")
            appendLine("${INDENT}${INDENT}@Composable @ReadOnlyComposable get() = LocalExtendedColors.current")
        }
        if (gradients) {
            appendLine("${INDENT}val gradients: AppGradients")
            appendLine("${INDENT}${INDENT}@Composable @ReadOnlyComposable get() = LocalAppGradients.current")
        }
        appendLine("}")
        appendLine()
        if (custom) {
            appendLine("/** `MaterialTheme.extendedColors.success` … */")
            appendLine("val MaterialTheme.extendedColors: ExtendedColors")
            appendLine("${INDENT}@Composable @ReadOnlyComposable get() = LocalExtendedColors.current")
            appendLine()
        }
        if (gradients) {
            appendLine("/** `MaterialTheme.gradients.brand` … */")
            appendLine("val MaterialTheme.gradients: AppGradients")
            appendLine("${INDENT}@Composable @ReadOnlyComposable get() = LocalAppGradients.current")
        }
    }

    // Import nachträglich einsortieren (Formen-Fabrik hängt von den Optionen ab).
    private fun StringBuilder.insertImport(fq: String) {
        val line = "import $fq\n"
        if (contains(line)) return
        val imports = Regex("(?m)^import .*\n").findAll(this).toList()
        val after = imports.lastOrNull { it.value < line } ?: imports.firstOrNull()
        val at = if (after != null && after.value < line) after.range.last + 1 else after?.range?.first ?: length
        insert(at, line)
    }

    private fun fmt(v: Float): String = String.format(Locale.ROOT, "%.2f", v).trimEnd('0').let { if (it.endsWith(".")) it + "0" else it }
}
