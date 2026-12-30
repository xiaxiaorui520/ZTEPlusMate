package com.rui.zteplus.mate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rui.zteplus.mate.ui.*
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.launch

/** 顶部毛玻璃栏的高度（安全区之内）：74dp 内容 + 26dp 向下渐隐区 */
private val HeaderContentHeight = 74.dp
private val HeaderFadeHeight = 26.dp
private val SubHeaderHeight = 64.dp
private val SubFadeHeight = 26.dp

/** 顶部透明玻璃的渐隐曲线（主页与子页共用）：约在栏高 70% 处完全透明，两端斜率 0，过渡自然无硬边 */
private val GlassFadeEasing = Easing { t ->
    val u = (t * 1.45f).coerceAtMost(1f)
    u * u * (3f - 2f * u)
}


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        ZteApi.init(this)
        ThemePrefs.init(this)
        UpdateCenter.init(this)
        setContent {
            var themeMode by remember { mutableStateOf(ThemePrefs.mode) }
            var accent by remember { mutableStateOf(ThemePrefs.accent) }
            ZteTheme(mode = themeMode, accent = accent) {
                StatusBarAppearance(LocalPalette.current.isDark)
                AppRoot(
                    onThemeChange = { m, a ->
                        themeMode = m; accent = a
                        ThemePrefs.mode = m; ThemePrefs.accent = a
                    },
                    onExit = { finish() }
                )
            }
        }
    }
}

@Composable
private fun StatusBarAppearance(dark: Boolean) {
    val activity = androidx.compose.ui.platform.LocalContext.current as? ComponentActivity ?: return
    DisposableEffect(dark) {
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        onDispose {}
    }
}

private data class DockItem(val label: String, val icon: ImageVector)

/** 顶部渐变毛玻璃栏：固定在页面顶部，实时模糊从它下方滚过的内容，并自上而下渐渐变透明 */
@Composable
private fun TopGlassHeader(
    hazeState: HazeState,
    title: String,
    subtitle: String?,
    onRefresh: () -> Unit,
    onSettings: () -> Unit
) {
    val p = LocalPalette.current
    // 参考对比：顶部不能是一块有边界的灰色雾板。改为整段高度内从"满强度"平滑衰减到 0（smoothstep，两端斜率都为 0），
    // 强度同时作用于模糊与着色，所以越往下越通透、越接近页面背景，看不到任何硬边
    Box(Modifier.fillMaxWidth()) {
        // 玻璃层：铺满整个头部（含状态栏高度），模糊与着色自上而下连续渐隐
        Box(
            modifier = Modifier
                .matchParentSize()
                .hazeChild(state = hazeState) {
                    backgroundColor = Color.Transparent
                    blurRadius = 18.dp
                    noiseFactor = 0.010f
                    // 整体再淡一档：着色自带 ~80% 上限透明度，叠加渐隐曲线后顶部更通透
                    tints = listOf(
                        HazeTint(if (p.isDark) Color(0xCC15171C) else Color(0xCCF3F0F4))
                    )
                    // 曲线抬高：约在栏高 70% 处就完全透明（剩余高度不再有任何着色/模糊），顶部衰减也更快
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = 1f,
                        endIntensity = 0f,
                        easing = GlassFadeEasing
                    )
                    fallbackTint = HazeTint(if (p.isDark) Color(0xC215171C) else Color(0xC2F3F0F4))
                }
        )
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(HeaderContentHeight + HeaderFadeHeight)
        ) {
            Box(Modifier.fillMaxWidth().height(HeaderContentHeight), contentAlignment = Alignment.CenterStart) {
                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    HeaderBar(
                        title = title,
                        subtitle = subtitle,
                        live = false,
                        onRefresh = onRefresh,
                        onSettings = onSettings
                    )
                }
            }
            Spacer(Modifier.height(HeaderFadeHeight))
        }
    }
}

private fun subTitleOf(sub: String): String = when (sub) {
    "traffic" -> "流量监控"
    "system" -> "系统与维护"
    "notifications" -> "消息通知"
    "ai" -> "AI 与 MCP"
    "tools" -> "实用工具"
    "remote" -> "远程访问"
    "theme" -> "外观主题"
    "settings" -> "设置"
    else -> "更多"
}

