package com.rui.zteplus.mate.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.rui.zteplus.mate.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.Device
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(onToast: (String) -> Unit, refreshTick: Int = 0) {
    val p = LocalPalette.current
    var devices by remember { mutableStateOf<List<Device>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("全部") }
    var sort by remember { mutableStateOf("默认") }
    var selected by remember { mutableStateOf<Device?>(null) }
    var aliasInput by remember { mutableStateOf("") }
    var pauseDialog by remember { mutableStateOf(false) }
    var pauseMinutes by remember { mutableStateOf("15") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    suspend fun load() {
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.devices() } }
        r.fold(onSuccess = { devices = it; error = null }, onFailure = { error = it.message })
        loading = false
    }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(refreshTick) { if (refreshTick > 0) { loading = true; load() } }

    fun apiAction(msg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block() } }
            busy = false
            r.fold(onSuccess = { onToast(msg); load(); selected = null },
                onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    val filters = listOf(
        "全部" to devices.size,
        "在线" to devices.count { it.online },
        "离线" to devices.count { !it.online },
        "有线" to devices.count { it.connectionType.contains("wired", true) || it.interfaceName.startsWith("eth", true) },
        "无线" to devices.count { it.wifiBand.isNotBlank() },
        "已暂停" to devices.count { it.internetPaused }
    )

    val filtered = devices.filter { d ->
        val match = when (filter) {
            "在线" -> d.online
            "离线" -> !d.online
            "有线" -> d.connectionType.contains("wired", true) || d.interfaceName.startsWith("eth", true)
            "无线" -> d.wifiBand.isNotBlank()
            "已暂停" -> d.internetPaused
            else -> true
        }
        match && (query.isBlank() || listOf(d.displayName, d.ip, d.mac, d.vendor, d.wifiBand)
            .any { it.contains(query.trim(), ignoreCase = true) })
    }.let { list ->
        when (sort) {
            "流量" -> list.sortedByDescending { it.rxBps + it.txBps }
            "信号" -> list.sortedBy { if (it.signalDbm == 0) 999 else it.signalDbm }
            "名称" -> list.sortedBy { it.displayName }
            else -> list.sortedByDescending { it.online }.sortedBy { it.displayName }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (loading) Box(Modifier.padding(top = glassHeaderTopPadding())) { LoadingState("正在读取设备列表…") }
        else if (error != null && devices.isEmpty()) {
            Box(Modifier.padding(top = glassHeaderTopPadding())) { ErrorState(error!!) { loading = true; scope.launch { load() } } }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, glassHeaderTopPadding(), 16.dp, 108.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        PillButton("同步原厂备注", {
                            apiAction("已同步原厂备注") { ZteApi.post("/devices/sync-stock-aliases") }
                        }, enabled = !busy)
                    }
                }
                item {
                    GlassCard(padding = 14.dp) {
                        CardTitle(Icons.Filled.Devices, "设备列表", p.primary)
                        Spacer(Modifier.height(12.dp))
                        val tfColors = TextFieldDefaults.colors(
                            focusedContainerColor = p.field, unfocusedContainerColor = p.field,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = p.text, unfocusedTextColor = p.text, cursorColor = p.primary
                        )
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text("搜索名称、厂商、IP 或 MAC 地址", fontSize = 12.sp, color = p.muted) },
                            leadingIcon = { Icon(Icons.Filled.Search, null, tint = p.muted, modifier = Modifier.size(18.dp)) },
                            singleLine = true, shape = RoundedCornerShape(12.dp), colors = tfColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            filters.forEach { (label, count) ->
                                FilterPill("$label $count", filter == label) { filter = label }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("排序", fontSize = 11.sp, color = p.muted)
                            Spacer(Modifier.width(6.dp))
                            listOf("默认", "流量", "信号", "名称").forEach {
                                FilterPill(it, sort == it) { sort = it }
                            }
                        }
                    }
                }
                items(filtered, key = { it.mac }) { d ->
                    DeviceCard(d) {
                        selected = d
                        aliasInput = d.alias
                    }
                }
                if (filtered.isEmpty()) item { EmptyState("没有符合条件的设备") }
            }
        }
    }

    selected?.let { d ->
        ModalBottomSheet(onDismissRequest = { selected = null }, sheetState = sheet,
            containerColor = p.card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(deviceIcon(d), if (d.online) p.primary else p.muted, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.displayName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${d.ip} · ${d.mac}", fontSize = 11.sp, color = p.muted)
                    }
                    ChipBadge(if (d.online) "在线" else "离线", if (d.online) p.green else p.muted,
                        if (d.online) p.greenSoft else p.inset)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (d.wifiBand.isNotBlank()) ChipBadge(d.wifiBand, p.primary, p.primarySoft)
                    if (d.internetPaused) ChipBadge("已暂停上网", p.red, p.redSoft)
                    if (d.adblockBypass) ChipBadge("去广告直通", p.amber, p.amberSoft)
                    if (d.smartHome) ChipBadge("智能家居", p.violet, p.violetSoft)
                }
                Spacer(Modifier.height(14.dp))
                InsetBox {
                    LabelRow("厂商", d.vendor.ifBlank { "-" })
                    LabelRow("连接方式", "${d.connectionType.ifBlank { "局域网" }} · ${d.wifiMode.ifBlank { d.interfaceName }}")
                    if (d.signalDbm != 0) LabelRow("信号 / 协商速率", "${d.signalDbm} dBm · ${String.format("%.1f", d.linkMbps)} Mbps")
                    LabelRow("实时下载 / 上传", "${formatBps(d.rxBps)} / ${formatBps(d.txBps)}")
                    if (d.ipv6.isNotBlank()) LabelRow("IPv6", d.ipv6)
                    LabelRow("在线时长", formatUptime(d.uptimeSeconds))
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = aliasInput, onValueChange = { aliasInput = it },
                    label = { Text("备注名称", fontSize = 12.sp) }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("保存备注", {
                        apiAction("备注已保存") {
                            ZteApi.patch("/devices/${enc(d.mac)}", JSONObject().put("alias", aliasInput.trim()))
                        }
                    }, primary = true, enabled = !busy, modifier = Modifier.weight(1f))
                    PillButton(if (d.adblockBypass) "取消直通" else "去广告直通", {
                        apiAction(if (d.adblockBypass) "已关闭去广告直通" else "已开启去广告直通") {
                            ZteApi.patch("/devices/${enc(d.mac)}", JSONObject().put("adblock_bypass", !d.adblockBypass))
                        }
                    }, enabled = !busy, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.internetPaused) {
                        PillButton("恢复上网", {
                            apiAction("已恢复上网") {
                                ZteApi.patch("/devices/${enc(d.mac)}", JSONObject().put("internet_paused", false))
                            }
                        }, primary = true, tint = p.green, enabled = !busy, modifier = Modifier.weight(1f))
                    } else {
                        PillButton("暂停上网", { pauseDialog = true }, tint = p.red,
                            enabled = !busy, modifier = Modifier.weight(1f))
                    }
                    PillButton("网络唤醒 (WOL)", {
                        apiAction("已发送网络唤醒包") {
                            ZteApi.post("/wol", JSONObject().put("name", d.displayName).put("mac", d.mac).put("port", 9))
                        }
                    }, enabled = !busy && d.mac.isNotBlank(), modifier = Modifier.weight(1f))
                }
                if (d.pauseUntil.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("暂停至 ${d.pauseUntil}", fontSize = 11.sp, color = p.amber)
                }
                Spacer(Modifier.height(26.dp))
            }
        }
    }

    if (pauseDialog && selected != null) {
        val d = selected!!
        AlertDialog(
            onDismissRequest = { pauseDialog = false },
            title = { Text("暂停 ${d.displayName} 上网", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("选择暂停时长（分钟）", fontSize = 12.sp, color = p.muted)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = pauseMinutes, onValueChange = { pauseMinutes = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pauseDialog = false
                    apiAction("已暂停上网") {
                        ZteApi.patch("/devices/${enc(d.mac)}",
                            JSONObject().put("internet_paused", true).put("pause_minutes", pauseMinutes.toIntOrNull() ?: 15))
                    }
                }) { Text("确认暂停", color = p.primary) }
            },
            dismissButton = { TextButton(onClick = { pauseDialog = false }) { Text("取消") } }
        )
    }
}

