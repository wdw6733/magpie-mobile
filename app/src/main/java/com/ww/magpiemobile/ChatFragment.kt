package com.ww.magpiemobile
import android.os.Bundle; import android.view.*; import android.widget.*; import androidx.fragment.app.Fragment; import org.json.*; import java.util.UUID
class ChatFragment:Fragment(){
 private var root:View?=null
 private var session:String=UUID.randomUUID().toString()
 private val history=JSONArray()
 private val transcript=StringBuilder()
 private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_chat,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); f<Button>(R.id.btn_new_chat)?.setOnClickListener{ session=UUID.randomUUID().toString(); while(history.length()>0) history.remove(0); transcript.clear(); f<TextView>(R.id.text_chat)?.text="新对话已开始。会话: "+session }; f<Button>(R.id.btn_send_chat)?.setOnClickListener{send()} }
 private fun send(){ val p=ProfileStore.getInstance(requireContext()).getSelected()?:return; val model=f<EditText>(R.id.edit_chat_model)?.text?.toString()?.trim()?:""; val input=f<EditText>(R.id.edit_chat_input)?.text?.toString()?.trim()?:""; if(model.isEmpty()||input.isEmpty()){ Toast.makeText(requireContext(),"请填写模型 id 和消息",Toast.LENGTH_SHORT).show(); return }; f<EditText>(R.id.edit_chat_input)?.text?.clear(); history.put(JSONObject().put("role","user").put("content",input)); transcript.append("\n\n我: ").append(input).append("\n\n助手: "); f<TextView>(R.id.text_chat)?.text=transcript.toString(); val msgs=JSONArray(history.toString()); val assistant=StringBuilder(); Bg.run({ var err:String?=null; ApiClient.streamChat(p,model,session,msgs,{d-> assistant.append(d); Bg.post{ transcript.append(d); f<TextView>(R.id.text_chat)?.text=transcript.toString() } },{e-> err=e}); err },{ _-> if(assistant.isNotEmpty()) history.put(JSONObject().put("role","assistant").put("content",assistant.toString())) },{ e-> Toast.makeText(requireContext(),e.message?:"错误",Toast.LENGTH_LONG).show() }) }
}
