package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * v1.2.34：看图页诊断日志落盘。
 *
 * 此前日志只在内存保留最近 30 行，多布局大图一次转换会刷掉关键的
 * `acex-frame` / `frame-check` / `refit-after-convert`，真机无法回传完整时序。
 * 这里追加写入应用私有目录文件，按体积截断保留尾部，并可复制到 cache/shared
 * 经 FileProvider 分享。写入走单线程，避免阻塞主线程。
 */
object DiagnosticLogStore {
    private const val DIR_NAME = "diagnostics"
    private const val FILE_NAME = "cad-log.txt"
    private const val MAX_BYTES = 1_200_000L
    private const val TRIM_TO_BYTES = 600_000L
    private const val CHECK_EVERY_LINES = 120

    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sheetpad-diag-log").apply { isDaemon = true }
    }
    private val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var linesSinceCheck = 0

    private fun logFile(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        return File(dir, FILE_NAME)
    }

    fun append(context: Context, message: String) {
        val appContext = context.applicationContext
        val line = "${ts.format(Date())} ${message.take(2000)}\n"
        io.execute {
            runCatching {
                val f = logFile(appContext)
                f.appendText(line, Charsets.UTF_8)
                linesSinceCheck++
                if (linesSinceCheck >= CHECK_EVERY_LINES) {
                    linesSinceCheck = 0
                    if (f.length() > MAX_BYTES) trimTail(f)
                }
            }
        }
    }

    /** 截断为尾部约 [TRIM_TO_BYTES]，避免无限增长；按 UTF-8 字节直接截可能切坏多字节字符，忽略首行残片。 */
    private fun trimTail(f: File) {
        runCatching {
            val all = f.readBytes()
            if (all.size <= MAX_BYTES) return
            val start = (all.size - TRIM_TO_BYTES).coerceAtLeast(0L).toInt()
            var cut = start
            // 跳过可能被截断的第一行（找到第一个换行之后）。
            while (cut < all.size && all[cut] != '\n'.code.toByte()) cut++
            if (cut < all.size) cut++
            f.writeBytes(all.copyOfRange(cut, all.size))
        }
    }

    /** 读取完整落盘日志；供“复制全部”使用。 */
    fun readText(context: Context): String =
        runCatching { logFile(context.applicationContext).readText(Charsets.UTF_8) }
            .getOrDefault("")

    /**
     * 复制到 FileProvider 已声明的 cache/shared 目录并返回分享 Intent；
     * 失败返回 null。
     */
    fun shareIntent(context: Context): Intent? {
        return runCatching {
            val src = logFile(context.applicationContext)
            if (!src.exists() || src.length() == 0L) return@runCatching null
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val dst = File(sharedDir, "sheetpad-cad-log.txt")
            src.copyTo(dst, overwrite = true)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                dst
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sheetpad CAD 诊断日志")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }
}
