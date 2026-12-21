package com.sheetpad.app.pdf

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.FileInputStream

/**
 * PDF 阅读页右上角 ⋯ 里的「打印」「分享」落到这里。
 *
 * 阅读页在库里，不认得我们的 FileProvider 和打印链路，所以只上抛路径；
 * 真正动手都在 App 这一层，将来换别家阅读内核也不用改这块。
 */
object PdfActions {

    fun print(activity: Activity, path: String, name: String): Boolean {
        val file = File(path)
        if (!file.exists()) {
            toast(activity, "文件不在了，可能被清理掉了")
            return false
        }
        val title = name.substringBeforeLast('.', name).ifBlank { "文档" }
        val pages = runCatching { PDDocument.load(file).use { it.numberOfPages } }.getOrDefault(1)
        val ok = runCatching {
            PdfPrinter.print(activity, title, pages) { FileInputStream(file) }
        }.getOrDefault(false)
        if (!ok) toast(activity, "这台机器没有可用的打印服务")
        return ok
    }

    fun share(activity: Activity, path: String, name: String): Boolean =
        shareFile(activity, File(path), name.substringBeforeLast('.', name).ifBlank { "文档" })

    /** 分享任意一个已落盘的 PDF（导出后顺手分享也走这里） */
    fun shareFile(context: Context, file: File, title: String): Boolean {
        if (!file.exists()) {
            toast(context, "文件不在了，可能被清理掉了")
            return false
        }
        val authority = "${context.packageName}.fileprovider"
        val uri: Uri = runCatching { FileProvider.getUriForFile(context, authority, file) }
            .getOrElse {
                toast(context, "分享失败：文件路径没暴露出去")
                return false
            }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "共享 PDF")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrElse {
            toast(context, "没有可以接收 PDF 的应用")
            false
        }
    }

    private fun toast(context: Context, msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
}
