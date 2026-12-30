package com.rui.zteplus.mate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Composable
fun TrafficScreen(onToast: (String) -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var range by remember { mutableStateOf("24小时") }
    var days by remember { mutableStateOf(7) }
    var sortBy by remember { mutableStateOf("按总流量") }
    var history by remember { mutableStateOf<List<HistoryPoint>>(emptyList()) }
    var live by remember { mutableStateOf<List<LiveSample>>(emptyList()) }
    var status by remember { mutableStateOf<Status?>(null) }
    var traffic by remember { mutableStateOf<List<TrafficDevice>>(emptyList()) }
    var summary by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(range, days) {
        loading = true
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val rg = mapOf("实时" to "live", "1小时" to "1h", "6小时" to "6h", "24小时" to "24h", "全部" to "all")[range] ?: "24h"
                val h = if (rg == "live") emptyList<HistoryPoint>() else ZteApi.history(rg)
                val l = if (rg == "live") ZteApi.live() else emptyList()
                val s = runCatching { ZteApi.status() }.getOrNull()
                val (sum, list) = ZteApi.trafficDevices(days)
                Tuple5(h, l, s, sum, list)
            }
        }
        r.fold(onSuccess = { (h, l, s, sum, list) ->
            history = h; live = l; status = s; summary = sum; traffic = list; error = null
        }, onFailure = { error = it.message })
        loading = false
    }

    fun export(kind: String) {
        val sum = summary ?: return
        val data = when (sortBy) {
            "按上传" -> traffic.sortedByDescending { it.txBytes }
            "按下载" -> traffic.sortedByDescending { it.rxBytes }
            "按上下行比" -> traffic.sortedByDescending { it.uploadRatio }
            else -> traffic.sortedByDescending { it.totalBytes }
        }
        val content = if (kind == "CSV") {
            buildString {
                append("名称,IP,MAC,厂商,下载字节,上传字节,总字节,上下行比,疑似PCDN\n")
                data.forEach {
                    append("\"${it.name.replace("\"", "\"\"")}\",${it.ip},${it.mac},\"${it.vendor.replace("\"", "\"\"")}\",")
                    append("${it.rxBytes},${it.txBytes},${it.totalBytes},${it.uploadRatio},${it.pcdnSuspect}\n")
                }
            }
        } else {
            val arr = JSONArray()
            data.forEach {
                arr.put(JSONObject().put("name", it.name).put("ip", it.ip).put("mac", it.mac)
                    .put("vendor", it.vendor).put("rx_bytes", it.rxBytes).put("tx_bytes", it.txBytes)
                    .put("total_bytes", it.totalBytes).put("upload_ratio", it.uploadRatio)
                    .put("pcdn_suspect", it.pcdnSuspect))
            }
            JSONObject().put("days", days).put("since_date", sum.str("since_date"))
                .put("until_date", sum.str("until_date")).put("total_rx_bytes", sum.longNum("total_rx_bytes"))
                .put("total_tx_bytes", sum.longNum("total_tx_bytes")).put("devices", arr).toString(2)
        }
        val filename = "zteplus_traffic_${days}d.${
            if (kind == "CSV") "csv" else "json"
        }"
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { saveToDownloads(ctx, filename, content, if (kind == "CSV") "text/csv" else "application/json") }.getOrNull() ?: false }
            onToast(if (ok) "已导出到下载目录：$filename" else "导出失败")
        }
    }

    val sortedTraffic = when (sortBy) {
        "按上传" -> traffic.sortedByDescending { it.txBytes }
        "按下载" -> traffic.sortedByDescending { it.rxBytes }
        "按上下行比" -> traffic.sortedByDescending { it.uploadRatio }
        else -> traffic.sortedByDescending { it.totalBytes }
    }
    val rxSeries: List<Float>
    val txSeries: List<Float>
    val tStart: String?
    val tMid: String?
    val tEnd: String?
    val totalRx: Long
    val totalTx: Long
    val avgRxBps: Long
    val avgTxBps: Long
    val peakRxBps: Long
    val peakTxBps: Long

    if (range == "实时") {
        rxSeries = live.map { it.rxBps.coerceAtLeast(0).toFloat() }
        txSeries = live.map { it.txBps.coerceAtLeast(0).toFloat() }
        tStart = live.firstOrNull()?.time?.let { formatTimeShort(it) }
        tMid = live.getOrNull(live.size / 2)?.time?.let { formatTimeShort(it) }
        tEnd = live.lastOrNull()?.time?.let { formatTimeShort(it) }
        val secs = live.sumOf { 5.0 }.coerceAtLeast(1.0)
        totalRx = live.sumOf { it.rxBps * 5 / 8 }
        totalTx = live.sumOf { it.txBps * 5 / 8 }
        avgRxBps = (live.sumOf { it.rxBps } / live.size.coerceAtLeast(1)).toLong()
        avgTxBps = (live.sumOf { it.txBps } / live.size.coerceAtLeast(1)).toLong()
        peakRxBps = live.maxOfOrNull { it.rxBps } ?: 0L
        peakTxBps = live.maxOfOrNull { it.txBps } ?: 0L
    } else {
        rxSeries = history.map { it.rxBytes.coerceAtLeast(0).toFloat() }
        txSeries = history.map { it.txBytes.coerceAtLeast(0).toFloat() }
        tStart = history.firstOrNull()?.time?.let { formatTimeShort(it) }
        tMid = history.getOrNull(history.size / 2)?.time?.let { formatTimeShort(it) }
        tEnd = history.lastOrNull()?.time?.let { formatTimeShort(it) }
        totalRx = history.sumOf { it.rxBytes }
        totalTx = history.sumOf { it.txBytes }
        val secs = history.sumOf { it.sampledSeconds }.coerceAtLeast(1.0)
        avgRxBps = (totalRx * 8.0 / secs).toLong()
        avgTxBps = (totalTx * 8.0 / secs).toLong()
        peakRxBps = history.maxOfOrNull { (it.rxBytes * 8.0 / it.sampledSeconds.coerceAtLeast(1.0)).toLong() } ?: 0L
        peakTxBps = history.maxOfOrNull { (it.txBytes * 8.0 / it.sampledSeconds.coerceAtLeast(1.0)).toLong() } ?: 0L
    }
    val maxBytes = (sortedTraffic.maxOfOrNull { it.totalBytes } ?: 1L).coerceAtLeast(1L)

    if (loading) LoadingState("正在统计流量…")
    else if (error != null && history.isEmpty() && live.isEmpty() && traffic.isEmpty()) {
        ErrorState(error!!) { range = range }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(padding = 16.dp) {
                    CardTitle(Icons.Filled.TrendingUp, "$range 均速", p.primary,
                        subtitle = "WAN · ${status?.wan?.iface ?: "nbif0"}")
                    Spacer(Modifier.height(12.dp))
                    SegmentControl(listOf("实时", "1小时", "6小时", "24小时", "全部"), range) { range = it }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        BigMetric("下载均速", formatBits(avgRxBps).substringBefore(" "),
                            formatBits(avgRxBps).substringAfter(" "), p.primary,
                            caption = "峰值 ${formatBits(peakRxBps)}", modifier = Modifier.weight(1f))
                        BigMetric("上传均速", formatBits(avgTxBps).substringBefore(" "),
                            formatBits(avgTxBps).substringAfter(" "), p.upload,
                            caption = "峰值 ${formatBits(peakTxBps)}", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    SmoothLineChart(rxSeries, txSeries, timeStart = tStart, timeMid = tMid, timeEnd = tEnd,
                        unitLabel = if (range == "实时") "bps" else "bytes")
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("下载 ${formatBytes(totalRx)}", fontSize = 11.sp, color = p.muted)
                        Text("上传 ${formatBytes(totalTx)}", fontSize = 11.sp, color = p.muted)
                    }
                }
            }

            item {
                GlassCard(padding = 16.dp) {
                    CardTitle(Icons.Filled.Download, "WAN · ${status?.wan?.iface ?: "nbif0"}", p.upload,
                        subtitle = "接口累计统计")
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigMetric("累计下载", formatBytes(status?.wan?.rxTotal ?: 0L).substringBefore(" "),
                            formatBytes(status?.wan?.rxTotal ?: 0L).substringAfter(" "), p.primary,
                            modifier = Modifier.weight(1f))
                        BigMetric("累计上传", formatBytes(status?.wan?.txTotal ?: 0L).substringBefore(" "),
                            formatBytes(status?.wan?.txTotal ?: 0L).substringAfter(" "), p.upload,
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallMetric("今日上下行比", String.format("%.2f", status?.wan?.uploadRatio ?: 0.0), p.violet, Modifier.weight(1f))
                        SmallMetric("活跃连接", "${status?.wan?.conntrack ?: 0}", p.amber, Modifier.weight(1f))
                    }
                    if (status?.wan?.pcdnAlert == true) {
                        Spacer(Modifier.height(8.dp))
                        ChipBadge("检测到疑似 PCDN 高上传", p.red, p.redSoft)
                    }
                }
            }

            item {
                GlassCard(padding = 16.dp) {
                    CardTitle(Icons.Filled.Download, "按设备累计流量", p.violet,
                        subtitle = "${traffic.size} 台设备 · ${summary?.str("since_date") ?: ""} ~ ${summary?.str("until_date") ?: ""}")
                    Spacer(Modifier.height(12.dp))
                    SegmentControl(listOf("今日", "近 7 天", "近 30 天"),
                        when (days) { 1 -> "今日"; 30 -> "近 30 天"; else -> "近 7 天" }) {
                        days = when (it) { "今日" -> 1; "近 30 天" -> 30; else -> 7 }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("按总流量", "按上传", "按下载", "按上下行比").forEach {
                            FilterPill(it, sortBy == it) { sortBy = it }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("导出 CSV", { export("CSV") }, modifier = Modifier.weight(1f))
                        PillButton("导出 JSON", { export("JSON") }, modifier = Modifier.weight(1f))
                    }
                }
            }

            itemsIndexed(sortedTraffic.take(30), key = { _, it -> it.mac.ifBlank { it.ip } }) { idx, t ->
                GlassCard(padding = 12.dp, radius = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(22.dp)) {
                            Text("${idx + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.primary)
                        }
                        Text(t.name.ifBlank { t.ip }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (t.pcdnSuspect) ChipBadge("疑似 PCDN", p.red, p.redSoft)
                        else if (t.online) Dot(p.green, 7)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text("${t.ip} · ${t.vendor.ifBlank { t.mac }}", fontSize = 11.sp, color = p.muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().height(6.dp)) {
                        Box(Modifier.fillMaxWidth((t.rxBytes.toFloat() / maxBytes).coerceIn(0f, 1f))
                            .height(6.dp).background(p.primary, androidx.compose.foundation.shape.RoundedCornerShape(50)))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("↓ ${formatBytes(t.rxBytes)}   ↑ ${formatBytes(t.txBytes)}", fontSize = 11.sp, color = p.muted)
                        Text("合计 ${formatBytes(t.totalBytes)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                    }
                }
            }
        }
    }
}


private fun saveToDownloads(context: Context, name: String, content: String, mime: String): Boolean {
    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        val cv = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) } ?: return false
        true
    } else {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists()) dir.mkdirs()
        File(dir, name).writeText(content)
        true
    }
}
