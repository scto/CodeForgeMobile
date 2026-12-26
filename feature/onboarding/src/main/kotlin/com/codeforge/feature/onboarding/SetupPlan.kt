// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.ToolCatalog
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.model.ToolRelease
import com.codeforge.core.domain.model.availableIn
import com.codeforge.core.resources.R

/** Entwicklungsprofile der Einrichtung (mehrere wählbar). */
enum class SetupProfile(@StringRes val title: Int, @StringRes val subtitle: Int, @StringRes val tools: Int) {
    KOTLIN_JAVA(R.string.ob_profile_kotlin, R.string.ob_profile_kotlin_sub, R.string.ob_profile_kotlin_tools),
    FLUTTER(R.string.ob_profile_flutter, R.string.ob_profile_flutter_sub, R.string.ob_profile_flutter_tools),
    NATIVE(R.string.ob_profile_native, R.string.ob_profile_native_sub, R.string.ob_profile_native_tools),
}

/**
 * Komponente der Einrichtung. [prefix] = Kategorie der Paket-IDs von `codeforge-env` (`jdk;21`), [pkg] = Paketname für
 * Werkzeuge ohne Versionswahl (`codeforge-env install gradle`), [plugin] = Store-Plugin (Sprach-Suite samt Sprachserver).
 * Größen in MB sind Richtwerte für die Speicherprüfung.
 */
enum class ComponentKey(
    @StringRes val title: Int,
    val prefix: String? = null,
    val pkg: String? = null,
    val plugin: String? = null,
    val required: Boolean = true,
    val downloadMb: Int,
    val installedMb: Int,
) {
    JDK(R.string.ob_comp_jdk, prefix = "jdk", downloadMb = 90, installedMb = 260),
    CMDLINE_TOOLS(R.string.ob_comp_cmdline, prefix = "cmdline-tools", downloadMb = 150, installedMb = 300),
    PLATFORM(R.string.ob_comp_platform, prefix = "platforms", downloadMb = 65, installedMb = 120),
    BUILD_TOOLS(R.string.ob_comp_build_tools, prefix = "build-tools", downloadMb = 25, installedMb = 60),
    PLATFORM_TOOLS(R.string.ob_comp_platform_tools, prefix = "platform-tools", downloadMb = 10, installedMb = 25),
    GRADLE(R.string.ob_comp_gradle, pkg = "gradle", downloadMb = 130, installedMb = 150),
    KOTLIN(R.string.ob_comp_kotlin, pkg = "kotlin", required = false, downloadMb = 60, installedMb = 80),
    GIT(R.string.ob_comp_git, pkg = "git", downloadMb = 10, installedMb = 35),
    FLUTTER(R.string.ob_comp_flutter, prefix = "flutter", downloadMb = 900, installedMb = 2_400),
    NDK(R.string.ob_comp_ndk, prefix = "ndk", required = false, downloadMb = 650, installedMb = 1_900),
    CMAKE(R.string.ob_comp_cmake, prefix = "cmake", required = false, downloadMb = 30, installedMb = 90),
    KOTLIN_SUITE(R.string.ob_comp_kotlin_suite, plugin = "com.codeforge.plugin.kotlin-suite", required = false, downloadMb = 160, installedMb = 320),
    JAVA_SUITE(R.string.ob_comp_java_suite, plugin = "com.codeforge.plugin.java-suite", required = false, downloadMb = 60, installedMb = 130),
    XML_SUITE(R.string.ob_comp_xml_suite, plugin = "com.codeforge.plugin.xml-suite", required = false, downloadMb = 25, installedMb = 40),
}

/**
 * Wählbare Version einer Komponente; [id] ist die Installations-ID für `codeforge-env install`. [label], [notes],
 * [recommended], [legacy] und die Größen kommen aus dem Werkzeugkatalog (`tool-catalog.json`).
 */
