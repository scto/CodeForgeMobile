/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import kotlinx.coroutines.flow.StateFlow

/** Art einer Plugin-Einstellung. */
enum class PluginSettingType { TEXT, BOOLEAN, CHOICE, NUMBER }

/** Auswahlmöglichkeit einer [PluginSettingType.CHOICE]-Einstellung. */
data class PluginSettingOption(val value: String, val label: String)

/**
 * Eine Einstellung aus `contributes.settings.items`. Werte werden als Text gespeichert; [normalize] macht daraus
 * einen gültigen Wert ([default] bei ungültiger Eingabe).
 */
data class PluginSettingItem(
    val key: String,
    val type: PluginSettingType,
    val title: String,
    val description: String = "",
    val default: String = "",
    val options: List<PluginSettingOption> = emptyList(),
    val min: Int? = null,
    val max: Int? = null,
    /** Pflichtfeld (`"required": true`, nur Text): leer = Plugin braucht noch Einstellungen. */
    val required: Boolean = false,
    /** Regulärer Ausdruck, dem ein nicht leerer Text ganz entsprechen muss (`"pattern"`, nur Text, API 6). */
    val pattern: String? = null,
    /** Schrittweite einer Zahl (`"step"`, API 6); mit [min] und [max] erscheint ein Schieberegler. */
    val step: Int? = null,
    /**
     * Nach der Installation fragen (`"askOnInstall": true`, API 6, nur Auswahl): Bis der Nutzer gewählt hat, gelten
     * Beiträge mit `whenSetting` auf diesen Schlüssel als nicht aktiv (es wird nichts dafür installiert).
     */
    val askOnInstall: Boolean = false
) {
    /** Ob die Zahl als Schieberegler angezeigt wird (Bereich und Schrittweite bekannt). */
    val isSlider: Boolean get() = type == PluginSettingType.NUMBER && min != null && max != null && step != null
}

/** Ob [text] zum `pattern` passt (leerer Text passt immer; Pflichtfelder prüft [missingRequiredSettings]). */
fun PluginSettingItem.matchesPattern(text: String): Boolean {
    val regex = pattern ?: return true
    return text.isEmpty() || runCatching { Regex(regex).matches(text) }.getOrDefault(false)
}

/**
 * Gruppe einer Plugin-Einstellungsseite in der Einstellungsübersicht (`contributes.settings.group`, API 6). Ohne Gruppe
 * steht die Seite unter „Plugin-Einstellungen“.
 */
enum class PluginSettingsGroup(val id: String) {
    APPEARANCE("appearance"),
    LANGUAGES("languages"),
    BUILD("build"),
    TOOLS("tools"),
    SYSTEM("system");

    /** Suche nach der ID aus dem Manifest. */
    companion object {
        /** Gruppe zur [id] oder `null`, wenn diese App sie nicht kennt. */
        fun fromId(id: String): PluginSettingsGroup? = entries.firstOrNull { it.id == id }
    }
}

/** Symbole, die eine Plugin-Einstellungsseite in der Übersicht zeigen darf (`contributes.settings.icon`). */
object PluginSettingsIcons {
    val ALL: Set<String> = setOf(
        "extension", "palette", "code", "translate", "build", "terminal", "key", "cloud", "bug", "settings", "text", "language"
    )
}

/** Pflichtfelder von [items], die mit [values] (wirksame Werte) noch leer sind. */
fun missingRequiredSettings(items: List<PluginSettingItem>, values: Map<String, String>): List<PluginSettingItem> =
    items.filter { it.required && (values[it.key] ?: it.default).isBlank() }

/**
 * Einstellungsseite eines Plugins (`contributes.settings`). [group], [icon] und [order] (API 6) ordnen sie in der
 * Einstellungsübersicht ein; kleinere [order] stehen weiter oben.
 */
data class PluginSettingsContribution(
    val title: String?,
    val items: List<PluginSettingItem>,
    val group: PluginSettingsGroup? = null,
    val icon: String? = null,
    val order: Int = 0
)

