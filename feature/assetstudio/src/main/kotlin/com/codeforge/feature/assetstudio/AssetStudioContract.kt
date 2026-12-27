package com.codeforge.feature.assetstudio

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.feature.assetstudio.logic.IconShape

/** Einstiegsaktionen (Schnellaktionen im Drawer-Panel). */
enum class StudioAction { STUDIO, DRAWABLE, ICON, IMPORT, M3 }

/** Modus: Symbol oder Drawable. */
enum class StudioMode { ICON, DRAWABLE }

/** Ausgabe eines Launcher-Symbols. */
enum class IconOutput {
    /** Adaptive-XML (anydpi-v26) plus PNGs für ältere Android-Versionen. */
    ADAPTIVE_AND_PNG,

    /** Nur PNGs in allen Dichten. */
    PNG_ONLY,
}

/** Ziel des Erzeugens. */
enum class ExportTarget {
    /** In den `res`-Ordner des Projekts (und Plattform-Ordner). */
    PROJECT,

    /** Als ZIP nach `asset-export/<name>-icons.zip` im Projekt. */
    ZIP,

    /** Als Ordner `asset-export/<name>/` im Projekt (`res/…` + Plattformen). */
    FOLDER,
}

/** Angebot, `android:icon`/`android:roundIcon` im Manifest zu setzen. */
@Immutable
data class ManifestOffer(val iconName: String, val manifestPath: String, val currentIcon: String?)

/** Quelle des Motivs. Identitäts-Gleichheit genügt (wird nur ersetzt, nie verändert). */
@Immutable
sealed interface StudioSource {
    /** Anzeigename der Quelle. */
    val label: String

    /** Bildquelle als PNG. */
    class Raster(override val label: String, val png: ByteArray, val image: ImageBitmap) : StudioSource

    /** [originalXml] ist gesetzt, wenn der Vektor aus einer XML-Datei kam (verlustfreier Export ohne Einfärben). */
    class Vector(override val label: String, val vector: ImageVector, val originalXml: String?) : StudioSource
}

/** Zustand des Asset-Studios. */
@Immutable
data class AssetStudioUiState(
    val mode: StudioMode = StudioMode.ICON,
    val source: StudioSource? = null,
    val name: String = "ic_my_icon",
    val shape: IconShape = IconShape.CIRCLE,
    val backgroundArgb: Int = 0xFF6200EE.toInt(),
    /** `null` = Originalfarben des Vektors. */
    val tintArgb: Int? = null,
    val scale: Float = 0.6f,
    val showM3Picker: Boolean = false,
    val isWorking: Boolean = false,
    /** Hintergrund-Ebene als Bild oder Vektor; `null` = Volltonfarbe [backgroundArgb]. */
    val backgroundLayer: StudioSource? = null,
    /** Eigene monochrome Ebene (Themed Icons); `null` = Vordergrund verwenden. */
    val monochrome: StudioSource.Vector? = null,
    /** Ebenen sind vollflächige 108-dp-Ebenen (importiert) → Vorschau und PNGs zeigen nur die sichtbare Mitte. */
    val fullBleed: Boolean = false,
    val output: IconOutput = IconOutput.ADAPTIVE_AND_PNG,
    /** Zusätzlich `<name>-playstore.png` (512 px) neben `res` erzeugen. */
    val playStore: Boolean = true,
    /** Zusätzlich Icons für weitere Plattformen (iOS, macOS, Windows, Web/PWA). */
    val platforms: Set<com.codeforge.feature.assetstudio.logic.IconPlatform> = emptySet(),
    /** Versatz des Vordergrunds als Anteil der Fläche (−0.25…0.25). */
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** Sicherheitszone (66-dp-Kreis) in der Vorschau einblenden. */
    val safeZone: Boolean = false,
    /** Ziel beim Erzeugen. */
    val exportTarget: ExportTarget = ExportTarget.PROJECT,
    /** Gesetzt nach dem Erzeugen, wenn das Manifest noch auf ein anderes Symbol zeigt. */
    val manifestOffer: ManifestOffer? = null,
) {
    /** Ob der Name ein gültiger Ressourcenname ist. */
    val nameValid: Boolean get() = com.codeforge.feature.assetstudio.logic.IconNames.isValidResourceName(name)
}

