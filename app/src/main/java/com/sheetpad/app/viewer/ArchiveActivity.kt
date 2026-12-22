package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hongqi.cadtouch.io.ArchiveBook
import com.hongqi.cadtouch.io.ZipItem
import com.sheetpad.app.R
import com.sheetpad.app.data.formatSize
import com.sheetpad.app.ui.MessagePill
import com.sheetpad.app.ui.Palette
import com.sheetpad.app.ui.SheetpadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ArchiveActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"

        fun intent(context: Context, file: File, name: String): Intent =
            Intent(context, ArchiveActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: File(path).name
        setContent {
            SheetpadTheme { ArchiveScreen(path, name, onBack = { finish() }) }
        }
    }
}

@Composable
private fun ArchiveScreen(path: String, name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var book by remember { mutableStateOf<ArchiveBook?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var dir by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(path) {
        val result = withContext(Dispatchers.IO) {
            runCatching { ArchiveBook.open(File(path), name) }
        }
        result.onSuccess { book = it }.onFailure { error = it.message ?: it.javaClass.simpleName }
    }

    LaunchedEffect(note) {
        if (note != null) {
            delay(2400)
            note = null
        }
    }

    val items: List<ZipItem> = book?.let { b ->
        runCatching { if (dir == null) b.children(b.startDir()) else b.children(dir!!) }.getOrDefault(emptyList())
    } ?: emptyList()

    fun openItem(item: ZipItem) {
        val b = book ?: return
        if (item.isDir) {
            dir = item.path
            return
        }
        working = item.name
        scope.launch {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val target = File(context.cacheDir, "archive-${System.currentTimeMillis()}").apply { mkdirs() }
                    b.extract(item, target)
                }
            }
            working = null
            extracted.onSuccess { file -> Opener.open(context, file, item.name) }
                .onFailure { note = "解压失败：${it.message ?: it.javaClass.simpleName}" }
        }
    }

    ViewerScaffold(
        title = name,
        subtitle = book?.let { "${it.kind.label} · ${it.entryCount} 个文件 · ${it.drawingCount} 张图纸" }
            ?: "正在读压缩包…",
        onBack = onBack
    ) {
        when {
            error != null -> ErrorPane(error!!, onBack)
            book == null -> Veil("正在读压缩包…")
            else -> Column(Modifier.fillMaxSize()) {
                if (dir != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                val current = dir ?: return@clickable
                                dir = current.substringBeforeLast('/', "")
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("← 上一层", fontSize = 13.sp, color = Palette.accent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "/" + (dir ?: ""),
                            fontSize = 12.sp,
                            color = Palette.sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LazyColumn(
                    // v1.0.20：edge-to-edge 后列表底部要给手势条让位，否则最后一行被压住
                    modifier = Modifier.navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.path }) { item ->
                        ArchiveRow(item) { openItem(item) }
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
        note?.let { text ->
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)) { MessagePill(text) }
            }
        }
        if (working != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x9904070A)),
                contentAlignment = Alignment.Center
            ) {
                Veil("正在解压「$working」…")
            }
        }
    }
}

@Composable
private fun ArchiveRow(item: ZipItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(Palette.card)
            .border(BorderStroke(1.dp, Palette.line), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val (icon, tint) = when {
            item.isDir -> R.drawable.ic_folder to Palette.sub
            item.ext == "pdf" -> R.drawable.ic_file_pdf to Palette.pdfAmber
            item.ext in setOf("dwg", "dxf") -> R.drawable.ic_file_cad to Palette.accent
            item.isNestedArchive -> R.drawable.ic_file_zip to Palette.zipBlue
            else -> R.drawable.ic_folder to Palette.sub
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF101A1E)),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.isDir) {
                Text(
                    if (item.size > 0) formatSize(item.size) else "大小未知",
                    fontSize = 11.sp,
                    color = Palette.sub
                )
            }
        }
        if (!item.isDir && (item.isDrawing || item.isNestedArchive)) {
            Text(
                if (item.isNestedArchive) "进入" else "打开",
                fontSize = 12.sp,
                color = Palette.accent
            )
        }
    }
}
