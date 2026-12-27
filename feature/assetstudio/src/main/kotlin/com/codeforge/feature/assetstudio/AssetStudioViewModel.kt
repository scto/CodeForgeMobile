package com.codeforge.feature.assetstudio

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.feature.assetstudio.logic.AssetFilePlanner
import com.codeforge.feature.assetstudio.logic.ForegroundSource
import com.codeforge.feature.assetstudio.logic.IconNames
import com.codeforge.feature.assetstudio.logic.IconRenderer
import com.codeforge.feature.assetstudio.logic.IconRepos
import com.codeforge.feature.assetstudio.logic.M3IconCatalog
import com.codeforge.feature.assetstudio.logic.ManifestIconPatcher
import com.codeforge.feature.assetstudio.logic.PlannedFile
import com.codeforge.feature.assetstudio.logic.PlatformIcons
import com.codeforge.feature.assetstudio.logic.PlatformTargets
import com.codeforge.feature.assetstudio.logic.VectorXmlWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** ViewModel des Asset-Studios. */
@HiltViewModel
class AssetStudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedState: SavedStateHandle,
    private val iconRepos: IconRepoStore,
) : ViewModel() {

    private val rootPath: String = savedState.get<String>("rootPath").orEmpty()
    private val action: StudioAction =
        savedState.get<String>("action")?.let { runCatching { StudioAction.valueOf(it) }.getOrNull() } ?: StudioAction.STUDIO

    private val _state = MutableStateFlow(
        AssetStudioUiState(
            mode = if (action == StudioAction.DRAWABLE) StudioMode.DRAWABLE else StudioMode.ICON,
            showM3Picker = action == StudioAction.M3,
        )
    )
    /** UI-Zustand. */
    val state: StateFlow<AssetStudioUiState> = _state.asStateFlow()

    private val _effects = Channel<AssetStudioEffect>(Channel.BUFFERED)
    /** Einmalige Effekte. */
    val effects = _effects.receiveAsFlow()

    /** Name wurde vom Nutzer geändert → Vorschläge (M3-Auswahl) überschreiben ihn nicht mehr. */
    private var nameEdited = false

    private val loader = StudioLayerLoader(context)

    /** Einmalige Start-Aktion für Import (Bildauswahl) – von der UI abgefragt. */
    val launchPickerOnStart: Boolean = action == StudioAction.IMPORT

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onIntent(intent: AssetStudioIntent) {
        when (intent) {
            is AssetStudioIntent.SetMode -> _state.update { it.copy(mode = intent.mode) }
            is AssetStudioIntent.SetName -> { nameEdited = true; _state.update { it.copy(name = intent.name.trim()) } }
            is AssetStudioIntent.SetShape -> _state.update { it.copy(shape = intent.shape) }
            is AssetStudioIntent.SetBackground -> _state.update { it.copy(backgroundArgb = intent.argb) }
            is AssetStudioIntent.SetTint -> _state.update { it.copy(tintArgb = intent.argb) }
            is AssetStudioIntent.SetScale -> _state.update { it.copy(scale = intent.scale.coerceIn(0.3f, 1f)) }
            is AssetStudioIntent.SetOutput -> _state.update { it.copy(output = intent.output) }
            is AssetStudioIntent.SetOffset -> _state.update {
                it.copy(offsetX = intent.x.coerceIn(-MAX_OFFSET, MAX_OFFSET), offsetY = intent.y.coerceIn(-MAX_OFFSET, MAX_OFFSET))
            }
            is AssetStudioIntent.SetSafeZone -> _state.update { it.copy(safeZone = intent.show) }
            is AssetStudioIntent.SetExportTarget -> _state.update { it.copy(exportTarget = intent.target) }
            is AssetStudioIntent.SetPlayStore -> _state.update { it.copy(playStore = intent.enabled) }
            is AssetStudioIntent.TogglePlatform -> _state.update {
                it.copy(platforms = if (intent.platform in it.platforms) it.platforms - intent.platform else it.platforms + intent.platform)
            }
            AssetStudioIntent.ApplyManifest -> applyManifest()
            AssetStudioIntent.DismissManifest -> _state.update { it.copy(manifestOffer = null) }
            is AssetStudioIntent.ShowM3Picker -> _state.update { it.copy(showM3Picker = intent.show) }
            is AssetStudioIntent.ImageChosen -> loadImage(intent.uriString)
            is AssetStudioIntent.XmlChosen -> loadXml(intent.uriString)
            is AssetStudioIntent.M3Chosen -> chooseM3(intent.className)
            is AssetStudioIntent.RepoIconChosen -> chooseRepoIcon(intent)
            AssetStudioIntent.Generate -> generate()
            else -> onLayerIntent(intent)
        }
    }

    private fun message(text: String) { _effects.trySend(AssetStudioEffect.Message(text)) }

    private fun <T> loadInBackground(block: StudioLayerLoader.() -> T, onSuccess: (T) -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { loader.block() } }
                .onSuccess(onSuccess)
                .onFailure { message(Res.string(R.string.assetstudio_error, it.message ?: it.javaClass.simpleName)) }
        }
    }

    private fun loadImage(uriString: String) =
        loadInBackground({ readUri(uriString).let { (n, b) -> imageOrSvg(n, b) } }) { src ->
            _state.update { it.copy(source = src, tintArgb = null, fullBleed = false) }
        }

    private fun loadXml(uriString: String) = loadInBackground({ readUri(uriString).let { (n, b) -> vector(n, b.toString(Charsets.UTF_8)) } }) { src ->
        _state.update { it.copy(source = src, tintArgb = null, fullBleed = false) }
    }

    private fun onLayerIntent(intent: AssetStudioIntent) {
        when (intent) {
            is AssetStudioIntent.ForegroundXmlChosen ->
                loadInBackground({ readUri(intent.uriString).let { (n, b) -> vector(n, b.toString(Charsets.UTF_8)) } }) { src ->
                    // Ebene wie in Android Studio: volle 108 dp, keine Skalierung, Originalfarben.
                    _state.update { it.copy(mode = StudioMode.ICON, source = src, tintArgb = null, fullBleed = true, scale = 1f) }
                }
            AssetStudioIntent.ClearForeground -> _state.update { it.copy(source = null, fullBleed = false) }
            is AssetStudioIntent.BackgroundImageChosen ->
                loadInBackground({ readUri(intent.uriString).let { (n, b) -> raster(n, b) } }) { src -> _state.update { it.copy(backgroundLayer = src) } }
            is AssetStudioIntent.BackgroundXmlChosen ->
                loadInBackground({ readUri(intent.uriString).let { (n, b) -> vector(n, b.toString(Charsets.UTF_8)) } }) { src ->
                    _state.update { it.copy(backgroundLayer = src) }
                }
            AssetStudioIntent.ClearBackgroundLayer -> _state.update { it.copy(backgroundLayer = null) }
            is AssetStudioIntent.MonochromeXmlChosen ->
                loadInBackground({ readUri(intent.uriString).let { (n, b) -> vector(n, b.toString(Charsets.UTF_8)) } }) { src ->
                    _state.update { it.copy(monochrome = src) }
                }
            AssetStudioIntent.ClearMonochrome -> _state.update { it.copy(monochrome = null) }
            is AssetStudioIntent.AdaptiveXmlChosen -> loadInBackground({
                val (label, bytes) = readUri(intent.uriString)
                importAdaptive(label.substringBeforeLast('.'), bytes.toString(Charsets.UTF_8), rootPath)
            }, ::applyImport)
            is AssetStudioIntent.AdaptiveSetChosen -> loadInBackground({ importSet(intent.uriStrings, rootPath) }) { (imported, missing) ->
                applyImport(imported)
                if (missing.isNotEmpty()) message(Res.string(R.string.assetstudio_set_missing, missing.joinToString()))
            }
            AssetStudioIntent.ImportProjectLauncher -> loadInBackground({
                val (name, xml) = projectLauncher(rootPath)
                importAdaptive(name, xml, rootPath)
            }, ::applyImport)
            else -> Unit
        }
    }

    private fun applyImport(imported: StudioLayerLoader.Imported) {
        _state.update {
            it.copy(
                mode = StudioMode.ICON,
                name = if (nameEdited || !IconNames.isValidResourceName(imported.name)) it.name else imported.name,
                source = imported.foreground ?: it.source,
                tintArgb = if (imported.foreground != null) null else it.tintArgb,
                scale = imported.scale?.coerceIn(0.3f, 1f) ?: it.scale,
                backgroundArgb = imported.backgroundArgb ?: it.backgroundArgb,
                backgroundLayer = imported.backgroundLayer,
                monochrome = imported.monochrome,
                fullBleed = true,
            )
        }
        message(Res.string(R.string.assetstudio_imported, imported.name))
    }

    private fun chooseM3(className: String) {
        val vector = M3IconCatalog.load(className)
        if (vector == null) {
            message(Res.string(R.string.assetstudio_error, className))
            return
        }
        _state.update {
            val tint = if (it.mode == StudioMode.ICON) Color.White else Color.Black
            it.copy(
                source = StudioSource.Vector(IconNames.displayName(className), vector, originalXml = null),
                tintArgb = tint.toArgb(),
                name = if (nameEdited) it.name else IconNames.suggestResourceName(className),
                showM3Picker = false,
                fullBleed = false,
            )
        }
    }

    private fun chooseRepoIcon(intent: AssetStudioIntent.RepoIconChosen) = loadInBackground({
        val xml = iconRepos.vectorXml(intent.repo, intent.icon) ?: error(Res.string(R.string.assetstudio_xml_unsupported))
        vector(intent.icon.name, xml)
    }) { src ->
        _state.update {
            val tint = if (it.mode == StudioMode.ICON) Color.White else Color.Black
            it.copy(
                source = src,
                tintArgb = tint.toArgb(),
                name = if (nameEdited) it.name else IconRepos.resourceName(intent.icon),
                showM3Picker = false,
                fullBleed = false,
                scale = if (it.fullBleed) DEFAULT_SCALE else it.scale,
            )
        }
    }

    private fun Color.toArgb(): Int =
        ((alpha * 255f + 0.5f).toInt() shl 24) or ((red * 255f + 0.5f).toInt() shl 16) or
            ((green * 255f + 0.5f).toInt() shl 8) or (blue * 255f + 0.5f).toInt()

    private fun generate() {
        val s = _state.value
        val source = s.source
        when {
            source == null -> return message(Res.string(R.string.assetstudio_no_source))
            !s.nameValid -> return message(Res.string(R.string.assetstudio_name_invalid))
        }
        source!!
        viewModelScope.launch {
            _state.update { it.copy(isWorking = true) }
            val result = withContext(Dispatchers.IO) { runCatching { produce(s, source) } }
            _state.update { it.copy(isWorking = false) }
            result.onSuccess { (count, dir) ->
                message(Res.string(R.string.assetstudio_done, count, dir.path))
                if (s.mode == StudioMode.ICON && s.exportTarget == ExportTarget.PROJECT) offerManifest(s.name, dir)
            }.onFailure { message(Res.string(R.string.assetstudio_error, it.message ?: "error")) }
        }
    }

    // Erzeugt und schreibt die Dateien je Ziel; Ergebnis: Anzahl und Ort.
    private fun produce(s: AssetStudioUiState, source: StudioSource): Pair<Int, File> {
        val foreground: ForegroundSource = when (source) {
            is StudioSource.Raster -> ForegroundSource.Png(source.png)
            is StudioSource.Vector -> ForegroundSource.VectorXml(
                if (s.tintArgb == null && source.originalXml != null) source.originalXml
                else VectorXmlWriter.toXml(source.vector, s.tintArgb?.let { Color(it) })
            )
        }
        val files: List<PlannedFile> = when (s.mode) {
            StudioMode.DRAWABLE -> AssetFilePlanner.planDrawable(s.name, foreground)
            StudioMode.ICON -> planIcon(s, source, foreground)
        }
        val extra = if (s.mode == StudioMode.ICON && s.platforms.isNotEmpty()) planPlatforms(s, source) else emptyList()
        val root = File(rootPath)
        return when (s.exportTarget) {
            ExportTarget.PROJECT -> {
                val resDir = AssetFilePlanner.findResDir(root) ?: error(Res.string(R.string.assetstudio_no_res))
                AssetFilePlanner.write(resDir, files).size + AssetFilePlanner.write(root, extra).size to resDir
            }
            ExportTarget.ZIP -> {
                val zip = File(root, "$EXPORT_DIR/${s.name}-icons.zip").apply { parentFile?.mkdirs() }
                zip.writeBytes(AssetFilePlanner.zip(files, extra))
                files.size + extra.size to zip
            }
            ExportTarget.FOLDER -> {
                val dir = File(root, "$EXPORT_DIR/${s.name}")
                AssetFilePlanner.writeFolder(dir, files, extra) to dir
            }
        }
    }

    private fun planIcon(s: AssetStudioUiState, source: StudioSource, foreground: ForegroundSource): List<PlannedFile> {
        val motif = when (source) {
            is StudioSource.Raster -> IconRenderer.Motif.Raster(source.image)
            is StudioSource.Vector -> IconRenderer.Motif.Vector(source.vector, s.tintArgb?.let { Color(it) })
        }
        val zoom = if (s.fullBleed) IconRenderer.ADAPTIVE_ZOOM else 1f
        val pngs = IconRenderer.planLegacyPngs(
            s.name, motif, s.shape, StudioLayerLoader.backgroundRender(s), s.scale, zoom = zoom, playStore = s.playStore,
            offset = androidx.compose.ui.geometry.Offset(s.offsetX, s.offsetY),
        )
        if (s.output == IconOutput.PNG_ONLY) return pngs
        val mono = s.monochrome?.let { it.originalXml ?: VectorXmlWriter.toXml(it.vector, null) }
        return AssetFilePlanner.planAdaptiveIcon(
            s.name, foreground, StudioLayerLoader.backgroundSource(s), s.scale, mono, offsetX = s.offsetX, offsetY = s.offsetY,
        ) + pngs
    }

    private fun planPlatforms(s: AssetStudioUiState, source: StudioSource): List<PlannedFile> {
        val motif = when (source) {
            is StudioSource.Raster -> IconRenderer.Motif.Raster(source.image)
            is StudioSource.Vector -> IconRenderer.Motif.Vector(source.vector, s.tintArgb?.let { Color(it) })
        }
        val zoom = if (s.fullBleed) IconRenderer.ADAPTIVE_ZOOM else 1f
        val raster = PlatformRasterizer(
            motif, s.shape, StudioLayerLoader.backgroundRender(s), s.scale, zoom, androidx.compose.ui.geometry.Offset(s.offsetX, s.offsetY),
        )
        val root = File(rootPath)
        return PlatformIcons.plan(s.platforms, PlatformTargets.detect(root), raster, PlatformIcons.appName(root))
    }

    private fun offerManifest(name: String, resDir: File) {
        val manifest = File(resDir.parentFile, "AndroidManifest.xml").takeIf { it.isFile } ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { manifest.readText() }.getOrNull() } ?: return@launch
            if (ManifestIconPatcher.isUpToDate(text, name)) return@launch
            val offer = ManifestOffer(name, manifest.path, ManifestIconPatcher.current(text)?.icon)
            _state.update { it.copy(manifestOffer = offer) }
        }
    }

    private fun applyManifest() {
        val offer = _state.value.manifestOffer ?: return
        _state.update { it.copy(manifestOffer = null) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(offer.manifestPath)
                    val patched = ManifestIconPatcher.patch(file.readText(), offer.iconName) ?: error("<application> fehlt")
                    file.writeText(patched)
                }
            }
            ok.onSuccess { message(Res.string(R.string.assetstudio_manifest_done)) }
                .onFailure { message(Res.string(R.string.assetstudio_error, it.message ?: "error")) }
        }
    }

    private companion object {
        const val DEFAULT_SCALE = 0.6f
        const val MAX_OFFSET = 0.25f
        const val EXPORT_DIR = "asset-export"
    }
}
