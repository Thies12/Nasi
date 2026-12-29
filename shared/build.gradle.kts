import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    // Beide doelen draaien op Java. In jvmCommon staat daarom bijna alles (java.io, smbj);
    // androidMain en desktopMain vullen alleen in wat per apparaat verschilt.
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("jvmCommon") {
                withAndroidTarget()
                withJvm()
            }
        }
    }

    sourceSets {
        // De Res-klasse (letters, plaatjes) wordt voor commonMain gemaakt.
        commonMain.dependencies {
            api(libs.cmp.runtime)
            api(libs.cmp.resources)
        }
        val jvmCommonMain by getting {
            dependencies {
                api(libs.cmp.foundation)
                api(libs.cmp.ui)
                api(libs.cmp.material3)
                api(libs.cmp.icons)
                api(libs.cmp.lifecycle.runtime)
                api(libs.cmp.lifecycle.viewmodel)
                api(libs.cmp.lifecycle.savedstate)
                api(libs.coil.compose)
                api(libs.smbj)
                api(libs.dcerpc)
                api(libs.serialization.json)
                api(libs.coroutines.core)
            }
        }
        androidMain.dependencies {
            implementation(libs.core.ktx)
            implementation(libs.activity.compose)
        }
        val androidUnitTest by getting {
            dependencies { implementation(libs.junit) }
        }
        val desktopTest by getting {
            kotlin.srcDir("src/testSupport/kotlin")
            dependencies {
                implementation(libs.junit)
                implementation(libs.coroutines.test)
            }
        }
    }
}

android {
    namespace = "nl.nasi.app.shared"
    compileSdk = 36
    defaultConfig { minSdk = 29 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "nl.nasi.app.res"
}

// De integratietests hangen van de testserver af: altijd opnieuw draaien.
tasks.withType<Test>().configureEach {
    outputs.upToDateWhen { false }
    val large = findProperty("nasi.groot") as String?
    if (large != null) {
        maxHeapSize = findProperty("nasi.heap") as String? ?: "256m"
        systemProperty("nasi.groot", large)
        testLogging.showStandardStreams = true
    }
}
