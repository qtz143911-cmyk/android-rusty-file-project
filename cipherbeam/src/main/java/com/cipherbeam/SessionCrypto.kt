package com.cipherbeam

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class CryptoSuite(val wireId: String, val displayLabel: String) {
    AES_256_GCM("p256-aes256gcm", "ECDH P-256 · HKDF-SHA256 · AES-256-GCM"),
    X25519_CHACHA20_POLY1305("x25519-chacha20", "X25519 · HKDF-SHA256 · ChaCha20-Poly1305");

    companion object {
        fun fromWireId(id: String?): CryptoSuite =
            entries.firstOrNull { it.wireId == id } ?: AES_256_GCM
    }
}

class EphemeralKeyExchange(
    val suite: CryptoSuite = if (NativeBridge.isLoaded) {
        CryptoSuite.X25519_CHACHA20_POLY1305
    } else {
        CryptoSuite.AES_256_GCM
    }
) {
    private val ecKeyPair: KeyPair? = if (suite == CryptoSuite.AES_256_GCM) {
        KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
    } else null

    private val x25519PrivKey: ByteArray? = if (suite == CryptoSuite.X25519_CHACHA20_POLY1305) {
        ByteArray(32).also { SecureRandom().nextBytes(it) }
    } else null

    private val x25519PubKey: ByteArray? = x25519PrivKey?.let {
        NativeBridge.nativeX25519PublicKey(it)
    }

    val publicKeyBytes: ByteArray
        get() = x25519PubKey ?: ecKeyPair!!.public.encoded

    val publicKeyBase64: String
        get() = Base64.encodeToString(publicKeyBytes, Base64.NO_WRAP)

    fun deriveSessionCipher(
        peerPublicKeyBase64: String,
        isInitiator: Boolean,
        sessionSalt: ByteArray
    ): SessionCipher {
        val peerKeyBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
        val sharedSecret = if (suite == CryptoSuite.X25519_CHACHA20_POLY1305) {
            NativeBridge.nativeX25519SharedSecret(x25519PrivKey!!, peerKeyBytes)
        } else {
            val keyFactory = KeyFactory.getInstance("EC")
            val peerPublicKey = keyFactory.generatePublic(X509EncodedKeySpec(peerKeyBytes))
            val keyAgreement = KeyAgreement.getInstance("ECDH")
            keyAgreement.init(ecKeyPair!!.private)
            keyAgreement.doPhase(peerPublicKey, true)
            keyAgreement.generateSecret()
        }

        val prk = hkdfExtract(sessionSalt, sharedSecret)
        val initiatorKey = hkdfExpand(prk, "cipherbeam-c2s-key".toByteArray(), 32)
        val responderKey = hkdfExpand(prk, "cipherbeam-s2c-key".toByteArray(), 32)
        val initiatorIvPrefix = hkdfExpand(prk, "cipherbeam-c2s-iv".toByteArray(), 4)
        val responderIvPrefix = hkdfExpand(prk, "cipherbeam-s2c-iv".toByteArray(), 4)

        val encryptKeyBytes = if (isInitiator) initiatorKey else responderKey
        val decryptKeyBytes = if (isInitiator) responderKey else initiatorKey
        val encryptPrefix = if (isInitiator) initiatorIvPrefix else responderIvPrefix
        val decryptPrefix = if (isInitiator) responderIvPrefix else initiatorIvPrefix

        return SessionCipher(
            encryptKeyBytes = encryptKeyBytes,
            decryptKeyBytes = decryptKeyBytes,
            encryptIvPrefix = encryptPrefix,
            decryptIvPrefix = decryptPrefix,
            verificationCode = computeSasCode(publicKeyBytes, peerKeyBytes, sessionSalt),
            suite = suite,
            sessionPrk = prk,
            isInitiator = isInitiator
        )
    }

    private fun computeSasCode(localKey: ByteArray, remoteKey: ByteArray, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val compare = compareLexicographically(localKey, remoteKey)
        digest.update(salt)
        if (compare <= 0) {
            digest.update(localKey); digest.update(remoteKey)
        } else {
            digest.update(remoteKey); digest.update(localKey)
        }
        val hash = digest.digest()
        val rawInt = ((hash[0].toInt() and 0x7F) shl 24) or
            ((hash[1].toInt() and 0xFF) shl 16) or
            ((hash[2].toInt() and 0xFF) shl 8) or
            (hash[3].toInt() and 0xFF)
        return (rawInt % 1_000_000).toString().padStart(6, '0')
    }

    private fun compareLexicographically(a: ByteArray, b: ByteArray): Int {
        val minLen = minOf(a.size, b.size)
        for (i in 0 until minLen) {
            val av = a[i].toInt() and 0xFF
            val bv = b[i].toInt() and 0xFF
            if (av != bv) return av - bv
        }
        return a.size - b.size
    }

    companion object {
        fun hkdfExtract(salt: ByteArray, ikm: ByteArray): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(if (salt.isEmpty()) ByteArray(32) else salt, "HmacSHA256"))
            return mac.doFinal(ikm)
        }

        fun hkdfExpand(prk: ByteArray, info: ByteArray, outputLength: Int): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            val out = ByteArray(outputLength)
            var t = ByteArray(0)
            var offset = 0
            var counter = 1
            while (offset < outputLength) {
                mac.reset()
                mac.update(t)
                mac.update(info)
                mac.update(counter.toByte())
                t = mac.doFinal()
                val copyLen = minOf(t.size, outputLength - offset)
                System.arraycopy(t, 0, out, offset, copyLen)
                offset += copyLen
                counter++
            }
            return out
        }
    }
}

