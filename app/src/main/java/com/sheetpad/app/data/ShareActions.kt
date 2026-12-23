package com.sheetpad.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * 首页多选文件分享：直接走系统分享面板，不做自定义分享 UI。
 * 文件本体位于 FileProvider 已声明的 files/sheetpad 目录。
 */
object ShareActions {

    fun shareFiles(context: Context, files: List<File>): Boolean {
        val valid = files.filter { it.isFile && it.length() > 0L }
        if (valid.isEmpty()) return false

        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>(valid.size)
        for (file in valid) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, authority, file)
            }.getOrNull() ?: continue
            uris += uri
        }
        if (uris.isEmpty()) return false

        val action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
        val intent = Intent(action).apply {
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (uris.size == 1) {
                putExtra(Intent.EXTRA_STREAM, uris.first())
            } else {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        val chooser = Intent.createChooser(intent, if (uris.size == 1) "分享文件" else "分享 ${uris.size} 个文件")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
