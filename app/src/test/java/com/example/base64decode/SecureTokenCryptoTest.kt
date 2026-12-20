package com.example.base64decode

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking

/**
 * 토큰 포맷/공유 토큰/Base64url/프로필 비트/오류 처리 검증.
 * 실제 Argon2id·XChaCha20은 [SecureTokenCryptoSodiumTest]에서 네이티브가 가능할 때 검증한다.
 */
class SecureTokenCryptoTest {

    /** 결정적이고 되돌릴 수 있는 가짜 엔진 (실제 암호학 아님, 포맷 검증 전용). */
    private class FakeEngine : SecureTokenCrypto.Engine {
        var counter = 0
        var lastMemoryKiB = -1
        var lastIterations = -1L
        var forceBadUtf8 = false

        override fun randomBytes(size: Int): ByteArray = ByteArray(size) { i ->
            counter++
            ((counter * 31 + i * 7) and 0xFF).toByte()
        }

        override fun argon2id(
            password: ByteArray,
            salt: ByteArray,
            iterations: Long,
            memoryKiB: Int,
            outLen: Int
        ): ByteArray {
            lastMemoryKiB = memoryKiB
            lastIterations = iterations
            val md = MessageDigest.getInstance("SHA-256")
            md.update(password)
            md.update(salt)
            return md.digest().copyOf(outLen)
        }

        private fun keystream(key: ByteArray, nonce: ByteArray, length: Int): ByteArray {
            val out = ByteArray(length)
            var written = 0
            var block = 0
            while (written < length) {
                val md = MessageDigest.getInstance("SHA-256")
                md.update(key)
                md.update(nonce)
                md.update(block.toByte())
                val digest = md.digest()
                val n = minOf(digest.size, length - written)
                System.arraycopy(digest, 0, out, written, n)
                written += n
                block++
            }
            return out
        }

        private fun tag(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray): ByteArray {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(key)
            md.update(nonce)
            md.update(ciphertext)
            return md.digest().copyOf(SecureTokenCrypto.TAG_BYTES)
        }

