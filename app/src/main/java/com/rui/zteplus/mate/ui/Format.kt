package com.rui.zteplus.mate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.*

import kotlin.math.roundToInt

fun formatBytes(b: Long): String {
    if (b <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = b.toDouble()
    var i = 0
    while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
    return if (i == 0) "${v.roundToInt()} B" else String.format("%.2f %s", v, units[i])
}

fun formatBps(bps: Long): String {
    if (bps <= 0) return "0 B/s"
    val v = bps.toDouble() / 8.0
    val units = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
    var n = v
    var i = 0
    while (n >= 1024 && i < units.size - 1) { n /= 1024; i++ }
    return if (i == 0) "${n.roundToInt()} B/s" else String.format("%.1f %s", n, units[i])
}

fun formatBits(bps: Long): String {
    if (bps <= 0) return "0 bps"
    val units = arrayOf("bps", "Kbps", "Mbps", "Gbps")
    var v = bps.toDouble()
    var i = 0
    while (v >= 1000 && i < units.size - 1) { v /= 1000; i++ }
    return if (i == 0) "${v.roundToInt()} bps" else String.format("%.1f %s", v, units[i])
}

fun formatUptime(sec: Long): String {
    if (sec <= 0) return "-"
    val d = sec / 86400
    val h = (sec % 86400) / 3600
    val m = (sec % 3600) / 60
    return when {
        d > 0 -> "${d}天 ${h}小时"
        h > 0 -> "${h}小时 ${m}分"
        else -> "${m}分"
    }
}

fun formatTimeShort(iso: String): String {
    // "2026-12-30T08:48:24.845Z" -> "08:48"
    val t = iso.substringAfter('T').take(5)
    return if (t.length == 5) t else iso.take(16)
}

fun formatNum(n: Int): String = String.format("%,d", n)

fun formatMiB(bytes: Long): String {
    if (bytes <= 0) return "0 MiB"
    val raw = String.format("%.2f", bytes / 1048576.0)
    val trimmed = if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
    return "$trimmed MiB"
}

fun formatLinkSpeed(mbps: Int): String = when {
    mbps <= 0 -> ""
    mbps >= 1000 -> {
        val g = mbps / 1000.0
        if (g == g.toLong().toDouble()) "${g.toLong()}G" else String.format("%.1fG", g)
    }
    else -> "${mbps}M"
}

fun formatBpsParts(bps: Long): Pair<String, String> {
    if (bps <= 0) return "0" to "bps"
    val units = arrayOf("bps", "Kbps", "Mbps", "Gbps")
    var v = bps.toDouble()
    var i = 0
    while (v >= 1000 && i < units.size - 1) { v /= 1000; i++ }
    return (if (v >= 100 || i == 0) String.format("%.0f", v) else String.format("%.1f", v)) to units[i]
}

fun formatShortDate(iso: String): String {
    if (iso.isBlank() || iso.startsWith("0001")) return "-"
    val d = iso.take(10)
    val t = iso.substringAfter('T').take(5)
    return if (t.length == 5) "$d $t" else d
}