private fun subSubtitleOf(sub: String): String? = when (sub) {
    "traffic" -> "实时速率 · 历史趋势 · 终端排行"
    "system" -> "系统信息 · 快照 · 更新与恢复"
    "notifications" -> "推送渠道与通知偏好"
    "ai" -> "AI 助手与 MCP 工具"
    "tools" -> "DNS · IPv6 · 自动化"
    "remote" -> "SideStore · 组网"
    "theme" -> "配色风格与主题色"
    "settings" -> "外观 · 刷新周期 · 关于"
    else -> null
}

/** 子页（流量、系统、设置等）的固定顶部毛玻璃栏：与主页同一套参数，返回键 + 标题，滚动内容从下方穿过并被模糊、渐隐 */
@Composable
private fun SubGlassHeader(
    hazeState: HazeState,
    title: String,
    subtitle: String?,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .hazeChild(state = hazeState) {
                    backgroundColor = Color.Transparent
                    blurRadius = 18.dp
                    noiseFactor = 0.010f
                    tints = listOf(HazeTint(if (p.isDark) Color(0xCC15171C) else Color(0xCCF3F0F4)))
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = 1f,
                        endIntensity = 0f,
                        easing = GlassFadeEasing
                    )
                    fallbackTint = HazeTint(if (p.isDark) Color(0xC215171C) else Color(0xC2F3F0F4))
                }
        )
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(SubHeaderHeight + SubFadeHeight)
        ) {
            Box(Modifier.fillMaxWidth().height(SubHeaderHeight), contentAlignment = Alignment.CenterStart) {
                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    SubHeader(title = title, subtitle = subtitle, onBack = onBack)
                }
            }
            Spacer(Modifier.height(SubFadeHeight))
        }
    }
}

