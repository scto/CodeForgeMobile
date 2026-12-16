package com.codeforge.feature.assetstudio.logic

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

/** Weitere Plattformen neben Android (nach dem Vorbild von MiConvert App Icon Generator). */
enum class IconPlatform { IOS, MACOS, WINDOWS, WEB }

/**
 * Wie ein Bild für eine Plattform gezeichnet wird: [SQUARE] vollflächig und deckend (iOS, apple-touch-icon,
 * maskable – das System maskiert selbst), [SHAPED] in der gewählten Form mit transparenten Ecken (Windows, Favicon,
 * PWA), [MAC] abgerundetes Quadrat mit Rand nach den macOS-Vorgaben (Inhalt 824/1024).
 */
enum class IconStyle { SQUARE, SHAPED, MAC }

/** Zeichnet das Symbol als PNG in [px] × [px] Pixeln. */
fun interface IconRasterizer {
    /** PNG-Bytes. */
    fun png(px: Int, style: IconStyle): ByteArray
}

/** Zielordner je Plattform (relativ zur Projektwurzel); erkannt aus Flutter-/KMP-Strukturen, sonst `app-icons/…`. */
data class PlatformTargets(
    val iosIconSet: String,
    val macIconSet: String?,
    val macIcns: String,
    val windowsIco: String,
    val webDir: String,
    val flutterWeb: Boolean,
) {
    companion object {
        private const val FALLBACK = "app-icons"
        private const val APPICONSET = "Assets.xcassets/AppIcon.appiconset"

        /** Erkennt Flutter (`ios/Runner`, `macos/Runner`, `windows/runner`, `web/`) und KMP (`iosApp/iosApp`). */
        fun detect(root: File): PlatformTargets {
            fun dir(path: String) = File(root, path).isDirectory
            val ios = listOf("ios/Runner", "iosApp/iosApp", "iosApp").firstOrNull { dir(it) }
            val macRunner = "macos/Runner".takeIf { dir(it) }
            val desktop = listOf("desktopApp", "composeApp", "desktop").firstOrNull { dir("$it/src") }
            return PlatformTargets(
                iosIconSet = ios?.let { "$it/$APPICONSET" } ?: "$FALLBACK/ios/AppIcon.appiconset",
                macIconSet = macRunner?.let { "$it/$APPICONSET" },
                macIcns = desktop?.let { "$it/icons/icon.icns" } ?: "$FALLBACK/macos/AppIcon.icns",
                windowsIco = when {
                    dir("windows/runner/resources") -> "windows/runner/resources/app_icon.ico"
                    desktop != null -> "$desktop/icons/icon.ico"
                    else -> "$FALLBACK/windows/app_icon.ico"
                },
                webDir = if (dir("web")) "web" else "$FALLBACK/web",
                flutterWeb = File(root, "web/manifest.json").isFile && File(root, "pubspec.yaml").isFile,
            )
        }
    }
}

/** Plant die Dateien für iOS, macOS, Windows und Web/PWA (relativ zur Projektwurzel). */
object PlatformIcons {
    private const val MAC_SIZES_HEADER = "mac"
    private const val IPHONE = "iphone"
    private const val IPAD = "ipad"
    private const val ICO_HEADER = 6
    private const val ICO_ENTRY = 16
    private const val ICO_MAX = 256
    private const val ICO_BPP = 32
    private const val ICNS_ENTRY_HEADER = 8
    private const val BYTE = 0xFF
    private const val SHORT = 0xFFFF
    private const val BITS = 8
    private const val SHORT_BITS = 16
    private const val WEB_SMALL = 192
    private const val WEB_LARGE = 512
    private const val APPLE_TOUCH = 180
    private val HEAD_SNIPPET = """
        |<!-- In den <head> der Seite einfügen -->
        |<link rel="icon" href="/favicon.ico" sizes="any">
        |<link rel="icon" type="image/png" sizes="32x32" href="/favicon-32x32.png">
        |<link rel="icon" type="image/png" sizes="16x16" href="/favicon-16x16.png">
        |<link rel="apple-touch-icon" href="/apple-touch-icon.png">
        |<link rel="manifest" href="/site.webmanifest">
        |
    """.trimMargin()

