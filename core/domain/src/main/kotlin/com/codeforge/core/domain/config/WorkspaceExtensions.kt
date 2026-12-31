/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * Plugin-Empfehlungen eines Workspace in `<projekt>/.codeforge/extensions.json` – wie `.vscode/extensions.json`:
 * `recommendations` (IDs, die das Projekt braucht) und `unwantedRecommendations` (nicht anbieten). Plugins bleiben
 * global installiert; die Datei empfiehlt nur.
 */
object WorkspaceExtensions {
    /** Dateiname im Ordner `.codeforge`. */
    const val FILE_NAME = "extensions.json"

    private const val RECOMMENDATIONS = "recommendations"
    private const val UNWANTED = "unwantedRecommendations"

    /** Empfohlene und unerwünschte Plugin-IDs. */
    data class Recommendations(val recommended: List<String> = emptyList(), val unwanted: List<String> = emptyList())

    /** Liest [text] (JSONC); fehlerhafte oder leere Dateien ergeben keine Empfehlungen. */
    fun parse(text: String?): Recommendations {
        val root = text?.let(IdeConfigParser::parseObject) ?: return Recommendations()
        fun ids(key: String): List<String> {
            val values = (root[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
            return values.filter { it.isNotEmpty() }.distinct()
        }
        return Recommendations(ids(RECOMMENDATIONS), ids(UNWANTED))
    }

    /** Empfohlene IDs, die weder installiert ([installed]) noch als unerwünscht markiert sind. */
    fun missing(recommendations: Recommendations, installed: Set<String>): List<String> =
        recommendations.recommended.filter { it !in installed && it !in recommendations.unwanted }

    /**
     * Neuer Dateiinhalt, in dem [pluginId] empfohlen ([recommend] = true) bzw. nicht mehr empfohlen ist. Kommentare
     * und andere Schlüssel in [text] bleiben erhalten; fehlt die Datei, entsteht eine neue.
     */
    fun withRecommendation(text: String?, pluginId: String, recommend: Boolean): String {
        val current = parse(text)
        val ids = if (recommend) (current.recommended + pluginId).distinct() else current.recommended - pluginId
        val value = JsonArray(ids.map(::JsonPrimitive))
        val base = text?.takeIf { IdeConfigParser.parseObject(it) != null } ?: "{}"
        return JsoncEdit.set(base, listOf(RECOMMENDATIONS), value) ?: """{ "$RECOMMENDATIONS": $value }"""
    }

    /** Wie [withRecommendation], aber für `unwantedRecommendations` (Vorschlag ausblenden bzw. wieder zulassen). */
    fun withUnwanted(text: String?, pluginId: String, unwanted: Boolean): String {
        val current = parse(text)
        val ids = if (unwanted) (current.unwanted + pluginId).distinct() else current.unwanted - pluginId
        val value = JsonArray(ids.map(::JsonPrimitive))
        val base = text?.takeIf { IdeConfigParser.parseObject(it) != null } ?: "{}"
        return JsoncEdit.set(base, listOf(UNWANTED), value) ?: """{ "$UNWANTED": $value }"""
    }
}
