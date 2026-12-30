package com.rui.zteplus.mate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.rui.zteplus.mate.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.ManageHistory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.OutlinedTextField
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
import com.rui.zteplus.mate.DnsHost
import com.rui.zteplus.mate.DnsPreset
import com.rui.zteplus.mate.FeedPreset
import com.rui.zteplus.mate.FeedSource
import com.rui.zteplus.mate.Status
import com.rui.zteplus.mate.UpstreamHealth
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class DnsBundleData(
    val config: JSONObject,
    val presets: List<DnsPreset>,
    val health: List<UpstreamHealth>,
    val cache: JSONObject,
    val hosts: List<DnsHost>,
    val running: Boolean,
    val appliedStrategy: String
) {
    companion object {
        fun from(j: JSONObject): DnsBundleData {
            val c = j.obj("config") ?: JSONObject()
            return DnsBundleData(
                config = c,
                presets = j.arr("presets")?.objects()?.map { DnsPreset.from(it) } ?: emptyList(),
                health = j.arr("upstreams_health")?.objects()?.map { UpstreamHealth.from(it) } ?: emptyList(),
                cache = j.obj("cache") ?: JSONObject(),
                hosts = c.arr("hosts")?.objects()?.map { DnsHost.from(it) } ?: emptyList(),
                running = j.bool("running"),
                appliedStrategy = j.str("applied_strategy", c.str("strategy"))
            )
        }
    }
}

internal data class FeedBundleData(
    val merged: Int,
    val meta: JSONObject,
    val sources: List<FeedSource>,
    val presets: List<FeedPreset>,
    val bundles: List<JSONObject>
) {
    companion object {
        fun from(j: JSONObject): FeedBundleData {
            val meta = j.obj("meta") ?: JSONObject()
            val srcs = mutableListOf<FeedSource>()
            j.obj("sources")?.let { s ->
                s.keys().asSequence().sorted().forEach { k ->
                    s.optJSONObject(k)?.let { srcs.add(FeedSource.from(k, it)) }
                }
            }
            return FeedBundleData(
                merged = j.integer("merged"),
                meta = meta,
                sources = srcs.sortedByDescending { it.count },
                presets = j.arr("presets")?.objects()?.map { FeedPreset.from(it) } ?: emptyList(),
                bundles = meta.arr("bundles")?.objects() ?: emptyList()
            )
        }
    }
}

@Composable
fun AdblockScreen(onToast: (String) -> Unit, refreshTick: Int = 0) {
    val p = LocalPalette.current
    var tab by remember { mutableStateOf("域名过滤") }
    var status by remember { mutableStateOf<Status?>(null) }
    var dns by remember { mutableStateOf<DnsBundleData?>(null) }
    var feeds by remember { mutableStateOf<FeedBundleData?>(null) }
    var logs by remember { mutableStateOf<JSONArray>(JSONArray()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val s = runCatching { ZteApi.status() }.getOrDefault(Status.from(JSONObject()))
                val d = runCatching { DnsBundleData.from(ZteApi.dns()) }.getOrNull()
                val f = runCatching { FeedBundleData.from(ZteApi.feedInfo()) }.getOrNull()
                val l = runCatching { ZteApi.adblockLogs(50) }.getOrNull() ?: JSONArray()
                Tuple4(s, d, f, l)
            }
        }
        r.fold(onSuccess = { (s, d, f, l) ->
            status = s; dns = d; feeds = f; logs = l; error = null
        }, onFailure = { error = it.message })
        loading = false
    }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(refreshTick) { if (refreshTick > 0) { loading = true; load() } }

    fun action(msg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block() } }
            busy = false
            r.fold(onSuccess = { onToast(msg); load() }, onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(glassHeaderTopPadding()))
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("域名过滤", "DNS 优选", "内网域名", "过滤列表", "过滤日志").forEach {
                FilterPill(it, tab == it) { tab = it }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (loading) LoadingState("正在读取过滤配置…")
        else if (error != null && status == null) ErrorState(error!!) { loading = true; scope.launch { load() } }
        else {
            when (tab) {
                "域名过滤" -> FilterOverviewTab(status?.adblock, feeds, busy, ::action)
                "DNS 优选" -> DnsOptimizeTab(dns, busy, ::action)
                "内网域名" -> DnsHostsTab(dns, busy, ::action)
                "过滤列表" -> FeedListsTab(feeds, busy, ::action, onToast)
                "过滤日志" -> FilterLogsTab(logs, busy, ::action)
            }
        }
    }
}


