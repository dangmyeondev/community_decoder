package com.example.base64decode

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 히스토리 SQLite (b64_history.db, v2).
 * - SharedPreferences 통JSON → 행 단위 저장으로 이관 (개수 무제한 + 정렬 인덱스)
 * - v2: 원본 중복 검사용 original 인덱스 추가
 * - 의존성 0 (프레임워크 SQLite만 사용, Room/KSP 불필요)
 */
class HistoryDbHelper private constructor(ctx: Context) :
    SQLiteOpenHelper(ctx.applicationContext, "b64_history.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE entries (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "time INTEGER NOT NULL," +
                "original TEXT NOT NULL," +
                "decoded TEXT NOT NULL," +
                "rounds INTEGER NOT NULL DEFAULT 1," +
                "pinned INTEGER NOT NULL DEFAULT 0)"
        )
        createIndexes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createIndexes(db)
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_sort ON entries (pinned DESC, time DESC)")
        // addHistory의 원본 중복 검사 (original = ?) 전용
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_original ON entries (original)")
    }

    companion object {
        @Volatile
        private var inst: HistoryDbHelper? = null

        fun get(ctx: Context): HistoryDbHelper =
            inst ?: synchronized(this) {
                inst ?: HistoryDbHelper(ctx).also { inst = it }
            }
    }
}
