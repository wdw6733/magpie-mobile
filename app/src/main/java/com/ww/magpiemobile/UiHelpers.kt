package com.ww.magpiemobile

import android.app.AlertDialog
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment

/** 详情弹窗：可滚动的等宽文本，内容为通用渲染后的 JSON（密钥已脱敏）。 */
fun Fragment.showDetail(title: String, text: String) {
    if (!isAdded) return
    val tv = TextView(requireContext())
    tv.text = text
    tv.textSize = 13f
    tv.typeface = android.graphics.Typeface.MONOSPACE
    tv.setPadding(40, 24, 40, 24)
    tv.setTextIsSelectable(true)
    val scroll = ScrollView(requireContext())
    scroll.addView(tv)
    AlertDialog.Builder(requireContext())
        .setTitle(title)
        .setView(scroll)
        .setPositiveButton("关闭", null)
        .show()
}

/** 危险/状态变更动作的二次确认。 */
fun Fragment.confirmAction(title: String, message: String, onYes: () -> Unit) {
    if (!isAdded) return
    AlertDialog.Builder(requireContext())
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton("取消", null)
        .setPositiveButton("确定") { _, _ -> onYes() }
        .show()
}

/**
 * 执行一个管理 API 动作：后台跑，成功后回调 onOk（通常是刷新列表），
 * 失败时把服务端返回的原文（含错误码）完整弹出来，不吞错误。
 */
fun Fragment.runAdmin(label: String, block: () -> ApiResult<String>, onOk: (String) -> Unit = {}) {
    Toast.makeText(requireContext(), label + "中…", Toast.LENGTH_SHORT).show()
    Bg.run({ block() }, { r ->
        if (!isAdded) return@run
        when (r) {
            is ApiResult.Success -> {
                Toast.makeText(requireContext(), label + "成功", Toast.LENGTH_SHORT).show()
                onOk(r.data)
            }
            is ApiResult.Failure -> showDetail(label + "失败", r.message)
        }
    }, { e ->
        if (isAdded) showDetail(label + "失败", e.traceText())
    })
}

/** 管理 API 不可用（无 Admin 权限等）时的统一中文说明。 */
fun adminHint(r: ApiResult.Failure): String {
    return when (r.errCode) {
        "gateway_key_not_admin" ->
            "这把网关 Key 还没有 Admin 权限。\n" +
                "解决办法：在 Magpie 网页版「网关 Key」里给这把 Key 开 Admin（允许任何地址），" +
                "或用 CLI 执行 magpie gateway-key admin <id> any（Docker 里对容器执行）。\n" +
                "开好后回到本页刷新即可。服务端原文：" + r.message
        "admin_key_required" ->
            "服务端要求带 Admin 的网关 Key，但当前连接没有填 Key 或 Key 不对。\n" +
                "请到「连接」页填入一把已授予 Admin 的网关 Key。服务端原文：" + r.message
        "admin_unavailable" ->
            "这个 Magpie 实例没有开放管理 API（可能版本较旧）。\n" +
                "本 App 将只使用网关功能（概览/模型/对话/用量）+「全功能」页的官方 Web UI。服务端原文：" + r.message
        "admin_browser_refused" ->
            "服务端拒绝了带浏览器来源的请求（不应在原生 App 发生）。服务端原文：" + r.message
        else -> "加载失败：" + r.message
    }
}
