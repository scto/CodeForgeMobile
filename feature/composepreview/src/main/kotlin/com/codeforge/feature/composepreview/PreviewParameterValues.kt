/**
 * Modul: :feature:composepreview
 */
package com.codeforge.feature.composepreview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.model.PreviewOptions
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier as JModifier

/** Was gerendert wird: die Methode und – bei `@PreviewParameter` – die Werte des Providers. */
internal class PreviewCall(val method: Method, val values: List<Any?>?)

/**
 * Bereitet den Aufruf vor. Ohne `@PreviewParameter` wird wie bisher die parameterlose Funktion gesucht; mit Provider
 * wird die Funktion mit Parameter gesucht, der Provider (gleiches Paket wie die Datei) erzeugt und seine Werte gelesen.
 */
internal object PreviewParameters {
    /** Höchstzahl der Werte ohne `limit` (wie Android Studio unbegrenzt wäre zu langsam). */
    const val DEFAULT_LIMIT = 12
    private const val COMPOSER = "androidx.compose.runtime.Composer"

    fun prepare(hostClass: Class<*>, functionName: String, options: PreviewOptions): PreviewCall {
        val provider = options.parameterProvider
        if (provider == null) {
            val method = PreviewMethodLookup.find(hostClass, functionName)
                ?: error(com.codeforge.core.resources.Res.string(com.codeforge.core.resources.R.string.composepreview_funktion_nicht_in_kompiliertem_code, functionName))
            ReflectiveComposableValidator.validateParameterless(method)
            return PreviewCall(method, null)
        }
        val method = hostClass.declaredMethods.firstOrNull { m ->
            m.name == functionName && JModifier.isStatic(m.modifiers) && m.parameterTypes.size >= 3 &&
                m.parameterTypes[0].name != COMPOSER
        } ?: error(com.codeforge.core.resources.Res.string(com.codeforge.core.resources.R.string.composepreview_funktion_nicht_in_kompiliertem_code, functionName))
        method.isAccessible = true
        val providerClass = loadProvider(hostClass, provider)
        val instance = providerClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        val sequence = providerClass.getMethod("getValues").invoke(instance) as Sequence<*>
        return PreviewCall(method, sequence.take(options.parameterLimit ?: DEFAULT_LIMIT).toList())
    }

    private fun loadProvider(hostClass: Class<*>, name: String): Class<*> {
        val loader = hostClass.classLoader
        val pkg = hostClass.name.substringBeforeLast('.', "")
        val candidates = buildList {
            if ('.' in name) add(name)
            if (pkg.isNotEmpty()) add("$pkg.$name")
            add(name)
        }
        candidates.forEach { n -> runCatching { return Class.forName(n, true, loader) } }
        error("PreviewParameterProvider '$name' nicht gefunden (gesucht: ${candidates.joinToString()})")
    }

    /**
     * Argumente für die vom Compose-Compiler erzeugte Signatur `(p0, …, pn, Composer, $changed, [$default])`:
     * p0 = Wert, weitere Parameter über `$default` mit ihrem Standardwert.
     */
    fun arguments(method: Method, value: Any?, composer: Any): Array<Any?> {
        val types = method.parameterTypes
        val composerIndex = types.indexOfFirst { it.name == COMPOSER }
        val defaultMask = if (composerIndex > 1) (1 shl composerIndex) - 1 and 1.inv() else 0
        return Array(types.size) { i ->
            when {
                i == 0 -> value
                i < composerIndex -> zero(types[i])
                i == composerIndex -> composer
                i == composerIndex + 1 -> 0 // $changed: unsicher → alles neu berechnen
                else -> defaultMask // $default: Standardwerte für alle weiteren Parameter
            }
        }
    }

    private fun zero(type: Class<*>): Any? = when (type) {
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Boolean.TYPE -> false
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Character.TYPE -> '\u0000'
        else -> null
    }

}

/** Hängt [call] ein: ohne Werte wie [ReflectiveComposableHost], mit Werten untereinander, je Wert beschriftet. */
@Composable
@OptIn(InternalComposeApi::class)
internal fun PreviewCallHost(call: PreviewCall, onError: (Throwable) -> Unit) {
    val values = call.values
    if (values == null) {
        ReflectiveComposableHost(call.method, onError)
        return
    }
    Column {
        values.forEachIndexed { index, value ->
            key(index) {
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("#${index + 1}", fontSize = 10.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                val composer = currentComposer
                try {
                    call.method.invoke(null, *PreviewParameters.arguments(call.method, value, composer))
                } catch (e: InvocationTargetException) {
                    onError(e.targetException ?: e)
                } catch (e: ReflectiveOperationException) {
                    onError(e)
                }
            }
        }
    }
}
