package com.movtery.zalithlauncher.bridge

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.Keep

@Keep
object ZLNativeInvoker {
    @JvmStatic
    var onExitCallback: ((exitCode: Int, isSignal: Boolean) -> Unit)? = null

    @JvmStatic
    var appContext: Context? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    @Keep
    @JvmStatic
    fun jvmExit(exitCode: Int, isSignal: Boolean) {
        onExitCallback?.invoke(exitCode, isSignal)
    }

    @Keep
    @JvmStatic
    fun openLink(link: String) {
        appContext?.let { context ->
            mainHandler.post {
                try {
                    val uri = Uri.parse(link)
                    if (!uri.scheme.equals("https", ignoreCase = true) &&
                        !uri.scheme.equals("http", ignoreCase = true)
                    ) {
                        return@post
                    }
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(context, "Failed to open link", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @Keep
    @JvmStatic
    fun querySystemClipboard() {
        appContext?.let { context ->
            mainHandler.post {
                try {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                    ZLBridge.clipboardReceived(clipText, "text/plain")
                } catch (_: Exception) {
                    ZLBridge.clipboardReceived(null, null)
                }
            }
        } ?: ZLBridge.clipboardReceived(null, null)
    }

    @Keep
    @JvmStatic
    fun putClipboardData(data: String, mimeType: String) {
        appContext?.let { context ->
            mainHandler.post {
                try {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = if (mimeType.equals("text/html", ignoreCase = true)) {
                        ClipData.newHtmlText("NUX Launcher", data, data)
                    } else {
                        ClipData.newPlainText("NUX Launcher", data)
                    }
                    clipboard?.setPrimaryClip(clip)
                } catch (_: Exception) {
                    // Clipboard access is best-effort and must not crash the launcher.
                }
            }
        }
    }
}
