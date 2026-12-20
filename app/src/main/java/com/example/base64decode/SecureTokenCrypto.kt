package com.example.base64decode

import com.goterl.lazysodium.SodiumAndroid
import com.goterl.lazysodium.interfaces.PwHash
import com.sun.jna.NativeLong
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/**
 * Secure Encoder(https://securencode.hidencode.workers.dev/)와 호환되는 오프라인 암호화.
 *
 * 토큰 형식 (base64url, padding 없음):
 *   salt(16 bytes) || nonce(24 bytes) || XChaCha20-Poly1305 ciphertext + tag(16 bytes)
 *
 * - KDF: Argon2id (libsodium crypto_pwhash, v1.3), 32 byte key
 *     표준 프로필: opslimit=2, memlimit=64 MiB   (salt[15] LSB = 0)
 *     호환 프로필: opslimit=2, memlimit=19 MiB   (salt[15] LSB = 1)
 * - AEAD: XChaCha20-Poly1305-IETF (no AAD, no secret nonce)
 * - 비밀번호는 NFC 정규화 후 UTF-8, 평문은 UTF-8 그대로
 * - 출력 토큰은 사이트와 동일하게 일부 영문자를 키릴 유사문자로 치환한 "공유용 토큰".
 *   복호화 시 자동으로 정규화하므로 canonical/공유용 토큰 모두 입력 가능하다.
 */
object SecureTokenCrypto {
    const val SALT_BYTES = 16
    const val NONCE_BYTES = 24
    const val KEY_BYTES = 32
    const val TAG_BYTES = 16
    const val MAX_PLAINTEXT_BYTES = 1_000_000

    private const val HEADER_BYTES = SALT_BYTES + NONCE_BYTES
    private const val MIN_TOKEN_BYTES = HEADER_BYTES + TAG_BYTES
    private const val DECRYPT_ERROR =
        "복호화에 실패했어요. 비밀번호가 틀렸거나 토큰이 손상되었거나 지원하지 않는 형식이에요."

    enum class Profile(
        val bit: Int,
        val memoryKiB: Int,
        val iterations: Long,
        val label: String
    ) {
        STANDARD(0, 65536, 2L, "표준 · 64 MiB"),
        COMPATIBILITY(1, 19456, 2L, "호환 · 19 MiB")
    }

    data class EncryptResult(
        val shareToken: String,
        val canonicalToken: String,
        val profile: Profile,
        val plaintextBytes: Int
    )

    data class DecryptResult(
        val plaintext: String,
        val profile: Profile
    )

    /** 암호화 토큰으로 보이는 입력의 헤더 정보 (실제 복호화 전 단계). */
    data class TokenInfo(
        val canonicalToken: String,
        val profile: Profile,
        val rawBytes: Int,
        val ciphertextBytes: Int
    )

    class CryptoException(message: String, val isMemoryError: Boolean = false) : Exception(message)

