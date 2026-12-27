// Modul: :feature:editor
package com.codeforge.feature.editor.semantic

import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.styling.Styles
import org.junit.Assert.assertSame
import org.junit.Test
import java.lang.reflect.Proxy

class SemanticAnalyzeManagerTest {

    @Test
    fun senderIsWrapper() {
        var installed: StyleReceiver? = null
        val inner = proxy<AnalyzeManager> { name, args ->
            if (name == "setReceiver") installed = args?.firstOrNull() as StyleReceiver?
            null
        }
        val senders = mutableListOf<Any?>()
        val editorReceiver = proxy<StyleReceiver> { _, args ->
            senders += args?.firstOrNull()
            null
        }
        val wrapper = SemanticAnalyzeManager(inner, SoraSemanticTokens())

        wrapper.setReceiver(editorReceiver)
        installed!!.setStyles(inner, Styles())
        installed!!.setDiagnostics(inner, null)
        installed!!.updateBracketProvider(inner, null)

        // sora übernimmt nur Ergebnisse von `language.analyzeManager` – das ist die Hülle, nicht die innere Analyse.
        senders.forEach { assertSame(wrapper, it) }
        assertSame(3, senders.size)
    }

    private inline fun <reified T> proxy(crossinline handler: (String, Array<out Any?>?) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            handler(method.name, args)
        } as T
}
