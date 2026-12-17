/**
 * Modul: :feature:composepreview
 * @author Thomas Schmid
 */
package com.codeforge.feature.composepreview

import java.io.File

/**
 * Zuletzt genutzte Compiler-Umgebung: Klassenpfad, Compose-Plugin und `d8.jar`. Damit kann der warme Daemon schon
 * vor der ersten echten Vorschau einmal mit genau dieser Umgebung kompilieren (Idee aus ZeroStudio: Compiler-Umgebung
 * bleibt geladen und vorgewärmt).
 */
internal data class WarmupProfile(val classpath: String, val pluginJar: String, val d8Jar: String? = null)

/** Reine Logik für das Vorwärmen des Compiler-Daemons (testbar ohne Android). */
internal object KotlincWarmup {

    /** Dateiname des gespeicherten Profils. */
    const val PROFILE_FILE = "kotlinc-warmup.profile"

    /** Name der Stub-Datei, die beim Vorwärmen kompiliert wird. */
    const val STUB_FILE = "CfWarmup.kt"

    /** Mindestens freier Speicher für das CDS-Archiv des Daemons (etwa 100 MB groß). */
    const val CDS_MIN_FREE_BYTES = 1_024L * 1_024L * 1_024L

    /** Erste JDK-Version mit `-XX:+AutoCreateSharedArchive`. */
    const val CDS_MIN_JAVA = 19

    /** Dateiname des CDS-Archivs. */
    const val CDS_ARCHIVE = "kotlinc-daemon.jsa"

    private const val KEY_CLASSPATH = "classpath="
    private const val KEY_PLUGIN = "plugin="
    private const val KEY_D8 = "d8="

    /**
     * Kleine Compose-Datei, die die teuren Wege einmal durchläuft: Compose-Plugin, `remember`, Zustand, Lambdas,
     * Standard-Parameter und Inline-Funktionen aus der Bibliothek.
     */
    val STUB_SOURCE: String = """
        package cfwarmup

        import androidx.compose.runtime.Composable
        import androidx.compose.runtime.getValue
        import androidx.compose.runtime.mutableStateOf
        import androidx.compose.runtime.remember
        import androidx.compose.runtime.setValue

        @Composable
        fun CfWarmup(label: String = "warm", count: Int = 3, onClick: () -> Unit = {}) {
            var value by remember { mutableStateOf(count) }
            val items = remember(label) { List(count) { "${'$'}label ${'$'}it" } }
            if (items.isNotEmpty() && value > 0) {
                CfWarmupItem(items.first()) { value -= 1; onClick() }
            }
        }

        @Composable
        private fun CfWarmupItem(text: String, onClick: () -> Unit) {
            if (text.length > 1_000) onClick()
        }
    """.trimIndent()

    /** Schreibt das Profil als Textzeilen. */
    fun encode(profile: WarmupProfile): String = buildString {
        append(KEY_CLASSPATH).append(profile.classpath).append('\n')
        append(KEY_PLUGIN).append(profile.pluginJar).append('\n')
        profile.d8Jar?.let { append(KEY_D8).append(it).append('\n') }
    }

    /** Liest ein Profil; `null`, wenn Klassenpfad oder Plugin fehlen. */
    fun decode(text: String): WarmupProfile? {
        val lines = text.lines()
        fun value(key: String) = lines.firstOrNull { it.startsWith(key) }?.removePrefix(key)?.trim()?.takeIf { it.isNotEmpty() }
        val classpath = value(KEY_CLASSPATH)
        val plugin = value(KEY_PLUGIN)
        return if (classpath == null || plugin == null) null else WarmupProfile(classpath, plugin, value(KEY_D8))
    }

    /** `true`, wenn Plugin und alle Klassenpfad-Einträge noch existieren (sonst wäre das Vorwärmen wertlos). */
    fun isUsable(profile: WarmupProfile, exists: (String) -> Boolean): Boolean =
        exists(profile.pluginJar) && profile.classpath.split(File.pathSeparatorChar).filter { it.isNotBlank() }.all(exists)

    /** Übernimmt Klassenpfad und Plugin in ein bestehendes Profil (`d8.jar` bleibt erhalten). */
    fun withCompile(old: WarmupProfile?, classpath: String, pluginJar: String): WarmupProfile =
        WarmupProfile(classpath, pluginJar, old?.d8Jar)

    /** Übernimmt `d8.jar`; ohne bisheriges Profil gibt es nichts zu merken (`null`). */
    fun withD8(old: WarmupProfile?, d8Jar: String): WarmupProfile? = old?.copy(d8Jar = d8Jar)

    /** Hauptversion aus der `release`-Datei eines JDK (`JAVA_VERSION="21.0.5"` → 21, `"1.8.0_402"` → 8). */
    fun javaMajor(releaseText: String): Int? {
        val raw = releaseText.lines()
            .firstOrNull { it.startsWith("JAVA_VERSION=") }
            ?.substringAfter('=')
            ?.trim()
            ?.trim('"')
            ?: return null
        val parts = raw.split('.', '_', '+', '-')
        val first = parts.firstOrNull()?.toIntOrNull() ?: return null
        return if (first == 1) parts.getOrNull(1)?.toIntOrNull() else first
    }

    /**
     * JVM-Schalter für ein selbst erzeugtes Class-Data-Sharing-Archiv: Der Daemon lädt Compiler und JDK-Klassen beim
     * nächsten Start aus dem Archiv statt aus den JARs (lokal gemessen: erste Kompilierung etwa 25 % schneller).
     * Leer bei zu altem JDK oder wenig freiem Speicher.
     */
    fun cdsFlags(javaMajor: Int?, archive: File, freeBytes: Long): List<String> =
        if (javaMajor == null || javaMajor < CDS_MIN_JAVA || freeBytes < CDS_MIN_FREE_BYTES) {
            emptyList()
        } else {
            listOf("-XX:+AutoCreateSharedArchive", "-XX:SharedArchiveFile=${archive.absolutePath}")
        }
}

/** Liest und schreibt das [WarmupProfile] in [dir]. Fehler werden still ignoriert (Vorwärmen ist nur ein Bonus). */
internal class KotlincWarmupStore(private val dir: File) {

    private val file get() = File(dir, KotlincWarmup.PROFILE_FILE)

    /** Gespeichertes Profil oder `null`. */
    fun load(): WarmupProfile? = runCatching { file.takeIf { it.isFile }?.readText()?.let(KotlincWarmup::decode) }.getOrNull()

    /** Merkt sich Klassenpfad und Plugin der letzten Kompilierung. */
    fun rememberCompile(classpath: String, pluginJar: String) =
        save(KotlincWarmup.withCompile(load(), classpath, pluginJar))

    /** Merkt sich `d8.jar` der letzten Umwandlung in DEX. */
    fun rememberD8(d8Jar: File) {
        KotlincWarmup.withD8(load(), d8Jar.absolutePath)?.let(::save)
    }

    private fun save(profile: WarmupProfile) {
        runCatching {
            val text = KotlincWarmup.encode(profile)
            if (file.isFile && file.readText() == text) return
            dir.mkdirs()
            file.writeText(text)
        }
    }

    companion object {
        /** Gemeinsamer Ort neben der Daemon-Quelle. */
        val shared: KotlincWarmupStore by lazy {
            KotlincWarmupStore(File(System.getProperty("java.io.tmpdir") ?: "/tmp", "cf-kotlinc-daemon"))
        }
    }
}
