package com.sheetpad.pdf

import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import java.io.File
import java.io.InputStream

/**
 * PDF 数据源抽象。
 *
 * 阅图只做"看"，所以这一层刻意做得很窄：页数、页面尺寸、把某一页的某个矩形画进位图。
 * 将来如果要接 PDFium 或加文字搜索，换实现即可，画布与交互不用动。
 */
interface PdfSource {

    /** 页数，至少 1 */
    val pageCount: Int

    /** 文档显示名，用于顶栏 */
    val displayName: String?

    /** 页面尺寸，单位 pt（1pt = 1/72 英寸） */
    fun pageSize(index: Int): RectF

    /**
     * 把 [index] 页的 [srcRect]（页面坐标，pt）画进 [dst]。
     * 实现必须保证线程安全调用串行化：系统 PdfRenderer 同一时刻只允许一页打开。
     */
    fun render(index: Int, dst: Bitmap, srcRect: RectF)

    /** 打印 / 共享用：重新打开一份输入流，调用方负责关闭 */
    fun openStream(): InputStream

    fun close()
}

/** 页面尺寸缓存，避免反复开页面。 */
internal class PageSizeCache(private val source: PdfSource) {
    private val sizes = HashMap<Int, RectF>()
    fun get(index: Int): RectF = sizes.getOrPut(index) { source.pageSize(index) }
}

/** 系统 PdfRenderer 的错误出口，交给界面决定怎么提示。 */
class PdfOpenException(message: String, cause: Throwable? = null) : Exception(message, cause)
