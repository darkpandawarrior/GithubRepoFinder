# GithubRepoFinder

Search GitHub repositories, save the ones you like, and see every module of [kmp-toolkit](https://github.com/darkpandawarrior/kmp-toolkit) used for real on a screen. One Kotlin Multiplatform codebase with a shared Compose UI on Android, Desktop, iOS and the browser.

It started in 2023 as a View-based Android app that searched GitHub. That code is gone. What is kept from it is the knowledge about the API: the paging, the sort options and the limits (1,000 results per search, 10 searches a minute without a token). Everything else is a fresh fork of the app template.

<!-- AUTOGEN:versions -->
![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4?logo=jetpackcompose&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-9.9.3-02303A?logo=gradle&logoColor=white)
<!-- /AUTOGEN:versions -->

It is the app-shaped member of a small family. [kmp-toolkit](https://github.com/darkpandawarrior/kmp-toolkit) holds the reusable libraries, [kmp-build-logic](https://github.com/darkpandawarrior/kmp-build-logic) holds the Gradle convention plugins, and this repo holds the app that wires both together. Both are git submodules under `external/`. Gradle needs an included build's plugin versions to match the root's, which is why all three repos move to the same Kotlin, Compose and AGP versions together.

## What is in it

Four tabs, built on Navigation 3.

| Tab | What it does |
|---|---|
| Search | Anonymous search, 10 results a page, sort by stars, forks or recent updates, a live count of the 10-a-minute budget, a notice at the 1,000-result cap |
| Saved | Repositories you kept on this device. Saving is local first: the row and its outbox entry are written in one transaction and drained by `:offline-sync` |
| Modules | One live screen per toolkit module (16), including `store`, `netlog`, `charts`, `auth`, `biometric`, `secure-store` and `device-integrity`, which had no consumer before this app |
| Settings | Starring on GitHub, off by default, and the GitHub token you supply yourself |

Starring a repository on GitHub needs a personal access token you create and paste into Settings, plus the starring switch turned on. Without both, a star stays in the outbox and shows as waiting. Search never sends the token.

A link opens a repository: `githubrepofinder://repo/{owner}/{name}` (Android and desktop `--args`), or `https://github.com/{owner}/{name}` on the web build's path. The Modules tab lists the toolkit modules this app does not use, with the reason for each.

## Run it

Clone with submodules, or run `git submodule update --init --recursive` in an existing checkout. You need JDK 25 (CI uses 25 and the daemon is pinned to Amazon's Corretto 25).

```bash
git clone --recurse-submodules https://github.com/darkpandawarrior/GithubRepoFinder.git
cd GithubRepoFinder

./gradlew :cmp-desktop:run                       # desktop app
./gradlew :cmp-android:assembleDebug             # Android APK
./gradlew :cmp-web:wasmJsBrowserDevelopmentRun   # web app on localhost, live reload
open cmp-ios/iosApp.xcodeproj                    # iOS, run from Xcode (it builds :cmp-ios first)
```

There is no hosted demo and no store listing.

## Layout

| Module | Role |
|---|---|
| `:cmp-shared` | `App()`, the screens, the GitHub client, the saved-repository store and its sync adapter |
| `:cmp-android` | `MainActivity` builds the object graph with Android Keystore, biometric and Room, then calls `App()` |
| `:cmp-desktop` | `main()` opens a `Window { App() }` on a file-backed SQLite database |
| `:cmp-web` | `main()` calls `ComposeViewport`, with SQLite in a Web Worker on OPFS |
| `:cmp-ios` | the Gradle umbrella that exports `:cmp-shared` as one static `ComposeApp.framework` and owns `MainViewController()` |

Each shell builds the pieces only it can (the database, the keystore and biometric modules) and passes them in as `PlatformServices`. The shared UI never names a platform.

kmp-toolkit is consumed as a composite build (`includeBuild("external/kmp-toolkit")`), not from Maven, so the app always runs the toolkit commit its submodule pins.

### Targets

| Target | Compose UI | Notes |
|---|---|---|
| Android | yes | `:cmp-android:assembleDebug` |
| Desktop (JVM) | yes | `:cmp-desktop:run` |
| `iosArm64`, `iosSimulatorArm64` | yes | `:cmp-ios` builds the framework |
| `wasmJs` | yes | `:cmp-web:wasmJsBrowserDevelopmentRun` |
| `iosX64` | no | declared as a bare Kotlin/Native target, no Compose artifacts for it |
| `watchosArm64`, `watchosSimulatorArm64` | no | same: shared non-UI code only |

The UI lives in a `composeMain` source set, wired only to the targets Compose Multiplatform supports. To add a target, make its main source set `dependsOn(composeMain)` (see `cmp-shared/build.gradle.kts`) and add a shell that calls `App()`. If Compose does not publish for it, it still gets `commonMain` for non-UI code.

## Make it yours

```bash
scripts/customizer.sh --package com.acme.myapp --name "My App"
```

This rewrites the Kotlin package, the Android `applicationId`, the project name and the iOS bundle identifier in `project.pbxproj`, and moves the source directories to match. It touches every text file, not an extension list, and exits non-zero if a template identifier is left behind. Read the diff and rebuild.

## Checks

```bash
./gradlew :cmp-shared:jvmTest     # the GitHub client, limiter, deep links, and the saved store against real SQLite
./gradlew detekt ktlintCheck      # quality half of the gate
./gradlew assemble check          # what CI runs (macOS runner, Apple targets need it)
```

The version badges above are generated. `scripts/gen-readme.sh` rewrites the span between the `AUTOGEN:versions` markers from `gradle/libs.versions.toml` and the Gradle wrapper, and CI fails if the committed README differs.

detekt and ktlint apply to every module from the root build and run under `check`. UX standards (edge-to-edge, predictive back, dark theme, reduced motion) are in [DESIGN.md](DESIGN.md).

## Not done yet

- Deep links on iOS (no URL scheme in the Xcode project) and a deep link path on the desktop other than the first argument.
- Starring with a token held in the browser: the web build keeps the token in memory only, on purpose.
- Compose UI for `iosX64` and watchOS, blocked on Compose Multiplatform publishing artifacts.

Case study for the whole family: [cv-siddharth.vercel.app/project/kmp-family](https://cv-siddharth.vercel.app/project/kmp-family).

## Licence

GPL-3.0, see `LICENSE`. This repository was GPL-3.0 before the rebuild and stays so.
