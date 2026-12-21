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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.sheetpad.app.R
import com.sheetpad.app.ui.Palette
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.pdf.PdfPageView
import com.sheetpad.pdf.PdfPrinter
import com.sheetpad.pdf.PdfShare
import com.sheetpad.pdf.SystemPdfSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PdfActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"

        fun intent(context: Context, file: File, name: String): Intent =
            Intent(context, PdfActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: File(path).name
        setContent {
            SheetpadTheme { PdfScreen(path, name, onBack = { finish() }) }
        }
    }
}

@Composable
private fun PdfScreen(path: String, name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<SystemPdfSource?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pageView by remember { mutableStateOf<PdfPageView?>(null) }
    var bound by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var note by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(path) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                SystemPdfSource.open(context, uri, name)
            }
        }
        result.onSuccess {
            source = it
            total = it.pageCount
        }.onFailure {
            error = it.message ?: it.javaClass.simpleName
        }
    }

    LaunchedEffect(note) {
        if (note != null) {
            kotlinx.coroutines.delay(2400)
            note = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pageView?.release()
            source?.close()
        }
    }

    CanvasShell(
        onBack = onBack,
        progress = if (source == null && error == null) -1f else null,
        progressLabel = if (source == null && error == null) "正在打开 PDF…" else null,
        actions = listOf(
            ViewerAction("打印", enabled = source != null, iconRes = R.drawable.ic_print) {
                val src = source ?: return@ViewerAction
                val ok = runCatching { PdfPrinter.print(context, src, name) }.getOrDefault(false)
                note = if (ok) "已送到系统打印" else "这台设备没有可用的打印服务"
            },
            ViewerAction("分享", enabled = source != null, iconRes = R.drawable.ic_share) {
                val src = source ?: return@ViewerAction
                scope.launch {
                    val staged = withContext(Dispatchers.IO) { PdfShare.stage(context, src, name) }
                    if (staged != null) {
                        PdfShare.shareFile(context, staged, name)
                    } else {
                        note = "无法导出这个 PDF"
                    }
                }
            }
        ),
        bottomBar = {
            if (total > 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(Color(0xD10B1013))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PageButton("上一页", page > 0) { pageView?.prevPage() }
                    Text("${page + 1} / $total", fontSize = 13.sp, color = Palette.text)
                    PageButton("下一页", page < total - 1) { pageView?.nextPage() }
                }
            }
        }
    ) {
        when {
            error != null -> ErrorPane(error!!, onBack)
            source == null -> Veil("正在打开 PDF…")
            else -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                AndroidView(
                    factory = { ctx ->
                        PdfPageView(ctx).also { view ->
                            view.setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
                            view.listener = object : PdfPageView.Listener {
                                override fun onPageChanged(index: Int, count: Int) {
                                    page = index
                                    total = count
                                }

                                override fun onRenderError(message: String) {
                                    note = message
                                }

                                override fun onScaleChanged(scale: Float) = Unit
                            }
                            pageView = view
                        }
                    },
                    update = { view ->
                        val src = source
                        if (src != null && !bound) {
                            bound = true
                            view.setSource(src, 0)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                note?.let { text ->
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 20.dp)
                    ) { com.sheetpad.app.ui.MessagePill(text) }
                }
            }
        }
    }
}

@Composable
private fun PageButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(BorderStroke(1.dp, if (enabled) Palette.line else Color.Transparent), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 13.sp, color = if (enabled) Palette.text else Palette.sub)
    }
}
