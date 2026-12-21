package com.sheetpad.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

/**
 * 多选文件，并且**真的把类型过滤传给系统选择器**。
 *
 * 为什么不用 `ActivityResultContracts.OpenMultipleDocuments`：
 * 它无论收到几个 MIME 都把 type 固定成通配符，再挂 EXTRA_MIME_TYPES。
 * 小米 / HyperOS 的「安全访问」选择器只认 `intent.type`，不认 EXTRA_MIME_TYPES，
 * 于是「最近」页会把相册截图、录音、APK 全列出来（v1.0.09 就是这个现象）。
 *
 * 这里按传入的 MIME 个数分流：
 * - 只传一个具体 MIME → `setType(那个 MIME)`，系统按类型过滤，「最近」也干净；
 * - 传多个（兜底入口）→ 退回通配符 type + EXTRA_MIME_TYPES，能选到就算赢。
 */
class OpenDocumentsFiltered : ActivityResultContract<Array<String>, List<Uri>>() {

    private val wildcard = "*" + "/" + "*"

    override fun createIntent(context: Context, input: Array<String>): Intent {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        if (input.size == 1) {
            intent.type = input[0]
        } else {
            intent.type = wildcard
            intent.putExtra(Intent.EXTRA_MIME_TYPES, input)
        }
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip = intent.clipData
        if (clip != null) {
            return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it)?.uri }
        }
        return listOfNotNull(intent.data)
    }
}
