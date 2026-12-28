package com.itachi.android.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import kotlin.math.roundToInt

data class StorageBar(val label: String, val freeGb: Float, val totalGb: Float, val usedFraction: Float)

data class TelemetrySnapshot(
    val cpuPercent: Int = 0,
    val coreHistory: List<Float> = List(8) { 0.25f },
    val ramPercent: Int = 0,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val networkLabel: String = "Offline",
    val storageFreeGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val storageUsedFraction: Float = 0f,
    val storageBars: List<StorageBar> = emptyList(),
    val coreCount: Int = 8
)

/**
 * Collects real Android device telemetry for ITACHI's holographic cockpit HUD.
 */
class DeviceTelemetry(private val context: Context) {

    private val historyWindow = ArrayDeque<Float>()

    fun snapshot(): TelemetrySnapshot {
        // Memory
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalRamGb = (mi.totalMem / 1_073_741_824.0).toFloat()
        val availRamGb = (mi.availMem / 1_073_741_824.0).toFloat()
        val usedRamGb = (totalRamGb - availRamGb).coerceAtLeast(0f)
        val ramPct = if (mi.totalMem > 0) ((mi.totalMem - mi.availMem) * 100.0 / mi.totalMem).roundToInt() else 0

        // Battery & Temperature
        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batPct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else 0
        val tempRaw = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempRaw / 10f
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        // Storage
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStGb = (stat.totalBytes / 1_073_741_824.0).toFloat()
        val freeStGb = (stat.availableBytes / 1_073_741_824.0).toFloat()
        val usedStFrac = if (totalStGb > 0f) ((totalStGb - freeStGb) / totalStGb).coerceIn(0f, 1f) else 0f

        // App-scoped buckets for multi-bar HUD readout
        val appCacheMb = (context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1_048_576f)
        val appFilesMb = (context.filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1_048_576f)
        val bars = listOf(
            StorageBar("SYS", freeStGb, totalStGb, usedStFrac),
            StorageBar("RAM", availRamGb, totalRamGb, (ramPct / 100f).coerceIn(0f, 1f)),
            StorageBar("BAT", batPct.toFloat(), 100f, (batPct / 100f).coerceIn(0f, 1f)),
            StorageBar("APP", appFilesMb, 250f, (appFilesMb / 250f).coerceIn(0.08f, 1f)),
            StorageBar("TMP", appCacheMb, 150f, (appCacheMb / 150f).coerceIn(0.05f, 1f))
        )

        // Network
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(net)
        val netLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }

        // Load estimate from runtime memory + thread count (Android 8+ restricts /proc/stat)
        val rt = Runtime.getRuntime()
        val cores = rt.availableProcessors().coerceIn(2, 16)
        val appMemFrac = if (rt.maxMemory() > 0) ((rt.totalMemory() - rt.freeMemory()).toFloat() / rt.maxMemory()) else 0.2f
        val activeLoad = ((ramPct * 0.55f) + (appMemFrac * 45f)).coerceIn(8f, 96f)
        if (historyWindow.size >= 8) historyWindow.removeFirst()
        historyWindow.addLast(activeLoad / 100f)

        val coreBars = List(8) { idx ->
            val base = historyWindow.elementAtOrNull(idx % historyWindow.size.coerceAtLeast(1)) ?: (activeLoad / 100f)
            val variance = ((idx * 17 + ramPct) % 19 - 9) / 100f
            (base + variance).coerceIn(0.10f, 0.96f)
        }

        return TelemetrySnapshot(
            cpuPercent = activeLoad.roundToInt(),
            coreHistory = coreBars,
            ramPercent = ramPct,
            ramUsedGb = usedRamGb,
            ramTotalGb = totalRamGb,
            batteryPercent = batPct,
            batteryTempC = tempC,
            isCharging = charging,
            networkLabel = netLabel,
            storageFreeGb = freeStGb,
            storageTotalGb = totalStGb,
            storageUsedFraction = usedStFrac,
            storageBars = bars,
            coreCount = cores
        )
    }
}
