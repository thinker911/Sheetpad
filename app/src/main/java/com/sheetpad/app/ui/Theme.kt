package com.sheetpad.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 配色照 docs/brand 取样定：主色取自图标渐变中段（v1.0.07 起为蓝 #1FA8E4），纸底/墨色只用在图标上，
 * 界面本身走深色（看图纸时深底最不抢眼）。
 */
object Palette {
    val bg = Color(0xFF0E1418)
    val card = Color(0xFF182026)
    val cardHi = Color(0xFF1D262D)
    val text = Color(0xFFE9EFF2)
    val sub = Color(0xFF7C8A92)
    val accent = Color(0xFF1FA8E4)
    val accentSoft = Color(0x241FA8E4)    // .14
    val accentLine = Color(0x8C1FA8E4)    // .55
    val accentText = Color(0xFF7FD3F5)    // 天青上的浅字，与 PDF 页 sp_accent_text 同值
    val danger = Color(0xFFFF5D5D)
    val dangerSoft = Color(0x21FF5D5D)    // .13
    val dangerLine = Color(0x73FF5D5D)    // .45
    val pdfAmber = Color(0xFFE7B36A)
    val zipBlue = Color(0xFF8FB6D6)
    val line = Color(0x12FFFFFF)          // 白 7%
    val scrim = Color(0x9E04070A)
}

private val type = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 11.sp)
)

@Composable
fun SheetpadTheme(content: @Composable () -> Unit) {
    // 目前只有深色一套；亮色等界面定稿后再补，先不让系统主题把它洗白
    @Suppress("UNUSED_VARIABLE") val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.accent,
            onPrimary = Color(0xFF03202C),
            background = Palette.bg,
            onBackground = Palette.text,
            surface = Palette.card,
            onSurface = Palette.text,
            error = Palette.danger
        ),
        typography = type,
        content = content
    )
}