/** Gültiger Wert für [raw]: Ja/Nein, Zahl im Bereich, bekannte Auswahl; sonst [PluginSettingItem.default]. */
fun PluginSettingItem.normalize(raw: String?): String {
    val value = raw ?: return default
    return when (type) {
        PluginSettingType.TEXT -> value.take(PluginSettingsRules.MAX_TEXT).takeIf { matchesPattern(it) } ?: default
        PluginSettingType.BOOLEAN -> value.toBooleanStrictOrNull()?.toString() ?: default
        PluginSettingType.CHOICE -> value.takeIf { v -> options.any { it.value == v } } ?: default
        PluginSettingType.NUMBER -> clampNumber(value) ?: default
    }
}

private fun PluginSettingItem.clampNumber(value: String): String? {
    val clamped = value.trim().toIntOrNull()?.coerceIn(min ?: Int.MIN_VALUE, max ?: Int.MAX_VALUE) ?: return null
    val s = step ?: return clamped.toString()
    val base = min ?: 0
    // Auf das nächste Vielfache der Schrittweite ab [min] runden, ohne den Bereich zu verlassen.
    val snapped = base + Math.round((clamped - base).toDouble() / s).toInt() * s
    return snapped.coerceIn(min ?: Int.MIN_VALUE, max ?: Int.MAX_VALUE).toString()
}

/** Wirksame Werte aller [items]: gespeicherte, sonst Vorgaben. */
fun List<PluginSettingItem>.effectiveValues(stored: Map<String, String>): Map<String, String> =
    associate { it.key to it.normalize(stored[it.key]) }

/**
 * Ersetzt `${setting:key}` in [text] durch den Wert aus [values] (unbekannte Schlüssel → leer). Bedingt:
 * `${setting:key?TEXT}` wird zu TEXT, wenn der Wert `true` ist, `${setting:key=WERT?TEXT}`, wenn er WERT ist – sonst leer.
 */
fun resolveSettingPlaceholders(text: String, values: Map<String, String>): String =
    PluginSettingsRules.CONDITIONAL.replace(text) { m ->
        val (key, expected, emit) = m.destructured
        val value = values[key].orEmpty()
        if (value == expected.ifEmpty { "true" }) emit else ""
    }.let { resolved -> PluginSettingsRules.PLACEHOLDER.replace(resolved) { values[it.groupValues[1]].orEmpty() } }

/**
 * Setzt die Einstellungen in die Argumente [args] eines Kommandos ein. Elemente mit einer Bedingung
 * (`${setting:key?--flag}`), die leer ergeben, entfallen – so werden Schalter nur bei Bedarf übergeben.
 */
fun resolveSettingArgs(args: List<String>, values: Map<String, String>): List<String> = args.mapNotNull { arg ->
    val resolved = resolveSettingPlaceholders(arg, values)
    resolved.takeUnless { it.isEmpty() && PluginSettingsRules.CONDITIONAL.containsMatchIn(arg) }
}

/** Grenzen und Platzhalter der Plugin-Einstellungen. */
object PluginSettingsRules {
    /** Höchstzahl an Einstellungen je Plugin. */
    const val MAX_ITEMS = 50

    /** Höchstlänge eines Textwerts. */
    const val MAX_TEXT = 2_000

    /** Höchstlänge eines `pattern`. */
    const val MAX_PATTERN = 200

    /** Gültige Schlüssel. */
    val KEY: Regex = Regex("[A-Za-z][A-Za-z0-9_.-]{0,63}")

    /** Platzhalter in Kommandos und Umgebung deklarativer Beiträge. */
    val PLACEHOLDER: Regex = Regex("""\$\{setting:([A-Za-z][A-Za-z0-9_.-]{0,63})\}""")

    /** Bedingter Platzhalter `${setting:key?TEXT}` bzw. `${setting:key=WERT?TEXT}`. */
    val CONDITIONAL: Regex = Regex("""\$\{setting:([A-Za-z][A-Za-z0-9_.-]{0,63})(?:=([^?}]*))?\?([^}]*)\}""")
}

/** Gespeicherte Werte der Plugin-Einstellungen (nur vom Nutzer geänderte; Vorgaben kommen aus dem Manifest). */
interface PluginSettingsRepository {
    /** Gespeicherte Werte von [pluginId]. */
    fun observe(pluginId: String): StateFlow<Map<String, String>>

    /** Speichert [value] für [key]; `null` setzt auf die Vorgabe zurück. */
    suspend fun set(pluginId: String, key: String, value: String?)

    /** Löscht alle Werte von [pluginId] (beim Entfernen des Plugins). */
    suspend fun clear(pluginId: String)
}
