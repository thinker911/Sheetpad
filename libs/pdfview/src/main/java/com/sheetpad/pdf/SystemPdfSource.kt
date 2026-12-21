package com.sheetpad.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.InputStream

/**
 * 基于系统 PdfRenderer 的实现。零依赖、零体积，代价是没有文字层（阅图不需要）。
 *
 * 两个必须遵守的约束：
 * 1. PdfRenderer 同一时刻只允许打开一个 Page，所有渲染串行化；
 * 2. 不是线程安全的，所有调用都过 [lock]。
 */
class SystemPdfSource private constructor(
    private val context: Context,
    private val uri: Uri,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val cacheCopy: File?,
    override val displayName: String?
) : PdfSource {

    private val lock = Any()
    private var closed = false

    override val pageCount: Int = renderer.pageCount.coerceAtLeast(1)

    override fun pageSize(index: Int): RectF = synchronized(lock) {
        checkOpen()
        val i = index.coerceIn(0, pageCount - 1)
        renderer.openPage(i).use { p ->
            RectF(0f, 0f, p.width.toFloat(), p.height.toFloat())
        }
    }

    override fun render(index: Int, dst: Bitmap, srcRect: RectF) {
        synchronized(lock) {
            checkOpen()
            val i = index.coerceIn(0, pageCount - 1)
            val s = dst.width / srcRect.width()
            val matrix = Matrix().apply {
                setScale(s, s)
                postTranslate(-srcRect.left * s, -srcRect.top * s)
            }
            renderer.openPage(i).use { page ->
                dst.eraseColor(android.graphics.Color.WHITE)
                page.render(dst, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    override fun openStream(): InputStream {
        cacheCopy?.let { return it.inputStream() }
        return context.contentResolver.openInputStream(uri)
            ?: throw PdfOpenException("无法读取文件")
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }

    private fun checkOpen() {
        if (closed) throw PdfOpenException("文档已关闭")
    }

    companion object {
        /**
         * 打开 PDF。[name] 只用于顶栏显示。
         *
         * 有些 provider（网盘、部分文件管理器）给的是管道而不是可随机读写的文件，
         * PdfRenderer 需要 seekable fd，这种情况先落到 cacheDir 再打开。
         */
        fun open(context: Context, uri: Uri, name: String? = null): SystemPdfSource {
            var cache: File? = null
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw PdfOpenException("无法打开文件")
                if (pfd.statSize < 0) {
                    runCatching { pfd.close() }
                    cache = File(context.cacheDir, "pdf-open-${System.currentTimeMillis()}.pdf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        cache.outputStream().use { out -> input.copyTo(out) }
                    } ?: throw PdfOpenException("无法读取文件内容")
                    pfd = ParcelFileDescriptor.open(cache, ParcelFileDescriptor.MODE_READ_ONLY)
                }
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (e: SecurityException) {
                    throw PdfOpenException("这个 PDF 加了密码，暂不支持", e)
                }
                return SystemPdfSource(context, uri, pfd, renderer, cache, name)
            } catch (e: PdfOpenException) {
                runCatching { pfd?.close() }
                throw e
            } catch (e: Exception) {
                runCatching { pfd?.close() }
                throw PdfOpenException("PDF 打不开：${e.message ?: e.javaClass.simpleName}", e)
            }
        }
    }
}
