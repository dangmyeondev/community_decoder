package com.example.base64decode

import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** 저장된 키 하나로 복호화에 성공한 결과. */
data class KeyAttemptSuccess(
    val key: SavedKey,
    val result: SecureTokenCrypto.DecryptResult
)

/**
 * 저장된 키들을 차례로 대입해 토큰 복호화를 시도한다.
 * - Argon2id는 의도적으로 느리므로 호출부에서 Dispatchers.Default로 실행할 것.
 * - 각 시도 전에 취소 여부를 확인하므로 입력이 바뀌면 가능한 빨리 멈춘다.
 * - 메모리 부족 오류는 다른 키로 재시도해도 의미가 없으므로 즉시 던진다.
 */
object KeyBruteforce {
    suspend fun tryKeys(
        token: String,
        keys: List<SavedKey>,
        preferredKeyId: String? = null,
        onProgress: (done: Int, total: Int, label: String) -> Unit = { _, _, _ -> }
    ): KeyAttemptSuccess? {
        val unique = keys.distinctBy { it.secret }
        if (unique.isEmpty()) return null
        val ordered = preferredKeyId?.let { id ->
            val preferred = unique.firstOrNull { it.id == id }
            if (preferred == null) unique else listOf(preferred) + unique.filterNot { it.id == id }
        } ?: unique

        ordered.forEachIndexed { index, key ->
            coroutineContext.ensureActive()
            onProgress(index + 1, ordered.size, key.label)
            try {
                val result = SecureTokenCrypto.decrypt(token, key.secret)
                return KeyAttemptSuccess(key, result)
            } catch (e: SecureTokenCrypto.CryptoException) {
                if (e.isMemoryError) throw e
                // 틀린 키는 다음 키로 넘어간다.
            }
        }
        return null
    }
}
