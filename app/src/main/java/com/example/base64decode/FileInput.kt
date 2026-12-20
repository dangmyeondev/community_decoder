package com.example.base64decode

import android.content.Context
import android.net.Uri

/**
 * SAF 텍스트 파일 읽기 (최대 100KB).
 * - 전체 파일을 메모리에 올리지 않고 상한만큼만 읽는다 ( 큰 파일 OOM 방지 )
 * - 경계에서 UTF-8 문자가 잘리지 않도록 연속 바이트/미완성 리드 바이트를 정리한다
 */
object FileInput {
    const val LIMIT_BYTES = 100 * 1024

    /** 성공 시 텍스트, 실패 시 null. */
    fun readText(ctx: Context, uri: Uri): String? = try {
        val input = ctx.contentResolver.openInputStream(uri) ?: return null
        input.use { stream ->
            val buf = ByteArray(LIMIT_BYTES + 1)
            var read = 0
            while (read < buf.size) {
                val n = stream.read(buf, read, buf.size - read)
                if (n < 0) break
                read += n
            }
            decodeBounded(buf, read)
        }
    } catch (_: Exception) {
        null
    }

    private fun decodeBounded(buf: ByteArray, read: Int): String {
        val len = minOf(read, LIMIT_BYTES)
        if (read <= LIMIT_BYTES) return String(buf, 0, len, Charsets.UTF_8)
        // 잘림 발생: 끝의 연속 바이트(10xxxxxx)와 미완성 멀티바이트 리드 바이트 제거
        var end = len
        while (end > 0 && (buf[end - 1].toInt() and 0xC0) == 0x80) end--
        if (end > 0 && (buf[end - 1].toInt() and 0xFF) in 0xC0..0xF7) end--
        return String(buf, 0, end, Charsets.UTF_8)
    }
}
