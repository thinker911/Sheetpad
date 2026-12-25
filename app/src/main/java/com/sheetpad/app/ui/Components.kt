package com.sheetpad.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.LibraryFile
import com.sheetpad.app.data.formatSize
import com.sheetpad.app.data.formatTime

/** 顶栏上的圆形按钮：44dp 触摸区，比设计稿里的 104px 略大一点，手指够得着 */
@Composable
fun CircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    background: Color = Palette.card,
    borderColor: Color? = Palette.line,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) background else Palette.card)
            .then(
                if (borderColor != null) Modifier.border(BorderStroke(1.dp, borderColor), CircleShape)
                else Modifier
            )
            .combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** 筛选胶囊：四等分，选中态天青描边 */
@Composable
fun FilterChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) Palette.accentSoft else Palette.card)
            .border(
                BorderStroke(if (selected) 1.5.dp else 0.dp, if (selected) Palette.accent else Color.Transparent),
                RoundedCornerShape(22.dp)
            )
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Palette.accent else Color(0xFFC3D0D6)
        )
    }
}

@Composable
private fun KindIcon(kind: FileKind?) {
    val (icon, tint) = when (kind) {
        FileKind.CAD -> R.drawable.ic_file_cad to Palette.accent
        FileKind.PDF -> R.drawable.ic_file_pdf to Palette.pdfAmber
        FileKind.ZIP -> R.drawable.ic_file_zip to Palette.zipBlue
        null -> R.drawable.ic_folder to Palette.sub
    }
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF101A1E))
            .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
    }
}

private fun badgeColors(kind: FileKind?): Pair<Color, Color> = when (kind) {
    FileKind.CAD -> Palette.accent to Palette.accentSoft
    FileKind.PDF -> Palette.pdfAmber to Color(0x21E7B36A)
    FileKind.ZIP -> Palette.zipBlue to Color(0x218FB6D6)
    null -> Palette.sub to Color(0x148A97A3)
}

/** 一行文件。多选态下右侧换成勾选圈，平时是收藏星 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    file: LibraryFile,
    multi: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    cacheBadges: Int = 0
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(shape)
            .background(if (selected) Palette.accentSoft else Palette.card)
            .border(
                BorderStroke(if (selected) 1.25.dp else 1.dp, if (selected) Palette.accentLine else Palette.line),
                shape
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KindIcon(file.kind)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = file.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (fg, bg) = badgeColors(file.kind)
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(bg)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = file.ext.uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        letterSpacing = 0.5.sp
                    )
                }
                if (cacheBadges != 0) {
                    Spacer(Modifier.width(6.dp))
                    CacheBadgeIcons(cacheBadges)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${formatSize(file.size)}  ·  ${formatTime(file.savedAt)}",
                    fontSize = 12.sp,
                    color = Palette.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (multi) {
            // v1.0.23：以前是 Icon(ic_check_circle, tint = Palette.accent)。那张矢量是「白实心圆 + 深墨勾」
            // 的双色图，Icon 的 tint 会把整张图（包括勾）统一染成天青，圆和勾变成同一色 ——
            // 真机上看到的就是「实心蓝圆里没有勾」。这里改成和本地文件页同一段自绘：
            // 天青实心圆 + 白勾，未选中仍是半透明细环。
            Canvas(Modifier.size(24.dp)) {
                val w = size.width
                val h = size.height
                val r = size.minDimension / 2f
                if (selected) {
                    drawCircle(color = Palette.accent, radius = r)
                    val sw = r * 0.17f
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.30f, h * 0.52f),
                        end = Offset(w * 0.44f, h * 0.66f),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.44f, h * 0.66f),
                        end = Offset(w * 0.71f, h * 0.36f),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawCircle(
                        color = Color(0x4DFFFFFF),
                        radius = r - 1.2.dp.toPx(),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }
        } else {
            CircleButton(
                onClick = onToggleFavorite,
                size = 38.dp,
                background = Color.Transparent,
                borderColor = null
            ) {
                Icon(
                    painter = painterResource(if (file.favorite) R.drawable.ic_star else R.drawable.ic_star_border),
                    contentDescription = if (file.favorite) "取消收藏" else "收藏",
                    tint = if (file.favorite) Palette.accent else Color(0xFF7F8D95),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * 首页文件行缓存角标。固定顺序：闪电=ACEX 极速包（天青）、芯片=原生模型（绿）、
 * 层叠图纸=Web/DXF 转换缓存（琥珀）；只渲染已存在的缓存，没有的不占位。
 * 位掩码与 [HomeViewModel] 的 BADGE_* 一致。
 */
