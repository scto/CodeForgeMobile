package io.github.lumkit.sweeteditor.highlight.runtime

import io.github.lumkit.sweeteditor.highlight.internal.NativeLibraryLoader
import io.github.lumkit.sweeteditor.highlight.jni.SweetLineJni

internal object NativeBridge {
    val isAvailable: Boolean = NativeLibraryLoader.loadIfAvailable()

    fun createEngine(tabSize: Int): Long =
        if (isAvailable) SweetLineJni.createEngine(tabSize) else 0L

    fun freeEngine(engine: Long) {
        if (isAvailable) SweetLineJni.freeEngine(engine)
    }

    fun registerStyleName(engine: Long, name: String, styleId: Int) {
        if (isAvailable) SweetLineJni.registerStyleName(engine, name, styleId)
    }

    fun compileJson(engine: Long, json: String) {
        if (isAvailable) SweetLineJni.compileJson(engine, json)
    }

    fun compileFile(engine: Long, path: String) {
        if (isAvailable) SweetLineJni.compileFile(engine, path)
    }

    fun createDocument(uri: String, text: String): Long =
        if (isAvailable) SweetLineJni.createDocument(uri, text) else 0L

    fun freeDocument(document: Long) {
        if (isAvailable) SweetLineJni.freeDocument(document)
    }

    fun loadDocument(engine: Long, document: Long): Long =
        if (isAvailable) SweetLineJni.loadDocument(engine, document) else 0L

    fun removeDocument(engine: Long, uri: String) {
        if (isAvailable) SweetLineJni.removeDocument(engine, uri)
    }

    fun freeDocumentAnalyzer(analyzer: Long) {
        if (isAvailable) SweetLineJni.freeDocumentAnalyzer(analyzer)
    }

    fun analyzeLineRange(analyzer: Long, startLine: Int, lineCount: Int): IntArray? =
        if (isAvailable) SweetLineJni.analyzeLineRange(analyzer, startLine, lineCount) else null

    fun analyzeIncrementalInLineRange(
        analyzer: Long,
        startLine: Int,
        startColumn: Int,
        endLine: Int,
        endColumn: Int,
        newText: String,
        visibleStartLine: Int,
        visibleLineCount: Int,
    ): IntArray? =
        if (isAvailable) {
            SweetLineJni.analyzeIncrementalInLineRange(
                analyzer,
                startLine,
                startColumn,
                endLine,
                endColumn,
                newText,
                visibleStartLine,
                visibleLineCount,
            )
        } else {
            null
        }

    fun getHighlightSlice(analyzer: Long, startLine: Int, lineCount: Int): IntArray? =
        if (isAvailable) SweetLineJni.getHighlightSlice(analyzer, startLine, lineCount) else null

    fun analyzeIndentGuidesInLineRange(analyzer: Long, startLine: Int, lineCount: Int): IntArray? =
        if (isAvailable) SweetLineJni.analyzeIndentGuidesInLineRange(analyzer, startLine, lineCount) else null

    fun analyzeBracketPairsInLineRange(analyzer: Long, startLine: Int, lineCount: Int): IntArray? =
        if (isAvailable) SweetLineJni.analyzeBracketPairsInLineRange(analyzer, startLine, lineCount) else null
}

internal suspend fun awaitHighlightNativeReady() {}
