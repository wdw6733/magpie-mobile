package com.ww.magpiemobile

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.Executors

interface Reloadable {
    fun reload()
}

object Bg {
    private val ex = Executors.newCachedThreadPool()
    private val h = Handler(Looper.getMainLooper())
    fun <T> run(task: () -> T, ok: (T) -> Unit, err: (Exception) -> Unit = {}) {
        ex.execute {
            try {
                val r = task()
                h.post { ok(r) }
            } catch (e: Exception) {
                h.post { err(e) }
            }
        }
    }

    fun post(t: () -> Unit) {
        h.post { t() }
    }
}

fun Throwable.traceText(): String {
    val sw = StringWriter()
    printStackTrace(PrintWriter(sw))
    return sw.toString()
}

object JsonUtil {
    fun parseAny(s: String): Any? {
        val t = s.trim()
        if (t.isEmpty()) return null
        return try {
            if (t.startsWith("{")) JSONObject(t) else if (t.startsWith("[")) JSONArray(t) else t
        } catch (e: Exception) {
            s
        }
    }

    fun prettyAny(v: Any?): String {
        return try {
            when (v) {
                is JSONObject -> v.toString(2)
                is JSONArray -> v.toString(2)
                null -> "（空）"
                else -> v.toString()
            }
        } catch (e: Exception) {
            v.toString()
        }
    }

    fun prettyRaw(s: String): String = prettyAny(parseAny(s))

    /** 密钥脱敏：只留短前缀，其余隐藏。 */
    fun maskSecret(v: String): String {
        if (v.isEmpty()) return v
        return if (v.length <= 6) "******" else v.substring(0, 6) + "…（已隐藏，共 " + v.length + " 字符）"
    }

    private val secretKeys = setOf(
        "secret", "key", "apikey", "api_key", "token", "password",
        "clientkey", "client_key", "accesstoken", "access_token", "refreshtoken"
    )

    fun genericLines(v: Any?, indent: String = ""): List<String> {
        val out = mutableListOf<String>()
        when (v) {
            is JSONObject -> {
                val k = v.keys()
                if (!k.hasNext()) out.add(indent + "{}")
                while (k.hasNext()) {
                    val key = k.next()
                    var valx = v.opt(key)
                    if (secretKeys.contains(key.lowercase()) && valx is String && valx.isNotEmpty()) {
                        valx = maskSecret(valx)
                    }
                    if (valx is JSONObject || valx is JSONArray) {
                        out.add(indent + key + ":")
                        out.addAll(genericLines(valx, indent + "  "))
                    } else {
                        out.add(indent + key + ": " + valx.toString())
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until v.length()) {
                    val valx = v.opt(i)
                    if (valx is JSONObject || valx is JSONArray) {
                        out.add(indent + "-")
                        out.addAll(genericLines(valx, indent + "  "))
                    } else {
                        out.add(indent + "- " + valx.toString())
                    }
                }
            }
            null -> out.add(indent + "（空）")
            else -> out.add(indent + v.toString())
        }
        return out
    }

    fun genericText(raw: String): String {
        val p = parseAny(raw)
        return if (p is JSONObject || p is JSONArray) genericLines(p).joinToString("\n") else raw
    }
}
