import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(tk.plugins.ksp)
    alias(tk.plugins.room3)
    alias(tk.plugins.roborazzi)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    jvm()

    // Library target — :cmp-web owns the executable() + index.html; browser() here just lets
    // the Kotlin/Wasm tooling (npm install, distribution tasks) see this as a JS-consuming module.
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        // Required for wasmJsBrowserTest: without a declared executable, the Compose Gradle plugin's
        // Skiko-runtime check fails the test task outright (CMP-4906) since Compose UI can't load its
        // renderer from a bare klib. Compose Multiplatform 1.12.0-rc01 promoted that check to a
        // hard build failure (`checkComposeUiTestConfigurationForWasmJs`), so this is no longer
        // optional. Same fix kmp-toolkit's :designsystem already carries.
        binaries.executable()
    }

    android {
        namespace = "com.pandalai.trove.shared"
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
    }

    // This module declares the iOS TARGETS but produces no framework — :cmp-ios is the umbrella
    // that does that, and it export()s this module. Keeping exactly one framework in the build
    // means there is exactly one answer to "what does Xcode link against".
    //
    // iosArm64/iosSimulatorArm64 get the Compose UI (below); iosX64 is kept as a bare
    // Kotlin/Native target only — Compose Multiplatform publishes no iosX64 artifacts
    // (org.jetbrains.compose.{runtime,foundation,ui}), so App() can't run there.
    // ponytail: scaffold-only until Compose ships iosX64, or drop it if Intel sim support
    // isn't actually needed.
    iosArm64()
    iosSimulatorArm64()
    iosX64()

    // Compile targets only, same reason as iosX64 above — Compose Multiplatform publishes no
    // watchOS artifacts at all. Ready for shared non-UI logic (commonMain); no UI shell.
    watchosArm64()
    watchosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }

        // Compose UI lives here, not in commonMain, so it is only on the classpath of targets Compose
        // Multiplatform supports (android, jvm, iosArm64, iosSimulatorArm64, wasmJs). Every kmp-toolkit
        // module the showcase puts on a screen is a dependency of this source set.
        val composeMain =
            create("composeMain") {
                dependsOn(commonMain.get())
                dependencies {
                    implementation(compose.runtime)
                    implementation(compose.foundation)
                    implementation(compose.material3)
                    implementation(compose.ui)
                    implementation(libs.ui.tooling.preview.mp)
                    implementation(libs.ui.backhandler.mp)
                    implementation(libs.jetbrains.navigation3.ui)
                    implementation(libs.jetbrains.lifecycle.viewmodel.compose)
                    implementation(libs.jetbrains.lifecycle.runtime.compose)
                    implementation(tk.ktor.client.core)
                    implementation(tk.ktor.client.logging)
                    implementation(tk.kotlinx.serialization.json)
                    implementation(tk.kotlinx.collections.immutable)
                    implementation(tk.room3.runtime)
                    api(project(":cmp-brand"))
                    api("com.siddharth.kmp:result:1.0.0")
                    api("com.siddharth.kmp:common:1.0.0")
                    api("com.siddharth.kmp:mvi-core:1.0.0")
                    api("com.siddharth.kmp:network:1.0.0")
                    api("com.siddharth.kmp:store:1.0.0")
                    api("com.siddharth.kmp:netlog:1.0.0")
                    api("com.siddharth.kmp:charts:1.0.0")
                    api("com.siddharth.kmp:designsystem:1.0.0")
                    api("com.siddharth.kmp:device-integrity:1.0.0")
                    api("com.siddharth.kmp:feedback:1.0.0")
                    api("com.siddharth.kmp:offline-outbox:1.0.0")
                    api("com.siddharth.kmp:offline-sync:1.0.0")
                }
            }
        androidMain.get().dependsOn(composeMain)
        jvmMain.get().dependsOn(composeMain)
        getByName("wasmJsMain").dependsOn(composeMain)

        // The two iOS targets share one source set for the database builder (NSHomeDirectory, no Context).
        val iosComposeMain = create("iosComposeMain") { dependsOn(composeMain) }
        getByName("iosArm64Main").dependsOn(iosComposeMain)
        getByName("iosSimulatorArm64Main").dependsOn(iosComposeMain)

        // Android, desktop and iOS have the encrypted `settings` and the `auth` token store; the browser does not (see
        // WebServices). One source set so the three share SettingsServices instead of writing it three times.
        val persistMain =
            create("persistMain") {
                dependsOn(composeMain)
                dependencies {
                    api("com.siddharth.kmp:auth:1.0.0")
                    api("com.siddharth.kmp:settings:1.0.0")
                }
            }
        androidMain.get().dependsOn(persistMain)
        jvmMain.get().dependsOn(persistMain)
        iosComposeMain.dependsOn(persistMain)

        androidMain.dependencies { implementation(tk.sqlite.bundled) }
        jvmMain.dependencies { implementation(tk.sqlite.bundled) }
        iosComposeMain.dependencies { implementation(tk.sqlite.bundled) }
        getByName("wasmJsMain").dependencies { api(tk.sqlite.web) }

        // Tests for composeMain code run on the JVM: jvmTest sees jvmMain's full dependency graph.
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(tk.ktor.client.mock)
            implementation(tk.ktor.client.logging)
            // Screen baselines: every screen rendered on the desktop Compose renderer and diffed against a committed image.
            implementation(compose.desktop.currentOs)
            implementation("org.jetbrains.compose.ui:ui-test:${libs.versions.compose.multiplatform.get()}")
            implementation(tk.roborazzi.compose.desktop)
            implementation(tk.junit)
        }
    }
}

