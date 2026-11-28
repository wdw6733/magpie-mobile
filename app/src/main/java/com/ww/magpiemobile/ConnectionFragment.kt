package com.ww.magpiemobile
import android.os.Bundle; import android.view.*; import android.widget.*; import androidx.fragment.app.Fragment
class ConnectionFragment:Fragment(),Reloadable{
 private var root:View?=null
 private var editing:Profile?=null
 private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_connection,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); val store=ProfileStore.getInstance(requireContext()); if(store.secureFailed) f<TextView>(R.id.text_conn_status)?.text="警告：加密存储不可用，已退回普通本地存储。"
  f<ListView>(R.id.list_profiles)?.setOnItemClickListener{_,_,pos,_ -> val p=store.getProfiles().getOrNull(pos)?:return@setOnItemClickListener; editing=p; store.setSelected(p.id); fill(p); refreshList() }
  f<Button>(R.id.btn_profile_new)?.setOnClickListener{ editing=Profile(ProfileStore.newId(),"新连接","http://",""); fill(editing!!) }
  f<Button>(R.id.btn_profile_save)?.setOnClickListener{ val cur=editing?:Profile(ProfileStore.newId(),"","",""); val p=Profile(cur.id, f<EditText>(R.id.edit_profile_name)?.text?.toString()?.trim()?:"", f<EditText>(R.id.edit_profile_url)?.text?.toString()?.trim()?:"", f<EditText>(R.id.edit_profile_key)?.text?.toString()?.trim()?:""); if(p.baseUrl.isEmpty()){Toast.makeText(requireContext(),"请填写 Base URL",Toast.LENGTH_SHORT).show();return@setOnClickListener}; store.save(p); editing=p; refreshList(); Toast.makeText(requireContext(),"已保存并选用",Toast.LENGTH_SHORT).show() }
  f<Button>(R.id.btn_profile_delete)?.setOnClickListener{ val e=editing?:return@setOnClickListener; store.delete(e.id); editing=store.getSelected(); editing?.let{fill(it)}; refreshList() }
  f<Button>(R.id.btn_profile_test)?.setOnClickListener{ val p=store.getSelected()?:return@setOnClickListener; f<TextView>(R.id.text_conn_status)?.text="测试中…"; Bg.run({ApiClient.getRaw(p,"/api/hello")},{r-> f<TextView>(R.id.text_conn_status)?.text=when(r){ is ApiResult.Success->"连接成功: "+r.data; is ApiResult.Failure->"连接失败: "+r.message }}) }
  editing=store.getSelected(); editing?.let{fill(it)}; refreshList() }
 override fun onHiddenChanged(h:Boolean){ if(!h) reload() }
 override fun reload(){ if(isAdded&&root!=null){ refreshList() } }
 private fun fill(p:Profile){ f<EditText>(R.id.edit_profile_name)?.setText(p.name); f<EditText>(R.id.edit_profile_url)?.setText(p.baseUrl); f<EditText>(R.id.edit_profile_key)?.setText(p.key) }
 private fun refreshList(){ val store=ProfileStore.getInstance(requireContext()); val sel=store.getSelectedId(); val labels=store.getProfiles().map{ (if(it.id==sel)"✓ " else "")+it.name+"\n"+it.root() }; f<ListView>(R.id.list_profiles)?.adapter=ArrayAdapter(requireContext(),android.R.layout.simple_list_item_1,labels) }
}
