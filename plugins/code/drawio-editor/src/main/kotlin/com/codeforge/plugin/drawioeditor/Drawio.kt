package com.codeforge.plugin.drawioeditor

import org.json.JSONObject

/**
 * draw.io-Einbettung (JSON-Protokoll von embed.diagrams.net): URL, Nachrichten an den Editor und Ereignisse vom Editor.
 * Siehe https://www.drawio.com/doc/faq/embed-mode.
 */
object Drawio {
    const val HOST = "embed.diagrams.net"

    /** Ereignis aus dem Editor. */
    sealed interface Event {
        data object Init : Event
        data object Loaded : Event
        data class Save(val xml: String, val exit: Boolean) : Event
        data class Autosave(val xml: String) : Event
        data object Exit : Event
        data class Unknown(val name: String) : Event
    }

    /** Leeres Diagramm (gültige mxfile-Datei). */
    const val EMPTY = "<mxfile><diagram name=\"Seite-1\" id=\"p1\"><mxGraphModel><root><mxCell id=\"0\"/>" +
        "<mxCell id=\"1\" parent=\"0\"/></root></mxGraphModel></diagram></mxfile>"

    fun embedUrl(dark: Boolean, lang: String, autosave: Boolean): String = buildString {
        append("https://").append(HOST).append("/?embed=1&proto=json&spin=1&libraries=1&saveAndExit=0&noExitBtn=0")
        append("&ui=").append(if (dark) "dark" else "kennedy")
        append("&dark=").append(if (dark) "1" else "0")
        append("&lang=").append(lang.filter { it.isLetter() }.take(LANG_MAX).ifEmpty { "en" })
        if (autosave) append("&autosave=1")
    }

    /** Nachricht „Diagramm laden“; leerer Inhalt lädt ein leeres Diagramm. */
    fun load(xml: String, title: String, autosave: Boolean): String = JSONObject()
        .put("action", "load")
        .put("xml", xml.ifBlank { EMPTY })
        .put("title", title)
        .put("autosave", if (autosave) 1 else 0)
        .put("saveAndExit", "0")
        .toString()

    /** Nachricht „Gespeichert“ (setzt den Änderungsstatus im Editor zurück). */
    fun saved(): String = JSONObject().put("action", "status").put("modified", false).put("messageKey", "allChangesSaved").toString()

    fun parse(message: String): Event? {
        val json = runCatching { JSONObject(message) }.getOrNull() ?: return null
        return when (val name = json.optString("event")) {
            "init" -> Event.Init
            "load" -> Event.Loaded
            "save" -> Event.Save(json.optString("xml"), json.optBoolean("exit", false))
            "autosave" -> Event.Autosave(json.optString("xml"))
            "exit" -> Event.Exit
            "" -> null
            else -> Event.Unknown(name)
        }
    }

    /** Erlaubte Hosts für Seiten und Ressourcen des Editors. */
    fun allowed(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == HOST || h.endsWith(".diagrams.net") || h == "diagrams.net" || h.endsWith(".draw.io")
    }

    fun isDiagram(path: String): Boolean = path.lowercase().let { it.endsWith(".drawio") || it.endsWith(".dio") }

    private const val LANG_MAX = 5
}
