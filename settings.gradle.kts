pluginManagement {
    // Convention plugins kmp-toolkit's own build needs to resolve itself as an included build —
    // same sibling-checkout layout its own settings.gradle.kts documents (external/kmp-toolkit +
    // external/kmp-build-logic side by side).
    includeBuild("external/kmp-build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // The toolkit's own catalog, so ktor, room3, ksp, lifecycle and the rest stay on the versions the
    // pinned toolkit was built and tested with. Read as `tk.*`; this repo's own pins stay in `libs.*`.
    versionCatalogs {
        create("tk") { from(files("external/kmp-toolkit/gradle/libs.versions.toml")) }
    }
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

// fork.project.name lets customizer.sh rename the whole project in one place.
rootProject.name = providers.gradleProperty("fork.project.name").getOrElse("Trove")

include(":cmp-brand")
include(":cmp-shared")
include(":cmp-android")
include(":cmp-desktop")
include(":cmp-web")
// The iOS umbrella module that produces ComposeApp.framework. cmp-ios/ also holds the Xcode
// project that links it; the Gradle module is cmp-ios/build.gradle.kts, not the .xcodeproj.
include(":cmp-ios")

// kmp-toolkit is pinned by the submodule SHA in external/kmp-toolkit and built as part of this build, so a
// toolkit change shows up here without a publish step. Only the modules the showcase actually puts on a
// screen are substituted; the rest (payments, AI, location) stay unresolved on purpose.
includeBuild("external/kmp-toolkit") {
    dependencySubstitution {
        listOf(
            "result",
            "common",
            "mvi-core",
            "network",
            "store",
            "netlog",
            "charts",
            "designsystem",
            "device-integrity",
            "feedback",
            "offline-outbox",
            "offline-sync",
            "auth",
            "settings",
            "secure-store",
            "biometric",
        ).forEach { substitute(module("com.siddharth.kmp:$it")).using(project(":$it")) }
    }
}
