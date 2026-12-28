package com.rustyfiles.android.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.ContextCompat
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BiometricStatus {
    READY,
    NOT_ENROLLED,
    NO_HARDWARE,
    UNAVAILABLE,
    API_TOO_OLD
}

object VaultBiometricHelper {
    const val PREF_KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
    const val PREF_KEY_ENC_TOKEN = "vault_bio_enc_token"
    const val PREF_KEY_ENC_IV = "vault_bio_enc_iv"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "as_file_explorer_vault_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    fun canOfferFingerprint(
        status: BiometricStatus,
        fingerprintEnabled: Boolean,
        hasPinConfigured: Boolean
    ): Boolean {
        return hasPinConfigured && fingerprintEnabled && status == BiometricStatus.READY
    }

    fun hasEncryptedToken(prefs: SharedPreferences): Boolean {
        return !prefs.getString(PREF_KEY_ENC_TOKEN, null).isNullOrBlank() &&
            !prefs.getString(PREF_KEY_ENC_IV, null).isNullOrBlank()
    }

    fun clearEncryptedToken(prefs: SharedPreferences) {
        prefs.edit()
            .remove(PREF_KEY_ENC_TOKEN)
            .remove(PREF_KEY_ENC_IV)
            .apply()
    }

    fun statusMessage(status: BiometricStatus, keyBound: Boolean = false): String {
        return when (status) {
            BiometricStatus.READY -> if (keyBound) {
                "AES-256 Keystore fingerprint encryption active · Or use PIN code"
            } else {
                "Unlock Vault with fingerprint or PIN code"
            }
            BiometricStatus.NOT_ENROLLED -> "Add a fingerprint in Android Settings to enable biometric encryption"
            BiometricStatus.NO_HARDWARE -> "No fingerprint sensor detected on this device"
            BiometricStatus.UNAVAILABLE -> "Fingerprint sensor is currently unavailable"
            BiometricStatus.API_TOO_OLD -> "Fingerprint encryption requires Android 9 or newer — use PIN code"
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
                val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
                if (hasFeature) BiometricStatus.READY else BiometricStatus.NO_HARDWARE
            }
        } catch (_: Throwable) {
            BiometricStatus.UNAVAILABLE
        }
    }

    fun isStrongBiometricReady(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    private fun getOrCreateKey(recreate: Boolean = false): SecretKey? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (recreate && ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val specBuilder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                specBuilder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            } else {
                @Suppress("DEPRECATION")
                specBuilder.setUserAuthenticationValidityDurationSeconds(-1)
            }
            gen.init(specBuilder.build())
            gen.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    private fun initEncryptCipher(recreateKey: Boolean = false): Cipher? {
        val key = getOrCreateKey(recreate = recreateKey) ?: return null
        return try {
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            if (recreateKey) null else initEncryptCipher(recreateKey = true)
        } catch (_: Throwable) {
            null
        }
    }

    private fun initDecryptCipher(prefs: SharedPreferences): Cipher? {
        val ivB64 = prefs.getString(PREF_KEY_ENC_IV, null) ?: return null
        val key = getOrCreateKey(recreate = false) ?: return null
        return try {
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            clearEncryptedToken(prefs)
            null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Binds a random 32-byte Vault unlock token to an Android Keystore AES-256-GCM key
     * guarded by the user's strong fingerprint biometric.
     */
    fun enrollFingerprintEncryption(
        context: Context,
        prefs: SharedPreferences,
        onEnrolled: () -> Unit,
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError(statusMessage(BiometricStatus.API_TOO_OLD))
            return null
        }
        val activity = findActivity(context)
        if (activity == null || activity.isFinishing) {
            onError("Unable to open fingerprint encryption prompt")
            return null
        }
        val cipher = initEncryptCipher() ?: run {
            onError("Device keystore does not support per-use fingerprint encryption — standard prompt remains active")
            return null
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val signal = CancellationSignal()
        return try {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle("Enable Fingerprint Encryption")
                .setSubtitle("Encrypt Vault key with your fingerprint")
                .setDescription("Creates an AES-256 hardware-backed key in Android Keystore")
                .setNegativeButton("Cancel", executor) { _, _ ->
                    onError("Cancelled")
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            }
            builder.build().authenticate(
                BiometricPrompt.CryptoObject(cipher),
                signal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        try {
                            val authedCipher = result?.cryptoObject?.cipher ?: error("Missing crypto cipher")
                            val token = ByteArray(32).also { SecureRandom().nextBytes(it) }
                            val encrypted = authedCipher.doFinal(token)
                            prefs.edit()
                                .putString(PREF_KEY_ENC_TOKEN, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                                .putString(PREF_KEY_ENC_IV, Base64.encodeToString(authedCipher.iv, Base64.NO_WRAP))
                                .putBoolean(PREF_KEY_FINGERPRINT_ENABLED, true)
                                .apply()
                            onEnrolled()
                        } catch (e: Throwable) {
                            onError(e.message ?: "Failed to save encrypted Vault key")
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString()?.takeIf { it.isNotBlank() } ?: "Enrollment cancelled")
                    }
                }
            )
            signal
        } catch (e: Throwable) {
            onError(e.message ?: "Unable to start fingerprint encryption setup")
            null
        }
    }

    /**
     * Unlocks Vault using hardware-backed AES-256-GCM CryptoObject decryption when enrolled,
     * or falls back cleanly to standard platform BiometricPrompt (weak/Class-2 devices).
     */
    fun promptFingerprint(
        context: Context,
        prefs: SharedPreferences,
        onSuccess: (usedCryptoKey: Boolean) -> Unit,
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

        val decryptCipher = if (hasEncryptedToken(prefs)) initDecryptCipher(prefs) else null
        val useCrypto = decryptCipher != null && isStrongBiometricReady(context)

        val executor = ContextCompat.getMainExecutor(activity)
        val signal = CancellationSignal()
        return try {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle("Unlock Private Vault")
                .setSubtitle(
                    if (useCrypto) "Decrypt Vault key with fingerprint"
                    else "Use your fingerprint to open Vault"
                )
                .setDescription("Or tap Use PIN to enter your Vault code")
                .setNegativeButton("Use PIN", executor) { _, _ ->
                    onUsePin()
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val allowed = if (useCrypto) {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG
                } else {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                }
                builder.setAllowedAuthenticators(allowed)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setConfirmationRequired(false)
            }

            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    if (useCrypto) {
                        try {
                            val encB64 = prefs.getString(PREF_KEY_ENC_TOKEN, null)
                                ?: error("Encrypted Vault token missing")
                            val cipher = result?.cryptoObject?.cipher ?: error("Missing crypto cipher")
                            val decrypted = cipher.doFinal(Base64.decode(encB64, Base64.NO_WRAP))
                            if (decrypted.isEmpty()) error("Decrypted token empty")
                            onSuccess(true)
                        } catch (e: Throwable) {
                            clearEncryptedToken(prefs)
                            onError("Fingerprint key changed — unlock with PIN once to re-enable encryption")
                        }
                    } else {
                        onSuccess(false)
                    }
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
            }

            if (useCrypto && decryptCipher != null) {
                builder.build().authenticate(BiometricPrompt.CryptoObject(decryptCipher), signal, executor, callback)
            } else {
                builder.build().authenticate(signal, executor, callback)
            }
            signal
        } catch (e: Throwable) {
            onError(e.message ?: "Unable to start fingerprint authentication")
            null
        }
    }
}
