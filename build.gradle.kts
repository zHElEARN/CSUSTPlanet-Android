buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("androidx.room") version "2.8.5" apply false
    id("com.mikepenz.aboutlibraries.plugin.android") version "15.3.0" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
    id("com.android.application") version "9.5.2" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
}
