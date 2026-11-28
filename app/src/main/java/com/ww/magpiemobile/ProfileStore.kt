package com.ww.magpiemobile

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 连接配置存储。懒初始化：只有真正用到时才碰 EncryptedSharedPreferences；
 * 初始化全程 try/catch，加密存储出问题时退回普通存储，绝不让启动崩溃。
 */
class ProfileStore private constructor(ctx: Context) {

    companion object {
        @Volatile
        private var inst: ProfileStore? = null

        fun getInstance(c: Context): ProfileStore {
            return inst ?: synchronized(this) {
                inst ?: ProfileStore(c.applicationContext).also { inst = it }
            }
        }

        fun newId(): String = UUID.randomUUID().toString()
    }

    var secureFailed = false
        private set

    private val prefs: SharedPreferences

    init {
        var p: SharedPreferences? = null
        try {
            val mk = MasterKey.Builder(ctx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            p = EncryptedSharedPreferences.create(
                ctx,
                "magpie_mobile_secure",
                mk,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            secureFailed = true
        }
        if (p == null) {
            secureFailed = true
            p = ctx.getSharedPreferences("magpie_mobile_fallback", Context.MODE_PRIVATE)
        }
        prefs = p
        try {
            val existing = getProfiles()
            if (existing.isEmpty()) {
                persist(
                    listOf(
                        Profile(newId(), "局域网", "http://192.168.124.251:3430", ""),
                        Profile(newId(), "NetBird", "http://10.99.59.196:3430", ""),
                        Profile(newId(), "公网", "https://magpie.66012943.xyz:54443", "")
                    )
                )
            } else if (existing.none { it.baseUrl.contains("66012943") }) {
                // v1 升级用户补上 v2 新增的公网预置
                persist(existing + Profile(newId(), "公网", "https://magpie.66012943.xyz:54443", ""))
            }
        } catch (e: Exception) {
            // 播种失败不致命，用户可在连接页手动添加
        }
    }

    fun getProfiles(): List<Profile> {
        val raw = try {
            prefs.getString("profiles", null)
        } catch (e: Exception) {
            null
        } ?: return emptyList()
        val out = mutableListOf<Profile>()
        try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                out.add(
                    Profile(
                        o.optString("id").ifEmpty { newId() },
                        o.optString("name").ifEmpty { "未命名" },
                        o.optString("baseUrl"),
                        o.optString("key")
                    )
                )
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun save(p: Profile) {
        val l = getProfiles().toMutableList()
        val i = l.indexOfFirst { it.id == p.id }
        if (i >= 0) l[i] = p else l.add(p)
        persist(l)
        setSelected(p.id)
    }

    fun delete(id: String) {
        val l = getProfiles().filter { it.id != id }
        persist(l)
        if (getSelectedId() == id) {
            if (l.isNotEmpty()) setSelected(l[0].id) else prefs.edit().remove("selected").apply()
        }
    }

    fun getSelectedId(): String? = try {
        prefs.getString("selected", null)
    } catch (e: Exception) {
        null
    }

    fun setSelected(id: String) {
        try {
            prefs.edit().putString("selected", id).apply()
        } catch (e: Exception) {
        }
    }

    fun getSelected(): Profile? {
        val l = getProfiles()
        if (l.isEmpty()) return null
        return l.firstOrNull { it.id == getSelectedId() } ?: l.first()
    }

    fun getChatModel(): String = try {
        prefs.getString("chat_model", "") ?: ""
    } catch (e: Exception) {
        ""
    }

    fun setChatModel(m: String) {
        try {
            prefs.edit().putString("chat_model", m).apply()
        } catch (e: Exception) {
        }
    }

    private fun persist(l: List<Profile>) {
        val a = JSONArray()
        for (p in l) {
            a.put(JSONObject().put("id", p.id).put("name", p.name).put("baseUrl", p.baseUrl).put("key", p.key))
        }
        prefs.edit().putString("profiles", a.toString()).apply()
    }
}
