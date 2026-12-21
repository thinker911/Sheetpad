package com.sheetpad.pdf

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream
import java.io.InputStream

/**
 * 把 PDF 原样交给系统打印。
 *
 * 关键点：不做任何重绘，字节流直接拷进打印目标，所以打印结果与屏幕所见完全一致、
 * 且保持矢量，不会因为"打印"变成图片。
 */
class PdfPrintAdapter(
    private val jobName: String,
    private val pageCount: Int,
    private val opener: () -> InputStream
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(jobName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        try {
            FileOutputStream(destination.fileDescriptor).use { out ->
                opener().use { input -> input.copyTo(out, 64 * 1024) }
            }
            if (cancellationSignal?.isCanceled == true) callback.onWriteCancelled()
            else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message ?: "打印写入失败")
        }
    }
}

object PdfPrinter {

    /**
     * 系统里有没有可用的打印服务；很多国产 ROM 精简掉了，没有就别给入口。
     *
     * 注意：PrintManager.getPrintServices() 是 @SystemApi，应用层调不到，
     * 只能查有没有应用注册了打印服务。
     */
    fun hasPrintService(context: Context): Boolean {
        val probe = Intent("android.printservice.PrintService")
        val services = context.packageManager
            .queryIntentServices(probe, PackageManager.GET_META_DATA)
        return services.isNotEmpty()
    }

    fun print(context: Context, jobName: String, pageCount: Int, opener: () -> InputStream): Boolean {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        if (!hasPrintService(context)) return false
        pm.print(jobName, PdfPrintAdapter(jobName, pageCount, opener), PrintAttributes.Builder().build())
        return true
    }

    fun print(context: Context, source: PdfSource, jobName: String? = null): Boolean =
        print(context, jobName ?: source.displayName ?: "文档", source.pageCount) { source.openStream() }
}