// Baselines are written to cmp-shared/screenshots (the tests name their own paths), in the repository and not in build/,
// so a fresh clone checks against what was reviewed. `./gradlew :cmp-shared:recordRoborazziJvm` writes them;
// `verifyRoborazziJvm` is the gate and runs in `check`.
tasks.named("check") { dependsOn("verifyRoborazziJvm") }

// The baselines are the pictures the CI runner draws (the "Screenshots" workflow records them and commits them back), and
// the runner draws the same pixels every time. On CI the comparison is therefore exact. Anywhere else (a Mac on another
// macOS than the runner's) the rasteriser differs a little, so the test is told it is not the gate. As a system property
// and not a read of the environment inside the test, so Gradle sees it as an input and never reuses one verdict for the other.
tasks.withType<Test>().configureEach {
    systemProperty("trove.exactBaselines", providers.environmentVariable("CI").isPresent.toString())
    // The baselines are what the test compares against, so they are an input. Without this, replacing them leaves the
    // test UP-TO-DATE (or FROM-CACHE) and `verifyRoborazziJvm` passes without looking at one image.
    inputs
        .files(fileTree("screenshots"))
        .withPropertyName("screenshotBaselines")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// The preview RENDERER, separate from the annotation above. A @Preview in shared code is drawn by
// the ANDROID preview tooling, so this module needs an Android target and ui-tooling on its Android
// runtime classpath — even though the previews themselves live in composeMain and compile for every
// Compose target. There is no iOS, desktop or wasm preview panel in any IDE; for those, run the app
// (`:cmp-desktop:run`, `:cmp-web:wasmJsBrowserDevelopmentRun`) or use Compose Hot Reload.
//
// FORK NOTE: `androidRuntimeClasspath` is the configuration the AGP KMP library plugin
// (com.android.kotlin.multiplatform.library, used above) exposes. A module on plain
// com.android.library has no such configuration and uses `debugImplementation(libs.ui.tooling.mp)`
// instead. Swapping the Android plugin means swapping this line.
//
// The string form (`"androidRuntimeClasspath"(...)`) rather than a typed accessor: the
// configuration is registered by the Android plugin at apply time, after Gradle has already
// generated the accessors for this script.
dependencies {
    "androidRuntimeClasspath"(libs.ui.tooling.mp)
    // Room 3 generates the database implementation per target, never in commonMain: its expect object
    // constructor would collide with the generated actual (same layout as kmp-toolkit :offline-outbox).
    add("kspAndroid", tk.room3.compiler)
    add("kspJvm", tk.room3.compiler)
    add("kspWasmJs", tk.room3.compiler)
    add("kspIosArm64", tk.room3.compiler)
    add("kspIosSimulatorArm64", tk.room3.compiler)
}
