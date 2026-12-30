/*
 * :libs:actions-core
 *
 * Einheitliches Aktions-System (portiert aus ZeroStudio `core/actions/core` + `core/shortcuts/core`, AGPL-3.0):
 * typisierte Action-IDs und -Definitionen, versionierte Registry mit Provider-Besitz, kontextbezogener Zustand,
 * Aktionsbäume (Menüs/Leisten) mit dynamischen Gruppen, Dispatcher mit Ausführungsrichtlinien (Drop/Join/Replace/
 * Queue/Parallel, Timeout), Task-Handles mit Fortschritt, Suche/Verlauf/Empfehlungen und Tastenkürzel-Registry.
 * Reines Kotlin/JVM ohne Android – Brücken zur App liegen in den Features (z. B. Befehlspalette).
 */
plugins {
    alias(libs.plugins.codeforge.kotlin.library)
    alias(libs.plugins.codeforge.quality)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
