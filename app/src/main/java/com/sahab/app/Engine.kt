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

data class Meta(val title: String, val thumb: String?, val duration: Int, val heights: List<Int>)

object Engine {
    suspend fun fetch(url: String): Meta = withContext(Dispatchers.IO) {
        val req = YoutubeDLRequest(url).apply { addOption("--no-playlist") }
        val info = YoutubeDL.getInstance().getInfo(req)
        val hs = info.formats?.map { it.height }?.filter { it > 0 }?.distinct()?.sortedDescending() ?: emptyList()
        Meta(info.title ?: "video", info.thumbnail, info.duration, hs)
    }

    /** يحمّل ثم يحفظ في مجلد التحميلات (Download/Sahab) ويرجع اسم الملف */
    suspend fun download(
        ctx: Context, url: String, audio: Boolean, height: Int, audioFmt: String,
        onProgress: (Float) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val tmp = File(ctx.cacheDir, "dl").apply { deleteRecursively(); mkdirs() }
        val req = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("-o", tmp.absolutePath + "/%(title).70s.%(ext)s")
            if (audio) {
                addOption("-f", "ba/b"); addOption("-x"); addOption("--audio-format", audioFmt)
            } else {
                val h = if (height > 0) "[height<=$height]" else ""
                addOption("-f", "bv*$h+ba/b$h/b")
                addOption("-S", "vcodec:h264,acodec:m4a")
                addOption("--merge-output-format", "mp4")
            }
        }
        YoutubeDL.getInstance().execute(req, "sahab") { p, _, _ -> onProgress((p / 100f).coerceIn(0f, 1f)) }
        val f = tmp.listFiles()?.firstOrNull() ?: error("لم يتم إنشاء الملف")
        save(ctx, f)
        f.name
    }

    private fun save(ctx: Context, f: File) {
        val mime = when (f.extension.lowercase()) {
            "mp4" -> "video/mp4"; "webm" -> "video/webm"; "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"; else -> "application/octet-stream"
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Sahab")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
        } else {
            val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Sahab").apply { mkdirs() }
            val out = File(d, f.name); f.copyTo(out, true)
            MediaScannerConnection.scanFile(ctx, arrayOf(out.absolutePath), null, null)
        }
        f.delete()
    }
}
