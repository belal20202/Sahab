package com.sahab.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class St { QUEUED, RUNNING, PAUSED, DONE, FAILED }

class DlItem(
    val id: String,
    val url: String,
    val title: String,
    val thumb: String?,
    val audio: Boolean,
    val quality: Int,
    val formatId: String?,
    val needsAudio: Boolean,
    val audioFmt: String
) {
    var state by mutableStateOf(St.QUEUED)
    var progress by mutableStateOf(0f)
    var fileName by mutableStateOf("")
    var uri by mutableStateOf<String?>(null)
    var error by mutableStateOf("")
    @Volatile var userStop = false
}

/** مركز التحميلات: قائمة دائمة + طابور + إيقاف مؤقت/استئناف */
object Dl {
    val items = mutableStateListOf<DlItem>()
    private lateinit var app: Application
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val active = HashSet<String>()
    private var lastNotif = 0L

    fun init(a: Application) {
        app = a
        load()
    }

    private fun prefs() = app.getSharedPreferences("sahab_dl", Context.MODE_PRIVATE)

    fun save() {
        val arr = JSONArray()
        for (d in items.toList()) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("url", d.url)
            o.put("title", d.title)
            o.put("thumb", d.thumb ?: "")
            o.put("audio", d.audio)
            o.put("q", d.quality)
            o.put("fid", d.formatId ?: "")
            o.put("na", d.needsAudio)
            o.put("afmt", d.audioFmt)
            o.put("st", d.state.name)
            o.put("p", d.progress.toDouble())
            o.put("file", d.fileName)
            o.put("uri", d.uri ?: "")
            arr.put(o)
        }
        prefs().edit().putString("items", arr.toString()).commit()
    }

    private fun load() {
        try {
            val arr = JSONArray(prefs().getString("items", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val d = DlItem(
                    o.getString("id"), o.getString("url"), o.getString("title"),
                    o.optString("thumb").takeIf { it.isNotEmpty() },
                    o.getBoolean("audio"), o.getInt("q"),
                    o.optString("fid").takeIf { it.isNotEmpty() },
                    o.optBoolean("na", true), o.getString("afmt")
                )
                d.state = try { St.valueOf(o.getString("st")) } catch (e: Exception) { St.FAILED }
                // أي تحميل كان جارياً عند إغلاق التطبيق يصبح "متوقف مؤقتاً"
                if (d.state == St.RUNNING || d.state == St.QUEUED) d.state = St.PAUSED
                d.progress = o.optDouble("p", 0.0).toFloat()
                d.fileName = o.optString("file")
                d.uri = o.optString("uri").takeIf { it.isNotEmpty() }
                items.add(d)
            }
        } catch (e: Exception) {
            // بيانات تالفة: نبدأ بقائمة فارغة
        }
    }

    fun add(m: Meta, url: String, audio: Boolean, opt: QOpt?, afmt: String) {
        val fid = if (audio) null else opt?.formatId?.takeIf { it.isNotEmpty() }
        val d = DlItem(
            UUID.randomUUID().toString(), url, m.title, m.thumb, audio,
            if (audio) 0 else (opt?.q ?: 0), fid, opt?.needsAudio ?: true, afmt
        )
        items.add(0, d)
        save()
        pump()
    }

    @Synchronized
    fun pump() {
        if (items.any { it.state == St.RUNNING }) return
        val next = items.lastOrNull { it.state == St.QUEUED && it.id !in active }
        if (next == null) {
            idleCheck()
            return
        }
        active.add(next.id)
        startService()
        next.userStop = false
        next.error = ""
        next.state = St.RUNNING
        save()
        scope.launch { runItem(next) }
    }

    private suspend fun runItem(d: DlItem) {
        try {
            val r = Engine.download(app, d) { p ->
                d.progress = p
                tick(d)
            }
            d.fileName = r.first
            d.uri = r.second
            d.progress = 1f
            d.state = St.DONE
            Notif.done(app, d)
            if (Prefs.sound) Chime.play()
        } catch (e: Exception) {
            if (!d.userStop) {
                d.state = St.FAILED
                d.error = e.message?.take(160) ?: "خطأ غير معروف"
            }
        } finally {
            synchronized(this) { active.remove(d.id) }
            save()
            pump()
        }
    }

    private fun tick(d: DlItem) {
        val now = System.currentTimeMillis()
        if (now - lastNotif < 800) return
        lastNotif = now
        Notif.progress(app, d)
    }

    fun pause(d: DlItem) {
        when (d.state) {
            St.RUNNING -> {
                d.userStop = true
                d.state = St.PAUSED
                try { YoutubeDL.getInstance().destroyProcessById(d.id) } catch (e: Exception) { }
                save()
            }
            St.QUEUED -> {
                d.state = St.PAUSED
                save()
            }
            else -> {}
        }
    }

    fun resume(d: DlItem) {
        if (d.state == St.PAUSED || d.state == St.FAILED) {
            d.state = St.QUEUED
            save()
            pump()
        }
    }

    fun remove(d: DlItem) {
        if (d.state == St.RUNNING) {
            d.userStop = true
            try { YoutubeDL.getInstance().destroyProcessById(d.id) } catch (e: Exception) { }
        }
        items.remove(d)
        if (d.state != St.DONE) File(app.filesDir, "dl/" + d.id).deleteRecursively()
        save()
    }

    fun clearDone() {
        items.removeAll { it.state == St.DONE }
        save()
    }

    fun pauseAll() {
        for (d in items.toList()) pause(d)
    }

    fun hasActive(): Boolean = items.any { it.state == St.RUNNING || it.state == St.QUEUED }

    private fun startService() {
        try {
            ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        } catch (e: Exception) { }
    }

    private fun idleCheck() {
        if (!hasActive()) {
            try { app.stopService(Intent(app, DownloadService::class.java)) } catch (e: Exception) { }
        }
    }
}

