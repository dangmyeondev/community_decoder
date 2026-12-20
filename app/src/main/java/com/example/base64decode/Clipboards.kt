package com.example.base64decode

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast

/**
 * 클립보드 복사 유틸.
 * - API 33+ 에는 EXTRA_IS_SENSITIVE 를 붙여 클립보드 히스토리/동기화 노출을 줄인다.
 *   (이 앱은 토큰류일 수 있는 디코딩 결과를 다루므로 기본 sensitive)
 * - setPrimaryClip 는 호출자 스레드에서 동작하지만 UI 안에서만 부른다.
 */
fun copyTextToClipboard(
    ctx: Context,
    text: String,
    label: String = "base64",
    sensitive: Boolean = true
) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, text)
    if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
}

/** 한 줄 http(s) URL 판별 (공백·개행 없음 + http(s) 시작). */
fun isHttpUrl(text: String): Boolean {
    val t = text.trim()
    return (t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) &&
        !t.contains(' ') && !t.contains('\n') && !t.contains('\r')
}

/** 외부 브라우저로 URL 열기 (실패 시 안전하게 토스트). */
fun openUrlSafely(ctx: Context, url: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        Toast.makeText(ctx, "브라우저 열기 실패", Toast.LENGTH_SHORT).show()
    }
}
