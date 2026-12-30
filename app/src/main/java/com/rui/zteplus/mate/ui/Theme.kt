package com.rui.zteplus.mate.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rui.zteplus.mate.*

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"), LIGHT("浅色玻璃"), DARK("深色"), OLED("纯黑 OLED")
}

enum class AccentStyle(val label: String, val light: Color, val dark: Color, val softLight: Color, val softDark: Color) {
    AZURE("蔚蓝", Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFE8F0FF), Color(0xFF1B2C4E)),
    CYAN("青碧", Color(0xFF0891B2), Color(0xFF38BDF8), Color(0xFFE3F7FC), Color(0xFF12303C)),
    JADE("翡翠", Color(0xFF059669), Color(0xFF34D399), Color(0xFFE3F8EE), Color(0xFF12352A)),
    VIOLET("紫罗兰", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFF0EBFF), Color(0xFF2A2049)),
    ROSE("玫瑰", Color(0xFFE11D48), Color(0xFFFB7185), Color(0xFFFDEBF0), Color(0xFF3E1B2A)),
    AMBER("琥珀", Color(0xFFD97706), Color(0xFFFBBF24), Color(0xFFFEF2DF), Color(0xFF3A2B14)),
    SLATE("石板", Color(0xFF475569), Color(0xFF94A3B8), Color(0xFFEDF0F4), Color(0xFF242A34))
}

data class Palette(
    val isDark: Boolean,
    val oled: Boolean,
    val bg: Color,
    val bgGradientEnd: Color,
    val card: Color,
    val cardTop: Color,
    val inset: Color,
    val field: Color,
    val border: Color,
    val text: Color,
    val soft: Color,
    val muted: Color,
    val primary: Color,
    val primaryText: Color,
    val primarySoft: Color,
    val blue: Color,
    val blueSoft: Color,
    val upload: Color,
    val green: Color,
    val greenSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val red: Color,
    val redSoft: Color,
    val violet: Color,
    val violetSoft: Color,
    val dock: Color,
    val chartGrid: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorder: Color,
    val dockTop: Color,
    val dockBottom: Color
) {
    fun accent(style: AccentStyle) = if (isDark) style.dark else style.light
    fun accentSoft(style: AccentStyle) = if (isDark) style.softDark else style.softLight
}

val LocalPalette = staticCompositionLocalOf { lightPalette(AccentStyle.AZURE) }

fun lightPalette(accent: AccentStyle) = Palette(
    isDark = false, oled = false,
    bg = Color(0xFFF0EDF2), bgGradientEnd = Color(0xFFECE9EF),
    card = Color(0xFFFFFFFF), cardTop = Color(0xFFFFFFFF),
    inset = Color(0xFFF3F1F5), field = Color(0xFFF4F2F6),
    border = Color(0xFFE7E4E9),
    text = Color(0xFF17171B), soft = Color(0xFF3C4049), muted = Color(0xFF6C7078),
    primary = accent.light, primaryText = Color.White, primarySoft = accent.softLight,
    blue = Color(0xFF1255D1), blueSoft = Color(0xFFEAF2FC),
    upload = Color(0xFF0F9D74),
    green = Color(0xFF0F8A5F), greenSoft = Color(0xFFE5F7EF),
    amber = Color(0xFF9A5B00), amberSoft = Color(0xFFFDF2E0),
    red = Color(0xFFC23737), redSoft = Color(0xFFFDECEC),
    violet = Color(0xFF6956C8), violetSoft = Color(0xFFF1EEFB),
    dock = Color(0xF7FFFFFF), chartGrid = Color(0x1A171C24),
    glassTop = Color(0xCCFFFFFF), glassBottom = Color(0x66FFFFFF), glassBorder = Color(0xF2FFFFFF),
    dockTop = Color(0xF5FFFFFF), dockBottom = Color(0xE0FFFFFF)
)