    // iOS-App-Icons: (Punktgröße, Faktor, Idiom).
    private val IOS = listOf(
        Triple("20", 2, IPHONE), Triple("20", 3, IPHONE), Triple("29", 2, IPHONE), Triple("29", 3, IPHONE),
        Triple("40", 2, IPHONE), Triple("40", 3, IPHONE), Triple("60", 2, IPHONE), Triple("60", 3, IPHONE),
        Triple("20", 1, IPAD), Triple("20", 2, IPAD), Triple("29", 1, IPAD), Triple("29", 2, IPAD),
        Triple("40", 1, IPAD), Triple("40", 2, IPAD), Triple("76", 1, IPAD), Triple("76", 2, IPAD),
        Triple("83.5", 2, IPAD), Triple("1024", 1, "ios-marketing"),
    )
    private val MAC = listOf(16 to 1, 16 to 2, 32 to 1, 32 to 2, 128 to 1, 128 to 2, 256 to 1, 256 to 2, 512 to 1, 512 to 2)
    private val ICO_SIZES = listOf(16, 24, 32, 48, 64, 128, 256)
    private val FAVICON_SIZES = listOf(16, 32, 48)

    // ICNS-Typen mit PNG-Inhalt (ab macOS 10.7).
    private val ICNS = listOf(
        "icp4" to 16, "icp5" to 32, "icp6" to 64, "ic07" to 128, "ic08" to 256, "ic09" to 512, "ic10" to 1024,
        "ic11" to 32, "ic12" to 64, "ic13" to 256, "ic14" to 512,
    )

    /** Alle Dateien der gewählten [platforms]. Gleiche Größen werden nur einmal gezeichnet. */
    fun plan(platforms: Set<IconPlatform>, targets: PlatformTargets, raster: IconRasterizer, appName: String): List<PlannedFile> {
        val cache = HashMap<Pair<Int, IconStyle>, ByteArray>()
        val png = { px: Int, style: IconStyle -> cache.getOrPut(px to style) { raster.png(px, style) } }
        val files = ArrayList<PlannedFile>()
        if (IconPlatform.IOS in platforms) files += ios(targets.iosIconSet, png)
        if (IconPlatform.MACOS in platforms) files += mac(targets, png)
        if (IconPlatform.WINDOWS in platforms) {
            files += PlannedFile(targets.windowsIco, ico(ICO_SIZES.map { png(it, IconStyle.SHAPED) }, ICO_SIZES))
        }
        if (IconPlatform.WEB in platforms) files += web(targets, png, appName)
        return files
    }

    private fun ios(dir: String, png: (Int, IconStyle) -> ByteArray): List<PlannedFile> {
        val images = IOS.map { (pt, scale, idiom) ->
            val px = (pt.toFloat() * scale).toInt()
            val file = "Icon-App-${pt}x$pt@${scale}x.png"
            Triple(file, px, """    { "filename" : "$file", "idiom" : "$idiom", "scale" : "${scale}x", "size" : "${pt}x$pt" }""")
        }
        return images.map { (file, px, _) -> PlannedFile("$dir/$file", png(px, IconStyle.SQUARE)) } +
            PlannedFile("$dir/Contents.json", contents(images.map { it.third }))
    }

    private fun mac(targets: PlatformTargets, png: (Int, IconStyle) -> ByteArray): List<PlannedFile> {
        val files = ArrayList<PlannedFile>()
        targets.macIconSet?.let { dir ->
            val images = MAC.map { (pt, scale) ->
                val file = "app_icon_${pt * scale}.png"
                files += PlannedFile("$dir/$file", png(pt * scale, IconStyle.MAC))
                """    { "filename" : "$file", "idiom" : "$MAC_SIZES_HEADER", "scale" : "${scale}x", "size" : "${pt}x$pt" }"""
            }
            files += PlannedFile("$dir/Contents.json", contents(images))
        }
        files += PlannedFile(targets.macIcns, icns(ICNS.map { (type, px) -> type to png(px, IconStyle.MAC) }))
        return files
    }