class SessionCipher(
    private val encryptKeyBytes: ByteArray,
    private val decryptKeyBytes: ByteArray,
    private val encryptIvPrefix: ByteArray,
    private val decryptIvPrefix: ByteArray,
    val verificationCode: String,
    val suite: CryptoSuite = CryptoSuite.AES_256_GCM,
    private val sessionPrk: ByteArray = ByteArray(0),
    private val isInitiator: Boolean = true
) {
    private val useNativeChaCha = suite == CryptoSuite.X25519_CHACHA20_POLY1305 && NativeBridge.isLoaded
    private val encryptKeySpec: SecretKeySpec? = if (!useNativeChaCha) SecretKeySpec(encryptKeyBytes, "AES") else null
    private val decryptKeySpec: SecretKeySpec? = if (!useNativeChaCha) SecretKeySpec(decryptKeyBytes, "AES") else null
    private val encryptCipher: Cipher? = if (!useNativeChaCha) Cipher.getInstance("AES/GCM/NoPadding") else null
    private val decryptCipher: Cipher? = if (!useNativeChaCha) Cipher.getInstance("AES/GCM/NoPadding") else null
    private var txSequence = 0L
    private var rxExpectedSequence = 0L
    private val txNonce = ByteArray(12).also { System.arraycopy(encryptIvPrefix, 0, it, 0, 4) }
    private val rxNonce = ByteArray(12).also { System.arraycopy(decryptIvPrefix, 0, it, 0, 4) }
    private val txAad = ByteArray(13)
    private val rxAad = ByteArray(13)

    val cipherSuiteLabel: String = if (useNativeChaCha) {
        "X25519 · ChaCha20-Poly1305 (Native C++)"
    } else {
        CryptoSuite.AES_256_GCM.displayLabel
    }

    fun deriveLaneCipher(laneIndex: Int): SessionCipher {
        val c2sKey = EphemeralKeyExchange.hkdfExpand(sessionPrk, "cbm2-lane-$laneIndex-c2s-key".toByteArray(), 32)
        val s2cKey = EphemeralKeyExchange.hkdfExpand(sessionPrk, "cbm2-lane-$laneIndex-s2c-key".toByteArray(), 32)
        val c2sIv = EphemeralKeyExchange.hkdfExpand(sessionPrk, "cbm2-lane-$laneIndex-c2s-iv".toByteArray(), 4)
        val s2cIv = EphemeralKeyExchange.hkdfExpand(sessionPrk, "cbm2-lane-$laneIndex-s2c-iv".toByteArray(), 4)
        return SessionCipher(
            encryptKeyBytes = if (isInitiator) c2sKey else s2cKey,
            decryptKeyBytes = if (isInitiator) s2cKey else c2sKey,
            encryptIvPrefix = if (isInitiator) c2sIv else s2cIv,
            decryptIvPrefix = if (isInitiator) s2cIv else c2sIv,
            verificationCode = verificationCode,
            suite = suite,
            sessionPrk = sessionPrk,
            isInitiator = isInitiator
        )
    }

    fun deriveLaneAuthTokenHex(): String =
        EphemeralKeyExchange.hkdfExpand(sessionPrk, "cbm2-lane-auth-token".toByteArray(), 16).toHexString()

    @Synchronized
    fun encryptFrame(frameType: Byte, plaintext: ByteArray, length: Int = plaintext.size): EncryptedFrame {
        val seq = txSequence++
        writeLongBE(txNonce, 4, seq)
        txAad[0] = frameType
        writeLongBE(txAad, 1, seq)
        writeIntBE(txAad, 9, length)
        if (useNativeChaCha) {
            val out = ByteArray(length + 16)
            val written = NativeBridge.nativeChaCha20Poly1305Seal(
                encryptKeyBytes, txNonce, txAad, plaintext, 0, length, out, 0
            )
            if (written != length + 16) throw SecurityException("Native ChaCha20 seal failed")
            return EncryptedFrame(frameType, seq, out)
        }
        encryptCipher!!.init(Cipher.ENCRYPT_MODE, encryptKeySpec!!, GCMParameterSpec(128, txNonce))
        encryptCipher.updateAAD(txAad)
        return EncryptedFrame(frameType, seq, encryptCipher.doFinal(plaintext, 0, length))
    }

    @Synchronized
    fun encryptFrameInto(
        frameType: Byte,
        plaintext: ByteArray,
        plainOffset: Int,
        plainLength: Int,
        outBuffer: ByteArray,
        outOffset: Int
    ): Pair<Long, Int> {
        val seq = txSequence++
        writeLongBE(txNonce, 4, seq)
        txAad[0] = frameType
        writeLongBE(txAad, 1, seq)
        writeIntBE(txAad, 9, plainLength)
        if (useNativeChaCha) {
            val written = NativeBridge.nativeChaCha20Poly1305Seal(
                encryptKeyBytes, txNonce, txAad, plaintext, plainOffset, plainLength, outBuffer, outOffset
            )
            if (written != plainLength + 16) throw SecurityException("Native ChaCha20 seal failed")
            return seq to written
        }
        encryptCipher!!.init(Cipher.ENCRYPT_MODE, encryptKeySpec!!, GCMParameterSpec(128, txNonce))
        encryptCipher.updateAAD(txAad)
        return seq to encryptCipher.doFinal(plaintext, plainOffset, plainLength, outBuffer, outOffset)
    }

    @Synchronized
    fun decryptFrame(frameType: Byte, sequence: Long, ciphertext: ByteArray): ByteArray {
        if (sequence != rxExpectedSequence) throw SecurityException("Sequence mismatch")
        rxExpectedSequence++
        writeLongBE(rxNonce, 4, sequence)
        val expectedPlainLen = ciphertext.size - 16
        require(expectedPlainLen >= 0) { "Invalid encrypted frame size" }
        rxAad[0] = frameType
        writeLongBE(rxAad, 1, sequence)
        writeIntBE(rxAad, 9, expectedPlainLen)
        if (useNativeChaCha) {
            val out = ByteArray(expectedPlainLen)
            val read = NativeBridge.nativeChaCha20Poly1305Open(
                decryptKeyBytes, rxNonce, rxAad, ciphertext, 0, ciphertext.size, out, 0
            )
            if (read != expectedPlainLen) throw AEADBadTagException("ChaCha20 tag mismatch")
            return out
        }
        decryptCipher!!.init(Cipher.DECRYPT_MODE, decryptKeySpec!!, GCMParameterSpec(128, rxNonce))
        decryptCipher.updateAAD(rxAad)
        return decryptCipher.doFinal(ciphertext)
    }

    @Synchronized
    fun decryptFrameInto(
        frameType: Byte,
        sequence: Long,
        ciphertext: ByteArray,
        cipherOffset: Int,
        cipherLength: Int,
        outBuffer: ByteArray,
        outOffset: Int
    ): Int {
        if (sequence != rxExpectedSequence) throw SecurityException("Sequence mismatch")
        rxExpectedSequence++
        writeLongBE(rxNonce, 4, sequence)
        val expectedPlainLen = cipherLength - 16
        require(expectedPlainLen >= 0) { "Invalid encrypted frame size" }
        rxAad[0] = frameType
        writeLongBE(rxAad, 1, sequence)
        writeIntBE(rxAad, 9, expectedPlainLen)
        if (useNativeChaCha) {
            val read = NativeBridge.nativeChaCha20Poly1305Open(
                decryptKeyBytes, rxNonce, rxAad, ciphertext, cipherOffset, cipherLength, outBuffer, outOffset
            )
            if (read != expectedPlainLen) throw AEADBadTagException("ChaCha20 tag mismatch")
            return read
        }
        decryptCipher!!.init(Cipher.DECRYPT_MODE, decryptKeySpec!!, GCMParameterSpec(128, rxNonce))
        decryptCipher.updateAAD(rxAad)
        return decryptCipher.doFinal(ciphertext, cipherOffset, cipherLength, outBuffer, outOffset)
    }

    private fun writeLongBE(dst: ByteArray, offset: Int, value: Long) {
        dst[offset] = (value ushr 56).toByte()
        dst[offset + 1] = (value ushr 48).toByte()
        dst[offset + 2] = (value ushr 40).toByte()
        dst[offset + 3] = (value ushr 32).toByte()
        dst[offset + 4] = (value ushr 24).toByte()
        dst[offset + 5] = (value ushr 16).toByte()
        dst[offset + 6] = (value ushr 8).toByte()
        dst[offset + 7] = value.toByte()
    }

    private fun writeIntBE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value ushr 24).toByte()
        dst[offset + 1] = (value ushr 16).toByte()
        dst[offset + 2] = (value ushr 8).toByte()
        dst[offset + 3] = value.toByte()
    }
}

data class EncryptedFrame(val frameType: Byte, val sequence: Long, val ciphertext: ByteArray)

fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }
