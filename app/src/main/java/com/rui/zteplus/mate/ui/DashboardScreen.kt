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
import com.rui.zteplus.mate.*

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkWifi
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.Status
import com.rui.zteplus.mate.SystemInfo
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Storage

@Composable
fun DashboardScreen(onToast: (String) -> Unit, onOpenTraffic: () -> Unit, onOpenSystem: () -> Unit = {}, refreshSeconds: Int = 5, refreshTick: Int = 0) {
    val p = LocalPalette.current
    var status by remember { mutableStateOf<Status?>(null) }
    var info by remember { mutableStateOf<SystemInfo?>(null) }
    var live by remember { mutableStateOf<List<com.rui.zteplus.mate.LiveSample>>(emptyList()) }
    var range by remember { mutableStateOf("实时") }
    var history by remember { mutableStateOf<List<com.rui.zteplus.mate.HistoryPoint>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadFull() {
        val r = withContext(Dispatchers.IO) {
            runCatching { Triple(ZteApi.status(), ZteApi.systemInfo(), ZteApi.live()) }
        }
        r.fold(onSuccess = { (s, i, l) -> status = s; info = i; live = l; error = null },
            onFailure = { error = it.message })
        loading = false
    }

    LaunchedEffect(refreshSeconds) {
        loadFull()
        while (true) {
            delay(refreshSeconds.coerceAtLeast(1) * 1000L)
            val r = withContext(Dispatchers.IO) { runCatching { Pair(ZteApi.status(), ZteApi.live()) } }
            r.onSuccess { (s, l) -> status = s; live = l; error = null }
                .onFailure { error = it.message }
        }
    }

    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) loadFull()
    }

    LaunchedEffect(range) {
        if (range == "实时") { history = emptyList(); return@LaunchedEffect }
        val r = withContext(Dispatchers.IO) {
            runCatching { ZteApi.history(mapOf("1小时" to "1h", "24小时" to "24h")[range] ?: "1h") }
        }
        r.onSuccess { history = it }
    }

    fun action(msg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block() } }
            busy = false
            r.fold(onSuccess = { onToast(msg); loadFull() }, onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    if (loading) LoadingState("正在读取路由器状态…")
    else if (status == null && error != null) {
        Column(Modifier.fillMaxSize().padding(top = glassHeaderTopPadding())) {
            ErrorState(error!!) { loading = true; scope.launch { loadFull() } }
        }
    } else {
        val s = status ?: return
        val i = info
        val last = live.lastOrNull()
        val cpu = last?.cpuPercent ?: 0.0
        val memUsed = ((last?.memTotalBytes ?: 0L) - (last?.memAvailableBytes ?: 0L)).coerceAtLeast(0)
        val memTotal = (last?.memTotalBytes ?: i?.memTotalBytes ?: 1L).coerceAtLeast(1)
        val (rxVal, rxUnit) = formatBpsParts(s.wan.rxBps)
        val (txVal, txUnit) = formatBpsParts(s.wan.txBps)
        // 按机型能力/数据自适应：缺失的能力项整块隐藏，不显示假数据
        val hasCpu = last != null
        val hasMem = memTotal > 1
        val hasStorage = s.pluginTotalBytes > 0
        val meshSupported = s.mesh.enabled || s.mesh.nodes.isNotEmpty()
        val hasConntrack = s.wan.conntrack > 0
        val hasRadios = i?.radios?.isNotEmpty() == true

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp, glassHeaderTopPadding(), 16.dp, 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 18.dp)) {
                    ChipBadge("插件 DNS + 转发 · GitHub 加速", p.violet, p.violetSoft)
                    ChipBadge("${if (s.mode == "core") "核心模式" else "旁路模式"} · ${s.version}", p.soft, p.inset)
                }
            }

            item {
                GlassCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CardTitle(Icons.Filled.Timeline, "实时网速", p.primary, onClick = onOpenTraffic,
                            trailing = { Icon(Icons.Filled.ChevronRight, "流量详情", tint = p.muted, modifier = Modifier.size(18.dp)) })
                    }
                    Spacer(Modifier.height(14.dp))
                    SegmentControl(listOf("实时", "1小时", "24小时"), range) { range = it }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BigMetric("下载", rxVal, rxUnit, p.primary,
                            caption = "峰值 ${formatBits((live.maxOfOrNull { it.rxBps } ?: 0L).toLong())}",
                            modifier = Modifier.weight(1f))
                        BigMetric("上传", txVal, txUnit, p.upload,
                            caption = "峰值 ${formatBits((live.maxOfOrNull { it.txBps } ?: 0L).toLong())}",
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (range == "实时") {
                        SmoothLineChart(
                            rx = live.map { it.rxBps.coerceAtLeast(0).toFloat() },
                            tx = live.map { it.txBps.coerceAtLeast(0).toFloat() },
                            timeStart = live.firstOrNull()?.time?.let { formatTimeShort(it) },
                            timeMid = live.getOrNull(live.size / 2)?.time?.let { formatTimeShort(it) },
                            timeEnd = live.lastOrNull()?.time?.let { formatTimeShort(it) },
                            unitLabel = "bps"
                        )
                    } else {
                        SmoothLineChart(
                            rx = history.map { it.rxBytes.coerceAtLeast(0).toFloat() },
                            tx = history.map { it.txBytes.coerceAtLeast(0).toFloat() },
                            timeStart = history.firstOrNull()?.time?.let { formatTimeShort(it) },
                            timeEnd = history.lastOrNull()?.time?.let { formatTimeShort(it) },
                            unitLabel = "bytes"
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("今日累计下载 ${formatBytes(s.wan.dailyRx)}", fontSize = 11.sp, color = p.muted)
                        Text("今日累计上传 ${formatBytes(s.wan.dailyTx)}", fontSize = 11.sp, color = p.muted)
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("查看完整流量监控  ›", onOpenTraffic, modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                GlassCard(padding = 16.dp) {
                    CardTitle(Icons.Filled.Shield, "DNS 与域名过滤", p.green,
                        subtitle = if (s.adblock.paused) "已暂停" else if (s.adblock.enabled) "过滤中 · ${s.adblock.blockMode}" else "已关闭")
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("域名过滤", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                            Text("今日拦截 ${formatNum(s.adblock.blockedToday)} · 规则 ${formatNum(s.adblock.blocklistDomains)}",
                                fontSize = 11.sp, color = p.muted)
                        }
                        ZteSwitch(checked = s.adblock.enabled, enabled = !busy, onCheckedChange = {
                            action(if (it) "已开启域名过滤" else "已关闭域名过滤") {
                                ZteApi.patch("/adblock", JSONObject().put("enabled", it))
                            }
                        })
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(
                            if (s.adblock.paused) "立即恢复" else "暂停过滤 10 分钟",
                            {
                                if (s.adblock.paused) action("已恢复域名过滤") { ZteApi.post("/adblock/resume") }
                                else action("已暂停过滤 10 分钟") { ZteApi.post("/adblock/pause", JSONObject().put("minutes", 10)) }
                            },
                            primary = true,
                            enabled = !busy && (s.adblock.paused || s.adblock.enabled),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                GlassCard(padding = 16.dp) {
                    CardTitle(Icons.Filled.Extension, "扩展插件", p.violet,
                        subtitle = "运行中 ${s.pluginsRunning} / 已安装 ${s.pluginsInstalled}")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallMetric("运行中", "${s.pluginsRunning}", p.green, Modifier.weight(1f))
                        SmallMetric("已安装", "${s.pluginsInstalled}", p.violet, Modifier.weight(1f))
                    }
                    if (s.stewards.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        s.stewards.filter { it.enabled }.take(2).forEach {
                            ChipBadge("${it.name} · ${it.state}", p.soft, p.inset)
                        }
                    }
                }
            }

            if (hasRadios) {
                item {
                    GlassCard(padding = 16.dp) {
                        CardTitle(Icons.Filled.NetworkWifi, "Wi-Fi 射频", p.primary,
                            subtitle = "共 ${i?.radios?.sumOf { it.clientCount } ?: 0} 台无线终端")
                        Spacer(Modifier.height(10.dp))
                        i?.radios?.forEachIndexed { idx, r ->
                            if (idx > 0) Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                ChipBadge(r.band, p.primary, p.primarySoft)
                                Spacer(Modifier.width(10.dp))
                                val radioText = if (r.mlo) {
                                    "Wi-Fi 7 · MLO · 多链路聚合"
                                } else {
                                    listOf(
                                        if (r.channel > 0) "信道 ${r.channel}" else "",
                                        if (r.widthMhz > 0) "${r.widthMhz}MHz" else "",
                                        if (r.txPowerDbm > 0) "${r.txPowerDbm}dBm" else ""
                                    ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "射频已启用" }
                                }
                                Text(radioText, fontSize = 12.sp, color = p.muted, modifier = Modifier.weight(1f), maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text("${r.clientCount} 终端", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                            }
                        }
                    }
                }
            }

            item {
                val modelName = i?.model?.takeIf { it.isNotBlank() } ?: "ZTEPlus ${s.version}"
                val storageTotal = if (s.pluginTotalBytes > 0) s.pluginTotalBytes else 64L * 1024 * 1024
                val storageFree = s.pluginFreeBytes.coerceAtLeast(0)
                val storageUsed = (storageTotal - storageFree).coerceAtLeast(0)
                val meshOnline = s.mesh.onlineCount
                val meshTotal = s.mesh.totalCount.coerceAtLeast(s.mesh.nodes.size)
                GlassCard(padding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenSystem() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconTile(Icons.Filled.Router, p.primary)
                        Spacer(Modifier.width(11.dp))
                        Text("路由器状态", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text)
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = p.muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(modelName, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.text,
                        letterSpacing = (-0.3).sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (s.uptimeSeconds > 0) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, null, tint = p.muted, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("运行时间 ${formatUptime(s.uptimeSeconds)}", fontSize = 12.sp, color = p.muted)
                        }
                    }

                    // CPU / 内存 / 存储：只渲染该机型上报了的指标
                    if (hasCpu || hasMem || hasStorage) {
                        Spacer(Modifier.height(14.dp))
                        CardDivider()
                        Spacer(Modifier.height(14.dp))
                        var firstMetric = true
                        if (hasCpu) {
                            StatusBarRow(
                                icon = Icons.Filled.Memory, label = "CPU 负载",
                                valueText = String.format("%.1f%%", cpu),
                                ratio = (cpu / 100.0).toFloat(),
                                color = if (cpu > 70) p.amber else p.primary
                            )
                            firstMetric = false
                        }
                        if (hasMem) {
                            if (!firstMetric) Spacer(Modifier.height(14.dp))
                            StatusBarRow(
                                icon = Icons.Filled.DeveloperBoard, label = "运行内存",
                                valueText = String.format("%.1f%%", memUsed.toFloat() / memTotal * 100f),
                                ratio = memUsed.toFloat() / memTotal,
                                color = p.primary,
                                caption = "已用 ${formatMiB(memUsed)} / ${formatMiB(memTotal)}"
                            )
                            firstMetric = false
                        }
                        if (hasStorage) {
                            if (!firstMetric) Spacer(Modifier.height(14.dp))
                            val storageCaption = "已用 ${formatMiB(storageUsed)} / ${formatMiB(storageTotal)}" +
                                if (s.pluginInstalledBytes > 0) " · 扩展插件占用 ${formatMiB(s.pluginInstalledBytes)}" else ""
                            StatusBarRow(
                                icon = Icons.Filled.Storage, label = "可用存储空间",
                                valueText = "可用 ${formatMiB(storageFree)}",
                                ratio = storageUsed.toFloat() / storageTotal.coerceAtLeast(1),
                                color = p.primary,
                                caption = storageCaption
                            )
                        }
                    }

                    // Mesh 子路由：仅支持并启用了 Mesh 的机型显示
                    if (meshSupported) {
                        Spacer(Modifier.height(14.dp))
                        CardDivider()
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FixedIcon(Icons.Filled.Lan, p.soft)
                            Spacer(Modifier.width(9.dp))
                            Text("Mesh 子路由", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.text, modifier = Modifier.weight(1f))
                            val meshText = when {
                                meshTotal > 0 && meshOnline < meshTotal -> "$meshOnline / $meshTotal 台在线"
                                else -> "$meshOnline 台在线"
                            }
                            Text(meshText, fontSize = 12.sp, color = p.muted)
                        }
                        if (s.mesh.nodes.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            s.mesh.nodes.forEach { n ->
                                InsetBox(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), radius = 14.dp, pad = 12.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Dot(if (n.online) p.green else p.muted, 8)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(n.name.ifBlank { n.model.ifBlank { n.mac } }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                                color = p.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            val detail = listOf(
                                                when (n.backhaul.lowercase()) {
                                                    "wired" -> "有线"
                                                    "wireless", "wifi" -> "无线"
                                                    else -> n.backhaul.ifBlank { "未知" }
                                                },
                                                n.portLabel.ifBlank { n.interfaceName },
                                                formatLinkSpeed(n.linkMbps)
                                            ).filter { it.isNotBlank() }.joinToString(" · ")
                                            Text(if (n.online) detail else "离线 · $detail", fontSize = 11.sp, color = p.muted,
                                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        if (n.clientCount > 0) {
                                            Text("${n.clientCount} 台", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.soft)
                                            Spacer(Modifier.width(2.dp))
                                        }
                                        Icon(Icons.Filled.ChevronRight, null, tint = p.muted, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.height(8.dp))
                            Text("当前没有连接子路由", fontSize = 12.sp, color = p.muted)
                        }
                    }

                    // 连接数：部分机型不上报 conntrack 时隐藏
                    if (hasConntrack) {
                        Spacer(Modifier.height(14.dp))
                        CardDivider()
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FixedIcon(Icons.Filled.SettingsEthernet, p.soft)
                            Spacer(Modifier.width(9.dp))
                            Text("当前连接数", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.text, modifier = Modifier.weight(1f))
                            Text("${s.wan.conntrack}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.text)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    CardDivider()
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenSystem() }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FixedIcon(Icons.Filled.HealthAndSafety, p.soft)
                        Spacer(Modifier.width(9.dp))
                        Text("系统健康与体检", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.text, modifier = Modifier.weight(1f))
                        Text("查看状态", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.soft)
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = p.muted, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CardDivider() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
}

@Composable
private fun FixedIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
}

@Composable
private fun StatusBarRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    ratio: Float,
    color: Color,
    caption: String? = null
) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FixedIcon(icon, p.soft)
            Spacer(Modifier.width(9.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.text, modifier = Modifier.weight(1f))
            Text(valueText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.text)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(p.inset)
        ) {
            Box(
                Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(6.dp)
                    .clip(RoundedCornerShape(50)).background(color)
            )
        }
        if (!caption.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(caption, fontSize = 11.5.sp, color = p.muted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
