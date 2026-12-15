package com.codeforge.plugin.hex

/**
 * Byte-Puffer mit Rückgängig/Wiederholen.
 *
 * Jede Änderung ist ein [Splice] (an [Splice.offset] werden [Splice.removed] entfernt und [Splice.inserted] eingefügt).
 * Ersetzen, Einfügen und Löschen sind Sonderfälle davon; Rückgängig wendet den umgekehrten Splice an.
 */
class HexDocument(initial: ByteArray) {

    /** Eine Änderung am Puffer. */
    data class Splice(val offset: Int, val removed: ByteArray, val inserted: ByteArray) {
        fun inverse(): Splice = Splice(offset, inserted, removed)

        override fun equals(other: Any?): Boolean =
            other is Splice && offset == other.offset && removed.contentEquals(other.removed) && inserted.contentEquals(other.inserted)

        override fun hashCode(): Int = (offset * 31 + removed.contentHashCode()) * 31 + inserted.contentHashCode()
    }

    private var data: ByteArray = initial.copyOf()
    private var length: Int = initial.size
    private val undoStack = ArrayDeque<Splice>()
    private val redoStack = ArrayDeque<Splice>()
    private var savedDepth = 0

    /** Zahl der Bytes. */
    val size: Int get() = length

    /** Änderungen seit dem letzten Speichern (bzw. Laden). */
    val isDirty: Boolean get() = undoStack.size != savedDepth

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Byte an [index] als 0..255. */
    operator fun get(index: Int): Int {
        require(index in 0 until length) { "Offset $index außerhalb 0..${length - 1}" }
        return data[index].toInt() and BYTE_MASK
    }

    /** Kopie von höchstens [count] Bytes ab [offset] (kürzer am Dateiende). */
    fun slice(offset: Int, count: Int): ByteArray {
        if (offset >= length || count <= 0) return ByteArray(0)
        val end = minOf(length, offset + count)
        return data.copyOfRange(offset, end)
    }

    /** Gesamter Inhalt (Kopie). */
    fun toByteArray(): ByteArray = data.copyOf(length)

    /** Ersetzt ab [offset] so viele Bytes, wie [bytes] lang ist (am Ende wird angehängt). */
    fun replace(offset: Int, bytes: ByteArray) {
        require(offset in 0..length) { "Offset $offset außerhalb 0..$length" }
        val removeCount = minOf(bytes.size, length - offset)
        apply(Splice(offset, slice(offset, removeCount), bytes.copyOf()))
    }

    /** Fügt [bytes] vor [offset] ein. */
    fun insert(offset: Int, bytes: ByteArray) {
        require(offset in 0..length) { "Offset $offset außerhalb 0..$length" }
        if (bytes.isEmpty()) return
        apply(Splice(offset, ByteArray(0), bytes.copyOf()))
    }

    /** Löscht [count] Bytes ab [offset]. */
    fun delete(offset: Int, count: Int) {
        require(offset in 0 until length) { "Offset $offset außerhalb 0..${length - 1}" }
        val n = minOf(count, length - offset)
        if (n <= 0) return
        apply(Splice(offset, slice(offset, n), ByteArray(0)))
    }

    /** Macht die letzte Änderung rückgängig; liefert den Offset der Änderung oder `null`. */
    fun undo(): Int? {
        val s = undoStack.removeLastOrNull() ?: return null
        splice(s.inverse())
        redoStack.addLast(s)
        return s.offset
    }

    /** Stellt die zuletzt rückgängig gemachte Änderung wieder her. */
    fun redo(): Int? {
        val s = redoStack.removeLastOrNull() ?: return null
        splice(s)
        undoStack.addLast(s)
        return s.offset
    }

    /** Merkt den aktuellen Stand als gespeichert. */
    fun markSaved() {
        savedDepth = undoStack.size
    }

    private fun apply(s: Splice) {
        if (s.removed.isEmpty() && s.inserted.isEmpty()) return
        if (s.removed.contentEquals(s.inserted)) return
        splice(s)
        // Gespeicherter Stand lag im verworfenen Wiederholen-Zweig → nicht mehr erreichbar.
        if (savedDepth > undoStack.size) savedDepth = -1
        undoStack.addLast(s)
        redoStack.clear()
    }

    private fun splice(s: Splice) {
        val delta = s.inserted.size - s.removed.size
        val newLength = length + delta
        if (newLength > data.size) data = data.copyOf(maxOf(newLength, data.size * 2, MIN_CAPACITY))
        val tailFrom = s.offset + s.removed.size
        System.arraycopy(data, tailFrom, data, s.offset + s.inserted.size, length - tailFrom)
        System.arraycopy(s.inserted, 0, data, s.offset, s.inserted.size)
        length = newLength
    }

    private companion object {
        const val BYTE_MASK = 0xFF
        const val MIN_CAPACITY = 16
    }
}
