package com.ww.magpiemobile
import android.os.Bundle; import android.view.*; import android.widget.*; import androidx.fragment.app.Fragment; import org.json.*
class UsageFragment:Fragment(),Reloadable{
 private var root:View?=null
 private var nextCursor:String?=null
 private val items=mutableListOf<String>()
 private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_usage,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); f<Button>(R.id.btn_refresh_usage)?.setOnClickListener{reload()}; f<Button>(R.id.btn_more_usage)?.setOnClickListener{loadRequests(false)}; reload() }
 override fun onHiddenChanged(h:Boolean){ if(!h&&items.isEmpty()) reload() }
 override fun reload(){ if(!isAdded||root==null)return; val p=ProfileStore.getInstance(requireContext()).getSelected()?:return; items.clear(); nextCursor=null; Bg.run({ApiClient.getRaw(p,"/v1/magpie/usage")},{r-> if(!isAdded)return@run; f<TextView>(R.id.text_usage)?.text=when(r){ is ApiResult.Success->"用量汇总:\n"+JsonUtil.genericText(r.data); is ApiResult.Failure->"用量失败: "+r.message }; loadRequests(true) }) }
 private fun loadRequests(first:Boolean){ val p=ProfileStore.getInstance(requireContext()).getSelected()?:return; val path=if(first) "/v1/magpie/usage/requests?cursor=start" else if(nextCursor!=null) "/v1/magpie/usage/requests?cursor="+java.net.URLEncoder.encode(nextCursor,"UTF-8") else return; Bg.run({ApiClient.getRaw(p,path)},{r-> if(!isAdded)return@run; when(r){ is ApiResult.Success->{ try{ val o=JSONObject(r.data); nextCursor=if(o.has("next_cursor")&&!o.isNull("next_cursor")) o.optString("next_cursor").ifEmpty{null} else null; val arr=o.optJSONArray("requests")?:o.optJSONArray("data")?:o.optJSONArray("items"); if(arr!=null){ for(i in 0 until arr.length()) items.add(JsonUtil.genericText(arr.opt(i).toString())) } else items.add(JsonUtil.genericText(r.data)) }catch(e:Exception){ items.add(r.data) }; val lv=f<ListView>(R.id.list_requests); lv?.adapter=ArrayAdapter(requireContext(),android.R.layout.simple_list_item_1,items.toList()) }; is ApiResult.Failure-> Toast.makeText(requireContext(),r.message,Toast.LENGTH_LONG).show() } }) }
}
