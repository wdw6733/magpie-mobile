package com.ww.magpiemobile
import android.content.*; import androidx.security.crypto.*; import org.json.*; import java.util.UUID
class ProfileStore private constructor(ctx:Context){
 companion object{ @Volatile private var inst:ProfileStore?=null; fun getInstance(c:Context):ProfileStore=inst?:synchronized(this){ inst?:ProfileStore(c.applicationContext).also{inst=it} }; fun newId()=UUID.randomUUID().toString() }
 var secureFailed=false; private set
 private val prefs:SharedPreferences
 init{ var p:SharedPreferences?=null; try{ val mk=MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(); p=EncryptedSharedPreferences.create(ctx,"magpie_mobile_secure",mk,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM) }catch(e:Exception){ secureFailed=true }; prefs=p?:ctx.getSharedPreferences("magpie_mobile_fallback",Context.MODE_PRIVATE); if(getProfiles().isEmpty()){ persist(listOf(Profile(newId(),"局域网","http://192.168.124.251:3430",""),Profile(newId(),"NetBird","http://10.99.59.196:3430",""))) } }
 fun getProfiles():List<Profile>{ val raw=prefs.getString("profiles",null)?:return emptyList(); val out=mutableListOf<Profile>(); try{ val a=JSONArray(raw); for(i in 0 until a.length()){ val o=a.optJSONObject(i)?:continue; out.add(Profile(o.optString("id").ifEmpty{newId()},o.optString("name").ifEmpty{"未命名"},o.optString("baseUrl"),o.optString("key"))) } }catch(e:Exception){}; return out }
 fun save(p:Profile){ val l=getProfiles().toMutableList(); val i=l.indexOfFirst{it.id==p.id}; if(i>=0)l[i]=p else l.add(p); persist(l); setSelected(p.id) }
 fun delete(id:String){ val l=getProfiles().filter{it.id!=id}; persist(l); if(getSelectedId()==id){ if(l.isNotEmpty()) setSelected(l[0].id) else prefs.edit().remove("selected").apply() } }
 fun getSelectedId():String?=prefs.getString("selected",null)
 fun setSelected(id:String){ prefs.edit().putString("selected",id).apply() }
 fun getSelected():Profile?{ val l=getProfiles(); if(l.isEmpty())return null; return l.firstOrNull{it.id==getSelectedId()}?:l.first() }
 private fun persist(l:List<Profile>){ val a=JSONArray(); for(p in l){ a.put(JSONObject().put("id",p.id).put("name",p.name).put("baseUrl",p.baseUrl).put("key",p.key)) }; prefs.edit().putString("profiles",a.toString()).apply() }
}
