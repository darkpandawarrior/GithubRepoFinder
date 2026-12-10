package com.pandalai.trove.shared.platform

import com.pandalai.trove.shared.data.MemorySavedStore
import com.pandalai.trove.shared.data.SavedStore

/**
 * What only a platform shell can build. `:cmp-shared` is compiled for five targets, and four toolkit modules
 * (auth, settings, secure-store, biometric) do not publish all of them (secure-store and biometric are
 * Android and iOS only, auth and settings have no browser build). So the shell constructs them and hands the
 * shared UI these small interfaces; the screens call the module through them, live.
 */
interface PlatformServices {
    val platformName: String
    val savedStore: SavedStore
    val tokens: TokenVault
    val prefs: Prefs
    val secure: SecureProbe?
    val biometric: BiometricGate?
}

/** The user's GitHub token. [persistent] says whether [write] with `persist = true` survives a restart. */
interface TokenVault {
    val backend: String
    val persistent: Boolean

    suspend fun read(): String?

    suspend fun write(
        token: String,
        persist: Boolean,
    )

    suspend fun clear()
}

interface Prefs {
    val backend: String

    fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean

    fun putBoolean(
        key: String,
        value: Boolean,
    )

    fun getString(
        key: String,
        default: String,
    ): String

    fun putString(
        key: String,
        value: String,
    )
}

/** The `secure-store` module: a value written and read back through Keystore (Android) or Keychain (iOS). */
interface SecureProbe {
    val backend: String

    fun status(): String

    fun isAvailable(): Boolean

    /** Writes a probe value, reads it back, removes it. Returns what happened in one line. */
    fun roundTrip(): String
}

class GateOutcome(
    val ok: Boolean,
    val message: String,
)

/** The `biometric` module's prompt. */
interface BiometricGate {
    fun availability(): String

    fun isAvailable(): Boolean

    suspend fun confirm(title: String): GateOutcome
}

object PrefKeys {
    /** Starring on GitHub. Off until the user turns it on, and it still needs a token. */
    const val STARRING = "starring_enabled"

    /** Appearance: "system", "light" or "night". */
    const val APPEARANCE = "appearance"
}

/** Everything in memory. Desktop and browser shells start from this; tests use it as is. */
class MemoryPrefs : Prefs {
    private val values = mutableMapOf<String, Boolean>()
    private val strings = mutableMapOf<String, String>()
    override val backend: String = "memory"

    override fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean = values[key] ?: default

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        values[key] = value
    }

    override fun getString(
        key: String,
        default: String,
    ): String = strings[key] ?: default

    override fun putString(
        key: String,
        value: String,
    ) {
        strings[key] = value
    }
}

class MemoryTokenVault : TokenVault {
    private var token: String? = null
    override val backend: String = "memory"
    override val persistent: Boolean = false

    override suspend fun read(): String? = token

    override suspend fun write(
        token: String,
        persist: Boolean,
    ) {
        this.token = token
    }

    override suspend fun clear() {
        token = null
    }
}

class MemoryServices(
    override val platformName: String,
    override val savedStore: SavedStore = MemorySavedStore(),
) : PlatformServices {
    override val tokens: TokenVault = MemoryTokenVault()
    override val prefs: Prefs = MemoryPrefs()
    override val secure: SecureProbe? = null
    override val biometric: BiometricGate? = null
}
