package com.ww.magpiemobile

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import org.json.JSONArray
import org.json.JSONObject

/**
 * 网关 Key 页：管理 API GET /v1/magpie/admin/gateway-keys（即 /api/caller-keys，
 * 响应 {keys:[access.Key + used/usedAll], accountNames, accountGroups}）。
 * 开/关：POST /v1/magpie/admin/gateway-keys/{on-key|off-key}，
 * 请求体 access.Change，源码核实只需 {"key": "<key 的 id>"}。
 * 安全：列表与详情一律不显示完整 secret——优先用服务端给的 masked 字段，
 * 万一响应里带 secret 也只显示短前缀（JsonUtil.genericText 也会脱敏）。
 */
class KeysFragment : Fragment(), Reloadable {

    private var root: View? = null
    private var keys = listOf<JSONObject>()

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_keys, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_refresh_keys)?.setOnClickListener { reload() }
            f<ListView>(R.id.list_keys)?.setOnItemClickListener { _, _, pos, _ ->
                keys.getOrNull(pos)?.let { showKey(it) }
            }
            reload()
        } catch (e: Exception) {
            f<TextView>(R.id.text_keys_status)?.text = "页面初始化出错：\n" + e.traceText()
        }
    }

    override fun reload() {
        if (!isAdded || root == null) return
        try {
            val status = f<TextView>(R.id.text_keys_status) ?: return
            val p = ProfileStore.getInstance(requireContext()).getSelected()
            if (p == null) {
                status.text = "还没有连接，请先到「更多 → 连接」页添加。"
                return
            }
            status.text = "加载中…"
            Bg.run({ ApiClient.getRaw(p, ApiClient.ADMIN_PREFIX + "/gateway-keys") }, { r ->
                if (!isAdded) return@run
                when (r) {
                    is ApiResult.Success -> {
                        try {
                            val rootObj = JSONObject(r.data)
                            val arr = rootObj.optJSONArray("keys") ?: JSONArray()
                            val list = mutableListOf<JSONObject>()
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { list.add(it) }
                            }
                            keys = list
                            status.text = "共 " + list.size + " 把网关 Key（点一项看详情与开/关；完整密钥永不显示）"
                            val labels = list.map { k -> keyLabel(k) }
                            f<ListView>(R.id.list_keys)?.adapter =
                                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
                        } catch (e: Exception) {
                            status.text = "返回解析失败，先原样显示（已脱敏）："
                            keys = emptyList()
                            f<ListView>(R.id.list_keys)?.adapter = ArrayAdapter(
                                requireContext(), android.R.layout.simple_list_item_1,
                                listOf(JsonUtil.genericText(r.data))
                            )
                        }
                    }
                    is ApiResult.Failure -> status.text = adminHint(r)
                }
            }, { e ->
                if (isAdded) status.text = "加载出错：\n" + e.traceText()
            })
        } catch (e: Exception) {
            f<TextView>(R.id.text_keys_status)?.text = "加载出错：\n" + e.traceText()
        }
    }

    private fun keyLabel(k: JSONObject): String {
        val name = k.optString("name").ifEmpty { k.optString("id") }
        val bits = mutableListOf<String>()
        if (k.optBoolean("off", false)) bits.add("已关闭") else bits.add("启用中")
        val masked = k.optString("masked")
        if (masked.isNotEmpty()) {
            bits.add(masked)
        } else {
            val secret = k.optString("secret")
            if (secret.isNotEmpty()) bits.add(JsonUtil.maskSecret(secret))
        }
        if (k.has("limit") && !k.isNull("limit")) bits.add("有限额")
        if (k.optBoolean("readOnly", false)) bits.add("只读")
        val models = k.optJSONArray("models")
        if (models != null && models.length() > 0) bits.add("限定 " + models.length() + " 个模型")
        val used = k.opt("used")
        if (used != null && used != JSONObject.NULL) bits.add("已用: " + used.toString())
        return name + "\n" + bits.joinToString(" · ")
    }

    private fun showKey(k: JSONObject) {
        if (!isAdded) return
        val name = k.optString("name").ifEmpty { k.optString("id") }
        val off = k.optBoolean("off", false)
        val tv = TextView(requireContext())
        tv.text = JsonUtil.genericText(k.toString())
        tv.textSize = 13f
        tv.typeface = android.graphics.Typeface.MONOSPACE
        tv.setPadding(40, 24, 40, 24)
        tv.setTextIsSelectable(true)
        val scroll = ScrollView(requireContext())
        scroll.addView(tv)
        AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setView(scroll)
            .setNeutralButton(if (off) "开启这把 Key" else "关闭这把 Key") { _, _ ->
                doToggle(k, turnOn = off)
            }
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun doToggle(k: JSONObject, turnOn: Boolean) {
        val id = k.optString("id")
        val name = k.optString("name").ifEmpty { id }
        if (id.isEmpty()) {
            showDetail("无法操作", "这把 Key 的数据里没有 id 字段，无法构造请求。")
            return
        }
        val label = if (turnOn) "开启网关 Key" else "关闭网关 Key"
        confirmAction(label, "确定要" + (if (turnOn) "开启" else "关闭") + "网关 Key「$name」吗？" +
            (if (turnOn) "" else "\n关闭后用这把 Key 的客户端将立刻无法调用网关。")) {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return@confirmAction
            // access.Change：源码核实按 id 匹配，只需 {"key": "<id>"}
            val body = JSONObject().put("key", id).toString()
            val action = if (turnOn) "on-key" else "off-key"
            runAdmin(label, {
                ApiClient.postRaw(p, ApiClient.ADMIN_PREFIX + "/gateway-keys/" + action, body)
            }, { reload() })
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
