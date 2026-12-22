package com.sheetpad.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.LocalScanner
import com.sheetpad.app.data.label
import kotlinx.coroutines.delay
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
    // v1.0.29：不再一进页面就自动全机扫描。以前自动扫一旦卡住，界面就只剩「正在扫描…」，
    // 一个文件都出不来；改成一进页面只显示上次结果，首次要用户主动点一下开始扫。
    var scanning by remember { mutableStateOf(false) }
    var everScanned by remember { mutableStateOf(cached != null) }
    var found by remember { mutableStateOf(cached ?: emptyList()) }
    var scanned by remember { mutableIntStateOf(cached?.size ?: 0) }
    var scannedDirs by remember { mutableIntStateOf(0) }
    var slowScan by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    val tabs = listOf(FileKind.CAD, FileKind.PDF, FileKind.ZIP)
    val shown = remember(found, tab) { found.filter { it.kind == tabs[tab] } }

    fun rescan() {
        if (scanning) return
        scanning = true
        everScanned = true
        slowScan = false
        denied = false
        scanned = 0
        scannedDirs = 0
        scope.launch {
            if (!LocalScanner.hasPermission(context)) {
                denied = true
                scanning = false
                return@launch
            }
            // v1.0.17：边扫边出列表。扫描器每 200 个文件 / 300ms 回吐一次快照，
            // 首屏不再是空白的「稍等，正在数文件」，而是在几百毫秒内先铺出已找到的文件。
            // v1.0.29：15 秒兜底。慢到这种程度时先把「扫描中」摘掉，
            // 让已经扫到的文件和「这一类没有文件」都能正常显示，后台扫完再刷新一次。
            val watchdog = launch {
                delay(15_000L)
                if (scanning) {
                    slowScan = true
                    scanning = false
                }
            }
            val result = LocalScanner.scan(
                onCount = { scanned = it },
                onDirs = { scannedDirs = it },
                onPartial = { partial -> if (partial.size > found.size) found = partial }
            )
            watchdog.cancel()
            found = result
            scanning = false
            // 扫完把已经不在机器上的勾选清掉，免得导入时报"文件不存在"
            val alive = found.mapTo(HashSet()) { it.path }
            selected = selected.filter { it in alive }.toSet()
        }
    }

    // 首次进入只查权限、不开扫：没权限直接把「去设置」的出口亮出来
    LaunchedEffect(Unit) {
        if (!LocalScanner.hasPermission(context)) denied = true
    }
    BackHandler { onDismiss() }

    // v1.0.17：把对话框自己的窗口底色也刷成页面底色。
    // 以前只给内容加了 statusBarsPadding / navigationBarsPadding，窗口本身还是系统默认色，
    // 于是顶部状态栏和底部手势条那两条跟页面底色明显割裂。
    val rootView = LocalView.current
    LaunchedEffect(Unit) {
        val window = (rootView.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        )
        // v1.0.19：对话框本身就是全屏不透明页面，再压一层 72% dim 只会让边缘（状态栏/手势条）
        // 和内容区出现色差；targetSdk 36 强制 edge-to-edge 后 setStatusBarColor 也早就无效了。
        // 改成：不压 dim、装饰窗口不参与系统栏避让，页面底色由 Compose 自己铺到屏幕边缘。
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0f)
        window.setLayout(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        // 独立窗口同样要关掉系统对比度强制，否则状态栏/手势条又会被压成 #07090A
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    // v1.0.21：DialogProperties 的 decorFitsSystemWindows 默认是 true —— 光在外面手动调
    // WindowCompat.setDecorFitsSystemWindows 顶不住，窗口仍然只铺到系统栏之间，于是
    // 顶部留一条 #07090A、底部直接把下层首页露出来。这里把开关交给 Compose 自己设。
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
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
                // v1.0.17：改成查看页同款圆形按钮（半透明深色圆底 + 1dp 淡描边 + 细箭头），
                // 和多选态左上那颗圆钮同一套，不再是一枚扁平的小箭头。
                CircleButton(
                    onClick = onDismiss,
                    size = 40.dp,
                    background = Palette.card,
                    // v1.0.23：描边从白 7% 提到 55% 天青，和其他浮钮同一套
                    borderColor = Palette.accentLine
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_back),
                        contentDescription = "返回",
                        modifier = Modifier.size(18.dp),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Palette.accent)
                    )
                }
                Spacer(Modifier.width(4.dp))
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

            // 分段：CAD / PDF / ZIP
            // v1.0.23：上面那行「自动扫描本机的 CAD / PDF / 压缩包」删掉了，
            // 这里补 10dp 上边距顶住呼吸感，不让分段直接贴住标题栏。
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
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
                        !everScanned -> "还没扫描过本机文件"
                        scanning -> when {
                            scannedDirs > 0 -> "正在扫描…已看 $scannedDirs 个文件夹 · 找到 $scanned 个"
                            else -> "正在扫描…"
                        }
                        slowScan -> "扫描较慢，先显示已找到的（后台仍在继续）"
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
                    if (!everScanned) {
                        StartScanHint(Modifier.align(Alignment.TopCenter)) { rescan() }
                    } else {
                        Text(
                            if (scanning) "稍等，正在数文件"
                            else if (slowScan) "扫描超过 15 秒还没结果，可点右上「重新扫描」再试"
                            else "这一类没有文件",
                            fontSize = 13.sp,
                            color = Palette.sub,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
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
                    // v1.0.23：未激活也给天青描边，和顶部两颗钮同一套
                    .border(
                        BorderStroke(1.dp, Palette.accentLine),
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
                    // v1.0.23：未激活时文字走主题天青，不再是灰色
                    color = if (count > 0) Color(0xFF04222E) else Palette.accent
                )
            }
        }
    }
}

