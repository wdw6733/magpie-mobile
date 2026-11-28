package com.ww.magpiemobile

data class Profile(val id: String, val name: String, val baseUrl: String, val key: String) {
    fun root(): String = baseUrl.trim().trimEnd('/')
}

data class ModelInfo(
    val id: String,
    val displayName: String,
    val ownedBy: String,
    val kind: String,
    val contextWindow: String,
    val maxOutput: String,
    val reasoning: String
) {
    fun label(): String = listOf(
        id,
        if (displayName.isNotEmpty()) "名称: $displayName" else "",
        if (ownedBy.isNotEmpty()) "提供方: $ownedBy" else "",
        if (kind.isNotEmpty()) "kind: $kind" else "",
        if (contextWindow.isNotEmpty()) "上下文: $contextWindow" else "",
        if (maxOutput.isNotEmpty()) "最大输出: $maxOutput" else "",
        if (reasoning.isNotEmpty()) "推理: $reasoning" else ""
    ).filter { it.isNotEmpty() }.joinToString("\n")
}

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val code: Int) : ApiResult<T>()

    /** errCode 是 Magpie 管理 API 的机器错误码（如 gateway_key_not_admin），普通错误时为 null。 */
    data class Failure(val message: String, val code: Int? = null, val errCode: String? = null) : ApiResult<Nothing>()
}
