// Modul: :core:domain
package com.codeforge.core.domain.extension

/**
 * Bedingung `"schlüssel=wert"` (API 6, Feld `whenSetting` an `lspServers` und `requires`): Der Beitrag gilt nur, wenn
 * die Einstellung [key] des Plugins den Wert [value] hat. So enthält z. B. die Kotlin-Suite zwei Sprachserver, aktiv
 * ist der gewählte; installiert werden nur dessen Voraussetzungen.
 */
data class SettingCondition(val key: String, val value: String) {
    /** Parser. */
    companion object {
        private val FORM = Regex("([A-Za-z][A-Za-z0-9_.-]{0,63})=(.{1,128})")

        /** Liest `"key=wert"`; `null` bei ungültiger Form. */
        fun parse(text: String): SettingCondition? = FORM.matchEntire(text.trim())?.let { SettingCondition(it.groupValues[1], it.groupValues[2]) }
    }
}

/** Ob die Bedingung für [values] (wirksame Einstellungen) gilt; fehlt der Schlüssel, gilt sie nicht. */
fun SettingCondition.matches(values: Map<String, String>): Boolean = values[key] == value

/**
 * Wirksame Werte für Bedingungen: gespeicherte Werte, sonst Vorgaben – außer bei `askOnInstall`, solange der Nutzer
 * noch nicht gewählt hat (dann fehlt der Schlüssel, und abhängige Beiträge bleiben inaktiv).
 */
fun conditionValues(items: List<PluginSettingItem>, stored: Map<String, String>): Map<String, String> =
    items.filter { stored.containsKey(it.key) || !it.askOnInstall }.associate { it.key to (stored[it.key] ?: it.default) }

/** Auswahlen, die nach der Installation noch beantwortet werden müssen. */
fun pendingInstallChoices(items: List<PluginSettingItem>, stored: Map<String, String>): List<PluginSettingItem> =
    items.filter { it.askOnInstall && !stored.containsKey(it.key) }

/**
 * Entfernt Sprachserver und Voraussetzungen, deren `whenSetting` für ihr Plugin nicht gilt. [values] liefert je
 * Plugin die Werte aus [conditionValues].
 */
fun ActiveContributions.applySettingConditions(values: (pluginId: String) -> Map<String, String>): ActiveContributions {
    if (lspServers.all { it.item.whenSetting == null } && requires.all { it.item.whenSetting == null }) return this
    val cache = HashMap<String, Map<String, String>>()
    fun active(pluginId: String, condition: String?): Boolean {
        val c = condition?.let(SettingCondition::parse) ?: return true
        return c.matches(cache.getOrPut(pluginId) { values(pluginId) })
    }
    return copy(
        lspServers = lspServers.filter { active(it.pluginId, it.item.whenSetting) },
        requires = requires.filter { active(it.pluginId, it.item.whenSetting) },
    )
}

/** Plugins mit `whenSetting`-Beiträgen (deren Einstellungen die Sicht beeinflussen). */
fun ActiveContributions.conditionalPluginIds(): Set<String> =
    (lspServers.filter { it.item.whenSetting != null }.map { it.pluginId } +
        requires.filter { it.item.whenSetting != null }.map { it.pluginId }).toSet()
