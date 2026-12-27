package com.cipherbeam

import android.os.Build

/**
 * Native C++17 JNI bridge (libcipherbeam_native.so) providing:
 * - Constant-time RFC 7748 X25519 key exchange
 * - Zero-copy RFC 8439 ChaCha20-Poly1305 AEAD using GetPrimitiveArrayCritical
 *
 * Falls back gracefully to ECDH P-256 + AES-256-GCM if unavailable.
 */
object NativeBridge {
    const val LIBRARY_NAME = "cipherbeam_native"

    val isLoaded: Boolean = try {
        System.loadLibrary(LIBRARY_NAME)
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    fun engineLabel(): String = if (isLoaded) {
        try {
            nativeGetEngineVersion()
        } catch (_: Throwable) {
            "CipherBeam Native C++17"
        }
    } else {
        "CipherBeam Kotlin E2EE Fallback (ECDH P-256 · AES-256-GCM)"
    }

    fun primaryAbi(): String = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

    @JvmStatic
    external fun nativeGetEngineVersion(): String

    @JvmStatic
    external fun nativeX25519PublicKey(privKey: ByteArray): ByteArray

    @JvmStatic
    external fun nativeX25519SharedSecret(privKey: ByteArray, peerPubKey: ByteArray): ByteArray

    @JvmStatic
    external fun nativeChaCha20Poly1305Seal(
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray,
        plainOffset: Int,
        plainLen: Int,
        outBuffer: ByteArray,
        outOffset: Int
    ): Int

    @JvmStatic
    external fun nativeChaCha20Poly1305Open(
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
        cipherOffset: Int,
        cipherLen: Int,
        outBuffer: ByteArray,
        outOffset: Int
    ): Int
}
