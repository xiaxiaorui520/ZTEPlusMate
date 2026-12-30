package com.rui.zteplus.mate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import com.rui.zteplus.mate.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.ZteApi

private data class MoreEntry(val title: String, val subtitle: String, val icon: ImageVector,
                             val key: String, val tint: Color)

@Composable
fun MoreScreen(onToast: (String) -> Unit, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val p = LocalPalette.current
    val entries = listOf(
        MoreEntry("流量监控", "速率 · 设备排行 · 导出", Icons.Filled.TrendingUp, "traffic", p.primary),
        MoreEntry("系统与维护", "硬件 · 快照 · 升级", Icons.Filled.Router, "system", p.violet),
        MoreEntry("消息通知", "渠道 · 推送测试", Icons.Filled.Notifications, "notifications", p.amber),
        MoreEntry("AI 与 MCP", "工具开关 · 状态", Icons.Filled.Psychology, "ai", p.green),
        MoreEntry("实用工具", "DNS · IPv6 · 自动化", Icons.Filled.Build, "tools", p.blue),
        MoreEntry("远程访问", "SideStore · 组网", Icons.Filled.Cloud, "remote", p.upload),
        MoreEntry("外观主题", "浅色 / 深色 / OLED · 主题色", Icons.Filled.ColorLens, "theme", p.primary)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, glassHeaderTopPadding(), 16.dp, 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(padding = 14.dp) {
                Text("功能入口", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.soft,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                Spacer(Modifier.height(8.dp))
                entries.forEach { e ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpen(e.key) }
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconTile(e.icon, e.tint, size = 38.dp, radius = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                            Text(e.subtitle, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        androidx.compose.material3.Icon(Icons.Filled.ArrowForwardIos, null,
                            tint = p.muted, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        item {
            GlassCard {
                CardTitle(Icons.Filled.Router, "连接信息", p.primary)
                Spacer(Modifier.height(10.dp))
                InsetBox {
                    LabelRow("后台地址", ZteApi.savedHost)
                    LabelRow("登录状态", "已连接 · admin")
                }
                Spacer(Modifier.height(10.dp))
                PillButton("退出登录", { ZteApi.logout(); onLogout() }, tint = p.red,
                    modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                Spacer(Modifier.height(16.dp))
                Text("ZTEPlus Mate ${com.rui.zteplus.mate.BuildConfig.VERSION_NAME}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.soft)
                Spacer(Modifier.height(6.dp))
                Text("作者：Word麻鸭", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.primary)
                Spacer(Modifier.height(4.dp))
                Text("为 ZTEPlus 2.4.0 打造的原生安卓客户端", fontSize = 10.sp, color = p.muted)
            }
        }
    }
}
