/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.model

/**
 * Angaben zu einem installierten Plugin aus seinem Paket (`plugin.json`, `build-info.json`, Dateien) für den
 * Info-Block und die Info-Seite. Leere Felder = nicht angegeben.
 */
data class PluginDetails(
    /** Quellcode-Repository (HTTPS). */
    val repository: String = "",
    /** Webseite des Erstellers (HTTPS), nur wenn sie vom Repository abweicht. */
    val homepage: String = "",
    /** Lizenz als SPDX-Kennung. */
    val license: String = "",
    /** Build-Datum (`JJJJ-MM-TT`) aus `build-info.json`. */
    val builtAt: String = "",
    /** Absoluter Pfad des Icons im Plugin-Ordner; `null` = Symbol nach Plugin-Art. */
    val iconPath: String? = null,
    /** Ob das Paket ein Änderungsprotokoll (`CHANGELOG.md`) mitbringt. */
    val hasChangelog: Boolean = false,
    /** Ob das Paket einen Lizenztext mitbringt. */
    val hasLicenseFile: Boolean = false,
)

/** Textdateien eines Plugin-Pakets, die die Info-Seite anzeigt. */
enum class PluginDocument {
    /** Langbeschreibung (`README.md`). */
    README,

    /** Änderungsprotokoll (`CHANGELOG.md`). */
    CHANGELOG,

    /** Lizenztext (`LICENSE`). */
    LICENSE,
}
