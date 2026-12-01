import java.util.Properties

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    val csustkitMavenDirectory = providers.fileContents(layout.settingsDirectory.file("user.properties"))
        .asText.orElse("").map { contents ->
            val directory = Properties().apply { load(contents.reader()) }.getProperty("csustkitDir", "")
            settingsDir.resolve(directory).resolve("android/build/maven")
        }

    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content {
                includeModule("com.github.matomo-org", "matomo-sdk-android")
                includeModule("com.github.AppDevNext.Logcat", "LogcatCoreLib")
            }
        }
        exclusiveContent {
            forRepository {
                maven {
                    name = "CSUSTKit"
                    setUrl(csustkitMavenDirectory.map { it.toURI() })
                }
            }
            filter {
                includeModule("com.zhelearn", "csustkit-android")
            }
        }
    }
}

rootProject.name = "CSUSTPlanet-Android"
include(":app")
