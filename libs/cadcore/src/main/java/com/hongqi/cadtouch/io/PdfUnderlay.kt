package com.hongqi.cadtouch.io

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File

/**
 * PDF 底图 / 查看器。
 * 使用系统自带的 PdfRenderer（API 21+，无需任何第三方库、无需联网），
 * 按需把当前页渲染成位图，供画布叠加显示或独立浏览。
 *
 * 说明：PdfRenderer 是位图渲染，放大到很大倍数后会变糊；
 * 这里用"按当前缩放重新渲染更高分辨率"的方式缓解（上限 3000px 宽）。
 */
class PdfUnderlay private constructor(
    private val pfd: ParcelFileDescriptor,
    val file: File
) : Closeable {

    private val renderer = PdfRenderer(pfd)
    private var cachedPage = -1
    private var cachedBitmap: Bitmap? = null
    private var cachedWidth = 0

    val pageCount: Int get() = renderer.pageCount

    val name: String get() = file.name

    /** 页面尺寸，单位：PDF 点（1/72 英寸） */
    fun pageSize(pageIndex: Int): Pair<Double, Double> {
        val idx = pageIndex.coerceIn(0, pageCount - 1)
        renderer.openPage(idx).use { p ->
            return p.width.toDouble() to p.height.toDouble()
        }
    }

    /**
     * 取指定页的位图。desiredWidthPx 是期望的像素宽度，
     * 若缓存分辨率不足会重新渲染（放大不超过上限）。
     */
    fun bitmap(pageIndex: Int, desiredWidthPx: Int): Bitmap? {
        val idx = pageIndex.coerceIn(0, pageCount - 1)
        val target = desiredWidthPx.coerceIn(320, MAX_WIDTH)
        val cached = cachedBitmap
        if (cached != null && cachedPage == idx && cachedWidth >= target * 0.8) return cached
        if (cached != null && cachedPage == idx && cachedWidth >= target) return cached
        // 缓存还够用（分辨率高于需求）就不重渲
        if (cached != null && cachedPage == idx && cachedWidth > target * 0.6) return cached

        val old = cachedBitmap
        val fresh = renderPage(idx, target)
        cachedBitmap = fresh
        cachedPage = idx
        cachedWidth = target
        if (old != null && old !== fresh && !old.isRecycled) old.recycle()
        return fresh
    }

    private fun renderPage(index: Int, widthPx: Int): Bitmap? {
        val page = renderer.openPage(index)
        return try {
            val ratio = page.height.toFloat() / page.width.toFloat()
            val w = widthPx.coerceAtLeast(64)
            val h = (w * ratio).toInt().coerceAtLeast(64)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        } catch (t: Throwable) {
            null
        } finally {
            page.close()
        }
    }

    fun invalidateCache() {
        cachedBitmap?.let { if (!it.isRecycled) it.recycle() }
        cachedBitmap = null
        cachedPage = -1
        cachedWidth = 0
    }

    override fun close() {
        invalidateCache()
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }

    companion object {
        private const val MAX_WIDTH = 3000

        fun open(file: File): PdfUnderlay {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            return PdfUnderlay(pfd, file)
        }
    }
}
