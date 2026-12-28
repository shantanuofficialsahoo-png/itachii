package com.itachi.android.system

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import com.itachi.android.core.Outcome
import java.net.URLEncoder

/**
 * Android device hands: opens apps, web pages, searches, alarms, timers, dialer, SMS drafts,
 * media playback, volume, flashlight, and system settings.
 */
class DeviceActions(private val context: Context) {

    fun openApp(query: String): Outcome {
        val pm = context.packageManager
        val q = query.trim().lowercase()
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)

        val exact = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase() == q
        }
        val partial = exact ?: apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase()
            label.contains(q) || q.contains(label)
        } ?: return Outcome(false, "I couldn't find an installed app matching \"$query\".")

        val pkg = partial.activityInfo.packageName
        val label = partial.loadLabel(pm).toString()
        val launch = pm.getLaunchIntentForPackage(pkg)
            ?: return Outcome(false, "$label cannot be launched directly.")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return Outcome(true, "Opened $label.", verified = true)
    }

    fun openUrl(rawUrl: String): Outcome {
        val url = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
        return Outcome(true, "Opened $url.", verified = true)
    }

    fun searchWeb(query: String, where: String = "google"): Outcome {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val url = if (where.contains("you", ignoreCase = true)) {
            "https://www.youtube.com/results?search_query=$enc"
        } else {
            "https://www.google.com/search?q=$enc"
        }
        return openUrl(url)
    }

    fun setTorch(on: Boolean): Outcome {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return Outcome(false, "This device has no flashlight available.")
        cm.setTorchMode(cameraId, on)
        return Outcome(true, if (on) "Flashlight turned on." else "Flashlight turned off.", verified = true)
    }

    fun adjustVolume(op: String): Outcome {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        when (op.lowercase()) {
            "up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            "unmute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
            else -> return Outcome(false, "Unknown volume operation: $op")
        }
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return Outcome(true, "Media volume is now ${(cur * 100) / max}%.", verified = true)
    }

    fun setVolumePercent(percent: Int): Outcome {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt()
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return Outcome(true, "Media volume set to ${percent.coerceIn(0, 100)}%.", verified = true)
    }

    fun mediaKey(op: String): Outcome {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val key = when (op.lowercase()) {
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        return Outcome(true, "Sent media $op.", verified = true)
    }

    fun setAlarm(hour: Int, minute: Int, label: String): Outcome {
        val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
        return Outcome(true, String.format("Alarm requested for %02d:%02d (%s).", hour, minute, label), verified = true)
    }

    fun setTimer(seconds: Int, label: String): Outcome {
        val i = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
        return Outcome(true, "Timer set for $seconds seconds.", verified = true)
    }

    fun openDialer(number: String): Outcome {
        val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number.trim())}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
        return Outcome(true, "Opened dialer for $number.", verified = true)
    }

    fun draftSms(number: String, body: String): Outcome {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number.trim())}")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
        return Outcome(true, "Prepared SMS draft to $number.", verified = true)
    }

    fun openSystemSettings(section: String): Outcome {
        val action = when (section.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val i = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(i)
        return Outcome(true, "Opened $section settings.", verified = true)
    }
}
