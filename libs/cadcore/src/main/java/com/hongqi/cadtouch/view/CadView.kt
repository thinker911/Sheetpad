package com.hongqi.cadtouch.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.LruCache
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.hongqi.cadtouch.model.Affine
import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadBlock
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CadLayer
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.EntityList
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.model.ViewportEntity
import com.hongqi.cadtouch.render.AciColors
import com.hongqi.cadtouch.render.CadRenderer
import com.hongqi.cadtouch.render.CadFontResolver
import com.hongqi.cadtouch.render.SpatialIndex
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * CAD 画布：手势缩放/平移、对象捕捉、绘图工具、选择删除、测量、PDF 底图。
 *
 * 坐标系说明：
 * 世界坐标 Y 轴向上（与 CAD 一致），屏幕 Y 轴向下，绘制时用 canvas.scale(s, -s) 翻转；
 * 文字在屏幕空间单独绘制，避免翻转导致文字镜像。
 */
class CadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    enum class Mode {
        PAN, LINE, POLYLINE, RECT, CIRCLE, ARC, TEXT, SELECT, ERASE, MEASURE,
        MOVE, COPY, ROTATE, OFFSET
    }

    // ------------------------------------------------------------ 对外回调

    var onStatus: ((String) -> Unit)? = null
    var onSelectionChanged: ((CadEntity?) -> Unit)? = null
    var onTextRequest: ((Point2) -> Unit)? = null
    var onDocumentChanged: (() -> Unit)? = null

    /** 旋转：选完图元和基点后，交给 Activity 弹角度输入 */
    var onAngleRequest: ((CadEntity, Point2) -> Unit)? = null

    /** 偏移：选完图元和"偏哪一侧"后，交给 Activity 弹距离输入 */
    var onOffsetRequest: ((CadEntity, Point2) -> Unit)? = null

    // ------------------------------------------------------------ 文档与视图状态

    var doc: CadDocument? = null
        private set

    /**
     * 绘制侧诊断计数（只读旁路）：对照"解析出多少"与"实际提交画布多少"，
     * 定位墙线卡在索引回调 / 布局过滤 / 图层过滤 / 路径生成 / 实际绘制哪一步。
     * 每帧重绘前在 renderScene 重置，诊断面板读取最近一帧的值。
     */
    val drawDiag = DrawDiagStats()

    var mode: Mode = Mode.PAN
        private set

    /** 当前绘图层 */
    var currentLayer: String = "0"

    private val renderer = CadRenderer()
    private var scale = 1.0              // 像素 / 图纸单位
    private var offsetX = 0f             // origin 在屏幕上的 X
    private var offsetY = 0f             // origin 在屏幕上的 Y
    private var viewReady = false

    private val undoStack = ArrayDeque<CadDocument>()
    private val redoStack = ArrayDeque<CadDocument>()
    var dirty = false
        private set

    // 绘制草稿
    private val draft = ArrayList<Point2>()
    private var cursorWorld: Point2? = null
    private var snapWorld: Point2? = null
    private var selected: CadEntity? = null
    private val measurePoints = ArrayList<Point2>()

    // 编辑命令（移动 / 复制 / 旋转 / 偏移）的中间状态
    private var opEntity: CadEntity? = null
    private var opBase: Point2? = null
    private var opSide: Point2? = null

    // ------------------------------------------------------------ 画笔

    private val bgPaint = Paint().apply { color = Color.parseColor("#1B1E23") }
    /**
     * 背景网格线开关。
     *
     * 默认关（v1.0.12 用户口径：CAD 画布不要背景线）。留着绘制代码是因为
     * 有些施工图对位要靠网格，将来若要提供一个开关只改这个值即可。
     */
    var showGrid: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val gridMinorPaint = Paint().apply {
        color = Color.parseColor("#262A31"); strokeWidth = 1f; style = Paint.Style.STROKE
    }
    private val gridMajorPaint = Paint().apply {
        color = Color.parseColor("#323843"); strokeWidth = 1f; style = Paint.Style.STROKE
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    /**
     * v1.0.33：内置思源黑体（Noto Sans CJK SC 子集，SIL OFL）。
     *
     * 系统字体里缺的中文生僻字、◆□●○⊕ 这类符号原来被画成"豆腐块"（用户反馈"文字有方块"），
     * 而且各家 ROM 的默认中文字宽字形各不相同，同一张图在小米/华为上排版能差一截。
     * 内置一份后：字形稳定、符号齐全。字体缺失时安静回落到系统字体。
     */
    private val fontResolver = CadFontResolver(context)

    // STYLE 名称与 Typeface 在同一份只读文档中稳定；避免每帧、每个文字实体
    // 都重复 uppercase、查 STYLE 表并进入字体解析器。文档切换时清空，限制最多 128 种。
    private var textTypefaceDocument: CadDocument? = null
    private val textTypefaceCache = object : LinkedHashMap<String, android.graphics.Typeface>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, android.graphics.Typeface>
        ): Boolean = size > 128
    }

    private fun textTypeface(d: CadDocument, styleName: String): android.graphics.Typeface {
        if (textTypefaceDocument !== d) {
            textTypefaceCache.clear()
            textTypefaceDocument = d
        }
        val key = styleName.uppercase(Locale.ROOT)
        return textTypefaceCache[key] ?: fontResolver.resolve(d.textStyles[key]).also {
            textTypefaceCache[key] = it
        }
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        typeface = fontResolver.resolve(null)
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#FFC107")
    }
    private val previewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#29B6F6")
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#00E5FF")
        strokeWidth = 2f
    }
    private val measureTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        textSize = 34f
    }
    private val indexStatusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B0BEC5")
        textSize = 16f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }

    private val touchSlop = 12f
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var multiTouch = false

    /** 双指中点（用于双指整体平移） */
    private var midX = 0f
    private var midY = 0f
    private var midValid = false

    private fun centroidX(e: MotionEvent): Float {
        var sum = 0f
        for (i in 0 until e.pointerCount) sum += e.getX(i)
        return sum / e.pointerCount
    }

    private fun centroidY(e: MotionEvent): Float {
        var sum = 0f
        for (i in 0 until e.pointerCount) sum += e.getY(i)
        return sum / e.pointerCount
    }

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val f = detector.scaleFactor.toDouble()
                // v1.2.07：缩放倍速可配（0.1～5，默认 0.7）。1 为原速，按指数映射，
                // 与 Web/ACEX 的 zoomSpeed 语义一致，小幅度手势不会被放大成跳变。
                val eff = if (zoomSpeed == 1f) f else Math.pow(f, zoomSpeed.toDouble())
                zoomAt(detector.focusX, detector.focusY, eff)
                return true
            }
        })

    /** CAD 缩放倍速，1 为原速。由设置页「CAD 缩放设置」注入。 */
    var zoomSpeed: Float = 1f

    init {
        isFocusable = true
        isClickable = true
    }

    // ------------------------------------------------------------ 空间索引

    /** 大图性能的关键：视口查询走网格索引，不再全量遍历 */
    /** 当前布局名（null / 模型空间 -> 排除图纸空间实体） */
    var activeLayoutName: String? = null
        private set

    private var maskLookup: java.util.IdentityHashMap<CadEntity, Boolean>? = null
    private var maskRef: BooleanArray? = null
    private var maskSize = -1

    /** 当前布局下这个图元该不该画；没有布局信息时一律放行 */
    private fun allowed(d: CadDocument, e: CadEntity): Boolean {
        val mask = d.layoutMask ?: return true
        var lookup = maskLookup
        if (lookup == null || maskRef !== mask || maskSize != d.entities.size) {
            lookup = java.util.IdentityHashMap(d.entities.size)
            for ((i, item) in d.entities.withIndex()) {
                if (mask.getOrNull(i) == true) lookup[item] = true
            }
            maskLookup = lookup
            maskRef = mask
            maskSize = d.entities.size
        }
        return lookup.containsKey(e)
    }

    private var spatial: SpatialIndex? = null
    private var spatialFor: CadDocument? = null
    private var spatialRevision = Long.MIN_VALUE
    private var pendingSpatialFor: CadDocument? = null
    private var pendingSpatialRevision = Long.MIN_VALUE
    private var spatialEpoch = 0L
    // 首次打开时等后台索引完成，再用索引内的 bounds 计算初始视口，避免 UI 线程重复扫描。 
    private var fitWhenSpatialReady = false

    // 二进制缓存反序列化会得到普通 ArrayList；没有 EntityList.revision 时也必须能建索引。
    // epoch 在换文档/显式失效时递增，覆盖普通列表及布局切换。
    private fun currentSpatialRevision(d: CadDocument): Long =
        (((d.entities as? EntityList)?.revision?.toLong() ?: 0L) shl 32) xor
            (spatialEpoch and 0xFFFF_FFFFL)

    private fun indexOf(d: CadDocument): SpatialIndex {
        val rev = currentSpatialRevision(d)
        val cur = spatial
        if (cur != null && spatialFor === d && spatialRevision == rev) return cur
        // SpatialIndex already computes the union while caching per-entity bounds.
        // Passing contentBounds() here would scan every entity twice on this synchronous fallback path.
        val built = SpatialIndex(d.entities, null)
        spatial = built
        spatialFor = d
        spatialRevision = rev
        return built
    }

    /**
     * 绘制用空间索引放到后台构建，避免第一次 onDraw 同步计算所有实体包围盒。
     * 构建期间显示准备提示，不在 UI 线程全量生成路径；索引就绪后绘制完整视口。
     */
    private fun requestSpatialIndex(d: CadDocument) {
        val rev = currentSpatialRevision(d)
        val current = spatial
        if (current != null && spatialFor === d && spatialRevision == rev) return
        if (pendingSpatialFor === d && pendingSpatialRevision == rev) return

        // 在 UI 线程取得稳定快照；后台构建期间编辑不会并发修改这份列表。
        val snapshot = ArrayList(d.entities)
        pendingSpatialFor = d
        pendingSpatialRevision = rev
        Thread({
            val built = runCatching { SpatialIndex(snapshot, null) }.getOrNull()
            post {
                if (pendingSpatialFor === d && pendingSpatialRevision == rev) {
                    pendingSpatialFor = null
                    pendingSpatialRevision = Long.MIN_VALUE
                }
                val latestRev = currentSpatialRevision(d)
                if (built != null && doc === d && latestRev == rev) {
                    spatial = built
                    spatialFor = d
                    spatialRevision = rev
                    if (fitWhenSpatialReady) {
                        fitWhenSpatialReady = false
                        fitToView()
                    }
                    invalidate()
                } else if (doc === d && latestRev == rev && fitWhenSpatialReady) {
                    // 索引构建失败时仍保证可用：退回原有完整 bounds 计算路径。
                    fitWhenSpatialReady = false
                    fitToView()
                } else if (doc === d && latestRev != rev) {
                    requestSpatialIndex(d)
                }
            }
        }, "CadSpatialIndex").apply { isDaemon = true }.start()
    }

    private fun drawingIndexOf(d: CadDocument): SpatialIndex? {
        val rev = currentSpatialRevision(d)
        val current = spatial
        if (current != null && spatialFor === d && spatialRevision == rev) return current
        requestSpatialIndex(d)
        return null
    }

    /**
     * 模型空间子集依赖实体列表及 modelMask。图元增删改后必须与顶层空间索引
     * 一起失效，不能只按 BooleanArray 引用判断（掩码可能原地更新）。
     * generation 使旧后台任务的结果无法覆盖新文档/新实体快照。
     */
    private fun invalidateModelSubset() {
        modelIndexGeneration++
        modelList = null
        modelIndex = null
        modelFor = null
        modelMaskRef = null
        modelIndexBuilding = false
        modelIndexFailed = false
    }

    /** 图元增删改后调用，让索引失效并异步重建。 */
    fun invalidateIndex() {
        spatialEpoch++
        spatial = null
        spatialFor = null
        spatialRevision = Long.MIN_VALUE
        pendingSpatialFor = null
        pendingSpatialRevision = Long.MIN_VALUE
        invalidateModelSubset()
        doc?.let(::requestSpatialIndex)
        renderer.invalidate()
        invalidate()
    }

    // ------------------------------------------------------------ 文档装载

    fun setDocument(newDoc: CadDocument, fit: Boolean = true) {
        newDoc.ensureModelLayout()
        // 默认停在图元最多的那一页：天正图常把主体画在图纸空间，一律看模型空间会像"没打开"
        val primary = newDoc.primaryLayoutName()
        newDoc.applyLayout(primary)
        activeLayoutName = primary
        dropGestureSnapshot()
        maskLookup = null
        maskRef = null
        maskSize = -1
        doc = newDoc
        // 文档切换时释放旧块的路径/索引缓存，并使旧的模型视口后台任务失效。
        blockVisuals.clear()
        invalidateModelSubset()
        spatialEpoch++
        spatial = null
        spatialFor = null
        spatialRevision = Long.MIN_VALUE
        pendingSpatialFor = null
        pendingSpatialRevision = Long.MIN_VALUE
        fitWhenSpatialReady = fit
        renderer.invalidate()
        undoStack.clear()
        redoStack.clear()
        dirty = false
        draft.clear()
        measurePoints.clear()
        setSelected(null)
        if (!fit) {
            renderer.setOrigin(newDoc.contentBounds()?.center ?: Point2(0.0, 0.0))
        }
        requestSpatialIndex(newDoc)
        invalidate()
        notifyStatus()
    }

    fun newBlankDocument() {
        setDocument(CadDocument())
        onDocumentChanged?.invoke()
    }

    // ------------------------------------------------------------ 视图变换

    fun worldToScreenX(x: Double) = (offsetX + (x - renderer.origin.x) * scale).toFloat()
    fun worldToScreenY(y: Double) = (offsetY - (y - renderer.origin.y) * scale).toFloat()
    fun screenToWorldX(x: Float) = renderer.origin.x + (x - offsetX) / scale
    fun screenToWorldY(y: Float) = renderer.origin.y - (y - offsetY) / scale
    fun screenToWorld(x: Float, y: Float) = Point2(screenToWorldX(x), screenToWorldY(y))

    fun currentScale(): Double = scale

    /** 切换布局：模型空间 / 具名布局，切完自动适应屏幕 */
    fun setActiveLayout(name: String?) {
        val d = doc ?: return
        activeLayoutName = name
        d.applyLayout(name)
        dropGestureSnapshot()
        maskLookup = null
        maskRef = null
        maskSize = -1
        invalidateIndex()
        setSelected(null)
        measurePoints.clear()
        renderer.invalidate()
        fitToView()
        invalidate()
    }

    fun fitToView() {
        val d = doc
        val rev = d?.let(::currentSpatialRevision)
        val readyIndex = if (d != null && spatialFor === d && spatialRevision == rev) spatial else null
        if (fitWhenSpatialReady && d != null && readyIndex == null) {
            requestSpatialIndex(d)
            return
        }
        val b = if (d == null) null else if (readyIndex != null) {
            d.fitBoundsFrom(readyIndex.boundsSnapshot())
        } else {
            d.fitBounds()
        }
        if (b == null || width == 0 || height == 0) {
            // 视图还没测量出来，等 onSizeChanged 再自适应
            scale = 1.0
            offsetX = width / 2f
            offsetY = height / 2f
            invalidate()
            return
        }
        val pad = 48f
        val availW = max(1f, width - pad * 2)
        val availH = max(1f, height - pad * 2)
        val wWorld = if (b.width > 0) b.width else 1.0
        val hWorld = if (b.height > 0) b.height else 1.0
        scale = min(availW / wWorld, availH / hWorld).coerceIn(1e-7, 1e7)
        offsetX = (width / 2.0).toFloat()
        offsetY = (height / 2.0).toFloat()
        // 让内容中心落在屏幕中心
        renderer.setOrigin(b.center)
        viewReady = true
        invalidate()
        notifyStatus()
    }

    private fun zoomAt(focusX: Float, focusY: Float, factor: Double) {
        val wx = screenToWorldX(focusX)
        val wy = screenToWorldY(focusY)
        val newScale = (scale * factor).coerceIn(1e-7, 1e7)
        if (abs(newScale - scale) < 1e-12) return
        scale = newScale
        offsetX = (focusX - (wx - renderer.origin.x) * scale).toFloat()
        offsetY = (focusY + (wy - renderer.origin.y) * scale).toFloat()
        invalidate()
        notifyStatus()
    }

    private fun panBy(dx: Float, dy: Float) {
        offsetX += dx
        offsetY += dy
        invalidate()
    }

    // ------------------------------------------------------------ 手势位图过渡

    /**
     * 手势期间的画面快照（v1.0.12）。
     *
     * 抖动的根因是"每帧按新比例重画全部图元"：路径重建、抗锯齿每帧成本不一样，
     * 手指一动画面就跟着跳。这里在手势开始时把当前画面截成一张位图，移动时只做
     * 一次贴图（缩放/平移折进矩阵，成本恒定），抬手再补一张高清，手感立刻稳。
     */
    private var gestureBitmap: Bitmap? = null
    private var snapScale = 1.0
    private var snapOffsetX = 0f
    private var snapOffsetY = 0f
    private val gestureMatrix = android.graphics.Matrix()
    private val gesturePaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
        isDither = true
    }

    private fun beginGesture() {
        if (gestureBitmap != null || width <= 0 || height <= 0) return
        // v1.0.14：直接复用上一帧的离屏位图，按下不再整帧重画。
        // 老做法在 ACTION_DOWN 里 renderScene 一次，图元多的页（十万级）按下就卡一下。
        val fb = frameBitmap
        if (fb != null && !fb.isRecycled && fb.width == width && fb.height == height) {
            gestureBitmap = fb
        } else {
            // 没有离屏帧（超大屏，超过 24MB）就老实现画一张
            val bmp = runCatching { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
                .getOrNull() ?: return
            renderScene(Canvas(bmp))
            gestureBitmap = bmp
        }
        snapScale = scale
        snapOffsetX = offsetX
        snapOffsetY = offsetY
    }

    /** 抬手瞬间的"贴纸"：把旧画面按最终变换拍成一张屏幕位图，再淡出，掩盖清晰度突变 */
    private var fadeBitmap: Bitmap? = null
    private var fadeStart = 0L

    /** 淡出时长：一帧半左右，够遮掉清晰度突变，又不至于糊 */
    private val FADE_MS = 120L

    /** 抬手/取消/换图：丢掉快照，下一帧重画高清 */
    private fun endGesture() {
        val snap = gestureBitmap ?: return
        gestureBitmap = null
        // 两张大位图都放得下才做淡出（屏幕太大就别为了这点顺滑吃内存）
        val bytes = width.toLong() * height.toLong() * 4
        // v1.0.16：淡出只留给纯平移。缩放时两帧的几何位置差不到一像素，
        // 旧画面压在新画面上会互相对不上，用户看到的是"缩小时发抖、位置还变了"；
        // 缩放干脆直接换帧，抖动反而没了。
        val zoomChanged = abs(scale / snapScale - 1.0) > 0.004
        val panned = abs(offsetX - snapOffsetX) > 0.5f || abs(offsetY - snapOffsetY) > 0.5f
        if (!zoomChanged && panned &&
            snap.width == width && snap.height == height && bytes * 2 <= 24L * 1024 * 1024
        ) {
            val fade = runCatching { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
                .getOrNull()
            if (fade != null) {
                val k = (scale / snapScale).toFloat()
                gestureMatrix.reset()
                gestureMatrix.postTranslate(-snapOffsetX, -snapOffsetY)
                gestureMatrix.postScale(k, k)
                gestureMatrix.postTranslate(offsetX, offsetY)
                Canvas(fade).drawBitmap(snap, gestureMatrix, gesturePaint)
                dropFade()
                fadeBitmap = fade
                fadeStart = SystemClock.uptimeMillis()
            }
        }
        invalidate()
    }

    private fun dropFade() {
        fadeBitmap?.let { if (!it.isRecycled) it.recycle() }
        fadeBitmap = null
    }

    /** 淡出尾巴（约 120ms）：新帧已经画好，旧画面压在上面按透明度退场 */
    private fun drawFade(canvas: Canvas): Boolean {
        val fade = fadeBitmap ?: return false
        val elapsed = SystemClock.uptimeMillis() - fadeStart
        if (elapsed >= FADE_MS || fade.isRecycled) {
            dropFade()
            return false
        }
        gesturePaint.alpha = (255 * (1f - elapsed.toFloat() / FADE_MS)).toInt().coerceIn(0, 255)
        canvas.drawBitmap(fade, 0f, 0f, gesturePaint)
        gesturePaint.alpha = 255
        postInvalidateOnAnimation()
        return true
    }

    private fun dropGestureSnapshot() {
        gestureBitmap = null
        dropFade()
    }

    // ------------------------------------------------------------ 绘制

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!viewReady) fitToView()
    }

    /** 离屏帧缓冲：每帧画在这里，再贴到屏幕；手势直接拿它当快照 */
    private var frameBitmap: Bitmap? = null

    private fun frameBuffer(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        // 上限 24MB：屏幕特别大就老实直接画，别为了顺滑把内存撑爆
        if (width.toLong() * height.toLong() * 4 > 24L * 1024 * 1024) return null
        val cur = frameBitmap
        if (cur != null && !cur.isRecycled && cur.width == width && cur.height == height) return cur
        if (cur != null && !cur.isRecycled) cur.recycle()
        frameBitmap = runCatching { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
            .getOrNull()
        return frameBitmap
    }

    override fun onDraw(canvas: Canvas) {
        val snapshot = gestureBitmap
        if (snapshot != null) {
            // 手势中：只贴一张快照，缩放/平移折进矩阵，成本恒定
            val k = (scale / snapScale).toFloat()
            gestureMatrix.reset()
            gestureMatrix.postTranslate(-snapOffsetX, -snapOffsetY)
            gestureMatrix.postScale(k, k)
            gestureMatrix.postTranslate(offsetX, offsetY)
            canvas.drawPaint(bgPaint)
            canvas.drawBitmap(snapshot, gestureMatrix, gesturePaint)
            drawCursor(canvas)
            return
        }
        val fb = frameBuffer()
        if (fb == null) {
            renderScene(canvas)
            return
        }
        renderScene(Canvas(fb))
        canvas.drawBitmap(fb, 0f, 0f, null)
        drawFade(canvas)
    }

    private fun renderScene(canvas: Canvas) {
        drawDiag.reset()
        canvas.drawPaint(bgPaint)
        if (showGrid) drawGrid(canvas)

        val d = doc
        if (d != null) {
            textBuffer.clear()
            canvas.save()
            canvas.translate(offsetX, offsetY)
            canvas.scale(scale.toFloat(), -scale.toFloat())
            val indexed = drawTopLevel(canvas, d)
            if (indexed) {
                drawDraft(canvas)
                drawOpPreview(canvas)
            }
            canvas.restore()
            if (indexed) {
                drawTexts(canvas)
                drawSelectionOverlay(canvas)
            } else {
                canvas.drawText("正在准备图纸索引…", width / 2f, height / 2f, indexStatusPaint)
            }
        }

        drawMeasure(canvas)
        drawCursor(canvas)
    }

    private fun visibleWorldRect(): RectF {
        val left = screenToWorldX(0f)
        val right = screenToWorldX(width.toFloat())
        val top = screenToWorldY(0f)
        val bottom = screenToWorldY(height.toFloat())
        return RectF(left.toFloat(), bottom.toFloat(), right.toFloat(), top.toFloat())
    }

    private fun drawGrid(canvas: Canvas) {
        val step = chooseGridStep()
        if (step <= 0) return
        val view = visibleWorldRect()
        val ox = renderer.origin.x
        val oy = renderer.origin.y

        val startX = Math.floor(view.left / step) * step
        val startY = Math.floor(view.bottom / step) * step
        var x = startX
        var guard = 0
        while (x <= view.right && guard < 400) {
            val sx = worldToScreenX(x)
            val isMajor = abs((x / step).toInt() % 5) == 0
            canvas.drawLine(sx, 0f, sx, height.toFloat(), if (isMajor) gridMajorPaint else gridMinorPaint)
            x += step
            guard++
        }
        var y = startY
        guard = 0
        while (y <= view.top && guard < 400) {
            val sy = worldToScreenY(y)
            val isMajor = abs((y / step).toInt() % 5) == 0
            canvas.drawLine(0f, sy, width.toFloat(), sy, if (isMajor) gridMajorPaint else gridMinorPaint)
            y += step
            guard++
        }
        // 原点十字
        val cx = worldToScreenX(ox)
        val cy = worldToScreenY(oy)
        if (cx in -50f..(width + 50f) && cy in -50f..(height + 50f)) {
            gridMajorPaint.color = Color.parseColor("#4A5568")
            canvas.drawLine(cx - 16f, cy, cx + 16f, cy, gridMajorPaint)
            canvas.drawLine(cx, cy - 16f, cx, cy + 16f, gridMajorPaint)
            gridMajorPaint.color = Color.parseColor("#323843")
        }
    }

    /** 网格间距：屏幕上保持在 40~160px 之间，取 1/2/5 × 10^n */
    private fun chooseGridStep(): Double {
        var step = 1.0
        var guard = 0
        while (step * scale < 40.0 && guard < 60) {
            step *= 10.0
            guard++
        }
        while (step * scale > 160.0 && guard < 120) {
            step /= 10.0
            guard++
        }
        // 细分到 1/2/5
        val candidates = listOf(1.0, 2.0, 5.0)
        var best = step
        var bestDiff = Double.MAX_VALUE
        for (c in candidates) {
            for (p in -6..6) {
                val v = c * Math.pow(10.0, p.toDouble())
                val px = v * scale
                if (px in 40.0..160.0) {
                    val diff = abs(px - 80.0)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        best = v
                    }
                }
            }
        }
        return best
    }

    // ------------------------------------------------------------ 分组绘制（v1.0.13 块实例）

    /** 块参照最多递归 8 层：真实施工图常见 3~5 层嵌套，再深基本是坏文件的循环引用 */
    private val maxInsertDepth = 8

    /**
     * 一份块定义的绘制资源：自己的路径缓存（原点取块心，避免大坐标在 float 上丢精度）、
     * 自己的空间索引（大块局部放大时靠它把没进视野的图元剔掉，索引按需构建）。
     */
    private class BlockVisual(val block: CadBlock, val renderer: CadRenderer, val origin: Point2) {
        @Volatile var idx: SpatialIndex? = null
        @Volatile var building: Boolean = false
        @Volatile var failed: Boolean = false
    }

    /**
     * 块索引不能在 onDraw 中同步构建：大型符号块会把首次绘制卡在 UI 线程。
     * 构建使用 UI 线程复制的实体快照；未就绪时仍完整遍历块实体，索引完成后请求重绘。
     */
    private fun requestBlockIndex(d: CadDocument, visual: BlockVisual, key: String) {
        if (visual.idx != null || visual.building || visual.failed) return
        synchronized(visual) {
            if (visual.idx != null || visual.building || visual.failed) return
            visual.building = true
        }
        val snapshot = ArrayList(visual.block.entities)
        Thread({
            val built = runCatching { SpatialIndex(snapshot, visual.block.bounds) }.getOrNull()
            post {
                visual.building = false
                val current = d.blocks[key]
                if (doc === d && current === visual.block && blockVisuals[key] === visual) {
                    if (built != null) {
                        visual.idx = built
                        invalidate()
                    } else {
                        // 失败后保持完整线性绘制，避免每次 onDraw 都重复启动失败任务。
                        visual.failed = true
                    }
                }
            }
        }, "CadBlockIndex").apply { isDaemon = true }.start()
    }

    /** 只留最近用到的 8 块：块定义的索引与路径都很贵，全缓存会吃光内存 */
    private val blockVisuals = object : LinkedHashMap<String, BlockVisual>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BlockVisual>): Boolean =
            size > 8
    }

    private fun visualOf(d: CadDocument, name: String): BlockVisual? {
        val key = name.uppercase()
        blockVisuals[key]?.let { if (it.block === d.blocks[key]) return it }
        val block = d.block(key) ?: return null
        val origin = block.bounds?.center ?: Point2(0.0, 0.0)
        val visual = BlockVisual(block, CadRenderer().also { it.setOrigin(origin) }, origin)
        blockVisuals[key] = visual
        return visual
    }

    /** 待绘制的文字：世界坐标 + 屏幕字号 + 旋转角（块内的文字也要跟着变换走） */
    private class TextDraw(
        val text: TextEntity,
        val wx: Double,
        val wy: Double,
        val rotDeg: Float,
        val sizePx: Float,
        val color: Int,
        val clip: Bounds?,
        val widthFactor: Float,
        /** MTEXT 折行宽度（屏幕像素），0 = 不折行 */
        val boxWidthPx: Float,
        /** MTEXT 行距系数（组码 43，1.0 = 单倍；读进来时已做合理性过滤） */
        val lineSpacing: Float,
        val typeface: android.graphics.Typeface
    )

    private val textBuffer = ArrayList<TextDraw>(256)

    /**
     * MTEXT layout is independent of canvas position/rotation, but depends on the
     * actual raster size, font and reference width. Keep a bounded LRU so pan/zoom
     * redraws do not repeat String.lines(), font measurement and greedy wrapping.
     */
    private data class TextLayoutKey(
        val text: String,
        val limitBits: Int,
        val textSizeBits: Int,
        val typeface: android.graphics.Typeface
    )

    private val textLayoutCache = object : LruCache<TextLayoutKey, List<String>>(512 * 1024) {
        override fun sizeOf(key: TextLayoutKey, value: List<String>): Int =
            max(1, key.text.length + value.sumOf { it.length })
    }

    /** 模型空间子集：布局页把模型按视口比例投影进图纸时用 */
    private var modelList: List<CadEntity>? = null
    private var modelIndex: SpatialIndex? = null
    private var modelFor: CadDocument? = null
    private var modelMaskRef: BooleanArray? = null
    @Volatile private var modelIndexBuilding = false
    @Volatile private var modelIndexFailed = false
    private var modelIndexGeneration = 0

    /**
     * 布局视口使用的模型空间子集与索引在后台准备，避免切换布局时于 onDraw
     * 同步扫描整份模型。准备期间暂不绘制该视口模型；成功后触发重绘。
     */
    private fun modelSubset(d: CadDocument): Pair<List<CadEntity>, SpatialIndex?>? {
        val mask = d.modelMask ?: return null
        val cached = modelList
        if (cached != null && modelFor === d && modelMaskRef === mask) {
            // 索引失败时仍返回完整模型子集；drawGroup 会线性绘制全部实体，
            // 只牺牲该视口的裁剪性能，不以空白视口或丢图元作为失败回退。
            return cached to modelIndex
        }
        if (modelFor !== d || modelMaskRef !== mask) {
            modelFor = d
            modelMaskRef = mask
            modelList = null
            modelIndex = null
            modelIndexFailed = false
            modelIndexBuilding = false
            modelIndexGeneration++
        }
        if (modelIndexBuilding || modelIndexFailed) return null
        synchronized(this) {
            if (modelIndexBuilding || modelIndexFailed) return null
            modelIndexBuilding = true
        }
        val generation = modelIndexGeneration
        Thread({
            // 先独立生成完整模型子集，再尝试建立空间索引。索引构建失败不应丢掉
            // 已经筛出的完整实体列表；UI 线程可用 drawGroup 的线性路径完整绘制。
            val list = runCatching {
                ArrayList<CadEntity>().also { subset ->
                    for (i in d.entities.indices) {
                        if (mask.getOrElse(i) { false }) subset.add(d.entities[i])
                    }
                }
            }.getOrNull()
            val builtIndex = list?.let { entities ->
                runCatching { SpatialIndex(entities, null) }.getOrNull()
            }
            post {
                if (modelIndexGeneration == generation) modelIndexBuilding = false
                if (modelIndexGeneration == generation && doc === d && d.modelMask === mask && modelFor === d && modelMaskRef === mask) {
                    if (list != null) {
                        modelList = list
                        modelIndex = builtIndex
                        modelIndexFailed = builtIndex == null
                        invalidate()
                    } else {
                        // 子集本身无法生成（例如内存不足）时避免每帧重复启动任务。
                        modelIndexFailed = true
                    }
                }
            }
        }, "CadModelViewportIndex").apply { isDaemon = true }.start()
        return null
    }

    private val groupMatrix = android.graphics.Matrix()

    /**
     * 视图外框的对角线长度（图纸单位）。
     *
     * v1.0.16：用来剔"体量离谱"的图元。真实施工图里常混着复制出来的垃圾块参照，
     * 单个块的外框就横跨上千万单位，它们的边线会横穿整个屏幕——用户看到的"扇形长线"。
     * 这类东西既不该参与适应屏幕，也不该画出来。
     */
    private fun worldViewBounds(): Bounds {
        val vr = visibleWorldRect()
        return SpatialIndex.viewport(vr.left, vr.top, vr.right, vr.bottom)
    }

    /**
     * 把一组图元画到画布上。
     *
     * @param toWorld 这组图元所在空间到世界坐标的变换（顶层是单位阵，块内是块参照的矩阵）
     * @param spatialOrigin 这组图元路径缓存用的原点（路径坐标 = 图元坐标 - spatialOrigin）
     * @param applyLayoutMask 只有顶层要按当前布局过滤，块内图元一律跟随块参照
     */
    private fun drawGroup(
        canvas: Canvas,
        d: CadDocument,
        entities: List<CadEntity>,
        index: SpatialIndex?,
        pathRenderer: CadRenderer,
        spatialOrigin: Point2,
        toWorld: Affine,
        worldView: Bounds,
        applyLayoutMask: Boolean,
        depth: Int,
        clipWorld: Bounds?
    ) {
        val inv = toWorld.inverse()
        val localView = if (inv != null) inv.mapBounds(worldView) else worldView
        val unit = ((scale * toWorld.scaleX).takeIf { it > 0.0 && it.isFinite() } ?: scale).toFloat()
        val o = toWorld.apply(spatialOrigin)

        groupMatrix.setValues(
            floatArrayOf(
                toWorld.a.toFloat(), toWorld.c.toFloat(), (o.x - renderer.origin.x).toFloat(),
                toWorld.b.toFloat(), toWorld.d.toFloat(), (o.y - renderer.origin.y).toFloat(),
                0f, 0f, 1f
            )
        )

        canvas.save()
        canvas.concat(groupMatrix)
        if (clipWorld != null && inv != null) {
            val lb = inv.mapBounds(clipWorld)
            canvas.clipRect(
                (lb.minX - spatialOrigin.x).toFloat(), (lb.minY - spatialOrigin.y).toFloat(),
                (lb.maxX - spatialOrigin.x).toFloat(), (lb.maxY - spatialOrigin.y).toFloat()
            )
        }

        fun emit(e: CadEntity, b: Bounds?) {
            drawDiag.indexEmitted++
            if (applyLayoutMask && !allowed(d, e)) {
                drawDiag.layoutFiltered++
                return
            }
            val layer = d.layerOf(e.layer)
            if (!layer.visible) {
                drawDiag.layerFiltered++
                return
            }
            // 体量离谱的垃圾几何不画（v1.0.16）：它们的边线会横穿整个屏幕
// 合法的超长线、细线也可能是图纸内容；由视口索引和 Canvas 裁剪控制绘制范围，不能按尺寸静默丢弃。
            when (e) {
                is TextEntity -> {
                    val worldScale = toWorld.scaleY
                    val sizePx = (e.height * worldScale * scale).toFloat()
                    // 门槛从 4px 降到 2.2px：A1 表格里的 2.5mm 字，整页适应屏幕时只有 3px 出头，
                    // 老门槛把它们全丢了（用户反馈"表格里文字不显示"就是这个）。
                    // 数量上按字号取舍：先保证大字的可读性，超过上限就只收 ≥6px 的
                    // v1.0.16：门槛 2.2px → 1.2px（整页适应时 2.5mm 的字只有 3px 出头，
                    // 再被 2.2px 卡一刀就只剩零星几个了）；上限仍是 12000，超了按像素格去重
                    // v1.0.33：上限从 4000px 提到 200000px。
                    // 原来放大到一定程度 sizePx 越过 4000，整页文字会集体消失（用户反馈"再放大就没了"）。
                    // 真的要防的是 NaN / 无穷，不是"字大"。
                    if (sizePx > 0f && sizePx.isFinite() && sizePx <= 200000f) {
                        val wp = toWorld.apply(e.position)
                        // 不按屏幕像素格去重：同位置的重复标注也可能是源图纸中的独立实体。
                        textBuffer.add(
                            TextDraw(
                                e, wp.x, wp.y,
                                (Math.toDegrees(toWorld.rotationRad) + e.rotation).toFloat(),
                                sizePx, entityColor(e, layer), clipWorld,
                                // 块被非等比缩放时，字宽也要跟着横向拉伸
                                (e.widthFactor * run {
                                    val sy = if (abs(toWorld.scaleY) > 1e-9) abs(toWorld.scaleY) else 1.0
                                    abs(toWorld.scaleX) / sy
                                }).toFloat().coerceIn(0.05f, 10f),
                                // MTEXT 参考矩形宽度换算成屏幕像素：有宽度就按它折行
                                (e.boxWidth * abs(toWorld.scaleX) * scale).toFloat(),
                                e.lineSpacing.toFloat().coerceIn(0.7f, 2.2f),
                                textTypeface(d, e.styleName)
                            )
                        )
                    }
                }

                is InsertEntity -> drawInsert(canvas, d, e, toWorld, depth, worldView)

                is ViewportEntity -> if (depth == 0) drawViewport(canvas, d, e, depth)

                is PointEntity -> {
                    fillPaint.color = entityColor(e, layer)
                    canvas.drawCircle(
                        (e.position.x - spatialOrigin.x).toFloat(),
                        (e.position.y - spatialOrigin.y).toFloat(),
                        2.6f / unit,
                        fillPaint
                    )
                }

                else -> {
                    val typeKey = when (e) {
                        is LineEntity -> "Line"
                        is PolylineEntity -> "Polyline"
                        is ArcEntity -> "Arc"
                        is CircleEntity -> "Circle"
                        else -> e::class.simpleName ?: "其他"
                    }
                    val typeStat = drawDiag.byType.getOrPut(typeKey) { DrawDiagStats.TypeStat() }
                    val path = pathRenderer.pathFor(e)
                    if (path == null) {
                        drawDiag.pathNull++
                        typeStat.pathNull++
                    } else {
                        strokePaint.color = entityColor(e, layer)
                        strokePaint.strokeWidth = max(1.1f / unit, layer.lineWeight * 1.6f / unit)
                        canvas.drawPath(path, strokePaint)
                        drawDiag.drew++
                        typeStat.drew++
                    }
                }
            }
        }

        if (index != null) {
            index.forEachIn(localView) { e, b -> emit(e, b) }
        } else {
            for (e in entities) emit(e, null)
        }

        canvas.restore()
    }

    /** 顶层：模型空间 / 纸面布局的图元 */
    private fun drawTopLevel(canvas: Canvas, d: CadDocument): Boolean {
        // 索引未完成时不在 UI 线程全量遍历并生成所有路径；索引完成后一次绘制完整视口。
        val index = drawingIndexOf(d) ?: return false
        drawGroup(
            canvas, d, d.entities, index, renderer, renderer.origin,
            Affine.IDENTITY, worldViewBounds(), applyLayoutMask = true, depth = 0, clipWorld = null
        )
        return true
    }

    /** 块参照：按矩阵进入块内空间，整块都在视野里就顺序画，否则走块内索引剔除 */
    private fun drawInsert(
        canvas: Canvas,
        d: CadDocument,
        ins: InsertEntity,
        toWorldParent: Affine,
        depth: Int,
        worldView: Bounds
    ) {
        if (depth >= maxInsertDepth) return
        val visual = visualOf(d, ins.blockName) ?: return
        val blockBounds = visual.block.bounds ?: return
        val toWorld = toWorldParent.compose(ins.matrix)
        val worldBox = toWorld.mapBounds(blockBounds)
        // v1.0.16 曾在这里整块跳掉"外框跨度超过全图 8 倍"的块参照。
        // v1.0.17：真实施工图里有些正常块（天花灯具、图例）内部混了几条远处脏线，
        // 整块跳掉等于把有效符号一起删了——用户看到的"图纸显示不完整"。改成只跳过
        // 块参照不按整体跨度过滤，块内实体由空间索引与屏幕裁剪控制，避免误删合法内容。
        val fully = worldBox.minX >= worldView.minX && worldBox.maxX <= worldView.maxX &&
            worldBox.minY >= worldView.minY && worldBox.maxY <= worldView.maxY
        val blockIndex = if (fully) null else visual.idx ?: run {
            requestBlockIndex(d, visual, ins.blockName.uppercase())
            null
        }
        drawGroup(
            canvas, d, visual.block.entities,
            blockIndex,
            visual.renderer, visual.origin, toWorld, worldView,
            applyLayoutMask = false, depth = depth + 1, clipWorld = null
        )
    }

    /**
     * 布局视口：把模型空间按视口比例投影到纸面上。
     * 以前 VIEWPORT 被当成不支持图元丢掉，所以点进布局永远是空的。
     */
    private fun drawViewport(canvas: Canvas, d: CadDocument, vp: ViewportEntity, depth: Int) {
        if (depth >= maxInsertDepth) return
        val k = vp.viewScale
        if (k <= 0 || !k.isFinite()) return
        val subset = modelSubset(d) ?: return
        // 统一由 ViewportEntity 处理 WCS 目标点、DCS 中心和扭转角，避免远离原点时错位。
        val toWorld = vp.modelToPaperTransform()
        val clip = vp.boundsBox()
        drawGroup(
            canvas, d, subset.first, subset.second, renderer, renderer.origin,
            toWorld, clip, applyLayoutMask = false, depth = depth + 1, clipWorld = clip
        )
    }

    private fun entityColor(e: CadEntity, layer: CadLayer): Int {
        val aci = if (e.colorAci > 0) e.colorAci else layer.colorAci
        return AciColors.forDarkCanvas(aci)
    }

    /** 文字统一在屏幕空间画：块内文字已由 [textBuffer] 记下世界位置与旋转 */
    private fun drawTexts(canvas: Canvas) {
        if (scale <= 0) return
        for (t in textBuffer) {
            val cx = worldToScreenX(t.wx)
            val cy = worldToScreenY(t.wy)
            val clip = t.clip
            if (clip != null) {
                val l = worldToScreenX(clip.minX)
                val r = worldToScreenX(clip.maxX)
                val top = worldToScreenY(clip.maxY)
                val bottom = worldToScreenY(clip.minY)
                if (cx < l - 40f || cx > r + 40f || cy < top - 40f || cy > bottom + 40f) continue
                canvas.save()
                canvas.clipRect(l, top, r, bottom)
            }
            textPaint.textSize = t.sizePx
            textPaint.color = t.color
            textPaint.typeface = t.typeface
            // MTEXT 的 \P 已是换行。缓存键包含文字、实际字号、字体和折行宽度；
            // 缩放/字体/宽度变化会自然生成新项，不会复用错误排版。
            val limit = if (t.boxWidthPx > 8f)
                t.boxWidthPx / t.widthFactor.coerceAtLeast(0.05f) else 0f
            val layoutKey = TextLayoutKey(
                t.text.text, limit.toBits(), t.sizePx.toBits(), t.typeface
            )
            val lines = textLayoutCache.get(layoutKey) ?: run {
                val rawLines = t.text.lines
                val computed = if (limit > 0f) {
                    rawLines.flatMap { wrapToWidth(it, limit) }
                } else rawLines
                textLayoutCache.put(layoutKey, computed)
                computed
            }
            // v1.0.34：字特别大时不要直接设超大 textSize。
            // Skia 对字形栅格化有尺寸上限，超了整段文字就是"画不出来"（用户反馈"再放大就没了"）。
            // 做法：字号最多按 220px 栅格化，再用 canvas.scale 放大到实际大小——屏幕效果一致，字形永远小。
            val k = (t.sizePx / 220f).coerceAtLeast(1f)
            val bx = cx / k
            val by = cy / k
            textPaint.textSize = t.sizePx / k
            // 行距 = 1.38×字高 × MTEXT 行距系数（v1.0.32：1.55 偏松，对照图纸收到 1.38）
            val lineStep = t.sizePx * 1.38f * t.lineSpacing
            val rotated = abs(t.rotDeg) >= 0.05f
            if (k > 1f) {
                canvas.save()
                canvas.scale(k, k)
            }
            if (rotated) {
                canvas.save()
                canvas.rotate(-t.rotDeg, bx, by)
            }
            val scaleTextWidth = abs(t.widthFactor - 1f) > 0.01f
            if (scaleTextWidth) {
                // 只缩放 X 轴，缩放中心的 Y 坐标不影响结果；整段文字共用一次画布变换，
                // 避免每一行都 save/scale/restore。
                canvas.save()
                canvas.scale(t.widthFactor, 1f, bx, by)
            }
            for ((i, line) in lines.withIndex()) {
                if (line.isEmpty()) continue
                val ly = by + i * lineStep / k
                canvas.drawText(line, bx, ly, textPaint)
            }
            if (scaleTextWidth) canvas.restore()
            if (rotated) canvas.restore()
            if (k > 1f) canvas.restore()
            if (clip != null) canvas.restore()
        }
    }

    /** 按像素宽度贪心折行（中文没有空格，逐字量；遇到空格优先断在空格处） */
    private fun wrapToWidth(text: String, limitPx: Float): List<String> {
        if (text.isEmpty() || limitPx <= 0f) return listOf(text)
        if (textPaint.measureText(text) <= limitPx) return listOf(text)
        val out = ArrayList<String>(4)
        val sb = StringBuilder()
        var lastSpace = -1
        for (ch in text) {
            sb.append(ch)
            if (ch == ' ') lastSpace = sb.length
            if (textPaint.measureText(sb.toString()) > limitPx && sb.length > 1) {
                if (lastSpace > 0) {
                    out.add(sb.substring(0, lastSpace).trimEnd())
                    val rest = sb.substring(lastSpace)
                    sb.setLength(0)
                    sb.append(rest)
                    lastSpace = -1
                } else {
                    sb.setLength(sb.length - 1)
                    out.add(sb.toString())
                    sb.setLength(0)
                    sb.append(ch)
                }
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    private fun drawSelectionOverlay(canvas: Canvas) {
        val e = selected ?: return
        val path = renderer.pathFor(e) ?: return
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale.toFloat(), -scale.toFloat())
        highlightPaint.strokeWidth = (3f / scale).toFloat()
        canvas.drawPath(path, highlightPaint)
        canvas.restore()
    }

    private fun drawDraft(canvas: Canvas) {
        if (draft.isEmpty()) return
        val cur = snapWorld ?: cursorWorld
        previewPaint.strokeWidth = (2f / scale).toFloat()
        val p = Path()
        val first = local(draft[0])
        p.moveTo(first.x.toFloat(), first.y.toFloat())
        for (i in 1 until draft.size) {
            val q = local(draft[i])
            p.lineTo(q.x.toFloat(), q.y.toFloat())
        }
        if (cur != null) {
            val c = local(cur)
            p.lineTo(c.x.toFloat(), c.y.toFloat())
        }
        canvas.drawPath(p, previewPaint)

        // 再按当前工具预览最终形状
        if (cur != null) {
            val ghost = ghostPath(cur)
            if (ghost != null) canvas.drawPath(ghost, previewPaint)
        }
        // 已落的点
        fillPaint.color = Color.parseColor("#29B6F6")
        for (pt in draft) {
            val l = local(pt)
            canvas.drawCircle(l.x.toFloat(), l.y.toFloat(), (4f / scale).toFloat(), fillPaint)
        }
    }

    private fun local(p: Point2) = Point2(p.x - renderer.origin.x, p.y - renderer.origin.y)

    /**
     * 移动 / 复制 的实时预览：按住基点拖到哪，就把原图元的路径平移画到哪。
     * 旋转、偏移用点击+输入框，不需要拖动预览。
     */
    private fun drawOpPreview(canvas: Canvas) {
        val e = opEntity ?: return
        val base = opBase ?: return
        val path = renderer.pathFor(e) ?: return
        highlightPaint.strokeWidth = (3f / scale).toFloat()
        canvas.drawPath(path, highlightPaint)
        if (mode == Mode.MOVE || mode == Mode.COPY) {
            val cur = snapWorld ?: cursorWorld ?: return
            previewPaint.strokeWidth = (2f / scale).toFloat()
            canvas.save()
            canvas.translate((cur.x - base.x).toFloat(), (cur.y - base.y).toFloat())
            canvas.drawPath(path, previewPaint)
            canvas.restore()
        }
    }

    private fun ghostPath(cur: Point2): Path? {
        if (draft.isEmpty()) return null
        val a = draft[0]
        return when (mode) {
            Mode.RECT -> {
                val x0 = min(a.x, cur.x)
                val y0 = min(a.y, cur.y)
                val x1 = max(a.x, cur.x)
                val y1 = max(a.y, cur.y)
                Path().apply {
                    moveTo((x0 - renderer.origin.x).toFloat(), (y0 - renderer.origin.y).toFloat())
                    lineTo((x1 - renderer.origin.x).toFloat(), (y0 - renderer.origin.y).toFloat())
                    lineTo((x1 - renderer.origin.x).toFloat(), (y1 - renderer.origin.y).toFloat())
                    lineTo((x0 - renderer.origin.x).toFloat(), (y1 - renderer.origin.y).toFloat())
                    close()
                }
            }
            Mode.CIRCLE -> {
                val r = hypot(cur.x - a.x, cur.y - a.y).toFloat()
                if (r <= 0f) null else Path().apply {
                    addCircle((a.x - renderer.origin.x).toFloat(), (a.y - renderer.origin.y).toFloat(), r, Path.Direction.CW)
                }
            }
            Mode.ARC -> {
                if (draft.size < 2) null else {
                    val arc = Geo.arcFrom3Points(draft[0], draft[1], cur) ?: return null
                    val c = local(arc.center)
                    val r = arc.radius.toFloat()
                    var sweep = (arc.endAngle - arc.startAngle) % 360.0
                    if (sweep <= 0) sweep += 360.0
                    Path().apply {
                        addArc(
                            RectF(c.x.toFloat() - r, c.y.toFloat() - r, c.x.toFloat() + r, c.y.toFloat() + r),
                            arc.startAngle.toFloat(), sweep.toFloat()
                        )
                    }
                }
            }
            else -> null
        }
    }

    private fun drawMeasure(canvas: Canvas) {
        if (measurePoints.isEmpty()) return
        val cur = snapWorld ?: cursorWorld
        val pts = ArrayList<Point2>(measurePoints)
        if (cur != null) pts.add(cur)
        if (pts.size >= 2) {
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                canvas.drawLine(worldToScreenX(a.x), worldToScreenY(a.y), worldToScreenX(b.x), worldToScreenY(b.y), measurePaint)
                val mx = (worldToScreenX(a.x) + worldToScreenX(b.x)) / 2f
                val my = (worldToScreenY(a.y) + worldToScreenY(b.y)) / 2f
                val len = a.distanceTo(b)
                canvas.drawText(fmtLen(len), mx + 14f, my - 10f, measureTextPaint)
            }
            if (pts.size >= 3) {
                // 面积按闭合多边形计算，预览时也显示最后一点到起点的闭合边。
                val first = pts.first()
                val last = pts.last()
                canvas.drawLine(
                    worldToScreenX(last.x), worldToScreenY(last.y),
                    worldToScreenX(first.x), worldToScreenY(first.y), measurePaint
                )
            }
            fillPaint.color = Color.parseColor("#00E5FF")
            for (p in pts) canvas.drawCircle(worldToScreenX(p.x), worldToScreenY(p.y), 5f, fillPaint)
            if (pts.size >= 3) {
                val area = Geo.polygonArea(pts)
                val cx = pts.sumOf { worldToScreenX(it.x).toDouble() }.toFloat() / pts.size
                val cy = pts.sumOf { worldToScreenY(it.y).toDouble() }.toFloat() / pts.size
                canvas.drawText(Geo.formatArea(area), cx - 40f, cy, measureTextPaint)
            }
        }
    }

    private fun drawCursor(canvas: Canvas) {
        val s = snapWorld ?: return
        val x = worldToScreenX(s.x)
        val y = worldToScreenY(s.y)
        measurePaint.color = Color.parseColor("#FFC107")
        canvas.drawCircle(x, y, 9f, measurePaint)
        measurePaint.color = Color.parseColor("#00E5FF")
    }

    private fun fmtLen(v: Double) = Geo.formatLength(v)

    // ------------------------------------------------------------ 触摸

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                dragging = false
                multiTouch = false
                midValid = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                beginGesture()
                multiTouch = true
                dragging = true
                // 基准点跟着最后落下的手指走，缩放期间平移量才不会被算错
                val i = event.actionIndex
                lastX = event.getX(i)
                lastY = event.getY(i)
                // v1.0.17：双指整体移动要带着图纸走，和缩放一样是"手在哪图就在哪"
                midX = centroidX(event)
                midY = centroidY(event)
                midValid = true
            }

            // v1.0.17：抬起一根手指时，把基准点换成"还在屏幕上的那根手指"。
            // 以前这里没管 lastX/lastY，剩下那根手指一动，就按"从最初按下点到当前点"的
            // 巨大位移 panBy 一次 —— 这就是用户说的"缩放松手后位置变了、画面跳一大截"。
            MotionEvent.ACTION_POINTER_UP -> {
                val i = event.actionIndex
                val remain = if (i == 0) 1 else 0
                if (remain < event.pointerCount) {
                    lastX = event.getX(remain)
                    lastY = event.getY(remain)
                    downX = lastX
                    downY = lastY
                }
                // 只剩一根手指了，双指中点作废，免得下一次又按下时用旧中点平移一次
                midValid = false
                multiTouch = event.pointerCount - 1 >= 2
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
                    multiTouch = true
                    // v1.0.17：双指期间按两指中点做平移。
                    // 以前这里只滚基准点、完全不平移，用户两指一起挪时图纸是钉死的，
                    // 只有缩放生效，手感像"只能捏不能拖"。
                    val cx = centroidX(event)
                    val cy = centroidY(event)
                    if (midValid) {
                        beginGesture()
                        panBy(cx - midX, cy - midY)
                    }
                    midX = cx
                    midY = cy
                    midValid = true
                    // 基准点同步到 0 号手指：抬手接续单指平移时不会按旧基准跳一下
                    lastX = event.getX(0)
                    lastY = event.getY(0)
                } else {
                    if (!dragging && (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        beginGesture()
                        panBy(event.x - lastX, event.y - lastY)
                    }
                    lastX = event.x
                    lastY = event.y
                }
                updateCursor(event.x, event.y)
            }

            MotionEvent.ACTION_UP -> {
                if (!dragging && !multiTouch) {
                    handleTap(event.x, event.y)
                } else {
                    endGesture()
                }
                dragging = false
                multiTouch = false
                parent?.requestDisallowInterceptTouchEvent(false)
                updateCursor(event.x, event.y)
            }

            MotionEvent.ACTION_CANCEL -> {
                endGesture()
                dragging = false
                multiTouch = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun updateCursor(x: Float, y: Float) {
        if (doc == null) return
        val w = screenToWorld(x, y)
        val s = findSnap(w)
        snapWorld = s
        cursorWorld = w
        if (draft.isNotEmpty() || mode == Mode.MEASURE) invalidate()
        notifyStatus(x, y)
    }

    private class SnapAcc(var best: Point2?, var bestD: Double)

    /** 对象捕捉：顶层进表，块参照递归进块内（块内端点也要能吸） */
    private fun findSnap(world: Point2): Point2? {
        val d = doc ?: return null
        val tol = 16.0 / scale
        val acc = SnapAcc(null, tol)
        val index = drawingIndexOf(d) ?: return null
        collectSnap(d, index, d.entities, Affine.IDENTITY, world, tol, acc, 0, true)
        return acc.best
    }

    private fun collectSnap(
        d: CadDocument,
        index: SpatialIndex,
        entities: List<CadEntity>,
        toWorld: Affine,
        world: Point2,
        tolWorld: Double,
        acc: SnapAcc,
        depth: Int,
        applyLayoutMask: Boolean
    ) {
        if (depth > maxInsertDepth) return
        val inv = toWorld.inverse() ?: return
        val local = inv.apply(world)
        val k = if (toWorld.scaleX > 1e-9) toWorld.scaleX else 1.0
        val tolLocal = tolWorld / k
        // 只查点位附近两倍容差的格子，不扫全表
        val box = SpatialIndex.squareAround(local.x, local.y, tolLocal * 2)
        index.forEachIn(box) { e, b ->
            if (b.distanceTo(local) > tolLocal * 2) return@forEachIn
            if (applyLayoutMask && !allowed(d, e)) return@forEachIn
            if (e is InsertEntity) {
                val visual = visualOf(d, e.blockName) ?: return@forEachIn
                // Object snapping must not synchronously build a large block index on the UI thread.
                // The draw path owns the same background build; retry snapping on the next pointer move.
                val blockIndex = visual.idx ?: run {
                    requestBlockIndex(d, visual, e.blockName.uppercase())
                    return@forEachIn
                }
                collectSnap(
                    d, blockIndex, visual.block.entities, toWorld.compose(e.matrix),
                    world, tolWorld, acc, depth + 1, false
                )
                return@forEachIn
            }
            val layer = d.layerOf(e.layer)
            if (!layer.visible) return@forEachIn
            for (p in Geo.snapPoints(e)) {
                val wp = toWorld.apply(p)
                val dist = wp.distanceTo(world)
                if (dist < acc.bestD) {
                    acc.bestD = dist
                    acc.best = wp
                }
            }
        }
    }

    private fun handleTap(x: Float, y: Float) {
        val raw = screenToWorld(x, y)
        val w = snapWorld ?: raw
        when (mode) {
            Mode.PAN -> Unit

            Mode.SELECT -> setSelected(pick(raw))

            Mode.ERASE -> {
                val e = pick(raw) ?: return
                val d = doc ?: return
                pushUndo()
                d.entities.remove(e)
                if (selected === e) setSelected(null)
                afterEdit()
            }

            Mode.LINE -> {
                draft.add(w)
                if (draft.size == 2) {
                    commit { LineEntity(currentLayer, draft[0], draft[1]) }
                }
                invalidate()
            }

            Mode.POLYLINE -> {
                draft.add(w)
                invalidate()
            }

            Mode.RECT -> {
                draft.add(w)
                if (draft.size == 2) {
                    val a = draft[0]
                    val b = draft[1]
                    commit {
                        PolylineEntity(
                            currentLayer,
                            listOf(
                                Point2(a.x, a.y), Point2(b.x, a.y), Point2(b.x, b.y), Point2(a.x, b.y)
                            ),
                            closed = true
                        )
                    }
                }
                invalidate()
            }

            Mode.CIRCLE -> {
                draft.add(w)
                if (draft.size == 2) {
                    val r = draft[0].distanceTo(draft[1])
                    if (r > 1e-9) {
                        commit { CircleEntity(currentLayer, draft[0], r) }
                    } else {
                        draft.clear()
                        invalidate()
                    }
                }
                invalidate()
            }

            Mode.ARC -> {
                draft.add(w)
                if (draft.size == 3) {
                    val arc = Geo.arcFrom3Points(draft[0], draft[1], draft[2])
                    if (arc != null) {
                        commit { arc.copy(layer = currentLayer) }
                    } else {
                        draft.clear()
                        invalidate()
                        notifyHint("三点共线，无法生成圆弧")
                    }
                }
                invalidate()
            }

            Mode.TEXT -> onTextRequest?.invoke(w)

            Mode.MEASURE -> {
                // 连续取点：两点显示距离，三个及以上同时显示累计折线长度和多边形面积。
                // 不在第四个点时自动清空，否则无法测量较长路径或多边形。
                measurePoints.add(w)
                invalidate()
            }

            Mode.MOVE, Mode.COPY -> {
                if (opEntity == null) {
                    val e = pick(raw)
                    if (e == null) {
                        notifyHint("先点选要${if (mode == Mode.MOVE) "移动" else "复制"}的图元")
                    } else {
                        opEntity = e
                        opBase = null
                        notifyHint("已选中，点一下基点")
                        onSelectionChanged?.invoke(e)
                    }
                } else if (opBase == null) {
                    opBase = w
                    notifyHint("再点目标位置")
                } else {
                    val base = opBase!!
                    applyMove(w.x - base.x, w.y - base.y, copy = mode == Mode.COPY)
                }
                invalidate()
            }

            Mode.ROTATE -> {
                if (opEntity == null) {
                    val e = pick(raw)
                    if (e == null) {
                        notifyHint("先点选要旋转的图元")
                    } else {
                        opEntity = e
                        opBase = null
                        notifyHint("已选中，点一下旋转中心")
                        onSelectionChanged?.invoke(e)
                    }
                } else if (opBase == null) {
                    opBase = w
                    val e = opEntity!!
                    val c = opBase!!
                    notifyHint("输入旋转角度")
                    onAngleRequest?.invoke(e, c)
                }
                invalidate()
            }

            Mode.OFFSET -> {
                if (opEntity == null) {
                    val e = pick(raw)
                    if (e == null) {
                        notifyHint("先点选要偏移的图元")
                    } else {
                        opEntity = e
                        opSide = null
                        notifyHint("再点一下要偏移到的那一侧")
                        onSelectionChanged?.invoke(e)
                    }
                } else {
                    opSide = w
                    val e = opEntity!!
                    notifyHint("输入偏移距离")
                    onOffsetRequest?.invoke(e, w)
                }
                invalidate()
            }
        }
    }

    /** 平移图元；copy=true 时保留原图元，生成一个副本 */
    fun applyMove(dx: Double, dy: Double, copy: Boolean) {
        val e = opEntity ?: return
        val d = doc ?: return
        if (abs(dx) < 1e-9 && abs(dy) < 1e-9) {
            resetOp()
            return
        }
        pushUndo()
        val moved = Geo.translate(e, dx, dy)
        if (copy) {
            d.entities.add(moved)
        } else {
            val i = d.entities.indexOf(e)
            if (i >= 0) d.entities[i] = moved
        }
        resetOp()
        afterEdit()
    }

    /** 绕基点旋转（逆时针为正，单位度） */
    fun applyRotate(angleDeg: Double) {
        val e = opEntity ?: return
        val c = opBase ?: return
        val d = doc ?: return
        if (abs(angleDeg) < 1e-9) {
            resetOp()
            return
        }
        pushUndo()
        val rotated = Geo.rotate(e, c, angleDeg)
        val i = d.entities.indexOf(e)
        if (i >= 0) d.entities[i] = rotated
        resetOp()
        afterEdit()
    }

    /** 偏移：以 opSide 决定方向，生成一条平行副本（保留原图元） */
    fun applyOffset(distance: Double) {
        val e = opEntity ?: return
        val side = opSide ?: return
        val d = doc ?: return
        val offset = Geo.offsetEntity(e, distance, side)
        if (offset == null) {
            notifyHint("该图元不支持偏移，或距离超出范围")
            resetOp()
            invalidate()
            return
        }
        pushUndo()
        d.entities.add(offset)
        resetOp()
        afterEdit()
    }

    private fun resetOp() {
        opEntity = null
        opBase = null
        opSide = null
        invalidate()
    }

    private fun commit(make: () -> CadEntity) {
        val d = doc ?: return
        pushUndo()
        d.entities.add(make())
        draft.clear()
        afterEdit()
    }

    private fun pushUndo() {
        val d = doc ?: return
        undoStack.addLast(d.deepCopy())
        if (undoStack.size > 50) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun afterEdit() {
        dirty = true
        invalidate()
        notifyStatus()
        onDocumentChanged?.invoke()
    }

    fun undo(): Boolean {
        val d = doc ?: return false
        val prev = undoStack.removeLastOrNull() ?: return false
        redoStack.addLast(d.deepCopy())
        doc = prev
        renderer.invalidate()
        setSelected(null)
        dirty = true
        invalidate()
        notifyStatus()
        onDocumentChanged?.invoke()
        return true
    }

    fun redo(): Boolean {
        val d = doc ?: return false
        val next = redoStack.removeLastOrNull() ?: return false
        undoStack.addLast(d.deepCopy())
        doc = next
        renderer.invalidate()
        setSelected(null)
        dirty = true
        invalidate()
        notifyStatus()
        onDocumentChanged?.invoke()
        return true
    }

    fun canUndo() = undoStack.isNotEmpty()
    fun canRedo() = redoStack.isNotEmpty()

    /** 点选：容差按屏幕 14px 折算 */
    private fun pick(world: Point2): CadEntity? {
        val d = doc ?: return null
        val tol = 14.0 / scale
        var best: CadEntity? = null
        var bestD = tol
        // 索引给的是升序下标，倒着走保证"后画的在上"命中
        val candidates = indexOf(d).indicesIn(SpatialIndex.squareAround(world.x, world.y, tol))
        for (k in candidates.indices.reversed()) {
            val e = d.entities[candidates[k]]
            val layer = d.layerOf(e.layer)
            if (!layer.visible || layer.locked) continue
            val dist = Geo.distanceTo(e, world)
            if (dist < bestD) {
                bestD = dist
                best = e
            }
        }
        return best
    }

    private fun setSelected(e: CadEntity?) {
        selected = e
        invalidate()
        onSelectionChanged?.invoke(e)
    }

    fun selectedEntity(): CadEntity? = selected

    fun deleteSelected() {
        val e = selected ?: return
        val d = doc ?: return
        pushUndo()
        d.entities.remove(e)
        setSelected(null)
        afterEdit()
    }

    fun changeSelectedLayer(layer: String) {
        val e = selected ?: return
        val d = doc ?: return
        pushUndo()
        val i = d.entities.indexOf(e)
        if (i >= 0) d.entities[i] = e.withLayer(layer)
        setSelected(d.entities.getOrNull(i))
        afterEdit()
    }

    fun changeSelectedColor(aci: Int) {
        val e = selected ?: return
        val d = doc ?: return
        pushUndo()
        val i = d.entities.indexOf(e)
        if (i >= 0) d.entities[i] = e.withColor(aci)
        setSelected(d.entities.getOrNull(i))
        afterEdit()
    }

    /** 由 MainActivity 在文字对话框确认后调用 */
    fun addText(at: Point2, text: String, height: Double = 0.0) {
        val d = doc ?: return
        if (text.isBlank()) return
        val h = if (height > 0) height else defaultTextHeight()
        pushUndo()
        d.entities.add(TextEntity(currentLayer, at, h, text))
        draft.clear()
        afterEdit()
    }

    private fun defaultTextHeight(): Double {
        // 默认文字高度 ≈ 屏幕上 26px 对应的世界尺寸
        val h = 26.0 / scale
        return h.coerceIn(0.5, 5000.0)
    }

    fun finishPolyline() {
        if (draft.size >= 2) {
            val pts = ArrayList(draft)
            commit { PolylineEntity(currentLayer, pts, closed = false) }
        } else {
            draft.clear()
            invalidate()
        }
    }

    fun cancelDraft() {
        draft.clear()
        measurePoints.clear()
        opEntity = null
        opBase = null
        opSide = null
        snapWorld = null
        invalidate()
    }

    fun setMode(m: Mode) {
        if (m == mode) return
        draft.clear()
        opEntity = null
        opBase = null
        opSide = null
        if (m != Mode.MEASURE) measurePoints.clear()
        if (m != Mode.SELECT) setSelected(null)
        mode = m
        invalidate()
        notifyStatus()
    }

    /** 测量点数：底部工具条据此决定「清空」是否可点 */
    val measureCount: Int get() = measurePoints.size

    fun clearMeasure() {
        if (measurePoints.isEmpty()) return
        measurePoints.clear()
        invalidate()
        notifyStatus()
    }

    /** 图层开关：CadLayer 是不可变 data class，改完要换回 map 里 */
    fun setLayerVisible(name: String, visible: Boolean) {
        val d = doc ?: return
        val layer = d.layers[name] ?: return
        d.layers[name] = layer.copy(visible = visible)
        maskLookup = null
        invalidate()
    }

    fun applyCurrentLayer(name: String) {
        currentLayer = name
        invalidate()
    }

    fun addLayer(name: String, colorAci: Int = 7): CadLayer? {
        val d = doc ?: return null
        if (d.layers.containsKey(name)) return null
        val l = CadLayer(name, colorAci)
        d.layers[name] = l
        invalidate()
        onDocumentChanged?.invoke()
        return l
    }

    fun toggleLayerVisible(name: String) {
        val d = doc ?: return
        val l = d.layers[name] ?: return
        d.layers[name] = l.copy(visible = !l.visible)
        dirty = true
        invalidate()
        notifyStatus()
    }

    fun refreshLayers() {
        invalidate()
        notifyStatus()
    }

    fun dropHistory() {
        undoStack.clear()
        redoStack.clear()
    }

    fun markSaved() {
        dirty = false
        notifyStatus()
        onDocumentChanged?.invoke()
    }

    // ------------------------------------------------------------ 状态栏

    private var lastTouchWorld: Point2? = null

    private fun notifyStatus(x: Float? = null, y: Float? = null) {
        if (x != null && y != null) lastTouchWorld = screenToWorld(x, y)
        onStatus?.invoke(buildStatus())
    }

    private fun buildStatus(): String {
        val d = doc
        val sb = StringBuilder()
        val p = lastTouchWorld
        if (p != null) {
            sb.append(String.format(Locale.US, "X %.2f  Y %.2f", p.x, p.y))
        } else {
            sb.append("—")
        }
        sb.append("   比例 1:").append(formatScale())
        if (d != null) {
            sb.append("   图元 ").append(d.entities.size)
        }
        if (measurePoints.size == 2) {
            val len = measurePoints[0].distanceTo(measurePoints[1])
            sb.append("   距离 ").append(Geo.formatLength(len))
        } else if (measurePoints.size >= 3) {
            val length = measurePoints.zipWithNext().sumOf { (a, b) -> a.distanceTo(b) }
            sb.append("   连续长度 ").append(Geo.formatLength(length))
            sb.append("   面积 ").append(Geo.formatArea(Geo.polygonArea(measurePoints)))
        }
        return sb.toString()
    }

    private fun formatScale(): String {
        if (scale <= 0) return "—"
        val v = 1.0 / scale
        return if (v >= 1) String.format(Locale.US, "%.0f", v)
        else String.format(Locale.US, "1/%.1f", 1.0 / v)
    }

    private var hintCallback: ((String) -> Unit)? = null

    fun setHintCallback(cb: (String) -> Unit) {
        hintCallback = cb
    }

    private fun notifyHint(msg: String) {
        hintCallback?.invoke(msg)
    }
}

/**
 * 绘制侧诊断计数（只读旁路）：对照"解析出多少"与"实际提交画布多少"，
 * 定位墙线卡在索引回调 / 布局过滤 / 图层过滤 / 路径生成 / 实际绘制哪一步。
 */
class DrawDiagStats {
    /** 进入 emit 的实体次数（索引回调 / 遍历到的） */
    var indexEmitted = 0

    /** 被当前布局 mask 滤除 */
    var layoutFiltered = 0

    /** 被不可见图层滤除 */
    var layerFiltered = 0

    /** pathFor 返回空（路径生成失败） */
    var pathNull = 0

    /** 实际提交 drawPath 绘制 */
    var drew = 0

    /** 按几何类型细分（Line / Polyline / Arc / Circle） */
    val byType = LinkedHashMap<String, TypeStat>()

    class TypeStat {
        var pathNull = 0
        var drew = 0
    }

    fun reset() {
        indexEmitted = 0
        layoutFiltered = 0
        layerFiltered = 0
        pathNull = 0
        drew = 0
        byType.clear()
    }
}

