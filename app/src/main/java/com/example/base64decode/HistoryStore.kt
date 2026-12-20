package com.example.base64decode

import android.content.ContentValues
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 히스토리/설정 저장소 v3 (SQLite 기반).
 * - 공개 API는 v2와 동일 → 호출부(MainActivity/DecodeActivity/위젯) 변경 없음
 * - entries 테이블 행 단위 저장, 개수 제한 없음, 핀+시간역순 정렬 인덱스
 * - 최초 1회 구버전 통JSON(SharedPreferences)에서 자동 마이그레이션 후 키 삭제
 * - export/import JSON 포맷은 v2와 동일 (기존 백업 파일 호환)
 */
data class HistoryEntry(
    val id: Long = 0L,
    val time: Long,
    val original: String,
    val decoded: String,
    val rounds: Int,
    val pinned: Boolean = false
)

object HistoryStore {
    private const val PREFS = "b64_prefs"
    private const val KEY_ENABLED = "history_enabled"
    private const val KEY_LEGACY = "history_json"
    private const val KEY_MIGRATED = "history_sqlite_migrated"
    // 연쇄 디코딩 최대 횟수 (x3)
    const val MAX_ROUNDS = 3

    fun isHistoryEnabled(ctx: Context): Boolean {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }

    fun setHistoryEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** 구버전 통JSON → SQLite 1회 이관. */
    private fun migrateIfNeeded(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        try {
            val raw = prefs.getString(KEY_LEGACY, "[]").orEmpty()
            val arr = JSONArray(raw)
            if (arr.length() > 0) {
                val db = HistoryDbHelper.get(ctx).writableDatabase
                db.beginTransaction()
                try {
                    for (i in 0 until arr.length()) {
                        val o: JSONObject = arr.optJSONObject(i) ?: continue
                        val original = o.optString("o", "")
                        val decoded = o.optString("d", "")
                        if (original.isEmpty() && decoded.isEmpty()) continue
                        val cv = ContentValues().apply {
                            put("time", o.optLong("t", System.currentTimeMillis()))
                            put("original", original)
                            put("decoded", decoded)
                            put("rounds", o.optInt("r", 1).coerceIn(1, MAX_ROUNDS))
                            put("pinned", if (o.optBoolean("p", false)) 1 else 0)
                        }
                        db.insert("entries", null, cv)
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            prefs.edit().remove(KEY_LEGACY).putBoolean(KEY_MIGRATED, true).apply()
        } catch (_: Exception) {
            // 마이그레이션 실패해도 크래시 금지 (다음 기회에 재시도)
        }
    }

    fun getHistory(ctx: Context): List<HistoryEntry> {
        migrateIfNeeded(ctx)
        val out = mutableListOf<HistoryEntry>()
        try {
            HistoryDbHelper.get(ctx).readableDatabase.query(
                "entries", arrayOf("id", "time", "original", "decoded", "rounds", "pinned"),
                null, null, null, null, "pinned DESC, time DESC"
            ).use { c ->
                val iId = c.getColumnIndexOrThrow("id")
                val iT = c.getColumnIndexOrThrow("time")
                val iO = c.getColumnIndexOrThrow("original")
                val iD = c.getColumnIndexOrThrow("decoded")
                val iR = c.getColumnIndexOrThrow("rounds")
                val iP = c.getColumnIndexOrThrow("pinned")
                while (c.moveToNext()) {
                    out.add(
                        HistoryEntry(
                            id = c.getLong(iId),
                            time = c.getLong(iT),
                            original = c.getString(iO).orEmpty(),
                            decoded = c.getString(iD).orEmpty(),
                            rounds = c.getInt(iR).coerceIn(1, MAX_ROUNDS),
                            pinned = c.getInt(iP) == 1
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // 조회 실패하면 빈 목록으로 (크래시 금지)
        }
        return out
    }

    /** 성공한 디코딩 1건을 저장. 같은 원본이 이미 있으면 중복 저장하지 않음. */
    fun addHistory(ctx: Context, original: String, decoded: String, rounds: Int) {
        if (!isHistoryEnabled(ctx)) return
        try {
            migrateIfNeeded(ctx)
            val db = HistoryDbHelper.get(ctx).writableDatabase
            // 원본 unique: 이미 있으면 스킵
            db.query(
                "entries", arrayOf("id"), "original = ?", arrayOf(original),
                null, null, null
            ).use { c ->
                if (c.count > 0) return
            }
            val cv = ContentValues().apply {
                put("time", System.currentTimeMillis())
                put("original", original)
                put("decoded", decoded)
                put("rounds", rounds.coerceIn(1, MAX_ROUNDS))
                put("pinned", 0)
            }
            HistoryDbHelper.get(ctx).writableDatabase.insert("entries", null, cv)
            Base64Widget.refresh(ctx)
        } catch (_: Exception) {
            // 저장 실패해도 무시 (팝업 UX 우선)
        }
    }

    fun setPinned(ctx: Context, id: Long, pinned: Boolean) {
        try {
            migrateIfNeeded(ctx)
            val cv = ContentValues().apply { put("pinned", if (pinned) 1 else 0) }
            HistoryDbHelper.get(ctx).writableDatabase
                .update("entries", cv, "id = ?", arrayOf(id.toString()))
            Base64Widget.refresh(ctx)
        } catch (_: Exception) {
        }
    }

    /** 단일 삭제 → 삭제된 항목 반환 (Undo용). 식별은 id 컬럼으로만 한다. */
    fun deleteEntry(ctx: Context, id: Long): HistoryEntry? {
        try {
            migrateIfNeeded(ctx)
            var target: HistoryEntry? = null
            HistoryDbHelper.get(ctx).readableDatabase.query(
                "entries", arrayOf("id", "time", "original", "decoded", "rounds", "pinned"),
                "id = ?", arrayOf(id.toString()),
                null, null, null
            ).use { c ->
                if (c.moveToFirst()) {
                    target = HistoryEntry(
                        id = c.getLong(0), time = c.getLong(1), original = c.getString(2).orEmpty(),
                        decoded = c.getString(3).orEmpty(),
                        rounds = c.getInt(4).coerceIn(1, MAX_ROUNDS),
                        pinned = c.getInt(5) == 1
                    )
                }
            }
            if (target != null) {
                HistoryDbHelper.get(ctx).writableDatabase
                    .delete("entries", "id = ?", arrayOf(id.toString()))
                Base64Widget.refresh(ctx)
            }
            return target
        } catch (_: Exception) {
            return null
        }
    }

    /** Undo: 삭제된 항목을 복원 (원래 시간값 유지, id는 새로 발급). */
    fun restoreEntry(ctx: Context, entry: HistoryEntry) {
        try {
            val cv = ContentValues().apply {
                put("time", entry.time)
                put("original", entry.original)
                put("decoded", entry.decoded)
                put("rounds", entry.rounds.coerceIn(1, MAX_ROUNDS))
                put("pinned", if (entry.pinned) 1 else 0)
            }
            HistoryDbHelper.get(ctx).writableDatabase.insert("entries", null, cv)
            Base64Widget.refresh(ctx)
        } catch (_: Exception) {
        }
    }

    fun clearHistory(ctx: Context, keepPinned: Boolean = false) {
        try {
            migrateIfNeeded(ctx)
            val db = HistoryDbHelper.get(ctx).writableDatabase
            if (keepPinned) db.delete("entries", "pinned = 0", null)
            else db.delete("entries", null, null)
            Base64Widget.refresh(ctx)
        } catch (_: Exception) {
        }
    }

    /** 백업용 JSON 문자열 (v2 포맷과 동일). */
    fun exportJson(ctx: Context): String {
        val arr = JSONArray()
        for (e in getHistory(ctx)) {
            val o = JSONObject()
            o.put("t", e.time); o.put("o", e.original); o.put("d", e.decoded)
            o.put("r", e.rounds); o.put("p", e.pinned)
            arr.put(o)
        }
        return arr.toString()
    }

    /** 복원: 유효 항목만 합침 (중복 제외). 반환=가져온 개수. */
    fun importJson(ctx: Context, json: String): Int {
        try {
            migrateIfNeeded(ctx)
            val arr = JSONArray(json)
            val existing = getHistory(ctx)
                .map { it.time.toString() + "#" + it.original.hashCode() }
                .toSet()
            val db = HistoryDbHelper.get(ctx).writableDatabase
            var count = 0
            db.beginTransaction()
            try {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val original = o.optString("o", "")
                    val decoded = o.optString("d", "")
                    if (original.isEmpty() && decoded.isEmpty()) continue
                    val time = o.optLong("t", System.currentTimeMillis())
                    if (existing.contains(time.toString() + "#" + original.hashCode())) continue
                    val cv = ContentValues().apply {
                        put("time", time)
                        put("original", original)
                        put("decoded", decoded)
                        put("rounds", o.optInt("r", 1).coerceIn(1, MAX_ROUNDS))
                        put("pinned", if (o.optBoolean("p", false)) 1 else 0)
                    }
                    db.insert("entries", null, cv)
                    count++
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            if (count > 0) Base64Widget.refresh(ctx)
            return count
        } catch (_: Exception) { return 0 }
    }
}