@Composable
private fun AppRoot(
    onThemeChange: (ThemeMode, AccentStyle) -> Unit,
    onExit: () -> Unit
) {
    var loggedIn by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var sub by remember { mutableStateOf<String?>(null) }
    var pluginWeb by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pluginConfig by remember { mutableStateOf<String?>(null) }
    var lastBack by remember { mutableLongStateOf(0L) }
    var refreshSec by remember { mutableIntStateOf(ThemePrefs.refreshSeconds) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun toast(msg: String) = scope.launch { snackbar.showSnackbar(msg) }

    // 接管系统返回手势：子页先返回上级，主页面先回总览，双击才退出
    BackHandler(enabled = true) {
        val now = System.currentTimeMillis()
        when {
            !loggedIn -> {
                if (now - lastBack < 2000L) onExit()
                else { lastBack = now; scope.launch { snackbar.showSnackbar("再按一次退出") } }
            }
            pluginWeb != null -> pluginWeb = null
            pluginConfig != null -> pluginConfig = null
            sub != null -> sub = null
            tab != 0 -> tab = 0
            now - lastBack < 2000L -> onExit()
            else -> { lastBack = now; scope.launch { snackbar.showSnackbar("再按一次退出应用") } }
        }
    }

    val p = LocalPalette.current
    val dock = listOf(        DockItem("总览", Icons.Filled.Dashboard),
        DockItem("联网设备", Icons.Filled.Devices),
        DockItem("DNS/过滤", Icons.Filled.Shield),
        DockItem("插件", Icons.Filled.Apps),
        DockItem("更多", Icons.Filled.GridView)
    )

    val hazeState = remember { HazeState() }
    val showChrome = loggedIn && pluginWeb == null && pluginConfig == null && sub == null

    // 进入主界面后自动检查新版本（6 小时内最多一次）；发布新 Release 即可推送提示
    LaunchedEffect(loggedIn) {
        if (loggedIn) UpdateCenter.autoCheck()
    }
    // 从后台切回应用时也检查一次（同样受 6 小时间隔限制），长时间挂着也能收到更新提示
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, loggedIn) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && loggedIn) UpdateCenter.autoCheck()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 整屏底：与参考一致的素净灰紫纵向渐变
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to p.bg, 1f to p.bgGradientEnd))
    ) {
        // 仅深色模式保留极淡氛围光，避免黑底过于死板
        if (p.isDark) {
            Canvas(Modifier.fillMaxSize()) {
                val r1 = size.width * 0.95f
                drawCircle(
                    Brush.radialGradient(
                        listOf(p.primary.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.15f, -60f),
                        radius = r1
                    ),
                    radius = r1,
                    center = Offset(size.width * 0.15f, -60f)
                )
            }
        }

        // 页面内容作为 Haze 模糊源：顶部与底部玻璃都能实时把它身后的内容模糊
        Box(Modifier.fillMaxSize().haze(hazeState)) {
            if (!loggedIn) {
                Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    LoginScreen(onLoggedIn = { loggedIn = true })
                }
            } else if (pluginWeb != null) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    PluginWebViewScreen(
                        title = pluginWeb!!.first,
                        url = pluginWeb!!.second,
                        onClose = { pluginWeb = null },
                        onToast = ::toast,
                        topInset = glassHeaderTopPadding(extra = 90.dp)
                    )
                }
            } else if (pluginConfig != null) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    PluginConfigScreen(
                        pluginId = pluginConfig!!,
                        onClose = { pluginConfig = null },
                        onToast = ::toast,
                        topInset = glassHeaderTopPadding(extra = 90.dp)
                    )
                }
            } else {
                // 子页从右侧推入，旧页向左轻移并淡出（参考视频的转场样式）
                AnimatedContent(
                    targetState = sub,
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200, delayMillis = 40))) togetherWith
                                (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 4 } + fadeOut(tween(200)))
                        } else {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(180)))
                        }
                    },
                    label = "subPage"
                ) { curSub ->
                    if (curSub != null) {
                        val subTop = glassHeaderTopPadding(extra = 90.dp)
                        // 子页铺满整屏（顶部由固定玻璃栏覆盖、内容可滚到栏后被模糊），仅保留底部手势条安全区
                        Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                            when (curSub) {
                                "traffic" -> TrafficScreen(onToast = ::toast, topInset = subTop)
                                "system" -> SystemScreen(onToast = ::toast, onLogout = { loggedIn = false }, topInset = subTop)
                                "notifications" -> NotificationsSubScreen(onToast = ::toast, topInset = subTop)
                                "ai" -> AiSubScreen(onToast = ::toast, topInset = subTop)
                                "tools" -> ToolsSubScreen(onToast = ::toast, topInset = subTop)
                                "remote" -> RemoteSubScreen(onToast = ::toast, topInset = subTop)
                                "theme" -> ThemeSubScreen(
                                    ThemePrefs.mode, ThemePrefs.accent, onThemeChange,
                                    topInset = subTop
                                )
                                "settings" -> ThemeSubScreen(
                                    ThemePrefs.mode, ThemePrefs.accent, onThemeChange,
                                    refreshSeconds = refreshSec,
                                    onRefreshChange = { refreshSec = it; ThemePrefs.refreshSeconds = it },
                                    showAbout = true,
                                    onToast = ::toast,
                                    topInset = subTop
                                )
                            }
                        }
                    } else {
                        // 主 Tab 页全屏铺满（不裁在安全区内）：列表可以滚到状态栏与顶部玻璃栏后面，被实时模糊
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { dir * it / 10 } + fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -dir * it / 10 } + fadeOut(tween(140)))
                            },
                            label = "mainTab"
                        ) { curTab ->
                            // 顶栏齿轮统一打开「设置」页
                            CompositionLocalProvider(LocalSettingsAction provides { sub = "settings" }) {
                                when (curTab) {
                                    0 -> DashboardScreen(
                                        onToast = ::toast,
                                        onOpenTraffic = { sub = "traffic" },
                                        onOpenSystem = { sub = "system" },
                                        refreshSeconds = refreshSec,
                                        refreshTick = refreshTick
                                    )
                                    1 -> DevicesScreen(onToast = ::toast, refreshTick = refreshTick)
                                    2 -> AdblockScreen(onToast = ::toast, refreshTick = refreshTick)
                                    3 -> PluginsScreen(
                                        onToast = ::toast,
                                        onOpenWebUi = { title, url -> pluginWeb = title to url },
                                        onOpenConfig = { id -> pluginConfig = id },
                                        refreshTick = refreshTick
                                    )
                                    4 -> MoreScreen(
                                        onToast = ::toast,
                                        onOpen = { sub = it },
                                        onLogout = { loggedIn = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 100.dp)
            ) {
                SnackbarHost(snackbar)
            }
        }

        // 顶部渐变毛玻璃栏（位于模糊源之外，透出被模糊的滚过内容）
        if (showChrome) {
            TopGlassHeader(
                hazeState = hazeState,
                title = when (tab) {
                    0 -> "网络总览"
                    1 -> "联网设备"
                    2 -> "DNS 与域名过滤"
                    3 -> "插件中心"
                    else -> "更多"
                },
                subtitle = when (tab) {
                    1 -> "查看与管理局域网内的设备"
                    2 -> "域名过滤 · DNS 优选 · 内网域名"
                    3 -> "已安装插件与插件市场"
                    4 -> "全部功能与设置"
                    else -> null
                },
                onRefresh = { refreshTick++ },
                onSettings = { sub = "settings" }
            )
        }

        // 子页 / 插件管理界面 / 插件配置页统一使用同一套固定透明毛玻璃顶栏（返回 + 标题）
        val curSub = sub
        val curWeb = pluginWeb
        val curCfg = pluginConfig
        if (loggedIn && curSub != null && curWeb == null && curCfg == null) {
            SubGlassHeader(
                hazeState = hazeState,
                title = subTitleOf(curSub),
                subtitle = subSubtitleOf(curSub),
                onBack = { sub = null }
            )
        } else if (loggedIn && curWeb != null) {
            SubGlassHeader(
                hazeState = hazeState,
                title = curWeb.first,
                subtitle = "插件管理界面",
                onBack = { pluginWeb = null }
            )
        } else if (loggedIn && curCfg != null) {
            SubGlassHeader(
                hazeState = hazeState,
                title = "插件配置",
                subtitle = curCfg,
                onBack = { pluginConfig = null }
            )
        }

        // 底部悬浮透明玻璃导航：位于模糊源之外，透出被模糊的卡片色块
        if (showChrome) {
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)) {
                DockBar(dock, tab, hazeState) { tab = it }
            }
        }

        // 发现新版本时的更新弹窗（全局最上层，登录前后均可展示）
        UpdateDialog()
    }
}

