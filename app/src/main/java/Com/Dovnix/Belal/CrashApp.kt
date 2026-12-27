package Com.Dovnix.Belal

import android.app.Application
import android.content.ContentValues
import android.provider.MediaStore
import android.util.Log

class CrashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val v = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "dovnix_crash_${System.currentTimeMillis()}.txt")
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                }
                contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)?.let { u ->
                    contentResolver.openOutputStream(u)?.use { it.write(Log.getStackTraceString(e).toByteArray()) }
                }
            } catch (_: Exception) {}
            old?.uncaughtException(t, e)
        }
    }
}
