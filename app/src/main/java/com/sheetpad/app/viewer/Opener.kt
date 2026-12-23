package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import com.hongqi.cadtouch.io.ArchiveBook
import com.hongqi.cadtouch.io.ArchiveKind
import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.FileKinds
import com.sheetpad.app.data.ViewerPrefs
import java.io.File

/**
 * 按内容决定用哪个界面打开。
 *
 * 不看扩展名认压缩包：甲方发来的 "整套图纸.dat"、改过名的 rar 都按魔数走，
 * 和 cadcore 里 CadFileIo 的判断保持一致，避免两边说法不一样。
 */
object Opener {

    fun open(context: Context, file: File, name: String) {
        context.startActivity(intentFor(context, file, name))
    }

    fun intentFor(context: Context, file: File, name: String): Intent {
        val ext = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        val magic = runCatching { ArchiveBook.detect(file) }.getOrDefault(ArchiveKind.UNKNOWN)
        return when {
            magic != ArchiveKind.UNKNOWN -> ArchiveActivity.intent(context, file, name)
            FileKinds.of(ext) == FileKind.ZIP -> ArchiveActivity.intent(context, file, name)
            FileKinds.of(ext) == FileKind.PDF -> PdfReader.intent(context, file, name)
            ext == "dwg" && ViewerPrefs.dwgEngine(context) == ViewerPrefs.ENGINE_WEB ->
                DwgWebActivity.intent(context, file, name)
            else -> CadActivity.intent(context, file, name)
        }
    }
}
