import java.util.Properties

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    val csustkitDir = providers.fileContents(layout.settingsDirectory.file("user.properties"))
        .asText.map { contents ->
            Properties().apply { load(contents.reader()) }.getProperty("csustkitDir", "").trim()
        }
    val csustkitMavenRepo = providers.gradleProperty("csustkitMavenRepo")
        .map { settingsDir.resolve(it) }
        .orElse(csustkitDir.orElse("").map { directory ->
            require(directory.isNotEmpty()) {
                "Copy user.properties.template to user.properties and set csustkitDir to the csustkit-rs checkout."
            }
            settingsDir.resolve(directory).resolve("android/build/maven")
        })

    repositories {
        google()
        mavenCentral()
        exclusiveContent {
            forRepository {
                maven {
                    name = "CSUSTKit"
                    setUrl(csustkitMavenRepo.map { it.toURI() })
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
