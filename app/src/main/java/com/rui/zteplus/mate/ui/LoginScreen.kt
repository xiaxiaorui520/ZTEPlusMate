package com.rui.zteplus.mate.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.LanScanner
import com.rui.zteplus.mate.LoginResult
import com.rui.zteplus.mate.ScanEvent
import com.rui.zteplus.mate.ScannedRouter
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoginScreen(onLoggedIn: (LoginResult) -> Unit) {
    val p = LocalPalette.current
    var host by remember { mutableStateOf(ZteApi.savedHost) }
    var password by remember { mutableStateOf(ZteApi.savedPassword) }
    var remember by remember { mutableStateOf(ZteApi.savedRemember) }
    var showPass by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var deviceInfo by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var scanDone by remember { mutableStateOf(0) }
    var scanTotal by remember { mutableStateOf(0) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var scanWarn by remember { mutableStateOf(false) }
    var foundRouters by remember { mutableStateOf<List<ScannedRouter>>(emptyList()) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    val scanGeneration = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    val scope = rememberCoroutineScope()

    fun pickRouter(r: ScannedRouter) {
        host = r.host
        deviceInfo = r.info
        scanWarn = false
    }

    fun toggleScan() {
        if (scanning) {
            scanGeneration.incrementAndGet()
            scanJob?.cancel()
            scanJob = null
            scanning = false
            scanWarn = false
            scanMessage = "已停止扫描"
            return
        }
        scanJob?.cancel()
        val gen = scanGeneration.incrementAndGet()
        scanning = true
        scanDone = 0
        scanTotal = 254
        foundRouters = emptyList()
        scanMessage = null
        scanWarn = false
        scanJob = scope.launch {
            try {
                if (LanScanner.localSubnets().isEmpty()) {
                    scanWarn = true
                    scanMessage = "未检测到可用的局域网连接，请先连接路由器的 Wi-Fi"
                    return@launch
                }
                LanScanner.scan().collect { ev ->
                    when (ev) {
                        is ScanEvent.Progress -> {
                            scanDone = ev.done
                            scanTotal = ev.total
                        }
                        is ScanEvent.Done -> {
                            foundRouters = ev.routers
                            scanWarn = false
                            when {
                                ev.routers.isEmpty() -> {
                                    scanWarn = true
                                    scanMessage = "未发现在线的 ZTEPlus 路由器，请确认手机已连接该路由器的 Wi-Fi，或手动填写地址"
                                }
                                ev.routers.size == 1 -> {
                                    pickRouter(ev.routers[0])
                                    scanMessage = "已自动填入 ${ev.routers[0].host}"
                                }
                                else -> scanMessage = "发现 ${ev.routers.size} 台 ZTEPlus 设备，请选择："
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                // 用户主动停止
            } catch (e: Exception) {
                scanWarn = true
                scanMessage = "扫描失败：${e.message ?: "未知错误"}"
            } finally {
                if (scanGeneration.get() == gen) scanning = false
            }
        }
    }

    fun doLogin() {
        if (busy) return
        busy = true; error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ZteApi.setConnection(host, password, remember)
                    val state = ZteApi.authState()
                    Pair("${state.model} · ZTEPlus ${state.version}", ZteApi.login(password, remember))
                }
            }
            result.fold(
                onSuccess = { (info, login) -> deviceInfo = info; onLoggedIn(login) },
                onFailure = { error = it.message ?: "登录失败"; busy = false }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (host.isNotBlank()) {
            deviceInfo = withContext(Dispatchers.IO) {
                try { ZteApi.authState().let { "${it.model} · ZTEPlus ${it.version}" } } catch (_: Exception) { null }
            }
        }
        if (password.isNotBlank()) {
            busy = true
            val ok = withContext(Dispatchers.IO) { ZteApi.restoreSession() }
            if (ok != null) onLoggedIn(ok) else busy = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(
                listOf(if (p.isDark) Color(0xFF0D121C) else Color(0xFFE7EDF7), p.bg)
            ))
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(38.dp).background(Color(0xFF10B981), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Home, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("ZTEPlus", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.text)
                Spacer(Modifier.weight(1f))
                ChipBadge("局域网连接", p.green, p.greenSoft)
            }
            Spacer(Modifier.height(22.dp))

            GlassCard(padding = 22.dp, radius = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Filled.Home, Color(0xFF0EA5E9), size = 46.dp, radius = 14.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("家庭网络控制台", fontSize = 12.sp, color = p.muted)
                        Spacer(Modifier.height(3.dp))
                        Text(deviceInfo ?: "BE7200 Max / ZXSLC SR7420", fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold, color = p.green)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("登录 ZTEPlus 面板", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = p.text)
                Spacer(Modifier.height(6.dp))
                Text("输入你为 ZTEPlus 单独设置的面板密码（与路由器原厂密码相互独立）。",
                    fontSize = 12.sp, color = p.muted, lineHeight = 18.sp)
                Spacer(Modifier.height(18.dp))

                val colors = TextFieldDefaults.colors(
                    focusedContainerColor = p.field, unfocusedContainerColor = p.field,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = p.text, unfocusedTextColor = p.text,
                    focusedLabelColor = p.primary, unfocusedLabelColor = p.muted,
                    cursorColor = p.primary
                )
                OutlinedTextField(
                    value = host, onValueChange = { host = it },
                    label = { Text("后台地址", fontSize = 12.sp) },
                    placeholder = { Text("例如 http://192.168.1.1:9099", fontSize = 12.sp) },
                    singleLine = true, shape = RoundedCornerShape(13.dp), colors = colors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )

                // 一键扫描局域网内已安装 ZTEPlus 的路由器
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (scanning) p.primarySoft.copy(alpha = 0.55f) else p.field)
                        .border(1.dp, if (scanning) p.primary.copy(alpha = 0.38f) else p.border, RoundedCornerShape(13.dp))
                        .clickable { toggleScan() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (scanning) {
                            CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = p.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("正在扫描局域网  $scanDone / $scanTotal", fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, color = p.primary)
                            Spacer(Modifier.weight(1f))
                            Text("停止", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.red)
                        } else {
                            Icon(Icons.Rounded.Radar, null, tint = p.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(if (foundRouters.isEmpty()) "一键扫描局域网路由器" else "重新扫描局域网",
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.primary)
                            Spacer(Modifier.weight(1f))
                            Text("端口 9099", fontSize = 11.sp, color = p.muted)
                        }
                    }
                }
                if (scanning && scanTotal > 0) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(p.border)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((scanDone.toFloat() / scanTotal).coerceIn(0f, 1f))
                                .height(3.dp).clip(RoundedCornerShape(2.dp)).background(p.primary)
                        )
                    }
                }
                if (scanMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(scanMessage!!, fontSize = 11.sp, lineHeight = 16.sp,
                        color = if (scanWarn) p.red else p.muted)
                }
                if (foundRouters.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        foundRouters.forEach { r ->
                            val selected = host.trim().trimEnd('/') == r.host
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) p.greenSoft else p.field)
                                    .border(1.dp, if (selected) p.green.copy(alpha = 0.35f) else p.border, RoundedCornerShape(12.dp))
                                    .clickable { pickRouter(r) }
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(30.dp).background(
                                        if (selected) p.green.copy(alpha = 0.14f) else p.card, RoundedCornerShape(9.dp)
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Router, null,
                                        tint = if (selected) p.green else p.primary, modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.info, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(r.host.removePrefix("http://"), fontSize = 11.sp, color = p.muted)
                                }
                                if (selected) {
                                    Spacer(Modifier.width(8.dp))
                                    Text("已填入", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.green)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("ZTEPlus 面板密码", fontSize = 12.sp) },
                    placeholder = { Text("请输入面板密码", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Lock, null, tint = p.muted, modifier = Modifier.size(18.dp)) },
                    singleLine = true, shape = RoundedCornerShape(13.dp), colors = colors,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    keyboardActions = KeyboardActions(onDone = { doLogin() }),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                null, tint = p.muted, modifier = Modifier.size(18.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.inset).padding(4.dp)
                ) {
                    listOf("30d" to "30 天", "7d" to "7 天", "session" to "仅本次").forEach { (k, label) ->
                        val active = remember == k
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (active) p.card else Color.Transparent)
                                .let { m -> if (active) m.border(1.dp, p.border, RoundedCornerShape(10.dp)) else m }
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { remember = k }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) p.primary else p.muted)
                        }
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, fontSize = 12.sp, color = p.red)
                }
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (busy || host.isBlank() || password.isBlank()) p.primary.copy(alpha = 0.45f) else p.primary)
                        .let { m -> if (!busy && host.isNotBlank() && password.isNotBlank()) m.clickable { doLogin() } else m },
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = p.primaryText)
                    else Text("登录  →", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.primaryText)
                }
                Spacer(Modifier.height(12.dp))
                Text("手机需与路由器处于同一局域网；凭据仅保存在本机。",
                    fontSize = 11.sp, color = p.muted)
            }
            Spacer(Modifier.height(18.dp))
            Text("ZTEPlus 2.4.0 · ZTEPlus Mate ${com.rui.zteplus.mate.BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = p.muted)
        }
    }
}
