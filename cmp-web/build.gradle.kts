import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "cmpWeb"
        browser {
            commonWebpackConfig {
                outputFileName = "cmpWeb.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":cmp-shared"))
            implementation(compose.ui)
            implementation(tk.sqlite.web)
            implementation(tk.kotlinx.browser)
            // Room 3 ships no worker; this local package is the one the toolkit's offline-outbox tests use.
            implementation(npm("sqlite-wasm-worker", layout.projectDirectory.dir("web-worker").asFile))
        }
    }
}
