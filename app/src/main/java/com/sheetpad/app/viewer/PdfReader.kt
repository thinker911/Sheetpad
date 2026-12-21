package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import com.nless.mypdf.ui.PdfViewerActivity
import java.io.File

/**
 * PDF 阅读页的入口。
 *
 * 阅读页来自开源项目 MyPDF（Apache-2.0），代码在 libs/pdfreader，界面与手势都是
 * 它原来的实现，我们不在这边再包一层 Compose，避免缩放/选中/批注这些手势打架。
 * 传参沿用它的约定：pdf_path / pdf_name。
 */
object PdfReader {

    fun intent(context: Context, file: File, name: String): Intent =
        Intent(context, PdfViewerActivity::class.java)
            .putExtra("pdf_path", file.absolutePath)
            .putExtra("pdf_name", name)
}
