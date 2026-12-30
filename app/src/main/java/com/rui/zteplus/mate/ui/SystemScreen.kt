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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.HealthInfo
import com.rui.zteplus.mate.Snapshot
import com.rui.zteplus.mate.SystemInfo
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun SystemScreen(onToast: (String) -> Unit, onLogout: () -> Unit, topInset: Dp = 0.dp) {
    val p = LocalPalette.current
    var info by remember { mutableStateOf<SystemInfo?>(null) }
    var health by remember { mutableStateOf<HealthInfo?>(null) }
    var recovery by remember { mutableStateOf<JSONObject?>(null) }
    var snapshots by remember { mutableStateOf<List<Snapshot>>(emptyList()) }
    var updateInfo by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var snapDialog by remember { mutableStateOf(false) }
    var snapName by remember { mutableStateOf("") }
    var passDialog by remember { mutableStateOf(false) }
    var curPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val i = ZteApi.systemInfo()
                val h = runCatching { ZteApi.health() }.getOrDefault(HealthInfo("-", "-", false, false))
                val rec = runCatching { ZteApi.get("/recovery") }.getOrDefault(JSONObject())
                val (_, snaps) = runCatching { ZteApi.snapshots() }.getOrDefault(Pair(JSONObject(), emptyList<Snapshot>()))
                val upd = runCatching { ZteApi.systemUpdate() }.getOrNull()
                Tuple5(i, h, rec, snaps, upd)
            }
        }
        r.fold(onSuccess = { (i, h, rec, snaps, upd) ->
            info = i; health = h; recovery = rec; snapshots = snaps; updateInfo = upd; error = null
        }, onFailure = { error = it.message })
        loading = false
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

    if (loading) LoadingState("正在读取系统信息…")
    else if (error != null && info == null) ErrorState(error!!) { loading = true; scope.launch { load() } }
    else {
        val i = info
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (i != null) {
                item {
                    GlassCard {
                        CardTitle(Icons.Filled.Router, "构建与硬件", p.primary,
                            subtitle = "ZTEPlus ${updateInfo?.str("version") ?: ""} · ${i.model}")
                        Spacer(Modifier.height(12.dp))
                        InsetBox {
                            LabelRow("原厂固件", i.firmware)
                            LabelRow("内核 / API", "${i.kernel} · ${i.apiVersion}")
                            LabelRow("运行时间", formatUptime(i.uptimeSeconds))
                            LabelRow("处理器", "${i.cpuName} · ${i.cpuCores} 核")
                            LabelRow("内存 / 闪存", "${i.ramMb} MB / ${i.flashMb} MB")
                            LabelRow("USB 接口", if (i.usbPresent) "${i.usbPorts} 个" else "未检测到")
                        }
                    }
                }
                item {
                    GlassCard {
                        CardTitle(Icons.Filled.HealthAndSafety, "健康中心", p.green,
                            subtitle = "状态 ${health?.status ?: "-"} · ${health?.mode ?: "-"}")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallMetric("安全护盾", if (health?.secGuard == true) "正常" else "关闭", p.green, Modifier.weight(1f))
                            SmallMetric("120 秒崩溃", "${recovery?.integer("crashes_in_120s") ?: 0}", p.amber, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("系统体检", { action("系统体检已执行") { ZteApi.post("/system/doctor") } },
                                primary = true, enabled = !busy, modifier = Modifier.weight(1f))
                            PillButton("同步时间", { action("系统时间已同步") { ZteApi.post("/system/clock/sync") } },
                                enabled = !busy, modifier = Modifier.weight(1f))
                        }
                        if (health?.safeMode == true) {
                            Spacer(Modifier.height(8.dp))
                            PillButton("退出安全模式", { action("已退出安全模式") { ZteApi.post("/recovery/exit-safe-mode") } },
                                tint = p.red, enabled = !busy, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                item {
                    GlassCard {
                        CardTitle(Icons.Filled.Memory, "网口与无线", p.violet,
                            subtitle = "${i.ports.count { it.linkUp }} / ${i.ports.size} 个网口已连接")
                        Spacer(Modifier.height(10.dp))
                        i.ports.forEach { port ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Dot(if (port.linkUp) p.green else p.muted, 7)
                                Spacer(Modifier.width(8.dp))
                                Text(port.name, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                    color = p.text, modifier = Modifier.weight(1f))
                                Text("${port.role.uppercase()} · ${port.maxSpeedMbps} Mbps", fontSize = 11.sp, color = p.muted)
                            }
                        }
                        if (i.radios.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            i.radios.forEach { r ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ChipBadge(r.band, p.primary, p.primarySoft)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (r.mlo) "Wi-Fi 7 MLO" else "信道 ${r.channel} · ${r.widthMhz} MHz · ${r.txPowerDbm} dBm",
                                        fontSize = 11.sp, color = p.muted, modifier = Modifier.weight(1f))
                                    Text("${r.clientCount} 终端", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.text)
                                }
                            }
                        }
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Backup, "配置快照", p.amber, subtitle = "${snapshots.size} 个已保存")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("保存当前快照", { snapDialog = true }, primary = true,
                            enabled = !busy, modifier = Modifier.weight(1f))
                        PillButton("备份到 USB", {
                            action("配置已同步到 USB") {
                                ZteApi.post("/system/backup/usb", JSONObject().put("include_secrets", false))
                            }
                        }, enabled = !busy, modifier = Modifier.weight(1f))
                    }
                    snapshots.forEach { sn ->
                        Spacer(Modifier.height(8.dp))
                        InsetBox(pad = 10.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(sn.name.ifBlank { "快照 ${sn.id.take(8)}" }, fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold, color = p.text, maxLines = 1)
                                    Text("${formatShortDate(sn.createdAt)} · ${formatBytes(sn.sizeBytes)}${if (sn.pinned) " · 已锁定" else ""}",
                                        fontSize = 10.sp, color = p.muted)
                                }
                                PillButton(if (sn.pinned) "解锁" else "锁定", {
                                    action(if (sn.pinned) "已解锁快照" else "已锁定快照") {
                                        ZteApi.post("/system/snapshots/${enc(sn.id)}/pin", JSONObject().put("pinned", !sn.pinned))
                                    }
                                }, enabled = !busy)
                                Spacer(Modifier.width(4.dp))
                                PillButton("删除", {
                                    action("快照已删除") { ZteApi.delete("/system/snapshots/${enc(sn.id)}") }
                                }, tint = p.red, enabled = !busy && !sn.pinned)
                            }
                        }
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle(Icons.Filled.SystemUpdate, "程序版本", p.primary,
                        subtitle = "ZTEPlus ${updateInfo?.str("version") ?: "2.4.0"}")
                    Spacer(Modifier.height(10.dp))
                    updateInfo?.obj("last_check")?.let { lc ->
                        InsetBox {
                            LabelRow("当前构建", lc.str("current_build"))
                            LabelRow("最新版本", lc.str("latest_version"))
                            LabelRow("发布时间", formatShortDate(lc.str("published_at")))
                            LabelRow("检查状态", if (lc.bool("has_update")) "有新版本可用" else "已是最新")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("检查更新", {
                        action("版本检查已触发") {
                            ZteApi.post("/system/update/check", JSONObject().put("manifest_url", ""))
                        }
                    }, primary = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                }
            }
            item {
                GlassCard {
                    CardTitle(Icons.Filled.Computer, "账号与连接", p.violet, subtitle = "${ZteApi.savedHost} · admin")
                    Spacer(Modifier.height(10.dp))
                    PillButton("修改后台密码", { passDialog = true }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("退出登录", { ZteApi.logout(); onLogout() }, tint = p.red, modifier = Modifier.weight(1f))
                        PillButton("登出全部设备", {
                            action("已登出所有会话") { ZteApi.post("/auth/logout-all"); ZteApi.logout() }
                            onLogout()
                        }, tint = p.red, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (snapDialog) {
        AlertDialog(
            onDismissRequest = { snapDialog = false },
            title = { Text("保存配置快照", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = snapName, onValueChange = { snapName = it },
                    label = { Text("快照名称（选填）") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    snapDialog = false
                    action("配置快照已保存") { ZteApi.post("/system/snapshots", JSONObject().put("name", snapName.trim())) }
                    snapName = ""
                }) { Text("保存", color = p.primary) }
            },
            dismissButton = { TextButton(onClick = { snapDialog = false }) { Text("取消") } }
        )
    }
    if (passDialog) {
        AlertDialog(
            onDismissRequest = { passDialog = false },
            title = { Text("修改后台密码", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = curPass, onValueChange = { curPass = it }, label = { Text("当前密码") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = newPass, onValueChange = { newPass = it }, label = { Text("新密码") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    passDialog = false
                    action("密码已修改，请重新登录") {
                        ZteApi.post("/auth/password", JSONObject().put("current_password", curPass).put("new_password", newPass))
                        ZteApi.setConnection(ZteApi.savedHost, newPass, ZteApi.savedRemember)
                        ZteApi.logout()
                    }
                    onLogout(); curPass = ""; newPass = ""
                }) { Text("确认修改", color = p.primary) }
            },
            dismissButton = { TextButton(onClick = { passDialog = false }) { Text("取消") } }
        )
    }
}

private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
