package com.sahab.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** نغمة "تم التحميل": ثلاث نغمات صاعدة ناعمة تُولَّد برمجياً (بدون ملفات صوت) */
object Chime {
    fun play() {
        thread {
            try {
                val sr = 44100
                val total = (sr * 1.3).toInt()
                val buf = ShortArray(total)
                val notes = listOf(659.25 to 0.0, 830.61 to 0.14, 987.77 to 0.28, 1318.5 to 0.42)
                for ((freq, start) in notes) {
                    val s0 = (start * sr).toInt()
                    val len = (0.7 * sr).toInt()
                    for (i in 0 until len) {
                        if (s0 + i >= total) break
                        val t = i.toDouble() / sr
                        val env = exp(-4.5 * t) * (1.0 - exp(-250.0 * t))
                        val v = (sin(2 * PI * freq * t) + 0.25 * sin(4 * PI * freq * t)) * env * 0.30
                        val mixed = buf[s0 + i] + (v * Short.MAX_VALUE).toInt()
                        buf[s0 + i] = mixed.coerceIn(-32768, 32767).toShort()
                    }
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(total * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, total)
                track.play()
                Thread.sleep(1500)
                track.release()
            } catch (e: Exception) {
                // تجاهل أي خطأ صوتي
            }
        }
    }
}
