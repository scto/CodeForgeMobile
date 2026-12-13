package {{packageName}}

private class WebPlatform : Platform {
    override val name: String = "Web (Kotlin/JS & Wasm)"
}

actual fun getPlatform(): Platform = WebPlatform()
