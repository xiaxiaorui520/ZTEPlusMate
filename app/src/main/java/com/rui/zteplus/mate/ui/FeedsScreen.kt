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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.ZteApi
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun FeedListsTab(feeds: FeedBundleData?, busy: Boolean,
                          action: (String, suspend () -> Unit) -> Unit, onToast: (String) -> Unit) {
    val p = LocalPalette.current
    var customUrl by remember { mutableStateOf("") }
    var lookupDomain by remember { mutableStateOf("") }
    var lookupResult by remember { mutableStateOf<String?>(null) }
    var showPresets by remember { mutableStateOf(false) }
    val sources = feeds?.sources ?: emptyList()
    val presets = feeds?.presets ?: emptyList()
    val presetMap = presets.associateBy { it.id }
    val active = sources.filter { it.count > 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.ListAlt, "已安装列表", p.green,
                    subtitle = "${active.size} / 16 个列表 · 合并去重 ${formatNum(feeds?.merged ?: 0)} 条")
                Spacer(Modifier.height(10.dp))
                if (active.isEmpty()) EmptyState("尚未安装过滤列表")
                active.forEach { src ->
                    InsetBox(modifier = Modifier.padding(bottom = 8.dp), pad = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Dot(if (src.online) p.green else p.red, 7)
                            Spacer(Modifier.width(7.dp))
                            Text(presetMap[src.preset]?.name ?: "列表 ${src.key}", fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold, color = p.text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${formatNum(src.count)} 条", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.primary)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text("${if (src.online) "在线订阅" else "上次缓存"} · 更新 ${formatShortDate(src.updated)} · ${formatBytes(src.bytes)}",
                            fontSize = 10.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillButton("立即更新", {
                                action("已开始更新") { ZteApi.feedListAction(src.key, "refresh") }
                            }, enabled = !busy)
                            PillButton("停用", {
                                action("列表已停用") { ZteApi.feedListAction(src.key, "disable") }
                            }, tint = p.red, enabled = !busy)
                            PillButton("更换", { showPresets = true }, enabled = !busy)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("恢复上一版", {
                        action("已恢复上一版规则") { ZteApi.feedAction(JSONObject().put("action", "undo")) }
                    }, enabled = !busy, modifier = Modifier.weight(1f))
                    PillButton("一键更新全部", {
                        action("已更新全部列表") { ZteApi.feedAction(JSONObject().put("action", "refresh_all")) }
                    }, primary = true, enabled = !busy, modifier = Modifier.weight(1f))
                }
            }
        }

        feeds?.bundles?.takeIf { it.isNotEmpty() }?.let { bundles ->
            item {
                GlassCard {
                    CardTitle(Icons.Filled.AddCircle, "推荐组合包", p.violet, subtitle = "按场景一键安装")
                    Spacer(Modifier.height(10.dp))
                    bundles.forEach { b ->
                        val ids = b.arr("preset_ids")?.strings() ?: emptyList()
                        InsetBox(modifier = Modifier.padding(bottom = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(b.str("name"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    color = p.text, modifier = Modifier.weight(1f))
                                if (b.bool("recommended")) ChipBadge("推荐", p.primary, p.primarySoft)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(b.str("description"), fontSize = 11.sp, color = p.muted, lineHeight = 16.sp)
                            Spacer(Modifier.height(8.dp))
                            PillButton("安装组合（${ids.size} 个列表）", {
                                val arr = JSONArray().apply { ids.forEach { put(it) } }
                                action("已安装 ${b.str("name")}") {
                                    ZteApi.feedAction(JSONObject().put("action", "install_batch").put("presets", arr))
                                }
                            }, primary = true, enabled = !busy)
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                CardTitle(Icons.Filled.AddCircle, "导入自定义列表", p.primary, subtitle = "支持 Adblock / uBlock 规则与 hosts 格式")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = customUrl, onValueChange = { customUrl = it },
                    placeholder = { Text("https://example.com/rules.txt", fontSize = 12.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PillButton("预览并导入", {
                    val u = customUrl.trim()
                    if (u.isNotBlank()) action("规则预览已加载，请确认应用") {
                        ZteApi.feedAction(JSONObject().put("action", "preview").put("url", u))
                    }
                }, primary = true, enabled = !busy && customUrl.isNotBlank(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PillButton("保存并应用预览规则", {
                    action("自定义规则已应用") { ZteApi.feedAction(JSONObject().put("action", "apply")) }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            GlassCard {
                CardTitle(Icons.Filled.Search, "域名命中查询", p.amber, subtitle = "检查域名被哪条规则拦截")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = lookupDomain, onValueChange = { lookupDomain = it },
                    placeholder = { Text("输入域名，如 ads.example.com", fontSize = 12.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PillButton("查询", {
                    val d = lookupDomain.trim()
                    if (d.isNotBlank()) {
                        action("查询完成") {
                            val r = ZteApi.feedAction(JSONObject().put("action", "lookup").put("domain", d))
                            lookupResult = r.toString(2)
                        }
                    }
                }, primary = true, enabled = !busy && lookupDomain.isNotBlank())
                if (lookupResult != null) {
                    Spacer(Modifier.height(8.dp))
                    InsetBox {
                        Text(lookupResult!!.take(900), fontSize = 10.sp, color = p.soft)
                    }
                }
            }
        }

        if (presets.isNotEmpty()) {
            item {
                GlassCard {
                    CardTitle(Icons.Filled.ListAlt, "内置预设规则", p.blue, subtitle = "${presets.size} 个可选来源")
                    Spacer(Modifier.height(10.dp))
                    presets.forEach { ps ->
                        InsetBox(modifier = Modifier.padding(bottom = 8.dp), pad = 10.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(ps.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (ps.recommended) ChipBadge("推荐", p.green, p.greenSoft)
                            }
                            Text(ps.description.take(110), fontSize = 10.sp, color = p.muted, lineHeight = 15.sp)
                            Spacer(Modifier.height(6.dp))
                            PillButton("安装", {
                                action("已安装 ${ps.name}") {
                                    ZteApi.feedAction(JSONObject().put("action", "install").put("preset", ps.id))
                                }
                            }, enabled = !busy)
                        }
                    }
                }
            }
        }
    }

    if (showPresets) {
        AlertDialog(
            onDismissRequest = { showPresets = false },
            title = { Text("选择要更换的预设规则", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(presets) { ps ->
                        TextButton(onClick = {
                            showPresets = false
                            action("已安装 ${ps.name}") {
                                ZteApi.feedAction(JSONObject().put("action", "install").put("preset", ps.id))
                            }
                        }) {
                            Text(ps.name, fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPresets = false }) { Text("关闭") } }
        )
    }
}

@Composable
internal fun FilterLogsTab(logs: JSONArray, busy: Boolean, action: (String, suspend () -> Unit) -> Unit) {
    val p = LocalPalette.current
    val entries = (0 until logs.length()).mapNotNull { logs.optJSONObject(it) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard {
                CardTitle(Icons.Filled.ListAlt, "拦截日志", p.red, subtitle = "最近 ${entries.size} 条记录")
                Spacer(Modifier.height(10.dp))
                PillButton("清空日志", {
                    action("过滤日志已清空") { ZteApi.delete("/adblock/logs") }
                }, tint = p.red, enabled = !busy && entries.isNotEmpty())
            }
        }
        itemsIndexed(entries) { _, e ->
            GlassCard(padding = 12.dp, radius = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (e.str("action") == "blocked" || e.str("action") == "nxdomain") p.red else p.green, 7)
                    Spacer(Modifier.width(8.dp))
                    Text(e.str("domain", e.str("qname", "-")), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatTimeShort(e.str("time")), fontSize = 10.sp, color = p.muted)
                }
                val reason = e.str("reason", e.str("action", ""))
                if (reason.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("${reason} · ${e.str("client", e.str("src", ""))}", fontSize = 10.sp, color = p.muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (entries.isEmpty()) item { EmptyState("暂无拦截日志") }
    }
}