@Immutable
data class ComponentOption(
    val id: String,
    val version: String,
    val installed: Boolean = false,
    val label: String = "",
    val notes: String = "",
    val recommended: Boolean = false,
    val legacy: Boolean = false,
    val downloadMb: Int = 0,
    val installedMb: Int = 0,
)

/** Komponente mit Versionen, Auswahl und ob sie installiert werden soll. */
@Immutable
data class SetupComponent(
    val key: ComponentKey,
    val options: List<ComponentOption>,
    val selectedId: String,
    val enabled: Boolean = true,
) {
    /** Gewählte Version (oder die erste). */
    val selected: ComponentOption? get() = options.firstOrNull { it.id == selectedId } ?: options.firstOrNull()

    /** Empfohlene Version (Werkzeugkatalog, sonst Standard der Einrichtung). */
    val recommendedId: String get() = SetupPlan.recommended(key, options)?.id.orEmpty()
}

/** Geschätzter Platzbedarf in MB. */
@Immutable
data class SizeEstimate(val downloadMb: Int, val installedMb: Int)

/** Zustand eines Eintrags der Installations-Warteschlange. */
enum class QueueState { PENDING, RUNNING, DONE, SKIPPED, FAILED }

/** Eintrag der Installations-Warteschlange. */
@Immutable
data class QueueItem(
    val id: String,
    val key: ComponentKey,
    val version: String,
    val state: QueueState = QueueState.PENDING,
    val percent: Int = 0,
    val message: String = "",
    val download: com.codeforge.core.domain.model.DownloadStats? = null,
)

/** Reine Logik: Komponenten je Profil, empfohlene Versionen, Platzbedarf und Warteschlange. */
object SetupPlan {
    /** Anzeige-Version für Werkzeuge ohne Versionswahl (Termux-Paket). */
    const val PACKAGE_VERSION = "pkg"

    /** Anzeige-Version für Store-Plugins (Suite + Sprachserver). */
    const val PLUGIN_VERSION = "plugin"

    /** Umgebungen im Werkzeugkatalog. */
    const val DISTRO_TERMUX = "termux"

    /** Ubuntu (PRoot). */
    const val DISTRO_UBUNTU = "ubuntu"

    private const val LATEST = "latest"
    private const val BYTES_PER_MB = 1_048_576L
    private const val FULL = 100

    // Bevorzugte Versionen (wie `codeforge-env setup`).
    private val PREFERRED = mapOf(
        ComponentKey.JDK to listOf("21", "17"),
        ComponentKey.CMDLINE_TOOLS to listOf("latest"),
        ComponentKey.PLATFORM to listOf("37.0", "37", "36.1", "36"),
        ComponentKey.BUILD_TOOLS to listOf("37.0.0", "36.1.0", "36.0.0"),
        ComponentKey.PLATFORM_TOOLS to listOf("37.0.0", "36.0.0"),
        ComponentKey.NDK to listOf("r29", "r28", "r27d"),
        ComponentKey.CMAKE to listOf("4.1.2", "3.31.6", "3.22.1"),
    )

    // NDK und CMake direkt nach dem Android-SDK: immer wählbar, vorausgewählt nur im Profil „Native“.
    private val ANDROID_BASE = listOf(
        ComponentKey.JDK, ComponentKey.CMDLINE_TOOLS, ComponentKey.PLATFORM, ComponentKey.BUILD_TOOLS,
        ComponentKey.PLATFORM_TOOLS, ComponentKey.NDK, ComponentKey.CMAKE, ComponentKey.GRADLE, ComponentKey.GIT,
    )

    private val SUITES = listOf(ComponentKey.KOTLIN_SUITE, ComponentKey.JAVA_SUITE, ComponentKey.XML_SUITE)

