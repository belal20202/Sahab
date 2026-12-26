package Com.Sahab.Belal

import android.app.*
import android.content.ContentValues
import android.content.Intent
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class Dl : Service() {
    private val pool = Executors.newFixedThreadPool(2)
    private val busy = ConcurrentHashMap.newKeySet<String>()
    private var ready = false
    private val nm get() = getSystemService(NotificationManager::class.java)
    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        Store.load(this)
        nm.createNotificationChannel(NotificationChannel("d", "Sahab", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(1, base("سحاب · Sahab").setOngoing(true).build())
        val id = i?.getStringExtra("id") ?: ""
        when (i?.action) {
            "add", "resume" -> if (Store.get(id) != null && busy.add(id)) {
                Store.set(id, "state", "wait")
                pool.execute { run(id); busy.remove(id); idle() }
            }
            "pause", "cancel" -> if (Store.get(id) != null) {
                val st = if (i.action == "pause") "pause" else "cancel"
                Store.set(id, "state", st)
                YoutubeDL.getInstance().destroyProcessById(id)
                if (st == "cancel") File(filesDir, id).deleteRecursively()
                note(id)
            }
        }
        Store.save()
        idle()
        return START_NOT_STICKY
    }

    private fun idle() { if (busy.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() } }

    @Synchronized private fun init() {
        if (ready) return
        YoutubeDL.getInstance().init(applicationContext)
        FFmpeg.getInstance().init(applicationContext)
        try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.STABLE) } catch (_: Exception) {}
        ready = true
    }

    private fun run(id: String) {
        val o = Store.get(id) ?: return
        if (o.getString("state") != "wait") return
        val dir = File(filesDir, id).apply { mkdirs() }
        try {
            init()
            if (o.getString("state") != "wait") return
            Store.set(id, "state", "run")
            val r = YoutubeDLRequest(o.getString("url"))
            r.addOption("--no-playlist")
            r.addOption("-o", "${dir.path}/%(title).60B.%(ext)s")
            if (o.getBoolean("audio")) { r.addOption("-x"); r.addOption("--audio-format", "mp3") }
            else { r.addOption("-S", "res:1080,vcodec:h264,acodec:aac"); r.addOption("--merge-output-format", "mp4") }
            var last = 0L
            YoutubeDL.getInstance().execute(r, id) { p, _, _ ->
                if (p >= 0 && System.currentTimeMillis() - last > 800) {
                    last = System.currentTimeMillis()
                    Store.set(id, "pct", p.toInt()); note(id)
                }
            }
            if (o.getString("state") != "run") return
            dir.listFiles()?.forEach { publish(it); Store.set(id, "name", it.name) }
            dir.deleteRecursively()
            Store.set(id, "pct", 100); Store.set(id, "state", "done")
        } catch (e: Exception) {
            if (o.getString("state") in listOf("run", "wait")) Store.set(id, "state", "error")
        }
        Store.save(); note(id)
    }

    private fun publish(f: File) {
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, f.name)
            put(MediaStore.Downloads.MIME_TYPE, MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension) ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/Sahab")
        }
        val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
        contentResolver.openOutputStream(u)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
    }

    private fun base(t: String) = Notification.Builder(this, "d")
        .setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(t).setOnlyAlertOnce(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, Main::class.java), PendingIntent.FLAG_IMMUTABLE))

    private fun action(label: String, a: String, id: String) = Notification.Action.Builder(null, label,
        PendingIntent.getForegroundService(this, (a + id).hashCode(), Intent(this, Dl::class.java).setAction(a).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE)).build()

    private fun note(id: String) {
        val o = Store.get(id) ?: return
        val n = id.hashCode()
        val st = o.getString("state")
        if (st == "cancel") { nm.cancel(n); return }
        val t = when (getSharedPreferences("s", 0).getString("lang", "ar")) {
            "en" -> listOf("Pause", "Resume", "Cancel")
            "ku" -> listOf("وەستان", "بەردەوامبوون", "هەڵوەشاندنەوە")
            else -> listOf("إيقاف", "استئناف", "إلغاء")
        }
        val pct = o.getInt("pct")
        val b = base("سحاب $pct%")
        if (st == "run") b.setProgress(100, pct, false).setOngoing(true).addAction(action(t[0], "pause", id))
        if (st == "pause" || st == "error") b.addAction(action(t[1], "resume", id))
        if (st != "done") b.addAction(action(t[2], "cancel", id))
        if (st == "done") b.setContentTitle("✓ " + o.getString("name")).setSmallIcon(android.R.drawable.stat_sys_download_done)
        nm.notify(n, b.build())
    }
}
