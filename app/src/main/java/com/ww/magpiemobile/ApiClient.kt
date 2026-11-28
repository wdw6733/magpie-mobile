package com.ww.magpiemobile

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.util.concurrent.TimeUnit

object ApiClient {

    const val ADMIN_PREFIX = "/v1/magpie/admin"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val streamClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun req(p: Profile, path: String): Request.Builder {
        // 注意：原生 App 天然不带 Origin / Sec-Fetch-* 头，这正是管理 API 的要求
        // （带浏览器来源头会被 admin_browser_refused 拒绝），所以这里绝不加这些头。
        val b = Request.Builder()
            .url(p.root() + path)
            .header("Accept", "application/json")
            .header("User-Agent", "MagpieMobile/0.2.0")
        if (p.key.isNotEmpty()) b.header("Authorization", "Bearer " + p.key)
        return b
    }

    /** 把 Magpie 的错误体 {"error":{"message","type","code"}} 解析成 Failure，保留 code。 */
    private fun failureFrom(httpCode: Int, body: String): ApiResult.Failure {
        var msg = body.take(800)
        var code: String? = null
        try {
            val err = JSONObject(body).optJSONObject("error")
            if (err != null) {
                val m = err.optString("message")
                if (m.isNotEmpty()) msg = m
                code = err.optString("code").ifEmpty { null }
            }
        } catch (e: Exception) {
        }
        val shown = if (code != null) "[$code] $msg" else msg
        return ApiResult.Failure("HTTP $httpCode: $shown", httpCode, code)
    }

    fun getRaw(p: Profile, path: String): ApiResult<String> {
        return try {
            client.newCall(req(p, path).get().build()).execute().use { r ->
                val body = r.body?.string() ?: ""
                if (r.isSuccessful) ApiResult.Success(body, r.code) else failureFrom(r.code, body)
            }
        } catch (e: Exception) {
            ApiResult.Failure("请求失败: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    fun postRaw(p: Profile, path: String, jsonBody: String): ApiResult<String> {
        return try {
            val request = req(p, path)
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { r ->
                val body = r.body?.string() ?: ""
                if (r.isSuccessful) ApiResult.Success(body, r.code) else failureFrom(r.code, body)
            }
        } catch (e: Exception) {
            ApiResult.Failure("请求失败: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    fun getModels(p: Profile, kind: String = "all"): ApiResult<List<ModelInfo>> {
        return when (val r = getRaw(p, "/v1/models?kind=$kind")) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val out = mutableListOf<ModelInfo>()
                try {
                    val root = JSONObject(r.data)
                    val arr = root.optJSONArray("data") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        out.add(
                            ModelInfo(
                                o.optString("id"),
                                o.optString("display_name"),
                                o.optString("owned_by"),
                                o.optString("kind"),
                                if (o.has("context_window") && !o.isNull("context_window")) o.opt("context_window").toString() else "",
                                if (o.has("max_output_tokens") && !o.isNull("max_output_tokens")) o.opt("max_output_tokens").toString() else "",
                                o.optString("reasoning_levels").ifEmpty { o.optString("supported_reasoning_levels") }
                            )
                        )
                    }
                } catch (e: Exception) {
                    return ApiResult.Failure("模型解析失败: " + e.message)
                }
                ApiResult.Success(out, 200)
            }
        }
    }

    fun streamChat(
        p: Profile,
        model: String,
        session: String,
        messages: JSONArray,
        onDelta: (String) -> Unit,
        onDone: (String?) -> Unit
    ) {
        try {
            val body = JSONObject().put("model", model).put("stream", true).put("messages", messages)
            val request = req(p, "/v1/chat/completions")
                .header("X-Magpie-Session", session)
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            streamClient.newCall(request).execute().use { r ->
                if (!r.isSuccessful) {
                    onDone("HTTP " + r.code + ": " + (r.body?.string()?.take(600) ?: ""))
                    return
                }
                val reader: BufferedReader = r.body!!.source().inputStream().bufferedReader()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val l = line!!.trim()
                    if (!l.startsWith("data:")) continue
                    val data = l.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    try {
                        val o = JSONObject(data)
                        val choices = o.optJSONArray("choices")
                        if (choices != null && choices.length() > 0) {
                            val delta = choices.optJSONObject(0)?.optJSONObject("delta")
                            val content = delta?.optString("content") ?: ""
                            if (content.isNotEmpty()) onDelta(content)
                            val rc = delta?.optString("reasoning_content") ?: ""
                            if (rc.isNotEmpty()) onDelta(rc)
                        }
                    } catch (e: Exception) {
                    }
                }
                onDone(null)
            }
        } catch (e: Exception) {
            onDone("对话失败: " + (e.message ?: e.javaClass.simpleName))
        }
    }
}
