// Modul: :core:domain
package com.codeforge.core.domain.model

/** Position in einem Dokument (nullbasierte Zeile und Zeichen). */
data class LspPosition(val line: Int, val character: Int)

/** Bereich zwischen zwei Positionen. */
data class LspRange(val start: LspPosition, val end: LspPosition)

/** Schweregrad einer Diagnose. */
enum class DiagnosticSeverity { ERROR, WARNING, INFORMATION, HINT }

/** Diagnose des Language-Servers (Bereich, Schweregrad, Text). */
data class LspDiagnostic(
    val range: LspRange,
    val severity: DiagnosticSeverity,
    val message: String,
    val source: String? = null
)

/** Ein Vorschlag der Code-Vervollständigung. */
data class LspCompletionItem(
    val label: String,
    val detail: String? = null,
    val insertText: String = label
)

/** Hover-Information mit optionalem Bereich. */
data class LspHoverInfo(val contents: String, val range: LspRange? = null)

/** Eine Signatur aus `textDocument/signatureHelp`; [parameters] sind die Parameter-Labels in Reihenfolge. */
data class LspSignature(
    val label: String,
    val documentation: String = "",
    val parameters: List<String> = emptyList(),
    val activeParameter: Int? = null
)

/** Signaturhilfe für einen Funktionsaufruf. */
data class LspSignatureHelp(
    val signatures: List<LspSignature>,
    val activeSignature: Int = 0,
    val activeParameter: Int = 0
)

/** Zustand eines Language-Servers. */
enum class LspServerState { STOPPED, STARTING, RUNNING, FAILED, ERROR }

/** Art eines Symbols (Werte nach LSP-Spezifikation). */
enum class LspSymbolKind(val value: Int) {
    FILE(1),
    MODULE(2),
    NAMESPACE(3),
    PACKAGE(4),
    CLASS(5),
    METHOD(6),
    PROPERTY(7),
    FIELD(8),
    CONSTRUCTOR(9),
    ENUM(10),
    INTERFACE(11),
    FUNCTION(12),
    VARIABLE(13),
    CONSTANT(14),
    STRING(15),
    NUMBER(16),
    BOOLEAN(17),
    ARRAY(18),
    OBJECT(19),
    KEY(20),
    NULL(21),
    ENUM_MEMBER(22),
    STRUCT(23),
    EVENT(24),
    OPERATOR(25),
    TYPE_PARAMETER(26);

    companion object {
        /** Liefert die Symbolart zum LSP-Zahlenwert. */
        fun fromValue(value: Int): LspSymbolKind =
            entries.firstOrNull { it.value == value } ?: VARIABLE
    }
}

/** Symbol eines Dokuments (hierarchisch). */
data class LspDocumentSymbol(
    val name: String,
    val detail: String? = null,
    val kind: LspSymbolKind,
    val range: LspRange,
    val selectionRange: LspRange,
    val children: List<LspDocumentSymbol> = emptyList()
)

/** Ort in einer Datei (URI und Bereich). */
data class LspLocation(val uri: String, val range: LspRange)

/** Vorkommen eines Symbols im Dokument (`textDocument/documentHighlight`); [write] = schreibender Zugriff. */
data class LspDocumentHighlight(val range: LspRange, val write: Boolean = false)

/**
 * Code-Lens (`textDocument/codeLens`): antippbarer Hinweis an [range], z. B. „3 references“. [command] und
 * [argumentsJson] (JSON-Array als Text) gehen beim Antippen an `workspace/executeCommand`, sofern der Editor den
 * Befehl nicht selbst kennt (Verwendungen anzeigen).
 */
data class LspCodeLens(val range: LspRange, val title: String, val command: String?, val argumentsJson: String? = null)

/** Link im Dokument (`textDocument/documentLink`), [target] = URI (Datei oder Web) bzw. `null`, wenn unbekannt. */
data class LspDocumentLink(val range: LspRange, val target: String?, val tooltip: String? = null)

