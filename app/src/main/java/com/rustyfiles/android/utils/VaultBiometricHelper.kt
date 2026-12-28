package com.rustyfiles.android.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

enum class BiometricStatus {
    READY,
    NOT_ENROLLED,
    NO_HARDWARE,
    UNAVAILABLE,
    API_TOO_OLD
}

object VaultBiometricHelper {
    const val PREF_KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"

    fun canOfferFingerprint(
        status: BiometricStatus,
        fingerprintEnabled: Boolean,
        hasPinConfigured: Boolean
    ): Boolean {
        return hasPinConfigured && fingerprintEnabled && status == BiometricStatus.READY
    }

    fun statusMessage(status: BiometricStatus): String {
        return when (status) {
            BiometricStatus.READY -> "Unlock Vault with fingerprint or PIN code"
            BiometricStatus.NOT_ENROLLED -> "Add a fingerprint in Android Settings to enable biometric unlock"
            BiometricStatus.NO_HARDWARE -> "No fingerprint sensor detected on this device"
            BiometricStatus.UNAVAILABLE -> "Fingerprint sensor is currently unavailable"
            BiometricStatus.API_TOO_OLD -> "Fingerprint prompt requires Android 9 or newer — use PIN code"
        }
    }

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun checkStatus(context: Context): BiometricStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return BiometricStatus.API_TOO_OLD
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                    ?: return BiometricStatus.UNAVAILABLE
                when (
                    bm.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    )
                ) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
                    else -> BiometricStatus.UNAVAILABLE
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bm = context.getSystemService(BiometricManager::class.java)
                    ?: return BiometricStatus.UNAVAILABLE
                @Suppress("DEPRECATION")
                when (bm.canAuthenticate()) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
                    else -> BiometricStatus.UNAVAILABLE
                }
            } else {
                // Android 9 (API 28): BiometricManager arrived in API 29, and FingerprintManager
                // was removed from recent SDK stubs. If fingerprint hardware exists, let
                // BiometricPrompt run and report any enrollment error cleanly.
                val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
                if (hasFeature) BiometricStatus.READY else BiometricStatus.NO_HARDWARE
            }
        } catch (_: Throwable) {
            BiometricStatus.UNAVAILABLE
        }
    }

    /**
     * Launches Android's native BiometricPrompt without requiring FragmentActivity or extra libraries.
     * Users can authenticate with fingerprint/biometrics or tap "Use PIN" to fall back to their Vault code.
     */
    fun promptFingerprint(
        context: Context,
        onSuccess: () -> Unit,
        onUsePin: () -> Unit,
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError(statusMessage(BiometricStatus.API_TOO_OLD))
            return null
        }
        val activity = findActivity(context)
        if (activity == null || activity.isFinishing) {
            onError("Unable to open fingerprint prompt right now")
            return null
        }
        val status = checkStatus(context)
        if (status != BiometricStatus.READY) {
            onError(statusMessage(status))
            return null
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val signal = CancellationSignal()
        return try {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle("Unlock Private Vault")
                .setSubtitle("Use your fingerprint to open Vault")
                .setDescription("Or tap Use PIN to enter your Vault code")
                .setNegativeButton("Use PIN", executor) { _, _ ->
                    onUsePin()
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setConfirmationRequired(false)
            }

            builder.build().authenticate(
                signal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        val isCancel = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        if (isCancel) {
                            onUsePin()
                        } else {
                            onError(errString?.toString()?.takeIf { it.isNotBlank() } ?: "Fingerprint authentication failed")
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt stays open so the user can retry another finger immediately.
                    }
                }
            )
            signal
        } catch (e: Throwable) {
            onError(e.message ?: "Unable to start fingerprint authentication")
            null
        }
    }
}
