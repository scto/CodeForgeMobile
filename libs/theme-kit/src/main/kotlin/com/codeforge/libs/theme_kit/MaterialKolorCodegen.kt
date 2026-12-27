// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

/**
 * Export wie im MaterialKolor-Builder: ein `Theme.kt`, das mit der Bibliothek MaterialKolor
 * (`com.materialkolor:material-kolor-material3`) das Schema zur Laufzeit aus Grundfarbe, Stil, Kontrast und den
 * festen Paletten erzeugt – statt alle Rollen als Konstanten zu schreiben. Reine Logik.
 */
object MaterialKolorCodegen {
    /** Getestete Version der Bibliothek. */
    const val VERSION = "6.1.0"

    /** Abhängigkeit für `build.gradle.kts`. */
    const val DEPENDENCY = "com.materialkolor:material-kolor-material3"

    /** `Theme.kt` für [packageName]. */
    fun themeFile(packageName: String, spec: ThemeSpec): String {
        val name = spec.codegen.themeName.ifBlank { "AppTheme" }
        val pins = listOfNotNull(
            spec.secondary?.let { "secondary" to it },
            spec.tertiary?.let { "tertiary" to it },
            spec.neutral?.let { "neutral" to it },
            spec.neutralVariant?.let { "neutralVariant" to it },
            spec.error?.let { "error" to it },
        ).mapNotNull { (key, hex) -> ColorHex.parse(hex)?.let { "        $key = ${color(it)}," } }
        val style = styleName(spec.style)
        val note = if (spec.style == ThemeStyle.CMF) "\n// Hinweis: Der Stil „CMF“ gibt es in MaterialKolor nicht – hier TonalSpot." else ""
        val seed = ColorHex.parse(spec.seed) ?: ColorHex.parse(ThemeSpec.CODEFORGE_SEED)!!
        val spec2025 = spec.specVersion == ThemeSpecVersion.SPEC_2025 || spec.style == ThemeStyle.CMF
        return buildString {
            append("package $packageName\n\n")
            append("// Erzeugt vom Theme-Builder in CodeForgeMobile (Export „MaterialKolor“).\n")
            append("// Abhängigkeit: implementation(").append('"').append("$DEPENDENCY:$VERSION").append('"').append(")$note\n\n")
            append("import androidx.compose.foundation.isSystemInDarkTheme\n")
            append("import androidx.compose.runtime.Composable\n")
            append("import androidx.compose.ui.graphics.Color\n")
            append("import com.materialkolor.DynamicMaterialTheme\n")
            append("import com.materialkolor.PaletteStyle\n")
            append("import com.materialkolor.dynamiccolor.ColorSpec\n\n")
            append("/** Grundfarbe des Themes. */\n")
            append("val SeedColor = ${color(seed)}\n\n")
            append("@Composable\n")
            append("fun $name(\n")
            append("    darkTheme: Boolean = isSystemInDarkTheme(),\n")
            append("    content: @Composable () -> Unit,\n")
            append(") {\n")
            append("    DynamicMaterialTheme(\n")
            append("        seedColor = SeedColor,\n")
            append("        isDark = darkTheme,\n")
            if (spec.amoled) append("        isAmoled = true,\n")
            append("        style = PaletteStyle.$style,\n")
            append("        contrastLevel = ${spec.contrast.level},\n")
            append("        specVersion = ColorSpec.SpecVersion.${if (spec2025) "SPEC_2025" else "SPEC_2021"},\n")
            pins.forEach { append(it).append('\n') }
            append("        animate = true,\n")
            append("        content = content,\n")
            append("    )\n")
            append("}\n")
        }
    }

    /** Name in `PaletteStyle` von MaterialKolor. */
    fun styleName(style: ThemeStyle): String = when (style) {
        ThemeStyle.TONAL_SPOT, ThemeStyle.CMF -> "TonalSpot"
        ThemeStyle.NEUTRAL -> "Neutral"
        ThemeStyle.VIBRANT -> "Vibrant"
        ThemeStyle.EXPRESSIVE -> "Expressive"
        ThemeStyle.FIDELITY -> "Fidelity"
        ThemeStyle.CONTENT -> "Content"
        ThemeStyle.RAINBOW -> "Rainbow"
        ThemeStyle.FRUIT_SALAD -> "FruitSalad"
        ThemeStyle.MONOCHROME -> "Monochrome"
    }

    private fun color(argb: Int) = "Color(0x%08X)".format(argb)
}
