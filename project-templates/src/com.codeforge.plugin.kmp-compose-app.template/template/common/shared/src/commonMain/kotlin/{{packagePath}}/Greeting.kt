package {{packageName}}

/** Begrüßung mit dem Namen der Plattform. */
class Greeting {
    private val platform = getPlatform()

    fun greet(): String = "Hello, ${platform.name}!"
}