@Composable
private fun DockBar(items: List<DockItem>, selected: Int, hazeState: HazeState, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val dockShape = RoundedCornerShape(30.dp)
    // 选中高亮在 Tab 之间弹性滑动
    val indicator by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "dockIndicator"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(60.dp)
            .shadow(20.dp, dockShape,
                ambientColor = if (p.isDark) Color(0x99000000) else Color(0x221E293B),
                spotColor = if (p.isDark) Color(0x80000000) else Color(0x141E293B))
            .clip(dockShape)
            .hazeChild(state = hazeState) {
                backgroundColor = Color.Transparent
                blurRadius = 14.dp
                noiseFactor = 0.015f
                tints = listOf(
                    HazeTint(if (p.isDark) Color(0x4D262C38) else Color(0x38FFFFFF))
                )
                fallbackTint = HazeTint(if (p.isDark) Color(0xD91C2029) else Color(0xC7FFFFFF))
            }
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (p.isDark) 0.26f else 0.88f),
                        Color.White.copy(alpha = if (p.isDark) 0.08f else 0.34f)
                    )
                ),
                dockShape
            )
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp)) {
            val cell = maxWidth / items.size
            // 浅色药丸底：选中项背后，跟随滑动
            Box(
                modifier = Modifier
                    .offset(x = cell * indicator)
                    .width(cell)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(25.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                p.primary.copy(alpha = if (p.isDark) 0.34f else 0.20f),
                                p.primary.copy(alpha = if (p.isDark) 0.16f else 0.10f)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = if (p.isDark) 0.22f else 0.62f), RoundedCornerShape(25.dp))
            )
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val active = idx == selected
                    val pop by animateFloatAsState(
                        targetValue = if (active) 1f else 0.90f,
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = 380f),
                        label = "dockIconPop"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (active) p.primary else p.soft,
                        animationSpec = tween(220),
                        label = "dockTint"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(25.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(idx) }
                    ) {
                        Icon(
                            item.icon, item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = pop
                                    scaleY = pop
                                }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label, fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = tint, maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
