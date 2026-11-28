package com.ww.magpiemobile

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment

/**
 * 全功能页：官方 Web UI。本 Fragment 只在「更多 → 全功能」第一次打开时才被
 * MainActivity 创建，所以 WebView 也只在那时才实例化，不拖累启动。
 */
class WebFragment : Fragment(), Reloadable {

    private var root: View? = null
    private var web: WebView? = null
    private var loaded: String? = null

    private fun <T : View> f(id: Int): T? = root?.findViewById(id)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val v = i.inflate(R.layout.fragment_web, c, false)
        root = v
        return v
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        super.onViewCreated(v, s)
        try {
            val wv = f<WebView>(R.id.webview) ?: return
            web = wv
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.settings.useWideViewPort = true
            wv.settings.loadWithOverviewMode = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
            wv.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                    val u = req.url.toString()
                    return !(u.startsWith("http://") || u.startsWith("https://"))
                }
            }
            wv.webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, p: Int) {
                    val bar = f<ProgressBar>(R.id.progress_web) ?: return
                    bar.progress = p
                    bar.visibility = if (p >= 100) View.GONE else View.VISIBLE
                }
            }
            wv.setDownloadListener { url, _, contentDisposition, _, _ ->
                try {
                    val req = DownloadManager.Request(Uri.parse(url))
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    val name = URLUtil.guessFileName(url, contentDisposition, null)
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                    (requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                    Toast.makeText(requireContext(), "开始下载: " + name, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "下载失败", Toast.LENGTH_SHORT).show()
                }
            }
            f<Button>(R.id.btn_web_back)?.setOnClickListener { if (wv.canGoBack()) wv.goBack() }
            f<Button>(R.id.btn_web_reload)?.setOnClickListener { load(true) }
            load(false)
        } catch (e: Exception) {
            f<TextView>(R.id.text_web_hint)?.text = "Web 页初始化出错：\n" + e.traceText()
        }
    }

    override fun reload() {
        if (isAdded && root != null) {
            try {
                load(false)
            } catch (e: Exception) {
            }
        }
    }

    fun handleBack(): Boolean {
        val w = web ?: return false
        return if (w.canGoBack()) {
            w.goBack()
            true
        } else false
    }

    private fun load(force: Boolean) {
        val w = web ?: return
        val p = try {
            ProfileStore.getInstance(requireContext()).getSelected()
        } catch (e: Exception) {
            null
        }
        if (p == null) {
            w.loadData("<html><body><p>请先到「更多 → 连接」添加连接。</p></body></html>", "text/html", "utf-8")
            return
        }
        if (!force && loaded == p.root() && w.url != null) return
        loaded = p.root()
        if (force && w.url != null) w.reload() else w.loadUrl(p.root())
    }

    override fun onDestroyView() {
        try {
            web?.destroy()
        } catch (e: Exception) {
        }
        web = null
        root = null
        super.onDestroyView()
    }
}
