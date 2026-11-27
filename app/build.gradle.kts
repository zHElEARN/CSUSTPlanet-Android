import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val userConfig = Properties().apply {
    rootProject.file("user.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val signingProperties = Properties().apply {
    rootProject.file("signing.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun apiHost(name: String): String =
    userConfig.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: error("Missing $name in user.properties. Copy user.properties.template and configure both backend hosts.")
fun buildConfigString(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.zhelearn.csustplanet"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.zhelearn.CSUSTPlanet"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        getByName("debug") {
            storeType = "PKCS12"
            storeFile = rootProject.file(signingProperties.getProperty("debug.storeFile", "signing/debug.p12"))
            storePassword = signingProperties.getProperty("debug.storePassword", "android")
            keyAlias = signingProperties.getProperty("debug.keyAlias", "androiddebugkey")
            keyPassword = signingProperties.getProperty("debug.keyPassword", "android")
        }
        create("release") {
            storeType = "PKCS12"
            storeFile = rootProject.file(signingProperties.getProperty("release.storeFile", "signing/release.p12"))
            // Keep these non-null so release builds require signing instead of producing unsigned APKs.
            storePassword = signingProperties.getProperty("release.storePassword", "")
            keyAlias = signingProperties.getProperty("release.keyAlias", "release")
            keyPassword = signingProperties.getProperty("release.keyPassword", "")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "PLANET_API_HOST", buildConfigString(apiHost("planetApiHostDev")))
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "PLANET_API_HOST", buildConfigString(apiHost("planetApiHostProd")))
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.1")
    implementation("androidx.navigation3:navigation3-runtime:1.2.2")
    implementation("androidx.navigation3:navigation3-ui:1.2.2")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("com.zhelearn:csustkit-android:0.1.0")
    implementation("com.patrykandpatrick.vico:compose-m3:3.3.1")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
}
