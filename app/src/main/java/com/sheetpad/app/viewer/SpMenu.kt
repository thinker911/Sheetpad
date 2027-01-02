package com.sheetpad.app.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.sheetpad.app.ui.Palette

/**
 * v1.2.08：CAD 看图页统一的下拉菜单面板（B 版：深色底 + 图标 + 文字）。
 *
 * 为什么不用 Material3 的 DropdownMenu：它自带上下 8dp 留白、系统阴影和不可控的最小宽度，
 * 做不出 PDF 页「圆角 18 / 内边距 8 / 行高 48 / 行内圆角 12 / 图标 20dp + 间距 10dp」那种紧凑感，
 * 而且底色与描边只能靠 modifier 硬盖，圆角一裁就把阴影削平。这里改成自绘 Popup。
 *
 * 排版规格对齐 PDF 阅读页的 showMainMenu()（Panel 圆角 18、行 48、行内圆角 12、图标 20、文字 14sp），
 * 底色沿用 CAD 画布的深色系，图标用天青，与顶栏浮钮、底部三键同一套。
 */
private val MENU_BG = Color(0xFA10161B)
private val MENU_LINE = Color(0x1AFFFFFF)

/**
 * 右对齐锚点、向下 8dp 展开；下方空间不够时翻到锚点上方。
 * Material3 的 DropdownMenu 也这么放，但位置由它内部实现，宽度/边距不可控，所以自己算。
 */
private class MenuPosProvider(
    private val gap: Int,
    private val margin: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(margin, maxX)
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height <= windowSize.height - margin) {
            below
        } else {
            (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(margin)
        }
        return IntOffset(x, y)
    }
}

/**
 * 下拉面板。锚点就是包住调用点的那个 Box，所以调用姿势为：
 * ```
 * Box { 顶栏圆钮; SpMenuPanel(expanded, onDismiss) { SpMenuRow(...) } }
 * ```
 */
@Composable
fun SpMenuPanel(
    expanded: Boolean,
    onDismiss: () -> Unit,
    width: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    val margin = with(density) { 12.dp.roundToPx() }
    Popup(
        popupPositionProvider = MenuPosProvider(gap, margin),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        // v1.2.13：默认宽度包裹最长一行（IntrinsicSize.Max 让 fillMaxWidth 的行等宽铺满），
        // 左右边距由行 paddingH10 + 面板 padding8 固定为 18dp；显式传入 width 时仍用固定宽。
        val widthModifier = if (width == Dp.Unspecified) {
            Modifier
                .width(IntrinsicSize.Max)
                .widthIn(max = 300.dp)
        } else {
            Modifier.width(width)
        }
        Column(
            modifier = widthModifier
                .shadow(18.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(MENU_BG)
                .border(1.dp, MENU_LINE, RoundedCornerShape(18.dp))
                .padding(8.dp),
            content = content
        )
    }
}

/**
 * 面板里的一行：高 48、行内圆角 12、左内 10、图标 20 与文字间距 10、文字 14sp。
 *
 * [active] 用于「缓存方式」这类带选中态的单选菜单：当前项文字转天青、右侧补一个 ✓。
 * [enabled] 为 false 时图标与文字一起降为次要色，点击不响应。
 */
@Composable
fun SpMenuRow(
    label: String,
    iconRes: Int? = null,
    iconTint: Color = Palette.accent,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    // v1.3.0：选中行使用淡青胶囊底 + 细描边（方案 C），与布局面板选中态统一；
    // 描边画在 clip 之后、padding 之前，圆角与行裁剪一致。
    val selectedPill = active && enabled
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (selectedPill) {
                    Modifier
                        .background(Palette.accentSoft)
                        .border(1.dp, Palette.accentLine, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = if (enabled) iconTint else Palette.sub,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            fontSize = 14.sp,
            color = when {
                !enabled -> Palette.sub
                active -> Palette.accentText
                else -> Palette.text
            }
        )
        if (active) {
            Spacer(Modifier.weight(1f))
            // 圆角线性勾（方案 C），替代旧的字符 ✓，避免不同字体下粗细/基线不一致。
            val checkColor = if (enabled) Palette.accentText else Palette.sub
            Canvas(Modifier.size(16.dp)) {
                val stroke = 1.8.dp.toPx()
                drawLine(
                    color = checkColor,
                    start = Offset(size.width * 0.18f, size.height * 0.54f),
                    end = Offset(size.width * 0.40f, size.height * 0.74f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = checkColor,
                    start = Offset(size.width * 0.40f, size.height * 0.74f),
                    end = Offset(size.width * 0.82f, size.height * 0.26f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
