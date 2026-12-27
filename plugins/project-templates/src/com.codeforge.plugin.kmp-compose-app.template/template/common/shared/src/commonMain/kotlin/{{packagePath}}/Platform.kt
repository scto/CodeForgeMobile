package {{packageName}}

/** Plattform, auf der die App läuft. */
interface Platform {
    val name: String
}

/** Je Plattform implementiert (androidMain, jvmMain, iosMain, webMain). */
expect fun getPlatform(): Platform
