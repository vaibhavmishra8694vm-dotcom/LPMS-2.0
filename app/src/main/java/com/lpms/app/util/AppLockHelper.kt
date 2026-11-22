package com.lpms.app.util

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object AppLockHelper {

    fun isDeviceSecure(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isDeviceSecure
    }

    /**
     * Authenticates the user with phone biometric or PIN/Pattern/Password.
     * Uses Android framework BiometricPrompt on API 29+, and returns a KeyguardManager
     * fallback Intent on API 24..28 via [onLegacyConfirmIntent].
     */
    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
        onLegacyConfirmIntent: (Intent) -> Unit,
    ) {
        if (!isDeviceSecure(context)) {
            onFailure("Set up a phone PIN, pattern, or biometric lock in Android Settings first.")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }

            val prompt = builder.build()
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFailure(errString?.toString().orEmpty())
                    }

                    override fun onAuthenticationFailed() {
                        // Framework prompt lets the user retry automatically
                    }
                },
            )
        } else {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            @Suppress("DEPRECATION")
            val intent = km?.createConfirmDeviceCredentialIntent(title, subtitle)
            if (intent != null) {
                onLegacyConfirmIntent(intent)
            } else {
                onFailure("Device lock screen authentication is unavailable.")
            }
        }
    }
}
