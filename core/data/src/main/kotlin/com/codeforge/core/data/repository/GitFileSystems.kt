package com.codeforge.core.data.repository

import com.codeforge.core.domain.storage.SharedStorage
import org.eclipse.jgit.util.FS
import org.eclipse.jgit.util.FS_POSIX
import java.io.File

/**
 * Dateisystem-Wahl für JGit.
 *
 * Der gemeinsame Speicher (`/storage/emulated/…`, `/sdcard`) ist bei Android ein FUSE-Dateisystem ohne symbolische
 * Links. JGit prüft beim Anlegen eines Repos die Link-Unterstützung mit einer Datei `tmplink`; SELinux lehnt das ab
 * (`avc: denied { create } … tclass=lnk_file`), und beim Klonen eines Repos mit Links bricht der Checkout ab.
 * Für solche Pfade nutzt JGit deshalb ein Dateisystem ohne Link-Unterstützung: `core.symlinks = false`, Links werden
 * wie unter Windows als Textdateien mit dem Linkziel ausgecheckt.
 */
internal object GitFileSystems {

    /** Passendes [FS] für ein Arbeitsverzeichnis. */
    fun forDirectory(dir: File): FS = if (SharedStorage.contains(dir.absolutePath)) NoSymlinkFs() else FS.DETECTED

    private class NoSymlinkFs : FS_POSIX {
        constructor() : super()
        constructor(src: FS) : super(src)

        override fun supportsSymlinks(): Boolean = false

        override fun newInstance(): FS = NoSymlinkFs(this)
    }
}
