package com.pandalai.trove.shared.platform

import com.pandalai.trove.shared.data.SavedStore
import com.russhwolf.settings.Settings
import com.siddharth.kmp.auth.TokenStore

/**
 * Prefs and the token on the toolkit's encrypted `settings` module: Android Keystore-backed on Android, Keychain on
 * iOS, an AES file on the desktop. The three shells that have it hand their [Settings] to this class.
 */
class SettingsPrefs(
    private val settings: Settings,
    override val backend: String,
) : Prefs {
    override fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean = settings.getBoolean(key, default)

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = settings.putBoolean(key, value)

    override fun getString(
        key: String,
        default: String,
    ): String = settings.getString(key, default)

    override fun putString(
        key: String,
        value: String,
    ) = settings.putString(key, value)
}

/** The `auth` module's [TokenStore]: ephemeral by default, persisted only when the user ticks "remember". */
class AuthTokenVault(
    settings: Settings,
    override val backend: String,
) : TokenVault {
    private val store = TokenStore(settings, persistedKey = "github_token")
    override val persistent: Boolean = true

    override suspend fun read(): String? = store.ephemeral.value ?: store.persisted()

    override suspend fun write(
        token: String,
        persist: Boolean,
    ) {
        store.setEphemeral(token)
        if (persist) store.setPersisted(token)
    }

    override suspend fun clear() = store.clear()
}

class PersistentServices(
    override val platformName: String,
    override val savedStore: SavedStore,
    settings: Settings,
    settingsBackend: String,
    override val secure: SecureProbe? = null,
    override val biometric: BiometricGate? = null,
) : PlatformServices {
    override val prefs: Prefs = SettingsPrefs(settings, settingsBackend)
    override val tokens: TokenVault = AuthTokenVault(settings, settingsBackend)
}
