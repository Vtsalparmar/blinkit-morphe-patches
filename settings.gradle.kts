rootProject.name = "blinkit-morphe-patches"

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

plugins {
    // Official Gradle Plugin Portal publication (since 2026-12-09).
    id("software.morphe.patches") version "2.3.0"
}

configure<app.morphe.patches.gradle.SettingsExtension> {
    extensions {
        proguardFiles(rootProject.projectDir.resolve("extensions/proguard-rules.pro").toString())
    }
}

// Keep the device-compatible 2.8.2 patcher coordinate in libs.versions.toml.
// Older patcher versions are still hosted on GitHub Packages, not Maven Central.
// Use the actual upstream publishing repository for this exact module rather
// than depending exclusively on the legacy dummy /registry endpoint.
val patcherUser = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
val patcherKey = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
if (patcherUser != null && patcherKey != null) {
    dependencyResolutionManagement.repositories.apply {
        exclusiveContent {
            forRepository {
                maven {
                    name = "LegacyMorphePatcher"
                    url = uri("https://maven.pkg.github.com/MorpheApp/morphe-patcher")
                    credentials {
                        username = patcherUser
                        password = patcherKey
                    }
                }
            }
            filter { includeModule("app.morphe", "morphe-patcher") }
        }
    }
}
