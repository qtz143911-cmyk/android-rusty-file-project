package com.rustyfiles.android

import com.rustyfiles.android.utils.BiometricStatus
import com.rustyfiles.android.utils.VaultBiometricHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultBiometricHelperTest {

    @Test
    fun offersFingerprintOnlyWhenPinExistsEnabledAndHardwareReady() {
        assertTrue(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.READY, true, true))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.READY, false, true))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.READY, true, false))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.NOT_ENROLLED, true, true))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.NO_HARDWARE, true, true))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.UNAVAILABLE, true, true))
        assertFalse(VaultBiometricHelper.canOfferFingerprint(BiometricStatus.API_TOO_OLD, true, true))
    }

    @Test
    fun statusMessagesAreNonEmptyAndActionable() {
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.READY).contains("fingerprint", ignoreCase = true))
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.NOT_ENROLLED).contains("Settings"))
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.API_TOO_OLD).contains("PIN"))
    }
}
