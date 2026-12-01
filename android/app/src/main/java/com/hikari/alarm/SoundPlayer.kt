package com.hikari.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object SoundPlayer {
    /**
     * Membuat MediaPlayer siap putar. Memakai file pilihan user; kalau file hilang atau
     * rusak, jatuh ke nada alarm bawaan HP. Mengembalikan null jika semuanya gagal.
     */
    fun create(ctx: Context, uriString: String?, loop: Boolean): MediaPlayer? {
        val candidates = listOfNotNull(
            uriString?.let { Uri.parse(it) },
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        )
        for (uri in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                mp.setDataSource(ctx, uri)
                mp.isLooping = loop
                mp.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
                mp.prepare()
                return mp
            } catch (e: Exception) {
                try { mp.release() } catch (_: Exception) {}
            }
        }
        return null
    }
}

/** Pemutar singkat untuk tombol "Coba bunyikan" di editor. */
class SoundPreview(private val ctx: Context) {
    private var mp: MediaPlayer? = null
    var playing by mutableStateOf(false)
        private set

    fun toggle(uri: String?) {
        if (playing) {
            stop()
            return
        }
        val p = SoundPlayer.create(ctx, uri, false) ?: return
        mp = p
        p.setOnCompletionListener { stop() }
        p.start()
        playing = true
    }

    fun stop() {
        mp?.let {
            try { it.stop() } catch (_: Exception) {}
            try { it.release() } catch (_: Exception) {}
        }
        mp = null
        playing = false
    }
}
