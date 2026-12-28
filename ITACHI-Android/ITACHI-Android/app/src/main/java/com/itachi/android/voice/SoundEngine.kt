package com.itachi.android.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.itachi.android.R
import com.itachi.android.core.SettingsStore

/**
 * Plays ITACHI's original synthesized sound cues from res/raw.
 * Short UI cues use SoundPool for zero-latency playback; longer ambient cues use MediaPlayer.
 */
class SoundEngine(private val context: Context, private val settings: SettingsStore) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundMap: Map<String, Int> = mapOf(
        "activate" to R.raw.snd_activate,
        "cursor" to R.raw.snd_cursor,
        "dismiss" to R.raw.snd_dismiss,
        "done" to R.raw.snd_done,
        "listen" to R.raw.snd_listen,
        "panel" to R.raw.snd_panel,
        "relax" to R.raw.snd_relax,
        "research" to R.raw.snd_research,
        "reveal" to R.raw.snd_reveal,
        "shift" to R.raw.snd_shift,
        "task" to R.raw.snd_task,
        "tick" to R.raw.snd_tick,
        "wake" to R.raw.snd_wake,
        "warn" to R.raw.snd_warning
    )

    private val longMap: Map<String, Int> = mapOf(
        "startup" to R.raw.snd_startup,
        "advanced" to R.raw.snd_advanced,
        "shutdown" to R.raw.snd_shutdown,
        "lattice" to R.raw.snd_lattice
    )

    private val loadedIds = mutableMapOf<String, Int>()
    private var mediaPlayer: MediaPlayer? = null

    init {
        soundMap.forEach { (name, resId) ->
            runCatching { loadedIds[name] = pool.load(context, resId, 1) }
        }
    }

    fun play(name: String, volume: Float = 0.65f) {
        if (!settings.flag("sound.enabled", default = true)) return
        val longRes = longMap[name]
        if (longRes != null) {
            playLong(longRes, volume)
            return
        }
        val sid = loadedIds[name] ?: return
        runCatching {
            pool.play(sid, volume, volume, 1, 0, 1f)
        }
    }

    private fun playLong(resId: Int, volume: Float) {
        runCatching {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer.create(context, resId)?.apply {
                setVolume(volume, volume)
                setOnCompletionListener {
                    it.release()
                    if (mediaPlayer === it) mediaPlayer = null
                }
                start()
            }
        }
    }

    fun release() {
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { pool.release() }
    }
}
