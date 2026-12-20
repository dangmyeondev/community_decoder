package com.example.base64decode

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 저장된 암호화 키(비밀번호) 한 건. [secret]은 절대 화면에 그대로 표시하지 않는다. */
data class SavedKey(
    val id: String,
    val label: String,
    val secret: String,
    val createdAt: Long
)

/**
 * 저장된 키 목록의 현재 상태.
 * [available]이 false면 이 기기에서 Android Keystore를 사용할 수 없다는 뜻이다.
 */
data class SavedKeysSnapshot(
    val keys: List<SavedKey> = emptyList(),
    val available: Boolean = true,
    val error: String? = null
)

/**
 * 저장된 암호화 키 보관소.
 *
 * - 키 목록 자체는 AES-GCM으로 암호화해 SharedPreferences에 저장한다.
 * - AES 키는 Android Keystore 안에서만 생성·사용되며 앱 밖으로 나오지 않는다.
 * - Keystore 키는 백업되지 않으므로, 백업 파일을 다른 기기에서 복원해도 키 목록은 풀리지 않는다.
 * - 저장된 키 목록은 앱의 히스토리/설정 JSON 내보내기에도 포함하지 않는다.
 */
object SavedKeyStore {
    const val PREFS = "b64_saved_keys"

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "b64_saved_keys_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREF_BLOB = "blob"
    private const val PREF_IV = "iv"

    fun load(ctx: Context): SavedKeysSnapshot {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val blob = prefs.getString(PREF_BLOB, null) ?: return SavedKeysSnapshot()
        val iv = prefs.getString(PREF_IV, null) ?: return corrupt()
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(iv, Base64.NO_WRAP))
            )
            val json = String(
                cipher.doFinal(Base64.decode(blob, Base64.NO_WRAP)),
                Charsets.UTF_8
            )
            SavedKeysSnapshot(keys = decodeJson(json))
        } catch (t: Throwable) {
            SavedKeysSnapshot(
                available = false,
                error = "저장된 키를 읽지 못했어요. 기기 보안 저장소가 초기화되었을 수 있어요."
            )
        }
    }

    fun add(ctx: Context, label: String, secret: String): SavedKeysSnapshot {
        if (secret.isEmpty()) return load(ctx).copy(error = "비밀번호가 비어 있어요.")
        val current = load(ctx)
        if (current.error != null) return current
        val trimmed = label.trim()
        val key = SavedKey(
            id = UUID.randomUUID().toString(),
            label = trimmed.ifEmpty { "키 ${current.keys.size + 1}" },
            secret = secret,
            createdAt = System.currentTimeMillis()
        )
        val saved = persist(ctx, current.keys + key)
        return if (saved.error == null) saved else saved.copy(keys = current.keys)
    }

    fun delete(ctx: Context, id: String): SavedKeysSnapshot {
        val current = load(ctx)
        if (current.error != null) return current
        val saved = persist(ctx, current.keys.filterNot { it.id == id })
        return if (saved.error == null) saved else saved.copy(keys = current.keys)
    }

    /** 읽을 수 없게 된 키 데이터를 지우고 Keystore 별칭도 제거해 다음 저장이 새 키로 시작되게 한다. */
    fun reset(ctx: Context): SavedKeysSnapshot {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
        return SavedKeysSnapshot()
    }

    private fun persist(ctx: Context, keys: List<SavedKey>): SavedKeysSnapshot {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val bytes = cipher.doFinal(encodeJson(keys).toByteArray(Charsets.UTF_8))
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(PREF_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString(PREF_BLOB, Base64.encodeToString(bytes, Base64.NO_WRAP))
                .apply()
            SavedKeysSnapshot(keys = keys)
        } catch (t: Throwable) {
            SavedKeysSnapshot(
                keys = keys,
                available = false,
                error = "키를 안전하게 저장하지 못했어요."
            )
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private fun encodeJson(keys: List<SavedKey>): String {
        val array = JSONArray()
        keys.forEach { key ->
            array.put(
                JSONObject()
                    .put("id", key.id)
                    .put("label", key.label)
                    .put("secret", key.secret)
                    .put("createdAt", key.createdAt)
            )
        }
        return JSONObject().put("version", 1).put("keys", array).toString()
    }

    private fun decodeJson(json: String): List<SavedKey> {
        val array = JSONObject(json).optJSONArray("keys") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val secret = item.optString("secret")
                if (secret.isEmpty()) continue
                add(
                    SavedKey(
                        id = item.optString("id").ifEmpty { UUID.randomUUID().toString() },
                        label = item.optString("label").ifEmpty { "키 ${size + 1}" },
                        secret = secret,
                        createdAt = item.optLong("createdAt")
                    )
                )
            }
        }
    }

    private fun corrupt(): SavedKeysSnapshot = SavedKeysSnapshot(
        available = false,
        error = "저장된 키 데이터가 손상되었어요."
    )
}
