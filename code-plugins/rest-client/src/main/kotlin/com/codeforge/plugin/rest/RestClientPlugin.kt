/**
 * Plugin: REST-Client
 *
 * Vorschau für `.http`/`.rest`: je Anfrage ein „Senden“-Knopf, darunter Status, Dauer, Header und Antwort.
 * Netz über `HttpURLConnection` (Zeitlimit 30 s, Antwort auf 1 MB begrenzt).
 */
package com.codeforge.plugin.rest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfBadge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.codeforge.ui3.CfSecondaryButton
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PreviewFile
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RestClientPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginUiExtensionPoints.PREVIEW, HttpPreview)
    }

    override fun onUnload() = Unit
}

private data class HttpResponse(val status: Int, val message: String, val millis: Long, val headers: List<String>, val body: String, val error: String? = null)

private const val MAX_BODY = 1_000_000

private fun send(r: HttpRequest): HttpResponse {
    val start = System.nanoTime()
    return runCatching {
        require(r.url.startsWith("http://") || r.url.startsWith("https://")) { "Nur http(s)-Adressen: ${r.url}" }
        val c = URL(r.url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = r.method
            c.connectTimeout = 30_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = true
            r.headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            r.body?.let { b -> c.doOutput = true; c.outputStream.use { it.write(b.toByteArray()) } }
            val status = c.responseCode
            val stream = if (status >= 400) c.errorStream else c.inputStream
            val bytes = stream?.use { s -> s.readNBytesCompat(MAX_BODY) } ?: ByteArray(0)
            val headers = c.headerFields.filterKeys { it != null }.flatMap { (k, v) -> v.map { "$k: $it" } }
            HttpResponse(status, c.responseMessage.orEmpty(), (System.nanoTime() - start) / 1_000_000, headers, String(bytes))
        } finally {
            c.disconnect()
        }
    }.getOrElse { HttpResponse(0, "", (System.nanoTime() - start) / 1_000_000, emptyList(), "", it.message ?: it.toString()) }
}

private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < max) {
        val n = read(buf, 0, minOf(buf.size, max - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/** Sucht `http-client.env.json` (und `http-client.private.env.json`) vom Ordner der Datei aufwärts (höchstens 6 Ebenen). */
private fun loadEnvironments(file: File): Map<String, Map<String, String>> {
    var dir: File? = file.absoluteFile.parentFile
    repeat(ENV_LEVELS) {
        val d = dir ?: return emptyMap()
        val public = File(d, "http-client.env.json")
        if (public.isFile) {
            val private = File(d, "http-client.private.env.json").takeIf { it.isFile }?.readText()
            return HttpFile.parseEnvironments(*listOfNotNull(public.readText(), private).toTypedArray())
        }
        dir = d.parentFile
    }
    return emptyMap()
}

private const val ENV_LEVELS = 6

private object HttpPreview : PluginPreview {
    override val id = "http"
    override val title = "REST-Client"
    override val filePatterns = listOf("*.{http,rest}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        val text = file.text ?: remember(file.path) { runCatching { File(file.path).readText() }.getOrDefault("") }
        val envs = remember(file.path) { loadEnvironments(File(file.path)) }
        var env by rememberSaveable(file.path) { mutableStateOf(envs.keys.firstOrNull()) }
        val requests = remember(text, env) { HttpFile.parse(text, env?.let { envs[it] }.orEmpty()) }
        if (requests.isEmpty()) {
            CfEmptyState(
                title = "Keine Anfrage gefunden",
                message = "Beispiel:\nGET https://httpbin.org/get\nAccept: application/json",
                modifier = modifier,
            )
            return
        }
        Column(modifier.heightIn(max = 680.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (envs.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Umgebung:", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                    envs.keys.forEach { name -> CfChip(label = name, selected = env == name, onClick = { env = name }) }
                }
            }
            requests.forEach { RequestCard(it) }
        }
    }
}

@Composable
private fun RequestCard(r: HttpRequest) {
    val scope = rememberCoroutineScope()
    var running by remember(r) { mutableStateOf(false) }
    var response by remember(r) { mutableStateOf<HttpResponse?>(null) }
    var showHeaders by remember(r) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    CfCard(Modifier.fillMaxWidth()) {
      Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Column(Modifier.weight(1f)) {
                Text(r.name, style = MaterialTheme.typography.titleSmall)
                Text("${r.method} ${r.url}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = CfColors.textSecondary, maxLines = 2)
            }
            if (running) CircularProgressIndicator(Modifier.padding(CfSpace.S).size(CfSize.Control), color = CfColors.brand)
            else CfSecondaryButton(text = "cURL", onClick = { clipboard.setText(AnnotatedString(HttpFile.toCurl(r))) })
            if (!running) CfPrimaryButton(text = "Senden", onClick = {
                running = true
                scope.launch { response = withContext(Dispatchers.IO) { send(r) }; running = false }
            })
        }
        response?.let { resp ->
            if (resp.error != null) {
                Text(resp.error, color = CfColors.error, style = MaterialTheme.typography.bodySmall)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
                    CfBadge(text = "${resp.status} ${resp.message}", color = if (resp.status in 200..399) CfColors.success else CfColors.error)
                    CfBadge(text = "${resp.millis} ms", color = CfColors.textSecondary)
                    CfChip(label = "Header (${resp.headers.size})", selected = showHeaders, onClick = { showHeaders = !showHeaders })
                }
                if (showHeaders) Text(resp.headers.joinToString("\n"), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                val body = remember(resp) { HttpFile.prettyJson(resp.body) }
                Text(
                    body.take(50_000),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                        .background(CfColors.elevated, RoundedCornerShape(CfRadius.Control))
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                )
            }
        }
    }
      }
}
