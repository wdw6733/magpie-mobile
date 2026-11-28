package com.ww.magpiemobile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment

/** 「更多」根页：用量 / 网关Key / 模型 / 全功能 / 连接 的入口。 */
class MoreFragment : Fragment() {

    private var root: View? = null

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_more, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            val act = activity as? MainActivity
            f<Button>(R.id.btn_more_usage)?.setOnClickListener { act?.showSub("usage") }
            f<Button>(R.id.btn_more_keys)?.setOnClickListener { act?.showSub("keys") }
            f<Button>(R.id.btn_more_models)?.setOnClickListener { act?.showSub("models") }
            f<Button>(R.id.btn_more_web)?.setOnClickListener { act?.showSub("web") }
            f<Button>(R.id.btn_more_conn)?.setOnClickListener { act?.showSub("conn") }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "页面初始化出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
