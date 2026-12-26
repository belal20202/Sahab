package Com.Sahab.Belal

import android.app.Activity
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView

class Main : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.load(this)
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.addJavascriptInterface(Bridge(), "app")
        w.loadUrl("file:///android_asset/index.html")
        setContentView(w)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }

    inner class Bridge {
        private val p get() = getSharedPreferences("s", MODE_PRIVATE)
        @JavascriptInterface fun lang(): String = p.getString("lang", "") ?: ""
        @JavascriptInterface fun setLang(l: String) { if (lang() == "") p.edit().putString("lang", l).apply() }
        @JavascriptInterface fun paste(): String =
            getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        @JavascriptInterface fun list(): String = Store.json()
        @JavascriptInterface fun add(url: String, audio: Boolean) = send("add", Store.add(url, audio))
        @JavascriptInterface fun act(a: String, id: String) = send(a, id)
        private fun send(a: String, id: String) {
            startForegroundService(Intent(this@Main, Dl::class.java).setAction(a).putExtra("id", id))
        }
    }
}
