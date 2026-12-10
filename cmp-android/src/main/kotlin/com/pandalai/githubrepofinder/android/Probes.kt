package com.pandalai.githubrepofinder.android

import android.content.Context
import com.pandalai.githubrepofinder.shared.platform.BiometricGate
import com.pandalai.githubrepofinder.shared.platform.GateOutcome
import com.pandalai.githubrepofinder.shared.platform.SecureProbe
import com.siddharth.kmp.biometric.BiometricAuthenticator
import com.siddharth.kmp.biometric.BiometricResult
import com.siddharth.kmp.securestore.SecureStore

class AndroidSecureProbe(
    context: Context,
) : SecureProbe {
    private val store = SecureStore(context)
    override val backend: String = "Android Keystore through the secure-store module"

    override fun status(): String = store.isAvailable().reason

    override fun isAvailable(): Boolean = store.isAvailable().isAvailable

    override fun roundTrip(): String {
        val wrote = store.putString("probe", "hello")
        val back = store.getString("probe")
        store.remove("probe")
        return "wrote=$wrote, read back=$back, then removed"
    }
}

class AndroidBiometricGate : BiometricGate {
    private val authenticator = BiometricAuthenticator()

    override fun availability(): String = authenticator.canAuthenticate().reason

    override fun isAvailable(): Boolean = authenticator.canAuthenticate().isAvailable

    override suspend fun confirm(title: String): GateOutcome =
        when (val r = authenticator.authenticate(title = title, subtitle = "GithubRepoFinder", cancelLabel = "Cancel")) {
            BiometricResult.Success -> GateOutcome(true, "Confirmed")
            BiometricResult.Cancelled -> GateOutcome(false, "Cancelled")
            is BiometricResult.Failed -> GateOutcome(false, r.reason)
            is BiometricResult.Unavailable -> GateOutcome(false, r.availability.reason)
        }
}
