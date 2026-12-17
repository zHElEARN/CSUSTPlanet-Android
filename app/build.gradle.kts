import java.util.Properties
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import com.mikepenz.aboutlibraries.plugin.AboutLibrariesTask

plugins {
    id("com.android.application")
    id("androidx.room")
    id("com.mikepenz.aboutlibraries.plugin.android")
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
fun buildConfigString(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
fun buildConfigInt(propertyName: String): String = userConfig.getProperty(propertyName)?.trim()?.toIntOrNull()?.toString() ?: "0"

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
        versionCode = 40
        versionName = "3.0.1"
        buildConfigField("String", "APP_UPDATE_PAGE_URL", buildConfigString(userConfig.getProperty("appUpdatePageUrl", "")))
        buildConfigField("String", "MATOMO_URL", buildConfigString(userConfig.getProperty("matomoUrl", "")))
        buildConfigField("int", "MATOMO_SITE_ID", buildConfigInt("matomoSiteId"))
        buildConfigField("int", "MATOMO_APP_VERSION_DIMENSION_ID", buildConfigInt("matomoAppVersionDimensionId"))
        buildConfigField("int", "MATOMO_APP_ENVIRONMENT_DIMENSION_ID", buildConfigInt("matomoAppEnvironmentDimensionId"))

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
            buildConfigField("String", "PLANET_API_HOST", buildConfigString(userConfig.getProperty("planetApiHostDev", "")))
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "PLANET_API_HOST", buildConfigString(userConfig.getProperty("planetApiHostProd", "")))
            optimization {
                enable = true
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3.adaptive:adaptive-layout")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.lifecycle:lifecycle-process:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.1")
    implementation("androidx.navigation3:navigation3-runtime:1.2.2")
    implementation("androidx.navigation3:navigation3-ui:1.2.2")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("com.zhelearn:csustkit-android:0.1.0")
    implementation("com.github.matomo-org:matomo-sdk-android:4.4")
    implementation("com.patrykandpatrick.vico:compose-m3:3.3.1")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")
    implementation("ovh.plrapps:mapcompose:3.2.8")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
}

val rustDir = rootProject.projectDir.resolve(userConfig.getProperty("csustkitDir", ""))
val rustLicenseConfig = rootProject.layout.projectDirectory.file("licenses/cargo-about.toml")
val rustLicenseOutput = layout.buildDirectory.file("generated/openSourceLicenses/cargo.json")
val generateRustLicenses = tasks.register<Exec>("generateRustLicenses") {
    outputs.file(rustLicenseOutput)
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    doFirst {
        rustLicenseOutput.get().asFile.parentFile.mkdirs()
        commandLine("cargo", "about", "generate",
            "--manifest-path", rustDir.resolve("Cargo.toml"), "--config", rustLicenseConfig.asFile,
            "--locked", "--features", "uniffi", "--format", "json",
            "--output-file", rustLicenseOutput.get().asFile)
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                output.versionName.zip(output.versionCode) { versionName, versionCode ->
                    "CSUSTPlanet-v$versionName-build$versionCode-${variant.buildType}.apk"
                }
            )
        }
    }
    onVariants(selector().withBuildType("debug")) { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        tasks.named<AboutLibrariesTask>("prepareLibraryDefinitions$variantName") {
            enabled = false
            outputDirectory.set(layout.buildDirectory.dir("generated/disabledAboutLibraries/${variant.name}"))
        }
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val generateAndroidLicenses = tasks.named<AboutLibrariesTask>("prepareLibraryDefinitions$variantName") {
            outputs.upToDateWhen { false }
            outputs.cacheIf { false }
        }
        val mergeLicenses = tasks.register<MergeOpenSourceLicenses>("merge${variantName}OpenSourceLicenses") {
            dependsOn(generateRustLicenses)
            outputs.upToDateWhen { false }
            outputs.cacheIf { false }
            androidLicenses.set(generateAndroidLicenses.flatMap { it.outputDirectory.file("raw/aboutlibraries.json") })
            rustLicenses.set(rustLicenseOutput)
            outputDirectory.set(layout.buildDirectory.dir("generated/openSourceLicenses/${variant.name}/assets"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(mergeLicenses, MergeOpenSourceLicenses::outputDirectory)
    }
}

abstract class MergeOpenSourceLicenses : DefaultTask() {
    @get:InputFile abstract val androidLicenses: RegularFileProperty
    @get:InputFile abstract val rustLicenses: RegularFileProperty
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun merge() {
        @Suppress("UNCHECKED_CAST")
        fun obj(value: Any?): Map<String, Any?> = value as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        fun arr(value: Any?): List<Any?> = value as? List<Any?> ?: emptyList()
        val parser = JsonSlurper()
        val android = obj(parser.parse(androidLicenses.get().asFile))
        val rust = obj(parser.parse(rustLicenses.get().asFile))
        val androidTexts = obj(android["licenses"])
        val records = mutableListOf<Map<String, Any?>>()
        for (raw in arr(android["libraries"])) {
            val library = obj(raw)
            // The Cargo entry includes this same library and its actual license files.
            if (library["uniqueId"] == "com.zhelearn:csustkit-android") continue
            val texts = arr(library["licenses"]).map { id ->
                val license = obj(androidTexts[id] ?: emptyMap<String, Any>())
                mapOf("name" to (license["name"] ?: id), "text" to license["content"])
            }
            records += mapOf("id" to "gradle:${library["uniqueId"]}", "name" to library["name"], "licenses" to texts)
        }
        val rustTexts = mutableMapOf<String, MutableList<Map<String, Any?>>>()
        for (raw in arr(rust["licenses"])) {
            val license = obj(raw)
            for (user in arr(license["used_by"])) {
                val crate = obj(obj(user)["crate"])
                val id = crate["id"] as String
                val text = mapOf("name" to license["name"], "text" to license["text"])
                rustTexts.getOrPut(id) { mutableListOf() }.let { if (text !in it) it.add(text) }
            }
        }
        for (raw in arr(rust["crates"])) {
            val crate = obj(obj(raw)["package"])
            val name = crate["name"] as String
            val version = crate["version"] as String
            records += mapOf("id" to "cargo:$name@$version", "name" to name,
                "licenses" to rustTexts[crate["id"]].orEmpty())
        }
        require(records.any { (it["id"] as String).startsWith("cargo:csustkit@") && (it["licenses"] as List<*>).isNotEmpty() }) {
            "Missing CSUSTKit license information"
        }
        val destination = outputDirectory.file("open_source_licenses.json").get().asFile
        destination.parentFile.mkdirs()
        destination.writeText(JsonOutput.toJson(mapOf("libraries" to records)), Charsets.UTF_8)
    }
}
