package com.ww.magpiemobile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 对话页（v2）：模型下拉来自 GET /v1/models（kind=chat），选中的模型持久化，
 * 模型页点选也会同步到这里。SSE 流式对话带 X-Magpie-Session；
 * 收到第一个 token 后（以及结束后）查 GET /v1/magpie/route?session= 显示路由信息。
 */
class ChatFragment : Fragment() {

    private var root: View? = null
    private var session: String = UUID.randomUUID().toString()
    private val history = JSONArray()
    private val transcript = StringBuilder()
    private var modelIds = listOf<String>()

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_chat, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_new_chat)?.setOnClickListener {
                session = UUID.randomUUID().toString()
                while (history.length() > 0) history.remove(0)
                transcript.clear()
                f<TextView>(R.id.text_chat)?.text = "新对话已开始。会话: " + session
                f<TextView>(R.id.text_route)?.text = ""
            }
            f<Button>(R.id.btn_send_chat)?.setOnClickListener { send() }
            f<Button>(R.id.btn_refresh_chat_models)?.setOnClickListener { loadModels() }
            loadModels()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "对话页初始化出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun loadModels() {
        try {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return
            Bg.run({ ApiClient.getModels(p, "chat") }, { r ->
                if (!isAdded) return@run
                when (r) {
                    is ApiResult.Success -> {
                        modelIds = r.data.map { it.id }
                        val sp = f<Spinner>(R.id.spinner_chat_model) ?: return@run
                        sp.adapter = ArrayAdapter(
                            requireContext(),
                            android.R.layout.simple_spinner_dropdown_item,
                            modelIds
                        )
                        val saved = ProfileStore.getInstance(requireContext()).getChatModel()
                        val idx = modelIds.indexOf(saved)
                        if (idx >= 0) sp.setSelection(idx)
                    }
                    is ApiResult.Failure ->
                        Toast.makeText(requireContext(), "模型加载失败: " + r.message, Toast.LENGTH_LONG).show()
                }
            })
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "模型加载出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun currentModel(): String {
        val manual = f<EditText>(R.id.edit_chat_model)?.text?.toString()?.trim() ?: ""
        if (manual.isNotEmpty()) return manual
        val sp = f<Spinner>(R.id.spinner_chat_model)
        return (sp?.selectedItem as? String) ?: modelIds.getOrNull(sp?.selectedItemPosition ?: -1) ?: ""
    }

    private fun fetchRoute(p: Profile, label: String) {
        Bg.run({ ApiClient.getRaw(p, "/v1/magpie/route?session=" + session) }, { r ->
            if (!isAdded) return@run
            val tv = f<TextView>(R.id.text_route) ?: return@run
            when (r) {
                is ApiResult.Success -> tv.text = label + ":\n" + JsonUtil.genericText(r.data)
                is ApiResult.Failure -> tv.text = label + " 查询失败: " + r.message
            }
        })
    }

    private fun send() {
        try {
            val p = ProfileStore.getInstance(requireContext()).getSelected()
            if (p == null) {
                Toast.makeText(requireContext(), "请先到「更多 → 连接」添加连接", Toast.LENGTH_SHORT).show()
                return
            }
            val model = currentModel()
            val input = f<EditText>(R.id.edit_chat_input)?.text?.toString()?.trim() ?: ""
            if (model.isEmpty() || input.isEmpty()) {
                Toast.makeText(requireContext(), "请先选择模型并输入消息", Toast.LENGTH_SHORT).show()
                return
            }
            ProfileStore.getInstance(requireContext()).setChatModel(model)
            f<EditText>(R.id.edit_chat_input)?.text?.clear()
            history.put(JSONObject().put("role", "user").put("content", input))
            transcript.append("\n\n我: ").append(input).append("\n\n助手: ")
            f<TextView>(R.id.text_chat)?.text = transcript.toString()
            val msgs = JSONArray(history.toString())
            val assistant = StringBuilder()
            var firstToken = true
            Bg.run({
                var err: String? = null
                ApiClient.streamChat(p, model, session, msgs, { d ->
                    assistant.append(d)
                    Bg.post {
                        transcript.append(d)
                        f<TextView>(R.id.text_chat)?.text = transcript.toString()
                    }
                    if (firstToken) {
                        firstToken = false
                        fetchRoute(p, "路由（首 token 后）")
                    }
                }, { e -> err = e })
                err
            }, { err ->
                if (!isAdded) return@run
                if (err != null) {
                    transcript.append("\n[出错] ").append(err)
                    f<TextView>(R.id.text_chat)?.text = transcript.toString()
                } else {
                    if (assistant.isNotEmpty()) {
                        history.put(JSONObject().put("role", "assistant").put("content", assistant.toString()))
                    }
                    fetchRoute(p, "路由（本轮结束）")
                }
            }, { e ->
                if (isAdded) Toast.makeText(requireContext(), e.message ?: "错误", Toast.LENGTH_LONG).show()
            })
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "发送出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
