package com.sheetpad.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.LruCache
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * PDF 画布：**连续纵向滚动**，不再一页一页翻。
 *
 * 文档坐标系里把所有页按顺序竖排（页间留缝），视图只有一个共享的 scale + 平移，
 * 所以缩放是整份文档一起缩，滑动是自然连续地滑。
 *
 * 三条交互约定（用户定稿）：
 * 1. **手势过程中不夹边界**：双指缩放时只按焦点换算 scale，不重新夹取，避免"缩一下被拉回"。
 *    只在手指抬起那一刻 clamp 一次。
 * 2. **缩放锚点是双指中点**（不是页面中心）。
 * 3. 手势中先画已有位图（低清），手指停下 200ms 再按当前倍率补高清，位图按
 *    「页号 + 宽度档」缓存，滑回来不重渲。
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
    private val pageSizes = HashMap<Int, RectF>()
    private val pageRects = ArrayList<RectF>()

    private var docWidth = 0f
    private var docHeight = 0f
    private var scale = 1f
    private var tx = 0f
    private var ty = 0f

    private var scaling = false
    private var lastPage = -1

    private var executor = Executors.newSingleThreadExecutor()
    private val jobs = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val idleToken = AtomicInteger(0)
    private val generation = AtomicInteger(0)

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint().apply { color = Color.parseColor("#11161A") }
    private val paperPaint = Paint().apply { color = Color.WHITE }
    private val edgePaint = Paint().apply {
        color = Color.parseColor("#1FFFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    /** 位图缓存：键 = "页号@宽度档"。尺寸是像素字节数，超了按 LRU 丢最旧的 */
    private val cache = object : LruCache<String, Bitmap>(cacheSizeBytes()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private val scroller = OverScroller(context)

    // ------------------------------------------------------------ 手势

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: ScaleGestureDetector): Boolean {
            scaling = true
            scroller.forceFinished(true)
            return true
        }

        override fun onScale(d: ScaleGestureDetector): Boolean {
            val factor = d.scaleFactor
            val next = (scale * factor).coerceIn(minScale(), maxScale())
            val real = next / scale
            if (abs(real - 1f) < 1e-5f) return true
            // 焦点换算：让手指中点下的那一点原地不动
            tx = d.focusX - (d.focusX - tx) * real
            ty = d.focusY - (d.focusY - ty) * real
            scale = next
            invalidate()
            listener?.onScaleChanged(scale)
            return true
        }

        override fun onScaleEnd(d: ScaleGestureDetector) {
            scaling = false
            // 手指抬起才收敛边界，过程中的中间态一律不动它
            clamp()
            invalidate()
            scheduleSharp()
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (scaling) return false
            scroller.forceFinished(true)
            tx -= dx
            ty -= dy
            clamp()
            invalidate()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (scaling) return false
            val b = scrollBounds()
            scroller.fling(
                tx.roundToInt(), ty.roundToInt(),
                -vx.roundToInt(), -vy.roundToInt(),
                b[0].roundToInt(), b[1].roundToInt(),
                b[2].roundToInt(), b[3].roundToInt()
            )
            postInvalidateOnAnimation()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val target = if (scale > fitWidth() * 1.6f) fitWidth() else fitWidth() * 2.5f
            val real = target / scale
            tx = e.x - (e.x - tx) * real
            ty = e.y - (e.y - ty) * real
            scale = target.coerceIn(minScale(), maxScale())
            clamp()
            invalidate()
            scheduleSharp()
            listener?.onScaleChanged(scale)
            return true
        }
    })

    // ------------------------------------------------------------ 对外 API

    fun setSource(src: PdfSource?, startPage: Int = 0) {
        source?.close()
        executor.shutdownNow()
        newExecutor()
        source = src
        pageSizes.clear()
        pageRects.clear()
        cache.evictAll()
        scale = 1f
        tx = 0f
        ty = 0f
        lastPage = -1

        if (src == null) {
            invalidate()
            return
        }

        // 先用第 0 页的尺寸占位，真实尺寸在后台补齐后再重排（100 页的 PDF 一页页问尺寸会卡首屏）
        val placeholder = runCatching { src.pageSize(0) }.getOrElse { RectF(0f, 0f, 595f, 842f) }
        buildLayout(placeholder)
        fitToScreen()
        goToPage(startPage)

        val token = generation.incrementAndGet()
        val count = src.pageCount
        executor.execute {
            val loaded = HashMap<Int, RectF>(count)
            for (i in 0 until count) {
                loaded[i] = runCatching { src.pageSize(i) }.getOrElse { placeholder }
            }
            post {
                if (token != generation.get()) return@post
                pageSizes.clear()
                pageSizes.putAll(loaded)
                val anchor = currentPage()
                buildLayout(null)
                fitToScreen()
                goToPage(anchor)
                invalidate()
            }
        }

        listener?.onPageChanged(startPage, count)
    }

    fun currentPage(): Int {
        if (pageRects.isEmpty()) return 0
        val topDoc = -ty / scale
        var best = 0
        for (i in pageRects.indices) {
            if (pageRects[i].top <= topDoc + 1f) best = i else break
        }
        return best
    }

    fun pageCount(): Int = source?.pageCount ?: 0

    fun goToPage(index: Int) {
        val count = pageRects.size
        if (count == 0) return
        val i = index.coerceIn(0, count - 1)
        ty = -pageRects[i].top * scale + 8f
        tx = (width - docWidth * scale) / 2f
        clamp()
        invalidate()
        notifyPage()
        scheduleSharp()
    }

    fun nextPage() = goToPage(currentPage() + 1)

    fun prevPage() = goToPage(currentPage() - 1)

    fun fitToScreen() {
        val keep = currentPage()
        scale = fitWidth()
        tx = (width - docWidth * scale) / 2f
        ty = -if (pageRects.isNotEmpty()) pageRects[keep].top * scale else 0f
        clamp()
        invalidate()
        scheduleSharp()
        listener?.onScaleChanged(scale)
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
        cache.evictAll()
    }

    // ------------------------------------------------------------ 几何

    private fun buildLayout(fallback: RectF?) {
        pageRects.clear()
        val count = source?.pageCount ?: 0
        if (count == 0) {
            docWidth = 0f
            docHeight = 0f
            return
        }
        val gap = 16f
        var maxW = 0f
        for (i in 0 until count) {
            val s = pageSizes[i] ?: fallback ?: RectF(0f, 0f, 595f, 842f)
            if (!pageSizes.containsKey(i)) pageSizes[i] = s
            maxW = max(maxW, s.width())
        }
        docWidth = maxW
        var y = 0f
        for (i in 0 until count) {
            val s = pageSizes[i] ?: fallback ?: RectF(0f, 0f, 595f, 842f)
            val left = (maxW - s.width()) / 2f
            pageRects.add(RectF(left, y, left + s.width(), y + s.height()))
            y += s.height() + gap
        }
        docHeight = if (pageRects.isEmpty()) 0f else pageRects.last().bottom
    }

    /** 整页宽度铺满屏幕 */
    private fun fitWidth(): Float {
        if (width == 0 || docWidth <= 0f) return 1f
        val s = width * 0.98f / docWidth
        return if (s.isNaN() || s <= 0f) 1f else s
    }

    private fun minScale() = (fitWidth() * 0.6f).coerceAtLeast(0.01f)

    private fun maxScale() = (fitWidth() * 8f).coerceAtLeast(fitWidth() * 2f)

    private fun scrollBounds(): FloatArray {
        val contentW = docWidth * scale
        val contentH = docHeight * scale
        val minX = if (contentW > width) width - contentW else (width - contentW) / 2f
        val maxX = if (contentW > width) 0f else (width - contentW) / 2f
        val minY = if (contentH > height) height - contentH else (height - contentH) / 2f
        val maxY = if (contentH > height) 0f else (height - contentH) / 2f
        return floatArrayOf(minX, maxX, minY, maxY)
    }

    private fun clamp() {
        val b = scrollBounds()
        tx = tx.coerceIn(b[0], b[1])
        ty = ty.coerceIn(b[2], b[3])
        notifyPage()
    }

    private fun notifyPage() {
        val p = currentPage()
        val count = pageCount()
        if (p != lastPage && count > 0) {
            lastPage = p
            listener?.onPageChanged(p, count)
        }
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            tx = scroller.currX.toFloat()
            ty = scroller.currY.toFloat()
            invalidate()
            postInvalidateOnAnimation()
        }
    }

    // ------------------------------------------------------------ 渲染

    private fun newExecutor() {
        // setSource 会先 shutdown 旧的；这里换一条新线程，否则二次打开一张 PDF 永远不出图
        jobs.clear()
        executor = Executors.newSingleThreadExecutor()
    }

    private fun cacheSizeBytes(): Int {
        val max = Runtime.getRuntime().maxMemory()
        return min(56L * 1024 * 1024, max / 6).toInt().coerceAtLeast(8 * 1024 * 1024)
    }

    /** 宽度档：只按这几档出图，缩放时不会一路狂渲 */
    private fun bucketFor(wantPx: Int): Int = when {
        wantPx <= 360 -> 360
        wantPx <= 540 -> 540
        wantPx <= 800 -> 800
        wantPx <= 1200 -> 1200
        else -> 1600
    }

    private fun visiblePages(): List<Int> {
        if (pageRects.isEmpty()) return emptyList()
        val topDoc = -ty / scale
        val bottomDoc = (height - ty) / scale
        val out = ArrayList<Int>(3)
        for (i in pageRects.indices) {
            val r = pageRects[i]
            if (r.bottom < topDoc) continue
            if (r.top > bottomDoc) break
            out.add(i)
        }
        return out
    }

    private fun request(page: Int, bucket: Int) {
        val src = source ?: return
        val key = "$page@$bucket"
        if (cache.get(key) != null) return
        if (!jobs.add(key)) return
        val rect = pageRects.getOrNull(page) ?: run { jobs.remove(key); return }
        val w = bucket
        val h = (bucket * rect.height() / rect.width()).roundToInt().coerceAtLeast(1)
        executor.execute {
            val bmp = try {
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                b.eraseColor(Color.WHITE)
                src.render(page, b, rect)
                b
            } catch (e: Throwable) {
                jobs.remove(key)
                post { listener?.onRenderError(e.message ?: "渲染失败") }
                return@execute
            }
            jobs.remove(key)
            post {
                cache.put(key, bmp)
                invalidate()
            }
        }
    }

    private fun requestVisible() {
        for (p in visiblePages()) request(p, 360)
    }

    /** 手指停下 200ms 后，给可见页补当前倍率的高清位图 */
    private fun scheduleSharp() {
        val token = idleToken.incrementAndGet()
        postDelayed({
            if (token != idleToken.get()) return@postDelayed
            val want = (docWidth * scale).roundToInt().coerceAtMost(1600)
            for (p in visiblePages()) request(p, bucketFor(want))
        }, 200)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (source != null && (oldw == 0 || oldh == 0)) {
            fitToScreen()
            requestVisible()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val want = (docWidth * scale).roundToInt().coerceAtMost(1600)
        val ideal = bucketFor(want)

        for (i in visiblePages()) {
            val r = pageRects[i]
            val dst = RectF(
                tx + r.left * scale,
                ty + r.top * scale,
                tx + r.right * scale,
                ty + r.bottom * scale
            )
            // 先铺白纸，保证位图没到位时也不会是黑洞
            canvas.drawRect(dst, paperPaint)

            var drawn: Bitmap? = null
            // 从最接近当前倍率的档往下找，找到哪档画哪档
            for (b in intArrayOf(ideal, 1200, 800, 540, 360)) {
                val key = "$i@$b"
                val bmp = cache.get(key)
                if (bmp != null && !bmp.isRecycled) {
                    drawn = bmp
                    break
                }
            }
            if (drawn != null) {
                canvas.drawBitmap(drawn, null, dst, paint)
            } else {
                request(i, 360)
            }
            canvas.drawRect(dst, edgePaint)
        }

        // 滚动时随时把预览位图排进队列，别等停下来才出图
        if (!scaling) requestVisible()
    }

    // ------------------------------------------------------------ 触摸

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> scroller.forceFinished(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!scaling) {
                    clamp()
                    invalidate()
                    scheduleSharp()
                }
            }
        }
        return true
    }
}