    /** Komponenten für [profiles] in Installationsreihenfolge (Suiten zuletzt: ihre Sprachserver brauchen das JDK). */
    fun keysFor(profiles: Set<SetupProfile>): List<ComponentKey> {
        if (profiles.isEmpty()) return emptyList()
        val keys = ANDROID_BASE.toMutableList()
        if (SetupProfile.KOTLIN_JAVA in profiles) keys += ComponentKey.KOTLIN
        if (SetupProfile.FLUTTER in profiles) keys += ComponentKey.FLUTTER
        if (SetupProfile.KOTLIN_JAVA in profiles || SetupProfile.NATIVE in profiles) keys += SUITES
        return keys
    }

    /** Ob [key] ohne frühere Auswahl vorausgewählt ist. */
    fun enabledByDefault(key: ComponentKey, profiles: Set<SetupProfile>): Boolean = when (key) {
        ComponentKey.NDK, ComponentKey.CMAKE -> SetupProfile.NATIVE in profiles
        else -> true
    }

    /** Ob zu [version] eine Versionsnummer angezeigt wird (nicht bei Paketen und Plugins). */
    fun showsVersion(version: String): Boolean = version != PACKAGE_VERSION && version != PLUGIN_VERSION

    /**
     * Komponenten für [profiles] mit den Versionen aus [catalog] (Ausgabe von `codeforge-env list`). Eine bestehende
     * Auswahl aus [previous] bleibt erhalten, sofern die Version noch angeboten wird.
     */
    fun components(
        profiles: Set<SetupProfile>,
        catalog: List<ToolItem>,
        previous: List<SetupComponent> = emptyList(),
        installedPlugins: Set<String> = emptySet(),
        tools: ToolCatalog = ToolCatalog.EMPTY,
        distro: String = DISTRO_TERMUX,
    ): List<SetupComponent> = keysFor(profiles).mapNotNull { key ->
        val options = optionsFor(key, catalog, installedPlugins, tools, distro)
        if (options.isEmpty()) return@mapNotNull null
        val before = previous.firstOrNull { it.key == key }
        val selected = before?.selectedId?.takeIf { id -> options.any { it.id == id } }
            ?: (options.firstOrNull { it.installed } ?: recommended(key, options))?.id.orEmpty()
        SetupComponent(key, options, selected, enabled = before?.enabled ?: enabledByDefault(key, profiles))
    }

    /**
     * Versionen einer Komponente, neueste zuerst; Werkzeuge ohne Versionswahl haben genau eine Option. Versionen aus der
     * Liste von `codeforge-env` und aus dem Werkzeugkatalog werden vereinigt; was der Katalog für [distro] ausschließt,
     * fällt weg. Bezeichnung, Hinweis, Empfehlung und Größe liefert der Katalog.
     */
    fun optionsFor(
        key: ComponentKey,
        catalog: List<ToolItem>,
        installedPlugins: Set<String> = emptySet(),
        tools: ToolCatalog = ToolCatalog.EMPTY,
        distro: String = DISTRO_TERMUX,
    ): List<ComponentOption> = when {
        key.pkg != null -> listOf(enrich(ComponentOption(key.pkg, PACKAGE_VERSION), tools.release(key.pkg)))
        key.plugin != null -> listOf(enrich(ComponentOption(key.plugin, PLUGIN_VERSION, installed = key.plugin in installedPlugins), tools.release(key.plugin)))
        else -> catalogOptions(key.prefix.orEmpty(), catalog, tools, distro)
    }

    // Alle Versionen der Kategorie [prefix]: Skript-Liste (mit Installationsstand) ∪ Werkzeugkatalog, neueste zuerst.
    private fun catalogOptions(prefix: String, catalog: List<ToolItem>, tools: ToolCatalog, distro: String): List<ComponentOption> {
        if (prefix.isEmpty()) return emptyList()
        val listed = catalog.asSequence()
            .filter { it.id.contains(';') && it.id.substringBefore(';') == prefix }
            .map { ComponentOption(it.id, it.version.ifBlank { it.id.substringAfter(';') }, it.isInstalled) }
        val fromTools = tools.tool(prefix)?.releases.orEmpty().asSequence().map { ComponentOption(it.id, it.version) }
        return (listed + fromTools)
            .distinctBy { it.id }
            .filter { o -> tools.release(o.id)?.availableIn(distro) != false || o.installed }
            .map { enrich(it, tools.release(it.id)) }
            .sortedWith { a, b -> compareVersions(b.version, a.version) }
            .toList()
    }