    internal interface Engine {
        fun randomBytes(size: Int): ByteArray
        fun argon2id(password: ByteArray, salt: ByteArray, iterations: Long, memoryKiB: Int, outLen: Int): ByteArray
        fun xchachaEncrypt(plaintext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray
        fun xchachaDecrypt(ciphertext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray
        fun wipe(bytes: ByteArray) {}
    }

    /** 테스트에서 교체 가능한 엔진. 기본값은 libsodium 네이티브 구현. */
    internal var engine: Engine = SodiumEngine

    internal object SodiumEngine : Engine {
        private val sodium: SodiumAndroid by lazy { SodiumAndroid() }

        override fun randomBytes(size: Int): ByteArray {
            val out = ByteArray(size)
            sodium.randombytes_buf(out, size)
            return out
        }

        override fun argon2id(
            password: ByteArray,
            salt: ByteArray,
            iterations: Long,
            memoryKiB: Int,
            outLen: Int
        ): ByteArray {
            val out = ByteArray(outLen)
            val memory = NativeLong(memoryKiB.toLong() * 1024L)
            val rc = try {
                sodium.crypto_pwhash(
                    out,
                    outLen.toLong(),
                    password,
                    password.size.toLong(),
                    salt,
                    iterations,
                    memory,
                    PwHash.Alg.PWHASH_ALG_ARGON2ID13.value
                )
            } catch (_: OutOfMemoryError) {
                throw CryptoException(MEMORY_ERROR_ENCRYPT, isMemoryError = true)
            } catch (_: LinkageError) {
                throw CryptoException("암호화 라이브러리를 불러오지 못했어요.")
            }
            if (rc != 0) throw CryptoException(MEMORY_ERROR_ENCRYPT, isMemoryError = true)
            return out
        }

        override fun xchachaEncrypt(plaintext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray {
            val out = ByteArray(plaintext.size + TAG_BYTES)
            val outLen = LongArray(1)
            val rc = sodium.crypto_aead_xchacha20poly1305_ietf_encrypt(
                out,
                outLen,
                plaintext,
                plaintext.size.toLong(),
                null,
                0L,
                null,
                nonce,
                key
            )
            if (rc != 0) throw CryptoException("암호화에 실패했어요.")
            val n = outLen[0].toInt()
            return if (n == out.size) out else out.copyOf(n)
        }

        override fun xchachaDecrypt(ciphertext: ByteArray, nonce: ByteArray, key: ByteArray): ByteArray {
            if (ciphertext.size < TAG_BYTES) throw CryptoException(DECRYPT_ERROR)
            val out = ByteArray(ciphertext.size - TAG_BYTES)
            val outLen = LongArray(1)
            val rc = sodium.crypto_aead_xchacha20poly1305_ietf_decrypt(
                out,
                outLen,
                null,
                ciphertext,
                ciphertext.size.toLong(),
                null,
                0L,
                nonce,
                key
            )
            if (rc != 0) throw CryptoException(DECRYPT_ERROR)
            val n = outLen[0].toInt()
            return if (n == out.size) out else out.copyOf(n)
        }

        override fun wipe(bytes: ByteArray) {
            if (bytes.isNotEmpty()) sodium.sodium_memzero(bytes, bytes.size)
        }
    }

    fun encrypt(
        plaintext: String,
        password: String,
        profile: Profile = Profile.STANDARD
    ): EncryptResult {
        if (plaintext.isEmpty()) throw CryptoException("암호화할 텍스트를 입력해 주세요.")
        if (password.isEmpty()) throw CryptoException("비밀번호를 입력해 주세요.")

        val plainBytes = plaintext.toByteArray(Charsets.UTF_8)
        if (plainBytes.size > MAX_PLAINTEXT_BYTES) {
            throw CryptoException("텍스트가 1 MB(UTF-8) 제한을 초과했어요.")
        }

        val salt = engine.randomBytes(SALT_BYTES)
        salt[SALT_BYTES - 1] = ((salt[SALT_BYTES - 1].toInt() and 0xFE) or (profile.bit and 1)).toByte()
        val nonce = engine.randomBytes(NONCE_BYTES)
        val normalizedPassword = normalizeNfc(password).toByteArray(Charsets.UTF_8)
        var key: ByteArray? = null
        try {
            key = engine.argon2id(
                normalizedPassword,
                salt,
                profile.iterations,
                profile.memoryKiB,
                KEY_BYTES
            )
            val cipher = engine.xchachaEncrypt(plainBytes, nonce, key)
            val tokenBytes = ByteArray(HEADER_BYTES + cipher.size)
            System.arraycopy(salt, 0, tokenBytes, 0, SALT_BYTES)
            System.arraycopy(nonce, 0, tokenBytes, SALT_BYTES, NONCE_BYTES)
            System.arraycopy(cipher, 0, tokenBytes, HEADER_BYTES, cipher.size)
            val canonical = Base64Url.encode(tokenBytes)
            val share = ShareTokens.obfuscate(canonical)
            return EncryptResult(
                shareToken = share,
                canonicalToken = canonical,
                profile = profile,
                plaintextBytes = plainBytes.size
            )
        } catch (e: OutOfMemoryError) {
            throw CryptoException(MEMORY_ERROR_ENCRYPT, isMemoryError = true)
        } finally {
            engine.wipe(normalizedPassword)
            engine.wipe(plainBytes)
            key?.let { engine.wipe(it) }
        }
    }

    fun decrypt(tokenInput: String, password: String): DecryptResult {
        if (tokenInput.isBlank()) throw CryptoException("복호화할 토큰을 입력해 주세요.")
        if (password.isEmpty()) throw CryptoException("비밀번호를 입력해 주세요.")

        val canonical = ShareTokens.normalize(tokenInput)
        val raw = Base64Url.decode(canonical) ?: throw CryptoException(DECRYPT_ERROR)
        if (raw.size < MIN_TOKEN_BYTES) throw CryptoException(DECRYPT_ERROR)

        val salt = raw.copyOfRange(0, SALT_BYTES)
        val nonce = raw.copyOfRange(SALT_BYTES, HEADER_BYTES)
        val cipher = raw.copyOfRange(HEADER_BYTES, raw.size)
        val profile = if ((salt[SALT_BYTES - 1].toInt() and 1) == 1) {
            Profile.COMPATIBILITY
        } else {
            Profile.STANDARD
        }
        val normalizedPassword = normalizeNfc(password).toByteArray(Charsets.UTF_8)
        var key: ByteArray? = null
        var plain: ByteArray? = null
        try {
            key = engine.argon2id(
                normalizedPassword,
                salt,
                profile.iterations,
                profile.memoryKiB,
                KEY_BYTES
            )
            plain = engine.xchachaDecrypt(cipher, nonce, key)
            val text = try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(plain))
                    .toString()
            } catch (_: CharacterCodingException) {
                throw CryptoException(DECRYPT_ERROR)
            }
            return DecryptResult(text, profile)
        } catch (e: CryptoException) {
            throw e
        } catch (_: OutOfMemoryError) {
            throw CryptoException(MEMORY_ERROR_ENCRYPT, isMemoryError = true)
        } finally {
            engine.wipe(normalizedPassword)
            key?.let { engine.wipe(it) }
            plain?.let { engine.wipe(it) }
        }
    }

