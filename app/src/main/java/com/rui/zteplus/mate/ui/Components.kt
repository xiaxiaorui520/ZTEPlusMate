package com.rui.zteplus.mate.ui

import androidx.compose.foundation.layout.fillMaxSize
import com.rui.zteplus.mate.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch

val DownloadColor = Color(0xFF2563EB)
val UploadColor = Color(0xFF0F9D74)
val OkColor = Color(0xFF10B981)
val WarnColor = Color(0xFFF59E0B)
val DangerColor = Color(0xFFEF4444)
val VioletColor = Color(0xFF8B5CF6)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    radius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val ambient = if (p.isDark) Color(0x55000000) else Color(0x141A2740)
    val spot = if (p.isDark) Color(0x44000000) else Color(0x0E1A2740)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (p.isDark) 0.dp else 7.dp, RoundedCornerShape(radius), ambientColor = ambient, spotColor = spot)
            .background(Brush.verticalGradient(listOf(p.cardTop, p.card)), RoundedCornerShape(radius))
            .border(1.dp, p.border, RoundedCornerShape(radius))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
            .padding(padding),
        content = content
    )
}

@Composable
fun InsetBox(
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    pad: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Column(
        modifier = modifier
            .background(p.inset, RoundedCornerShape(radius))
            .padding(pad),
        content = content
    )
}

/** 顶栏「设置」齿轮的动作：由 MainActivity 提供，HeaderBar 自动在刷新按钮旁渲染齿轮 */
val LocalSettingsAction = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

@Composable
fun HeaderBar(
    title: String,
    subtitle: String? = null,
    live: Boolean = true,
    onRefresh: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = LocalSettingsAction.current,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.text, letterSpacing = (-0.5).sp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.5.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (live) {
            Row(
                modifier = Modifier
                    .background(p.greenSoft, RoundedCornerShape(50))
                    .border(1.dp, p.green.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dot(p.green, 6)
                Spacer(Modifier.width(5.dp))
                Text("实时", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.green)
            }
        }
        Spacer(Modifier.width(6.dp))
        trailing()
        if (onRefresh != null || onSettings != null) {
            Spacer(Modifier.width(4.dp))
            HeaderActions(onRefresh = onRefresh, onSettings = onSettings)
        }
    }
}

/** 顶部/底部毛玻璃共用的模糊源（由 MainActivity 注入）；右上角胶囊与底部导航用同一套透明玻璃参数 */
val LocalHazeState = androidx.compose.runtime.compositionLocalOf<HazeState?> { null }

/** 右上角玻璃胶囊：与底部导航一致的透明毛玻璃（hazeChild 实时模糊背后的内容）+ 白色高光描边，内含刷新箭头与线框齿轮 */
@Composable
fun HeaderActions(
    onRefresh: (() -> Unit)?,
    onSettings: (() -> Unit)?
) {
    val p = LocalPalette.current
    val hazeState = LocalHazeState.current
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val refreshScale = remember { Animatable(1f) }
    val gearScale = remember { Animatable(1f) }
    val gearTurn = remember { Animatable(0f) }
    val capsuleScale = remember { Animatable(1f) }
    val capsuleShape = CircleShape
    // 与底部 DockBar 完全一致的透明玻璃参数：透明底 + 14dp 模糊 + 22% 白色着色 + 细噪声 + 白高光描边
    val glassModifier = if (hazeState != null) {
        Modifier
            .clip(capsuleShape)
            .hazeChild(state = hazeState) {
                backgroundColor = Color.Transparent
                blurRadius = 14.dp
                noiseFactor = 0.015f
                tints = listOf(
                    HazeTint(if (p.isDark) Color(0x4D262C38) else Color(0x38FFFFFF))
                )
                fallbackTint = HazeTint(if (p.isDark) Color(0xD91C2029) else Color(0xC7FFFFFF))
            }
    } else {
        Modifier
            .background(
                if (p.isDark) Brush.verticalGradient(listOf(p.cardTop, p.card))
                else Brush.verticalGradient(listOf(Color(0xFFFEFEFE), Color(0xFFF9F8FA))),
                capsuleShape
            )
    }
    fun pulse() {
        scope.launch {
            launch {
                capsuleScale.animateTo(1.045f, tween(90, easing = FastOutSlowInEasing))
                capsuleScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
            }
        }
    }
    Row(
        modifier = Modifier
            .height(40.dp)
            .graphicsLayer {
                scaleX = capsuleScale.value
                scaleY = capsuleScale.value
            }
            .shadow(
                10.dp, capsuleShape,
                ambientColor = if (p.isDark) Color(0x99000000) else Color(0x221E293B),
                spotColor = if (p.isDark) Color(0x80000000) else Color(0x141E293B)
            )
            .then(glassModifier)
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (p.isDark) 0.26f else 0.88f),
                        Color.White.copy(alpha = if (p.isDark) 0.08f else 0.34f)
                    )
                ),
                capsuleShape
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onRefresh != null) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = refreshScale.value
                        scaleY = refreshScale.value
                    }
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) {
                        onRefresh()
                        pulse()
                        scope.launch {
                            launch { rotation.animateTo(rotation.value + 360f, tween(600, easing = FastOutSlowInEasing)) }
                            launch {
                                refreshScale.animateTo(0.84f, tween(80, easing = FastOutSlowInEasing))
                                refreshScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Refresh, "刷新",
                    tint = p.text,
                    modifier = Modifier
                        .size(21.dp)
                        .graphicsLayer { rotationZ = rotation.value }
                )
            }
        }
        if (onSettings != null) {
            Box(
                modifier = Modifier
                    .width(if (onRefresh != null) 38.dp else 42.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = gearScale.value
                        scaleY = gearScale.value
                    }
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) {
                        onSettings()
                        pulse()
                        scope.launch {
                            launch {
                                gearTurn.animateTo(180f, tween(420, easing = FastOutSlowInEasing))
                                gearTurn.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                            }
                            launch {
                                gearScale.animateTo(0.84f, tween(80, easing = FastOutSlowInEasing))
                                gearScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Settings, "设置",
                    tint = p.text,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = gearTurn.value }
                )
            }
        }
    }
}

