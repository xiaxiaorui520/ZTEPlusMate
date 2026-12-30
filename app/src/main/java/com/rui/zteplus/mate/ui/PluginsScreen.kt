package com.rui.zteplus.mate.ui

import com.rui.zteplus.mate.*

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.MarketRepo
import com.rui.zteplus.mate.RpkgItem
import com.rui.zteplus.mate.ZteApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsScreen(
    onToast: (String) -> Unit,
    onOpenWebUi: (String, String) -> Unit,
    onOpenConfig: (String) -> Unit,
    refreshTick: Int = 0
) {
    val p = LocalPalette.current
    var tab by remember { mutableStateOf("已安装") }
    var installed by remember { mutableStateOf<List<RpkgItem>>(emptyList()) }
    var rawItems by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var market by remember { mutableStateOf<List<MarketRepo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var marketLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<Pair<MarketRepo, JSONObject>?>(null) }
    var sheet by remember { mutableStateOf<SheetInfo?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    suspend fun loadInstalled() {
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.rpkgRaw() } }
        r.fold(onSuccess = { arr ->
            val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            rawItems = list
            installed = list.map { RpkgItem.from(it) }
            error = null
        }, onFailure = { error = it.message })
        loading = false
    }

    suspend fun loadMarket(q: String = query) {
        marketLoading = true
        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.market(q) } }
        r.fold(
            onSuccess = { arr ->
                market = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { MarketRepo.from(it) }
                error = null
            },
            onFailure = { onToast(it.message ?: "市场加载失败") }
        )
        marketLoading = false
    }

    LaunchedEffect(Unit) { loadInstalled() }
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) { loading = true; loadInstalled(); if (tab == "探索市场") loadMarket() }
    }
    LaunchedEffect(tab) { if (tab == "探索市场" && market.isEmpty()) loadMarket() }

    fun action(msg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block() } }
            busy = false
            r.fold(onSuccess = { onToast(msg); loadInstalled() }, onFailure = { onToast(it.message ?: "操作失败") })
        }
    }

    val pickPlugin = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (busy) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ZteApi.installPluginFile(uri) } }
            busy = false
            r.fold(
                onSuccess = { onToast("插件导入完成"); loadInstalled() },
                onFailure = { onToast(it.message ?: "导入失败") }
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(glassHeaderTopPadding()))

        // 原版风格：左对齐双药丸切换
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                .background(p.inset, RoundedCornerShape(16.dp)).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val labels = listOf("已安装 (${installed.size})", "探索市场")
            labels.forEach { label ->
                val active = (label.startsWith("已安装") && tab == "已安装") || (label == "探索市场" && tab == "探索市场")
                Box(
                    modifier = Modifier
                        .shadow(if (active) if (p.isDark) 0.dp else 3.dp else 0.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) (if (p.isDark) p.primarySoft else p.card) else Color.Transparent)
                        .border(1.dp, if (active) p.primary.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { tab = if (label.startsWith("已安装")) "已安装" else "探索市场" }
                        .padding(horizontal = 17.dp, vertical = 9.dp)
                ) {
                    Text(label, fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) p.text else p.muted)
                }
                Spacer(Modifier.width(4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        // 三个操作按钮：检查更新 / USB 存储 / 导入插件
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("检查更新", {
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { ZteApi.post("/rpkg/check-updates") } }
                    onToast(r.fold(onSuccess = { "更新检查完成" }, onFailure = { it.message ?: "检查失败" }))
                    loadInstalled()
                }
            }, enabled = !busy, modifier = Modifier.weight(1f))
            PillButton("USB 存储", {
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { ZteApi.usbInfo() } }
                    sheet = SheetInfo("USB 存储", r.fold(onSuccess = { it.toString(2) }, onFailure = { it.message ?: "读取失败" }))
                }
            }, enabled = !busy, modifier = Modifier.weight(1f))
            PillButton("导入插件", { pickPlugin.launch("*/*") },
                primary = true, tint = Color(0xFF1D4ED8), enabled = !busy, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))

        if (tab == "已安装") {
            if (loading) LoadingState("正在读取插件…")
            else if (error != null && installed.isEmpty()) ErrorState(error!!) { loading = true; scope.launch { loadInstalled() } }
            else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (installed.isEmpty()) item { EmptyState("暂无已安装插件，去探索市场看看") }
                    items(installed, key = { it.id }) { pl ->
                        PluginCard(
                            pl = pl,
                            busy = busy,
                            onOpenUi = { onOpenWebUi(pl.webUiTitle.ifBlank { pl.name }, ZteApi.baseUrl + pl.webUiPath) },
                            onStartStop = {
                                if (pl.running) action("${pl.name} 已停止") { ZteApi.post("/rpkg/${ZteApi.enc(pl.id)}/stop") }
                                else action("${pl.name} 已启动") { ZteApi.post("/rpkg/${ZteApi.enc(pl.id)}/start") }
                            },
                            onConfig = { onOpenConfig(pl.id) },
                            onLogs = {
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { ZteApi.pluginLogs(pl.id) } }
                                    val text = r.fold(onSuccess = { it }, onFailure = { "读取失败：${it.message}" })
                                    sheet = SheetInfo("${pl.name} · 日志", text.ifBlank { "暂无日志" })
                                }
                            },
                            onRestart = { action("${pl.name} 已重启") { ZteApi.post("/rpkg/${ZteApi.enc(pl.id)}/restart") } },
                            onCustomAction = { actId ->
                                action("${pl.name} · $actId 已执行") {
                                    ZteApi.pluginAction(pl.id, actId)
                                }
                            },
                            onRemove = { action("${pl.name} 已卸载") { ZteApi.post("/rpkg/${ZteApi.enc(pl.id)}/remove") } },
                            onOpenExternal = { url ->
                                sheet = SheetInfo("外部链接", url)
                            }
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = query, onValueChange = { query = it },
                        placeholder = { Text("搜索插件仓库", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
                        singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    PillButton("搜索", { scope.launch { loadMarket(query) } }, primary = true)
                }
                Spacer(Modifier.height(10.dp))
                if (marketLoading) LoadingState("正在加载插件市场…")
                else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 0.dp, 16.dp, 108.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(market, key = { it.fullName }) { repo ->
                            GlassCard(padding = 14.dp, radius = 18.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(Icons.Filled.CloudDownload, p.primary, size = 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(repo.fullName, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("★ ${repo.stars}", fontSize = 11.sp, color = p.amber)
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(repo.description, fontSize = 11.sp, color = p.soft, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                PillButton("查看版本并安装", {
                                    scope.launch {
                                        val r = withContext(Dispatchers.IO) { runCatching { ZteApi.marketRepo(repo.fullName) } }
                                        r.fold(onSuccess = { detail = repo to it }, onFailure = { onToast(it.message ?: "加载失败") })
                                    }
                                }, primary = true)
                            }
                        }
                        if (market.isEmpty()) item { EmptyState("没有找到插件仓库") }
                    }
                }
            }
        }
    }

    detail?.let { (repo, info) ->
        val assets = info.arr("assets")?.objects() ?: emptyList()
        ModalBottomSheet(onDismissRequest = { detail = null }, sheetState = sheetState, containerColor = p.card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(repo.fullName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.text)
                Text("版本 ${info.str("tag_name", "-")} · 更新 ${formatShortDate(info.str("published_at"))}",
                    fontSize = 11.sp, color = p.muted)
                Spacer(Modifier.height(10.dp))
                if (info.str("body").isNotBlank()) {
                    InsetBox { Text(info.str("body").take(700), fontSize = 11.sp, color = p.soft, lineHeight = 16.sp) }
                    Spacer(Modifier.height(10.dp))
                }
                Text("可安装资源（已匹配本机架构）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                Spacer(Modifier.height(6.dp))
                assets.filter { it.bool("arch_match") && it.bool("fits_storage") }.forEach { a ->
                    InsetBox(modifier = Modifier.padding(bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.str("name"), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.text,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatBytes(a.longNum("size"))} · ${a.longNum("download_count")} 次下载",
                                    fontSize = 10.sp, color = p.muted)
                            }
                            PillButton("安装", {
                                detail = null
                                action("已开始安装 ${a.str("name")}") {
                                    ZteApi.marketInstall(repo.fullName, a.longNum("id"))
                                }
                            }, primary = true, enabled = !busy)
                        }
                    }
                }
                if (assets.none { it.bool("arch_match") && it.bool("fits_storage") }) {
                    EmptyState("暂无匹配当前架构或存储空间的资源")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    sheet?.let { info ->
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = sheetState, containerColor = p.card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(info.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.text)
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    androidx.compose.foundation.rememberScrollState().let { scroll ->
                        Column(Modifier.heightInMax(360.dp).verticalScroll(scroll)) {
                            Text(info.content, fontSize = 11.sp, color = p.soft, lineHeight = 17.sp)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class SheetInfo(val title: String, val content: String)

private fun Modifier.heightInMax(max: androidx.compose.ui.unit.Dp): Modifier =
    this.heightIn(max = max)

@Composable
private fun PluginCard(
    pl: RpkgItem,
    busy: Boolean,
    onOpenUi: () -> Unit,
    onStartStop: () -> Unit,
    onConfig: () -> Unit,
    onLogs: () -> Unit,
    onRestart: () -> Unit,
    onCustomAction: (String) -> Unit,
    onRemove: () -> Unit,
    onOpenExternal: (String) -> Unit
) {
    val p = LocalPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    GlassCard(padding = 16.dp, radius = 20.dp) {
        // 头部：图标 + 名称版本 + 状态徽章
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Filled.Widgets, p.violet, size = 42.dp, radius = 14.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pl.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(6.dp))
                    Text("v${pl.version}", fontSize = 11.sp, color = p.muted)
                }
            }
            val (badge, color, soft) = when {
                pl.isRuntime -> Triple("官方公共组件", p.green, p.greenSoft)
                pl.isPage -> Triple("可访问", p.green, p.greenSoft)
                pl.running -> Triple("运行中", p.green, p.greenSoft)
                pl.state == "starting" -> Triple("启动中", p.blue, p.blueSoft)
                pl.state == "failed" -> Triple("异常", p.red, p.redSoft)
                else -> Triple("已停止", p.muted, p.inset)
            }
            ChipBadge(badge, color, soft)
        }

        if (pl.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(pl.description, fontSize = 13.sp, color = p.soft, lineHeight = 20.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        if (pl.runtimeSummary.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            InsetBox(radius = 13.dp, pad = 12.dp) {
                Text(pl.runtimeSummary, fontSize = 12.5.sp, color = p.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(12.dp))
        // 元信息行：签名 · 内存 · 自启 · 端口 + 接管徽章
        val meta = mutableListOf<String>()
        if (pl.signatureStatus == "verified") meta.add("已验证签名")
        if (pl.rssBytes > 0) meta.add("内存 ${formatBytes(pl.rssBytes)}")
        meta.add(if (pl.autostart) "开机自启" else "手动启动")
        if (pl.activeDnsPort > 0) meta.add("DNS :${pl.activeDnsPort}")
        if (pl.activeRedirectTcp > 0) meta.add("TCP :${pl.activeRedirectTcp}")
        FlowRowSimple(meta, p.green, p.muted)
        if (pl.dnsActive || pl.redirectActive) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pl.dnsActive) ChipBadge("DNS 接管", p.green, p.greenSoft)
                if (pl.redirectActive) ChipBadge("透明转发", p.green, p.greenSoft)
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
        Spacer(Modifier.height(14.dp))

        // 按钮组：打开界面 / 停止或启动 / 配置
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pl.hasUi) {
                PillButton("打开界面", onOpenUi, primary = true, tint = Color(0xFF1D4ED8),
                    modifier = Modifier.weight(1.15f))
            }
            if (pl.canOperate) {
                PillButton(if (pl.running) "停止" else "启动", onStartStop,
                    enabled = !busy, modifier = Modifier.weight(0.9f))
            }
            if (pl.canConfigure) {
                PillButton("配置", onConfig, enabled = !busy, modifier = Modifier.weight(0.9f))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pl.canOperate) {
                PillButton("日志", onLogs, modifier = Modifier.weight(0.9f))
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(p.card)
                    .border(1.dp, p.border, RoundedCornerShape(13.dp))
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MoreHoriz, "更多操作", tint = p.soft, modifier = Modifier.size(20.dp))
            }
        }

        if (menuOpen) {
            Spacer(Modifier.height(10.dp))
            InsetBox(radius = 14.dp, pad = 8.dp) {
                MenuItem(Icons.Filled.RestartAlt, "重启插件", pl.running && pl.canOperate) {
                    menuOpen = false; onRestart()
                }
                if (pl.hasUi) {
                    MenuItem(Icons.Filled.OpenInNew, "新窗口打开", true) {
                        menuOpen = false; onOpenExternal(ZteApi.baseUrl + pl.webUiPath + "?view=standalone")
                    }
                }
                if (pl.directUiUrl.isNotBlank() && pl.running) {
                    MenuItem(Icons.Filled.ExitToApp, "局域网直连", true) {
                        menuOpen = false; onOpenExternal(pl.directUiUrl)
                    }
                }
                pl.menuActions.forEach { (id, label) ->
                    MenuItem(Icons.Filled.Apps, label, true) { menuOpen = false; onCustomAction(id) }
                }
                if (pl.canOperate) {
                    MenuItem(Icons.Filled.Delete, "卸载插件", true, danger = true) {
                        menuOpen = false; onRemove()
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    icon: ImageVector, label: String, enabled: Boolean,
    danger: Boolean = false, onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .let { m -> if (enabled) m.clickable(onClick = onClick) else m.alpha(0.45f) }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (danger) p.red else p.soft, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
            color = if (danger) p.red else p.text)
    }
}

@Composable
private fun FlowRowSimple(items: List<String>, highlight: Color, normal: Color) {
    val p = LocalPalette.current
    var line = mutableListOf<String>()
    val chunks = mutableListOf<List<String>>()
    var width = 0
    items.forEach { s ->
        val w = s.length
        if (width + w > 34 && line.isNotEmpty()) {
            chunks.add(line); line = mutableListOf(); width = 0
        }
        line.add(s); width += w + 3
    }
    if (line.isNotEmpty()) chunks.add(line)
    chunks.forEachIndexed { idx, chunk ->
        if (idx > 0) Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val text = chunk.joinToString(" · ")
            val first = chunk.firstOrNull() == "已验证签名"
            if (first) {
                Text("已验证签名", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = highlight)
                val rest = text.removePrefix("已验证签名").removePrefix(" · ")
                if (rest.isNotBlank()) Text(rest, fontSize = 11.5.sp, color = normal)
            } else {
                Text(text, fontSize = 11.5.sp, color = normal, maxLines = 1)
            }
        }
    }
}
