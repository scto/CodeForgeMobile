package com.codeforge.feature.composepreview

import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res

/**
 * Fehler beim Live-Rendern von Projektcode im App-Prozess verständlich machen. Ein [LinkageError]
 * (`NoSuchMethodError`, `NoSuchFieldError`, `AbstractMethodError` …) heißt fast immer: das Projekt wurde gegen eine
 * andere Compose-Version gebaut als die, die CodeForge mitbringt.
 */
internal object PreviewFailure {
    private const val MAX_DEPTH = 8
    private const val MAX_MESSAGE = 160
    private val METHOD = Regex("""method ([\w$-]+)\(""")
    private val OWNER = Regex("""in class L([\w/$]+);""")

    /** [t] unverändert oder als [IllegalStateException] mit Hinweis auf die Compose-Version. */
    fun wrap(t: Throwable): Throwable = if (isLinkage(t)) IllegalStateException(message(t), t) else t

    /** Ursache in der Kette ist ein [LinkageError]. */
    fun isLinkage(t: Throwable): Boolean = generateSequence(t) { it.cause }.take(MAX_DEPTH).any { it is LinkageError }

    private fun message(t: Throwable): String {
        val detail = generateSequence(t) { it.cause }.take(MAX_DEPTH).firstOrNull { it is LinkageError }?.let { describe(it) }.orEmpty()
        return Res.string(R.string.composepreview_live_linkage, detail)
    }

    /** Kurzform wie „NoSuchMethodError: androidx.compose.runtime.Updater.init-impl“. */
    fun describe(e: Throwable): String {
        val msg = e.message.orEmpty()
        val method = METHOD.find(msg)?.groupValues?.get(1)
        val owner = OWNER.find(msg)?.groupValues?.get(1)?.replace('/', '.')
        val what = if (method != null && owner != null) "$owner.$method" else msg.take(MAX_MESSAGE)
        return "${e.javaClass.simpleName}: $what"
    }

}
