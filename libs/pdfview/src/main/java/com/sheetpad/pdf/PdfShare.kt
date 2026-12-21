package com.sheetpad.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * 共享一个 PDF。
 *
 * 一律先落到 cacheDir/shared 再经 FileProvider 分享：
 * 直接转发别家的 content:// 会因为权限没授出去而失败。
 */
object PdfShare {

    fun shareFile(context: Context, file: File, title: String, chooserTitle: String = "共享图纸"): Boolean {
        if (!file.exists()) return false
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return shareUri(context, uri, title, chooserTitle)
    }

    fun shareUri(context: Context, uri: Uri, title: String, chooserTitle: String = "共享图纸"): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /** 把数据源落成缓存文件再分享，返回落盘文件（失败返回 null） */
    fun stage(context: Context, source: PdfSource, fileName: String): File? {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val out = File(dir, fileName)
        return runCatching {
            source.openStream().use { input -> out.outputStream().use { o -> input.copyTo(o) } }
            out
        }.getOrNull()
    }
}
