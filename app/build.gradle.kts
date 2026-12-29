import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val UPDATE_API = "https://api.github.com/repos/Thies12/Nasi"

// Ondertekenen kan alleen als keystore.properties in de hoofdmap staat, of met -Pnasi.keystore=<pad>.
val keystoreFile = rootProject.file(findProperty("nasi.keystore") ?: "keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

val proef = findProperty("nasi.proef") == "true"

android {
    namespace = "nl.nasi.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "nl.nasi.app"
        minSdk = 29
        targetSdk = 36
        // Met -Pnasi.versionCode / -Pnasi.versionName maak je een testuitgave voor de updatefunctie.
        versionCode = (findProperty("nasi.versionCode") as String?)?.toInt() ?: 10
        versionName = findProperty("nasi.versionName") as String? ?: "1.5.0"
        buildConfigField("String", "UPDATE_API", "\"$UPDATE_API\"")
        // Chromecast staat aan; met -Pnasi.cast=false bouw je zonder.
        buildConfigField("boolean", "READ_ONLY", "false")
        buildConfigField("String", "WRITABLE_TEST_NAS", "\"\"")
        buildConfigField("boolean", "CAST", (findProperty("nasi.cast") != "false").toString())
        // Alleen testversies vullen deze twee (zie debug); in de uitgave altijd leeg.
        buildConfigField("String", "TV_TEST", "\"\"")
        buildConfigField("String", "TV_SERVE", "\"\"")
        buildConfigField("String", "SONOS_TEST", "\"\"")
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = keystoreFile.resolveSibling(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // De testversie zet nooit iets op een echte NAS; alleen de test-NAS van de emulator mag beschreven worden.
            buildConfigField("boolean", "READ_ONLY", "true")
            buildConfigField("String", "WRITABLE_TEST_NAS", "\"10.0.2.2:1445\"")
            // Naast de uitgebrachte app te installeren; met -Pnasi.proef=true als aparte proefversie.
            applicationIdSuffix = if (proef) ".proef" else ".test"
            // Alleen in testversies kan een nep-updateserver opgegeven worden.
            val testApi = findProperty("nasi.updateApi") as String? ?: UPDATE_API
            buildConfigField("String", "UPDATE_API", "\"$testApi\"")
            buildConfigField("boolean", "CAST", (findProperty("nasi.cast") != "false").toString())
            // Proeven tussen emulator en een tv die niet op hetzelfde netwerk zit (host:poort).
            buildConfigField("String", "TV_TEST", "\"${findProperty("nasi.tvTest") ?: ""}\"")
            buildConfigField("String", "TV_SERVE", "\"${findProperty("nasi.tvServe") ?: ""}\"")
            // Een vaste (nep)speaker van tools/nep-sonos.py (host:poort).
            buildConfigField("String", "SONOS_TEST", "\"${findProperty("nasi.sonosTest") ?: ""}\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // De proefversie heeft een eigen naam.
    if (proef) sourceSets.getByName("debug").res.setSrcDirs(listOf("src/proef/res"))

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // De nep-NAS voor de integratietests staat bij de gedeelde module.
    sourceSets.getByName("test").java.srcDir("../shared/src/testSupport/kotlin")

    testOptions {
        unitTests.all {
            // De integratietests hangen van de testserver af: altijd opnieuw draaien.
            it.outputs.upToDateWhen { false }
            // De proef met heel veel bestanden draait alleen met -Pnasi.groot=500000 (het aantal), met weinig
            // geheugen; meer of minder met -Pnasi.heap=512m.
            val large = findProperty("nasi.groot") as String?
            if (large != null) {
                it.maxHeapSize = findProperty("nasi.heap") as String? ?: "256m"
                it.systemProperty("nasi.groot", large)
                it.testLogging.showStandardStreams = true
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":link"))
    implementation(project(":shared"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource)
    implementation(libs.media3.cast)
    implementation(libs.cast.framework)
    implementation(libs.mediarouter)

    implementation(libs.work.runtime)
    implementation(libs.coil.compose)
    implementation(libs.smbj)
    implementation(libs.dcerpc)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
