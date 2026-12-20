package com.sahab.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlin.concurrent.thread

class SahabApp : Application() {
    companion object {
        var ready by mutableStateOf(false)
        var failed by mutableStateOf(false)
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.load(this)
        Notif.ensure(this)
        Dl.init(this)
        thread {
            try {
                YoutubeDL.getInstance().init(this)
                FFmpeg.getInstance().init(this)
                ready = true
            } catch (e: Exception) {
                failed = true
                ready = true
            }
        }
    }
}