        override fun xchachaEncrypt(plaintext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray {
            val stream = keystream(key, nonce, plaintext.size)
            val cipher = ByteArray(plaintext.size) { (plaintext[it].toInt() xor stream[it].toInt()).toByte() }
            val t = tag(key, nonce, cipher)
            return cipher + t
        }

        override fun xchachaDecrypt(ciphertext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray {
            if (forceBadUtf8) return byteArrayOf(0xC3.toByte(), 0x28)
            if (ciphertext.size < SecureTokenCrypto.TAG_BYTES) throw SecureTokenCrypto.CryptoException("bad")
            val body = ciphertext.copyOfRange(0, ciphertext.size - SecureTokenCrypto.TAG_BYTES)
            val gotTag = ciphertext.copyOfRange(ciphertext.size - SecureTokenCrypto.TAG_BYTES, ciphertext.size)
            if (!MessageDigest.isEqual(gotTag, tag(key, nonce, body))) {
                throw SecureTokenCrypto.CryptoException("auth failed")
            }
            val stream = keystream(key, nonce, body.size)
            return ByteArray(body.size) { (body[it].toInt() xor stream[it].toInt()).toByte() }
        }
    }

    private val fake = FakeEngine()

    @After
    fun tearDown() {
        SecureTokenCrypto.engine = SecureTokenCrypto.SodiumEngine
    }

    @Test
    fun `inspect token detects canonical share token and profile bit`() {
        useFake()
        val std = SecureTokenCrypto.encrypt("inspect", "pw", SecureTokenCrypto.Profile.STANDARD)
        val stdInfo = SecureTokenCrypto.inspectToken(std.canonicalToken)
        assertNotNull(stdInfo)
        assertEquals(std.canonicalToken, stdInfo!!.canonicalToken)
        assertEquals(SecureTokenCrypto.Profile.STANDARD, stdInfo.profile)
        assertEquals(SecureTokenCrypto.Profile.STANDARD, SecureTokenCrypto.inspectToken(std.shareToken)!!.profile)

        val compat = SecureTokenCrypto.encrypt("inspect", "pw", SecureTokenCrypto.Profile.COMPATIBILITY)
        assertEquals(SecureTokenCrypto.Profile.COMPATIBILITY, SecureTokenCrypto.inspectToken(compat.shareToken)!!.profile)
    }

    @Test
    fun `inspect token rejects plain base64 and malformed tokens`() {
        useFake()
        val token = SecureTokenCrypto.encrypt("inspect", "pw").canonicalToken
        assertNull(SecureTokenCrypto.inspectToken(""))
        assertNull(SecureTokenCrypto.inspectToken("SGVsbG8sIFdvcmxkIQ=="))
        assertNull(SecureTokenCrypto.inspectToken("Zm9v"))
        assertNull(SecureTokenCrypto.inspectToken(token.take(60)))
        assertNull(SecureTokenCrypto.inspectToken("$token="))
        assertNull(SecureTokenCrypto.inspectToken("$token!"))
    }

    @Test
    fun `key bruteforce finds matching saved key`() = runBlocking {
        useFake()
        val token = SecureTokenCrypto.encrypt("brute force", "right-key").canonicalToken
        val keys = listOf(
            SavedKey("1", "틀린 키", "wrong-key", 0),
            SavedKey("2", "맞는 키", "right-key", 0)
        )
        var lastDone = 0
        var lastTotal = 0
        val hit = KeyBruteforce.tryKeys(token, keys) { done, total, _ ->
            lastDone = done
            lastTotal = total
        }
        assertEquals("2", hit?.key?.id)
        assertEquals("brute force", hit?.result?.plaintext)
        assertEquals(2, lastDone)
        assertEquals(2, lastTotal)
    }


    private fun useFake() {
        SecureTokenCrypto.engine = fake
    }

    // ── Base64url ──────────────────────────────────────────────────────────
    @Test
    fun `base64url matches rfc vectors without padding`() {
        assertEquals("", Base64Url.encode(byteArrayOf()))
        assertEquals("Zg", Base64Url.encode("f".toByteArray()))
        assertEquals("Zm8", Base64Url.encode("fo".toByteArray()))
        assertEquals("Zm9v", Base64Url.encode("foo".toByteArray()))
        assertEquals("Zm9vYg", Base64Url.encode("foob".toByteArray()))
        assertEquals("Zm9vYmE", Base64Url.encode("fooba".toByteArray()))
        assertEquals("Zm9vYmFy", Base64Url.encode("foobar".toByteArray()))
        // URL-safe alphabet for bytes 0xFB, 0xFF
        assertEquals("-_8", Base64Url.encode(byteArrayOf(0xFB.toByte(), 0xFF.toByte())))
        assertArrayEquals(byteArrayOf(0xFB.toByte(), 0xFF.toByte()), Base64Url.decode("-_8"))
    }

    @Test
    fun `base64url roundtrips every length`() {
        val bytes = ByteArray(64) { (it * 37 + 11).toByte() }
        assertEquals("", Base64Url.encode(ByteArray(0)))
        for (size in 1 until bytes.size) {
            val slice = bytes.copyOfRange(0, size)
            val encoded = Base64Url.encode(slice)
            assertFalse(encoded.contains('='))
            assertArrayEquals(slice, Base64Url.decode(encoded))
        }
    }

    @Test
    fun `base64url rejects padding and invalid chars`() {
        assertNull(Base64Url.decode("Zg=="))
        assertNull(Base64Url.decode("Zm9v!"))
        assertNull(Base64Url.decode("a"))
        assertNull(Base64Url.decode(""))
        assertNull(Base64Url.decode("Zm9v\n"))
    }

    // ── 공유 토큰 (유사문자) ────────────────────────────────────────────────
    @Test
    fun `share token normalize accepts canonical and homoglyphs`() {
        val canonical = "abc-a_c0xyz"
        val shared = "\u0430b\u0441-\u0430_\u04410\u0445\u0443z" // 키릴 а/с/х/у
        assertEquals(canonical, ShareTokens.normalize(canonical))
        assertEquals(canonical, ShareTokens.normalize(shared))
        assertEquals(canonical, ShareTokens.normalize("  $shared\n"))
        assertNotEquals(canonical, shared)
    }

    @Test
    fun `share token normalize rejects invalid characters`() {
        for (bad in listOf("", "   ", "abc=", "abc+def", "abc/def", "abc!", "토큰", "Zm9v\u0430=")) {
            try {
                ShareTokens.normalize(bad)
                fail("should reject: $bad")
            } catch (_: SecureTokenCrypto.CryptoException) {
                // expected
            }
        }
    }

    @Test
    fun `obfuscate replaces only homoglyph candidates and normalizes back`() {
        val canonical = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
        val shared = ShareTokens.obfuscate(canonical, kotlin.random.Random(42))
        assertEquals(canonical.length, shared.length)
        assertNotEquals(canonical, shared)
        assertEquals(canonical, ShareTokens.normalize(shared))

        val candidates = "aceopxy".toSet()
        canonical.forEachIndexed { i, ch ->
            if (shared[i] != ch) assertTrue("only candidates may change: $ch", ch in candidates)
            assertEquals(ch, canonical[i])
        }
        // 후보가 없으면 그대로
        assertEquals("ABC123-_", ShareTokens.obfuscate("ABC123-_", kotlin.random.Random(1)))
    }

    @Test
    fun `obfuscate min count by token length`() {
        for (len in listOf(20, 49, 50, 120, 200, 201, 600)) {
            val token = "a".repeat(len)
            val shared = ShareTokens.obfuscate(token, kotlin.random.Random(7))
            val changed = shared.count { it != 'a' }
            val expectedMin = when {
                len < 50 -> 4
                len <= 200 -> 6
                else -> 12
            }
            assertTrue("len=$len changed=$changed min=$expectedMin", changed >= expectedMin)
            assertTrue("len=$len changed=$changed", changed >= (len * 0.1).toInt())
            assertEquals(token, ShareTokens.normalize(shared))
        }
    }

    // ── 토큰 포맷 + 프로필 ──────────────────────────────────────────────────
    @Test
    fun `encrypt layout matches documented byte offsets and compatibility bit`() {
        useFake()
        val plaintext = "layout test"
        val std = SecureTokenCrypto.encrypt(plaintext, "pw", SecureTokenCrypto.Profile.STANDARD)
        val rawStd = Base64Url.decode(std.canonicalToken)!!
        assertEquals(
            SecureTokenCrypto.SALT_BYTES + SecureTokenCrypto.NONCE_BYTES +
                plaintext.toByteArray().size + SecureTokenCrypto.TAG_BYTES,
            rawStd.size
        )
        assertEquals(0, rawStd[SecureTokenCrypto.SALT_BYTES - 1].toInt() and 1)
        assertTrue(std.shareToken.length % 4 != 1)
        assertEquals(String(rawStd, Charsets.ISO_8859_1), String(Base64Url.decode(ShareTokens.normalize(std.shareToken))!!, Charsets.ISO_8859_1))

        val compat = SecureTokenCrypto.encrypt(plaintext, "pw", SecureTokenCrypto.Profile.COMPATIBILITY)
        val rawCompat = Base64Url.decode(compat.canonicalToken)!!
        assertEquals(1, rawCompat[SecureTokenCrypto.SALT_BYTES - 1].toInt() and 1)
        assertEquals(19456, fake.lastMemoryKiB)
        assertEquals(2L, fake.lastIterations)
    }

    @Test
    fun `encrypt then decrypt roundtrip standard and compatibility`() {
        useFake()
        for (profile in SecureTokenCrypto.Profile.values()) {
            val token = SecureTokenCrypto.encrypt("비밀 메시지 🔐", "비밀번호", profile)
            val out = SecureTokenCrypto.decrypt(token.shareToken, "비밀번호")
            assertEquals("비밀 메시지 🔐", out.plaintext)
            assertEquals(profile, out.profile)
            // canonical 토큰도 복호화 가능
            val out2 = SecureTokenCrypto.decrypt(token.canonicalToken, "비밀번호")
            assertEquals("비밀 메시지 🔐", out2.plaintext)
            assertEquals(profile, out2.profile)
        }
    }

    @Test
    fun `decrypt uses profile memory from token salt bit`() {
        useFake()
        val token = SecureTokenCrypto.encrypt("x", "pw", SecureTokenCrypto.Profile.COMPATIBILITY)
        fake.lastMemoryKiB = -1
        SecureTokenCrypto.decrypt(token.canonicalToken, "pw")
        assertEquals(19456, fake.lastMemoryKiB)
    }

    @Test
    fun `password is NFC normalized on both sides`() {
        useFake()
        val composed = "\u00E9" // é
        val decomposed = "e\u0301" // e + combining acute
        val token = SecureTokenCrypto.encrypt("text", composed)
        assertEquals("text", SecureTokenCrypto.decrypt(token.canonicalToken, decomposed).plaintext)
        assertArrayEquals(
            java.text.Normalizer.normalize(composed, java.text.Normalizer.Form.NFC).toByteArray(),
            java.text.Normalizer.normalize(decomposed, java.text.Normalizer.Form.NFC).toByteArray()
        )
    }

    @Test
    fun `wrong password or tampered token fails without leaking plaintext`() {
        useFake()
        val token = SecureTokenCrypto.encrypt("secret", "right-password", SecureTokenCrypto.Profile.STANDARD)
        try {
            SecureTokenCrypto.decrypt(token.canonicalToken, "wrong-password")
            fail("should fail")
        } catch (e: SecureTokenCrypto.CryptoException) {
            assertFalse(e.isMemoryError)
        }

        val raw = Base64Url.decode(token.canonicalToken)!!
        val tampered = raw.copyOf()
        tampered[tampered.lastIndex - SecureTokenCrypto.TAG_BYTES - 1] =
            (tampered[tampered.lastIndex - SecureTokenCrypto.TAG_BYTES - 1].toInt() xor 1).toByte()
        try {
            SecureTokenCrypto.decrypt(Base64Url.encode(tampered), "right-password")
            fail("should fail")
        } catch (_: SecureTokenCrypto.CryptoException) {
            // expected
        }
    }

    @Test
    fun `decrypt rejects malformed and short tokens`() {
        useFake()
        val tooShort = Base64Url.encode(ByteArray(SecureTokenCrypto.SALT_BYTES + SecureTokenCrypto.NONCE_BYTES + SecureTokenCrypto.TAG_BYTES - 1))
        for (bad in listOf("", "   ", "not base64!", "abc", tooShort)) {
            try {
                SecureTokenCrypto.decrypt(bad, "pw")
                fail("should reject: $bad")
            } catch (_: SecureTokenCrypto.CryptoException) {
                // expected
            }
        }
    }

    @Test
    fun `invalid utf8 plaintext is rejected`() {
        useFake()
        val token = SecureTokenCrypto.encrypt("placeholder", "pw")
        fake.forceBadUtf8 = true
        try {
            SecureTokenCrypto.decrypt(token.canonicalToken, "pw")
            fail("should reject invalid UTF-8")
        } catch (_: SecureTokenCrypto.CryptoException) {
            // expected
        } finally {
            fake.forceBadUtf8 = false
        }
    }

    @Test
    fun `encrypt validates input and 1MB limit`() {
        useFake()
        try {
            SecureTokenCrypto.encrypt("", "pw"); fail()
        } catch (_: SecureTokenCrypto.CryptoException) {}
        try {
            SecureTokenCrypto.encrypt("text", ""); fail()
        } catch (_: SecureTokenCrypto.CryptoException) {}

        val huge = "a".repeat(SecureTokenCrypto.MAX_PLAINTEXT_BYTES + 1)
        try {
            SecureTokenCrypto.encrypt(huge, "pw"); fail()
        } catch (e: SecureTokenCrypto.CryptoException) {
            assertTrue(e.message!!.contains("1 MB"))
        }
    }

    @Test
    fun `decrypt validates inputs`() {
        useFake()
        try {
            SecureTokenCrypto.decrypt("", "pw"); fail()
        } catch (_: SecureTokenCrypto.CryptoException) {}
        try {
            SecureTokenCrypto.decrypt("abc", ""); fail()
        } catch (_: SecureTokenCrypto.CryptoException) {}
    }

    @Test
    fun `share token from encrypt decrypts and every call uses fresh salt nonce`() {
        useFake()
        val a = SecureTokenCrypto.encrypt("same", "pw")
        val b = SecureTokenCrypto.encrypt("same", "pw")
        assertNotEquals(a.canonicalToken, b.canonicalToken)
        assertNotEquals(a.shareToken, b.shareToken)
        assertEquals("same", SecureTokenCrypto.decrypt(a.shareToken, "pw").plaintext)
        assertEquals("same", SecureTokenCrypto.decrypt(b.shareToken, "pw").plaintext)
        assertNotNull(Base64Url.decode(a.canonicalToken))
    }
}
