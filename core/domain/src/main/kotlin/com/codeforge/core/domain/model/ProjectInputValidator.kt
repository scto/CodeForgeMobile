// Modul: :core:domain
package com.codeforge.core.domain.model

/** Validierung der Wizard-Eingaben (reine Logik, ohne Android). */
object ProjectInputValidator {

    private val PROJECT_NAME = Regex("^[A-Za-z][A-Za-z0-9_\\-+]{1,50}$")
    private val PACKAGE_NAME = Regex("^[a-zA-Z]+(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    private val VERSION_NAME = Regex("^[0-9A-Za-z][0-9A-Za-z._+-]{0,39}$")
    private const val MAX_VERSION_CODE = 2_100_000_000

    private val JAVA_KEYWORDS = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
        "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
        "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
        "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
        "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
        "volatile", "while", "true", "false", "null"
    )

    /** Fehlerarten bei der Projekteingabe. */
    enum class Error {
        INVALID_NAME, INVALID_PACKAGE, RESERVED_PACKAGE_SEGMENT, DIRECTORY_EXISTS, TARGET_BLANK, COMPOSE_REQUIRES_KOTLIN,
        INVALID_VERSION_CODE, INVALID_VERSION_NAME, TARGET_SDK_BELOW_MIN
    }

    /** Ob [name] ein gültiger Projektname ist. */
    fun isValidProjectName(name: String): Boolean = PROJECT_NAME.matches(name)

    /** Ob [pkg] ein gültiger Package-Name ist. */
    fun isValidPackageName(pkg: String): Boolean = PACKAGE_NAME.matches(pkg)

    /** Ob ein Package-Segment ein reserviertes Java-Schlüsselwort ist. */
    fun hasReservedSegment(pkg: String): Boolean = pkg.split('.').any { it in JAVA_KEYWORDS }

    /** Schlägt aus Vorlagenname und Projektname einen Package-Namen vor (`com.<vorlage>.<projekt>`). */
    fun suggestPackageName(templateLabel: String, projectName: String): String {
        val template = templateLabel.lowercase().replace("project", "").replace("activity", "")
            .trim().replace(Regex("[^a-z0-9]"), "")
        val project = projectName.lowercase().replace(Regex("[^a-z0-9]"), "")
        val prefix = if (template.isNotEmpty() && template[0].isLetter()) "com.$template" else "com.example"
        return if (project.isNotEmpty() && project[0].isLetter()) "$prefix.$project" else prefix
    }

    /**
     * Prüft [request]; [directoryExists] entkoppelt vom Dateisystem (Aufrufer liefert die Antwort
     * für `<targetDir>/<projectName>`).
     */
    fun validate(request: ProjectRequest, directoryExists: (String) -> Boolean): Map<Field, Error> {
        val errors = LinkedHashMap<Field, Error>()
        if (!isValidProjectName(request.projectName)) errors[Field.PROJECT_NAME] = Error.INVALID_NAME
        if (!isValidPackageName(request.packageName)) errors[Field.PACKAGE_NAME] = Error.INVALID_PACKAGE
        else if (hasReservedSegment(request.packageName)) errors[Field.PACKAGE_NAME] = Error.RESERVED_PACKAGE_SEGMENT
        if (request.targetDir.isBlank()) errors[Field.TARGET_DIR] = Error.TARGET_BLANK
        else if (Field.PROJECT_NAME !in errors && directoryExists(request.projectName)) errors[Field.TARGET_DIR] = Error.DIRECTORY_EXISTS
        // Nur prüfen, wenn die Vorlage überhaupt Kotlin/Java kennt – Flutter-Vorlagen (Dart) haben keine Sprachwahl.
        val template = request.template
        if (template.supportsKotlin && !template.supportsJava && request.language == ProjectLanguage.JAVA) {
            errors[Field.LANGUAGE] = Error.COMPOSE_REQUIRES_KOTLIN
        }
        if (request.versionCode !in 1..MAX_VERSION_CODE) errors[Field.VERSION_CODE] = Error.INVALID_VERSION_CODE
        if (!VERSION_NAME.matches(request.versionName)) errors[Field.VERSION_NAME] = Error.INVALID_VERSION_NAME
        if (request.targetSdk in 1 until request.minSdk) errors[Field.TARGET_SDK] = Error.TARGET_SDK_BELOW_MIN
        return errors
    }

    /** Eingabefelder, denen ein Fehler zugeordnet wird. */
    enum class Field { PROJECT_NAME, PACKAGE_NAME, TARGET_DIR, LANGUAGE, VERSION_CODE, VERSION_NAME, TARGET_SDK }
}
