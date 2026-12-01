// Modul: :core:domain
package com.codeforge.core.domain.model

/**
 * Herkunft einer Vorlage – jede Projektvorlage stammt aus einem Plugin (`contributes.projectTemplates`), auch die
 * mitgelieferten. [templateDir] ist der absolute Vorlagenordner, [iconFile] das optionale Vorschaubild.
 * [labels]/[descriptions] enthalten Übersetzungen je Sprachcode (z. B. `en`); fehlt eine, gelten [label]/[description].
 */
data class PluginTemplateRef(
    val pluginId: String,
    val label: String,
    val description: String,
    val templateDir: String,
    val iconFile: String? = null,
    /** Android-Projekt (Mindest-SDK wählbar) oder z. B. reines JVM-Projekt. */
    val android: Boolean = true,
    /** Kleinstes erlaubtes Mindest-SDK oder `null`. */
    val minSdk: Int? = null,
    /** Mit der App ausgeliefert (vorinstalliert). */
    val builtin: Boolean = false,
    /** Flutter-Projekt (Dart, ohne Gradle-Auswahl). */
    val flutter: Boolean = false,
    val labels: Map<String, String> = emptyMap(),
    val descriptions: Map<String, String> = emptyMap(),
    /** Gruppe im Assistenten (siehe [TemplateGroups]); `null` = aus der Plugin-ID ableiten. */
    val group: String? = null
)

/** Anzeigename für [language] (ISO-639-1), sonst [PluginTemplateRef.label]. */
fun PluginTemplateRef.labelFor(language: String): String = labels[language] ?: label

/** Beschreibung für [language] (ISO-639-1), sonst [PluginTemplateRef.description]. */
fun PluginTemplateRef.descriptionFor(language: String): String = descriptions[language] ?: description

/** Programmiersprache eines neuen Projekts. */
enum class ProjectLanguage { KOTLIN, JAVA }

/** Beschreibt eine wählbare Vorlage (ID `<pluginId>/<vorlagenId>`) samt erlaubter Sprachen und Gradle-DSL. */
data class ProjectTemplateDescriptor(
    val id: String,
    val plugin: PluginTemplateRef,
    val supportsJava: Boolean = true,
    val supportsKotlin: Boolean = true,
    val supportsKts: Boolean = true,
    val supportsGroovy: Boolean = true
)

/** Alle Eingaben des Wizards für die Projekterzeugung. */
data class ProjectRequest(
    val template: ProjectTemplateDescriptor,
    val projectName: String,
    val packageName: String,
    /** Übergeordneter Ordner; das Projekt entsteht in `<targetDir>/<projectName>`. */
    val targetDir: String,
    val minSdk: Int = DEFAULT_MIN_SDK,
    val language: ProjectLanguage = ProjectLanguage.KOTLIN,
    /** `true`: `*.gradle.kts`, `false`: Groovy-`*.gradle`. */
    val useKotlinDsl: Boolean = true,
    /** `git init` (Branch main) mit Initial-Commit, sofern in den Git-Einstellungen eine Identität gesetzt ist. */
    val initGit: Boolean = true,
    /** Ziel-SDK (`targetSdk`, `compileSdk` mindestens so hoch); 0 = wie in der Vorlage. */
    val targetSdk: Int = 0,
    /** `versionCode` der App (Flutter: Teil nach `+` in `pubspec.yaml`). */
    val versionCode: Int = DEFAULT_VERSION_CODE,
    /** `versionName` der App. */
    val versionName: String = DEFAULT_VERSION_NAME
) {
    companion object {
        /** Standardwert für die minimale SDK-Version. */
        const val DEFAULT_MIN_SDK = 21
        /** Auswählbare minimale SDK-Versionen. */
        val MIN_SDK_OPTIONS = listOf(21, 24, 26, 28, 29, 30, 33)
        /** Auswählbare Ziel-SDK-Versionen (neueste zuerst). */
        val TARGET_SDK_OPTIONS = listOf(37, 36, 35, 34, 33)
        /** Ziel-SDK, wenn keine Plattform installiert ist. */
        const val DEFAULT_TARGET_SDK = 36
        /** Standard-versionCode. */
        const val DEFAULT_VERSION_CODE = 1
        /** Standard-versionName. */
        const val DEFAULT_VERSION_NAME = "1.0"
    }
}

/**
 * Gruppen des Projektassistenten in Anzeigereihenfolge. Vorlagen ohne eigene Gruppe (`group` im Manifest) werden
 * über die Plugin-ID zugeordnet; unbekannte landen in [OTHER].
 */
object TemplateGroups {
    const val ANDROID_COMPOSE = "android-compose"
    const val ANDROID_VIEWS = "android-views"
    const val ANDROID_NATIVE = "android-native"
    const val FLUTTER = "flutter"
    const val KOTLIN_JVM = "kotlin-jvm"
    const val PLUGINS = "codeforge-plugins"
    const val OTHER = "other"

    /** Feste Reihenfolge; weitere Gruppen aus Plugins folgen alphabetisch vor [OTHER]. */
    val ORDER = listOf(ANDROID_COMPOSE, ANDROID_VIEWS, ANDROID_NATIVE, FLUTTER, KOTLIN_JVM, PLUGINS)

    /** Gruppe einer Vorlage. */
    fun groupOf(t: ProjectTemplateDescriptor): String {
        t.plugin.group?.let { return it }
        val name = t.plugin.pluginId.removePrefix("com.codeforge.plugin.").substringBefore('.')
        return when {
            t.plugin.flutter -> FLUTTER
            name.startsWith("plugin-") -> PLUGINS
            "native-cpp" in name -> ANDROID_NATIVE
            "compose" in name -> ANDROID_COMPOSE
            name.startsWith("android-") -> ANDROID_VIEWS
            name.startsWith("jvm-") || !t.plugin.android -> KOTLIN_JVM
            else -> OTHER
        }
    }

    /** Vorlagen nach Gruppe, Gruppen in Anzeigereihenfolge, Einträge nach Titel ([title]) sortiert. */
    fun group(templates: List<ProjectTemplateDescriptor>, title: (ProjectTemplateDescriptor) -> String): List<Pair<String, List<ProjectTemplateDescriptor>>> {
        val byGroup = templates.groupBy(::groupOf)
        val extra = (byGroup.keys - ORDER.toSet() - OTHER).sorted()
        return (ORDER + extra + OTHER).mapNotNull { g ->
            byGroup[g]?.sortedBy { title(it).lowercase() }?.let { g to it }
        }
    }
}

/** Ergebnis der Projekterstellung: Wurzel, Name, Modulzahl und Git-Status. */
data class ProjectHandle(
    val rootPath: String,
    val projectName: String,
    val moduleCount: Int = 1,
    val gitInitialized: Boolean = false,
    /** Hinweis zur Git-Initialisierung (z. B. „Initial-Commit übersprungen: keine Identität“). */
    val gitNote: String? = null
)
