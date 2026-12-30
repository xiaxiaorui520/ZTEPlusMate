package com.rui.zteplus.mate.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.rui.zteplus.mate.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun NotificationsSubScreen(onToast: (String) -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.notifications() } }
        r.onSuccess { data = it }.onFailure { onToast(it.message ?: "加载失败") }
    }
    LaunchedEffect(Unit) { load() }
    fun action(msg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block() } }
            busy = false
            r.fold(onSuccess = { onToast(msg); load() }, onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    if (data == null) LoadingState("正在读取通知设置…")
    else {
        val j = data!!
        val channels = j.arr("channels")?.objects() ?: emptyList()
        val prefs = j.obj("preferences")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Notifications, "推送渠道", p.amber,
                        subtitle = "已开启 ${channels.count { it.bool("enabled") }} / ${channels.size}")
                    Spacer(Modifier.height(10.dp))
                    channels.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.str("id"), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                color = p.text, modifier = Modifier.weight(1f))
                            PillButton("测试", {
                                action("已发送测试消息") { ZteApi.post("/notifications/test", JSONObject().put("channel", c.str("id"))) }
                            }, enabled = !busy)
                            Spacer(Modifier.width(8.dp))
                            ZteSwitch(checked = c.bool("enabled"), enabled = !busy, onCheckedChange = { on ->
                                val map = JSONObject()
                                channels.forEach { map.put(it.str("id"), if (it.str("id") == c.str("id")) on else it.bool("enabled")) }
                                action(if (on) "已启用渠道" else "已关闭渠道") {
                                    ZteApi.patch("/notifications", JSONObject().put("channels", map))
                                }
                            })
                        }
                    }
                }
            }
            if (prefs != null) {
                item {
                    GlassCard {
                        CardTitle(Icons.Filled.Tune, "告警事件", p.primary)
                        Spacer(Modifier.height(10.dp))
                        prefs.keys().asSequence().sorted().forEach { k ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(k, fontSize = 12.sp, color = p.text, modifier = Modifier.weight(1f))
                                ZteSwitch(checked = prefs.bool(k), enabled = !busy, onCheckedChange = { on ->
                                    action("告警设置已更新") {
                                        ZteApi.patch("/notifications", JSONObject().put("preferences", JSONObject().put(k, on)))
                                    }
                                })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LabelRow("冷却时间（分钟）", "${j.integer("cooldown_minutes")}")
                        PillButton("设置 10 分钟冷却", {
                            action("冷却时间已设为 10 分钟") {
                                ZteApi.patch("/notifications", JSONObject().put("cooldown_minutes", 10))
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Notifications, "通知历史", p.violet,
                        subtitle = "${j.arr("history")?.length() ?: 0} 条")
                    val hist = j.arr("history")?.objects() ?: emptyList()
                    hist.take(20).forEach {
                        InsetBox(modifier = Modifier.padding(bottom = 6.dp), pad = 10.dp) {
                            Text(it.str("title", it.str("message", "-")), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.text)
                            Text(formatShortDate(it.str("time")), fontSize = 10.sp, color = p.muted)
                        }
                    }
                    if (hist.isEmpty()) EmptyState("暂无通知记录")
                }
            }
        }
    }
}

@Composable
fun AiSubScreen(onToast: (String) -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.aiInfo() } }
        r.onSuccess { data = it }.onFailure { onToast(it.message ?: "加载失败") }
    }
    LaunchedEffect(Unit) { load() }
    fun patch(msg: String, body: JSONObject) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ZteApi.patch("/ai", body) } }
            busy = false
            r.fold(onSuccess = { onToast(msg); load() }, onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    if (data == null) LoadingState("正在读取 AI 与 MCP 状态…")
    else {
        val j = data!!
        val tools = j.arr("tools")?.objects() ?: emptyList()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Psychology, "AI 与 MCP 接口", p.violet,
                        subtitle = "端点 ${j.str("endpoint_path", "/api/v1/mcp")}")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallMetric("工具总数", "${j.integer("tool_count")}", p.primary, Modifier.weight(1f))
                        SmallMetric("已启用", "${j.integer("enabled_tool_count")}", p.green, Modifier.weight(1f))
                        SmallMetric("写操作", "${j.integer("enabled_write_tools")}", p.amber, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("启用 MCP 接口", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = j.bool("enabled"), enabled = !busy, onCheckedChange = {
                            patch(if (it) "已启用 MCP 接口" else "已关闭 MCP 接口", JSONObject().put("enabled", it))
                        })
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("允许写入操作", fontSize = 13.5.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = j.bool("allow_write"), enabled = !busy, onCheckedChange = {
                            patch("写入权限已更新", JSONObject().put("allow_write", it))
                        })
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("允许原厂调参", fontSize = 13.5.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = j.bool("allow_stock_tuning"), enabled = !busy, onCheckedChange = {
                            patch("原厂调参权限已更新", JSONObject().put("allow_stock_tuning", it))
                        })
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Tune, "工具清单", p.primary, subtitle = "${tools.size} 个工具")
                    Spacer(Modifier.height(8.dp))
                    tools.forEachIndexed { idx, t ->
                        if (idx > 0) {
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.str("label", t.str("name")), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                                Spacer(Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ChipBadge(t.str("category"), p.primary, p.primarySoft)
                                    ChipBadge(if (t.bool("write")) "写操作" else "只读",
                                        if (t.bool("write")) p.amber else p.soft,
                                        if (t.bool("write")) p.amberSoft else p.inset)
                                    Text(t.str("name"), fontSize = 10.sp, color = p.muted, maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.size(22.dp).background(
                                if (t.bool("enabled")) p.greenSoft else p.inset,
                                androidx.compose.foundation.shape.CircleShape),
                                contentAlignment = Alignment.Center) {
                                Dot(if (t.bool("enabled")) p.green else p.muted, 7)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToolsSubScreen(onToast: (String) -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    var net by remember { mutableStateOf<JSONObject?>(null) }
    var auto by remember { mutableStateOf<JSONObject?>(null) }
    var ipv6 by remember { mutableStateOf<JSONObject?>(null) }
    var vendors by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) {
            runCatching {
                Tuple5(
                    runCatching { ZteApi.networkSummary() }.getOrDefault(JSONObject()),
                    runCatching { ZteApi.automation() }.getOrDefault(JSONObject()),
                    runCatching { ZteApi.ipv6Info() }.getOrDefault(JSONObject()),
                    runCatching { ZteApi.vendors() }.getOrDefault(JSONObject()),
                    true
                )
            }
        }
        r.onSuccess { (n, a, v6, vd, _) -> net = n; auto = a; ipv6 = v6; vendors = vd }
            .onFailure { onToast(it.message ?: "加载失败") }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        net?.let { n ->
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Tune, "网络概览", p.primary)
                    Spacer(Modifier.height(10.dp))
                    InsetBox {
                        LabelRow("IPv4 默认路由", if (n.bool("ipv4_default_route")) "正常" else "异常")
                        LabelRow("IPv6 默认路由", if (n.bool("ipv6_default_route")) "正常" else "异常")
                        val dhcp = n.obj("dhcp")
                        LabelRow("DHCP 地址池", "${dhcp?.integer("range_addresses") ?: 0} 个 · 已用 ${dhcp?.integer("observed_in_ranges") ?: 0}")
                    }
                    n.arr("band_quality")?.objects()?.forEach { b ->
                        Spacer(Modifier.height(8.dp))
                        InsetBox(pad = 10.dp) {
                            Text("${b.str("band")} 信号质量", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                            Text("${b.integer("stations")} 终端 · 弱信号 ${b.integer("weak_rssi")} · 低 SNR ${b.integer("low_snr")}",
                                fontSize = 10.sp, color = p.muted)
                        }
                    }
                }
            }
        }
        auto?.let { a ->
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Tune, "自动化与守护", p.green,
                        subtitle = "${a.arr("rules")?.length() ?: 0} 条规则")
                    val cur = a.obj("current")
                    InsetBox {
                        LabelRow("最近查询 / 失败", "${cur?.integer("recent_queries") ?: 0} / ${cur?.integer("recent_failures") ?: 0}")
                        LabelRow("最近重试", "${cur?.integer("recent_retries") ?: 0}")
                        LabelRow("上次列表更新", formatShortDate(cur?.str("last_feed_update") ?: ""))
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.Tune, "IPv6 与加速器", p.violet)
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    LabelRow("IPv6 状态", ipv6?.str("state", ipv6?.str("mode", "-") ?: "-") ?: "-")
                    LabelRow("UU 加速器", if (vendors?.obj("uu")?.bool("detected") == true) "已检测到" else "未检测到")
                    LabelRow("晚辰加速器", if (vendors?.obj("wanchen")?.bool("detected") == true) "已检测到" else "未检测到")
                    LabelRow("插件冲突", if (vendors?.bool("conflict") == true) "存在冲突" else "无")
                }
            }
        }
    }
}


