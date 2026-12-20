package com.example.base64decode

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume
import org.junit.Before
import org.junit.Test

/**
 * 실제 libsodium 네이티브가 붙어 있을 때만 실행되는 상호운용 테스트.
 * - 일반 JVM 테스트에서는 libsodium/JNA 네이티브가 없으면 자동 skip.
 * - Secure Encoder(Argon2id 64/19 MiB + XChaCha20-Poly1305 IETF) 형식으로
 *   독립 생성한 기준 토큰을 복호화하고, 다시 암호화한 토큰을 검증한다.
 */
class SecureTokenCryptoSodiumTest {

    private val plaintext = "Hello, Secure Encoder! 안녕 🔐"
    private val password = "correct horse battery staple"

    // libsodium ctypes + 사이트 JS 스펙으로 독립 생성한 기준 토큰 (고정 salt/nonce)
    private val standardVector =
        "AAECAwQFBgcICQoLDA0ODhAREhMUFRYXGBkaGxwdHh8gISIjJCUmJwgXjfQ4MSkIaA_EZ7BNJ1INkhgqY9Iraa5ZvtaQjuY2BSMLOHwzUz1fv7Z-kFOn7VxC"
    private val compatVector =
        "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJ71Q0X-WQi5LBpvgXfB9jHZ1OP1UmFaWgfeidBVDMoR0N6LaMImbXU2x_WOIyH35nQu7"

    @Before
    fun requireNative() {
        try {
            SecureTokenCrypto.engine = SecureTokenCrypto.SodiumEngine
            val sodium = com.goterl.lazysodium.SodiumAndroid()
            check(sodium.sodium_init() >= 0)
            // 실제 호출로 네이티브 로딩 확인
            sodium.randombytes_buf(ByteArray(8), 8)
        } catch (t: Throwable) {
            Assume.assumeTrue(
                "native libsodium unavailable (${t.javaClass.simpleName}: ${t.message})",
                false
            )
        }
    }

    @After
    fun tearDown() {
        SecureTokenCrypto.engine = SecureTokenCrypto.SodiumEngine
    }

    @Test
    fun `decrypts standard reference token created from site spec`() {
        val out = SecureTokenCrypto.decrypt(standardVector, password)
        assertEquals(plaintext, out.plaintext)
        assertEquals(SecureTokenCrypto.Profile.STANDARD, out.profile)
        val shared = ShareTokens.obfuscate(standardVector, kotlin.random.Random(123))
        assertNotEquals(standardVector, shared)
        assertEquals(plaintext, SecureTokenCrypto.decrypt(shared, password).plaintext)
    }

    @Test
    fun `decrypts compatibility reference token and detects profile bit`() {
        val out = SecureTokenCrypto.decrypt(compatVector, password)
        assertEquals(plaintext, out.plaintext)
        assertEquals(SecureTokenCrypto.Profile.COMPATIBILITY, out.profile)
    }

    @Test
    fun `wrong password fails reference token`() {
        try {
            SecureTokenCrypto.decrypt(standardVector, "wrong password")
            fail("wrong password must fail")
        } catch (_: SecureTokenCrypto.CryptoException) {
        }
    }

    @Test
    fun `encrypt roundtrip both profiles and share token normalizes`() {
        for (profile in SecureTokenCrypto.Profile.values()) {
            val r = SecureTokenCrypto.encrypt(plaintext, password, profile)
            assertEquals(profile, r.profile)
            assertEquals(
                SecureTokenCrypto.SALT_BYTES + SecureTokenCrypto.NONCE_BYTES +
                    plaintext.toByteArray().size + SecureTokenCrypto.TAG_BYTES,
                Base64Url.decode(r.canonicalToken)!!.size
            )
            assertEquals(r.canonicalToken, ShareTokens.normalize(r.shareToken))
            assertTrue(r.shareToken.isNotEmpty())
            assertEquals(plaintext, SecureTokenCrypto.decrypt(r.shareToken, password).plaintext)
            assertEquals(plaintext, SecureTokenCrypto.decrypt(r.canonicalToken, password).plaintext)
            assertEquals(profile, SecureTokenCrypto.decrypt(r.shareToken, password).profile)
        }
    }

    @Test
    fun `NFC password normalization works with native crypto`() {
        val composed = "caf\u00E9"
        val decomposed = "cafe\u0301"
        val r = SecureTokenCrypto.encrypt("nfc test", decomposed)
        assertEquals("nfc test", SecureTokenCrypto.decrypt(r.shareToken, composed).plaintext)
        assertNotEquals(composed, decomposed)
    }
}
