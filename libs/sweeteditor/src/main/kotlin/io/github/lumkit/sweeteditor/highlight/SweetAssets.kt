// CodeForge: Zugriff auf die Syntax-Dateien in den Android-Assets des Moduls.
package io.github.lumkit.sweeteditor.highlight

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Muss vor dem ersten Editor gesetzt werden (App- oder Activity-Kontext). */
object SweetAssets {
    @Volatile
    private var app: Context? = null

    /** Merkt sich den Anwendungskontext. */
    fun init(context: Context) {
        app = context.applicationContext
    }

    internal suspend fun read(path: String): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(app) { "SweetAssets.init(context) fehlt" }
        ctx.assets.open(path).use { it.readBytes().decodeToString() }
    }
}
