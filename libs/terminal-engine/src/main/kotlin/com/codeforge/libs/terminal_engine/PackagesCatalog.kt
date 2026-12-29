// Modul: :libs:terminal-engine
package com.codeforge.libs.terminal_engine

import android.content.Context
import com.codeforge.core.domain.model.AptPackage
import org.json.JSONArray
import org.json.JSONObject

/**
 * `packages.json` des APT-Repos (scto/terminal-packages-codeforge, erzeugt von `tools/apt/apt_packages_json.py`):
 * `{"schema":1,"items":{"aarch64":[[name, version, größe_kib, geschützt, beschreibung], …]}}`. Dazu die letzte
 * Liste des Skripts als Zwischenspeicher (`pkg-list.cache`).
 */
object PackagesCatalog {
    /** Fassung im APT-Repo (GitHub Pages). */
    const val URL = "https://scto.github.io/terminal-packages-codeforge/packages.json"

    /** Eingebaute Fassung (Gradle-Task `fetchBundledToolsCatalog`). */
    const val ASSET = "packages.json"

    private const val SEP = '\u001f'
    private const val FIELDS = 8

    /** Pakete für [arch], nicht installiert. */
    fun parse(body: String, arch: String): List<AptPackage> {
        val rows = JSONObject(body).optJSONObject("items")?.optJSONArray(arch) ?: return emptyList()
        return (0 until rows.length()).mapNotNull { i -> rows.optJSONArray(i)?.let(::row) }
    }

    private fun row(r: JSONArray): AptPackage? {
        val name = r.optString(0).takeIf { it.isNotBlank() } ?: return null
        return AptPackage(
            name = name, installedVersion = null, availableVersion = r.optString(1).ifBlank { null },
            sizeKib = r.optLong(2), isLarge = false, hasUpdate = false, isProtected = r.optInt(3) == 1,
            description = r.optString(4),
        )
    }

    /** Ob [body] eine brauchbare Liste ist. */
    fun isValid(body: String): Boolean = runCatching { parse(body, "aarch64").isNotEmpty() }.getOrDefault(false)

    /** Eingebaute Fassung aus den Assets. */
    fun bundled(context: Context): String? =
        runCatching { context.assets.open(ASSET).bufferedReader().use { it.readText() } }.getOrNull()

    /** Liste → Text (eine Zeile je Paket). */
    fun encode(items: List<AptPackage>): String = items.joinToString("\n") { p ->
        listOf(
            p.name, p.installedVersion.orEmpty(), p.availableVersion.orEmpty(), p.sizeKib.toString(),
            flag(p.isLarge), flag(p.hasUpdate), flag(p.isProtected), p.description.replace('\n', ' '),
        ).joinToString(SEP.toString())
    }

    /** Text → Liste; unlesbare Zeilen fallen weg. */
    fun decode(text: String): List<AptPackage> = text.lineSequence().mapNotNull { line ->
        val f = line.split(SEP)
        if (f.size < FIELDS || f[0].isBlank()) return@mapNotNull null
        AptPackage(
            name = f[0], installedVersion = f[1].ifBlank { null }, availableVersion = f[2].ifBlank { null },
            sizeKib = f[3].toLongOrNull() ?: 0, isLarge = f[4] == "1", hasUpdate = f[5] == "1", isProtected = f[6] == "1",
            description = f[7],
        )
    }.toList()

    private fun flag(b: Boolean) = if (b) "1" else "0"

}
