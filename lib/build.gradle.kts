import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.jetbrains.kotlin.plugin.compose)
    alias(libs.plugins.ktlint)
    `maven-publish`
}

group = "nz.eloque.compose-kit"
version = project.findProperty("VERSION") as String? ?: "0.0.0-SNAPSHOT"

val isJitPackBuild = providers.environmentVariable("JITPACK").orNull == "true"

kotlin {
    android {
        namespace = "nz.eloque.compose_kit"
        compileSdk {
            val (api, minor) =
                libs.versions.compileSdk
                    .get()
                    .split(".")
                    .map(String::toInt)
            version = release(api) { minorApiLevel = minor }
        }
        buildToolsVersion = libs.versions.buildTools.get()
        minSdk = 28

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        androidResources {
            enable = true
        }
    }

    iosArm64()
    iosSimulatorArm64()

    wasmJs {
        browser()
        if (!isJitPackBuild) {
            binaries.executable()
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.components.ui.tooling.preview)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            // Material3 Expressive (FloatingActionButtonMenu etc.) used by FabMenu — Android-only
            // for now, as Compose Multiplatform 1.11 doesn't yet expose these APIs.
            implementation(libs.androidx.material3)
            implementation(libs.coil.compose)
            implementation(libs.accompanist.permissions)
        }
    }
}

// Compose Multiplatform resources: generates a public `Res` class so composables can use
// `stringResource(Res.string.compose_kit_*)` across all targets.
compose.resources {
    publicResClass = true
    packageOfResClass = "nz.eloque.compose_kit.resources"
}

// Don't lint generated sources (e.g. the Compose resource accessors).
configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
    filter {
        exclude { it.file.path.contains("generated") }
    }
}

// This MUST be run from a macOS host: the iOS klibs only build on a Mac, so publishing from Linux
// would omit the Apple variants from the module metadata
publishing {
    repositories {
        maven {
            name = "staticRepo"
            url =
                uri(
                    (project.findProperty("mavenRepoDir") as String?)
                        ?: layout.buildDirectory
                            .dir("staticRepo")
                            .get()
                            .asFile.path,
                )
        }
    }
}
