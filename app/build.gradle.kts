import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val UPDATE_API = "https://api.github.com/repos/Thies12/Nasi"

// Ondertekenen kan alleen als keystore.properties in de hoofdmap staat.
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

android {
    namespace = "nl.nasi.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "nl.nasi.app"
        minSdk = 29
        targetSdk = 36
        // Met -Pnasi.versionCode / -Pnasi.versionName maak je een testuitgave voor de updatefunctie.
        versionCode = (findProperty("nasi.versionCode") as String?)?.toInt() ?: 2
        versionName = findProperty("nasi.versionName") as String? ?: "1.1.0"
        buildConfigField("String", "UPDATE_API", "\"$UPDATE_API\"")
        // Chromecast is nog niet af: uit, tenzij je met -Pnasi.cast=true bouwt.
        buildConfigField("boolean", "CAST", "false")
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Alleen in testversies kan een nep-updateserver opgegeven worden.
            val testApi = findProperty("nasi.updateApi") as String? ?: UPDATE_API
            buildConfigField("String", "UPDATE_API", "\"$testApi\"")
            buildConfigField("boolean", "CAST", (findProperty("nasi.cast") == "true").toString())
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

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

    testOptions {
        unitTests.all {
            // De integratietests hangen van de testserver af: altijd opnieuw draaien.
            it.outputs.upToDateWhen { false }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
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
