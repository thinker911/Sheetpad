package com.sheetpad.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.LocalScanner
import com.sheetpad.app.data.label
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 「本地文件」页（v1.0.16 按渲染稿重做）。
 *
 * 进页面先显示上次扫描的结果（进程级缓存），不再每次都从头扫一遍；
 * 想刷新点右上「重新扫描」。按 CAD / PDF / ZIP 分段，勾选后导入。
 */
@Composable
fun LocalFilesScreen(onDismiss: () -> Unit, onImport: (List<Uri>) -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }          // 0 CAD / 1 PDF / 2 ZIP
    val cached = remember { LocalScanner.cache }
    var scanning by remember { mutableStateOf(cached == null) }
    var found by remember { mutableStateOf(cached ?: emptyList()) }
    var scanned by remember { mutableIntStateOf(cached?.size ?: 0) }
    var denied by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    val tabs = listOf(FileKind.CAD, FileKind.PDF, FileKind.ZIP)
    val shown = remember(found, tab) { found.filter { it.kind == tabs[tab] } }

    fun rescan() {
        if (scanning) return
        scanning = true
        denied = false
        scanned = 0
        scope.launch {
            if (!LocalScanner.hasPermission(context)) {
                denied = true
                scanning = false
                return@launch
            }
            found = LocalScanner.scan { scanned = it }
            scanning = false
            // 扫完把已经不在机器上的勾选清掉，免得导入时报"文件不存在"
            val alive = found.mapTo(HashSet()) { it.path }
            selected = selected.filter { it in alive }.toSet()
        }
    }

    LaunchedEffect(Unit) {
        if (LocalScanner.cache == null) rescan()
    }
    BackHandler { onDismiss() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Palette.bg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 顶栏：返回 / 标题 / 全选（两态）。三者共用同一条竖直中轴，标题不再往下坠。
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(icon = R.drawable.ic_back, desc = "返回", onClick = onDismiss)
                Text(
                    "本地文件",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Palette.text,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    modifier = Modifier.padding(start = 4.dp)
                )
                Spacer(Modifier.weight(1f))
                val allSelected = shown.isNotEmpty() && shown.all { it.path in selected }
                SelectAllButton(all = allSelected) {
                    selected = if (allSelected) {
                        selected - shown.map { it.path }.toSet()
                    } else {
                        selected + shown.map { it.path }.toSet()
                    }
                }
            }

            Text(
                "自动扫描本机的 CAD / PDF / 压缩包",
                fontSize = 12.sp,
                color = Palette.sub,
                modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 12.dp)
            )

            // 分段：CAD / PDF / ZIP
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { index, kind ->
                    FilterChip(
                        label = kind.label,
                        selected = tab == index,
                        modifier = Modifier.weight(1f)
                    ) { tab = index }
                }
            }

            // 计数行 + 重新扫描（右端）
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    when {
                        denied -> "还没拿到文件读取权限"
                        scanning -> if (scanned > 0) "正在扫描…已找到 $scanned 个" else "正在扫描…"
                        else -> "共发现 ${shown.size} 个文件"
                    },
                    fontSize = 12.sp,
                    color = Palette.sub
                )
                Spacer(Modifier.weight(1f))
                RescanButton(busy = scanning, onClick = { rescan() })
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (denied) {
                    PermissionHint(Modifier.align(Alignment.TopCenter)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        } else {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(Uri.parse("package:${context.packageName}"))
                                )
                            }
                        }
                    }
                } else if (shown.isEmpty()) {
                    Text(
                        if (scanning) "稍等，正在数文件" else "这一类没有文件",
                        fontSize = 13.sp,
                        color = Palette.sub,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(shown, key = { it.path }) { file ->
                            FileRow(
                                file = file,
                                checked = file.path in selected,
                                onClick = {
                                    selected = if (file.path in selected) {
                                        selected - file.path
                                    } else {
                                        selected + file.path
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 底部：导入选中
            val count = selected.size
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (count > 0) Palette.accent else Palette.card)
                    .border(
                        BorderStroke(1.dp, if (count > 0) Palette.accent else Palette.line),
                        RoundedCornerShape(26.dp)
                    )
                    .clickable(enabled = count > 0) {
                        val uris = selected.mapNotNull { path ->
                            runCatching { Uri.fromFile(java.io.File(path)) }.getOrNull()
                        }
                        if (uris.isNotEmpty()) {
                            onImport(uris)
                            onDismiss()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (count > 0) "导入选中（$count）" else "导入选中",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (count > 0) Color(0xFF04222E) else Palette.sub
                )
            }
        }
    }
}

@Composable
private fun PermissionHint(modifier: Modifier = Modifier, onOpenSettings: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("阅图需要读取手机里的文件，才能把图纸列出来", fontSize = 13.sp, color = Palette.sub)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Palette.accentSoft)
                .border(BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text("去设置里开启权限", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Palette.accent)
        }
    }
}

