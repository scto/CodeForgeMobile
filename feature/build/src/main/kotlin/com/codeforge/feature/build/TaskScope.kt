/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

/** Beschränkt Gradle-Tasks auf ein Modul (`assembleDebug` → `:app:assembleDebug`). */
object TaskScope {
    /** Setzt [module] vor jeden Task ohne eigenen Modulpfad; `null`/":" = alle Module (unverändert). */
    fun qualify(tasks: List<String>, module: String?): List<String> {
        if (module == null || module == ":") return tasks
        return tasks.map { task ->
            val t = task.trim()
            if (t.startsWith(":") || t.startsWith("-") || t.contains(' ')) t else "$module:$t"
        }
    }
}