@Composable
fun RemoteSubScreen(onToast: (String) -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    var side by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load() {
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.sideStore() } }
        r.onSuccess { side = it }.onFailure { onToast(it.message ?: "加载失败") }
    }
    LaunchedEffect(Unit) { load() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.Tune, "SideStore 反射组网", p.primary, subtitle = side?.str("iface", "sidestore"))
                Spacer(Modifier.height(12.dp))
                side?.let { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallMetric("状态", if (s.bool("running")) "运行中" else if (s.bool("enabled")) "已启用" else "关闭",
                            if (s.bool("running")) p.green else p.muted, Modifier.weight(1f))
                        SmallMetric("反射流量", formatBytes(s.longNum("bytes_reflected")), p.violet, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    InsetBox {
                        LabelRow("虚拟地址", s.str("target_ip", "-"))
                        LabelRow("硬件支持", if (s.bool("supported")) "支持" else "不支持")
                        LabelRow("反射包数", formatNum(s.integer("packets_reflected")))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("启用 SideStore", fontSize = 13.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = s.bool("enabled"), enabled = !busy, onCheckedChange = { on ->
                            busy = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { ZteApi.patch("/sidestore", JSONObject().put("enabled", on)) } }
                                busy = false
                                r.fold(onSuccess = { onToast(if (on) "SideStore 已启用" else "SideStore 已关闭"); load() },
                                    onFailure = { onToast(it.message ?: "操作失败") })
                            }
                        })
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.Tune, "访问方式", p.green)
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    LabelRow("本地面板", "${ZteApi.savedHost}/")
                    LabelRow("MCP 端点", "${ZteApi.savedHost}/api/v1/mcp")
                    LabelRow("实时遥测", "${ZteApi.savedHost}/api/v1/telemetry/stream")
                }
            }
        }
    }
}