/**
 * v1.0.29：首次进入的空态 —— 不再自动开扫，改成一颗明确的「开始扫描本机文件」按钮。
 * 扫描是重活，让它变成用户主动的一步，卡住时也不会把整个页面锁在「正在扫描…」。
 */
@Composable
private fun StartScanHint(modifier: Modifier = Modifier, onStart: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("本机会按 CAD / PDF / ZIP 分开列出来，需要先扫一遍", fontSize = 13.sp, color = Palette.sub)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Palette.accent)
                .clickable(onClick = onStart)
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text("开始扫描本机文件", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF04222E))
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
            .background(if (all) Palette.accent else Palette.card)
            // v1.0.23：未全选也走主题色描边，不再用看不见的白 7%
            .border(
                BorderStroke(1.dp, Palette.accentLine),
                CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(40.dp)) {
            // v1.0.19：底色与描边交给 Modifier，与左上返回钮完全同材质；
            // 全选后圆底换天青实心、符号换墨蓝，两态仍然一眼可辨。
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
                // v1.0.23：未全选时符号也走主题色（原来是白 50%，深底上发灰）
                color = if (all) Color(0xFF062A25) else Palette.accent,
                style = Stroke(
                    width = 2.2f * k,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

/** 「重新扫描」小胶囊：点了才全量重扫，扫描中图标匀速转 */
@Composable
private fun RescanButton(busy: Boolean, onClick: () -> Unit) {
    // v1.0.19：图标换成标准 Material refresh 矢量（整段弧 + 落在切点上的三角），
    // 手绘的「缺口弧 + 两条 150° 臂」怎么调都像糊了一团。扫描时让它真的转起来。
    val rotation = if (busy) {
        val transition = rememberInfiniteTransition(label = "scan-spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "scan-angle"
        ).value
    } else 0f

    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .border(BorderStroke(1.2.dp, Palette.accentLine), RoundedCornerShape(15.dp))
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_refresh),
            contentDescription = "重新扫描",
            modifier = Modifier
                .size(14.dp)
                .rotate(rotation),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                if (busy) Palette.sub else Palette.accent
            )
        )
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
        Canvas(Modifier.size(24.dp)) {
            val w = size.width
            val h = size.height
            val r = size.minDimension / 2f
            if (checked) {
                drawCircle(color = Palette.accent, radius = r)
                // v1.0.17：勾改成按画布比例取点（30%/46%/72%），不再拿 24 视口系数硬乘。
                // 旧写法在 22dp 画布上勾只有 11dp 宽、笔宽还被放大，实心圆一压就糊成一片，
                // 真机上看起来就是"蓝圆里没有勾"。现在笔宽跟着半径走，勾高占圆 40%，一定看得见。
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
    }
}

private fun humanSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / 1073741824.0)
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1L shl 10 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
