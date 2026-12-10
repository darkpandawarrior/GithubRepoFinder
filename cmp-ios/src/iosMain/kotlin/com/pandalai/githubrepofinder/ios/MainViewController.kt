package com.pandalai.githubrepofinder.ios

import androidx.compose.ui.window.ComposeUIViewController
import com.pandalai.githubrepofinder.shared.App
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.data.RoomSavedStore
import com.pandalai.githubrepofinder.shared.data.buildAppDatabase
import com.pandalai.githubrepofinder.shared.platform.PersistentServices
import com.siddharth.kmp.settings.SecureSettingsFactory
import platform.UIKit.UIViewController

/**
 * The iOS entry point, and the only Kotlin symbol the Swift side touches.
 *
 * Kotlin puts top-level functions on a class named after the file, so Swift sees this as
 * `MainViewControllerKt.MainViewController()`. cmp-ios/iosApp/ContentView.swift calls exactly that.
 *
 * ```swift
 * import ComposeApp
 *
 * struct ComposeView: UIViewControllerRepresentable {
 *     func makeUIViewController(context: Context) -> UIViewController {
 *         MainViewControllerKt.MainViewController()
 *     }
 *     func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
 * }
 * ```
 *
 * Like every other platform shell in this template ([App] is called identically from
 * MainActivity, the desktop `main()` and the wasm `main()`), this file holds the entry point and
 * nothing else — all UI lives in :cmp-shared.
 *
 * PascalCase on purpose: Kotlin/Native exports this to Swift under exactly this name and the
 * SwiftUI side calls `MainViewController()` as a type-like initializer. ktlint's factory-method
 * exemption does not recognise it because the return type is UIViewController rather than a
 * type of the same name, so the exemption has to be stated here.
 */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(): UIViewController {
    val app =
        AppContainer(
            PersistentServices(
                platformName = "iOS",
                savedStore = RoomSavedStore(buildAppDatabase(), "Room 3 on SQLite (Documents)"),
                settings = SecureSettingsFactory().create(),
                settingsBackend = "Keychain",
                secure = IosSecureProbe(),
                biometric = IosBiometricGate(),
            ),
        )
    return ComposeUIViewController { App(app) }
}
