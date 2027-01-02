package io.github.lumkit.sweeteditor.highlight.internal

internal object NativeLibraryLoader {
    @Volatile
    private var loaded = false

    fun bundledLibraryResourcePath(): String? = null

    fun loadIfAvailable(): Boolean {
        return try {
            loadComposeJni()
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun loadComposeJni() {
        synchronized(this) {
            if (loaded) return
            System.loadLibrary(NativeBundle.LIBRARY_NAME)
            System.loadLibrary(NativeBundle.COMPOSE_JNI_LIBRARY_NAME)
            loaded = true
        }
    }
}
