/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Zielumgebung der Ersteinrichtung. Standard: JDK 21, Android-SDK 37 (cmdline-tools, platform-tools und
 * build-tools 37.0.0, Plattform `android-37.0`), NDK r29 und CMake 4.1.2. Das Onboarding lässt Android 36/37,
 * JDK 17/21/25, NDK r27–r30 und CMake 3.22.1/3.31.6/4.1.2 wählen (NDK/CMake auch überspringen) ([fromChoice]). Die Werte werden validiert, weil sie als
 * Shell-Argumente ins Terminal geschrieben werden.
 */
data class SdkSetupOptions(
    val jdk: String = "21",
    val sdk: String = "37.0.0",
    val platform: String = "37.0",
    val ndk: String = "r29",
    val cmake: String = DEFAULT_CMAKE,
) {
    init {
        require(listOf(jdk, sdk, platform).all { SAFE.matches(it) }) { Res.string(R.string.domain_ungueltige_versionsangabe) }
        require(listOf(ndk, cmake).all { it == SKIP || SAFE.matches(it) }) { Res.string(R.string.domain_ungueltige_versionsangabe) }
    }

    /** Kommandozeile für die Termux-Shell. */
    fun toCommand(scriptName: String = "codeforge-env"): String {
        val ndkArg = if (ndk == SKIP) "--no-ndk" else "--ndk $ndk"
        val cmakeArg = if (cmake == SKIP) "--no-cmake" else "--cmake $cmake"
        return "$scriptName setup --jdk $jdk --sdk $sdk --platform $platform $ndkArg $cmakeArg"
    }

    companion object {
        private val SAFE = Regex("^[0-9A-Za-z.]{1,16}$")

        /** Wählbare Android-Versionen (SDK, Plattform, Platform-Tools, Build-Tools). */
        val ANDROID_VERSIONS = listOf("36", "37")

        /** Wählbare JDKs. */
        val JDK_VERSIONS = listOf("17", "21", "25")

        /** Wählbare NDKs. */
        val NDK_VERSIONS = listOf("r27", "r28", "r29", "r30")

        /** Wählbare CMake-Versionen. */
        val CMAKE_VERSIONS = listOf("3.22.1", "3.31.6", DEFAULT_CMAKE)

        /** Leerer Wert bei [ndk]/[cmake]: Komponente nicht installieren (`--no-ndk`, `--no-cmake`). */
        const val SKIP = ""

        /** Standard-Android-Version. */
        const val DEFAULT_ANDROID = "37"

        // Ab dieser API heißen Plattformen android-<N>.0
        private const val FIRST_MINOR_PLATFORM = 37

        /** Standardversion von CMake. */
        const val DEFAULT_CMAKE = "4.1.2"

        /**
         * Optionen aus der Auswahl im Onboarding. [android] „37“ → build-/platform-tools 37.0.0 + `android-37.0`,
         * „36“ → 36.0.0 + `android-36` (Google benennt Plattformen ab 36.1 mit Nebenversion).
         */
        fun fromChoice(android: String, jdk: String, ndk: String, cmake: String): SdkSetupOptions = SdkSetupOptions(
            jdk = jdk,
            sdk = "$android.0.0",
            platform = if ((android.toIntOrNull() ?: 0) >= FIRST_MINOR_PLATFORM) "$android.0" else android,
            ndk = ndk,
            cmake = cmake,
        )
    }
}

/**
 * Die Entwicklungsumgebung läuft vollständig im Termux-Bootstrap (kein PRoot, keine
 * Distro-Auswahl). Implementiert in :libs:terminal-engine.
 */
interface TermuxEnvironmentRepository {
    /** `true`, wenn der Termux-Bootstrap entpackt ist (bash vorhanden). */
    fun isBootstrapInstalled(): Boolean

    /**
     * Stellt sicher, dass das Skript `codeforge-env` im Prefix liegt (nötig, falls es nicht
     * als Termux-Paket im Bootstrap enthalten ist). Idempotent.
     */
    suspend fun installSdkScript(): Result<Unit>

    /** Pfad des Android-SDK-Roots (ANDROID_HOME) im Termux-Prefix. */
    fun sdkRootPath(): String

    /** Aktive Linux-Umgebung für Terminal, `codeforge-env`, Builds und Sprachserver. */
    fun activeDistro(): LinuxDistro = LinuxDistro.TERMUX

    /** Wählt die aktive Linux-Umgebung (wirkt sofort für neue Prozesse). */
    fun setActiveDistro(distro: LinuxDistro) = Unit

    /** Ob Ubuntu (PRoot) vollständig eingerichtet ist. */
    fun isUbuntuInstalled(): Boolean = false

    /** Ob die Termux-Umgebung (Bootstrap) eingerichtet ist – unabhängig von der aktiven Umgebung. */
    fun isTermuxInstalled(): Boolean = isBootstrapInstalled()

    /**
     * Richtet Ubuntu (PRoot) ein: PRoot laden, Ubuntu-Base-Rootfs laden (SHA-256 aus Canonicals SHA256SUMS),
     * entpacken, konfigurieren, Basispakete per apt. Fortschritt wie bei SDK-Installationen (mit Download-Stand).
     */
    fun installUbuntu(): Flow<SdkInstallEvent> = emptyFlow()
}

/** Linux-Umgebung der App: mitgelieferte Termux-Umgebung oder Ubuntu 24.04 per PRoot (Ergänzung). */
enum class LinuxDistro { TERMUX, UBUNTU }