/** خدمة في المقدمة: تُبقي التحميل شغّالاً عند مغادرة التطبيق مؤقتاً وتُظهر الإشعار أعلى الشاشة */
class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notif.ensure(this)
        val n = Notif.build(this, "سحاب • جاري التحميل", "يتم تجهيز التحميل...", -1f)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, n)
        }
        return START_NOT_STICKY
    }

    /** عند إغلاق التطبيق (سحبه من التطبيقات الأخيرة) يتوقف التحميل مؤقتاً ويُحفظ للاستئناف */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Dl.pauseAll()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}

object Notif {
    private const val CH = "sahab_dl"
    private const val CH_DONE = "sahab_done"

    fun ensure(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val m = c.getSystemService(NotificationManager::class.java)
            m.createNotificationChannel(NotificationChannel(CH, "التحميلات الجارية", NotificationManager.IMPORTANCE_LOW))
            m.createNotificationChannel(NotificationChannel(CH_DONE, "اكتمال التحميل", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun openApp(c: Context): PendingIntent {
        val i = Intent(c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun build(c: Context, title: String, text: String, p: Float): Notification {
        val b = NotificationCompat.Builder(c, CH)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openApp(c))
        if (p >= 0f) b.setProgress(100, (p * 100).toInt(), false) else b.setProgress(0, 0, true)
        return b.build()
    }

    @SuppressLint("MissingPermission")
    private fun post(c: Context, id: Int, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(c).notify(id, n)
    }

    fun progress(c: Context, d: DlItem) {
        val pct = (d.progress * 100).toInt()
        post(c, 1, build(c, "سحاب • جاري التحميل", d.title + " — " + pct + "%", d.progress))
    }

    fun done(c: Context, d: DlItem) {
        val n = NotificationCompat.Builder(c, CH_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("تم التحميل ✓")
            .setContentText(d.title)
            .setAutoCancel(true)
            .setContentIntent(openApp(c))
            .build()
        post(c, 2000 + (d.id.hashCode() and 0xfff), n)
    }
}
