package com.ww.magpiemobile
import android.app.DownloadManager; import android.content.*; import android.net.Uri; import android.os.*; import android.view.*; import android.webkit.*; import android.widget.*; import androidx.fragment.app.Fragment
class WebFragment:Fragment(),Reloadable{
 private var root:View?=null; private var web:WebView?=null; private var loaded:String?=null
 private fun <T:View> f(id:Int):T?=root?.findViewById(id)
 override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View{ val v=i.inflate(R.layout.fragment_web,c,false); root=v; return v }
 override fun onViewCreated(v:View,s:Bundle?){ super.onViewCreated(v,s); val wv=f<WebView>(R.id.webview)?:return; web=wv; wv.settings.javaScriptEnabled=true; wv.settings.domStorageEnabled=true; wv.settings.useWideViewPort=true; wv.settings.loadWithOverviewMode=true; CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setAcceptThirdPartyCookies(wv,true)
  wv.webViewClient=object:WebViewClient(){ override fun shouldOverrideUrlLoading(view:WebView,req:WebResourceRequest):Boolean{ return !(req.url.toString().startsWith("http://")||req.url.toString().startsWith("https://")) } }
  wv.webChromeClient=object:WebChromeClient(){ override fun onProgressChanged(view:WebView,p:Int){ val bar=f<ProgressBar>(R.id.progress_web)?:return; bar.progress=p; bar.visibility=if(p>=100)View.GONE else View.VISIBLE } }
  wv.setDownloadListener{ url,_,contentDisposition,_,_ -> try{ val req=DownloadManager.Request(Uri.parse(url)); req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED); val name=URLUtil.guessFileName(url,contentDisposition,null); req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name); (requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req); Toast.makeText(requireContext(),"开始下载: "+name,Toast.LENGTH_SHORT).show() }catch(e:Exception){ Toast.makeText(requireContext(),"下载失败",Toast.LENGTH_SHORT).show() } }
  f<Button>(R.id.btn_web_back)?.setOnClickListener{ if(wv.canGoBack()) wv.goBack() }; f<Button>(R.id.btn_web_reload)?.setOnClickListener{ load(true) }; load(false) }
 override fun onHiddenChanged(h:Boolean){ if(!h) reload() }
 override fun reload(){ if(isAdded&&root!=null) load(false) }
 fun handleBack():Boolean{ val w=web?:return false; return if(w.canGoBack()){w.goBack();true}else false }
 private fun load(force:Boolean){ val w=web?:return; val p=ProfileStore.getInstance(requireContext()).getSelected(); if(p==null){ w.loadData("<html><body><p>请先到连接页添加。</p></body></html>","text/html","utf-8"); return }; if(!force&&loaded==p.root()&&w.url!=null)return; loaded=p.root(); if(force&&w.url!=null) w.reload() else w.loadUrl(p.root()) }
 override fun onDestroyView(){ web?.destroy(); web=null; root=null; super.onDestroyView() }
}
