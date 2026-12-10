package com.israadev.nuxlauncher

import android.app.Application
import android.util.Log
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.lang.NuxLanguageManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.activities.ErrorActivity
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import org.lwjgl.glfw.CallbackBridge

class NuxApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        CallbackBridge.sContext = this
        ZLNativeInvoker.appContext = this
        SettingsManager.init(this)
        NuxLanguageManager.init(this)
        AccountManager.init(this)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e("NuxApplication", "Uncaught exception on thread ${thread.name}", throwable)
                CrashManager.recordLauncherCrash(this, throwable)
                ErrorActivity.showLauncherCrash(this, throwable)
            } catch (e: Exception) {
                Log.e("NuxApplication", "Failed to dispatch crash activity", e)
                defaultHandler?.uncaughtException(thread, throwable)
            }

            android.os.Process.killProcess(android.os.Process.myPid())
            System.exit(10)
        }
    }
}