/**
 * 全选（两态）：跟首页左上角同一枚图标——圆底里一笔勾 + 右下短横。
 *
 * 未全选：半透明白圆底 + 45% 白符号；全部勾满：天青实心圆 + 墨蓝符号。
 * 几何直接抄 `ic_check_none.xml`（24 视口），保证和首页是同一个图形。
 */
@Composable
private fun SelectAllButton(all: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(40.dp)) {
            drawCircle(
                color = if (all) Palette.accent else Color(0x17FFFFFF),
                radius = size.minDimension / 2f
            )
            val k = (size.minDimension * 0.56f) / 24f
            val dx = (size.width - 24f * k) / 2f
            val dy = (size.height - 24f * k) / 2f
            val path = Path().apply {
                moveTo(dx + 3f * k, dy + 12.4f * k)
                lineTo(dx + 6.6f * k, dy + 16f * k)
                lineTo(dx + 13.8f * k, dy + 7.6f * k)
                moveTo(dx + 12.6f * k, dy + 17f * k)
                lineTo(dx + 21f * k, dy + 17f * k)
            }
            drawPath(
                path = path,
                color = if (all) Color(0xFF062A25) else Color(0x80FFFFFF),
                style = Stroke(
                    width = 2.2f * k,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

/** 「重新扫描」小胶囊：点了才全量重扫，扫描中显示进度点 */
@Composable
private fun RescanButton(busy: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .border(BorderStroke(1.2.dp, Palette.accentLine), RoundedCornerShape(15.dp))
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(13.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
            // 一圈缺口弧 + 箭头，够读出"刷新"的意思
            drawArc(
                color = if (busy) Palette.sub else Palette.accent,
                startAngle = 60f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(c.x - r + 1f, c.y - r + 1f),
                size = androidx.compose.ui.geometry.Size((r - 1f) * 2f, (r - 1f) * 2f),
                style = stroke
            )
            val p = Path().apply {
                moveTo(c.x + r * 0.62f, c.y - r * 0.86f)
                lineTo(c.x + r * 1.16f, c.y - r * 0.62f)
                lineTo(c.x + r * 0.44f, c.y - r * 0.22f)
            }
            drawPath(p, color = if (busy) Palette.sub else Palette.accent, style = stroke)
        }
        Spacer(Modifier.width(6.dp))
        Text(
            if (busy) "扫描中…" else "重新扫描",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (busy) Palette.sub else Palette.accent
        )
    }
}

@Composable
private fun RoundIconButton(icon: Int, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(icon),
            contentDescription = desc,
            modifier = Modifier.size(20.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Palette.accent)
        )
    }
}

@Composable
private fun FileRow(file: LocalScanner.Found, checked: Boolean, onClick: () -> Unit) {
    val time = remember(file.modified) {
        runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(file.modified)) }
            .getOrDefault("")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) Palette.accentSoft else Palette.card)
            .border(
                BorderStroke(1.5.dp, if (checked) Palette.accentLine else Palette.line),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.accent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                file.kind.label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF04222E)
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                file.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${humanSize(file.size)}   $time",
                fontSize = 12.sp,
                color = Palette.sub
            )
        }
        // 勾选：选中是实心天青圆 + 白勾，未选是半透明白细环（跟首页列表同一套）
        Canvas(Modifier.size(22.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            if (checked) {
                drawCircle(color = Palette.accent, radius = r)
                val k = size.minDimension / 24f
                val p = Path().apply {
                    moveTo(c.x - 5.4f * k, c.y + 0.2f * k)
                    lineTo(c.x - 1.6f * k, c.y + 4f * k)
                    lineTo(c.x + 5.6f * k, c.y - 4.2f * k)
                }
                drawPath(
                    p,
                    color = Color.White,
                    style = Stroke(width = 2.3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            } else {
                drawCircle(
                    color = Color(0x4DFFFFFF),
                    radius = r - 1.5f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}

private fun humanSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / 1073741824.0)
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1L shl 10 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
