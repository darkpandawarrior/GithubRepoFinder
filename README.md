<p align="center">
  <img src="docs/media/brand/trove-wordmark-light.svg#gh-light-mode-only" alt="Trove" height="56">
  <img src="docs/media/brand/trove-wordmark-dark.svg#gh-dark-mode-only" alt="Trove" height="56">
</p>

<p align="center"><b>Keep the GitHub repositories you want to come back to, and read them with no signal.</b></p>

<p align="center">
  <img src="docs/media/hero.png" alt="Trove on Android in day and night: Discover, a repository page, and the Trove" width="900">
</p>

Trove finds repositories, lets you read them properly, and keeps the ones you choose on your device with their README, so you can open them again on a plane. There is no account, no sign-in and no server of ours. It runs on Android, iOS, desktop and the web from one Kotlin Multiplatform codebase.

<!-- AUTOGEN:versions -->
![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4?logo=jetpackcompose&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
<!-- /AUTOGEN:versions -->

## The loop

**1. Discover.** Trending repositories for today, this week or this month, by language, plus a grid of topics and plain search. Trending here means repositories created in that window, ranked by stars, because GitHub's search cannot rank by stars gained. The screen says so.

**2. Keep.** A repository page with the README rendered, a language bar, the last five commits, topics and the numbers. One press on Keep stores the repository, its README and its commits on the device. Put it on a shelf (To read, To try, Reference, or your own) and write a note.

**3. Come back offline.** Your Trove opens with no connection. Everything you kept is readable, shelves and notes still edit, and you can put two or three side by side in Compare. A star that needs GitHub waits in a visible queue instead of being lost.

<p align="center">
  <img src="docs/media/shots/discover-light.png" alt="Discover: trending repositories this week" width="270">
  <img src="docs/media/shots/repo-kept-light.png" alt="A kept repository with its shelf, note and saved copy" width="270">
  <img src="docs/media/shots/trove-light.png" alt="The Trove, readable with no connection" width="270">
</p>

## Platforms

| Platform | How |
|---|---|
| Android | `./gradlew :cmp-android:assembleDebug` and install the APK |
| Desktop (macOS, Windows, Linux) | `./gradlew :cmp-desktop:run` |
| iOS | `open cmp-ios/iosApp.xcodeproj` and run from Xcode |
| Web | `./gradlew :cmp-web:wasmJsBrowserDevelopmentRun` |

There are no store listings or hosted builds yet. You need JDK 25 and a clone with submodules: `git clone --recurse-submodules https://github.com/darkpandawarrior/Trove.git`.

<p align="center">
  <img src="docs/media/shots/desktop-trove-light.png" alt="Trove in a desktop window, day" width="440">
  <img src="docs/media/shots/desktop-trove-dark.png" alt="Trove in a desktop window, night" width="440">
</p>

The pictures on this page are renders of the real screens, produced by the same Compose code the apps run, not mock-ups. They are the repository's screenshot tests.

## Privacy

- No account, no analytics, no crash reporter, no ads.
- The only host Trove talks to is `api.github.com`. No images are fetched, so nothing about what you look at reaches a third party.
- What you keep is stored on your device.
- Starring on GitHub is off by default. It needs a switch in Settings and a personal access token that you create and paste in yourself. The token is used for starring and nothing else, not even for reading.
- Trove counts its own requests against GitHub's free limits (10 searches a minute, 60 other requests an hour) and shows what is left in Settings, so a limit never arrives as a surprise error.

## When there is no connection

<p align="center">
  <img src="docs/media/shots/discover-offline-light.png" alt="Discover with no connection says so and points to the Trove" width="270">
  <img src="docs/media/shots/repo-offline-light.png" alt="An unkept repository with no connection says what it needs" width="270">
</p>

Offline is a state with words, not an error. Discover says Trending needs the network and everything you kept does not. A repository you never kept says what it needs. One you kept opens in full.

## How it is built

Trove is the showcase app of [kmp-toolkit](https://github.com/darkpandawarrior/kmp-toolkit), a set of Kotlin Multiplatform libraries, and is built on [kmp-build-logic](https://github.com/darkpandawarrior/kmp-build-logic) conventions.

- **Shared UI.** Compose Multiplatform with Navigation 3, one `App()` for all four platforms. The shells only build what a platform alone can (database, keystore, biometric).
- **Local first.** Keeping, shelving and noting write a Room 3 row and an outbox entry in one transaction, drained by the toolkit's `offline-sync` engine. Starring is the only operation that ever leaves the device.
- **Design system.** The toolkit's palette layer fed with Trove's own day and night specs (verdigris on warm stone), Space Grotesk and JetBrains Mono, one motion scale with reduced-motion support. The spec is [docs/DESIGN.md](docs/DESIGN.md); contrast ratios are pinned by a test.
- **Tests.** ViewModel, repository, query, migration and compare tests on the JVM against real SQLite, plus a Roborazzi baseline for every screen in day and night.
- **Under the hood.** Settings, then About, then Under the hood opens sixteen live screens, one per toolkit module Trove uses, including `store`, `netlog`, `charts`, `auth`, `biometric`, `secure-store` and `device-integrity`, which had no consumer before this app. Each one is a proof that the module works, not a description of it.

```bash
./gradlew :cmp-shared:jvmTest                  # logic and SQLite tests
./gradlew :cmp-shared:verifyRoborazziJvm       # check the screens (on a Mac this allows 0.25% drift; CI allows none)
./gradlew assemble check                       # what CI runs (macOS runner)
```

The screen baselines are the pictures the CI runner draws, so they are recorded there: Actions, Screenshots, Run workflow on your branch. It commits the new images back. A baseline recorded on a laptop would differ from the runner's by a few glyph edges and fail CI.

Layout: `:cmp-shared` (screens, GitHub client, store), `:cmp-brand` (theme, typefaces, gem and wordmark), and one shell per platform: `:cmp-android`, `:cmp-desktop`, `:cmp-web`, `:cmp-ios`. Decisions and their reasons are in [docs/DECISIONS.md](docs/DECISIONS.md).

Deep links: `trove://repo/{owner}/{name}`, `trove://trove`, `trove://discover`, `trove://settings`. The old `githubrepofinder://` scheme still works, and so does `https://github.com/{owner}/{name}`. iOS has no URL handler yet.

## Origin

Trove began in 2023 as a small View-based Android app called GithubRepoFinder that searched GitHub; it was rebuilt from scratch in December 2026 and renamed.

## Licence

GPL-3.0, see `LICENSE`. Fonts are under the SIL Open Font License (`cmp-brand/LICENSES`).