/** Bereiche, die gemeinsam bearbeitet werden (`textDocument/linkedEditingRange`), z. B. Start- und End-Tag. */
data class LspLinkedEditing(val ranges: List<LspRange>, val wordPattern: String? = null)

/** Textänderung: [range] wird durch [newText] ersetzt. */
data class LspTextEdit(val range: LspRange, val newText: String)

/** Änderungen an einem Dokument. */
data class LspTextDocumentEdit(
    val uri: String,
    val version: Int? = null,
    val edits: List<LspTextEdit>
)

/** Dateioperation eines Workspace-Edits. */
sealed interface LspFileOperation {
    /** Datei anlegen. */
    data class CreateFile(
        val uri: String,
        val overwrite: Boolean = false,
        val ignoreIfExists: Boolean = false
    ) : LspFileOperation

    /** Datei umbenennen oder verschieben. */
    data class RenameFile(
        val oldUri: String,
        val newUri: String,
        val overwrite: Boolean = false,
        val ignoreIfExists: Boolean = false
    ) : LspFileOperation

    /** Datei löschen. */
    data class DeleteFile(
        val uri: String,
        val recursive: Boolean = false,
        val ignoreIfNotExists: Boolean = false
    ) : LspFileOperation
}

/** Einzelne Änderung eines Workspace-Edits: Textänderung oder Dateioperation. */
sealed interface LspDocumentChange {
    /** Textänderung an einem Dokument. */
    data class DocumentEdit(val edit: LspTextDocumentEdit) : LspDocumentChange
    /** Dateioperation. */
    data class FileOp(val operation: LspFileOperation) : LspDocumentChange
}

/** Änderungen über mehrere Dateien (z. B. Rename, Code-Action). */
data class LspWorkspaceEdit(
    val changes: Map<String, List<LspTextEdit>> = emptyMap(),
    val documentChanges: List<LspDocumentChange> = emptyList()
) {
    /** Aggregiert alle TextEdits gruppiert nach URI / Pfad. */
    fun allTextEdits(): Map<String, List<LspTextEdit>> {
        val result = mutableMapOf<String, MutableList<LspTextEdit>>()
        for ((uri, edits) in changes) {
            result.getOrPut(uri) { mutableListOf() }.addAll(edits)
        }
        for (docChange in documentChanges) {
            if (docChange is LspDocumentChange.DocumentEdit) {
                result.getOrPut(docChange.edit.uri) { mutableListOf() }.addAll(docChange.edit.edits)
            }
        }
        return result
    }

    /** Alle Dateioperationen des Edits in Reihenfolge. */
    val allFileOperations: List<LspFileOperation>
        get() = documentChanges.mapNotNull { (it as? LspDocumentChange.FileOp)?.operation }
}

/** Ein vom Server angebotener Befehl. */
data class LspCommand(
    val title: String,
    val command: String,
    val arguments: List<Any?> = emptyList()
)

/** Code-Action (Quick-Fix/Refactoring) mit Edit und/oder Befehl. */
data class LspCodeAction(
    val title: String,
    val kind: String? = null,
    val diagnostics: List<LspDiagnostic> = emptyList(),
    val isPreferred: Boolean = false,
    val edit: LspWorkspaceEdit? = null,
    val command: LspCommand? = null
)

/** Ergebnis der Rename-Vorbereitung: veränderbarer Bereich und Platzhalter. */
data class LspPrepareRenameResult(
    val range: LspRange,
    val placeholder: String
)

/** Art eines Faltungsbereichs (`FoldingRangeKind`). */
enum class LspFoldingKind { COMMENT, IMPORTS, REGION }

/** `textDocument/foldingRange`: Zeilen 0-basiert, [endLine] ist die letzte noch gefaltete Zeile. */
data class LspFoldingRange(
    val startLine: Int,
    val endLine: Int,
    val startCharacter: Int? = null,
    val endCharacter: Int? = null,
    val kind: LspFoldingKind? = null,
    val collapsedText: String? = null
)

