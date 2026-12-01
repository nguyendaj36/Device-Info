package com.example.data.collector

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.getDefault(), "%.2f %s", value, units[digitGroups])
        }
    }

    fun formatSpeedBps(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatFreqKhz(khz: Long?): String {
        if (khz == null || khz <= 0L) return "Không khả dụng"
        return if (khz >= 1_000_000L) {
            String.format(Locale.getDefault(), "%.2f GHz", khz / 1_000_000.0)
        } else {
            "${khz / 1000} MHz"
        }
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Không rõ"
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatDurationMs(millis: Long): String {
        val totalSeconds = millis / 1000L
        val days = totalSeconds / 86400
        val hours = (totalSeconds % 86400) / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return buildString {
            if (days > 0) append("${days}n ")
            if (hours > 0 || days > 0) append("${hours}g ")
            append("${minutes}p ${seconds}s")
        }
    }
}
