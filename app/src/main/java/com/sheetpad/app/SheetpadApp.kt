package com.sheetpad.app

import android.app.Activity
import android.app.Application
import com.nless.mypdf.host.PdfHost
import com.sheetpad.app.pdf.PdfActions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

/**
 * 进程起来时要做的两件事，都跟 PDF 阅读内核有关：
 *
 * 1. PDFBox 要先把字体资源装载路径准备好，否则批注写回时找不到字形表；
 * 2. 阅读页的「打印」「分享」由本 App 实现，装进去之后那边才敢显示这两项。
 */
class SheetpadApp : Application() {

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
        PdfHost.install(object : PdfHost.Actions {
            override fun onPrint(activity: Activity, path: String, name: String) {
                PdfActions.print(activity, path, name)
            }

            override fun onShare(activity: Activity, path: String, name: String) {
                PdfActions.share(activity, path, name)
            }
        })
    }
}
