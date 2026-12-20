package com.example.base64decode

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Base64Codec 단위 테스트.
 * android.util.Base64는 JVM 단계 테스트에서 호출할 수 없으므로
 * Codec 인터페이스를 JDK 구현(java.util.Base64)으로 교체해 순수 로직을 검증한다.
 */
class Base64CodecTest {

    private val jvmCodec = object : Base64Codec.Codec {
        override fun decode(clean: String, urlSafe: Boolean): ByteArray =
            (if (urlSafe) java.util.Base64.getUrlDecoder() else java.util.Base64.getDecoder())
                .decode(clean)

        override fun encode(bytes: ByteArray, urlSafe: Boolean): String =
            (if (urlSafe) java.util.Base64.getUrlEncoder() else java.util.Base64.getEncoder())
                .encodeToString(bytes)
    }

    @Before
    fun setUp() {
        Base64Codec.codec = jvmCodec
    }

    @After
    fun tearDown() {
        Base64Codec.codec = Base64Codec.AndroidCodec
    }

    @Test
    fun `standard base64 decodes`() {
        assertEquals("Hello, World!", Base64Codec.decodeOnce("SGVsbG8sIFdvcmxkIQ=="))
    }

    @Test
    fun `unpadded input is padded and decodes`() {
        assertEquals("Hello, World!", Base64Codec.decodeOnce("SGVsbG8sIFdvcmxkIQ"))
        assertEquals("Hello, World!", Base64Codec.decodeOnce("SGVsbG8sIFdvcmxkIQ="))
    }

    @Test
    fun `length with remainder 1 is rejected`() {
        assertNull(Base64Codec.decodeOnce("SGVsbG8sIFdvcmxkI")) // 17자
        assertNull(Base64Codec.decodeOnce("a"))
        assertNull(Base64Codec.decodeOnce("abcde"))
    }

    @Test
    fun `whitespace inside input is ignored`() {
        assertEquals("Hello, World!", Base64Codec.decodeOnce("SGVsbG8s\nIFdvcmxkIQ=="))
        assertEquals("Hello, World!", Base64Codec.decodeOnce("  SGVsbG8sIFdvcmxkIQ==  "))
    }

    @Test
    fun `non base64 text is rejected`() {
        assertNull(Base64Codec.decodeOnce("hello"))
        assertNull(Base64Codec.decodeOnce("not base64!!"))
        assertNull(Base64Codec.decodeOnce(""))
    }

    @Test
    fun `binary payload with control characters is rejected`() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9)
        val encoded = jvmCodec.encode(bytes, urlSafe = false)
        assertNull(Base64Codec.decodeOnce(encoded))
    }

    @Test
    fun `chain decodes twice and reports rounds`() {
        val result = Base64Codec.decodeChain("U0dWc2JHOHNJRmR2Y214a0lRPT0=")
        assertNotNull(result)
        assertEquals(2, result!!.rounds)
        assertEquals("Hello, World!", result.finalText)
        assertEquals(2, result.steps.size)
    }

    @Test
    fun `chain stops at maxRounds`() {
        var payload = "payload"
        repeat(3) { payload = Base64Codec.encode(payload)!! }
        assertEquals(3, Base64Codec.decodeChain(payload)!!.rounds)
        assertEquals(1, Base64Codec.decodeChain(payload, maxRounds = 1)!!.rounds)
        assertEquals(2, Base64Codec.decodeChain(payload, maxRounds = 2)!!.rounds)
    }

    @Test
    fun `url safe round trip`() {
        val input = "😀 subjects? sort=1"
        val encoded = Base64Codec.encode(input, urlSafe = true)!!
        assertFalse(encoded.contains("+"))
        assertFalse(encoded.contains("/"))
        assertEquals(input, Base64Codec.decodeOnce(encoded))
    }

    @Test
    fun `standard encoding with plus and slash decodes`() {
        val input = "😀"
        val encoded = Base64Codec.encode(input, urlSafe = false)!!
        assertTrue(encoded.contains("+") || encoded.contains("/"))
        assertEquals(input, Base64Codec.decodeOnce(encoded))
    }

    @Test
    fun `url safe alphabet input decodes`() {
        // 이모지의 URL-safe 인코딩은 '-' 포함 → URL_SAFE flag 우선 경로
        val encoded = Base64Codec.encode("😀", urlSafe = true)!!
        assertTrue(encoded.contains("_") || encoded.contains("-"))
        assertEquals("😀", Base64Codec.decodeOnce(encoded))
    }

    @Test
    fun `mixed alphabet is rejected`() {
        assertNull(Base64Codec.decodeOnce("w/8_"))
    }

    @Test
    fun `encode returns null for empty input`() {
        assertNull(Base64Codec.encode(""))
    }

    @Test
    fun `encode round trips for plain text`() {
        val encoded = Base64Codec.encode("테스트 a b c")!!
        assertEquals("테스트 a b c", Base64Codec.decodeOnce(encoded))
    }
}
