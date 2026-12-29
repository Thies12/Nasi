import java.security.MessageDigest
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val appVersion = "1.5.0"

// Alleen een uitgave (-Pnasi.release=true, als geïnstalleerd programma) mag op een echte NAS schrijven.
val release = findProperty("nasi.release") == "true"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// libmpv speelt muziek en video. Het is 104 MB en staat niet in git; zie fetchMpv. Zonder dit bestand bouwt
// Nasi ook, en opent het media in een ander programma.
val mpvFolder = file((findProperty("nasi.mpv") as String?) ?: rootProject.file("../windows-onderdelen/mpv/uitgepakt"))
val mpvSha256 = "6dcb58879f271f1b8f9052406a6d20b0b57dcc0e7f7d4f6eb69d79b620473940"
val resources = layout.buildDirectory.dir("appResources")

fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1 shl 20)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

val appResources = tasks.register<Sync>("nasiResources") {
    val dll = mpvFolder.resolve("libmpv-2.dll")
    into(resources)
    from("licenties") { into("common/licenties") }
    if (dll.isFile) from(dll) { into("windows") }
    doFirst {
        if (!dll.isFile) logger.warn("Geen libmpv-2.dll in $mpvFolder: deze build speelt zelf niets af.")
        else check(sha256(dll) == mpvSha256) { "libmpv-2.dll in $mpvFolder is niet de vastgezette versie." }
    }
}

// Haalt de vastgezette libmpv (LGPL) op en controleert hem: gradlew :desktop:fetchMpv
tasks.register("fetchMpv") {
    val name = "mpv-dev-lgpl-x86_64-20261229-git-79b6025643.7z"
    val url = "https://github.com/zhongfly/mpv-winbuild/releases/download/2026-12-29-79b6025643/$name"
    val archiveSha256 = "e58e938cec92ae544b07a35388643a4a257247ebe6a902e9e1cbcc3acd680487"
    val target = mpvFolder
    doLast {
        val archive = target.parentFile.resolve(name)
        target.mkdirs()
        if (!archive.isFile) {
            uri(url).toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
        }
        check(sha256(archive) == archiveSha256) { "$archive klopt niet; verwijder het en probeer opnieuw." }
        // De tar van Windows kan ook 7z uitpakken.
        val tar = File(System.getenv("SystemRoot"), "System32/tar.exe").path
        check(ProcessBuilder(tar, "-xf", archive.path, "-C", target.path).inheritIO().start().waitFor() == 0)
        check(sha256(target.resolve("libmpv-2.dll")) == mpvSha256) { "libmpv-2.dll klopt niet." }
    }
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(appResources) }
tasks.withType<Test>().configureEach {
    dependsOn(appResources)
    systemProperty("nasi.mpv.dir", resources.get().dir("windows").asFile.path)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.cmp.navigation)
    implementation(libs.coroutines.swing)
    implementation(libs.jna.platform)

    testImplementation(libs.junit)
    testImplementation(libs.cmp.ui.test)
    testImplementation(libs.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "nl.nasi.desktop.MainKt"
        jvmArgs += "-Dnasi.version=$appVersion"
        if (release) jvmArgs += "-Dnasi.release=true"
        // Alleen voor proeven: de gegevens ergens anders bewaren.
        (findProperty("nasi.data") as String?)?.let { jvmArgs += "-Dnasi.data=$it" }
        nativeDistributions {
            appResourcesRootDir.set(resources)
            // Voor het installatiebestand: een eigen Java gaat mee.
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Nasi"
            packageVersion = appVersion
            description = "Bestanden op je eigen NAS"
            vendor = "Nasi"
            modules(
                "java.compiler", "java.instrument", "java.naming", "java.rmi", "java.security.jgss", "java.sql",
                "jdk.unsupported", "jdk.crypto.ec",
            )
            windows {
                iconFile.set(file("icons/nasi.ico"))
                menu = true
                menuGroup = "Nasi"
                shortcut = true
                perUserInstall = true
                // Onder %LOCALAPPDATA%\Programs: %LOCALAPPDATA%\Nasi zelf is de map met instellingen.
                installationPath = "Programs\\Nasi"
                // Blijft gelijk, zodat een nieuwe uitgave de oude vervangt.
                upgradeUuid = "6f1c2b0e-9a57-4f3e-8c2d-6b7a1d0e4c21"
            }
        }
    }
}

// Bij het installeren vragen of er een snelkoppeling op het bureaublad moet komen.
tasks.withType<AbstractJPackageTask>().configureEach {
    if (targetFormat != TargetFormat.AppImage) freeArgs.add("--win-shortcut-prompt")
}

// Het installatiebestand zoals het bij een uitgave hoort, met zijn controlesom: -Pnasi.release=true is nodig.
tasks.register("windowsInstaller") {
    dependsOn("packageExe")
    val built = layout.buildDirectory.file("compose/binaries/main/exe/Nasi-$appVersion.exe")
    val folder = layout.buildDirectory.dir("installer")
    val isRelease = release
    val mpv = mpvFolder.resolve("libmpv-2.dll")
    doLast {
        check(isRelease) { "Bouw de installer met -Pnasi.release=true." }
        check(mpv.isFile) { "Zonder libmpv geen uitgave; zie fetchMpv." }
        val target = folder.get().asFile.apply { mkdirs() }.resolve("Nasi-Windows-$appVersion.exe")
        built.get().asFile.copyTo(target, overwrite = true)
        File(target.path + ".sha256").writeText("${sha256(target)}  ${target.name}\n")
    }
}

// Schermafbeeldingen van de echte schermen tegen de test-NAS: -Pnasi.screens=<map>.
tasks.withType<Test>().configureEach {
    val screens = findProperty("nasi.screens") as String?
    if (screens != null) {
        systemProperty("nasi.screens", screens)
        systemProperty("kotlinx.coroutines.test.default_timeout", "5m")
        outputs.upToDateWhen { false }
        testLogging.showStandardStreams = true
    }
}
