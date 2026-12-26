// Modul: :libs:terminal-engine
package com.codeforge.libs.terminal_engine

import android.content.Context
import com.codeforge.core.domain.model.ToolCatalog

/**
 * `tool-catalog.json`: eingebaute Fassung in den Assets (von `scripts/update_tool_catalog.py` erzeugt) und die
 * aktuelle Fassung auf GitHub. Der Workflow „Update tool catalog“ hält beide wöchentlich auf dem Stand der Quellen.
 */
object ToolCatalogSource {
    /** Aktuelle Fassung im Repository (main). */
    const val URL = "https://raw.githubusercontent.com/scto/CodeForgeMobile/main/libs/terminal-engine/src/main/assets/tool-catalog.json"

    /** Name in den Assets. */
    const val ASSET = "tool-catalog.json"

    /** Eingebaute Fassung. */
    fun bundled(context: Context): String? =
        runCatching { context.assets.open(ASSET).bufferedReader().use { it.readText() } }.getOrNull()

    /** Liest [body] für die Architektur des Geräts. */
    fun parse(body: String): ToolCatalog = ToolCatalog.parse(body, SdkManagerCatalog.arch())
}
