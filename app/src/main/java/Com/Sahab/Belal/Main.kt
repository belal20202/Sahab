package Com.Sahab.Belal

import android.app.Activity
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject

class Main : Activity() {
    private lateinit var web: WebView
    @Volatile private var shared = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.load(this)
        take(intent)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.addJavascriptInterface(Bridge(), "app")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); take(i) }
    private fun take(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) shared = i.getStringExtra(Intent.EXTRA_TEXT) ?: ""
    }

    inner class Bridge {
        private val p get() = getSharedPreferences("s", MODE_PRIVATE)
        @JavascriptInterface fun get(k: String): String = p.getString(k, "") ?: ""
        @JavascriptInterface fun set(k: String, v: String) {
            if (k == "lang" && get("lang") != "") return
            p.edit().putString(k, v).apply()
        }
        @JavascriptInterface fun shared(): String = shared.also { shared = "" }
        @JavascriptInterface fun paste(): String =
            getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        @JavascriptInterface fun list(): String = Store.json()
        @JavascriptInterface fun add(url: String, audio: Boolean, q: String) = send("add", Store.add(url, audio, q))
        @JavascriptInterface fun act(a: String, id: String) = send(a, id)
        @JavascriptInterface fun remove(id: String) = Store.remove(id)
        @JavascriptInterface fun clear() = Store.clear()

        @JavascriptInterface fun info(url: String) {
            Thread {
                val o = JSONObject().put("url", url)
                try {
                    Engine.init(applicationContext)
                    val v = com.yausername.youtubedl_android.YoutubeDL.getInstance().getInfo(url)
                    o.put("title", v.title ?: "").put("img", v.thumbnail ?: "").put("sec", v.duration)
                        .put("size", if (v.fileSize > 0) v.fileSize else v.fileSizeApproximate)
                } catch (e: Exception) { o.put("err", Engine.reason(e)) }
                runOnUiThread { web.evaluateJavascript("onInfo($o)", null) }
            }.start()
        }

        @JavascriptInterface fun open(id: String, share: Boolean) {
            val o = Store.get(id) ?: return
            val u = Uri.parse(o.optString("uri"))
            val type = contentResolver.getType(u) ?: "*/*"
            val i = if (share) Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, u)
                    else Intent(Intent.ACTION_VIEW).setDataAndType(u, type)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runOnUiThread { try { startActivity(Intent.createChooser(i, null)) } catch (_: Exception) {} }
        }

        private fun send(a: String, id: String) {
            startForegroundService(Intent(this@Main, Dl::class.java).setAction(a).putExtra("id", id))
        }
    }
}
