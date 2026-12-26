package Com.Dovnix.Belal

import android.app.*
import android.content.*
import android.net.*
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.*
import org.json.*
import java.io.File
import java.util.concurrent.*

object Store {
    private var items = JSONArray()
    private var ctx: Context? = null
    private fun all() = (0 until items.length()).map { items.getJSONObject(it) }
    @Synchronized fun load(c: Context) {
        if (ctx != null) return
        ctx = c.applicationContext
        items = JSONArray(c.getSharedPreferences("s", 0).getString("items", "[]"))
        all().filter { it.getString("state") in listOf("run", "wait") }.forEach { it.put("state", "pause") }
    }
    @Synchronized fun save() { ctx?.getSharedPreferences("s", 0)?.edit()?.putString("items", items.toString())?.apply() }
    @Synchronized fun json() = items.toString()
    @Synchronized fun get(id: String): JSONObject? = all().find { it.getString("id") == id }
    @Synchronized fun add(url: String, audio: Boolean, q: Int): String {
        val id = System.currentTimeMillis().toString()
        items.put(JSONObject().put("id", id).put("url", url).put("audio", audio).put("q", q)
            .put("pct", 0).put("state", "wait").put("name", url))
        save()
        return id
    }
    @Synchronized fun set(id: String, k: String, v: Any) { get(id)?.put(k, v) }
    @Synchronized fun remove(id: String) = keep { it.getString("id") != id }
    @Synchronized fun clear() = keep { it.getString("state") in listOf("run", "wait", "pause") }
    private fun keep(f: (JSONObject) -> Boolean) { items = JSONArray(all().filter(f)); save() }
}

object Engine {
    private var ready = false
    @Synchronized fun init(c: Context) {
        if (ready) return
        YoutubeDL.getInstance().init(c)
        FFmpeg.getInstance().init(c)
        try { YoutubeDL.getInstance().updateYoutubeDL(c, YoutubeDL.UpdateChannel.STABLE) } catch (_: Exception) {}
        ready = true
    }
}

class Dl : Service() {
    private val pool = Executors.newFixedThreadPool(2)
    private val busy = ConcurrentHashMap.newKeySet<String>()
    private val nm get() = getSystemService(NotificationManager::class.java)
    private val prefs get() = getSharedPreferences("s", 0)
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        Store.load(this)
        nm.createNotificationChannel(NotificationChannel("d", "Dovnix", NotificationManager.IMPORTANCE_LOW))
    }
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(1, base("Dovnix").setOngoing(true).build())
        val id = i?.getStringExtra("id") ?: ""
        val a = i?.action ?: ""
        if (Store.get(id) != null) {
            if ((a == "add" || a == "resume") && busy.add(id)) {
                Store.set(id, "state", "wait")
                pool.execute { work(id); busy.remove(id); idle() }
            } else if (a == "pause" || a == "cancel") {
                Store.set(id, "state", a)
                YoutubeDL.getInstance().destroyProcessById(id)
                if (a == "cancel") File(filesDir, id).deleteRecursively()
                note(id)
            }
        }
        Store.save()
        idle()
        return START_NOT_STICKY
    }
    private fun idle() { if (busy.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() } }
    private fun onWifi(): Boolean {
        val c = getSystemService(ConnectivityManager::class.java)
        return c.getNetworkCapabilities(c.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }
    private fun work(id: String) {
        val o = Store.get(id) ?: return
        if (o.getString("state") != "wait") return
        val dir = File(filesDir, id).apply { mkdirs() }
        try {
            if (prefs.getBoolean("wifi", false) && !onWifi()) throw Exception("wifi")
            Engine.init(applicationContext)
            if (o.getString("state") != "wait") return
            Store.set(id, "state", "run")
            val r = YoutubeDLRequest(o.getString("url"))
            r.addOption("--no-playlist")
            r.addOption("-o", "${dir.path}/%(title).60B.%(ext)s")
            if (o.getBoolean("audio")) { r.addOption("-x"); r.addOption("--audio-format", "mp3") }
            else {
                r.addOption("-f", "bv*[vcodec^=avc]+ba[ext=m4a]/b[vcodec^=avc]/b[format_id=hd]/b[format_id=sd]/bv*+ba/b")
                r.addOption("-S", "res:${o.getInt("q")},vcodec:h264,acodec:aac")
                r.addOption("--merge-output-format", "mp4")
                r.addOption("--remux-video", "mp4")
            }
            var last = 0L
            YoutubeDL.getInstance().execute(r, id) { p, _, _ ->
                if (p >= 0 && System.currentTimeMillis() - last > 800) {
                    last = System.currentTimeMillis()
                    Store.set(id, "pct", p.toInt()); note(id)
                }
            }
            if (o.getString("state") != "run") return
            dir.listFiles()?.forEach { Store.set(id, "uri", publish(it).toString()); Store.set(id, "name", it.name) }
            dir.deleteRecursively()
            Store.set(id, "pct", 100); Store.set(id, "state", "done")
        } catch (e: Exception) {
            if (o.getString("state") !in listOf("run", "wait")) return
            Store.set(id, "state", "error")
        }
        Store.save(); note(id)
    }
    private fun publish(f: File): Uri {
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, f.name)
            put(MediaStore.Downloads.MIME_TYPE, MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension) ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/Dovnix")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
        contentResolver.openOutputStream(u)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
        contentResolver.update(u, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        return u
    }
    private fun base(t: String) = Notification.Builder(this, "d")
        .setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(t).setOnlyAlertOnce(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, Main::class.java), PendingIntent.FLAG_IMMUTABLE))
    private fun action(label: String, a: String, id: String) = Notification.Action.Builder(null, label,
        PendingIntent.getForegroundService(this, (a + id).hashCode(),
            Intent(this, Dl::class.java).setAction(a).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE)).build()
    private fun note(id: String) {
        val o = Store.get(id) ?: return
        val st = o.getString("state")
        if (st == "cancel") { nm.cancel(id.hashCode()); return }
        val t = when (prefs.getString("lang", "ar")) {
            "en" -> listOf("Pause", "Resume", "Cancel")
            "ku" -> listOf("وەستان", "بەردەوامبوون", "هەڵوەشاندنەوە")
            else -> listOf("إيقاف", "استئناف", "إلغاء")
        }
        val pct = o.getInt("pct")
        val b = base("Dovnix $pct%")
        if (st == "run") b.setProgress(100, pct, false).setOngoing(true).addAction(action(t[0], "pause", id))
        if (st == "pause" || st == "error") b.addAction(action(t[1], "resume", id))
        if (st != "done") b.addAction(action(t[2], "cancel", id))
        else b.setContentTitle("✓ " + o.getString("name"))
        nm.notify(id.hashCode(), b.build())
    }
}