/** Art eines Inlay-Hints: Typ und Parameter vom Sprachserver, Ressourcenwert aus dem Projekt (wie Android Studio). */
enum class LspInlayHintKind { TYPE, PARAMETER, RESOURCE }

/** Teil einer Inlay-Hint-Beschriftung (`InlayHintLabelPart`): eigener Tooltip, Ziel ([location]) und Befehl. */
data class LspInlayHintPart(
    val value: String,
    val tooltip: String? = null,
    val location: LspLocation? = null,
    val command: LspCommand? = null,
)

/** `textDocument/inlayHint`: [label] ist bereits aus Label-Teilen zusammengesetzt; Padding wie im Protokoll. */
data class LspInlayHint(
    val position: LspPosition,
    val label: String,
    val kind: LspInlayHintKind? = null,
    val tooltip: String? = null,
    val paddingLeft: Boolean = false,
    val paddingRight: Boolean = false,
    /** Beschriftungsteile mit Ziel/Tooltip; leer, wenn der Server einen reinen Text liefert. */
    val parts: List<LspInlayHintPart> = emptyList(),
    /** Änderungen beim Übernehmen des Hinweises (z. B. Typ ausschreiben). */
    val textEdits: List<LspTextEdit> = emptyList(),
    /** Ursprüngliches JSON des Hinweises für `inlayHint/resolve`; `null` bei eigenen Hinweisen. */
    val raw: String? = null,
) {
    /** Erstes Ziel aus den Beschriftungsteilen (Sprung zur Definition). */
    val location: LspLocation? get() = parts.firstNotNullOfOrNull { it.location }

    /** Anzeigetext inklusive Leerzeichen-Padding. */
    val displayText: String
        get() = buildString {
            if (paddingLeft) append(' ')
            append(label)
            if (paddingRight) append(' ')
        }
}

/** Fähigkeiten, die ein Server beim Start meldet. */
data class LspServerCapabilities(
    val codeActionProvider: Boolean = false,
    val renameProvider: Boolean = false,
    val documentSymbolProvider: Boolean = false,
    val definitionProvider: Boolean = false,
    val referencesProvider: Boolean = false,
    val executeCommandProvider: Boolean = false,
    val formattingProvider: Boolean = false,
    val rangeFormattingProvider: Boolean = false,
    val hoverProvider: Boolean = false,
    val completionProvider: Boolean = false,
    val typeDefinitionProvider: Boolean = false,
    val implementationProvider: Boolean = false,
    val signatureHelpProvider: Boolean = false,
    val foldingRangeProvider: Boolean = false,
    val inlayHintProvider: Boolean = false,
    /** `inlayHintProvider.resolveProvider`: Tooltip, Ziele und Änderungen werden erst beim Antippen nachgeladen. */
    val inlayHintResolveProvider: Boolean = false,
    /** Vom Server gemeldete Befehle (`executeCommandProvider.commands`) – Quelle der Server-Befehle der Befehlspalette. */
    val executeCommands: List<String> = emptyList(),
    /** Unterstützte Code-Action-Arten (`codeActionProvider.codeActionKinds`); leer = unbekannt. */
    val codeActionKinds: List<String> = emptyList(),
    /** `workspace.fileOperations.willRename`: Server liefert Folgeänderungen (z. B. `package`/`import`) vor dem Umbenennen. */
    val willRenameFiles: Boolean = false,
    /** `workspace.fileOperations.didRename`: Server möchte über erfolgte Umbenennungen informiert werden. */
    val didRenameFiles: Boolean = false,
    /** `diagnosticProvider` (LSP 3.17): Server liefert Diagnosen nur auf Anfrage (`textDocument/diagnostic`). */
    val diagnosticProvider: Boolean = false,
    /** `documentHighlightProvider`: Vorkommen des Symbols unter dem Cursor. */
    val documentHighlightProvider: Boolean = false,
    /** `codeLensProvider`: antippbare Hinweise an Zeilen (Verwendungen, Tests ausführen …). */
    val codeLensProvider: Boolean = false,
    /** `codeLensProvider.resolveProvider`: Titel/Befehl kommen erst über `codeLens/resolve`. */
    val codeLensResolve: Boolean = false,
    /** `documentLinkProvider`: Links im Dokument (Dateien, URLs, Schemata). */
    val documentLinkProvider: Boolean = false,
    /** `linkedEditingRangeProvider`: Start- und End-Tag gemeinsam bearbeiten. */
    val linkedEditingRangeProvider: Boolean = false,
    /** `callHierarchyProvider`: Aufrufer und Aufgerufene einer Funktion. */
    val callHierarchyProvider: Boolean = false,
    /** `semanticTokensProvider.full`: Färbung nach Bedeutung für das ganze Dokument. */
    val semanticTokensProvider: Boolean = false,
    /** Legende der Token-Arten (`legend.tokenTypes`), Index = Wert im Datenstrom. */
    val semanticTokenTypes: List<String> = emptyList(),
    /** Legende der Modifikatoren (`legend.tokenModifiers`), Bit i = Eintrag i. */
    val semanticTokenModifiers: List<String> = emptyList(),
)