/** Aktionen im Asset-Studio. */
sealed interface AssetStudioIntent {
    /** Modus wählen. */
    data class SetMode(val mode: StudioMode) : AssetStudioIntent
    /** Namen setzen. */
    data class SetName(val name: String) : AssetStudioIntent
    /** Form wählen. */
    data class SetShape(val shape: IconShape) : AssetStudioIntent
    /** Hintergrundfarbe setzen. */
    data class SetBackground(val argb: Int) : AssetStudioIntent
    /** Einfärbung setzen (`null` = keine). */
    data class SetTint(val argb: Int?) : AssetStudioIntent
    /** Skalierung setzen. */
    data class SetScale(val scale: Float) : AssetStudioIntent
    /** Vordergrund verschieben (Anteil der Fläche). */
    data class SetOffset(val x: Float, val y: Float) : AssetStudioIntent
    /** Sicherheitszone ein-/ausblenden. */
    data class SetSafeZone(val show: Boolean) : AssetStudioIntent
    /** Ziel des Erzeugens wählen. */
    data class SetExportTarget(val target: ExportTarget) : AssetStudioIntent
    /** Bild gewählt. */
    data class ImageChosen(val uriString: String) : AssetStudioIntent
    /** Vektor-XML gewählt. */
    data class XmlChosen(val uriString: String) : AssetStudioIntent
    /** Material-Symbol gewählt. */
    data class M3Chosen(val className: String) : AssetStudioIntent
    /** Icon aus einer GitHub-Sammlung gewählt. */
    data class RepoIconChosen(val repo: com.codeforge.feature.assetstudio.logic.IconRepo, val icon: com.codeforge.feature.assetstudio.logic.RepoIcon) :
        AssetStudioIntent
    /** Symbolauswahl ein-/ausblenden. */
    data class ShowM3Picker(val show: Boolean) : AssetStudioIntent
    /** Vektor-XML/SVG als vollflächige Vordergrund-Ebene (108 dp, ohne Rand) gewählt. */
    data class ForegroundXmlChosen(val uriString: String) : AssetStudioIntent
    /** Vordergrund entfernen. */
    data object ClearForeground : AssetStudioIntent
    /** Bild als Hintergrund-Ebene gewählt. */
    data class BackgroundImageChosen(val uriString: String) : AssetStudioIntent
    /** Vektor-XML als Hintergrund-Ebene gewählt. */
    data class BackgroundXmlChosen(val uriString: String) : AssetStudioIntent
    /** Hintergrund-Ebene entfernen (zurück zur Farbe). */
    data object ClearBackgroundLayer : AssetStudioIntent
    /** Vektor-XML als monochrome Ebene gewählt. */
    data class MonochromeXmlChosen(val uriString: String) : AssetStudioIntent
    /** Monochrome Ebene entfernen. */
    data object ClearMonochrome : AssetStudioIntent
    /** Vorhandenes `<adaptive-icon>` aus einer Datei übernehmen (Ebenen werden im Projekt aufgelöst). */
    data class AdaptiveXmlChosen(val uriString: String) : AssetStudioIntent
    /** `ic_launcher` des Projekts übernehmen (`mipmap-anydpi-v26/ic_launcher.xml`). */
    data object ImportProjectLauncher : AssetStudioIntent
    /** Mehrere Dateien gemeinsam gewählt (Adaptive-XML, Hinter-/Vordergrund, Monochrom, colors.xml, SVG). */
    data class AdaptiveSetChosen(val uriStrings: List<String>) : AssetStudioIntent
    /** Ausgabe wählen. */
    data class SetOutput(val output: IconOutput) : AssetStudioIntent
    /** Weitere Plattform ein-/ausschalten. */
    data class TogglePlatform(val platform: com.codeforge.feature.assetstudio.logic.IconPlatform) : AssetStudioIntent
    /** Play-Store-Symbol ein-/ausschalten. */
    data class SetPlayStore(val enabled: Boolean) : AssetStudioIntent
    /** Manifest wie angeboten anpassen. */
    data object ApplyManifest : AssetStudioIntent
    /** Angebot verwerfen. */
    data object DismissManifest : AssetStudioIntent
    /** Dateien erzeugen. */
    data object Generate : AssetStudioIntent
}

/** Einmalige Effekte. */
sealed interface AssetStudioEffect {
    /** Meldung anzeigen. */
    data class Message(val text: String) : AssetStudioEffect
}
