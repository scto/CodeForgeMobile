// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import kotlinx.serialization.json.Json

/** Code zum Kopieren aus dem Theme-Builder („Code exportieren“): Compose, XML (hell/dunkel) und die Theme-Beschreibung. */
object ThemeExport {

    /** Paket, wenn kein Projekt offen ist. */
    const val DEFAULT_PACKAGE = "com.example.app.ui.theme"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = false
    }
    private val lenientJson = Json { ignoreUnknownKeys = true }

    /** Compose: `ThemeColors.kt` mit allen Rollen und beiden Schemata. */
    fun compose(spec: ThemeSpec, packageName: String = DEFAULT_PACKAGE): String = ComposeThemeCodegen.colorsFile(packageName, spec)

    /** Vollständige `Theme.kt` mit Typografie, Formen und Erweiterungen (siehe [ThemeKotlinCodegen]). */
    fun themeKotlin(spec: ThemeSpec, packageName: String = DEFAULT_PACKAGE): String = ThemeKotlinCodegen.themeFile(packageName, spec)

    /** XML: `values/theme_colors.xml` und `values-night/theme_colors.xml` hintereinander. */
    fun xml(spec: ThemeSpec): String =
        listOf(
            "<!-- values/theme_colors.xml -->",
            ViewsThemeCodegen.colorsFile(spec, isDark = false),
            "<!-- values-night/theme_colors.xml -->",
            ViewsThemeCodegen.colorsFile(spec, isDark = true),
        ).joinToString(System.lineSeparator())

    /** MaterialKolor-Code: `Theme.kt`, das das Schema zur Laufzeit aus der Grundfarbe erzeugt (siehe [MaterialKolorCodegen]). */
    fun materialKolor(spec: ThemeSpec, packageName: String = DEFAULT_PACKAGE): String = MaterialKolorCodegen.themeFile(packageName, spec)

    /** Theme-Beschreibung (`.codeforge/theme.json`), lässt sich im Builder wieder öffnen. */
    fun json(spec: ThemeSpec): String = json.encodeToString(ThemeSpec.serializer(), spec) + "\n"

    /** Liest eine Theme-Beschreibung; `null`, wenn ungültig. */
    fun parseJson(text: String): ThemeSpec? =
        runCatching { lenientJson.decodeFromString(ThemeSpec.serializer(), text) }.getOrNull()
}
