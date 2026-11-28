package com.ww.magpiemobile
import android.os.Bundle; import android.view.*; import android.widget.*; import androidx.fragment.app.Fragment
class OverviewFragment:Fragment(),Reloadable{
 private var root:View?=null; private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_overview,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); f<Button>(R.id.btn_refresh_overview)?.setOnClickListener{reload()}; reload() }
 override fun onHiddenChanged(h:Boolean){ if(!h) reload() }
 override fun reload(){ if(!isAdded||root==null)return; val store=ProfileStore.getInstance(requireContext()); val p=store.getSelected(); val tv=f<TextView>(R.id.text_overview)?:return; if(p==null){tv.text="还没有连接，请先到「连接」页添加。";return}; tv.text="加载中…\n连接: "+p.name+"\n"+p.root(); Bg.run({ listOf("hello" to ApiClient.getRaw(p,"/api/hello"),"quotas" to ApiClient.getRaw(p,"/v1/magpie/quotas"),"usage" to ApiClient.getRaw(p,"/v1/magpie/usage"),"limit" to ApiClient.getRaw(p,"/v1/magpie/limit")) },{ res-> if(!isAdded)return@run; val sb=StringBuilder(); sb.append("连接: ").append(p.name).append("\n").append(p.root()).append("\n"); for((name,r) in res){ sb.append("\n===== ").append(name).append(" =====\n"); when(r){ is ApiResult.Success-> sb.append(JsonUtil.genericText(r.data)).append("\n"); is ApiResult.Failure-> sb.append("失败: ").append(r.message).append("\n") } }; tv.text=sb.toString() }) }
}
