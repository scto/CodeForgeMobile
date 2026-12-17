/**
 * Plugin: Bild einfügen – Bild wählen (Zwischenablage oder Auswahl), Name und Ordner, speichern und verlinken.
 */
package com.codeforge.plugin.pasteimage

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginSettings
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Bildschirm „Bild einfügen“. */
class PasteImageScreen(private val ide: IdeApi, private val settings: PluginSettings) : PluginScreen {
    override val id = ID
    override val title = "Bild einfügen"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val context = LocalContext.current
        val target = remember { ide.editor.snapshot() }
        val root = remember { ide.files.projectRoot() }
        var uri by rememberSaveable { mutableStateOf<String?>(null) }
        var name by rememberSaveable { mutableStateOf(ImageRef.name(settings.getString("nameTemplate"), target.path)) }
        var alt by rememberSaveable { mutableStateOf("") }
        var folder by rememberSaveable { mutableStateOf(settings.getString("folder").ifBlank { "docs/images" }) }
        var message by remember { mutableStateOf<String?>(null) }
        val preview = remember(uri) { uri?.let { decode(context, Uri.parse(it)) } }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked -> picked?.let { uri = it.toString() } }
        val coroutines = rememberCoroutineScope()
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = "Bild einfügen")
            if (root == null) {
                CfEmptyState(title = "Kein Projekt geöffnet", icon = Icons.Filled.Image)
                return@Column
            }
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfSecondaryButton("Aus Zwischenablage", {
                        val clip = clipboardImage(context)
                        if (clip == null) message = "Die Zwischenablage enthält kein Bild." else { uri = clip.toString(); message = null }
                    })
                    CfSecondaryButton("Bild auswählen", { picker.launch("image/*") })
                }
                if (preview != null) {
                    CfCard {
                        Image(preview.asImageBitmap(), contentDescription = "Vorschau", contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp))
                    }
                }
                CfField(label = "Dateiname (ohne Endung)") {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.small)
                }
                CfField(label = "Alternativtext") {
                    OutlinedTextField(alt, { alt = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.small)
                }
                CfField(label = "Ordner im Projekt") {
                    OutlinedTextField(folder, { folder = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.small)
                }
                CfPrimaryButton("Speichern und einfügen", enabled = uri != null && name.isNotBlank(), onClick = {
                    val source = Uri.parse(uri ?: return@CfPrimaryButton)
                    coroutines.launch {
                        message = runCatching {
                            val saved = withContext(Dispatchers.IO) { save(context, source, File(root, folder.trim('/')), ImageRef.name(name, null)) }
                            val ref = ImageRef.reference(ImageRef.relative(saved, target.path?.let(::File)), alt, target.path)
                            ide.editor.applyEdits(target.path, listOf(IdeTextEdit(target.caret, target.caret, ref)))
                            "Gespeichert: ${saved.relativeTo(File(root)).invariantSeparatorsPath}"
                        }.getOrElse { "Fehler: ${it.message}" }
                    }
                })
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary) }
            }
        }
    }

    private fun clipboardImage(context: Context): Uri? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val item = clip.getItemAt(0).uri ?: return null
        val mime = context.contentResolver.getType(item).orEmpty()
        return item.takeIf { mime.startsWith("image/") || mime.isEmpty() }
    }

    private fun decode(context: Context, uri: Uri) = runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun save(context: Context, uri: Uri, dir: File, name: String): File {
        dir.mkdirs()
        val file = ImageRef.unique(dir, name, ImageRef.extension(context.contentResolver.getType(uri)))
        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            ?: error("Bild nicht lesbar")
        return file
    }

    /** Konstanten. */
    companion object {
        /** Bildschirm-ID. */
        const val ID = "paste-image"
    }
}
