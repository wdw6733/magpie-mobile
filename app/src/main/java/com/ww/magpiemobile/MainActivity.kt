package com.ww.magpiemobile
import android.os.Bundle; import androidx.activity.OnBackPressedCallback; import androidx.appcompat.app.AppCompatActivity; import androidx.appcompat.widget.Toolbar; import androidx.fragment.app.Fragment; import com.google.android.material.bottomnavigation.BottomNavigationView
class MainActivity:AppCompatActivity(){
 private val titles=arrayOf("概览","模型","对话","用量","全功能","连接")
 private val menuIds=intArrayOf(R.id.nav_overview,R.id.nav_models,R.id.nav_chat,R.id.nav_usage,R.id.nav_web,R.id.nav_conn)
 private lateinit var frags:List<Fragment>; private var cur=0; private lateinit var nav:BottomNavigationView; private lateinit var toolbar:Toolbar
 override fun onCreate(s:Bundle?){ super.onCreate(s); setContentView(R.layout.activity_main); toolbar=findViewById(R.id.toolbar); setSupportActionBar(toolbar); nav=findViewById(R.id.bottom_nav); cur=s?.getInt("tab",0)?:0; if(cur !in 0..5)cur=0
  val tags=listOf("overview","models","chat","usage","web","conn"); val makers=listOf<()->Fragment>({OverviewFragment()},{ModelsFragment()},{ChatFragment()},{UsageFragment()},{WebFragment()},{ConnectionFragment()}); frags=tags.mapIndexed{i,t-> supportFragmentManager.findFragmentByTag(t)?:makers[i]() }
  if(s==null){ val tr=supportFragmentManager.beginTransaction(); frags.forEachIndexed{i,f-> tr.add(R.id.fragment_container,f,tags[i]); if(i!=cur)tr.hide(f)}; tr.commit() } else syncVis()
  updateUi(); nav.setOnItemSelectedListener{ val i=menuIds.indexOf(it.itemId); if(i>=0){showTab(i);true}else false }
  onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){ override fun handleOnBackPressed(){ val wf=frags[4] as? WebFragment; if(cur==4&&wf?.handleBack()==true)return; isEnabled=false; onBackPressedDispatcher.onBackPressed(); isEnabled=true } })
 }
 override fun onSaveInstanceState(o:Bundle){ super.onSaveInstanceState(o); o.putInt("tab",cur) }
 fun showTab(i:Int){ if(i !in 0..5||i==cur)return; cur=i; syncVis(); updateUi(); (frags[i] as? Reloadable)?.reload() }
 private fun syncVis(){ val tr=supportFragmentManager.beginTransaction(); frags.forEachIndexed{i,f-> if(i==cur)tr.show(f) else tr.hide(f)}; tr.commit() }
 private fun updateUi(){ toolbar.title=titles[cur]; if(nav.selectedItemId!=menuIds[cur]) nav.selectedItemId=menuIds[cur] }
}
