package com.example.base64decode

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * P2 위젯: 마지막 해독 결과를 홈 화면에 표시, 탭하면 앱 실행.
 * - RemoteViews + 프레임워크 뷰만 사용 (Glance 의존성 없음)
 * - 갱신은 앱 실행 시 + 위젯 업데이트 시점에 last 항목 표시
 */
class Base64Widget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        // 전체 히스토리 조회는 DB I/O → goAsync + 백그라운드 스레드 (메인스레드 ANR 방지)
        val pending = goAsync()
        Thread {
            try {
                val last = HistoryStore.getHistory(ctx).firstOrNull()
                for (id in ids) {
                    val views = RemoteViews(ctx.packageName, R.layout.widget_base64)
                    views.setTextViewText(
                        R.id.widget_result,
                        last?.decoded?.replace("\n", " ")?.take(80) ?: "기록 없음 — 앱에서 해독 시작"
                    )
                    views.setTextViewText(
                        R.id.widget_sub,
                        if (last != null) "BASE64 Tools · 탭하여 열기" else "BASE64 Tools"
                    )
                    val intent = Intent(ctx, MainActivity::class.java)
                    val pi = PendingIntent.getActivity(
                        ctx, 0, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pi)
                    mgr.updateAppWidget(id, views)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        /** 히스토리 변경 시 위젯 갱신 요청 (실패해도 무시). */
        fun refresh(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, Base64Widget::class.java))
                if (ids.isNotEmpty()) {
                    ctx.sendBroadcast(
                        Intent(ctx, Base64Widget::class.java).apply {
                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                        }
                    )
                }
            } catch (_: Exception) { }
        }
    }
}
