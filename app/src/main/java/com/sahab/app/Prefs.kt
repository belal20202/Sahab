package com.sahab.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Prefs {
    private lateinit var sp: SharedPreferences
    var dark by mutableStateOf(true)
    var sound by mutableStateOf(true)
    var audioDefault by mutableStateOf(false)
    var audioFmt by mutableStateOf("mp3")
    var maxH by mutableStateOf(0) // 0 = أعلى جودة
    fun load(c: Context) {
        sp = c.getSharedPreferences("sahab", Context.MODE_PRIVATE)
        dark = sp.getBoolean("dark", true)
        sound = sp.getBoolean("sound", true)
        audioDefault = sp.getBoolean("audio", false)
        audioFmt = sp.getString("afmt", "mp3") ?: "mp3"
        maxH = sp.getInt("maxH", 0)
    }
    fun save() {
        sp.edit().putBoolean("dark", dark).putBoolean("sound", sound).putBoolean("audio", audioDefault)
            .putString("afmt", audioFmt).putInt("maxH", maxH).apply()
    }
}