/** `true`, wenn der Server Code-Actions der Art [kind] (oder einer Unter-/Oberart) anbietet bzw. keine Arten meldet. */
fun LspServerCapabilities.supportsCodeActionKind(kind: String): Boolean =
    codeActionProvider &&
        (codeActionKinds.isEmpty() || codeActionKinds.any { it == kind || it.startsWith("$kind.") || kind.startsWith("$it.") })

/** Umbenennen oder Verschieben einer Datei bzw. eines Ordners (absolute Pfade). */
data class LspFileRename(val oldPath: String, val newPath: String)

/**
 * Ein dekodiertes Semantic Token (`textDocument/semanticTokens/full`): Bereich innerhalb einer Zeile (Spalten in
 * UTF-16 wie im LSP), Art aus der Legende des Servers (`class`, `parameter`, `property` …) und Modifikatoren.
 */
data class LspSemanticToken(
    val line: Int,
    val start: Int,
    val length: Int,
    val type: String,
    val modifiers: Set<String> = emptySet(),
)

/** Dekodiert den relativen Datenstrom von `semanticTokens/full` (je 5 Zahlen pro Token) mit der Legende. */
object SemanticTokenDecoder {
    private const val STRIDE = 5

    /** Unbekannte Arten werden übersprungen; ein unvollständiger Rest am Ende ebenso. */
    fun decode(data: IntArray, types: List<String>, modifiers: List<String>): List<LspSemanticToken> {
        val out = ArrayList<LspSemanticToken>(data.size / STRIDE)
        var line = 0
        var start = 0
        var i = 0
        while (i + STRIDE <= data.size) {
            val deltaLine = data[i]
            line += deltaLine
            start = if (deltaLine == 0) start + data[i + 1] else data[i + 1]
            val type = types.getOrNull(data[i + 3])
            if (type != null && data[i + 2] > 0) {
                out += LspSemanticToken(line, start, data[i + 2], type, modifierSet(data[i + 4], modifiers))
            }
            i += STRIDE
        }
        return out
    }

    private fun modifierSet(bits: Int, names: List<String>): Set<String> {
        if (bits == 0) return emptySet()
        return names.indices.filter { bits and (1 shl it) != 0 }.mapTo(HashSet()) { names[it] }
    }
}

/**
 * Eintrag der Aufrufhierarchie (`CallHierarchyItem`): Funktion/Methode mit Datei und Bereichen. [raw] ist das JSON des
 * Servers und geht unverändert an `callHierarchy/incomingCalls`/`outgoingCalls` zurück.
 */
data class LspCallHierarchyItem(
    val name: String,
    val detail: String?,
    val path: String,
    val range: LspRange,
    val selectionRange: LspRange,
    val raw: String,
)

/** Ein Aufruf in der Hierarchie: [item] ruft bzw. wird gerufen, [fromRanges] = Stellen des Aufrufs. */
data class LspCallHierarchyCall(val item: LspCallHierarchyItem, val fromRanges: List<LspRange>)
