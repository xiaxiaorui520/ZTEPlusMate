package com.rui.zteplus.mate.ui

import com.rui.zteplus.mate.*
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.Device
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun PluginConfigScreen(
    pluginId: String,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
    topInset: Dp = 0.dp
) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error: String? by remember { mutableStateOf(null) }
    var autostart by remember { mutableStateOf(false) }
    var mcpEnabled by remember { mutableStateOf(false) }
    var autoUpdate by remember { mutableStateOf(false) }
    var dnsScope by remember { mutableStateOf("off") }
    var redirectScope by remember { mutableStateOf("off") }
    val configFiles = remember { mutableStateMapOf<String, String>() }
    val values = remember { mutableStateMapOf<String, String>() }
    var selectedFile by remember { mutableStateOf("") }
    var devices by remember { mutableStateOf<List<Device>>(emptyList()) }
    val selectedDevices = remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(pluginId) {
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val list = ZteApi.rpkgRaw()
                val it = (0 until list.length()).mapNotNull { list.optJSONObject(it) }
                    .firstOrNull { it.str("id") == pluginId }
                    ?: throw Exception("未找到插件 $pluginId")
                val cfg = ZteApi.pluginConfig(pluginId)
                val devs = runCatching { ZteApi.devices() }.getOrDefault(emptyList())
                Triple(it, cfg, devs)
            }
        }
        r.fold(onSuccess = { (plug, cfg, devs) ->
            raw = plug
            devices = devs
            val mf = plug.optJSONObject("manifest") ?: JSONObject()
            autostart = plug.bool("autostart")
            mcpEnabled = plug.bool("mcp_enabled")
            autoUpdate = plug.bool("auto_update")
            val nc = plug.optJSONObject("network_config")
            dnsScope = nc?.str("dns_scope", "off") ?: "off"
            redirectScope = nc?.str("redirect_scope", "off") ?: "off"
            val devArr = nc?.optJSONArray("devices")
            selectedDevices.value = (0 until (devArr?.length() ?: 0)).mapNotNull { devArr?.optString(it) }.toSet()

            val files = cfg.optJSONObject("config_files") ?: JSONObject()
            val names = mutableListOf<String>()
            plug.optJSONArray("config_file_names")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { names.add(it) }
            }
            mf.optJSONArray("config_files")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { names.add(it) }
            }
            files.keys().forEach { if (it !in names) names.add(it) }
            configFiles.clear()
            names.distinct().forEach { name -> configFiles[name] = files.optString(name) }
            selectedFile = names.firstOrNull().orEmpty()

            values.clear()
            plug.optJSONObject("config")?.let { c ->
                c.keys().forEach { k -> values[k] = c.optString(k) }
            }
            error = null
        }, onFailure = {
            error = it.message ?: "配置加载失败"
            onToast(error!!)
            onClose()
        })
        loading = false
    }

    fun save(restart: Boolean) {
        if (busy) return
        val plug = raw ?: return
        busy = true
        val mf = plug.optJSONObject("manifest") ?: JSONObject()
        val net = mf.optJSONObject("network")
        val hasNetwork = (net?.optInt("auto_dns_port", 0) ?: 0) > 0 ||
            (net?.optBoolean("auto_redirect_tcp") == true) ||
            (net?.optBoolean("auto_redirect_udp") == true) ||
            (net?.optInt("redirect_tcp_port", 0) ?: 0) > 0
        val body = JSONObject()
            .put("autostart", autostart)
            .put("mcp_enabled", mcpEnabled)
            .put("restart", restart)
        if (values.isNotEmpty()) {
            body.put("values", JSONObject().apply { values.forEach { (k, v) -> put(k, v) } })
        }
        if (configFiles.isNotEmpty()) {
            body.put("files", JSONObject().apply { configFiles.forEach { (k, v) -> put(k, v) } })
        }
        if (plug.bool("can_auto_update")) body.put("auto_update", autoUpdate)
        if (hasNetwork) {
            body.put("network", JSONObject()
                .put("dns_scope", dnsScope)
                .put("redirect_scope", redirectScope)
                .put("devices", JSONArray().apply { selectedDevices.value.forEach { put(it) } }))
        }
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ZteApi.savePluginConfig(pluginId, body) } }
            busy = false
            r.fold(
                onSuccess = { onToast(if (restart) "配置已保存并重启插件" else "配置已保存") },
                onFailure = { onToast(it.message ?: "保存失败") }
            )
        }
    }

    val plug = raw
    val mf = plug?.optJSONObject("manifest")
    val net = mf?.optJSONObject("network")
    val plugName = mf?.str("name", pluginId) ?: "插件配置"
    val hasNetwork = (net?.optInt("auto_dns_port", 0) ?: 0) > 0 ||
        (net?.optBoolean("auto_redirect_tcp") == true) ||
        (net?.optBoolean("auto_redirect_udp") == true) ||
        (net?.optInt("redirect_tcp_port", 0) ?: 0) > 0 ||
        dnsScope != "off" || redirectScope != "off"

    // 顶部由统一的固定透明毛玻璃栏覆盖，列表从玻璃栏下方开始并可滚到栏后被模糊
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg, p.bgGradientEnd)))) {
        if (loading) LoadingState("正在读取插件配置…")
        else if (plug == null) ErrorState(error ?: "无法读取插件信息") { }
        else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, topInset, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard {
                        CardTitle(Icons.Filled.Settings, plugName, p.primary,
                            subtitle = "v${mf?.str("version") ?: "-"} · 作者 ${mf?.str("author", "社区")}")
                        Spacer(Modifier.width(1.dp))
                        Spacer(Modifier.height(10.dp))
                        InsetBox {
                            LabelRow("插件 ID", pluginId)
                            LabelRow("签名状态", if (plug.str("signature_status") == "verified") "已验证签名" else "未验证")
                            LabelRow("运行状态", if (plug.bool("running")) "运行中" else "已停止")
                        }
                    }
                }

                item {
                    GlassCard {
                        CardTitle(Icons.Filled.Settings, "启动与授权", p.green)
                        Spacer(Modifier.height(10.dp))
                        SwitchRow("开机自启", "路由器重启后自动运行", autostart, p.green) { autostart = it }
                        SwitchRow("MCP 工具授权", "允许 AI 接口调用该插件状态", mcpEnabled, p.violet) { mcpEnabled = it }
                        if (plug.bool("can_auto_update")) {
                            SwitchRow("自动更新", "检测到新版本时自动升级", autoUpdate, p.primary) { autoUpdate = it }
                        }
                    }
                }

                if (hasNetwork) {
                    item {
                        GlassCard {
                            CardTitle(Icons.Filled.Settings, "网络接入范围", p.blue)
                            Spacer(Modifier.height(12.dp))
                            Text("DNS 接管", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.soft)
                            Spacer(Modifier.height(6.dp))
                            SegmentControl(listOf("关闭", "全屋", "指定设备"),
                                when (dnsScope) { "lan" -> "全屋"; "devices" -> "指定设备"; else -> "关闭" }) { s ->
                                dnsScope = when (s) { "全屋" -> "lan"; "指定设备" -> "devices"; else -> "off" }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("透明转发", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.soft)
                            Spacer(Modifier.height(6.dp))
                            SegmentControl(listOf("关闭", "全屋", "指定设备"),
                                when (redirectScope) { "lan" -> "全屋"; "devices" -> "指定设备"; else -> "关闭" }) { s ->
                                redirectScope = when (s) { "全屋" -> "lan"; "指定设备" -> "devices"; else -> "off" }
                            }
                            if ((dnsScope == "devices" || redirectScope == "devices") && devices.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Text("生效设备（点击选择）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.soft)
                                Spacer(Modifier.height(6.dp))
                                devices.filter { it.online }.take(24).forEach { d ->
                                    val sel = d.mac.lowercase() in selectedDevices.value
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) p.primarySoft else p.inset)
                                            .clickable {
                                                val m = d.mac.lowercase()
                                                selectedDevices.value = if (sel) selectedDevices.value - m else selectedDevices.value + m
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(d.alias.ifBlank { d.hostname }.ifBlank { d.ip }, fontSize = 11.5.sp,
                                            color = if (sel) p.primary else p.text,
                                            modifier = Modifier.weight(1f), maxLines = 1)
                                        Text(d.ip, fontSize = 10.sp, color = p.muted)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }

                if (configFiles.isNotEmpty()) {
                    item {
                        GlassCard {
                            CardTitle(Icons.Filled.Settings, "配置文件", p.violet,
                                subtitle = "${configFiles.size} 个文件")
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                configFiles.keys.forEach { name ->
                                    FilterPill(name, selectedFile == name) { selectedFile = name }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = configFiles[selectedFile].orEmpty(),
                                onValueChange = { configFiles[selectedFile] = it },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 320.dp)
                                    .verticalScroll(rememberScrollState()),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                singleLine = false
                            )
                        }
                    }
                }

                if (values.isNotEmpty()) {
                    item {
                        GlassCard {
                            CardTitle(Icons.Filled.Settings, "配置参数", p.amber)
                            Spacer(Modifier.height(10.dp))
                            values.keys.toList().forEach { k ->
                                OutlinedTextField(
                                    value = values[k].orEmpty(),
                                    onValueChange = { values[k] = it },
                                    label = { Text(k, fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("仅保存", { save(false) }, enabled = !busy, modifier = Modifier.weight(1f))
                        PillButton("保存并重启", { save(true) }, primary = true, enabled = !busy,
                            modifier = Modifier.weight(1.2f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String, subtitle: String, checked: Boolean, tint: Color,
    onChange: (Boolean) -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text)
            Text(subtitle, fontSize = 10.5.sp, color = p.muted)
        }
        Spacer(Modifier.width(8.dp))
        ZteSwitch(checked = checked, onCheckedChange = onChange)
    }
}
