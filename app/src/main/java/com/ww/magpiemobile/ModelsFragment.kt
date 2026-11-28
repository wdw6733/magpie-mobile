package com.ww.magpiemobile
import android.content.*
import android.os.Bundle
import android.text.*
import android.view.*
import android.widget.*
import androidx.fragment.app.Fragment
class ModelsFragment:Fragment(),Reloadable{
 private var root:View?=null
 private var all = emptyList<ModelInfo>()
 private var shown = emptyList<ModelInfo>()
 private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_models,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); f<Button>(R.id.btn_refresh_models)?.setOnClickListener{reload()}; f<EditText>(R.id.edit_model_search)?.addTextChangedListener(object:TextWatcher{ override fun afterTextChanged(e:Editable?){applyFilter()}; override fun beforeTextChanged(a:CharSequence?,b:Int,c:Int,d:Int){}; override fun onTextChanged(a:CharSequence?,b:Int,c:Int,d:Int){} }); f<ListView>(R.id.list_models)?.setOnItemClickListener{_,_,pos,_ -> val m=shown.getOrNull(pos)?:return@setOnItemClickListener; val cm=requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager; cm.setPrimaryClip(android.content.ClipData.newPlainText("model",m.id)); Toast.makeText(requireContext(),"已复制模型 id: "+m.id,Toast.LENGTH_SHORT).show() }; reload() }
 override fun onHiddenChanged(h:Boolean){ if(!h&&all.isEmpty()) reload() }
 override fun reload(){ if(!isAdded||root==null)return; val p=ProfileStore.getInstance(requireContext()).getSelected()?:return; Bg.run({ApiClient.getModels(p)},{r-> if(!isAdded)return@run; when(r){ is ApiResult.Success->{all=r.data; applyFilter()}; is ApiResult.Failure-> Toast.makeText(requireContext(),r.message,Toast.LENGTH_LONG).show() }}) }
 private fun applyFilter(){ val q=f<EditText>(R.id.edit_model_search)?.text?.toString()?.trim()?.lowercase()?:""; shown=if(q.isEmpty())all else all.filter{ (it.id+" "+it.displayName+" "+it.ownedBy).lowercase().contains(q) }; val lv=f<ListView>(R.id.list_models)?:return; lv.adapter=ArrayAdapter(requireContext(),android.R.layout.simple_list_item_1,shown.map{it.label()}) }
}
