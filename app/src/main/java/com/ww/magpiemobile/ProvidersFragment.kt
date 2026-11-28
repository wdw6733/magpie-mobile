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
 * 供应商页：走管理 API GET /v1/magpie/admin/providers。
 * 列表项来自 providersJSON.providers[]（providerJSON）。动作经
 * POST /v1/magpie/admin/provider/{on|off|test|balance}，请求体为该供应商的
 * 完整 JSON 对象（与 /api/provider/{action} 同构，见接口盘点 §4.2）。
 */
class ProvidersFragment : Fragment(), Reloadable {

    private var root: View? = null
    private var providers = listOf<JSONObject>()

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_providers, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_refresh_providers)?.setOnClickListener { reload() }
            f<ListView>(R.id.list_providers)?.setOnItemClickListener { _, _, pos, _ ->
                providers.getOrNull(pos)?.let { showProvider(it) }
            }
            reload()
        } catch (e: Exception) {
            f<TextView>(R.id.text_providers_status)?.text = "页面初始化出错：\n" + e.traceText()
        }
    }

    override fun reload() {
        if (!isAdded || root == null) return
        try {
            val status = f<TextView>(R.id.text_providers_status) ?: return
            val p = ProfileStore.getInstance(requireContext()).getSelected()
            if (p == null) {
                status.text = "还没有连接，请先到「更多 → 连接」页添加。"
                return
            }
            status.text = "加载中…"
            Bg.run({ ApiClient.getRaw(p, ApiClient.ADMIN_PREFIX + "/providers") }, { r ->
                if (!isAdded) return@run
                when (r) {
                    is ApiResult.Success -> {
                        try {
                            val rootObj = JSONObject(r.data)
                            val arr = rootObj.optJSONArray("providers") ?: JSONArray()
                            val list = mutableListOf<JSONObject>()
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { list.add(it) }
                            }
                            providers = list
                            status.text = "共 " + list.size + " 个供应商（点一项看详情与操作）"
                            val labels = list.map { prov ->
                                val name = prov.optString("name").ifEmpty { prov.optString("id") }
                                val id = prov.optString("id")
                                val bits = mutableListOf<String>()
                                if (prov.optBoolean("off", false)) bits.add("已关闭")
                                val host = prov.optString("host")
                                if (host.isNotEmpty()) bits.add(host)
                                val preset = prov.optString("preset")
                                if (preset.isNotEmpty()) bits.add(preset)
                                name + "\n" + id + if (bits.isEmpty()) "" else "\n" + bits.joinToString(" · ")
                            }
                            f<ListView>(R.id.list_providers)?.adapter =
                                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
                        } catch (e: Exception) {
                            status.text = "返回解析失败，先原样显示："
                            providers = emptyList()
                            f<ListView>(R.id.list_providers)?.adapter = ArrayAdapter(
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
            f<TextView>(R.id.text_providers_status)?.text = "加载出错：\n" + e.traceText()
        }
    }

    private fun showProvider(prov: JSONObject) {
        if (!isAdded) return
        val name = prov.optString("name").ifEmpty { prov.optString("id") }
        val tv = TextView(requireContext())
        tv.text = JsonUtil.genericText(prov.toString())
        tv.textSize = 13f
        tv.typeface = android.graphics.Typeface.MONOSPACE
        tv.setPadding(40, 24, 40, 24)
        tv.setTextIsSelectable(true)
        val scroll = ScrollView(requireContext())
        scroll.addView(tv)

        val box = android.widget.LinearLayout(requireContext())
        box.orientation = android.widget.LinearLayout.VERTICAL
        box.addView(
            scroll,
            android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 600
            )
        )
        val actions = android.widget.LinearLayout(requireContext())
        actions.orientation = android.widget.LinearLayout.HORIZONTAL
        box.addView(actions)

        val dlg = AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setView(box)
            .setPositiveButton("关闭", null)
            .create()

        fun addBtn(label: String, run: () -> Unit) {
            val b = Button(requireContext())
            b.text = label
            b.setOnClickListener {
                dlg.dismiss()
                run()
            }
            actions.addView(
                b,
                android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
            )
        }
        addBtn("开启") { doAction(prov, "on", "开启供应商") }
        addBtn("关闭") { doAction(prov, "off", "关闭供应商") }
        addBtn("测试") { doAction(prov, "test", "测试供应商") }
        addBtn("查余额") { doBalance(prov) }
        dlg.show()
    }

    private fun doAction(prov: JSONObject, action: String, label: String) {
        val name = prov.optString("name").ifEmpty { prov.optString("id") }
        confirmAction(label, "确定要对供应商「$name」执行「$label」吗？") {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return@confirmAction
            // 请求体：该供应商的完整对象（与 /api/provider/{action} 的请求体同构）
            val body = prov.toString()
            runAdmin(label, {
                ApiClient.postRaw(p, ApiClient.ADMIN_PREFIX + "/provider/" + action, body)
            }, { reload() })
        }
    }

    private fun doBalance(prov: JSONObject) {
        val name = prov.optString("name").ifEmpty { prov.optString("id") }
        confirmAction("查余额", "确定要查询供应商「$name」的余额吗？") {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return@confirmAction
            runAdmin("查余额", {
                ApiClient.postRaw(p, ApiClient.ADMIN_PREFIX + "/provider/balance", prov.toString())
            }, { data ->
                showDetail("「$name」余额 / 最新状态", JsonUtil.genericText(data))
                reload()
            })
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
