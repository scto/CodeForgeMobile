/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 *
 * Berechtigungen für Werkzeugaufrufe des Agenten.
 */
package com.codeforge.libs.agent

import kotlinx.serialization.json.JsonObject

/** Wie der Agent mit schreibenden Werkzeugen umgeht. */
enum class PermissionMode {
    /** Jede Änderung/Ausführung wird einzeln beim Nutzer erfragt. */
    ASK_EACH,

    /** Änderungen und Ausführungen sind ohne Rückfrage erlaubt (rückgängig machbar über Checkpoints). */
    AUTO_ACCEPT,

    /** Nur lesen: schreibende Werkzeuge werden abgelehnt, der Agent soll einen Plan vorlegen. */
    PLAN_ONLY,
}

/** Feste Regel des Nutzers für ein einzelnes Werkzeug; überstimmt den [PermissionMode]. */
enum class ToolRule {
    /** Ohne Rückfrage ausführen (im Plan-Modus bleiben schreibende Werkzeuge trotzdem gesperrt). */
    ALLOW,

    /** Immer nachfragen, auch bei lesenden Werkzeugen und im Modus [PermissionMode.AUTO_ACCEPT]. */
    ASK,

    /** Nie ausführen. */
    DENY,
}

/** Freigabeanfrage an den Nutzer. */
data class ApprovalRequest(
    val toolName: String,
    val kind: ToolKind,
    val summary: String,
    val arguments: JsonObject,
    val preview: String? = null,
)

/** Fragt den Nutzer; `true` = erlaubt. Läuft suspendierend, bis die Antwort da ist. */
fun interface ToolApprover {
    /** Holt die Entscheidung für [request]. */
    suspend fun approve(request: ApprovalRequest): Boolean
}

/** Ergebnis der Berechtigungsprüfung. */
sealed interface PolicyVerdict {
    /** Aufruf erlaubt. */
    data object Allowed : PolicyVerdict

    /** Aufruf abgelehnt; [reason] geht an das Modell. */
    data class Denied(val reason: String) : PolicyVerdict
}

/**
 * Entscheidet, ob ein Werkzeugaufruf laufen darf. Lesende Werkzeuge sind immer erlaubt.
 *
 * @param initialMode Startmodus; später über [mode] änderbar (z. B. durch einen Schalter im Chat).
 * @param approver Rückfrage im Modus [PermissionMode.ASK_EACH]; ohne Angabe wird alles Schreibende abgelehnt.
 */
class AgentPermissionPolicy(
    initialMode: PermissionMode = PermissionMode.ASK_EACH,
    private val approver: ToolApprover = ToolApprover { false },
) {
    /** Aktueller Modus. */
    @Volatile
    var mode: PermissionMode = initialMode

    /** Regeln je Werkzeugname (siehe [ToolRule]); Werkzeuge ohne Eintrag folgen dem [mode]. */
    @Volatile
    var rules: Map<String, ToolRule> = emptyMap()

    /** Prüft den Aufruf von [tool] mit [arguments]. */
    suspend fun check(tool: AgentTool, arguments: JsonObject): PolicyVerdict {
        val planBlocked = mode == PermissionMode.PLAN_ONLY && tool.kind != ToolKind.READ
        return when (rules[tool.name]) {
            ToolRule.DENY -> PolicyVerdict.Denied("'${tool.name}' ist vom Nutzer gesperrt. Arbeite ohne dieses Werkzeug weiter.")
            ToolRule.ASK -> if (planBlocked) planDenied(tool) else ask(tool, arguments)
            ToolRule.ALLOW -> if (planBlocked) planDenied(tool) else PolicyVerdict.Allowed
            null -> byMode(tool, arguments)
        }
    }

    private suspend fun byMode(tool: AgentTool, arguments: JsonObject): PolicyVerdict = when {
        tool.kind == ToolKind.READ || mode == PermissionMode.AUTO_ACCEPT -> PolicyVerdict.Allowed
        mode == PermissionMode.PLAN_ONLY -> planDenied(tool)
        else -> ask(tool, arguments)
    }

    private fun planDenied(tool: AgentTool) =
        PolicyVerdict.Denied("Plan-Modus: '${tool.name}' ist nicht erlaubt. Beschreibe stattdessen, was du ändern würdest.")

    private suspend fun ask(tool: AgentTool, arguments: JsonObject): PolicyVerdict {
        val request = ApprovalRequest(
            tool.name, tool.kind, tool.describeCall(arguments), arguments, runCatching { tool.preview(arguments) }.getOrNull(),
        )
        return if (approver.approve(request)) {
            PolicyVerdict.Allowed
        } else {
            PolicyVerdict.Denied("Der Nutzer hat '${tool.name}' abgelehnt. Frage nach, wie du vorgehen sollst.")
        }
    }
}

/**
 * Was ein Aufruf eines Werkzeugs der Art [kind] im Modus [mode] mit der Regel [rule] bewirkt, wie in
 * [AgentPermissionPolicy.check]: [ToolRule.ALLOW] läuft ohne Rückfrage, [ToolRule.ASK] fragt, [ToolRule.DENY] wird abgelehnt.
 */
fun effectiveToolRule(kind: ToolKind, mode: PermissionMode, rule: ToolRule?): ToolRule {
    val planBlocked = mode == PermissionMode.PLAN_ONLY && kind != ToolKind.READ
    return when {
        rule == ToolRule.DENY || planBlocked -> ToolRule.DENY
        rule != null -> rule
        kind == ToolKind.READ || mode == PermissionMode.AUTO_ACCEPT -> ToolRule.ALLOW
        else -> ToolRule.ASK
    }
}
