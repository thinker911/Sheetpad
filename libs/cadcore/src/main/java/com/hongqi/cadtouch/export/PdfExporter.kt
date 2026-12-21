package com.hongqi.cadtouch.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.render.AciColors
import com.hongqi.cadtouch.render.CadRenderer
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * 图纸导出 PDF：整张图缩放到一页，白底矢量输出。
 *
 * 三件必须做对的事：
 * 1. 线宽按物理毫米换算成 pt（1mm ≈ 2.8346pt），**不跟随屏幕缩放**，否则打印出来线粗得像马克笔；
 * 2. 配色换成白底深线（[AciColors.forLightCanvas]），黄、青在白纸上几乎看不见；
 * 3. 文字走独立一遍绘制，避免 y 轴翻转把字画倒。
 */
object PdfExporter {

    enum class Paper(val wMm: Float, val hMm: Float, val label: String) {
        A4(210f, 297f, "A4"),
        A3(297f, 420f, "A3"),
        A2(420f, 594f, "A2"),
        A1(594f, 841f, "A1"),
        A0(841f, 1189f, "A0")
    }

    data class Options(
        val paper: Paper = Paper.A3,
        /** 页边距，毫米 */
        val marginMm: Float = 12f,
        /** 线宽整体倍数，0.5 更清爽，2 更重 */
        val lineWeightScale: Float = 1f,
        /** true 则全部黑线，不保留图层颜色 */
        val monochrome: Boolean = false,
        /** 是否画白色底；关掉可以出透明底，叠在别的素材上 */
        val whiteBackground: Boolean = true
    )

    private const val PT_PER_MM = 2.8346457f

    class Result(val pageWidthPt: Float, val pageHeightPt: Float, val scale: Float)

    /**
     * 把 [doc] 画进一页 PDF 写入 [out]。
     * 调用方负责关闭 [out]；此函数会自行 [PdfDocument.finishPage] / [PdfDocument.close]。
     */
    fun export(context: Context, doc: CadDocument, out: OutputStream, options: Options = Options()): Result {
        val bounds = doc.contentBounds() ?: throw IllegalArgumentException("图纸是空的，没有可导出的内容")
        val wWorld = max(bounds.maxX - bounds.minX, 1e-6)
        val hWorld = max(bounds.maxY - bounds.minY, 1e-6)

        // 横竖：图纸比纸更"宽"就横放
        val landscape = wWorld / hWorld > 1f
        val paperWmm = if (landscape) options.paper.hMm else options.paper.wMm
        val paperHmm = if (landscape) options.paper.wMm else options.paper.hMm

        val pageWpt = paperWmm * PT_PER_MM
        val pageHpt = paperHmm * PT_PER_MM
        val marginPt = options.marginMm * PT_PER_MM
        val boxWpt = pageWpt - marginPt * 2
        val boxHpt = pageHpt - marginPt * 2

        val scale: Float = min(boxWpt / wWorld.toFloat(), boxHpt / hWorld.toFloat())
        val drawW: Float = wWorld.toFloat() * scale
        val drawH: Float = hWorld.toFloat() * scale
        val offsetX: Float = marginPt + (boxWpt - drawW) / 2f
        val offsetY: Float = marginPt + (boxHpt - drawH) / 2f

        val pdf = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(
            pageWpt.toInt().coerceAtLeast(1),
            pageHpt.toInt().coerceAtLeast(1),
            1
        ).create()
        val page = pdf.startPage(info)
        val canvas = page.canvas

        if (options.whiteBackground) canvas.drawColor(Color.WHITE)

        val renderer = CadRenderer().apply { setOrigin(Point2(bounds.minX, bounds.minY)) }

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            textAlign = Paint.Align.LEFT
        }

        // 几何部分：y 轴翻转（CAD 向上为正，Canvas 向下为正）
        canvas.save()
        canvas.translate(offsetX, offsetY + drawH)
        canvas.scale(scale, -scale)

        for (e in doc.entities) {
            val layer = doc.layerOf(e.layer)
            if (!layer.visible) continue
            val aci = if (e.colorAci > 0) e.colorAci else layer.colorAci
            val color = if (options.monochrome) Color.BLACK else AciColors.forLightCanvas(aci)

            if (e is TextEntity) continue // 文字单独一遍，避免翻转
            if (e is PointEntity) {
                fill.color = color
                // 点在图里表示"节点"，打印用固定 0.35mm 小圆点
                canvas.drawCircle(
                    (e.position.x - bounds.minX).toFloat(),
                    (e.position.y - bounds.minY).toFloat(),
                    0.35f * PT_PER_MM / scale, fill
                )
                continue
            }
            val path = renderer.pathFor(e) ?: continue
            stroke.color = color
            val mm = max(layer.lineWeight, 0.05f) * options.lineWeightScale
            stroke.strokeWidth = max(mm * PT_PER_MM, 0.35f) / scale
            canvas.drawPath(path, stroke)
        }
        canvas.restore()

        // 文字：正向绘制，位置手动换算
        for (e in doc.entities) {
            if (e !is TextEntity) continue
            val layer = doc.layerOf(e.layer)
            if (!layer.visible) continue
            val aci = if (e.colorAci > 0) e.colorAci else layer.colorAci
            textPaint.color = if (options.monochrome) Color.BLACK else AciColors.forLightCanvas(aci)
            val sizePt = (e.height * scale).toFloat()
            if (sizePt < 1f) continue          // 小于 1pt 的字打印机印不出来，跳过
            textPaint.textSize = sizePt
            val x: Float = offsetX + (e.position.x - bounds.minX).toFloat() * scale
            val y: Float = offsetY + drawH - (e.position.y - bounds.minY).toFloat() * scale
            canvas.save()
            if (e.rotation != 0.0) canvas.rotate(-e.rotation.toFloat(), x, y)
            canvas.drawText(e.text, x, y, textPaint)
            canvas.restore()
        }

        pdf.finishPage(page)
        pdf.writeTo(out)
        pdf.close()
        return Result(pageWpt, pageHpt, scale)
    }

    /** 默认文件名：源文件名去掉扩展名 + 纸型 */
    fun suggestedName(doc: CadDocument, paper: Paper): String {
        val base = doc.sourceName?.substringBeforeLast('.') ?: "图纸"
        return "$base-${paper.label}.pdf"
    }

    /** 给界面的纸型建议：图纸越"大"，默认给越大张纸 */
    fun suggestPaper(doc: CadDocument): Paper {
        val b: Bounds = doc.contentBounds() ?: return Paper.A3
        val w = b.maxX - b.minX
        val h = b.maxY - b.minY
        val longest = max(w, h)
        // 按常见制图习惯：A3 约 420mm，A1 约 841mm
        return when {
            longest <= 450 -> Paper.A3
            longest <= 650 -> Paper.A2
            longest <= 900 -> Paper.A1
            else -> Paper.A0
        }
    }
}
