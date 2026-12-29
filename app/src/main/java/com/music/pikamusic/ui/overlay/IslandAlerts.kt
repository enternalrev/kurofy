package com.music.pikamusic.ui.overlay

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Handler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat

/** A short notice the island shows and then puts away. */
data class IslandAlert(val icon: ImageVector, val label: String, val value: String, val color: Color)

private val Green = Color(0xFF34C759)
private val Red = Color(0xFFFF453A)
private val Purple = Color(0xFFBF5AF2)
private val Orange = Color(0xFFFF9F0A)

/**
 * Turns system changes into [IslandAlert]s: charging, low battery, the ringer,
 * Do Not Disturb, headphones and the flashlight. None needs a permission.
 *
 * Only changes are reported: what is already true when this starts is not news.
 */
class IslandAlerts(
    private val context: Context,
    private val handler: Handler,
    private val show: (IslandAlert) -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)

    private var doNotDisturb = isDoNotDisturb()
    private var startedAt = 0L
    private val torches = HashMap<String, Boolean>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (isInitialStickyBroadcast) return
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED ->
                    show(IslandAlert(Icons.Rounded.BatteryChargingFull, "Charging", "${battery()}%", Green))
                Intent.ACTION_BATTERY_LOW ->
                    show(IslandAlert(Icons.Rounded.BatteryAlert, "Low Battery", "${battery()}%", Red))
                AudioManager.RINGER_MODE_CHANGED_ACTION -> show(
                    when (audio.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT ->
                            IslandAlert(Icons.Rounded.NotificationsOff, "", "Silent", Red)
                        AudioManager.RINGER_MODE_VIBRATE ->
                            IslandAlert(Icons.Rounded.Vibration, "", "Vibrate", Orange)
                        else -> IslandAlert(Icons.Rounded.Notifications, "", "Ring", Color.White)
                    },
                )
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val now = isDoNotDisturb()
                    if (now != doNotDisturb) {
                        doNotDisturb = now
                        show(IslandAlert(Icons.Rounded.DoNotDisturbOn, "", if (now) "On" else "Off", Purple))
                    }
                }
            }
        }
    }

    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            // Registering reports what was already connected, straight away.
            if (System.currentTimeMillis() - startedAt < 1_500L) return
            added.firstOrNull { it.isSink && it.type in HEADPHONES }?.let {
                val name = it.productName?.toString().orEmpty().ifBlank { "Headphones" }
                show(IslandAlert(Icons.Rounded.Headphones, name.take(14), "Connected", Green))
            }
        }
    }

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            val before = torches.put(cameraId, enabled)
            if (before != null && before != enabled) {
                show(IslandAlert(Icons.Rounded.FlashlightOn, "", if (enabled) "On" else "Off", Orange))
            }
        }
    }

    fun start() {
        startedAt = System.currentTimeMillis()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        audio.registerAudioDeviceCallback(devices, handler)
        runCatching { camera.registerTorchCallback(torch, handler) }
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        audio.unregisterAudioDeviceCallback(devices)
        runCatching { camera.unregisterTorchCallback(torch) }
    }

    private fun battery(): Int = context.getSystemService(BatteryManager::class.java)
        .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    private fun isDoNotDisturb(): Boolean =
        notifications.currentInterruptionFilter.let {
            it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        }

    private companion object {
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
    }
}
