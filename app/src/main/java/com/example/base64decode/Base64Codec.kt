package com.example.base64decode

import android.util.Base64 as AndroidBase64

/**
 * 순수 Base64 판별+디코딩 로직 (UI 프레임워크 무관 → Views/Compose 공용).
 * - 공백 제거 → 길이 보정(패딩 추가, %4==1만 거부) → 정규식 → URL-safe/일반 양쪽 시도
 *   → UTF-8 → 재인코딩 검증 → 출력가능 85%
 * - 연쇄 디코딩: 결과가 또 Base64면 최대 3번까지 반복 (이중/삼중 인코딩 대응)
 * - 실제 인코딩/디코딩은 [Codec]에 위임 → 단위 테스트는 JDK 구현으로 교체 가능
 */
object Base64Codec {
    private val PATTERN = Regex("^[A-Za-z0-9+/_-]+={0,2}$")

    data class ChainResult(val steps: List<String>, val finalText: String, val rounds: Int)

    /** 플랫폼 코덱 추상화. 구현체는 throw 하며 호출부가 처리한다. */
    internal interface Codec {
        fun decode(clean: String, urlSafe: Boolean): ByteArray
        fun encode(bytes: ByteArray, urlSafe: Boolean): String
    }

    /** android.util.Base64 구현 (프로덕션 기본값). */
    internal object AndroidCodec : Codec {
        override fun decode(clean: String, urlSafe: Boolean): ByteArray =
            AndroidBase64.decode(clean, if (urlSafe) AndroidBase64.URL_SAFE else AndroidBase64.DEFAULT)

        override fun encode(bytes: ByteArray, urlSafe: Boolean): String =
            AndroidBase64.encodeToString(
                bytes,
                (if (urlSafe) AndroidBase64.URL_SAFE else AndroidBase64.DEFAULT) or AndroidBase64.NO_WRAP
            )
    }

    /** 테스트에서 교체 가능한 인스턴스 (기본: AndroidCodec). */
    internal var codec: Codec = AndroidCodec

    /** 텍스트 → Base64 인코딩 (URL-safe 옵션). 빈 입력은 null. */
    fun encode(input: String, urlSafe: Boolean = false): String? {
        if (input.isEmpty()) return null
        return try {
            codec.encode(input.toByteArray(Charsets.UTF_8), urlSafe)
        } catch (_: Exception) { null }
    }

    fun decodeChain(input: String, maxRounds: Int = HistoryStore.MAX_ROUNDS): ChainResult? {
        val steps = mutableListOf<String>()
        var cur = input
        while (steps.size < maxRounds) {
            val d = decodeOnce(cur) ?: break
            steps.add(d)
            cur = d
        }
        if (steps.isEmpty()) return null
        return ChainResult(steps.toList(), steps.last(), steps.size)
    }

    fun decodeOnce(input: String): String? {
        try {
            var clean = input.replace("\\s".toRegex(), "")
            if (clean.isEmpty()) return null
            // 패딩 보정: JWT·URL 세그먼트처럼 무패딩 입력 허용. %4==1만 복원 불가.
            val rem = clean.length % 4
            if (rem == 1) return null
            if (rem != 0) clean += "=".repeat(4 - rem)
            if (!PATTERN.matches(clean)) return null

            // alphabet 혼용/오탐 대비: 감지한 쪽을 먼저, 실패하면 반대 flag로 재시도
            val preferUrl = clean.contains('-') || clean.contains('_')
            val order = if (preferUrl) listOf(true, false) else listOf(false, true)
            for (urlSafe in order) {
                val bytes = try { codec.decode(clean, urlSafe) } catch (_: Exception) { continue }
                if (bytes.isEmpty()) continue
                val text = try { String(bytes, Charsets.UTF_8) } catch (_: Exception) { continue }
                if (text.isEmpty()) continue
                val re = try {
                    codec.encode(text.toByteArray(Charsets.UTF_8), urlSafe)
                } catch (_: Exception) { continue }
                if (clean.trimEnd('=') != re.trimEnd('=')) continue
                if (!isPlausible(text)) continue
                return text
            }
            return null
        } catch (_: Exception) { return null }
    }

    /** 출력가능 문자 비율 85% 이상인지 (제어문자 잔존 방지). */
    private fun isPlausible(text: String): Boolean {
        var ok = 0
        for (ch in text) {
            val c = ch.code
            if ((c in 32..126) || ch == '\n' || ch == '\r' || ch == '\t' || c >= 127) ok++
        }
        return ok.toDouble() / text.length.toDouble() >= 0.85
    }
}
