/**
 * Modul: :libs:indexing-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_impl

import android.os.FileObserver
import java.io.Closeable
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Beobachtet einen Projektordner und meldet geänderte Pfade (Datei oder Ordner, auch gelöschte). */
fun interface ProjectWatcherFactory {
    /** Startet die Beobachtung von [root]; [onChange] wird auf einem Hintergrund-Thread aufgerufen. */
    fun watch(root: File, onChange: (String) -> Unit): Closeable
}

/**
 * Rekursiver Beobachter über inotify ([FileObserver] je Ordner, weil inotify nicht rekursiv ist). Erfasst
 * auch Änderungen aus dem Terminal oder anderen Apps. Ignorierte Ordner (build, .git, .gradle …) werden nicht
 * beobachtet; neue Ordner werden automatisch aufgenommen. Bei sehr großen Projekten endet die Beobachtung bei
 * [MAX_DIRECTORIES] Ordnern – Änderungen darüber hinaus erreichen den Index weiter über die App-Meldungen.
 */
internal class InotifyProjectWatcher(private val root: File, private val onChange: (String) -> Unit) : Closeable {

    private val observers = ConcurrentHashMap<String, FileObserver>()

    @Volatile private var closed = false

    init {
        addTree(root)
    }

    private fun addTree(dir: File) {
        if (closed || observers.size >= MAX_DIRECTORIES || !dir.isDirectory) return
        if (dir != root && ProjectScanner.isIgnored(root, dir)) return
        if (observers.containsKey(dir.path)) return
        val observer = DirectoryObserver(dir)
        if (observers.putIfAbsent(dir.path, observer) == null) observer.startWatching()
        dir.listFiles()?.filter { it.isDirectory }?.forEach(::addTree)
    }

    private fun removeTree(path: String) {
        observers.keys.filter { it == path || it.startsWith(path + File.separator) }
            .forEach { observers.remove(it)?.stopWatching() }
    }

    override fun close() {
        closed = true
        observers.values.forEach { it.stopWatching() }
        observers.clear()
    }

    @Suppress("DEPRECATION") // File-Konstruktor erst ab API 29; der String-Konstruktor funktioniert überall.
    private inner class DirectoryObserver(private val dir: File) : FileObserver(dir.path, MASK) {
        override fun onEvent(event: Int, path: String?) {
            if (closed) return
            val type = event and ALL_EVENTS
            if (type and (DELETE_SELF or MOVE_SELF) != 0) {
                removeTree(dir.path)
                onChange(dir.path)
                return
            }
            if (path == null) return
            val child = File(dir, path)
            if (type and (CREATE or MOVED_TO) != 0 && child.isDirectory) addTree(child)
            if (type and (DELETE or MOVED_FROM) != 0) removeTree(child.path)
            if (!ProjectScanner.isIgnored(root, child)) onChange(child.path)
        }
    }

    companion object {
        /** Obergrenze beobachteter Ordner (inotify-Watches sind je App begrenzt). */
        const val MAX_DIRECTORIES = 4_000

        private const val MASK = FileObserver.CREATE or FileObserver.DELETE or FileObserver.CLOSE_WRITE or
            FileObserver.MOVED_FROM or FileObserver.MOVED_TO or FileObserver.DELETE_SELF or FileObserver.MOVE_SELF

        /** Fabrik für die App. */
        val FACTORY = ProjectWatcherFactory { root, onChange -> InotifyProjectWatcher(root, onChange) }
    }
}
