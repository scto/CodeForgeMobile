package com.codeforge.libs.terminal_engine

import java.io.File

/**
 * Linux-Laufzeit für die genaue Compose-Vorschau (Prototyp): glibc + Linux-JRE 21 unter `$PREFIX/opt/preview-glibc`,
 * installiert über `codeforge-env install preview-glibc`. Robolectrics native Laufzeit ist für glibc gebaut und lädt
 * nur in dieser Java-Umgebung, nicht im bionic-JDK von Termux.
 */
object PreviewGlibc {
    /** ID für `codeforge-env install`/`uninstall` (über [com.codeforge.core.domain.repository.SdkRepository]). */
    const val INSTALL_ID = "preview-glibc"

    /** Ungefähre Downloadgröße (glibc, gcc-libs, JRE) für die Anzeige. */
    const val DOWNLOAD_MB = 85

    /** Startskript des Linux-JRE (`bin/java`) unter [prefix]. */
    fun java(prefix: String = TermuxEnvironment.prefix): File = File(prefix, "opt/preview-glibc/bin/java")

    /** Ob die Laufzeit installiert ist; nur auf arm64-Geräten möglich. */
    fun isInstalled(prefix: String = TermuxEnvironment.prefix): Boolean = java(prefix).canExecute()

    /** Ob das Gerät die Laufzeit nutzen kann (Linux-JRE und glibc gibt es hier nur für arm64). */
    fun isSupported(abis: List<String> = android.os.Build.SUPPORTED_64_BIT_ABIS.toList()): Boolean = "arm64-v8a" in abis
}
