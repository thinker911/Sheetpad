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
import com.sheetpad.app.R
import com.sheetpad.app.data.DerivedCache
import com.sheetpad.app.ui.MessagePill
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.pdf.PdfShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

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
    val cache = remember { DerivedCache(context) }

    var doc by remember { mutableStateOf<CadDocument?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("正在打开…") }
    var progress by remember { mutableStateOf<Float?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(path) {
        val file = File(path)
        progress = -1f
        status = "正在打开…"
        val sha = withContext(Dispatchers.IO) { sha256(file) }

        // 1) 先看缓存：导入时已经预处理过，这里只读几 MB 二进制
        if (sha != null) {
            val cached = withContext(Dispatchers.IO) { cache.load(sha) }
            if (cached != null) {
                doc = cached
                status = "${cached.entities.size} 个图形 · ${cached.sourceFormat} · 已用缓存"
                progress = null
                return@LaunchedEffect
            }
        }

        // 2) 没缓存就解析：DWG 要先转 DXF（拿不到百分比，走不确定进度），解析本身有百分比
        status = "正在转换 DWG…"
        val result = withContext(Dispatchers.IO) {
            runCatching {
                CadFileIo().openLocal(file, name) { percent ->
                    progress = percent / 100f
                    status = "正在解析图纸… $percent%"
                }
            }
        }
        result.onSuccess { opened ->
            when (opened) {
                is CadFileIo.OpenResult.Drawing -> {
                    doc = opened.doc
                    status = "${opened.doc.entities.size} 个图形 · ${opened.doc.sourceFormat}"
                    progress = null
                    if (sha != null) {
                        withContext(Dispatchers.IO) { cache.save(sha, opened.doc) }
                    }
                }

                is CadFileIo.OpenResult.Pdf -> error = "这个文件其实是 PDF，请用 PDF 查看器打开"
                is CadFileIo.OpenResult.Archive -> error = "这个文件是压缩包，先进压缩包再点里面的图纸"
            }
        }.onFailure { failure ->
            progress = null
            error = friendly(failure)
        }
    }

    LaunchedEffect(note) {
        if (note != null) {
            delay(2600)
            note = null
        }
    }

    CanvasShell(
        onBack = onBack,
        progress = if (doc == null && error == null) progress else null,
        progressLabel = if (doc == null && error == null) status else null,
        actions = listOf(
            ViewerAction(
                label = "导出整页 PDF",
                iconRes = R.drawable.ic_file_pdf,
                enabled = doc != null && !exporting
            ) {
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
            error != null -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                ErrorPane(error!!, onBack)
            }

            doc == null -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                Veil(status, spinner = false)
            }

            else -> Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        CadView(ctx).also { view ->
                            view.setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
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
            }
        }

        note?.let { text ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) { MessagePill(text) }
        }
    }
}

private fun sha256(file: File): String? = runCatching {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}.getOrNull()

/** 把技术性异常翻成人话：OOM 就是图太大，别把 ART 原文糊到用户脸上 */
private fun friendly(t: Throwable): String {
    if (t is OutOfMemoryError || t.cause is OutOfMemoryError) {
        return "这张图纸太大，内存不够解析。\n" +
            "可以先在设置里清一下缓存，或者在电脑上另存为 DXF、按图框拆成几份再打开。"
    }
    val msg = t.message ?: t.javaClass.simpleName
    return if (msg.contains("OutOfMemory", ignoreCase = true)) {
        "这张图纸太大，内存不够解析。\n建议在电脑上另存为 DXF 后重试。"
    } else {
        msg
    }
}