    private fun enrich(option: ComponentOption, release: ToolRelease?): ComponentOption = release?.let {
        option.copy(
            label = it.label,
            notes = it.notes,
            recommended = it.recommended,
            legacy = it.isLegacy,
            downloadMb = (it.downloadBytes / BYTES_PER_MB).toInt(),
            installedMb = (it.installedBytes / BYTES_PER_MB).toInt(),
        )
    } ?: option

    /** Empfohlene Option: laut Werkzeugkatalog, sonst bevorzugte Version, sonst die neueste stabile. */
    fun recommended(key: ComponentKey, options: List<ComponentOption>): ComponentOption? =
        options.firstOrNull { it.recommended }
            ?: PREFERRED[key].orEmpty().firstNotNullOfOrNull { want ->
                options.firstOrNull { it.version == want || it.id.substringAfter(';').removePrefix("android-") == want }
            }
            ?: options.firstOrNull { it.version.none(Char::isLetter) || key == ComponentKey.NDK }
            ?: options.firstOrNull()

    /** Platzbedarf der gewählten, noch nicht installierten Komponenten. */
    fun estimate(components: List<SetupComponent>): SizeEstimate {
        val pending = components.filter { it.enabled && it.selected?.installed != true }
        return SizeEstimate(
            pending.sumOf { c -> c.selected?.downloadMb?.takeIf { it > 0 } ?: c.key.downloadMb },
            pending.sumOf { c -> c.selected?.installedMb?.takeIf { it > 0 } ?: c.key.installedMb },
        )
    }

    /** Warteschlange in Installationsreihenfolge; bereits installierte Versionen sind übersprungen. */
    fun queue(components: List<SetupComponent>): List<QueueItem> = components.filter { it.enabled }.mapNotNull { c ->
        val option = c.selected ?: return@mapNotNull null
        QueueItem(
            id = option.id,
            key = c.key,
            version = option.version,
            state = if (option.installed) QueueState.SKIPPED else QueueState.PENDING,
            percent = if (option.installed) FULL else 0,
        )
    }

    /** Gesamtfortschritt 0–100 über alle Einträge (laufender Eintrag anteilig). */
    fun overallPercent(queue: List<QueueItem>): Int {
        if (queue.isEmpty()) return FULL
        val sum = queue.sumOf { item ->
            when (item.state) {
                QueueState.DONE, QueueState.SKIPPED, QueueState.FAILED -> FULL
                QueueState.RUNNING -> item.percent.coerceIn(0, FULL)
                QueueState.PENDING -> 0
            }
        }
        return sum / queue.size
    }

    /** Vergleicht Versionen numerisch je Abschnitt (`37.0.0` > `36.1.0`, `r29` > `r27d`, `latest` vorne). */
    fun compareVersions(a: String, b: String): Int {
        if (a == b) return 0
        if (a == LATEST) return 1
        if (b == LATEST) return -1
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i)
            val y = pb.getOrNull(i)
            val c = when {
                x == null -> -1
                y == null -> 1
                x.toLongOrNull() != null && y.toLongOrNull() != null -> x.toLong().compareTo(y.toLong())
                else -> x.compareTo(y)
            }
            if (c != 0) return c
        }
        return 0
    }

    private fun parts(v: String): List<String> =
        Regex("""\d+|[A-Za-z]+""").findAll(v.removePrefix("android-").removePrefix("r")).map { it.value }.toList()

}
