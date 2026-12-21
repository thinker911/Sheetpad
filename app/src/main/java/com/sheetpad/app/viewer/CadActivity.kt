package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hongqi.cadtouch.export.PdfExporter
import com.hongqi.cadtouch.io.CadFileIo
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.view.CadView
import com.sheetpad.app.ui.MessagePill
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.pdf.PdfShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CadActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"

        fun intent(context: Context, file: File, name: String): Intent =
            Intent(context, CadActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: File(path).name
        setContent {
            SheetpadTheme {
                CadScreen(path = path, name = name, onBack = { finish() })
            }
        }
    }
}

@Composable
private fun CadScreen(path: String, name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var doc by remember { mutableStateOf<CadDocument?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("正在解析图纸…") }
    var cadView by remember { mutableStateOf<CadView?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(path) {
        val result = withContext(Dispatchers.IO) {
            runCatching { CadFileIo().openLocal(File(path), name) }
        }
        result.onSuccess { opened ->
            when (opened) {
                is CadFileIo.OpenResult.Drawing -> {
                    doc = opened.doc
                    status = "${opened.doc.entities.size} 个图形"
                }

                is CadFileIo.OpenResult.Pdf -> error = "这个文件其实是 PDF，请用 PDF 查看器打开"
                is CadFileIo.OpenResult.Archive -> error = "这个文件是压缩包，先进压缩包再点里面的图纸"
            }
        }.onFailure { error = it.message ?: it.javaClass.simpleName }
    }

    LaunchedEffect(note) {
        if (note != null) {
            delay(2600)
            note = null
        }
    }

    ViewerScaffold(
        title = name,
        subtitle = doc?.let { "${it.entities.size} 个图形 · ${it.sourceFormat}" } ?: status,
        onBack = onBack,
        actions = listOf(
            ViewerAction("导出 PDF", enabled = doc != null && !exporting) {
                val current = doc ?: return@ViewerAction
                exporting = true
                scope.launch {
                    val outcome = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val base = name.substringBeforeLast('.', name)
                            val out = File(dir, "$base-${System.currentTimeMillis() % 100000}.pdf")
                            out.outputStream().use { stream -> PdfExporter.export(context, current, stream) }
                            out
                        }
                    }
                    exporting = false
                    outcome.onSuccess { file ->
                        val shared = PdfShare.shareFile(context, file, name.substringBeforeLast('.', name))
                        note = if (shared) "已生成 PDF，选择要分享到哪里" else "已生成 PDF：${file.name}"
                    }.onFailure { note = "导出失败：${it.message ?: it.javaClass.simpleName}" }
                }
            }
        )
    ) {
        when {
            error != null -> ErrorPane(error!!, onBack)
            doc == null -> Veil(status)
            else -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                AndroidView(
                    factory = { ctx ->
                        CadView(ctx).also { view ->
                            view.setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
                            cadView = view
                        }
                    },
                    update = { view ->
                        val target = doc
                        if (target != null && view.doc !== target) {
                            view.onStatus = { msg -> status = msg }
                            view.setDocument(target, fit = true)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                note?.let { text ->
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                    ) { MessagePill(text) }
                }
            }
        }
    }
}
