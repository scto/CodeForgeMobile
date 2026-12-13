import java.io.File

plugins {
    alias(libs.plugins.codeforge.android.library)
    alias(libs.plugins.codeforge.android.hilt)
    alias(libs.plugins.protobuf)
    alias(libs.plugins.codeforge.quality)
}

android {
    namespace = "com.codeforge.core.datastore"

    sourceSets {
        getByName("main") {
            // src/main/proto ist bereits das Standardverzeichnis, das das
            // Protobuf-Gradle-Plugin automatisch erkennt — die explizite srcDir-Angabe
            // hier führte zu einem Konflikt mit der automatischen Task-Generierung.
            //proto {
            //    srcDir("src/main/proto")
            //}
        }
    }
}

dependencies {
    implementation(project(":core:resources"))
    api(libs.androidx.datastore.preferences)
    api(libs.androidx.datastore.proto)
    api(libs.protobuf.javalite)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(project(":core:common"))
}

// protoc dynamisch ermitteln. Das Maven-Artefakt ist ein glibc-Programm und läuft auf Android (Termux, CodeForge
// Mobile) nicht – dort wird das Paket `protobuf` aus dem Terminal benutzt (gleiche Version 35.x wie die Runtime).
// Reihenfolge:
//   1. ausdrücklich: Gradle-Property `codeforge.protoc` oder Umgebungsvariable `PROTOC`
//   2. auf Android: <PREFIX>/bin/protoc – PREFIX aus der Umgebung, aus java.home (…/usr/lib/jvm/<jdk>) oder bekannten
//      App-Ordnern. Der Gradle-Daemon übernimmt die Umgebung des Terminals nicht immer, daher nicht nur $PREFIX.
//   3. sonst (Desktop, CI): das Maven-Artefakt in der Version des Katalogs – reproduzierbar, unabhängig vom PATH.
val isAndroidHost: Boolean = File("/system/bin/linker64").exists() || File("/system/bin/linker").exists()

fun File.isRunnable(): Boolean = isFile && canExecute()

fun findAndroidProtoc(): File? {
    val prefixes = buildList {
        providers.environmentVariable("PREFIX").orNull?.let { add(File(it)) }
        // java.home = <PREFIX>/lib/jvm/java-21-openjdk → <PREFIX>
        System.getProperty("java.home")?.let { File(it).parentFile?.parentFile?.parentFile }?.let(::add)
        add(File("/data/data/com.codeforge.app/files/usr"))
        add(File("/data/user/0/com.codeforge.app/files/usr"))
        add(File("/data/data/com.termux/files/usr"))
    }
    val fromPrefix = prefixes.map { File(it, "bin/protoc") }.firstOrNull { it.isRunnable() }
    val fromPath = providers.environmentVariable("PATH").orNull.orEmpty()
        .split(File.pathSeparator)
        .filter { it.isNotBlank() }
        .map { File(it, "protoc") }
        .firstOrNull { it.isRunnable() }
    return fromPrefix ?: fromPath
}

val explicitProtoc: String? = (providers.gradleProperty("codeforge.protoc").orNull ?: providers.environmentVariable("PROTOC").orNull)
    ?.takeIf { it.isNotBlank() }
val androidProtoc: File? = if (explicitProtoc == null && isAndroidHost) findAndroidProtoc() else null

protobuf {
    protoc {
        when {
            explicitProtoc != null -> path = explicitProtoc
            androidProtoc != null -> path = androidProtoc.absolutePath
            else -> artifact = libs.protobuf.protoc.get().toString()
        }
    }

    generateProtoTasks {
        all().forEach { task ->
            if (isAndroidHost && explicitProtoc == null && androidProtoc == null) {
                task.doFirst {
                    throw GradleException(
                        "protoc nicht gefunden: Auf Android läuft das protoc aus Maven nicht. Im Terminal " +
                            "`pkg install protobuf` ausführen oder den Pfad mit -Pcodeforge.protoc=/pfad/zu/protoc angeben."
                    )
                }
            }
            task.builtins {
                create("java") { option("lite") }
            }
        }
    }
}
