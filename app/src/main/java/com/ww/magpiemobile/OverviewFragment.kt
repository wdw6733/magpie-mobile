package com.ww.magpiemobile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment

class OverviewFragment : Fragment(), Reloadable {

    private var root: View? = null

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_overview, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_refresh_overview)?.setOnClickListener { reload() }
            reload()
        } catch (e: Exception) {
            f<TextView>(R.id.text_overview)?.text = "页面初始化出错：\n" + e.traceText()
        }
    }

    override fun reload() {
        if (!isAdded || root == null) return
        try {
            val tv = f<TextView>(R.id.text_overview) ?: return
            val p = try {
                ProfileStore.getInstance(requireContext()).getSelected()
            } catch (e: Exception) {
                tv.text = "读取连接配置出错：\n" + e.traceText()
                return
            }
            if (p == null) {
                tv.text = "还没有连接，请先到「更多 → 连接」页添加。"
                return
            }
            tv.text = "加载中…\n连接: " + p.name + "\n" + p.root()
            Bg.run({
                listOf(
                    "hello" to ApiClient.getRaw(p, "/api/hello"),
                    "quotas 额度" to ApiClient.getRaw(p, "/v1/magpie/quotas"),
                    "usage 用量" to ApiClient.getRaw(p, "/v1/magpie/usage"),
                    "limit 本 Key 限额" to ApiClient.getRaw(p, "/v1/magpie/limit")
                )
            }, { res ->
                if (!isAdded) return@run
                val sb = StringBuilder()
                sb.append("连接: ").append(p.name).append("\n").append(p.root()).append("\n")
                for ((name, r) in res) {
                    sb.append("\n===== ").append(name).append(" =====\n")
                    when (r) {
                        is ApiResult.Success -> sb.append(JsonUtil.genericText(r.data)).append("\n")
                        is ApiResult.Failure -> sb.append("失败: ").append(r.message).append("\n")
                    }
                }
                tv.text = sb.toString()
            }, { e ->
                if (isAdded) tv.text = "加载出错：\n" + e.traceText()
            })
        } catch (e: Exception) {
            f<TextView>(R.id.text_overview)?.text = "加载出错：\n" + e.traceText()
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
