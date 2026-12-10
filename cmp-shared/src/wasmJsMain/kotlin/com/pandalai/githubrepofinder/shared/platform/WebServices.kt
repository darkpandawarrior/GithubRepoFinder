package com.pandalai.githubrepofinder.shared.platform

import com.pandalai.githubrepofinder.shared.data.SavedStore

/**
 * The browser keeps no token or preference across a reload on purpose: `localStorage` is plaintext, which is why the
 * toolkit's `auth` and `settings` modules do not build for wasmJs. Saved repositories are the exception, because
 * they hold nothing secret: they live in OPFS through Room 3.
 */
class WebServices(
    override val savedStore: SavedStore,
) : PlatformServices {
    override val platformName: String = "Browser (wasmJs)"
    override val tokens: TokenVault = MemoryTokenVault()
    override val prefs: Prefs = MemoryPrefs()
    override val secure: SecureProbe? = null
    override val biometric: BiometricGate? = null
}
