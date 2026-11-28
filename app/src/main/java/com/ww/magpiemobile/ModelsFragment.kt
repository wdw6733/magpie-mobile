package com.ww.magpiemobile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.fragment.app.Fragment

/** 模型页：点一项 = 复制 id + 设为对话页的当前模型（v2 补上 v1 的缺口）。 */
class ModelsFragment : Fragment(), Reloadable {

    private var root: View? = null
    private var all = emptyList<ModelInfo>()
    private var shown = emptyList<ModelInfo>()

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_models, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            f<Button>(R.id.btn_refresh_models)?.setOnClickListener { reload() }
            f<EditText>(R.id.edit_model_search)?.addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) {
                    applyFilter()
                }

                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
            f<ListView>(R.id.list_models)?.setOnItemClickListener { _, _, pos, _ ->
                val m = shown.getOrNull(pos) ?: return@setOnItemClickListener
                try {
                    val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("model", m.id))
                    ProfileStore.getInstance(requireContext()).setChatModel(m.id)
                    Toast.makeText(
                        requireContext(),
                        "已复制并设为对话模型: " + m.id,
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "设置失败: " + e.message, Toast.LENGTH_LONG).show()
                }
            }
            reload()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "模型页初始化出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    override fun reload() {
        if (!isAdded || root == null) return
        try {
            val p = ProfileStore.getInstance(requireContext()).getSelected() ?: return
            Bg.run({ ApiClient.getModels(p) }, { r ->
                if (!isAdded) return@run
                when (r) {
                    is ApiResult.Success -> {
                        all = r.data
                        applyFilter()
                    }
                    is ApiResult.Failure -> Toast.makeText(requireContext(), r.message, Toast.LENGTH_LONG).show()
                }
            }, { e ->
                if (isAdded) Toast.makeText(requireContext(), "加载出错: " + e.message, Toast.LENGTH_LONG).show()
            })
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "加载出错: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun applyFilter() {
        try {
            val q = f<EditText>(R.id.edit_model_search)?.text?.toString()?.trim()?.lowercase() ?: ""
            shown = if (q.isEmpty()) all else all.filter {
                (it.id + " " + it.displayName + " " + it.ownedBy).lowercase().contains(q)
            }
            val chatModel = try {
                ProfileStore.getInstance(requireContext()).getChatModel()
            } catch (e: Exception) {
                ""
            }
            val lv = f<ListView>(R.id.list_models) ?: return
            lv.adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_list_item_1,
                shown.map { (if (it.id == chatModel) "✓ 对话中 " else "") + it.label() }
            )
        } catch (e: Exception) {
            // 过滤失败不致命
        }
    }

    override fun onDestroyView() {
        root = null
        super.onDestroyView()
    }
}
