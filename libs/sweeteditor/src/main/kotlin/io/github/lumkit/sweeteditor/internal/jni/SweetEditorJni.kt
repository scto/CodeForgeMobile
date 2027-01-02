package io.github.lumkit.sweeteditor.internal.jni

import io.github.lumkit.sweeteditor.core.HostTextMeasurer
import io.github.lumkit.sweeteditor.internal.NativeLibraryLoader

internal object SweetEditorJni {
    init {
        NativeLibraryLoader.loadComposeJni()
    }

    @JvmStatic external fun createDocumentFromUtf8(utf8: ByteArray): Long
    @JvmStatic external fun freeDocument(handle: Long)
    @JvmStatic external fun getDocumentUtf8(handle: Long): ByteArray
    @JvmStatic external fun getDocumentLineCount(handle: Long): Int
    @JvmStatic external fun createEditor(measurer: HostTextMeasurer, options: ByteArray): Long
    @JvmStatic external fun freeEditor(handle: Long)
    @JvmStatic external fun editorSetDocument(editor: Long, document: Long): ByteArray?
    @JvmStatic external fun editorSetViewport(editor: Long, width: Int, height: Int): ByteArray?
    @JvmStatic external fun editorOnFontMetricsChanged(editor: Long): ByteArray?
    @JvmStatic external fun editorBuildRenderModel(editor: Long): ByteArray?
    @JvmStatic external fun editorHandleGestureEvent(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorHandleKeyEvent(
        editor: Long,
        keyCode: Int,
        text: ByteArray?,
        modifiers: Int,
    ): ByteArray?
    @JvmStatic external fun editorSetKeyMap(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorUpdatePointerModifiers(editor: Long, modifiers: Int): ByteArray?
    @JvmStatic external fun editorTickAnimations(editor: Long): ByteArray?
    @JvmStatic external fun editorInsertText(editor: Long, text: ByteArray): ByteArray?
    @JvmStatic external fun editorReplaceText(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
        text: ByteArray,
    ): ByteArray?
    @JvmStatic external fun editorApplyTextEdits(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorDeleteText(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
    ): ByteArray?
    @JvmStatic external fun editorDeleteForward(editor: Long): ByteArray?
    @JvmStatic external fun editorBackspace(editor: Long): ByteArray?
    @JvmStatic external fun editorUndo(editor: Long): ByteArray?
    @JvmStatic external fun editorRedo(editor: Long): ByteArray?
    @JvmStatic external fun editorCanUndo(editor: Long): Boolean
    @JvmStatic external fun editorCanRedo(editor: Long): Boolean
    @JvmStatic external fun editorSetGutterSticky(editor: Long, sticky: Boolean): ByteArray?
    @JvmStatic external fun editorSetGutterVisible(editor: Long, visible: Boolean): ByteArray?
    @JvmStatic external fun editorSetWrapMode(editor: Long, mode: Int): ByteArray?
    @JvmStatic external fun editorSetTabSize(editor: Long, tabSize: Int): ByteArray?
    @JvmStatic external fun editorSetInsertSpaces(editor: Long, enabled: Boolean): ByteArray?
    @JvmStatic external fun editorSetBracketPairs(editor: Long, openChars: IntArray, closeChars: IntArray): ByteArray?
    @JvmStatic external fun editorSetAutoClosingPairs(editor: Long, openChars: IntArray, closeChars: IntArray): ByteArray?
    @JvmStatic external fun editorSetMatchedBrackets(
        editor: Long,
        openLine: Int,
        openColumn: Int,
        closeLine: Int,
        closeColumn: Int,
    ): ByteArray?
    @JvmStatic external fun editorClearMatchedBrackets(editor: Long): ByteArray?
    @JvmStatic external fun editorSetDiffChanges(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorComputeDiff(editor: Long, originalUtf8: ByteArray): ByteArray?
    @JvmStatic external fun editorSetBatchDiffLineSpans(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorClearDiff(editor: Long): ByteArray?
    @JvmStatic external fun editorInsertSnippet(editor: Long, snippetUtf8: ByteArray): ByteArray?
    @JvmStatic external fun editorStartLinkedEditing(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorIsInLinkedEditing(editor: Long): Boolean
    @JvmStatic external fun editorLinkedEditingNext(editor: Long): ByteArray?
    @JvmStatic external fun editorLinkedEditingPrev(editor: Long): ByteArray?
    @JvmStatic external fun editorCancelLinkedEditing(editor: Long): ByteArray?
    @JvmStatic external fun editorSetAutoIndentMode(editor: Long, mode: Int): ByteArray?
    @JvmStatic external fun editorSetBackspaceUnindent(editor: Long, enabled: Boolean): ByteArray?
    @JvmStatic external fun editorMoveLineUp(editor: Long): ByteArray?
    @JvmStatic external fun editorMoveLineDown(editor: Long): ByteArray?
    @JvmStatic external fun editorCopyLineUp(editor: Long): ByteArray?
    @JvmStatic external fun editorCopyLineDown(editor: Long): ByteArray?
    @JvmStatic external fun editorDeleteLine(editor: Long): ByteArray?
    @JvmStatic external fun editorInsertLineAbove(editor: Long): ByteArray?
    @JvmStatic external fun editorInsertLineBelow(editor: Long): ByteArray?
    @JvmStatic external fun editorSetScale(editor: Long, scale: Float): ByteArray?
    @JvmStatic external fun editorSetLineSpacing(editor: Long, add: Float, mult: Float): ByteArray?
    @JvmStatic external fun editorSetReadOnly(editor: Long, readOnly: Boolean): ByteArray?
    @JvmStatic external fun editorSetCurrentLineRenderMode(editor: Long, mode: Int): ByteArray?
    @JvmStatic external fun editorSetFoldArrowMode(editor: Long, mode: Int): ByteArray?
    @JvmStatic external fun editorSetRenderWhitespace(editor: Long, mode: Int): ByteArray?
    @JvmStatic external fun editorSetRenderLineBreaks(editor: Long, enabled: Boolean): ByteArray?
    @JvmStatic external fun editorSetEditorRenderColors(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorSetEditorRangeEffectStyles(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorSearch(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorFindNextSearchMatch(editor: Long): ByteArray?
    @JvmStatic external fun editorFindPreviousSearchMatch(editor: Long): ByteArray?
    @JvmStatic external fun editorReplaceCurrentSearchMatch(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorReplaceAllSearchMatches(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorClearSearch(editor: Long): ByteArray?
    @JvmStatic external fun editorGetSearchState(editor: Long): ByteArray?
    @JvmStatic external fun editorImeBeginSession(editor: Long, mutationModel: Int): ByteArray?
    @JvmStatic external fun editorImeEndSession(editor: Long, sessionId: Long): ByteArray?
    @JvmStatic external fun editorImeApplyCommands(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorImeGetState(editor: Long, sessionId: Long): ByteArray?
    @JvmStatic external fun editorImeGetContext(
        editor: Long,
        sessionId: Long,
        source: Int,
        startUtf16: Long,
        lengthUtf16: Long,
    ): ByteArray?
    @JvmStatic external fun editorGetCursorRect(editor: Long): FloatArray
    @JvmStatic external fun editorGetPositionRect(editor: Long, line: Int, column: Int): FloatArray
    @JvmStatic external fun editorGetVisibleLineRange(editor: Long): IntArray
    @JvmStatic external fun editorGetScrollMetrics(editor: Long): ByteArray?
    @JvmStatic external fun editorGetSelectedText(editor: Long): ByteArray
    @JvmStatic external fun editorGetCursorPosition(editor: Long): IntArray
    @JvmStatic external fun editorSetCursorPosition(editor: Long, line: Int, column: Int): ByteArray?
    @JvmStatic external fun editorSelectAll(editor: Long): ByteArray?
    @JvmStatic external fun editorSetSelection(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
    ): ByteArray?
    @JvmStatic external fun editorGetSelection(editor: Long): IntArray
    @JvmStatic external fun editorGetWordRangeAtCursor(editor: Long): IntArray
    @JvmStatic external fun editorGetWordAtCursor(editor: Long): ByteArray
    @JvmStatic external fun editorScrollToLine(editor: Long, line: Int, behavior: Int): ByteArray?
    @JvmStatic external fun editorGotoPosition(editor: Long, line: Int, column: Int): ByteArray?
    @JvmStatic external fun editorEnsureCursorVisible(editor: Long): ByteArray?
    @JvmStatic external fun editorSetScroll(editor: Long, scrollX: Float, scrollY: Float): ByteArray?
    @JvmStatic external fun editorDecorationOp(
        editor: Long,
        op: Int,
        payload: ByteArray?,
        a: Int,
        b: Int,
        c: Int,
        d: Int,
    ): ByteArray?
    @JvmStatic external fun editorGetLinkTargetAt(editor: Long, line: Int, column: Int): ByteArray
    @JvmStatic external fun editorSetFoldRegions(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorToggleFold(editor: Long, line: Int): ByteArray?
    @JvmStatic external fun editorFoldAt(editor: Long, line: Int): ByteArray?
    @JvmStatic external fun editorUnfoldAt(editor: Long, line: Int): ByteArray?
    @JvmStatic external fun editorFoldAll(editor: Long): ByteArray?
    @JvmStatic external fun editorUnfoldAll(editor: Long): ByteArray?
    @JvmStatic external fun editorIsLineVisible(editor: Long, line: Int): Boolean
    @JvmStatic external fun editorSetIndentGuides(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorSetBracketGuides(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorSetFlowGuides(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorSetSeparatorGuides(editor: Long, payload: ByteArray): ByteArray?
    @JvmStatic external fun editorClearGuides(editor: Long): ByteArray?
}

internal object NativeBridge {
    val isAvailable: Boolean = true

    fun createDocumentFromUtf8(utf8: ByteArray): Long = SweetEditorJni.createDocumentFromUtf8(utf8)
    fun freeDocument(handle: Long) = SweetEditorJni.freeDocument(handle)
    fun getDocumentUtf8(handle: Long): ByteArray = SweetEditorJni.getDocumentUtf8(handle)
    fun getDocumentLineCount(handle: Long): Int = SweetEditorJni.getDocumentLineCount(handle)
    fun createEditor(measurer: HostTextMeasurer, options: ByteArray): Long =
        SweetEditorJni.createEditor(measurer, options)
    fun freeEditor(handle: Long) = SweetEditorJni.freeEditor(handle)
    fun editorSetDocument(editor: Long, document: Long): ByteArray? =
        SweetEditorJni.editorSetDocument(editor, document)
    fun editorSetViewport(editor: Long, width: Int, height: Int): ByteArray? =
        SweetEditorJni.editorSetViewport(editor, width, height)
    fun editorOnFontMetricsChanged(editor: Long): ByteArray? =
        SweetEditorJni.editorOnFontMetricsChanged(editor)
    fun editorBuildRenderModel(editor: Long): ByteArray? = SweetEditorJni.editorBuildRenderModel(editor)
    fun editorHandleGestureEvent(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorHandleGestureEvent(editor, payload)
    fun editorHandleKeyEvent(editor: Long, keyCode: Int, text: ByteArray?, modifiers: Int): ByteArray? =
        SweetEditorJni.editorHandleKeyEvent(editor, keyCode, text, modifiers)
    fun editorSetKeyMap(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetKeyMap(editor, payload)
    fun editorUpdatePointerModifiers(editor: Long, modifiers: Int): ByteArray? =
        SweetEditorJni.editorUpdatePointerModifiers(editor, modifiers)
    fun editorTickAnimations(editor: Long): ByteArray? = SweetEditorJni.editorTickAnimations(editor)
    fun editorInsertText(editor: Long, text: ByteArray): ByteArray? =
        SweetEditorJni.editorInsertText(editor, text)
    fun editorReplaceText(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
        text: ByteArray,
    ): ByteArray? = SweetEditorJni.editorReplaceText(
        editor,
        startLine,
        startColumn,
        endLine,
        endColumn,
        text,
    )
    fun editorApplyTextEdits(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorApplyTextEdits(editor, payload)
    fun editorDeleteText(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
    ): ByteArray? = SweetEditorJni.editorDeleteText(editor, startLine, startColumn, endLine, endColumn)
    fun editorDeleteForward(editor: Long): ByteArray? = SweetEditorJni.editorDeleteForward(editor)
    fun editorBackspace(editor: Long): ByteArray? = SweetEditorJni.editorBackspace(editor)
    fun editorUndo(editor: Long): ByteArray? = SweetEditorJni.editorUndo(editor)
    fun editorRedo(editor: Long): ByteArray? = SweetEditorJni.editorRedo(editor)
    fun editorCanUndo(editor: Long): Boolean = SweetEditorJni.editorCanUndo(editor)
    fun editorCanRedo(editor: Long): Boolean = SweetEditorJni.editorCanRedo(editor)
    fun editorSetGutterSticky(editor: Long, sticky: Boolean): ByteArray? =
        SweetEditorJni.editorSetGutterSticky(editor, sticky)
    fun editorSetGutterVisible(editor: Long, visible: Boolean): ByteArray? =
        SweetEditorJni.editorSetGutterVisible(editor, visible)
    fun editorSetWrapMode(editor: Long, mode: Int): ByteArray? =
        SweetEditorJni.editorSetWrapMode(editor, mode)
    fun editorSetTabSize(editor: Long, tabSize: Int): ByteArray? =
        SweetEditorJni.editorSetTabSize(editor, tabSize)
    fun editorSetInsertSpaces(editor: Long, enabled: Boolean): ByteArray? =
        SweetEditorJni.editorSetInsertSpaces(editor, enabled)
    fun editorSetBracketPairs(editor: Long, openChars: IntArray, closeChars: IntArray): ByteArray? =
        SweetEditorJni.editorSetBracketPairs(editor, openChars, closeChars)
    fun editorSetAutoClosingPairs(editor: Long, openChars: IntArray, closeChars: IntArray): ByteArray? =
        SweetEditorJni.editorSetAutoClosingPairs(editor, openChars, closeChars)
    fun editorSetMatchedBrackets(
        editor: Long,
        openLine: Int,
        openColumn: Int,
        closeLine: Int,
        closeColumn: Int,
    ): ByteArray? = SweetEditorJni.editorSetMatchedBrackets(
        editor,
        openLine,
        openColumn,
        closeLine,
        closeColumn,
    )
    fun editorClearMatchedBrackets(editor: Long): ByteArray? =
        SweetEditorJni.editorClearMatchedBrackets(editor)
    fun editorSetDiffChanges(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetDiffChanges(editor, payload)
    fun editorComputeDiff(editor: Long, originalUtf8: ByteArray): ByteArray? =
        SweetEditorJni.editorComputeDiff(editor, originalUtf8)
    fun editorSetBatchDiffLineSpans(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetBatchDiffLineSpans(editor, payload)
    fun editorClearDiff(editor: Long): ByteArray? = SweetEditorJni.editorClearDiff(editor)
    fun editorInsertSnippet(editor: Long, snippetUtf8: ByteArray): ByteArray? =
        SweetEditorJni.editorInsertSnippet(editor, snippetUtf8)
    fun editorStartLinkedEditing(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorStartLinkedEditing(editor, payload)
    fun editorIsInLinkedEditing(editor: Long): Boolean = SweetEditorJni.editorIsInLinkedEditing(editor)
    fun editorLinkedEditingNext(editor: Long): ByteArray? = SweetEditorJni.editorLinkedEditingNext(editor)
    fun editorLinkedEditingPrev(editor: Long): ByteArray? = SweetEditorJni.editorLinkedEditingPrev(editor)
    fun editorCancelLinkedEditing(editor: Long): ByteArray? =
        SweetEditorJni.editorCancelLinkedEditing(editor)
    fun editorSetAutoIndentMode(editor: Long, mode: Int): ByteArray? =
        SweetEditorJni.editorSetAutoIndentMode(editor, mode)
    fun editorSetBackspaceUnindent(editor: Long, enabled: Boolean): ByteArray? =
        SweetEditorJni.editorSetBackspaceUnindent(editor, enabled)
    fun editorMoveLineUp(editor: Long): ByteArray? = SweetEditorJni.editorMoveLineUp(editor)
    fun editorMoveLineDown(editor: Long): ByteArray? = SweetEditorJni.editorMoveLineDown(editor)
    fun editorCopyLineUp(editor: Long): ByteArray? = SweetEditorJni.editorCopyLineUp(editor)
    fun editorCopyLineDown(editor: Long): ByteArray? = SweetEditorJni.editorCopyLineDown(editor)
    fun editorDeleteLine(editor: Long): ByteArray? = SweetEditorJni.editorDeleteLine(editor)
    fun editorInsertLineAbove(editor: Long): ByteArray? = SweetEditorJni.editorInsertLineAbove(editor)
    fun editorInsertLineBelow(editor: Long): ByteArray? = SweetEditorJni.editorInsertLineBelow(editor)
    fun editorSetScale(editor: Long, scale: Float): ByteArray? =
        SweetEditorJni.editorSetScale(editor, scale)
    fun editorSetLineSpacing(editor: Long, add: Float, mult: Float): ByteArray? =
        SweetEditorJni.editorSetLineSpacing(editor, add, mult)
    fun editorSetReadOnly(editor: Long, readOnly: Boolean): ByteArray? =
        SweetEditorJni.editorSetReadOnly(editor, readOnly)
    fun editorSetCurrentLineRenderMode(editor: Long, mode: Int): ByteArray? =
        SweetEditorJni.editorSetCurrentLineRenderMode(editor, mode)
    fun editorSetFoldArrowMode(editor: Long, mode: Int): ByteArray? =
        SweetEditorJni.editorSetFoldArrowMode(editor, mode)
    fun editorSetRenderWhitespace(editor: Long, mode: Int): ByteArray? =
        SweetEditorJni.editorSetRenderWhitespace(editor, mode)
    fun editorSetRenderLineBreaks(editor: Long, enabled: Boolean): ByteArray? =
        SweetEditorJni.editorSetRenderLineBreaks(editor, enabled)
    fun editorSetEditorRenderColors(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetEditorRenderColors(editor, payload)
    fun editorSetEditorRangeEffectStyles(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetEditorRangeEffectStyles(editor, payload)
    fun editorSearch(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSearch(editor, payload)
    fun editorFindNextSearchMatch(editor: Long): ByteArray? =
        SweetEditorJni.editorFindNextSearchMatch(editor)
    fun editorFindPreviousSearchMatch(editor: Long): ByteArray? =
        SweetEditorJni.editorFindPreviousSearchMatch(editor)
    fun editorReplaceCurrentSearchMatch(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorReplaceCurrentSearchMatch(editor, payload)
    fun editorReplaceAllSearchMatches(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorReplaceAllSearchMatches(editor, payload)
    fun editorClearSearch(editor: Long): ByteArray? = SweetEditorJni.editorClearSearch(editor)
    fun editorGetSearchState(editor: Long): ByteArray? = SweetEditorJni.editorGetSearchState(editor)
    fun editorImeBeginSession(editor: Long, mutationModel: Int): ByteArray? =
        SweetEditorJni.editorImeBeginSession(editor, mutationModel)
    fun editorImeEndSession(editor: Long, sessionId: Long): ByteArray? =
        SweetEditorJni.editorImeEndSession(editor, sessionId)
    fun editorImeApplyCommands(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorImeApplyCommands(editor, payload)
    fun editorImeGetState(editor: Long, sessionId: Long): ByteArray? =
        SweetEditorJni.editorImeGetState(editor, sessionId)
    fun editorImeGetContext(
        editor: Long,
        sessionId: Long,
        source: Int,
        startUtf16: Long,
        lengthUtf16: Long,
    ): ByteArray? = SweetEditorJni.editorImeGetContext(editor, sessionId, source, startUtf16, lengthUtf16)
    fun editorGetCursorRect(editor: Long): FloatArray = SweetEditorJni.editorGetCursorRect(editor)
    fun editorGetPositionRect(editor: Long, line: Int, column: Int): FloatArray =
        SweetEditorJni.editorGetPositionRect(editor, line, column)
    fun editorGetVisibleLineRange(editor: Long): IntArray = SweetEditorJni.editorGetVisibleLineRange(editor)
    fun editorGetScrollMetrics(editor: Long): ByteArray? = SweetEditorJni.editorGetScrollMetrics(editor)
    fun editorGetSelectedText(editor: Long): ByteArray = SweetEditorJni.editorGetSelectedText(editor)
    fun editorGetCursorPosition(editor: Long): IntArray = SweetEditorJni.editorGetCursorPosition(editor)
    fun editorSetCursorPosition(editor: Long, line: Int, column: Int): ByteArray? =
        SweetEditorJni.editorSetCursorPosition(editor, line, column)
    fun editorSelectAll(editor: Long): ByteArray? = SweetEditorJni.editorSelectAll(editor)
    fun editorSetSelection(
        editor: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
    ): ByteArray? = SweetEditorJni.editorSetSelection(editor, startLine, startColumn, endLine, endColumn)
    fun editorGetSelection(editor: Long): IntArray = SweetEditorJni.editorGetSelection(editor)
    fun editorGetWordRangeAtCursor(editor: Long): IntArray =
        SweetEditorJni.editorGetWordRangeAtCursor(editor)
    fun editorGetWordAtCursor(editor: Long): ByteArray = SweetEditorJni.editorGetWordAtCursor(editor)
    fun editorScrollToLine(editor: Long, line: Int, behavior: Int): ByteArray? =
        SweetEditorJni.editorScrollToLine(editor, line, behavior)
    fun editorGotoPosition(editor: Long, line: Int, column: Int): ByteArray? =
        SweetEditorJni.editorGotoPosition(editor, line, column)
    fun editorEnsureCursorVisible(editor: Long): ByteArray? =
        SweetEditorJni.editorEnsureCursorVisible(editor)
    fun editorSetScroll(editor: Long, scrollX: Float, scrollY: Float): ByteArray? =
        SweetEditorJni.editorSetScroll(editor, scrollX, scrollY)
    fun editorDecorationOp(
        editor: Long,
        op: Int,
        payload: ByteArray?,
        a: Int,
        b: Int,
        c: Int,
        d: Int,
    ): ByteArray? = SweetEditorJni.editorDecorationOp(editor, op, payload, a, b, c, d)
    fun editorGetLinkTargetAt(editor: Long, line: Int, column: Int): ByteArray =
        SweetEditorJni.editorGetLinkTargetAt(editor, line, column)
    fun editorSetFoldRegions(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetFoldRegions(editor, payload)
    fun editorToggleFold(editor: Long, line: Int): ByteArray? =
        SweetEditorJni.editorToggleFold(editor, line)
    fun editorFoldAt(editor: Long, line: Int): ByteArray? = SweetEditorJni.editorFoldAt(editor, line)
    fun editorUnfoldAt(editor: Long, line: Int): ByteArray? = SweetEditorJni.editorUnfoldAt(editor, line)
    fun editorFoldAll(editor: Long): ByteArray? = SweetEditorJni.editorFoldAll(editor)
    fun editorUnfoldAll(editor: Long): ByteArray? = SweetEditorJni.editorUnfoldAll(editor)
    fun editorIsLineVisible(editor: Long, line: Int): Boolean =
        SweetEditorJni.editorIsLineVisible(editor, line)
    fun editorSetIndentGuides(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetIndentGuides(editor, payload)
    fun editorSetBracketGuides(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetBracketGuides(editor, payload)
    fun editorSetFlowGuides(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetFlowGuides(editor, payload)
    fun editorSetSeparatorGuides(editor: Long, payload: ByteArray): ByteArray? =
        SweetEditorJni.editorSetSeparatorGuides(editor, payload)
    fun editorClearGuides(editor: Long): ByteArray? = SweetEditorJni.editorClearGuides(editor)
}
