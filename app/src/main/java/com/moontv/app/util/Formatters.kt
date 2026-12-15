package com.moontv.app.util

import java.util.Locale

fun formatDuration(millis: Long): String {
    if (millis <= 0) return "00:00"
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

fun formatDurationShort(millis: Long): String {
    if (millis <= 0) return "0分钟"
    val minutes = millis / 60000
    return when {
        minutes >= 60 -> "${minutes / 60}小时${minutes % 60}分钟"
        minutes > 0 -> "${minutes}分钟"
        else -> "不足1分钟"
    }
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.ROOT, "%.1f GB", mb / 1024) else String.format(Locale.ROOT, "%.1f MB", mb)
}
