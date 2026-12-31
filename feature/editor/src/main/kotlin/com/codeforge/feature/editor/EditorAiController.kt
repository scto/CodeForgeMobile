// Modul: :feature:editor
package com.codeforge.feature.editor

import androidx.lifecycle.ViewModel
import com.codeforge.core.domain.repository.FileSystemRepository
import com.codeforge.core.domain.repository.LspClientRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * KI-Assistent des Editors (aus `EditorViewModel` herausgelöst): Einstellungen beobachten, Schnellaktionen,
 * Prompt mit Kontext streamen, vorgeschlagene Änderungen übernehmen (mit Sicherung), Verlauf.
 */
@Suppress("LongParameterList")
internal class EditorAiController(
    private val scope: CoroutineScope,
    private val uiStateFlow: MutableStateFlow<EditorUiState>,
    private val effects: MutableSharedFlow<EditorUiEffect>,
    private val projectRoot: StateFlow<String?>,
    private val aiRepository: com.codeforge.core.domain.repository.AiRepository?,
    private val aiProvider: com.codeforge.core.domain.ai.AiProvider?,
    private val fileSystemRepository: FileSystemRepository,
    private val lspClient: LspClientRepository,
    // Übernimmt geänderten Text in den Puffer der aktiven Datei (ViewModel).
    private val updateBuffer: (String) -> Unit,
) {
    private var aiStreamJob: Job? = null
    private val aiFileBackups = mutableMapOf<String, String>()

    fun observeAiSettings() {
        val repo = aiRepository ?: return
        scope.launch {
            repo.getAiOptions().collect { opts ->
                uiStateFlow.update { it.copy(aiChatOptions = opts) }
            }
        }
        scope.launch {
            repo.getPrivacyPolicy().collect { pol ->
                uiStateFlow.update { it.copy(aiPrivacyPolicy = pol) }
            }
        }
        scope.launch {
            repo.getDailyLimit().collect { lim ->
                uiStateFlow.update { it.copy(aiDailyLimit = lim) }
            }
        }
        scope.launch {
            repo.getTodayRequestCount().collect { cnt ->
                uiStateFlow.update { it.copy(aiTodayRequestCount = cnt) }
            }
        }
        scope.launch {
            projectRoot.filterNotNull().distinctUntilChanged().flatMapLatest { root ->
                repo.getHistory(root)
            }.collect { hist ->
                uiStateFlow.update { it.copy(aiHistory = hist) }
            }
        }
    }

    fun triggerAiQuickAction(action: com.codeforge.feature.editor.ui.AiQuickActionType, selectedText: String?, cursorLine: Int?) {
        uiStateFlow.update { it.copy(isAiQuickActionsOpen = false, isAiAssistantOpen = true) }
        val active = uiStateFlow.value.activeFile
        val fileName = active?.path?.substringAfterLast('/') ?: "Code"

        val prompt = when (action) {
            com.codeforge.feature.editor.ui.AiQuickActionType.EXPLAIN -> {
                if (!selectedText.isNullOrBlank()) {
                    "Erkläre den folgenden Code-Abschnitt in $fileName verständlich und präzise:\n```\n$selectedText\n```"
                } else {
                    "Erkläre die Datei $fileName und ihren Aufbau."
                }
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.FIX_ERROR -> {
                val diagnostics = uiStateFlow.value.activeDiagnostics
                val diagInfo = diagnostics.joinToString("\n") { d ->
                    "[Zeile ${d.range.start.line + 1}] ${d.message}"
                }
                "Analysiere und behebe folgende Fehler in $fileName:\n$diagInfo\nGib den korrigierten Code bzw. ein Unified Diff an."
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.WRITE_TESTS -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Schreibe aussagekräftige Unit-Tests (JUnit 4/Kotlin) für folgenden Code in $fileName:\n```\n$targetCode\n```"
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.REWRITE -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Überarbeite und verbessere folgenden Code in $fileName (Lesbarkeit, Idiomatik, Performance):\n```\n$targetCode\n```"
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.GENERATE_KDOC -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Erstelle vollständige KDoc-/JavaDoc-Kommentare für alle Funktionen und Klassen in:\n```\n$targetCode\n```"
            }
        }
        sendAiPrompt(prompt, selectedText)
    }

    fun sendAiPrompt(prompt: String, selectedText: String?) {
        val state = uiStateFlow.value

        if (state.aiPrivacyPolicy == com.codeforge.core.domain.ai.AiPrivacyPolicy.ALWAYS_ASK) {
            uiStateFlow.update { it.copy(isAiPrivacyWarningVisible = true, pendingAiPrompt = prompt) }
            return
        }

        if (state.aiDailyLimit > 0 && state.aiTodayRequestCount >= state.aiDailyLimit) {
            uiStateFlow.update { it.copy(isAiDailyLimitWarningVisible = true, pendingAiPrompt = prompt) }
            return
        }

        executeAiPrompt(prompt, selectedText)
    }

    fun executeAiPrompt(prompt: String, selectedText: String?) {
        val provider = aiProvider
        if (provider == null) {
            scope.launch {
                effects.emit(EditorUiEffect.ShowSnackbar("KI-Anbieter nicht verfügbar"))
            }
            return
        }

        val prepContext = assembleContext(selectedText)
        val fullPromptWithContext = buildString {
            if (prepContext.fullPrompt.isNotBlank()) {
                append("=== KONTEXT ===\n")
                append(prepContext.fullPrompt)
                append("\n=== ANFRAGE ===\n")
            }
            append(prompt)
        }

        val userMsg = com.codeforge.core.domain.ai.AiChatMessage(
            id = java.util.UUID.randomUUID().toString(),
            role = com.codeforge.core.domain.ai.AiRole.USER,
            content = prompt
        )

        val currentHistory = uiStateFlow.value.aiHistory.toMutableList()
        currentHistory.add(userMsg)

        uiStateFlow.update {
            it.copy(
                aiHistory = currentHistory,
                isAiStreaming = true,
                aiStreamingText = "",
                aiPreparedContext = prepContext
            )
        }

        val systemMsg = com.codeforge.core.domain.ai.AiChatMessage(
            id = "system",
            role = com.codeforge.core.domain.ai.AiRole.SYSTEM,
            content = "Du bist ein erfahrener KI-Programmierassistent in CodeForge Mobile. " +
                "Antworte präzise auf Deutsch oder Englisch passend zur Nutzeranfrage. " +
                "Änderungsvorschläge immer als Markdown-Code-Block mit Dateipfad z. B. `// file: path/to/File.kt` oder als Unified Diff mit `--- a/...` und `+++ b/...` formatieren."
        )

        val messagesToSend = listOf(systemMsg) + currentHistory.dropLast(1) + userMsg.copy(content = fullPromptWithContext)

        aiStreamJob?.cancel()
        aiStreamJob = scope.launch {
            val textBuilder = StringBuilder()
            var lastUsage: com.codeforge.core.domain.ai.AiUsage? = null

            try {
                provider.streamChat(messagesToSend, uiStateFlow.value.aiChatOptions).collect { event ->
                    when (event) {
                        is com.codeforge.core.domain.ai.AiEvent.TextDelta -> {
                            textBuilder.append(event.text)
                            uiStateFlow.update { it.copy(aiStreamingText = textBuilder.toString()) }
                        }
                        is com.codeforge.core.domain.ai.AiEvent.Usage -> {
                            lastUsage = com.codeforge.core.domain.ai.AiUsage(event.promptTokens, event.completionTokens, event.totalTokens)
                            uiStateFlow.update { it.copy(aiTokensUsage = lastUsage) }
                        }
                        is com.codeforge.core.domain.ai.AiEvent.Error -> {
                            effects.emit(EditorUiEffect.ShowSnackbar(event.message))
                        }
                        com.codeforge.core.domain.ai.AiEvent.Done -> Unit
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // stream cancelled
            } catch (e: Exception) {
                effects.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.ai_error_generic, e.message.orEmpty())))
            } finally {
                val fullResponse = textBuilder.toString()
                uiStateFlow.update { it.copy(isAiStreaming = false) }

                if (fullResponse.isNotBlank()) {
                    val activePath = uiStateFlow.value.activeFile?.path
                    val activeContent = uiStateFlow.value.activeFile?.content
                    val proposedChanges = com.codeforge.core.domain.ai.AiPatchParser.parseProposedChanges(
                        fullResponse,
                        activePath,
                        activeContent
                    )

                    val assistantMsg = com.codeforge.core.domain.ai.AiChatMessage(
                        id = java.util.UUID.randomUUID().toString(),
                        role = com.codeforge.core.domain.ai.AiRole.ASSISTANT,
                        content = fullResponse,
                        usage = lastUsage,
                        proposedChanges = proposedChanges
                    )
                    val updatedList = uiStateFlow.value.aiHistory.toMutableList().apply { add(assistantMsg) }
                    uiStateFlow.update {
                        it.copy(
                            aiHistory = updatedList,
                            aiProposedDiff = proposedChanges.firstOrNull()
                        )
                    }

                    val root = projectRoot.value ?: "default"
                    aiRepository?.saveHistory(root, updatedList)
                    aiRepository?.incrementTodayRequestCount()
                }
            }
        }
    }

    fun stopAiStream() {
        aiStreamJob?.cancel()
        uiStateFlow.update { it.copy(isAiStreaming = false) }
    }

    fun clearAiHistory() {
        val root = projectRoot.value ?: "default"
        scope.launch {
            aiRepository?.clearHistory(root)
            uiStateFlow.update { it.copy(aiHistory = emptyList(), aiProposedDiff = null) }
            effects.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.ai_history_cleared)))
        }
    }

    fun acceptAiProposedChange(change: com.codeforge.core.domain.ai.AiProposedChange, forceOverwrite: Boolean) {
        val active = uiStateFlow.value.openFiles.firstOrNull { it.path == change.filePath }
        val currentContent = active?.content ?: try {
            File(change.filePath).takeIf { it.exists() }?.readText()
        } catch (_: Exception) {
            null
        }

        if (!forceOverwrite && currentContent != null && change.originalContent.isNotBlank() && currentContent != change.originalContent) {
            uiStateFlow.update { it.copy(aiFileConflictChange = change) }
            return
        }

        scope.launch {
            currentContent?.let { aiFileBackups[change.filePath] = it }

            fileSystemRepository.writeFile(change.filePath, change.proposedContent)
                .onSuccess {
                    if (active != null) {
                        updateBuffer(change.proposedContent)
                    }
                    uiStateFlow.update {
                        it.copy(
                            aiProposedDiff = null,
                            aiFileConflictChange = null
                        )
                    }
                    effects.emit(
                        EditorUiEffect.ShowSnackbar(
                            message = Res.string(R.string.ai_code_applied_success, change.filePath.substringAfterLast('/')),
                            actionLabel = Res.string(R.string.editor_rueckgaengig),
                            onAction = {
                                val backup = aiFileBackups[change.filePath]
                                if (backup != null) {
                                    scope.launch {
                                        fileSystemRepository.writeFile(change.filePath, backup)
                                        if (active != null) updateBuffer(backup)
                                    }
                                }
                            }
                        )
                    )
                }
                .onFailure { err ->
                    effects.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_speichern_fehlgeschlagen, err.message.orEmpty())))
                }
        }
    }

    fun assembleContext(selectedText: String?): com.codeforge.core.domain.ai.AiPreparedContext {
        val state = uiStateFlow.value
        val items = mutableListOf<com.codeforge.core.domain.ai.AiContextItem>()
        var totalRedacted = 0

        // Current file
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.CURRENT_FILE)) {
            state.activeFile?.let { file ->
                if (!com.codeforge.core.domain.ai.AiSanitizer.isPathExcluded(file.path)) {
                    val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(file.content)
                    totalRedacted += count
                    items.add(
                        com.codeforge.core.domain.ai.AiContextItem(
                            source = com.codeforge.core.domain.ai.AiContextSource.CURRENT_FILE,
                            title = file.path.substringAfterLast('/'),
                            content = sanitized,
                            path = file.path,
                            isRedacted = count > 0,
                            redactedSecretsCount = count
                        )
                    )
                }
            }
        }

        // Selection
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.SELECTION) && !selectedText.isNullOrBlank()) {
            val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(selectedText)
            totalRedacted += count
            items.add(
                com.codeforge.core.domain.ai.AiContextItem(
                    source = com.codeforge.core.domain.ai.AiContextSource.SELECTION,
                    title = state.activeFile?.path?.substringAfterLast('/') ?: "",
                    content = sanitized,
                    path = state.activeFile?.path,
                    isRedacted = count > 0,
                    redactedSecretsCount = count
                )
            )
        }

        // Open files
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.OPEN_FILES)) {
            for (file in state.openFiles) {
                if (file.path != state.activeFile?.path && !com.codeforge.core.domain.ai.AiSanitizer.isPathExcluded(file.path)) {
                    val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(file.content)
                    totalRedacted += count
                    items.add(
                        com.codeforge.core.domain.ai.AiContextItem(
                            source = com.codeforge.core.domain.ai.AiContextSource.OPEN_FILES,
                            title = file.path.substringAfterLast('/'),
                            content = sanitized,
                            path = file.path,
                            isRedacted = count > 0,
                            redactedSecretsCount = count
                        )
                    )
                }
            }
        }

        // LSP Diagnostics
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.LSP_DIAGNOSTICS) && state.activeDiagnostics.isNotEmpty()) {
            val diagText = state.activeDiagnostics.joinToString("\n") { d ->
                "[Zeile ${d.range.start.line + 1}, Severity: ${d.severity}] ${d.message}"
            }
            val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(diagText)
            totalRedacted += count
            items.add(
                com.codeforge.core.domain.ai.AiContextItem(
                    source = com.codeforge.core.domain.ai.AiContextSource.LSP_DIAGNOSTICS,
                    title = "",
                    content = sanitized,
                    isRedacted = count > 0,
                    redactedSecretsCount = count
                )
            )
        }

        val combinedText = buildString {
            for (item in items) {
                append("--- Kontext: ${item.title} (${item.source.name}) ---\n")
                append(item.content)
                append("\n\n")
            }
        }

        val (truncatedText, isTruncated) = com.codeforge.core.domain.ai.AiSanitizer.truncateWithNotice(combinedText, 40_000)

        return com.codeforge.core.domain.ai.AiPreparedContext(
            items = items,
            fullPrompt = truncatedText,
            totalCharacters = truncatedText.length,
            isTruncated = isTruncated,
            redactedCount = totalRedacted
        )
    }

    /** Testet die Verbindung mit den KI-Optionen. */
}
