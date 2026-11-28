package com.ww.magpiemobile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import org.json.JSONObject

/**
* 连接页：多配置管理 + 分步探测。
* 探测三步：/api/hello → /v1/models → GET /v1/magpie/admin/providers，
* 每步单独显示结果；管理步出现 gateway_key_not_admin / admin_unavailable 时
* 给出明确中文指引（见 probe()）。
*/
class ConnectionFragment: Fragment(), Reloadable {

private var root: View? = null
private var editing: Profile? = null

private fun <T: View> f(id: Int): T? = root?.findViewById(id)

override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
val v = i.inflate(R.layout.fragment_connection, c, false)
root = v
return v
}

override fun onViewCreated(v: View, s: Bundle?) {
super.onViewCreated(v, s)
try {
val store = ProfileStore.getInstance(requireContext())
if (store.secureFailed) {
f<TextView>(R.id.text_conn_status)?.text = "警告：加密存储不可用，已退回普通本地存储。"
}
f<ListView>(R.id.list_profiles)?.setOnItemClickListener { _, _, pos, _ ->
val p = store.getProfiles().getOrNull(pos)?: return@setOnItemClickListener
editing = p
store.setSelected(p.id)
fill(p)
refreshList()
}
f<Button>(R.id.btn_profile_new)?.setOnClickListener {
editing = Profile(ProfileStore.newId(), "新连接", "http://", "")
fill(editing!!)
}
f<Button>(R.id.btn_profile_save)?.setOnClickListener {
val cur = editing?: Profile(ProfileStore.newId(), "", "", "")
val p = Profile(
cur.id,
f<EditText>(R.id.edit_profile_name)?.text?.toString()?.trim()?: "",
f<EditText>(R.id.edit_profile_url)?.text?.toString()?.trim()?: "",
f<EditText>(R.id.edit_profile_key)?.text?.toString()?.trim()?: ""
)
if (p.baseUrl.isEmpty()) {
Toast.makeText(requireContext(), "请填写 Base URL", Toast.LENGTH_SHORT).show()
return@setOnClickListener
}
store.save(p)
editing = p
refreshList()
Toast.makeText(requireContext(), "已保存并选用", Toast.LENGTH_SHORT).show()
}
f<Button>(R.id.btn_profile_delete)?.setOnClickListener {
val e = editing?: return@setOnClickListener
store.delete(e.id)
editing = store.getSelected()
editing?.let { fill(it)}
refreshList()
}
f<Button>(R.id.btn_probe)?.setOnClickListener { probe()}
editing = store.getSelected()
editing?.let { fill(it)}
refreshList()
} catch (e: Exception) {
f<TextView>(R.id.text_conn_status)?.text = "页面初始化出错：\n" + e.traceText()
}
}

override fun reload() {
if (isAdded && root!= null) {
try {
refreshList()
} catch (e: Exception) {
}
}
}

private fun fill(p: Profile) {
f<EditText>(R.id.edit_profile_name)?.setText(p.name)
f<EditText>(R.id.edit_profile_url)?.setText(p.baseUrl)
f<EditText>(R.id.edit_profile_key)?.setText(p.key)
}

private fun refreshList() {
val store = ProfileStore.getInstance(requireContext())
val sel = store.getSelectedId()
val labels = store.getProfiles().map {
(if (it.id == sel) "✓ " else "") + it.name + "\n" + it.root()
}
f<ListView>(R.id.list_profiles)?.adapter =
ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
}

private fun probe() {
val tv = f<TextView>(R.id.text_conn_status)?: return
val p = try {
ProfileStore.getInstance(requireContext()).getSelected()
} catch (e: Exception) {
tv.text = "读取连接配置出错：\n" + e.traceText()
return
}
if (p == null) {
tv.text = "还没有连接，请先添加并保存一个连接。"
return
}
tv.text = "探测中…（连接：" + p.name + " " + p.root() + "）"
Bg.run({
val lines = mutableListOf<String>()
// 第 1 步：探活
when (val r = ApiClient.getRaw(p, "/api/hello")) {
is ApiResult.Success -> {
var ver = ""
try {
val o = JSONObject(r.data)
ver = o.optString("name") + " " + o.optString("version")
} catch (e: Exception) {
}
lines.add("① /api/hello ✓ " + ver.ifEmpty { r.data.take(120)})
}
is ApiResult.Failure -> lines.add("① /api/hello ✗ " + r.message)
}
// 第 2 步：模型目录（验证网关 Key 可用）
when (val r = ApiClient.getModels(p)) {
is ApiResult.Success -> lines.add("② /v1/models ✓ 共 " + r.data.size + " 个模型")
is ApiResult.Failure -> lines.add("② /v1/models ✗ " + r.message)
}
// 第 3 步：管理 API（验证 Key 的 Admin 权限）
when (val r = ApiClient.getRaw(p, ApiClient.ADMIN_PREFIX + "/providers")) {
is ApiResult.Success -> {
var n = -1
try {
n = JSONObject(r.data).optJSONArray("providers")?.length()?: -1
} catch (e: Exception) {
}
lines.add("③ 管理 API ✓ 可用" + if (n >= 0) "（供应商 " + n + " 个）" else "")
}
is ApiResult.Failure -> {
lines.add("③ 管理 API ✗ " + r.message)
when (r.errCode) {
"gateway_key_not_admin" -> lines.add(
"\n\n" +
"这把网关 Key 还没有 Admin 权限，所以供应商/路由组/网关Key 三个管理页用不了（网关功能不受影响）。\n" +
"办法一：在 Magpie 网页版「网关 Key」里给这把 Key 开 Admin（允许任何地址）。\n" +
"办法二：用 CLI 执行 magpie gateway-key admin <id> any（Docker 部署就对容器执行这条命令，<id> 是这把 Key 的 id）。\n" +
"开好后重新探测即可。"
)
"admin_unavailable" -> lines.add(
"\n\n" +
"可能这个 Magpie 版本较旧、没有 /v1/magpie/admin 通道。\n" +
"本 App 会退回：网关功能（概览/模型/对话/用量）+「更多 → 全功能」的官方 Web UI，管理操作请在 Web UI 里做。"
)
"admin_key_required" -> lines.add(
"\n\n" +
"请确认本连接填了网关 Key，且这把 Key 已被授予 Admin（见 gateway_key_not_admin 的开法）。"
)
"admin_browser_refused" -> lines.add(
"\n\n" +
"原生 App 不应出现这个错误；如果出现，请把这段结果发给开发者。"
)
else -> {
if (r.code == 404) {
lines.add(
"\n\n" +
"处理同 admin_unavailable：先用网关功能 + 官方 Web UI；或升级 Magpie 后再试。"
)
}
}
}
}
}
lines.joinToString("\n")
}, { text ->
if (isAdded) tv.text = text
}, { e ->
if (isAdded) tv.text = "探测出错：\n" + e.traceText()
})
}

override fun onDestroyView() {
root = null
super.onDestroyView()
}
}
