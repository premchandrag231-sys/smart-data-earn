package com.example.ui

import com.example.data.PlatformConstants
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatInr(amount: Double): String =
    String.format(Locale.US, "₹%.2f", amount)

fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L).toDouble()
    return when {
        safe >= PlatformConstants.BYTES_PER_GB ->
            String.format(Locale.US, "%.2f GB", safe / PlatformConstants.BYTES_PER_GB)
        safe >= PlatformConstants.BYTES_PER_MB ->
            String.format(Locale.US, "%.2f MB", safe / PlatformConstants.BYTES_PER_MB)
        safe >= 1024.0 ->
            String.format(Locale.US, "%.1f KB", safe / 1024.0)
        else -> "${bytes.coerceAtLeast(0L)} B"
    }
}

fun formatGb(bytes: Long): String =
    String.format(Locale.US, "%.3f GB", bytes.coerceAtLeast(0L) / PlatformConstants.BYTES_PER_GB)

fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val rem = s % 60
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, rem)
    else String.format(Locale.US, "%02d:%02d", m, rem)
}

fun formatDateKey(date: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

fun formatMonthKey(date: Date = Date()): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(date)

fun formatDisplayDate(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(date)
}
