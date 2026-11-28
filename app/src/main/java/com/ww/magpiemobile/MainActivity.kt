package com.ww.magpiemobile

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * v2 导航：懒创建——任何 Fragment 都只在它的标签第一次被点开时才创建，
 *同一时刻容器里只有一个 Fragment（replace）。v1 在启动时一次性实例化全部
 * Fragment（含 WebView），任一初始化异常都会让 App 启动即闪退，v2 杜绝此事。
 *
 * 底部 5 个标签：概览 / 供应商 / 路由组 / 对话 / 更多
 * （BottomNavigationView 硬上限就是 5 项，v0.2.0 放了 6 项导致启动即崩，0.2.1 修正。）
 * 「更多」页内再进入：用量 / 网关Key / 模型 / 全功能 / 连接（仍高亮「更多」标签）。
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private val TAB_TAGS = listOf("overview", "providers", "groups", "chat", "more")
        private val TAB_TITLES = listOf("概览", "供应商", "路由组", "对话", "更多")
        private val SUB_TITLES = mapOf(
            "usage" to "用量",
            "keys" to "网关 Key",
            "models" to "模型",
            "web" to "全功能（官方 Web UI）",
            "conn" to "连接"
        )
    }

    private val menuIds = intArrayOf(
        R.id.nav_overview, R.id.nav_providers, R.id.nav_groups,
        R.id.nav_chat, R.id.nav_more
    )

    private val fragments = mutableMapOf<String, Fragment>()
    private var currentTag = "overview"
    private var currentTab = 0
    private var syncingNav = false
    private lateinit var nav: BottomNavigationView
    private lateinit var toolbar: Toolbar

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        try {
            setContentView(R.layout.activity_main)
            toolbar = findViewById(R.id.toolbar)
            setSupportActionBar(toolbar)
            nav = findViewById(R.id.bottom_nav)

            val startTab = s?.getInt("tab", 0) ?: 0
            val startTag = s?.getString("tag") ?: TAB_TAGS.getOrElse(startTab) { "overview" }
            showPage(startTag, tabOf(startTag), restore = s != null)

            nav.setOnItemSelectedListener { item ->
                if (syncingNav) return@setOnItemSelectedListener true
                val i = menuIds.indexOf(item.itemId)
                if (i >= 0) {
                    showPage(TAB_TAGS[i], i, restore = false)
                    true
                } else false
            }

            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // 子页先回「更多」根页
                    if (SUB_TITLES.containsKey(currentTag)) {
                        showPage("more", 4, restore = false)
                        return
                    }
                    val wf = fragments["web"] as? WebFragment
                    if (currentTag == "web" && wf?.handleBack() == true) return
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            })
        } catch (e: Exception) {
            // 启动期异常不静默死：交给全局崩溃页展示堆栈
            throw RuntimeException("MainActivity 启动失败", e)
        }
    }

    override fun onSaveInstanceState(o: Bundle) {
        super.onSaveInstanceState(o)
        o.putInt("tab", currentTab)
        o.putString("tag", currentTag)
    }

    private fun tabOf(tag: String): Int {
        val i = TAB_TAGS.indexOf(tag)
        return if (i >= 0) i else 4 // 子页归「更多」
    }

    private fun createFragment(tag: String): Fragment {
        return when (tag) {
            "overview" -> OverviewFragment()
            "providers" -> ProvidersFragment()
            "groups" -> GroupsFragment()
            "chat" -> ChatFragment()
            "usage" -> UsageFragment()
            "more" -> MoreFragment()
            "keys" -> KeysFragment()
            "models" -> ModelsFragment()
            "web" -> WebFragment()
            "conn" -> ConnectionFragment()
            else -> OverviewFragment()
        }
    }

    fun showSub(tag: String) {
        showPage(tag, 4, restore = false)
    }

    fun showPage(tag: String, tab: Int, restore: Boolean) {
        currentTag = tag
        currentTab = tab
        var f = fragments[tag]
        if (f == null) {
            f = supportFragmentManager.findFragmentByTag(tag) ?: createFragment(tag)
            fragments[tag] = f
        }
        val cur = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (cur !== f) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, f, tag)
                .commit()
        } else if (!restore) {
            (f as? Reloadable)?.reload()
        }
        toolbar.title = TAB_TITLES.getOrNull(tab)?.takeIf { TAB_TAGS.getOrNull(tab) == tag }
            ?: SUB_TITLES[tag] ?: TAB_TITLES.getOrElse(tab) { "Magpie" }
        if (nav.selectedItemId != menuIds[tab]) {
            syncingNav = true
            try {
                nav.selectedItemId = menuIds[tab]
            } finally {
                syncingNav = false
            }
        }
    }
}