    private fun web(targets: PlatformTargets, png: (Int, IconStyle) -> ByteArray, appName: String): List<PlannedFile> {
        val dir = targets.webDir
        if (targets.flutterWeb) {
            // Flutter-Vorlage: gleiche Dateinamen wie web/manifest.json und index.html sie erwarten.
            return listOf(
                PlannedFile("$dir/favicon.png", png(FAVICON_SIZES[1], IconStyle.SHAPED)),
                PlannedFile("$dir/icons/Icon-192.png", png(WEB_SMALL, IconStyle.SHAPED)),
                PlannedFile("$dir/icons/Icon-512.png", png(WEB_LARGE, IconStyle.SHAPED)),
                PlannedFile("$dir/icons/Icon-maskable-192.png", png(WEB_SMALL, IconStyle.SQUARE)),
                PlannedFile("$dir/icons/Icon-maskable-512.png", png(WEB_LARGE, IconStyle.SQUARE)),
            )
        }
        return listOf(
            PlannedFile("$dir/favicon.ico", ico(FAVICON_SIZES.map { png(it, IconStyle.SHAPED) }, FAVICON_SIZES)),
            PlannedFile("$dir/favicon-16x16.png", png(FAVICON_SIZES[0], IconStyle.SHAPED)),
            PlannedFile("$dir/favicon-32x32.png", png(FAVICON_SIZES[1], IconStyle.SHAPED)),
            PlannedFile("$dir/apple-touch-icon.png", png(APPLE_TOUCH, IconStyle.SQUARE)),
            PlannedFile("$dir/icon-192.png", png(WEB_SMALL, IconStyle.SHAPED)),
            PlannedFile("$dir/icon-512.png", png(WEB_LARGE, IconStyle.SHAPED)),
            PlannedFile("$dir/icon-maskable-512.png", png(WEB_LARGE, IconStyle.SQUARE)),
            PlannedFile("$dir/site.webmanifest", webManifest(appName)),
            PlannedFile("$dir/icons-head.html", HEAD_SNIPPET),
        )
    }

    /** `Contents.json` eines Xcode-Asset-Katalogs. */
    fun contents(images: List<String>): String = buildString {
        append("{\n")
        append("""  "images" : [""").append('\n')
        append(images.joinToString(",\n")).append('\n')
        append("  ],\n")
        append("""  "info" : { "author" : "codeforge", "version" : 1 }""").append('\n')
        append("}\n")
    }

    /** Web-App-Manifest (PWA) mit normalen und maskierbaren Icons. */
    fun webManifest(appName: String): String {
        val name = appName.replace("\\", "\\\\").replace("\"", "\\\"")
        return """
            |{
            |  "name": "$name",
            |  "short_name": "$name",
            |  "icons": [
            |    { "src": "icon-192.png", "sizes": "192x192", "type": "image/png" },
            |    { "src": "icon-512.png", "sizes": "512x512", "type": "image/png" },
            |    { "src": "icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable" }
            |  ],
            |  "display": "standalone"
            |}
            |
        """.trimMargin()
    }

    /** Windows-Symboldatei mit PNG-Einträgen (ab Windows Vista). */
    fun ico(pngs: List<ByteArray>, sizes: List<Int>): ByteArray {
        require(pngs.size == sizes.size && pngs.isNotEmpty())
        val out = ByteArrayOutputStream()
        out.le16(0)
        out.le16(1)
        out.le16(pngs.size)
        var offset = ICO_HEADER + ICO_ENTRY * pngs.size
        pngs.forEachIndexed { i, data ->
            val s = sizes[i]
            val dim = if (s >= ICO_MAX) 0 else s
            out.write(dim)
            out.write(dim)
            out.write(0)
            out.write(0)
            out.le16(1)
            out.le16(ICO_BPP)
            out.le32(data.size)
            out.le32(offset)
            offset += data.size
        }
        pngs.forEach(out::write)
        return out.toByteArray()
    }

    /** macOS-Symboldatei mit PNG-Einträgen. */
    fun icns(entries: List<Pair<String, ByteArray>>): ByteArray {
        val body = ByteArrayOutputStream()
        entries.forEach { (type, data) ->
            body.write(type.toByteArray(Charsets.US_ASCII))
            body.be32(data.size + ICNS_ENTRY_HEADER)
            body.write(data)
        }
        val out = ByteArrayOutputStream()
        out.write("icns".toByteArray(Charsets.US_ASCII))
        out.be32(body.size() + ICNS_ENTRY_HEADER)
        body.writeTo(out)
        return out.toByteArray()
    }

    /** Anzeigename der App aus dem Projektordner (für das Web-Manifest). */
    fun appName(root: File): String = root.name
        .replace('_', ' ')
        .replace('-', ' ')
        .replaceFirstChar { it.titlecase(Locale.ROOT) }

    private fun ByteArrayOutputStream.le16(v: Int) {
        write(v and BYTE)
        write((v shr BITS) and BYTE)
    }

    private fun ByteArrayOutputStream.le32(v: Int) {
        le16(v and SHORT)
        le16((v ushr SHORT_BITS) and SHORT)
    }

    private fun ByteArrayOutputStream.be32(v: Int) {
        for (shift in intArrayOf(BITS * 3, SHORT_BITS, BITS, 0)) write((v ushr shift) and BYTE)
    }

}
