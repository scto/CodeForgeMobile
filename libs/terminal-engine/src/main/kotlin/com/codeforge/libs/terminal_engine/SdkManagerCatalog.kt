// Modul: :libs:terminal-engine
package com.codeforge.libs.terminal_engine

import android.content.Context
import android.os.Build
import com.codeforge.core.domain.model.ToolItem

/**
 * `sdk-manager.json` aus scto/codeforge-tools: die Einträge des SDK-Managers je Architektur
 * (`{"schema":1,"items":{"aarch64":[{"id":…,"version":…}],"arm":[…]}}`). Sie erscheinen sofort, bevor
 * `codeforge-env list` den Installationsstand liefert.
 */
object SdkManagerCatalog {
    /** Fassung auf GitHub (vom Katalog-Workflow erzeugt). */
    const val URL = "https://raw.githubusercontent.com/scto/codeforge-tools/main/sdk-manager.json"

    /** Eingebaute Fassung (Gradle-Task `fetchBundledToolsCatalog`). */
    const val ASSET = "sdk-manager.json"

    private val ITEM = Regex("""\{\s*"id"\s*:\s*"([^"]+)"\s*,\s*"version"\s*:\s*"([^"]+)"\s*\}""")

    /** Termux-Architektur des Geräts (`aarch64` oder `arm`). */
    fun arch(): String = if (Build.SUPPORTED_ABIS.firstOrNull()?.startsWith("armeabi") == true) "arm" else "aarch64"

    /** Einträge für [arch]; nicht installiert, bis das Skript den Stand meldet. */
    fun parse(body: String, arch: String): List<ToolItem> {
        val start = body.indexOf("\"$arch\"").takeIf { it >= 0 } ?: return emptyList()
        val open = body.indexOf('[', start).takeIf { it >= 0 } ?: return emptyList()
        val close = body.indexOf(']', open).takeIf { it >= 0 } ?: return emptyList()
        return ITEM.findAll(body.substring(open, close)).map { ToolItem(it.groupValues[1], it.groupValues[2], false, null) }.toList()
    }

    /** Ob [body] eine brauchbare Liste ist. */
    fun isValid(body: String): Boolean = "\"schema\"" in body && parse(body, "aarch64").isNotEmpty()

    /** Eingebaute Fassung aus den Assets. */
    fun bundled(context: Context): String? =
        runCatching { context.assets.open(ASSET).bufferedReader().use { it.readText() } }.getOrNull()
}
