package com.rustyfiles.android

import com.rustyfiles.android.utils.BiometricStatus
import com.rustyfiles.android.utils.VaultBiometricHelper
import com.rustyfiles.android.utils.VaultStorageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VaultBiometricAndStorageTest {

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
    fun statusMessagesReflectEncryptionBindingAndFallbacks() {
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.READY, keyBound = true).contains("AES-256"))
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.READY, keyBound = false).contains("fingerprint", ignoreCase = true))
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.NOT_ENROLLED).contains("Settings"))
        assertTrue(VaultBiometricHelper.statusMessage(BiometricStatus.API_TOO_OLD).contains("PIN"))
    }

    @Test
    fun preventsMovingVaultIntoItselfOrAlreadyInsideVault() {
        val vault = "/storage/emulated/0/.rustyfiles_vault"
        assertFalse(VaultStorageHelper.canMoveIntoVault(vault, vault))
        assertFalse(VaultStorageHelper.canMoveIntoVault("$vault/secret.jpg", vault))
        assertFalse(VaultStorageHelper.canMoveIntoVault("/storage/emulated/0", vault))
        assertTrue(VaultStorageHelper.canMoveIntoVault("/storage/emulated/0/DCIM/photo.jpg", vault))
        assertTrue(VaultStorageHelper.canMoveIntoVault("/storage/emulated/0/Download/Docs", vault))
        assertTrue(VaultStorageHelper.isInsideVault("$vault/sub", vault))
        assertFalse(VaultStorageHelper.isInsideVault("/storage/emulated/0/Download", vault))
    }

    @Test
    fun movesFileAndFolderIntoVaultAndCreatesNomedia() {
        val tempRoot = Files.createTempDirectory("rf_vault_test").toFile()
        try {
            val vaultDir = File(tempRoot, ".rustyfiles_vault")
            val sampleFile = File(tempRoot, "note.txt").apply { writeText("secret") }
            val sampleDir = File(tempRoot, "PrivateDocs").apply {
                mkdirs()
                File(this, "a.pdf").writeText("pdf-data")
            }

            val res = VaultStorageHelper.moveTargetsToVault(listOf(sampleFile, sampleDir, vaultDir), vaultDir)
            assertEquals(2, res.movedCount)
            assertEquals(1, res.skippedCount)
            assertTrue(File(vaultDir, ".nomedia").exists())
            assertTrue(File(vaultDir, "note.txt").exists())
            assertTrue(File(vaultDir, "PrivateDocs/a.pdf").exists())
            assertFalse(sampleFile.exists())
            assertFalse(sampleDir.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