    /**
     * 토큰일 가능성이 있는 입력을 검사한다. 실제 복호화는 하지 않는다.
     * - 공유 토큰의 키릴 유사문자를 정규화한다.
     * - Base64url(무패딩) 형식과 최소 길이, 정규 재인코딩 일치를 확인한다.
     * - salt 마지막 비트로 표준/호환 프로필을 읽는다.
     * 일반 Base64 문자열도 길이가 길면 후보가 될 수 있으므로, 호출부는
     * 저장된 키로 복호화를 시도한 뒤 실패하면 Base64 해석으로 되돌아가야 한다.
     */
    fun inspectToken(tokenInput: String): TokenInfo? {
        val compact = tokenInput.filterNot { it.isWhitespace() }
        if (compact.isEmpty()) return null
        if (compact.any { it == '+' || it == '/' || it == '=' }) return null
        val canonical = try {
            ShareTokens.normalize(compact)
        } catch (_: CryptoException) {
            return null
        }
        val raw = Base64Url.decode(canonical) ?: return null
        if (raw.size < MIN_TOKEN_BYTES) return null
        if (Base64Url.encode(raw) != canonical) return null
        val profile = if ((raw[SALT_BYTES - 1].toInt() and 1) == 1) {
            Profile.COMPATIBILITY
        } else {
            Profile.STANDARD
        }
        return TokenInfo(
            canonicalToken = canonical,
            profile = profile,
            rawBytes = raw.size,
            ciphertextBytes = raw.size - HEADER_BYTES
        )
    }

    private fun normalizeNfc(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFC)
}

private const val MEMORY_ERROR_ENCRYPT =
    "이 기기에서 Argon2id 메모리를 할당하지 못했어요. 호환 프로필(19 MiB)로 다시 시도해 주세요."

/**
 * Secure Encoder의 "share token" 난독화.
 * 일부 영문자(a,c,e,o,p,x,y)를 시각적으로 같은 키릴 문자로 치환하고,
 * 복호화 시 원래 영문자로 되돌린 뒤 허용 문자만 남긴다.
 */
internal object ShareTokens {
    private val LATIN_TO_CYRILLIC: Map<Char, Char> = mapOf(
        'a' to '\u0430', // а
        'c' to '\u0441', // с
        'e' to '\u0435', // е
        'o' to '\u043E', // о
        'p' to '\u0440', // р
        'x' to '\u0445', // х
        'y' to '\u0443'  // у
    )
    private val CYRILLIC_TO_LATIN: Map<Char, Char> =
        LATIN_TO_CYRILLIC.entries.associate { (latin, cyrillic) -> cyrillic to latin }

