#include <jni.h>
#include <cstdint>
#include <cstring>
#include <algorithm>
#include <android/log.h>

#define LOG_TAG "CipherBeamNative"

namespace {

// ============================================================================
// RFC 7748 X25519 (Curve25519) - constant-time 255-bit field arithmetic
// ============================================================================
using gf = int64_t[16];

static inline void car25519(gf o) {
    for (int i = 0; i < 16; ++i) {
        o[i] += (1LL << 16);
        int64_t c = o[i] >> 16;
        o[(i + 1) * (i < 15)] += c - 1 + 37 * (c - 1) * (i == 15);
        o[i] -= c << 16;
    }
}

static inline void sel25519(gf p, gf q, int b) {
    int64_t c = ~(int64_t(b) - 1);
    for (int i = 0; i < 16; ++i) {
        int64_t t = c & (p[i] ^ q[i]);
        p[i] ^= t;
        q[i] ^= t;
    }
}

static inline void pack25519(uint8_t o[32], const gf n) {
    gf m, t;
    for (int i = 0; i < 16; ++i) t[i] = n[i];
    car25519(t);
    car25519(t);
    car25519(t);
    for (int j = 0; j < 2; ++j) {
        m[0] = t[0] - 0xffed;
        for (int i = 1; i < 15; ++i) {
            m[i] = t[i] - 0xffff - ((m[i - 1] >> 16) & 1);
            m[i - 1] &= 0xffff;
        }
        m[15] = t[15] - 0x7fff - ((m[14] >> 16) & 1);
        int b = int((m[15] >> 16) & 1);
        m[14] &= 0xffff;
        sel25519(t, m, 1 - b);
    }
    for (int i = 0; i < 16; ++i) {
        o[2 * i] = uint8_t(t[i] & 0xff);
        o[2 * i + 1] = uint8_t(t[i] >> 8);
    }
}

static inline void unpack25519(gf o, const uint8_t n[32]) {
    for (int i = 0; i < 16; ++i) {
        o[i] = int64_t(n[2 * i]) + (int64_t(n[2 * i + 1]) << 8);
    }
    o[15] &= 0x7fff;
}

static inline void A(gf o, const gf a, const gf b) {
    for (int i = 0; i < 16; ++i) o[i] = a[i] + b[i];
}

static inline void Z(gf o, const gf a, const gf b) {
    for (int i = 0; i < 16; ++i) o[i] = a[i] - b[i];
}

static inline void M(gf o, const gf a, const gf b) {
    int64_t t[31] = {0};
    for (int i = 0; i < 16; ++i) {
        for (int j = 0; j < 16; ++j) {
            t[i + j] += a[i] * b[j];
        }
    }
    for (int i = 0; i < 15; ++i) t[i] += 38 * t[i + 16];
    for (int i = 0; i < 16; ++i) o[i] = t[i];
    car25519(o);
    car25519(o);
}

static inline void S(gf o, const gf a) { M(o, a, a); }

static void inv25519(gf o, const gf i) {
    gf c;
    for (int a = 0; a < 16; ++a) c[a] = i[a];
    for (int a = 253; a >= 0; --a) {
        S(c, c);
        if (a != 2 && a != 4) M(c, c, i);
    }
    for (int a = 0; a < 16; ++a) o[a] = c[a];
}

static void x25519_scalarmult(uint8_t q[32], const uint8_t n[32], const uint8_t p[32]) {
    uint8_t z[32];
    gf x = {0}, a = {0}, b = {0}, c = {0}, d = {0}, e = {0}, f = {0};
    std::memcpy(z, n, 32);
    z[31] = (z[31] & 127) | 64;
    z[0] &= 248;

    unpack25519(x, p);
    a[0] = 1;
    d[0] = 1;
    for (int i = 0; i < 16; ++i) b[i] = x[i];

    for (int i = 254; i >= 0; --i) {
        int r = (z[i >> 3] >> (i & 7)) & 1;
        sel25519(a, b, r);
        sel25519(c, d, r);
        A(e, a, c);
        Z(a, a, c);
        A(c, b, d);
        Z(b, b, d);
        S(d, e);
        S(f, a);
        M(a, c, a);
        M(c, b, e);
        A(e, a, c);
        Z(a, a, c);
        S(b, a);
        Z(c, d, f);
        gf c121665 = {0xdb41, 1};
        M(a, c, c121665);
        A(a, a, d);
        M(c, c, a);
        M(a, d, f);
        M(d, b, x);
        S(b, e);
        sel25519(a, b, r);
        sel25519(c, d, r);
    }
    inv25519(c, c);
    M(a, a, c);
    pack25519(q, a);
}

// ============================================================================
// RFC 8439 ChaCha20-Poly1305 AEAD
// ============================================================================
static inline uint32_t load32_le(const uint8_t* p) {
    return uint32_t(p[0]) | (uint32_t(p[1]) << 8) |
           (uint32_t(p[2]) << 16) | (uint32_t(p[3]) << 24);
}

static inline void store32_le(uint8_t* p, uint32_t v) {
    p[0] = uint8_t(v);
    p[1] = uint8_t(v >> 8);
    p[2] = uint8_t(v >> 16);
    p[3] = uint8_t(v >> 24);
}

static inline void store64_le(uint8_t* p, uint64_t v) {
    store32_le(p, uint32_t(v));
    store32_le(p + 4, uint32_t(v >> 32));
}

static inline uint32_t rotl32(uint32_t x, int n) {
    return (x << n) | (x >> (32 - n));
}

#define QUARTERROUND(x, a, b, c, d) \
    x[a] += x[b]; x[d] = rotl32(x[d] ^ x[a], 16); \
    x[c] += x[d]; x[b] = rotl32(x[b] ^ x[c], 12); \
    x[a] += x[b]; x[d] = rotl32(x[d] ^ x[a], 8);  \
    x[c] += x[d]; x[b] = rotl32(x[b] ^ x[c], 7);

static void chacha20_block(uint8_t out[64], const uint32_t state[16]) {
    uint32_t x[16];
    std::memcpy(x, state, sizeof(x));
    for (int i = 0; i < 10; ++i) {
        QUARTERROUND(x, 0, 4, 8, 12);
        QUARTERROUND(x, 1, 5, 9, 13);
        QUARTERROUND(x, 2, 6, 10, 14);
        QUARTERROUND(x, 3, 7, 11, 15);
        QUARTERROUND(x, 0, 5, 10, 15);
        QUARTERROUND(x, 1, 6, 11, 12);
        QUARTERROUND(x, 2, 7, 8, 13);
        QUARTERROUND(x, 3, 4, 9, 14);
    }
    for (int i = 0; i < 16; ++i) {
        store32_le(out + 4 * i, x[i] + state[i]);
    }
}

static void chacha20_init_state(uint32_t state[16], const uint8_t key[32], const uint8_t nonce[12], uint32_t counter) {
    state[0] = 0x61707865u;
    state[1] = 0x3320646eu;
    state[2] = 0x79622d32u;
    state[3] = 0x6b206574u;
    for (int i = 0; i < 8; ++i) state[4 + i] = load32_le(key + 4 * i);
    state[12] = counter;
    state[13] = load32_le(nonce);
    state[14] = load32_le(nonce + 4);
    state[15] = load32_le(nonce + 8);
}

static void chacha20_xor(
    uint8_t* out, const uint8_t* in, size_t len,
    const uint8_t key[32], const uint8_t nonce[12], uint32_t counter
) {
    uint32_t state[16];
    chacha20_init_state(state, key, nonce, counter);
    uint8_t block[64];
    size_t offset = 0;
    while (offset < len) {
        chacha20_block(block, state);
        state[12]++;
        size_t chunk = std::min<size_t>(64, len - offset);
        for (size_t i = 0; i < chunk; ++i) {
            out[offset + i] = in[offset + i] ^ block[i];
        }
        offset += chunk;
    }
}

// Poly1305 (Donna 32-bit portable constant-time implementation)
struct Poly1305Ctx {
    uint32_t r[5];
    uint32_t h[5];
    uint32_t pad[4];
    uint8_t buf[16];
    size_t leftover;
};

static void poly1305_init(Poly1305Ctx* st, const uint8_t key[32]) {
    st->r[0] = (load32_le(key + 0)) & 0x3ffffffu;
    st->r[1] = (load32_le(key + 3) >> 2) & 0x3ffff03u;
    st->r[2] = (load32_le(key + 6) >> 4) & 0x3ffc0ffu;
    st->r[3] = (load32_le(key + 9) >> 6) & 0x3f03fffu;
    st->r[4] = (load32_le(key + 12) >> 8) & 0x00fffffu;
    std::memset(st->h, 0, sizeof(st->h));
    st->pad[0] = load32_le(key + 16);
    st->pad[1] = load32_le(key + 20);
    st->pad[2] = load32_le(key + 24);
    st->pad[3] = load32_le(key + 28);
    st->leftover = 0;
}

static void poly1305_blocks(Poly1305Ctx* st, const uint8_t* m, size_t bytes, uint32_t hibit) {
    uint32_t r0 = st->r[0], r1 = st->r[1], r2 = st->r[2], r3 = st->r[3], r4 = st->r[4];
    uint32_t s1 = r1 * 5, s2 = r2 * 5, s3 = r3 * 5, s4 = r4 * 5;
    uint32_t h0 = st->h[0], h1 = st->h[1], h2 = st->h[2], h3 = st->h[3], h4 = st->h[4];
    uint32_t hi = hibit << 24;

    while (bytes >= 16) {
        h0 += (load32_le(m + 0)) & 0x3ffffffu;
        h1 += (load32_le(m + 3) >> 2) & 0x3ffffffu;
        h2 += (load32_le(m + 6) >> 4) & 0x3ffffffu;
        h3 += (load32_le(m + 9) >> 6) & 0x3ffffffu;
        h4 += (load32_le(m + 12) >> 8) | hi;

        uint64_t d0 = uint64_t(h0) * r0 + uint64_t(h1) * s4 + uint64_t(h2) * s3 + uint64_t(h3) * s2 + uint64_t(h4) * s1;
        uint64_t d1 = uint64_t(h0) * r1 + uint64_t(h1) * r0 + uint64_t(h2) * s4 + uint64_t(h3) * s3 + uint64_t(h4) * s2;
        uint64_t d2 = uint64_t(h0) * r2 + uint64_t(h1) * r1 + uint64_t(h2) * r0 + uint64_t(h3) * s4 + uint64_t(h4) * s3;
        uint64_t d3 = uint64_t(h0) * r3 + uint64_t(h1) * r2 + uint64_t(h2) * r1 + uint64_t(h3) * r0 + uint64_t(h4) * s4;
        uint64_t d4 = uint64_t(h0) * r4 + uint64_t(h1) * r3 + uint64_t(h2) * r2 + uint64_t(h3) * r1 + uint64_t(h4) * r0;

        uint32_t c;
        c = uint32_t(d0 >> 26); h0 = uint32_t(d0) & 0x3ffffffu; d1 += c;
        c = uint32_t(d1 >> 26); h1 = uint32_t(d1) & 0x3ffffffu; d2 += c;
        c = uint32_t(d2 >> 26); h2 = uint32_t(d2) & 0x3ffffffu; d3 += c;
        c = uint32_t(d3 >> 26); h3 = uint32_t(d3) & 0x3ffffffu; d4 += c;
        c = uint32_t(d4 >> 26); h4 = uint32_t(d4) & 0x3ffffffu; h0 += c * 5;
        c = h0 >> 26; h0 &= 0x3ffffffu; h1 += c;

        m += 16;
        bytes -= 16;
    }

    st->h[0] = h0; st->h[1] = h1; st->h[2] = h2; st->h[3] = h3; st->h[4] = h4;
}

static void poly1305_update(Poly1305Ctx* st, const uint8_t* m, size_t bytes) {
    if (st->leftover > 0) {
        size_t want = std::min(16 - st->leftover, bytes);
        std::memcpy(st->buf + st->leftover, m, want);
        bytes -= want;
        m += want;
        st->leftover += want;
        if (st->leftover < 16) return;
        poly1305_blocks(st, st->buf, 16, 1);
        st->leftover = 0;
    }
    if (bytes >= 16) {
        size_t want = bytes & ~size_t(15);
        poly1305_blocks(st, m, want, 1);
        m += want;
        bytes -= want;
    }
    if (bytes > 0) {
        std::memcpy(st->buf, m, bytes);
        st->leftover = bytes;
    }
}

static void poly1305_pad16(Poly1305Ctx* st, size_t len) {
    static const uint8_t zeros[16] = {0};
    size_t rem = len & 15;
    if (rem != 0) poly1305_update(st, zeros, 16 - rem);
}

static void poly1305_finish(Poly1305Ctx* st, uint8_t mac[16]) {
    if (st->leftover > 0) {
        st->buf[st->leftover++] = 1;
        while (st->leftover < 16) st->buf[st->leftover++] = 0;
        poly1305_blocks(st, st->buf, 16, 0);
    }

    uint32_t h0 = st->h[0], h1 = st->h[1], h2 = st->h[2], h3 = st->h[3], h4 = st->h[4];
    uint32_t c;
    c = h1 >> 26; h1 &= 0x3ffffffu; h2 += c;
    c = h2 >> 26; h2 &= 0x3ffffffu; h3 += c;
    c = h3 >> 26; h3 &= 0x3ffffffu; h4 += c;
    c = h4 >> 26; h4 &= 0x3ffffffu; h0 += c * 5;
    c = h0 >> 26; h0 &= 0x3ffffffu; h1 += c;

    uint32_t g0 = h0 + 5; c = g0 >> 26; g0 &= 0x3ffffffu;
    uint32_t g1 = h1 + c; c = g1 >> 26; g1 &= 0x3ffffffu;
    uint32_t g2 = h2 + c; c = g2 >> 26; g2 &= 0x3ffffffu;
    uint32_t g3 = h3 + c; c = g3 >> 26; g3 &= 0x3ffffffu;
    uint32_t g4 = h4 + c - (1u << 26);

    uint32_t mask = (g4 >> 31) - 1;
    g0 &= mask; g1 &= mask; g2 &= mask; g3 &= mask; g4 &= mask;
    mask = ~mask;
    h0 = (h0 & mask) | g0;
    h1 = (h1 & mask) | g1;
    h2 = (h2 & mask) | g2;
    h3 = (h3 & mask) | g3;
    h4 = (h4 & mask) | g4;

    h0 = h0 | (h1 << 26);
    h1 = (h1 >> 6) | (h2 << 20);
    h2 = (h2 >> 12) | (h3 << 14);
    h3 = (h3 >> 18) | (h4 << 8);

    uint64_t f;
    f = uint64_t(h0) + st->pad[0]; h0 = uint32_t(f);
    f = uint64_t(h1) + st->pad[1] + (f >> 32); h1 = uint32_t(f);
    f = uint64_t(h2) + st->pad[2] + (f >> 32); h2 = uint32_t(f);
    f = uint64_t(h3) + st->pad[3] + (f >> 32); h3 = uint32_t(f);

    store32_le(mac + 0, h0);
    store32_le(mac + 4, h1);
    store32_le(mac + 8, h2);
    store32_le(mac + 12, h3);
}

static void compute_poly1305_tag(
    uint8_t tag[16],
    const uint8_t key[32],
    const uint8_t nonce[12],
    const uint8_t* aad, size_t aad_len,
    const uint8_t* ct, size_t ct_len
) {
    uint32_t state[16];
    uint8_t otk[64];
    chacha20_init_state(state, key, nonce, 0);
    chacha20_block(otk, state);

    Poly1305Ctx ctx;
    poly1305_init(&ctx, otk);
    if (aad_len > 0) {
        poly1305_update(&ctx, aad, aad_len);
        poly1305_pad16(&ctx, aad_len);
    }
    if (ct_len > 0) {
        poly1305_update(&ctx, ct, ct_len);
        poly1305_pad16(&ctx, ct_len);
    }
    uint8_t lengths[16];
    store64_le(lengths, uint64_t(aad_len));
    store64_le(lengths + 8, uint64_t(ct_len));
    poly1305_update(&ctx, lengths, 16);
    poly1305_finish(&ctx, tag);
}

static int ct_equal_16(const uint8_t a[16], const uint8_t b[16]) {
    uint8_t diff = 0;
    for (int i = 0; i < 16; ++i) diff |= (a[i] ^ b[i]);
    return diff == 0 ? 1 : 0;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_cipherbeam_NativeBridge_nativeGetEngineVersion(JNIEnv* env, jobject /* thiz */) {
    return env->NewStringUTF("CipherBeam Native C++17 (X25519 · ChaCha20-Poly1305)");
}

JNIEXPORT jbyteArray JNICALL
Java_com_cipherbeam_NativeBridge_nativeX25519PublicKey(
    JNIEnv* env, jobject /* thiz */, jbyteArray privKeyArr
) {
    static const uint8_t basepoint[32] = {9};
    uint8_t priv[32], pub[32];
    env->GetByteArrayRegion(privKeyArr, 0, 32, reinterpret_cast<jbyte*>(priv));
    x25519_scalarmult(pub, priv, basepoint);
    jbyteArray out = env->NewByteArray(32);
    env->SetByteArrayRegion(out, 0, 32, reinterpret_cast<const jbyte*>(pub));
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_com_cipherbeam_NativeBridge_nativeX25519SharedSecret(
    JNIEnv* env, jobject /* thiz */, jbyteArray privKeyArr, jbyteArray peerPubArr
) {
    uint8_t priv[32], peer[32], shared[32];
    env->GetByteArrayRegion(privKeyArr, 0, 32, reinterpret_cast<jbyte*>(priv));
    env->GetByteArrayRegion(peerPubArr, 0, 32, reinterpret_cast<jbyte*>(peer));
    x25519_scalarmult(shared, priv, peer);
    jbyteArray out = env->NewByteArray(32);
    env->SetByteArrayRegion(out, 0, 32, reinterpret_cast<const jbyte*>(shared));
    return out;
}

JNIEXPORT jint JNICALL
Java_com_cipherbeam_NativeBridge_nativeChaCha20Poly1305Seal(
    JNIEnv* env, jobject /* thiz */,
    jbyteArray keyArr, jbyteArray nonceArr, jbyteArray aadArr,
    jbyteArray plainArr, jint plainOffset, jint plainLen,
    jbyteArray outArr, jint outOffset
) {
    uint8_t key[32], nonce[12], aad[64];
    jsize aadLen = env->GetArrayLength(aadArr);
    if (aadLen > 64) return -1;

    env->GetByteArrayRegion(keyArr, 0, 32, reinterpret_cast<jbyte*>(key));
    env->GetByteArrayRegion(nonceArr, 0, 12, reinterpret_cast<jbyte*>(nonce));
    if (aadLen > 0) {
        env->GetByteArrayRegion(aadArr, 0, aadLen, reinterpret_cast<jbyte*>(aad));
    }

    jbyte* plainPtr = static_cast<jbyte*>(env->GetPrimitiveArrayCritical(plainArr, nullptr));
    if (!plainPtr) return -1;
    jbyte* outPtr = static_cast<jbyte*>(env->GetPrimitiveArrayCritical(outArr, nullptr));
    if (!outPtr) {
        env->ReleasePrimitiveArrayCritical(plainArr, plainPtr, JNI_ABORT);
        return -1;
    }

    uint8_t* ct = reinterpret_cast<uint8_t*>(outPtr + outOffset);
    const uint8_t* pt = reinterpret_cast<const uint8_t*>(plainPtr + plainOffset);
    chacha20_xor(ct, pt, size_t(plainLen), key, nonce, 1);
    compute_poly1305_tag(ct + plainLen, key, nonce, aad, size_t(aadLen), ct, size_t(plainLen));

    env->ReleasePrimitiveArrayCritical(outArr, outPtr, 0);
    env->ReleasePrimitiveArrayCritical(plainArr, plainPtr, JNI_ABORT);
    return plainLen + 16;
}

JNIEXPORT jint JNICALL
Java_com_cipherbeam_NativeBridge_nativeChaCha20Poly1305Open(
    JNIEnv* env, jobject /* thiz */,
    jbyteArray keyArr, jbyteArray nonceArr, jbyteArray aadArr,
    jbyteArray cipherArr, jint cipherOffset, jint cipherLen,
    jbyteArray outArr, jint outOffset
) {
    if (cipherLen < 16) return -1;
    uint8_t key[32], nonce[12], aad[64];
    jsize aadLen = env->GetArrayLength(aadArr);
    if (aadLen > 64) return -1;

    env->GetByteArrayRegion(keyArr, 0, 32, reinterpret_cast<jbyte*>(key));
    env->GetByteArrayRegion(nonceArr, 0, 12, reinterpret_cast<jbyte*>(nonce));
    if (aadLen > 0) {
        env->GetByteArrayRegion(aadArr, 0, aadLen, reinterpret_cast<jbyte*>(aad));
    }

    const int plainLen = cipherLen - 16;
    jbyte* cipherPtr = static_cast<jbyte*>(env->GetPrimitiveArrayCritical(cipherArr, nullptr));
    if (!cipherPtr) return -1;

    const uint8_t* ct = reinterpret_cast<const uint8_t*>(cipherPtr + cipherOffset);
    uint8_t expectedTag[16];
    compute_poly1305_tag(expectedTag, key, nonce, aad, size_t(aadLen), ct, size_t(plainLen));
    if (!ct_equal_16(expectedTag, ct + plainLen)) {
        env->ReleasePrimitiveArrayCritical(cipherArr, cipherPtr, JNI_ABORT);
        return -1; // Authentication failed!
    }

    jbyte* outPtr = static_cast<jbyte*>(env->GetPrimitiveArrayCritical(outArr, nullptr));
    if (!outPtr) {
        env->ReleasePrimitiveArrayCritical(cipherArr, cipherPtr, JNI_ABORT);
        return -1;
    }

    uint8_t* pt = reinterpret_cast<uint8_t*>(outPtr + outOffset);
    chacha20_xor(pt, ct, size_t(plainLen), key, nonce, 1);

    env->ReleasePrimitiveArrayCritical(outArr, outPtr, 0);
    env->ReleasePrimitiveArrayCritical(cipherArr, cipherPtr, JNI_ABORT);
    return plainLen;
}

} // extern "C"
