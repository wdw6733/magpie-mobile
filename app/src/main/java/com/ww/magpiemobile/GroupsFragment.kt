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
 * 路由组页：管理 API GET /v1/magpie/admin/routing-groups（即 /api/groups）。
 * 源码核实：POST /routing-groups/switch 的语义是「启用/停用一个组」
 * （provider.SwitchGroup(id, on)），请求体 = 组对象 + 扩展字段 on（布尔）。
 * 组对象带 disabled 字段表示已停用。
 */
class GroupsFragment : Fragment(), Reloadable {

    private var root: View? = null
    private var groups = listOf<JSONObject>()

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_groups, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_refresh_groups)?.setOnClickListener { reload() }
            f<ListView>(R.id.list_groups)?.setOnItemClickListener { _, _, pos, _ ->
                groups.getOrNull(pos)?.let { showGroup(it) }
            }
            reload()
        } catch (e: Exception) {
            f<TextView>(R.id.text_groups_status)?.text = "页面初始化出错：\n" + e.traceText()
        }
    }

    override fun reload() {
        if (!isAdded || root == null) return
        try {
            val status = f<TextView>(R.id.text_groups_status) ?: return
            val p = ProfileStore.getInstance(requireContext()).getSelected()
            if (p == null) {
                status.text = "还没有连接，请先到「更多 → 连接」页添加。"
                return
            }
            status.text = "加载中…"
            Bg.run({ ApiClient.getRaw(p, ApiClient.ADMIN_PREFIX + "/routing-groups") }, { r ->
                if (!isAdded) return@run
                when (r) {
                    is ApiResult.Success -> {
                        try {
                            val rootObj = JSONObject(r.data)
                            val arr = rootObj.optJSONArray("groups") ?: JSONArray()
                            val list = mutableListOf<JSONObject>()
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { list.add(it) }
                            }
                            groups = list
                            status.text = "共 " + list.size + " 个路由组（点一项看详情与启用/停用）"
                            val labels = list.map { g ->
                                val name = g.optString("name").ifEmpty { g.optString("id") }
                                val members = g.optJSONArray("members")?.length() ?: 0
                                val bits = mutableListOf<String>()
                                bits.add("成员 " + members)
                                val routing = g.optString("routing")
                                if (routing.isNotEmpty()) bits.add(routing)
                                if (g.optBoolean("disabled", false)) bits.add("已停用") else bits.add("启用中")
                                name + "\n" + bits.joinToString(" · ")
                            }
                            f<ListView>(R.id.list_groups)?.adapter =
                                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
                        } catch (e: Exception) {
                            status.text = "返回解析失败，先原样显示："
                            groups = emptyList()
                            f<ListView>(R.id.list_groups)?.adapter = ArrayAdapter(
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
            f<TextView>(R.id.text_groups_status)?.text = "加载出错：\n" + e.traceText()
        }
    }

    private fun showGroup(g: JSONObject) {
        if (!isAdded) return
        val name = g.optString("name").ifEmpty { g.optString("id") }
        val disabled = g.optBoolean("disabled", false)
        val tv = TextView(requireContext())
        tv.text = JsonUtil.genericText(g.toString())
        tv.textSize = 13f
        tv.typeface = android.graphics.Typeface.MONOSPACE
        tv.setPadding(40, 24, 40, 24)
        tv.setTextIsSelectable(true)
        val scroll = ScrollView(requireContext())
        scroll.addView(tv)
        val toggleLabel = if (disabled) "启用这个组" else "停用这个组"
        AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setView(scroll)
            .setNeutralButton(toggleLabel) { _, _ -> doSwitch(g, on = disabled) }
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun doSwitch(g: JSONObject, on: Boolean) {
        val name = g.optString("name").ifEmpty { g.optString("id") }
        val label = if (on) "启用路由组" else "停用路由组"
        confirmAction(label, "确定要" + (if (on) "启用" else "停用") + "路由组「$name」吗？") {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return@confirmAction
            // 请求体：组对象 + 扩展字段 on（与 /api/groups/switch 同构，源码 groups.go 已核实）
            val body = try {
                JSONObject(g.toString()).put("on", on).toString()
            } catch (e: Exception) {
                g.toString()
            }
            runAdmin(label, {
                ApiClient.postRaw(p, ApiClient.ADMIN_PREFIX + "/routing-groups/switch", body)
            }, { reload() })
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