    fun normalize(input: String): String {
        val cleaned = buildString(input.length) {
            for (ch in input) if (!ch.isWhitespace()) append(ch)
        }
        if (cleaned.isEmpty()) throw SecureTokenCrypto.CryptoException(INVALID_TOKEN)

        val out = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            val mapped = CYRILLIC_TO_LATIN[ch] ?: ch
            val ok = mapped in 'A'..'Z' || mapped in 'a'..'z' || mapped in '0'..'9' ||
                mapped == '-' || mapped == '_'
            if (!ok) throw SecureTokenCrypto.CryptoException(INVALID_TOKEN)
            out.append(mapped)
        }
        return out.toString()
    }

    fun obfuscate(
        canonical: String,
        random: kotlin.random.Random = kotlin.random.Random.Default
    ): String {
        val chars = canonical.toCharArray()
        val positions = chars.indices.filter { chars[it] in LATIN_TO_CYRILLIC }
        if (positions.isEmpty()) return canonical

        val minCount = when {
            chars.size < 50 -> 4
            chars.size <= 200 -> 6
            else -> 12
        }.coerceAtMost(positions.size)
        val target = kotlin.math.round(
            positions.size * (0.1 + random.nextDouble() * 0.1)
        ).toInt()
        val count = maxOf(minCount, target).coerceAtMost(positions.size)
        val picked = positions.shuffled(random).take(count)
        for (index in picked) {
            chars[index] = LATIN_TO_CYRILLIC.getValue(chars[index])
        }
        return String(chars)
    }

    private const val INVALID_TOKEN =
        "복호화에 실패했어요. 비밀번호가 틀렸거나 토큰이 손상되었거나 지원하지 않는 형식이에요."
}

/** 패딩 없는 base64url (RFC 4648 §5). */
internal object Base64Url {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val DECODE = IntArray(128) { -1 }.also { table ->
        for (i in ALPHABET.indices) table[ALPHABET[i].code] = i
    }

    fun encode(bytes: ByteArray): String {
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i + 3 <= bytes.size) {
            val n = ((bytes[i].toInt() and 0xFF) shl 16) or
                ((bytes[i + 1].toInt() and 0xFF) shl 8) or
                (bytes[i + 2].toInt() and 0xFF)
            sb.append(ALPHABET[(n ushr 18) and 0x3F])
            sb.append(ALPHABET[(n ushr 12) and 0x3F])
            sb.append(ALPHABET[(n ushr 6) and 0x3F])
            sb.append(ALPHABET[n and 0x3F])
            i += 3
        }
        when (bytes.size - i) {
            1 -> {
                val n = (bytes[i].toInt() and 0xFF) shl 16
                sb.append(ALPHABET[(n ushr 18) and 0x3F])
                sb.append(ALPHABET[(n ushr 12) and 0x3F])
            }
            2 -> {
                val n = ((bytes[i].toInt() and 0xFF) shl 16) or
                    ((bytes[i + 1].toInt() and 0xFF) shl 8)
                sb.append(ALPHABET[(n ushr 18) and 0x3F])
                sb.append(ALPHABET[(n ushr 12) and 0x3F])
                sb.append(ALPHABET[(n ushr 6) and 0x3F])
            }
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray? {
        if (input.isEmpty()) return null
        val rem = input.length % 4
        if (rem == 1) return null
        for (ch in input) {
            if (ch.code >= 128 || DECODE[ch.code] < 0) return null
        }
        val out = ByteArray(input.length / 4 * 3 + when (rem) {
            2 -> 1
            3 -> 2
            else -> 0
        })
        var oi = 0
        var i = 0
        while (i + 4 <= input.length) {
            val n = (DECODE[input[i].code] shl 18) or
                (DECODE[input[i + 1].code] shl 12) or
                (DECODE[input[i + 2].code] shl 6) or
                DECODE[input[i + 3].code]
            out[oi++] = (n ushr 16).toByte()
            out[oi++] = (n ushr 8).toByte()
            out[oi++] = n.toByte()
            i += 4
        }
        if (rem == 2) {
            val n = (DECODE[input[i].code] shl 18) or (DECODE[input[i + 1].code] shl 12)
            out[oi] = (n ushr 16).toByte()
        } else if (rem == 3) {
            val n = (DECODE[input[i].code] shl 18) or
                (DECODE[input[i + 1].code] shl 12) or
                (DECODE[input[i + 2].code] shl 6)
            out[oi++] = (n ushr 16).toByte()
            out[oi] = (n ushr 8).toByte()
        }
        return out
    }
}