private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

private fun deviceIcon(d: Device): ImageVector {
    val n = d.displayName.lowercase()
    return when {
        n.contains("phone") || n.contains("iphone") || n.contains("android") || d.vendor.contains("Apple", true) -> Icons.Filled.Smartphone
        n.contains("mac") || n.contains("pc") || n.contains("workstation") || n.contains("desktop") -> Icons.Filled.Computer
        n.contains("tv") || n.contains("apple tv") -> Icons.Filled.Tv
        n.contains("light") || n.contains("lamp") || n.contains("ceil") -> Icons.Filled.Lightbulb
        n.contains("ap") || n.contains("router") || n.contains("mesh") -> Icons.Filled.Router
        else -> Icons.Filled.Devices
    }
}

@Composable
private fun DeviceCard(d: Device, onClick: () -> Unit) {
    val p = LocalPalette.current
    val tint = when {
        !d.online -> p.muted
        d.wifiBand.isNotBlank() -> p.primary
        else -> p.green
    }
    GlassCard(padding = 12.dp, radius = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconTile(deviceIcon(d), tint, size = 40.dp, radius = 13.dp)
                Box(Modifier.size(10.dp).align(Alignment.BottomEnd)
                    .background(p.card, RoundedCornerShape(50)).padding(1.dp)) {
                    Dot(if (d.online) p.green else p.muted, 7)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (d.internetPaused) ChipBadge("暂停", p.red, p.redSoft)
                }
                Spacer(Modifier.height(2.dp))
                Text("${d.ip} · ${d.vendor.ifBlank { d.mac }} · ${d.wifiBand.ifBlank { "有线" }}",
                    fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("↓ ${formatBits(d.rxBps)}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.primary)
                    Text("↑ ${formatBits(d.txBps)}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.upload)
                    Text("连接 ${d.connCount} 条", fontSize = 10.sp, color = p.muted)
                }
            }
        }
    }
}