/** 毛玻璃圆形刷新按钮：参考 iOS 风格的圆形玻璃底 + 干净利落的环形箭头，带按压回弹与旋转动画 */
@Composable
fun RefreshButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null
) {
    val p = LocalPalette.current
    val iconTint = tint ?: p.text
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (enabled) 1f else 0.45f
            }
            .shadow(
                if (p.isDark) 4.dp else 9.dp, CircleShape,
                ambientColor = if (p.isDark) Color(0x55000000) else Color(0x241E293B),
                spotColor = if (p.isDark) Color(0x44000000) else Color(0x141E293B)
            )
            .background(
                Brush.verticalGradient(
                    0.0f to p.dockTop,
                    0.55f to p.dockBottom,
                    1.0f to p.glassBottom
                ),
                CircleShape
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        p.glassBorder,
                        p.border.copy(alpha = 0.70f)
                    )
                ),
                CircleShape
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) {
                onClick()
                scope.launch {
                    launch { rotation.animateTo(rotation.value + 360f, tween(620, easing = FastOutSlowInEasing)) }
                    launch {
                        scale.animateTo(0.86f, tween(90, easing = FastOutSlowInEasing))
                        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Refresh, "刷新",
            tint = iconTint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { rotationZ = rotation.value }
        )
    }
}

/** 主页面内容顶部留白 = 状态栏高度 + 顶部玻璃栏(94dp)：内容从屏幕最顶端开始绘制并滚到玻璃栏后面被模糊 */
@Composable
fun glassHeaderTopPadding(extra: Dp = 94.dp): Dp {
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.getTop(density)
    return with(density) { status.toDp() } + extra
}

@Composable
fun SubHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .shadow(if (p.isDark) 0.dp else 2.dp, CircleShape,
                    ambientColor = Color(0x141E293B), spotColor = Color(0x0A1E293B))
                .background(if (p.isDark) p.card else Color(0xFFFEFEFE), CircleShape)
                .border(1.dp, if (p.isDark) p.border else Color(0xFFE6E3E8), CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ArrowBack, "返回", tint = p.text, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

@Composable
fun CardTitle(
    icon: ImageVector,
    title: String,
    tint: Color,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, tint)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 38.dp, radius: Dp = 13.dp) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .size(size)
            .background(
                Brush.linearGradient(
                    listOf(
                        tint.copy(alpha = if (p.isDark) 0.24f else 0.16f),
                        tint.copy(alpha = if (p.isDark) 0.12f else 0.08f)
                    )
                ),
                RoundedCornerShape(radius)
            )
            .border(1.dp, tint.copy(alpha = if (p.isDark) 0.16f else 0.10f), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun SegmentControl(
    items: List<String>,
    selected: String,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(p.inset, RoundedCornerShape(14.dp))
            .padding(4.dp)
    ) {
        items.forEach { item ->
            val active = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .shadow(if (active) if (p.isDark) 0.dp else 3.dp else 0.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) (if (p.isDark) p.primarySoft else p.card) else Color.Transparent)
                    .border(1.dp, if (active) p.primary.copy(alpha = if (p.isDark) 0.35f else 0.16f) else Color.Transparent,
                        RoundedCornerShape(10.dp))
                    .clickable { onSelect(item) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(item, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) p.primary else p.muted, maxLines = 1)
            }
        }
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) p.primarySoft else p.card)
            .border(1.dp, if (selected) p.primary else p.border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) p.primary else p.soft, maxLines = 1)
    }
}

