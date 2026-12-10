package com.pandalai.githubrepofinder.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.pandalai.githubrepofinder.shared.App
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.data.RoomSavedStore
import com.pandalai.githubrepofinder.shared.data.buildAppDatabase
import com.pandalai.githubrepofinder.shared.nav.parseDeepLink
import com.pandalai.githubrepofinder.shared.platform.PersistentServices
import com.siddharth.kmp.biometric.BiometricAndroid
import com.siddharth.kmp.settings.SecureSettingsFactory

/** A FragmentActivity, not a ComponentActivity: the toolkit's biometric prompt needs one. */
class MainActivity : FragmentActivity() {
    private lateinit var app: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super/setContent: transparent system bars; App() applies safeDrawingPadding().
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        BiometricAndroid.install { this }
        app =
            AppContainer(
                PersistentServices(
                    platformName = "Android",
                    savedStore = RoomSavedStore(buildAppDatabase(this), "Room 3 on SQLite (app database)"),
                    settings = SecureSettingsFactory(this).create(),
                    settingsBackend = "Android Keystore (EncryptedSharedPreferences)",
                    secure = AndroidSecureProbe(this),
                    biometric = AndroidBiometricGate(),
                ),
            )
        val link = intent?.dataString?.let(::parseDeepLink)
        setContent { App(app, initialRoutes = link) }
    }

    override fun onDestroy() {
        BiometricAndroid.install(null)
        super.onDestroy()
    }
}