@Composable
private fun FilterOverviewTab(a: com.rui.zteplus.mate.AdblockInfo?, feeds: FeedBundleData?,
                              busy: Boolean, action: (String, suspend () -> Unit) -> Unit) {
    val p = LocalPalette.current
    if (a == null) { EmptyState("暂无过滤状态"); return }
    var domainInput by remember { mutableStateOf("") }
    var listMode by remember { mutableStateOf("黑名单") }
    var refreshHours by remember { mutableStateOf((feeds?.meta?.integer("refresh_hours") ?: 24).toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.Shield, "过滤列表", p.green,
                    subtitle = "合并去重后 ${formatNum(feeds?.merged ?: a.blocklistDomains)} 条规则 · 已启用 ${feeds?.sources?.count { it.count > 0 } ?: 0} / 16 个列表")
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("域名过滤", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                        Text(if (a.paused) "已暂停${if (a.pauseRemaining > 0) " · 剩余 ${formatUptime(a.pauseRemaining.toLong())}" else ""}"
                             else if (a.enabled) "过滤中 · ${a.blockMode}" else "已关闭",
                            fontSize = 11.sp, color = p.muted)
                    }
                    ZteSwitch(checked = a.enabled, enabled = !busy, onCheckedChange = {
                        action(if (it) "已开启域名过滤" else "已关闭域名过滤") {
                            ZteApi.patch("/adblock", JSONObject().put("enabled", it))
                        }
                    })
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallMetric("今日拦截", formatNum(a.blockedToday), p.red, Modifier.weight(1f))
                    SmallMetric("今日放行", formatNum(a.allowedToday), p.green, Modifier.weight(1f))
                }
                val meta = feeds?.meta
                if (meta != null) {
                    Spacer(Modifier.height(12.dp))
                    MeterRow("去重规则预算", "${formatNum(meta.integer("merged_rules"))} / ${formatNum(meta.integer("max_rules"))} 条",
                        meta.integer("merged_rules").toFloat() / meta.integer("max_rules").coerceAtLeast(1),
                        p.primary)
                    MeterRow("规则缓存空间", "${formatBytes(meta.longNum("flash_used_bytes"))} / ${formatBytes(meta.longNum("flash_budget_bytes"))}",
                        meta.longNum("flash_used_bytes").toFloat() / meta.longNum("flash_budget_bytes").coerceAtLeast(1),
                        p.violet)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (a.paused) "立即恢复" else "暂停过滤 10 分钟", {
                        if (a.paused) action("已恢复域名过滤") { ZteApi.post("/adblock/resume") }
                        else action("已暂停过滤 10 分钟") { ZteApi.post("/adblock/pause", JSONObject().put("minutes", 10)) }
                    }, primary = true, enabled = !busy && (a.paused || a.enabled), modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            GlassCard {
                CardTitle(Icons.Filled.ListAlt, "统一自动更新", p.primary,
                    subtitle = "统一管理在线列表 · 下次 ${formatShortDate(feeds?.meta?.str("next_refresh") ?: "")}")
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    Text("自动刷新周期（小时，0 为关闭）", fontSize = 11.sp, color = p.muted)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = refreshHours, onValueChange = { refreshHours = it },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("0" to "关闭", "12" to "12 小时", "24" to "每天", "72" to "每 3 天").forEach { (v, label) ->
                            FilterPill(label, refreshHours == v) { refreshHours = v }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("保存周期", {
                            val h = refreshHours.toIntOrNull() ?: 24
                            action("自动更新周期已保存") {
                                ZteApi.feedAction(JSONObject().put("action", "settings")
                                    .put("auto_refresh", h > 0).put("hours", h))
                            }
                        }, enabled = !busy, modifier = Modifier.weight(1f))
                        PillButton("全部立即更新", {
                            action("已开始更新全部列表") { ZteApi.feedAction(JSONObject().put("action", "refresh_all")) }
                        }, primary = true, enabled = !busy, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            GlassCard {
                CardTitle(Icons.Filled.Shield, "自定义黑白名单", p.amber,
                    subtitle = "白名单 ${a.whitelistDomains} · 黑名单 ${a.blacklistDomains}")
                Spacer(Modifier.height(10.dp))
                SegmentControl(listOf("黑名单", "白名单"), listMode) { listMode = it }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = domainInput, onValueChange = { domainInput = it },
                    placeholder = { Text("输入域名，如 example.com", fontSize = 12.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PillButton("添加到$listMode", {
                    val d = domainInput.trim()
                    if (d.isNotBlank()) action("已添加 $d") {
                        val path = if (listMode == "白名单") "/adblock/whitelist" else "/adblock"
                        ZteApi.post(path, JSONObject().put("domain", d))
                    }
                    domainInput = ""
                }, primary = true, enabled = !busy && domainInput.isNotBlank(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("规则文件：${a.lists.joinToString("、").ifBlank { "-" }}", fontSize = 10.sp, color = p.muted)
            }
        }
    }
}

@Composable
private fun DnsOptimizeTab(dns: DnsBundleData?, busy: Boolean, action: (String, suspend () -> Unit) -> Unit) {
    val p = LocalPalette.current
    if (dns == null) { EmptyState("暂无 DNS 配置"); return }
    var selectedUpstreams by remember(dns.config) {
        mutableStateOf(dns.config.arr("upstreams")?.strings()?.toSet() ?: emptySet())
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.Dns, "DNS 运行状态", p.primary,
                    subtitle = "策略 ${dns.appliedStrategy} · ${if (dns.running) "运行中" else "未运行"}")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallMetric("缓存条目", "${dns.cache.integer("entries")}/${dns.cache.integer("capacity")}", p.primary, Modifier.weight(1f))
                    SmallMetric("缓存命中率", "${String.format("%.0f", dns.cache.num("hit_rate") * 100)}%", p.green, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("探测上游", {
                        action("上游探测完成") { ZteApi.dnsOptimizeProbe(JSONObject()) }
                    }, primary = true, enabled = !busy, modifier = Modifier.weight(1f))
                    PillButton("清理缓存", {
                        action("DNS 缓存已清理") { ZteApi.post("/dns/cache/clear") }
                    }, enabled = !busy, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("DNS 缓存", fontSize = 13.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = dns.config.bool("cache_enabled"), enabled = !busy, onCheckedChange = {
                            action(if (it) "已开启 DNS 缓存" else "已关闭 DNS 缓存") {
                                ZteApi.patch("/dns", JSONObject().put("cache_enabled", it))
                            }
                        })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("拒绝 QUIC", fontSize = 13.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = dns.config.bool("quic_reject"), enabled = !busy, onCheckedChange = {
                            action(if (it) "已开启拒绝 QUIC" else "已关闭拒绝 QUIC") {
                                ZteApi.patch("/dns", JSONObject().put("quic_reject", it))
                            }
                        })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("防 DNS 污染", fontSize = 13.sp, color = p.text, modifier = Modifier.weight(1f))
                        ZteSwitch(checked = dns.config.bool("anti_pollution"), enabled = !busy, onCheckedChange = {
                            action(if (it) "已开启防污染" else "已关闭防污染") {
                                ZteApi.patch("/dns", JSONObject().put("anti_pollution", it))
                            }
                        })
                    }
                }
            }
        }
        if (dns.health.isNotEmpty()) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Dns, "上游健康状态", p.upload, subtitle = "${dns.health.size} 个上游")
                    Spacer(Modifier.height(10.dp))
                    dns.health.forEach { h ->
                        InsetBox(modifier = Modifier.padding(bottom = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Dot(if (h.errors > 0 && h.queries > 0) p.red else p.green, 7)
                                Spacer(Modifier.width(8.dp))
                                Text(h.name.ifBlank { h.address }, fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold, color = p.text, modifier = Modifier.weight(1f))
                                Text("${h.ewmaMs.toInt()} ms", fontSize = 11.sp, color = p.muted)
                            }
                            Text("${h.address} · 查询 ${h.queries} · 错误 ${h.errors}", fontSize = 10.sp, color = p.muted)
                            if (h.lastError.isNotBlank()) {
                                Text(h.lastError.take(90), fontSize = 10.sp, color = p.red, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.Dns, "预设上游 DNS", p.violet,
                    subtitle = "勾选后保存到自定义上游（${selectedUpstreams.size} 个）")
                Spacer(Modifier.height(10.dp))
                dns.presets.take(25).forEach { u ->
                    val checked = u.address in selectedUpstreams
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(u.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.text, maxLines = 1)
                            Text("${u.address.ifBlank { u.id }} · ${u.protocol.uppercase()} · ${u.note}",
                                fontSize = 10.sp, color = p.muted, maxLines = 1)
                        }
                        ZteSwitch(checked = checked, onCheckedChange = {
                            selectedUpstreams = if (it) selectedUpstreams + u.address else selectedUpstreams - u.address
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("应用所选上游", {
                    val arr = JSONArray().apply { selectedUpstreams.forEach { put(it) } }
                    action("自定义上游已保存") { ZteApi.patch("/dns", JSONObject().put("upstreams", arr)) }
                }, primary = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DnsHostsTab(dns: DnsBundleData?, busy: Boolean, action: (String, suspend () -> Unit) -> Unit) {
    val p = LocalPalette.current
    var domain by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf("") }
    val hosts = dns?.hosts ?: emptyList()
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Lan, "内网域名解析", p.primary, subtitle = "${hosts.size} 条自定义映射")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = domain, onValueChange = { domain = it },
                        placeholder = { Text("域名，如 nas.local", fontSize = 12.sp) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ip, onValueChange = { ip = it },
                        placeholder = { Text("IP 地址，如 192.168.1.10", fontSize = 12.sp) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    PillButton("添加内网域名", {
                        val d = domain.trim(); val addr = ip.trim()
                        if (d.isNotBlank() && addr.isNotBlank()) {
                            action("内网域名已保存") {
                                ZteApi.patch("/dns", JSONObject().put("hosts", JSONArray().apply {
                                    hosts.forEach { put(DnsHost.toJson(it)) }
                                    put(DnsHost.toJson(DnsHost(d, addr)))
                                }))
                            }
                            domain = ""; ip = ""
                        }
                    }, primary = true, enabled = !busy && domain.isNotBlank() && ip.isNotBlank(),
                        modifier = Modifier.fillMaxWidth())
                }
            }
            items(hosts.size) { idx ->
                val h = hosts[idx]
                GlassCard(padding = 12.dp, radius = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(h.domain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                            Text(h.ip, fontSize = 11.sp, color = p.muted)
                        }
                        PillButton("删除", {
                            action("内网域名已删除") {
                                ZteApi.patch("/dns", JSONObject().put("hosts", JSONArray().apply {
                                    hosts.filterIndexed { i, _ -> i != idx }.forEach { put(DnsHost.toJson(it)) }
                                }))
                            }
                        }, tint = p.red)
                    }
                }
            }
        }
    }
}