@Composable
fun ChipBadge(text: String, color: Color, soft: Color? = null, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .background(soft ?: color.copy(alpha = if (p.isDark) 0.20f else 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

@Composable
fun BigMetric(label: String, value: String, unit: String = "", tint: Color, caption: String? = null, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(tint, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(label, fontSize = 12.sp, color = p.soft, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = p.text,
                letterSpacing = (-0.8).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    color = p.muted, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
        if (!caption.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(caption, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SmallMetric(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    InsetBox(modifier = modifier, radius = 14.dp, pad = 11.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(tint, 6)
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(5.dp))
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LabelRow(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = p.muted, maxLines = 1, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.text,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun MeterRow(label: String, valueText: String, ratio: Float, color: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        LabelRow(label, valueText)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(p.border)) {
            Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(6.dp)
                .clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
fun SmoothLineChart(
    rx: List<Float>,
    tx: List<Float>,
    modifier: Modifier = Modifier,
    heightDp: Int = 150,
    showLegend: Boolean = true,
    timeStart: String? = null,
    timeMid: String? = null,
    timeEnd: String? = null,
    unitLabel: String? = null
) {
    val p = LocalPalette.current
    val all = rx + tx
    val peak = max(1f, all.maxOrNull() ?: 1f) * 1.15f
    val grid = p.chartGrid
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(heightDp.dp)) {
            val w = size.width
            val h = size.height
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            fun series(values: List<Float>, color: Color) {
                if (values.size < 2) return
                val step = w / (values.size - 1)
                val pts = values.mapIndexed { i, v ->
                    Offset(i * step, h - (v / peak).coerceIn(0f, 1f) * (h - 12f) - 6f)
                }
                val path = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val cur = pts[i]
                        val mid = Offset((prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
                        quadraticBezierTo(prev.x, prev.y, mid.x, mid.y)
                    }
                    lineTo(pts.last().x, pts.last().y)
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.01f))))
                drawPath(path, color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                drawCircle(color, radius = 4f, center = pts.last())
                drawCircle(p.card, radius = 2f, center = pts.last())
            }
            series(tx, p.upload)
            series(rx, p.primary)
        }
        if (timeStart != null || timeEnd != null) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(timeStart.orEmpty(), fontSize = 10.sp, color = p.muted)
                if (timeMid != null) Text(timeMid, fontSize = 10.sp, color = p.muted)
                Text(timeEnd.orEmpty(), fontSize = 10.sp, color = p.muted)
            }
        }
        if (showLegend) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(p.primary, 7); Spacer(Modifier.width(5.dp)); Text("下载", fontSize = 11.sp, color = p.soft)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(p.upload, 7); Spacer(Modifier.width(5.dp)); Text("上传", fontSize = 11.sp, color = p.soft)
                }
                if (unitLabel != null) {
                    Text(unitLabel, fontSize = 10.sp, color = p.muted, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

@Composable
fun StackedBars(
    values: List<Pair<Float, Float>>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    heightDp: Int = 110
) {
    val p = LocalPalette.current
    if (values.isEmpty()) {
        Text("暂无数据", fontSize = 11.sp, color = p.muted)
    } else {
    val maxV = kotlin.math.max(1f, values.maxOfOrNull { it.first + it.second } ?: 1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(heightDp.dp), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { idx, (rx, tx) ->
                val hRx = (rx / maxV * (heightDp - 12)).dp.coerceAtLeast(2.dp)
                val hTx = (tx / maxV * (heightDp - 12)).dp
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (tx > 0) {
                        Box(Modifier.fillMaxWidth(0.5f).height(hTx).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(p.upload))
                    }
                    Box(Modifier.fillMaxWidth(0.5f).height(hRx).clip(RoundedCornerShape(if (tx > 0) 0.dp else 4.dp))
                        .background(p.primary))
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(it, fontSize = 9.sp, color = p.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f), maxLines = 1)
            }
        }
    }
    }
}

@Composable
fun LoadingState(text: String = "正在连接路由器…") {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(40.dp)) {
        CircularProgressIndicator(color = p.primary, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, fontSize = 12.sp, color = p.muted)
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    val p = LocalPalette.current
    GlassCard {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text("连接失败", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.text)
            Spacer(Modifier.height(6.dp))
            Text(message, fontSize = 12.sp, color = p.red)
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onRetry) { Text("重试", fontSize = 12.sp) }
        }
    }
}

@Composable
fun EmptyState(text: String) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, color = p.muted)
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, primary: Boolean = false, enabled: Boolean = true,
               tint: Color? = null, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val bg = if (primary) (tint ?: p.primary) else p.inset
    val fg = if (primary) (if (tint == null) p.primaryText else Color.White) else (tint ?: p.soft)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .border(1.dp, if (primary) Color.Transparent else p.border, RoundedCornerShape(13.dp))
            .let { m -> if (enabled) m.clickable(onClick = onClick) else m }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ZteSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
        label = "switch"
    )
    val offTrack = if (p.isDark) p.inset else Color(0xFFE2E6EE)
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(15.dp))
            .background(if (checked) p.primary else offTrack)
            .border(1.dp, if (checked) Color.Transparent else p.border, RoundedCornerShape(15.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = 22.dp * progress)
                .size(24.dp)
                .shadow(2.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x22000000))
                .background(Color.White, CircleShape)
        )
    }
}
