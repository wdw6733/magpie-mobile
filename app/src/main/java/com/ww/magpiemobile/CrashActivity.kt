package com.ww.magpiemobile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** 崩溃展示页：程序化构建界面（不依赖 XML 布局，避免布局问题二次崩溃）。 */
class CrashActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TRACE = "trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.handlingCrash = false
        val trace = intent?.getStringExtra(EXTRA_TRACE) ?: "（没有取到堆栈信息）"

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(32, 32, 32, 32)

        val title = TextView(this)
        title.text = "Magpie 客户端崩溃了"
        title.textSize = 20f
        root.addView(title)

        val hint = TextView(this)
        hint.text = "请把下面这段堆栈截图发给开发者，就能定位是哪一行出的问题。点「复制堆栈」可整段复制；点「重新打开」回到 App。"
        hint.textSize = 14f
        root.addView(hint)

        val body = TextView(this)
        body.text = trace
        body.textSize = 12f
        body.setTextIsSelectable(true)
        val scroll = ScrollView(this)
        scroll.addView(body)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        val copyBtn = Button(this)
        copyBtn.text = "复制堆栈"
        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("crash", trace))
            Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show()
        }
        root.addView(copyBtn)

        val reopenBtn = Button(this)
        reopenBtn.text = "重新打开"
        reopenBtn.setOnClickListener {
            val i = Intent(this, MainActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(i)
            finish()
        }
        root.addView(reopenBtn)

        setContentView(root)
    }
}