fun darkPalette(accent: AccentStyle, oled: Boolean = false) = Palette(
    isDark = true, oled = oled,
    bg = if (oled) Color(0xFF000000) else Color(0xFF0D1016),
    bgGradientEnd = if (oled) Color(0xFF000000) else Color(0xFF141A26),
    card = if (oled) Color(0xFF0B0B0D) else Color(0xFF181C24),
    cardTop = if (oled) Color(0xFF121216) else Color(0xFF1E232D),
    inset = if (oled) Color(0xFF141418) else Color(0xFF222834),
    field = if (oled) Color(0xFF16161A) else Color(0xFF202632),
    border = if (oled) Color(0xFF25252B) else Color(0xFF2A313E),
    text = Color(0xFFF2F4F8), soft = Color(0xFFC3CAD6), muted = Color(0xFF8A94A6),
    primary = accent.dark, primaryText = Color(0xFF0A0D14), primarySoft = accent.softDark,
    blue = Color(0xFF7FB2FF), blueSoft = Color(0xFF1A2B47),
    upload = Color(0xFF34D399),
    green = Color(0xFF34D399), greenSoft = Color(0xFF143329),
    amber = Color(0xFFFBBF24), amberSoft = Color(0xFF352A14),
    red = Color(0xFFF87171), redSoft = Color(0xFF3B1E24),
    violet = Color(0xFFA78BFA), violetSoft = Color(0xFF2A2245),
    dock = if (oled) Color(0xF2111114) else Color(0xF21B202A),
    chartGrid = Color(0x28FFFFFF),
    glassTop = if (oled) Color(0xCC0B0B0D) else Color(0xCC1E232D),
    glassBottom = if (oled) Color(0x7A0B0B0D) else Color(0x7A181C24),
    glassBorder = Color(0x4DFFFFFF),
    dockTop = if (oled) Color(0xF2111114) else Color(0xF2202530),
    dockBottom = if (oled) Color(0xCC111114) else Color(0xCC181C24)
)

object ThemePrefs {
    private const val FILE = "zteplus_theme_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_ACCENT = "accent"
    private const val KEY_REFRESH = "refresh_seconds"
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }
    var mode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs?.getString(KEY_MODE, "SYSTEM") ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM)
        set(v) { prefs?.edit()?.putString(KEY_MODE, v.name)?.apply() }
    var accent: AccentStyle
        get() = runCatching { AccentStyle.valueOf(prefs?.getString(KEY_ACCENT, "AZURE") ?: "AZURE") }
            .getOrDefault(AccentStyle.AZURE)
        set(v) { prefs?.edit()?.putString(KEY_ACCENT, v.name)?.apply() }

    /** 总览自动刷新周期（秒），可选 3 / 5 / 10 / 30 */
    var refreshSeconds: Int
        get() = (prefs?.getInt(KEY_REFRESH, 5) ?: 5).let { if (it in listOf(3, 5, 10, 30)) it else 5 }
        set(v) { prefs?.edit()?.putInt(KEY_REFRESH, v)?.apply() }
}

@Composable
fun ZteTheme(
    mode: ThemeMode = ThemePrefs.mode,
    accent: AccentStyle = ThemePrefs.accent,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = mode == ThemeMode.DARK || mode == ThemeMode.OLED || (mode == ThemeMode.SYSTEM && systemDark)
    val palette = if (dark) darkPalette(accent, mode == ThemeMode.OLED) else lightPalette(accent)
    val scheme = if (dark) darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.primaryText,
        secondary = palette.green,
        surface = palette.card,
        surfaceVariant = palette.inset,
        background = palette.bg,
        onBackground = palette.text,
        onSurface = palette.text,
        error = palette.red
    ) else lightColorScheme(
        primary = palette.primary,
        onPrimary = palette.primaryText,
        secondary = palette.green,
        surface = palette.card,
        surfaceVariant = palette.inset,
        background = palette.bg,
        onBackground = palette.text,
        onSurface = palette.text,
        error = palette.red
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
