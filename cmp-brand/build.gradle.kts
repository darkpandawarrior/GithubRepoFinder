plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// Why this is its own module: Compose Multiplatform resources (the typefaces) are not published for watchOS, and
// :cmp-shared declares watchOS targets for its non-UI code. This module carries only the five targets that render
// Compose, so the generated `Res` class compiles everywhere it is built.
kotlin {
    jvm()
    wasmJs {
        browser()
        // The Compose plugin fails the build without a declared executable once compose UI is on a wasmJs
        // classpath (CMP-4906, `checkComposeUiTestConfigurationForWasmJs`); same fix as :cmp-shared.
        binaries.executable()
    }
    iosArm64()
    iosSimulatorArm64()

    android {
        namespace = "com.pandalai.trove.brand"
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) { minorApiLevel = 2 }
        }
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        // Compose resources (the typefaces) ride in the Android assets, which this library plugin leaves off by default.
        androidResources { enable = true }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            api("com.siddharth.kmp:designsystem:1.0.0")
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

compose.resources {
    packageOfResClass = "com.pandalai.trove.brand.resources"
    generateResClass = always
}
