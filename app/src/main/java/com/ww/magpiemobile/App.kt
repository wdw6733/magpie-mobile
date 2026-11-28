package com.ww.magpiemobile

import android.app.Application
import android.content.Intent
import android.os.Process

/**
 * 全局未捕获异常处理：不让 App 无声闪退，而是打开 CrashActivity
 * 把完整堆栈显示出来（可复制），方便截图诊断。
 */
class App : Application() {

    companion object {
        @Volatile
        var handlingCrash = false
    }

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            if (handlingCrash) {
                // 崩溃页自己再崩时，直接交给系统默认处理，避免死循环
                previous?.uncaughtException(thread, e)
                return@setDefaultUncaughtExceptionHandler
            }
            handlingCrash = true
            try {
                val intent = Intent(this, CrashActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                intent.putExtra(CrashActivity.EXTRA_TRACE, e.traceText())
                startActivity(intent)
            } catch (inner: Exception) {
                previous?.uncaughtException(thread, e)
            }
            try {
                Process.killProcess(Process.myPid())
            } catch (ignored: Exception) {
            }
        }
    }
}
