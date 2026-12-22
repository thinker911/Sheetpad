package com.sheetpad.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.label
import com.sheetpad.app.data.LocalScanner
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 「本地文件」页（v1.0.15 重做导入入口）。
 *
 * 进页面就扫一遍全机，按 CAD / PDF / ZIP 三段分类，勾选后导入。
 * 不再用系统文件选择器：那边一次只能选一个目录，用户也不知道图在哪。
 */
@Composable
fun LocalFilesScreen(onDismiss: () -> Unit, onImport: (List<Uri>) -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }          // 0 CAD / 1 PDF / 2 ZIP
    var scanning by remember { mutableStateOf(true) }
    var found by remember { mutableStateOf<List<LocalScanner.Found>>(emptyList()) }
    var scanned by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    val tabs = listOf(FileKind.CAD, FileKind.PDF, FileKind.ZIP)
    val shown = remember(found, tab) { found.filter { it.kind == tabs[tab] } }

    fun rescan() {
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
        }
    }

    LaunchedEffect(Unit) { rescan() }
    BackHandler { onDismiss() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Palette.bg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 顶栏：返回 / 标题 / 全选（两态）
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(icon = R.drawable.ic_back, desc = "返回", onClick = onDismiss)
                Text(
                    "本地文件",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Palette.text,
                    modifier = Modifier.padding(start = 6.dp)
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
                modifier = Modifier.padding(start = 20.dp, top = 2.dp, bottom = 12.dp)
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

            Spacer(Modifier.height(12.dp))

            Text(
                when {
                    scanning -> if (scanned > 0) "正在扫描…已找到 $scanned 个" else "正在扫描…"
                    denied -> "还没拿到文件读取权限"
                    else -> "共发现 ${found.count { it.kind == tabs[tab] }} 个文件"
                },
                fontSize = 12.sp,
                color = Palette.sub,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(8.dp))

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

@Composable
private fun SelectAllButton(all: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // 两态：默认白色线性框 + 虚线间隔；全部勾满后整体变主题天青
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(0, 1).forEach { column ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .background(
                                    if (all) Palette.accent else Palette.text,
                                    RoundedCornerShape(1.dp)
                                )
                        )
                    }
                }
            }
        }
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
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.card)
            .border(BorderStroke(1.dp, if (checked) Palette.accentLine else Palette.line), RoundedCornerShape(14.dp))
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
                color = Palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${humanSize(file.size)}   $time",
                fontSize = 12.sp,
                color = Palette.sub
            )
        }
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) Palette.accent else Color.Transparent)
                .border(
                    BorderStroke(1.5.dp, if (checked) Palette.accent else Color(0x4DFFFFFF)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Text("✓", fontSize = 13.sp, color = Color(0xFF04222E), fontWeight = FontWeight.Bold)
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
