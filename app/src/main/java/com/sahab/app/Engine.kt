package com.sahab.app

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** خيار جودة حقيقي موجود فعلاً في الفيديو. q = 0 يعني "أفضل جودة" */
data class QOpt(val q: Int, val formatId: String, val needsAudio: Boolean)

data class Meta(val title: String, val thumb: String?, val duration: Int, val options: List<QOpt>)

object Engine {
    private val BUCKETS = listOf(4320, 2160, 1440, 1080, 720, 480, 360)

    /** يحوّل أبعاد الفيديو إلى جودة قياسية (360 فما فوق). يدعم الفيديو العمودي (تيك توك) */
    private fun bucket(w: Int?, h: Int?): Int {
        val ww = w ?: 0
        val hh = h ?: 0
        val q = if (ww > 0 && hh > 0) minOf(ww, hh) else hh
        return BUCKETS.firstOrNull { q >= it * 0.93 } ?: 0
    }

    suspend fun fetch(url: String): Meta = withContext(Dispatchers.IO) {
        val req = YoutubeDLRequest(url).apply { addOption("--no-playlist") }
        val info = YoutubeDL.getInstance().getInfo(req)
        val best = HashMap<Int, Triple<Long, String, Boolean>>()
        info.formats?.forEach { f ->
            val vc = f.vcodec
            if (vc == null || vc == "none" || f.ext == "mhtml") return@forEach
            val id = f.formatId ?: return@forEach
            val b = bucket(f.width, f.height)
            if (b == 0) return@forEach
            val tbr = (f.tbr as Number?)?.toLong() ?: 0L
            val score = (if (vc.startsWith("avc1")) 1_000_000L else 0L) +
                (if (f.ext == "mp4") 100_000L else 0L) + tbr
            val cur = best[b]
            if (cur == null || score > cur.first) best[b] = Triple(score, id, f.acodec == "none")
        }
        var opts = best.entries.sortedByDescending { it.key }
            .map { QOpt(it.key, it.value.second, it.value.third) }
        if (opts.isEmpty()) opts = listOf(QOpt(0, "", true))
        Meta(info.title ?: "video", info.thumbnail, info.duration, opts)
    }

    /** ينفّذ التحميل في مجلد مؤقت دائم (للاستئناف) ثم يحفظ في Download/Sahab ويرجع (اسم الملف، uri) */
    suspend fun download(ctx: Context, d: DlItem, onProgress: (Float) -> Unit): Pair<String, String?> =
        withContext(Dispatchers.IO) {
            val dir = File(ctx.filesDir, "dl/" + d.id).apply { mkdirs() }
            val q = d.quality
            val req = YoutubeDLRequest(d.url).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--continue")
                val suffix = if (!d.audio && q > 0) "_" + q + "p" else ""
                addOption("-o", dir.absolutePath + "/%(title).60s" + suffix + ".%(ext)s")
                if (d.audio) {
                    addOption("-f", "ba/b")
                    addOption("-x")
                    addOption("--audio-format", d.audioFmt)
                    addOption("--audio-quality", "0")
                } else {
                    val fid = d.formatId
                    if (fid != null) {
                        if (d.needsAudio) addOption("-f", fid + "+ba[ext=m4a]/" + fid + "+ba/" + fid)
                        else addOption("-f", fid)
                    } else {
                        addOption("-f", "bv*+ba/b")
                        addOption("-S", "vcodec:h264,acodec:m4a")
                    }
                    addOption("--merge-output-format", "mp4")
                }
            }
            YoutubeDL.getInstance().execute(req, d.id) { p, _, _ -> onProgress((p / 100f).coerceIn(0f, 1f)) }
            val exts = setOf("mp4", "mp3", "m4a", "webm", "mkv", "opus", "aac")
            val f = dir.listFiles()?.filter { it.isFile && it.extension.lowercase() in exts }
                ?.maxByOrNull { it.length() } ?: error("لم يتم إنشاء الملف")
            val uri = save(ctx, f)
            dir.deleteRecursively()
            Pair(f.name, uri)
        }

    private fun save(ctx: Context, f: File): String? {
        val mime = when (f.extension.lowercase()) {
            "mp4" -> "video/mp4"; "webm" -> "video/webm"; "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"; "m4a" -> "audio/mp4"; "opus" -> "audio/ogg"; "aac" -> "audio/aac"
            else -> "application/octet-stream"
        }
        var result: String? = null
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Sahab")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
            result = uri.toString()
        } else {
            val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Sahab").apply { mkdirs() }
            val out = File(d, f.name)
            f.copyTo(out, true)
            MediaScannerConnection.scanFile(ctx, arrayOf(out.absolutePath), null, null)
        }
        f.delete()
        return result
    }
}