@Composable
fun CacheBadgeIcons(mask: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (mask and 1 != 0) {
            Icon(
                painterResource(R.drawable.ic_sp_bolt),
                contentDescription = "已有极速缓存",
                tint = Color(0xFF1FA8E4),
                modifier = Modifier.size(13.dp)
            )
        }
        if (mask and 2 != 0) {
            if (mask and 1 != 0) Spacer(Modifier.width(4.dp))
            Icon(
                painterResource(R.drawable.ic_sp_chip),
                contentDescription = "已有原生缓存",
                tint = Color(0xFF5FD39A),
                modifier = Modifier.size(13.dp)
            )
        }
        if (mask and 4 != 0) {
            if (mask and 3 != 0) Spacer(Modifier.width(4.dp))
            Icon(
                painterResource(R.drawable.ic_sp_layers_doc),
                contentDescription = "已有 Web 转换缓存",
                tint = Color(0xFFE7B36A),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/** 空状态：三页叠层的图纸 + 一道尺寸标注线，和 logo 同一套线稿语言 */
@Composable
fun EmptyArt(modifier: Modifier = Modifier, star: Boolean = false) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
        if (star) {
            // 收藏空状态：一颗大星
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.34f
            val path = androidx.compose.ui.graphics.Path()
            for (i in 0 until 10) {
                val angle = Math.toRadians(-90.0 + i * 36.0)
                val radius = if (i % 2 == 0) r else r * 0.42f
                val x = cx + (radius * Math.cos(angle)).toFloat()
                val y = cy + (radius * Math.sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Palette.accent, style = Stroke(width = 3f))
            return@Canvas
        }

        val sheetW = w * 0.46f
        val sheetH = h * 0.52f
        val left = (w - sheetW) / 2f
        val top = h * 0.16f
        // 后面两张纸，露出边角表示"一叠图纸"
        drawRoundRect(
            color = Palette.accent.copy(alpha = 0.35f),
            topLeft = Offset(left + sheetW * 0.14f, top - sheetH * 0.10f),
            size = Size(sheetW, sheetH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
            style = stroke
        )
        drawRoundRect(
            color = Palette.accent.copy(alpha = 0.6f),
            topLeft = Offset(left + sheetW * 0.07f, top - sheetH * 0.05f),
            size = Size(sheetW, sheetH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
            style = stroke
        )
        // 最前面那张：外框 + 一道墙线 + 一个小圆
        drawRoundRect(
            color = Palette.accent,
            topLeft = Offset(left, top),
            size = Size(sheetW, sheetH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
            style = stroke
        )
        drawLine(
            color = Palette.accent.copy(alpha = 0.8f),
            start = Offset(left + sheetW * 0.14f, top + sheetH * 0.30f),
            end = Offset(left + sheetW * 0.86f, top + sheetH * 0.30f),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Palette.accent.copy(alpha = 0.8f),
            start = Offset(left + sheetW * 0.14f, top + sheetH * 0.30f),
            end = Offset(left + sheetW * 0.14f, top + sheetH * 0.72f),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Palette.accent.copy(alpha = 0.9f),
            radius = sheetW * 0.07f,
            center = Offset(left + sheetW * 0.58f, top + sheetH * 0.55f),
            style = stroke
        )
        // 底部一道尺寸线，带两端小竖线
        val y = top + sheetH + h * 0.16f
        drawLine(
            color = Palette.accent.copy(alpha = 0.85f),
            start = Offset(left, y),
            end = Offset(left + sheetW, y),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Palette.accent.copy(alpha = 0.85f),
            start = Offset(left, y - 12f),
            end = Offset(left, y + 12f),
            strokeWidth = 2.2f
        )
        drawLine(
            color = Palette.accent.copy(alpha = 0.85f),
            start = Offset(left + sheetW, y - 12f),
            end = Offset(left + sheetW, y + 12f),
            strokeWidth = 2.2f
        )
    }
}

/** 底部居中的提示胶囊，替代系统 Toast */
@Composable
fun MessagePill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xD9121A20))
            .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text, fontSize = 13.sp, color = Palette.text)
    }
}

/** 设置项 / 弹窗里的一行。compact=true 用在设置面板底部「关于」，字号与行距各缩一档。 */
@Composable
fun SheetRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    value: String? = null,
    compact: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 8.dp else 14.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(title, fontSize = if (compact) 12.5.sp else 15.sp, color = Palette.text)
            if (subtitle != null) {
                Spacer(Modifier.height(if (compact) 2.dp else 3.dp))
                Text(subtitle, fontSize = if (compact) 10.5.sp else 12.sp, color = Palette.sub)
            }
        }
        if (value != null) {
            Text(value, fontSize = 14.sp, color = Palette.accent)
        }
    }
}
