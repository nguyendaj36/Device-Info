package com.example.data.collector

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.BatteryInfo
import com.example.data.model.CpuInfo
import com.example.data.model.RamInfo
import java.util.Locale

class LiveNotificationMonitor(private val context: Context) {

    companion object {
        private const val CHANNEL_ID = "device_info_telemetry_channel"
        private const val NOTIFICATION_ID = 4102
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun updateTelemetryNotification(ram: RamInfo?, battery: BatteryInfo?, cpu: CpuInfo?) {
        if (!hasNotificationPermission() || ram == null || battery == null) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_telemetry),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_telemetry_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val avgCpuKhz = cpu?.cores?.mapNotNull { it.currentFreqKhz }?.average()?.toLong()
        val cpuText = FormatUtils.formatFreqKhz(avgCpuKhz)
        val ramPct = String.format(Locale.getDefault(), "%.0f%%", ram.usedPercent)
        val tempText = String.format(Locale.getDefault(), "%.1f°C", battery.temperatureC)

        val summary = "RAM: $ramPct (${FormatUtils.formatBytes(ram.usedBytes)}) • Pin: ${battery.levelPercent}% ($tempText)"
        val expanded = "$summary\nCPU TB: $cpuText • Điện áp: ${battery.voltageMv} mV • ${battery.statusText}"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Giám sát thiết bị")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun cancelNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }
}
