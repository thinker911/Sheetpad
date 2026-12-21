package com.sheetpad.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.min

/**
 * PDF 画布：单页显示 + 自由缩放。
 *
 * 清晰度策略（两层位图）：
 * - overview：整页概览，缩放过程中先撑住画面，不闪白；
 * - sharp：只渲染当前视口那一块，按屏幕 1:1 出图，静止 250ms 后替换上去。
 *
 * 为什么这么做：系统 PdfRenderer 只能一页一页串行渲染，不能像 PDFium 那样预渲染多页。
 * 只看单页的场景下，这个限制可以忽略；放大后的清晰度靠"按视口重渲"补齐。
 */
class PdfPageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onPageChanged(index: Int, count: Int)
        fun onRenderError(message: String)
        fun onScaleChanged(scale: Float)
    }

    var listener: Listener? = null

    private var source: PdfSource? = null
    private val sizes = HashMap<Int, RectF>()

    private var pageIndex = 0
    private var scale = 1f          // 屏幕像素 / pt
    private var tx = 0f
    private var ty = 0f

    private var overview: Bitmap? = null
    private var overviewPage = -1
    private var sharp: Bitmap? = null
    private var sharpSrc: RectF? = null
    private var sharpPage = -1

    private val executor = Executors.newSingleThreadExecutor()
    private val generation = AtomicInteger(0)
    private val idleToken = AtomicInteger(0)

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint().apply { color = Color.parseColor("#1B1E23") }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val factor = d.scaleFactor
            val next = (scale * factor).coerceIn(minScale(), maxScale())
            val real = next / scale
            // 以手指焦点为中心缩放
            tx = d.focusX - (d.focusX - tx) * real
            ty = d.focusY - (d.focusY - ty) * real
            scale = next
            clamp()
            listener?.onScaleChanged(scale)
            invalidate()
            scheduleSharp()
            return true
        }
    })

    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (scaleDetector.isInProgress) return false
            tx -= dx
            ty -= dy
            clamp()
            invalidate()
            scheduleSharp()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val target = if (scale > fitScale() * 1.8f) fitScale() else fitScale() * 3f
            val real = target / scale
            tx = e.x - (e.x - tx) * real
            ty = e.y - (e.y - ty) * real
            scale = target
            clamp()
            invalidate()
            scheduleSharp()
            listener?.onScaleChanged(scale)
            return true
        }
    })

    // ---------------------------------------------------------------- 对外

    fun setSource(src: PdfSource?, startPage: Int = 0) {
        source?.close()
        source = src
        sizes.clear()
        overview?.recycle(); overview = null
        sharp?.recycle(); sharp = null
        overviewPage = -1
        sharpPage = -1
        pageIndex = startPage.coerceIn(0, (src?.pageCount ?: 1) - 1)
        if (src != null) {
            fitPage()
            requestOverview()
            listener?.onPageChanged(pageIndex, src.pageCount)
        }
        invalidate()
    }

    fun currentPage(): Int = pageIndex

    fun pageCount(): Int = source?.pageCount ?: 0

    fun goToPage(index: Int) {
        val src = source ?: return
        val i = index.coerceIn(0, src.pageCount - 1)
        if (i == pageIndex) return
        pageIndex = i
        sharp?.recycle(); sharp = null
        sharpPage = -1
        fitPage()
        requestOverview()
        listener?.onPageChanged(pageIndex, src.pageCount)
        invalidate()
    }

    fun nextPage() = goToPage(pageIndex + 1)

    fun prevPage() = goToPage(pageIndex - 1)

    fun fitToScreen() {
        fitPage()
        invalidate()
        scheduleSharp()
    }

    fun zoomBy(factor: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val next = (scale * factor).coerceIn(minScale(), maxScale())
        val real = next / scale
        tx = cx - (cx - tx) * real
        ty = cy - (cy - ty) * real
        scale = next
        clamp()
        invalidate()
        scheduleSharp()
        listener?.onScaleChanged(scale)
    }

    fun release() {
        executor.shutdownNow()
        source?.close()
        source = null
        overview?.recycle(); overview = null
        sharp?.recycle(); sharp = null
    }

    // ---------------------------------------------------------------- 几何

    private fun pageSize(index: Int = pageIndex): RectF {
        val src = source ?: return RectF(0f, 0f, 595f, 842f)
        sizes[index]?.let { return it }
        val s = src.pageSize(index)
        sizes[index] = s
        return s
    }

    private fun fitScale(): Float {
        val p = pageSize()
        if (width == 0 || height == 0) return 1f
        val s = min(width / p.width(), height / p.height())
        return if (s.isNaN() || s <= 0f) 1f else s * 0.98f
    }

    private fun minScale() = fitScale() * 0.6f

    private fun maxScale() = fitScale() * 20f

    private fun fitPage() {
        scale = fitScale()
        val p = pageSize()
        tx = (width - p.width() * scale) / 2f
        ty = (height - p.height() * scale) / 2f
    }

    private fun clamp() {
        val p = pageSize()
        val w = p.width() * scale
        val h = p.height() * scale
        // 至少留 25% 在屏幕内，别把图纸拖丢
        tx = tx.coerceIn(-w * 0.75f, width - w * 0.25f)
        ty = ty.coerceIn(-h * 0.75f, height - h * 0.25f)
    }

    private fun pageToScreen(): Matrix {
        val p = pageSize()
        return Matrix().apply {
            setScale(scale, scale)
            postTranslate(tx - p.left * scale, ty - p.top * scale)
        }
    }

    private fun visiblePageRect(): RectF {
        val p = pageSize()
        val left = ((0f - tx) / scale + p.left).coerceIn(p.left, p.right)
        val top = ((0f - ty) / scale + p.top).coerceIn(p.top, p.bottom)
        val right = ((width - tx) / scale + p.left).coerceIn(p.left, p.right)
        val bottom = ((height - ty) / scale + p.top).coerceIn(p.top, p.bottom)
        return RectF(left, top, max(left + 1f, right), max(top + 1f, bottom))
    }

    // ---------------------------------------------------------------- 渲染

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (source != null && (oldw == 0 || oldh == 0)) {
            fitPage()
            requestOverview()
        }
    }

    private fun requestOverview() {
        val src = source ?: return
        val index = pageIndex
        val p = pageSize(index)
        val cap = 1600f
        val s = min(cap / p.width(), cap / p.height()).coerceAtMost(2f)
        if (s <= 0f) return
        val w = (p.width() * s).toInt().coerceAtLeast(1)
        val h = (p.height() * s).toInt().coerceAtLeast(1)
        val token = generation.incrementAndGet()
        executor.execute {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                src.render(index, bmp, p)
            } catch (e: Exception) {
                bmp.recycle()
                post { listener?.onRenderError(e.message ?: "渲染失败") }
                return@execute
            }
            post {
                if (token != generation.get()) { bmp.recycle(); return@post }
                overview?.recycle()
                overview = bmp
                overviewPage = index
                invalidate()
                requestSharp()
            }
        }
    }

    /** 静止 250ms 后按当前视口渲染高清块 */
    private fun scheduleSharp() {
        val token = idleToken.incrementAndGet()
        postDelayed({
            if (token == idleToken.get()) requestSharp()
        }, 250)
    }

    private fun requestSharp() {
        val src = source ?: return
        if (width == 0 || height == 0) return
        val index = pageIndex
        val srcRect = visiblePageRect()
        val w = width.coerceAtMost(2048)
        val h = (w * srcRect.height() / srcRect.width()).toInt().coerceIn(1, 2048)
        if (w <= 0 || h <= 0) return
        val token = generation.incrementAndGet()
        executor.execute {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                src.render(index, bmp, srcRect)
            } catch (e: Exception) {
                bmp.recycle()
                return@execute
            }
            post {
                if (token != generation.get() || index != pageIndex) { bmp.recycle(); return@post }
                sharp?.recycle()
                sharp = bmp
                sharpSrc = RectF(srcRect)
                sharpPage = index
                invalidate()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        val p = pageSize()

        overview?.let { bmp ->
            if (overviewPage == pageIndex) {
                val m = Matrix(pageToScreen())
                val scaleX = (p.width() * scale) / bmp.width
                val scaleY = (p.height() * scale) / bmp.height
                m.preScale(scaleX, scaleY)
                canvas.drawBitmap(bmp, m, paint)
            }
        }

        sharp?.let { bmp ->
            val sr = sharpSrc
            if (sr != null && sharpPage == pageIndex && scale > fitScale() * 1.2f) {
                val dst = RectF(
                    tx + (sr.left - p.left) * scale,
                    ty + (sr.top - p.top) * scale,
                    tx + (sr.right - p.left) * scale,
                    ty + (sr.bottom - p.top) * scale
                )
                canvas.drawBitmap(bmp, null, dst, paint)
            }
        }
    }

    // ---------------------------------------------------------------- 触摸

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x; lastY = event.y; dragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    tx += dx; ty += dy
                    lastX = event.x; lastY = event.y
                    clamp()
                    invalidate()
                    scheduleSharp()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }
}
