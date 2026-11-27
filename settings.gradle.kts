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