@Composable
fun ThemeSubScreen(
    currentMode: ThemeMode,
    currentAccent: AccentStyle,
    onThemeChange: (ThemeMode, AccentStyle) -> Unit,
    refreshSeconds: Int = 5,
    onRefreshChange: ((Int) -> Unit)? = null,
    showAbout: Boolean = false,
    onToast: (String) -> Unit = {},
    topInset: Dp = 0.dp
) {
    val p = LocalPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.ColorLens, "配色风格", p.primary, subtitle = "MyWRT 风格液态玻璃")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterPill(m.label, currentMode == m) { onThemeChange(m, currentAccent) }
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.ColorLens, "主题色", p.violet, subtitle = "七种单色种子")
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentStyle.entries.forEach { a ->
                        val selected = currentAccent == a
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).clickable { onThemeChange(currentMode, a) }) {
                            Box(
                                Modifier.size(36.dp)
                                    .background(if (p.isDark) a.dark else a.light, CircleShape)
                                    .border(2.dp, if (selected) p.text else Color.Transparent, CircleShape)
                            ) {
                                if (selected) Dot(Color.White, 8)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(a.label, fontSize = 10.sp, color = if (selected) p.primary else p.muted,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.ColorLens, "效果预览", p.green)
                Spacer(Modifier.height(12.dp))
                InsetBox {
                    Text("网络总览", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigMetric("下载", "11.5", "MB/s", p.primary, modifier = Modifier.weight(1f))
                        BigMetric("上传", "3.52", "MB/s", p.upload, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    SmoothLineChart(
                        listOf(1f, 4f, 3f, 7f, 5f, 9f, 6f, 8f),
                        listOf(0.4f, 1f, 2f, 1.5f, 3f, 2f, 2.5f, 2f),
                        heightDp = 90
                    )
                }
            }
        }
        if (onRefreshChange != null) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Refresh, "刷新周期", p.amber, subtitle = "总览数据自动刷新间隔")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 5, 10, 30).forEach { sec ->
                            FilterPill("${sec} 秒", refreshSeconds == sec) { onRefreshChange(sec) }
                        }
                    }
                }
            }
        }
        if (showAbout) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Info, "关于", p.primary, subtitle = "ZTEPlus Mate")
                    Spacer(Modifier.height(12.dp))
                    InsetBox {
                        AboutRow("应用版本", com.rui.zteplus.mate.BuildConfig.VERSION_NAME)
                        AboutRow("作者", "Word麻鸭")
                        AboutRow("适配后台", "ZTEPlus 2.4.0 · /api/v1")
                        AboutDivider()
                        UpdateAboutRow(onToast = onToast)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = p.muted, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text)
    }
}

@Composable
private fun AboutDivider() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(p.border.copy(alpha = 0.7f)))
}
