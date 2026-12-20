package com.example.base64decode

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * URL 패턴 자동 복사 규칙 저장소 (팝업 전용).
 * - SharedPreferences + org.json (HistoryStore와 같은 방식, 의존성 0)
 * - 규칙: pattern(포함 매칭, 대소문자 무시) → value(자동 복사될 프리셋 값)
 * - 예: naver.com → 내 아이디
 * - 주의: 값은 평문 저장 → ID 같은 저민감 값만 권장 (비밀번호·토큰 금지)
 */
data class AutoCopyRule(
    val id: Long,
    val pattern: String,
    val value: String,
    val enabled: Boolean = true
)

object AutoCopyStore {
    private const val PREFS = "b64_autocopy"
    private const val KEY_MASTER = "autocopy_master"
    private const val KEY_RULES = "autocopy_rules_json"

    fun isMasterEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_MASTER, false)

    fun setMasterEnabled(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_MASTER, v).apply()
    }

    fun getRules(ctx: Context): List<AutoCopyRule> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_RULES, "[]").orEmpty()
        val out = mutableListOf<AutoCopyRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o: JSONObject = arr.optJSONObject(i) ?: continue
                val pattern = o.optString("pattern", "")
                val value = o.optString("value", "")
                if (pattern.isEmpty() || value.isEmpty()) continue
                out.add(
                    AutoCopyRule(
                        id = o.optLong("id", 0L),
                        pattern = pattern,
                        value = value,
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        } catch (_: Exception) {
            // 파싱 실패하면 빈 목록 (크래시 금지)
        }
        return out.sortedBy { it.id }
    }

    private fun saveAll(ctx: Context, list: List<AutoCopyRule>) {
        try {
            val arr = JSONArray()
            for (r in list.sortedBy { it.id }) {
                val o = JSONObject()
                o.put("id", r.id)
                o.put("pattern", r.pattern)
                o.put("value", r.value)
                o.put("enabled", r.enabled)
                arr.put(o)
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_RULES, arr.toString()).apply()
        } catch (_: Exception) {
            // 저장 실패해도 무시
        }
    }

    /** 규칙 추가. 유효하지 않으면 null (빈값·중복 패턴). 개수 제한 없음. */
    fun addRule(ctx: Context, pattern: String, value: String): AutoCopyRule? {
        val p = pattern.trim()
        val v = value.trim()
        if (p.isEmpty() || v.isEmpty()) return null
        val cur = getRules(ctx)
        if (cur.any { it.pattern.equals(p, ignoreCase = true) }) return null
        val rule = AutoCopyRule(
            // currentTimeMillis 단독은 동시 등록 시 id 충돌 → 기존 최대 id와 비교해 증가
            id = maxOf(System.currentTimeMillis(), (cur.maxOfOrNull { it.id } ?: 0L) + 1L),
            pattern = p,
            value = v,
            enabled = true
        )
        saveAll(ctx, cur + rule)
        return rule
    }

    /** 규칙 수정. 유효하지 않으면 false. */
    fun updateRule(ctx: Context, rule: AutoCopyRule): Boolean {
        val p = rule.pattern.trim()
        val v = rule.value.trim()
        if (p.isEmpty() || v.isEmpty()) return false
        val cur = getRules(ctx)
        if (cur.none { it.id == rule.id }) return false
        if (cur.any { it.id != rule.id && it.pattern.equals(p, ignoreCase = true) }) return false
        saveAll(ctx, cur.map { if (it.id == rule.id) rule.copy(pattern = p, value = v) else it })
        return true
    }

    fun deleteRule(ctx: Context, id: Long): Boolean {
        val cur = getRules(ctx)
        if (cur.none { it.id == id }) return false
        saveAll(ctx, cur.filter { it.id != id })
        return true
    }

    fun setRuleEnabled(ctx: Context, id: Long, enabled: Boolean) {
        saveAll(ctx, getRules(ctx).map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    /**
     * 디코딩 결과에 처음 일치하는 활성화 규칙 반환.
     * - 마스터 OFF·빈 텍스트면 null
     */
    fun match(ctx: Context, decoded: String): AutoCopyRule? {
        if (!isMasterEnabled(ctx)) return null
        if (decoded.isBlank()) return null
        val lower = decoded.lowercase()
        return getRules(ctx).firstOrNull { r ->
            r.enabled && r.pattern.isNotBlank() && lower.contains(r.pattern.lowercase())
        }
    }

    /** 백업용 규칙 JSON 배열 문자열. */
    fun exportRulesJson(ctx: Context): String {
        val arr = JSONArray()
        for (r in getRules(ctx)) {
            val o = JSONObject()
            o.put("id", r.id); o.put("pattern", r.pattern)
            o.put("value", r.value); o.put("enabled", r.enabled)
            arr.put(o)
        }
        return arr.toString()
    }

    /** 복원: 유효 규칙만 합침. 반환=가져온 개수. */
    fun importRulesJson(ctx: Context, json: String): Int {
        try {
            val arr = JSONArray(json)
            val incoming = mutableListOf<AutoCopyRule>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pattern = o.optString("pattern", "").trim()
                val value = o.optString("value", "").trim()
                if (pattern.isEmpty() || value.isEmpty()) continue
                incoming.add(
                    AutoCopyRule(
                        id = o.optLong("id", System.currentTimeMillis() + i),
                        pattern = pattern, value = value,
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
            if (incoming.isEmpty()) return 0
            val existing = getRules(ctx)
            val merged = (existing + incoming)
                .distinctBy { it.pattern.lowercase() }
            saveAll(ctx, merged)
            // 중복으로 걸러진 규칙을 제외한 실제 반영 개수만 반환
            return merged.size - existing.size
        } catch (_: Exception) { return 0 }
    }
}
