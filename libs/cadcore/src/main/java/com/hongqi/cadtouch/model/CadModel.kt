package com.hongqi.cadtouch.model

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 不依赖 Android 的 CAD 数据模型。
 * 设计原则：图元全部是不可变 data class，撤销/重做直接保存整份文档快照即可，
 * 不需要给每种操作写反操作，代码量小且不会出现"撤销后状态不一致"的问题。
 */

/** 二维点，单位与图纸单位一致（mm / m 由 $INSUNITS 决定） */
data class Point2(val x: Double, val y: Double) {
    operator fun plus(o: Point2) = Point2(x + o.x, y + o.y)
    operator fun minus(o: Point2) = Point2(x - o.x, y - o.y)
    operator fun times(k: Double) = Point2(x * k, y * k)
    fun distanceTo(o: Point2): Double = hypot(x - o.x, y - o.y)
    fun midOf(o: Point2) = Point2((x + o.x) / 2.0, (y + o.y) / 2.0)

    /** 绕 c 旋转 rad 弧度 */
    fun rotate(rad: Double, c: Point2 = Point2(0.0, 0.0)): Point2 {
        val cosv = cos(rad)
        val sinv = sin(rad)
        val dx = x - c.x
        val dy = y - c.y
        return Point2(c.x + dx * cosv - dy * sinv, c.y + dx * sinv + dy * cosv)
    }
}

/** 轴对齐包围盒 */
data class Bounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    val width: Double get() = maxX - minX
    val height: Double get() = maxY - minY
    val center: Point2 get() = Point2((minX + maxX) / 2.0, (minY + maxY) / 2.0)

    fun union(o: Bounds): Bounds = Bounds(
        min(minX, o.minX), min(minY, o.minY),
        max(maxX, o.maxX), max(maxY, o.maxY)
    )

    fun expand(k: Double) = Bounds(minX - k, minY - k, maxX + k, maxY + k)

    fun contains(p: Point2): Boolean =
        p.x in minX..maxX && p.y in minY..maxY

    /** 点到包围盒的距离，用于快速剔除 */
    fun distanceTo(p: Point2): Double {
        val dx = when {
            p.x < minX -> minX - p.x
            p.x > maxX -> p.x - maxX
            else -> 0.0
        }
        val dy = when {
            p.y < minY -> minY - p.y
            p.y > maxY -> p.y - maxY
            else -> 0.0
        }
        return hypot(dx, dy)
    }

    companion object {
        fun of(points: List<Point2>): Bounds? {
            if (points.isEmpty()) return null
            var x0 = points[0].x
            var y0 = points[0].y
            var x1 = x0
            var y1 = y0
            for (p in points) {
                if (p.x < x0) x0 = p.x
                if (p.y < y0) y0 = p.y
                if (p.x > x1) x1 = p.x
                if (p.y > y1) y1 = p.y
            }
            return Bounds(x0, y0, x1, y1)
        }
    }
}

/**
 * 图层。colorAci 为 AutoCAD 颜色索引（1~255），visible/locked 与 DXF LAYER 表保持一致。
 */
data class CadTextStyle(
    val name: String,
    /** DXF STYLE group 3: primary font file name (for example txt.shx or a TTF). */
    val fontFile: String,
    /** DXF STYLE group 4: optional big-font file name. */
    val bigFontFile: String = "",
    val flags: Int = 0
)

data class CadLayer(
    val name: String,
    val colorAci: Int = 7,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val lineWeight: Float = 0.25f
)

/**
 * 图元基类。
 * colorAci = -1 表示"随层"（ByLayer），其余为显式颜色。
 */
sealed class CadEntity {
    abstract val layer: String
    abstract val colorAci: Int
    abstract val handle: String?

    abstract fun withLayer(name: String): CadEntity
    abstract fun withColor(aci: Int): CadEntity
}

data class LineEntity(
    override val layer: String,
    val start: Point2,
    val end: Point2,
    override val colorAci: Int = -1,
    override val handle: String? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)
}

data class PointEntity(
    override val layer: String,
    val position: Point2,
    override val colorAci: Int = -1,
    override val handle: String? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)
}

data class PolylineEntity(
    override val layer: String,
    val points: List<Point2>,
    val closed: Boolean = false,
    override val colorAci: Int = -1,
    override val handle: String? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)
}

data class CircleEntity(
    override val layer: String,
    val center: Point2,
    val radius: Double,
    override val colorAci: Int = -1,
    override val handle: String? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)
}

/** 圆弧：角度为十进制度，逆时针从 startAngle 到 endAngle */
data class ArcEntity(
    override val layer: String,
    val center: Point2,
    val radius: Double,
    val startAngle: Double,
    val endAngle: Double,
    override val colorAci: Int = -1,
    override val handle: String? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)
}

data class TextEntity(
    override val layer: String,
    val position: Point2,
    val height: Double,
    val text: String,
    val rotation: Double = 0.0,
    override val colorAci: Int = -1,
    override val handle: String? = null,
    /**
     * 字宽因子（DXF TEXT 的组码 41）。
     *
     * 工程字体本来就窄，源图里再压一道宽度因子（常见 0.7/0.8），不认这个值字就会
     * 比原图宽出一截、顶穿表格线。1.0 表示原宽。
     */
    val widthFactor: Double = 1.0,
    /**
     * MTEXT 的"参考矩形宽度"（DXF 组码 41，世界单位）。
     *
     * 天正/浩辰的说明文字、表格注记大多是一整段 MTEXT + 一个宽度框，靠这个宽度自动
     * 折行。以前只认 \P 的硬换行、不认宽度，整段就画成一条长线顶穿图框（用户反馈
     * "字太长显示"）。0 表示没有宽度约束。
     */
    val boxWidth: Double = 0.0,
    /**
     * MTEXT 行距系数（DXF 组码 43，1.0 = 单倍行距）。
     *
     * v1.0.31：以前行距写死 1.55×字高，源图里压到 0.7 的密排说明会被画得过松、
     * 挤到隔壁栏；放到 1.3 的表格注记又会叠在一起。
     */
    val lineSpacing: Double = 1.0,
    /** DXF STYLE table name from group 7; retained for font resolution and diagnostics. */
    val styleName: String = "STANDARD"
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)

    /** 按行拆开：MTEXT 的 \P 已转成换行，一行一画才不会被当成一条长串 */
    val lines: List<String> get() = if (text.indexOf('\n') >= 0) text.split('\n') else listOf(text)
}

/**
 * 块参照（INSERT）。
 *
 * v1.0.13 起不再把块"炸开"成独立图元塞进模型空间：真实施工图里 690 个块参照的
 * 展开量就是十万级图元，天正图纸里几个匿名块单个就十几万图元，炸开必然被上限截断，
 * 于是"只画出前半张图"。现在只保留一个变换矩阵，图元留在 [CadBlock] 里一份。
 *
 * [bounds] 是块定义包围盒套上本变换后的世界包围盒，读入时算一次，供空间索引与剔除使用。
 */
data class InsertEntity(
    override val layer: String,
    val blockName: String,
    val position: Point2,
    val scaleX: Double = 1.0,
    val scaleY: Double = 1.0,
    /** 旋转角，弧度（DXF 里是角度，读入时就换算） */
    val rotationRad: Double = 0.0,
    override val colorAci: Int = -1,
    override val handle: String? = null,
    val bounds: Bounds? = null
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)

    /** 本块参照把块内坐标送到世界坐标的矩阵 */
    fun matrix(sx: Double = scaleX, sy: Double = scaleY, rot: Double = rotationRad,
               p: Point2 = position): Affine = Affine.insert(p, sx, sy, rot)

    val matrix: Affine get() = Affine.insert(position, scaleX, scaleY, rotationRad)
}

/**
 * 布局里的视口（VIEWPORT）。
 *
 * 纸面空间本身只有图框和视口，真正的大图是"通过视口按比例投影进来的模型空间"。
 * 以前我们把 VIEWPORT 当不支持的图元直接丢掉，于是点进布局永远是空的。
 */
data class ViewportEntity(
    override val layer: String,
    val center: Point2,
    val width: Double,
    val height: Double,
    /** 视口中心点，DXF group 12/22，属于 DCS 坐标 */
    val viewCenter: Point2 = Point2(0.0, 0.0),
    /** 视口高度对应的模型空间长度（0 表示没写，按 1:1 处理） */
    val viewHeight: Double = 0.0,
    /** DXF group 51：视图扭转角（弧度） */
    val rotationRad: Double = 0.0,
    override val colorAci: Int = -1,
    override val handle: String? = null,
    /** DXF group 17/27：视图目标点，属于 WCS；放在末尾以兼容旧的位置参数调用 */
    val viewTarget: Point2 = Point2(0.0, 0.0)
) : CadEntity() {
    override fun withLayer(name: String) = copy(layer = name)
    override fun withColor(aci: Int) = copy(colorAci = aci)

    /** 纸面单位 / 模型单位 */
    val viewScale: Double
        get() = if (viewHeight > 1e-9 && height > 1e-9) height / viewHeight else 1.0

    /**
     * WCS 模型点 -> 纸面坐标。DXF 的 viewCenter 是 DCS，不是 WCS；
     * 必须先将 (model - viewTarget) 按 view twist 旋转，再减去 DCS 中心。
     */
    fun modelToPaperTransform(): Affine {
        val k = viewScale
        val c = kotlin.math.cos(rotationRad) * k
        val s = kotlin.math.sin(rotationRad) * k
        return Affine(
            c, s, -s, c,
            center.x - c * viewTarget.x + s * viewTarget.y - k * viewCenter.x,
            center.y - s * viewTarget.x - c * viewTarget.y - k * viewCenter.y
        )
    }

    fun boundsBox(): Bounds = Bounds(
        center.x - width / 2.0, center.y - height / 2.0,
        center.x + width / 2.0, center.y + height / 2.0
    )
}

/**
 * 一份块定义：块内坐标的图元表 + 块内包围盒。
 * 同一份定义被任意多个 [InsertEntity] 引用，绘制时按各自的变换画。
 */
class CadBlock(
    val name: String,
    val entities: List<CadEntity>,
    val bounds: Bounds?
) {
    val hasText: Boolean = entities.any { it is TextEntity }
}

/**
 * 图纸文档。所有编辑都返回新文档（或原地替换 list），配合快照实现撤销。
 */
/**
 * 图元列表：任何增删替换都会抬高 [revision]，渲染索引据此判断是否需要重建。
 * 就地改字段（极少见）时请调用 [touch]。
 */
class EntityList(
    initial: Collection<CadEntity> = emptyList()
) : AbstractMutableList<CadEntity>() {

    private val backing = ArrayList(initial)

    var revision: Int = 0
        private set

    fun touch() {
        revision++
    }

    override val size: Int get() = backing.size

    override fun get(index: Int): CadEntity = backing[index]

    override fun add(index: Int, element: CadEntity) {
        backing.add(index, element)
        revision++
    }

    override fun set(index: Int, element: CadEntity): CadEntity {
        revision++
        return backing.set(index, element)
    }

    override fun removeAt(index: Int): CadEntity {
        revision++
        return backing.removeAt(index)
    }

    override fun clear() {
        if (backing.isNotEmpty()) revision++
        backing.clear()
    }
}

/**
 * 图纸里的一个"布局"。
 *
 * 模型空间 isModel = true，实体下标为 null 表示"除图纸空间以外的全部"；
 * 具名布局带一份实体下标表，切换布局时只画这些实体。
 * 有些文件（尤其 LibreDWG 转出来的 DXF）拿不到 LAYOUT 名，就退化成一条"布局"，
 * 免得整个布局入口点进去是空的。
 */
class CadLayout(
    val name: String,
    val isModel: Boolean = false,
    val entityIndices: IntArray? = null
) {
    val entityCount: Int get() = entityIndices?.size ?: 0
}

class CadDocument(
    val layers: LinkedHashMap<String, CadLayer> = LinkedHashMap(),
    val entities: MutableList<CadEntity> = EntityList(),
    var units: Int = 4,
    var sourceName: String? = null,
    var sourceFormat: String = "DXF"
) {
    init {
        if (layers.isEmpty()) layers["0"] = CadLayer("0")
    }

    /** DXF STYLE table: case-insensitive style name -> original font metadata. */
    val textStyles: LinkedHashMap<String, CadTextStyle> = LinkedHashMap()

    /** 块定义表：块名（大写）→ 定义。v1.0.13 起块参照按引用绘制，不再展开 */
    val blocks: LinkedHashMap<String, CadBlock> = LinkedHashMap()

    /** 模型空间顶层实体开关表（布局页靠它把模型投影进视口） */
    var modelMask: BooleanArray? = null

    fun block(name: String): CadBlock? = blocks[name.uppercase()]

    /** 布局清单：第一个永远是模型空间（v1.0.11 起） */
    val layouts: MutableList<CadLayout> = ArrayList()

    /**
     * 当前布局的实体开关表（与 entities 一一对应）。
     * null = 不按布局过滤（新建空白文档、或文件里根本没布局信息）。
     * 放在文档上而不是视图里：包围盒、命中测试、导出都能共用同一份判断。
     */
    var layoutMask: BooleanArray? = null
        private set

    // fitBounds 在打开图纸时会被多处调用。仅对带 revision 的 EntityList 且未启用
    // 布局过滤时缓存，避免对普通可变 MutableList 或可变布局掩码缓存过期结果。
    private var fitBoundsCacheRevision: Int = -1
    private var fitBoundsCache: Bounds? = null
    private var fitBoundsCacheValid: Boolean = false

    /** 切换布局：null / 模型空间 -> 画全部；具名布局 -> 只留它的实体 */
    fun applyLayout(name: String?) {
        if (layouts.isEmpty()) {
            layoutMask = null
            return
        }
        val target = layouts.firstOrNull { it.name == name } ?: layouts.first()
        val n = entities.size
        if (target.isModel) {
            // v1.0.32：模型空间不再只画"67≠1"的那部分。
            // 天正/浩辰导出的图纸常把整页纸面内容写成纸面图元（这份 20MB 的图里 5565 个图元
            // 带 67=1，模型空间只剩 478 个远在 x≈650 万的垃圾副本），按模型空间过滤就等于
            // 把整张图屏蔽掉——用户看到"图纸显示不全"。模型空间现在画全部，只有具名布局才筛。
            layoutMask = null
            return
        }
        val mask = BooleanArray(n) { false }
        target.entityIndices?.forEach { i -> if (i in 0 until n) mask[i] = true }
        layoutMask = mask
    }

    fun isAllowed(index: Int): Boolean = layoutMask?.getOrNull(index) ?: true

    fun layoutOf(name: String?): CadLayout? = layouts.firstOrNull { it.name == name }

    /** 没有布局信息时补一个"模型空间"，保证 UI 至少有东西可选 */
    fun ensureModelLayout() {
        if (layouts.isEmpty()) layouts.add(CadLayout("模型空间", isModel = true))
    }

    fun layerOf(name: String): CadLayer = layers[name] ?: CadLayer(name).also { layers[name] = it }

    fun ensureLayerRefs() {
        if (!layers.containsKey("0")) layers["0"] = CadLayer("0")
        for (e in entities) {
            if (!layers.containsKey(e.layer)) layers[e.layer] = CadLayer(e.layer)
        }
    }

    fun isVisible(e: CadEntity): Boolean = layerOf(e.layer).visible

    /**
     * 打开文件时该先看哪一页：图元最多的那一页（并列时优先模型空间）。
     *
     * 天正这类图常把主体画在图纸空间，模型空间只剩几个设备符号；一律默认停在
     * 模型空间会让用户看到一张近乎空白的画布，以为"没打开"。切页仍然由布局面板控制。
     */
    fun primaryLayoutName(): String {
        var best = layouts.firstOrNull()?.name ?: "模型空间"
        var bestCount = -1
        for (layout in layouts) {
            val count = layout.entityIndices?.size ?: 0
            if (count > bestCount) {
                bestCount = count
                best = layout.name
            }
        }
        return best
    }

    /**
     * 适应屏幕该用哪个包围盒。
     *
     * 只用 robustContentBounds 的话，页框/图签这类"比主体大一圈"的东西会被当成离群剔掉，
     * 于是画面只装下主体、图框被切在屏幕外（用户反馈"整页显示不全"）。
     * 规则：内容包围盒没比密集区大太多（3 倍以内）就按整张内容装；大得离谱说明有离群脏线，
     * 退回密集区，免得为了那一根线把整张图缩成一粒。
     */
    fun fitBounds(): Bounds? {
        // EntityList 的增删替换会递增 revision；普通 MutableList 和布局掩码则不缓存，
        // 避免缓存结果在无法追踪的修改后变旧。
        val tracked = entities as? EntityList
        val cacheable = tracked != null && layoutMask == null
        if (cacheable && fitBoundsCacheValid && fitBoundsCacheRevision == tracked!!.revision) {
            return fitBoundsCache
        }

        val result = calculateFitBounds()
        if (cacheable) {
            fitBoundsCache = result
            fitBoundsCacheRevision = tracked!!.revision
            fitBoundsCacheValid = true
        }
        return result
    }

    /** 使用空间索引已经计算好的逐图元包围盒，避免 fit-to-view 再调用 Geo.boundsOf。 */
    fun fitBoundsFrom(entityBounds: List<Bounds?>): Bounds? {
        val focus = focusBoundsFrom(entityBounds)
        if (focus != null) return focus
        val dense = robustContentBoundsFrom(entityBounds) ?: return null
        val full = contentBoundsFrom(entityBounds) ?: return dense
        val dw = max(dense.maxX - dense.minX, 1e-9)
        val dh = max(dense.maxY - dense.minY, 1e-9)
        val fw = full.maxX - full.minX
        val fh = full.maxY - full.minY
        return if (fw <= dw * 3.0 && fh <= dh * 3.0) full else dense
    }

    private fun calculateFitBounds(): Bounds? {
        val focus = focusBounds()
        if (focus != null) return focus
        val dense = robustContentBounds() ?: return null
        val full = contentBounds() ?: return dense
        val dw = max(dense.maxX - dense.minX, 1e-9)
        val dh = max(dense.maxY - dense.minY, 1e-9)
        val fw = full.maxX - full.minX
        val fh = full.maxY - full.minY
        return if (fw <= dw * 3.0 && fh <= dh * 3.0) full else dense
    }

    /**
     * 「主体簇」包围盒（v1.0.16 起 fitBounds 用它）。
     *
     * 真实施工图里除了离群点，还有整片"远在图纸之外"的内容：2026 年这两份天正图纸都在
     * 原点附近画平面（约 87% 的图元），又把几百个设备图例块摆到 x≈650 万的地方；
     * 另外还有几处复制产生的垃圾块，单个块参照的外框就横跨 1800 万单位。
     * 按全体并集会被这批东西把图缩成一粒；只按"中心距中位数 + 2R"又会因为图元体量差
     * 三个数量级（大量亚单位小图元 + 上万单位的主线）而只圈到一小块密集区。
     *
     * 做法：从"离中心最近的一簇"开始，半径 ×1.6 逐步放大，每一步取半径内图元的并集；
     * 一旦并集对角线跳到"上一步 3 倍"且已经超过全图对角线的 2%，说明刚吞进远处那一簇，
     * 停在上一步。最后用这个结果做 3 轮收缩：只保留完全落在框内、且体量不超过
     * 框对角线 3 倍的图元重算，把框边缘的零星离群点甩掉。
     *
     * 用两份真实图纸（39MB 保利 / 20MB 首开）和合成用例验证过：分别得到
     * 17,056×18,433 与 14,282×18,427；远处 x≈650 万那一簇和跨 1800 万的垃圾块都被排除。
     */
    fun focusBounds(): Bounds? = focusBoundsFrom(null)

    private fun focusBoundsFrom(precomputed: List<Bounds?>?): Bounds? {
        val all = ArrayList<Bounds>(entities.size)
        val keep = layoutMask
        for (i in entities.indices) {
            if (keep != null && !keep.getOrElse(i) { false }) continue
            val b = precomputed?.getOrNull(i) ?: if (precomputed == null) Geo.boundsOf(entities[i]) else null
            if (b == null) continue
            if (!b.minX.isFinite() || !b.minY.isFinite() || !b.maxX.isFinite() || !b.maxY.isFinite()) continue
            all.add(b)
        }
        if (all.isEmpty()) return null
        if (all.size <= 8) return all.reduce { a, b -> a.union(b) }

        val full = all.reduce { a, b -> a.union(b) }
        val fullDiag = spanOf(full)
        if (!(fullDiag > 0.0) || !fullDiag.isFinite()) return full

        val cx = DoubleArray(all.size) { (all[it].minX + all[it].maxX) / 2.0 }
        val cy = DoubleArray(all.size) { (all[it].minY + all[it].maxY) / 2.0 }
        val mx = median(cx)
        val my = median(cy)
        val dist = DoubleArray(all.size) {
            val dx = cx[it] - mx
            val dy = cy[it] - my
            kotlin.math.sqrt(dx * dx + dy * dy)
        }
        // 允许"涨一点点"的底噪：小尺度下正常放大也会翻倍，不能一翻倍就当爆炸
        val floorDiag = fullDiag * 0.02
        var limit = max(dist.min(), 1e-6)

        var best: Bounds? = null
        var bestDiag = 0.0
        var guard = 0
        while (guard < 80) {
            guard++
            var acc: Bounds? = null
            var kept = 0
            for (i in all.indices) {
                if (dist[i] > limit) continue
                acc = acc?.union(all[i]) ?: all[i]
                kept++
            }
            if (acc != null) {
                val diag = spanOf(acc)
                if (best != null && diag > max(bestDiag * 3.0, floorDiag)) break
                best = acc
                bestDiag = diag
                if (kept >= all.size) break
            }
            limit *= 1.6
            if (limit > fullDiag * 10.0) break
        }
        var result = best ?: full

        // 收缩：框外/框角上的零星图元、以及体量离谱的垃圾块参照都剔掉再算一次
        repeat(3) {
            val margin = max(spanOf(result) * 0.05, 1e-6)
            val cap = spanOf(result) * 3.0
            val loX = result.minX - margin
            val loY = result.minY - margin
            val hiX = result.maxX + margin
            val hiY = result.maxY + margin
            var acc: Bounds? = null
            var kept = 0
            for (b in all) {
                if (b.minX < loX || b.minY < loY || b.maxX > hiX || b.maxY > hiY) continue
                if (spanOf(b) > cap) continue
                acc = acc?.union(b) ?: b
                kept++
            }
            if (acc == null || kept < 8) return@repeat
            result = acc
        }
        return result
    }

    private fun spanOf(b: Bounds): Double =
        kotlin.math.hypot(b.maxX - b.minX, b.maxY - b.minY)

    fun contentBounds(): Bounds? = contentBoundsFrom(null)

    private fun contentBoundsFrom(precomputed: List<Bounds?>?): Bounds? {
        var b: Bounds? = null
        val keep = layoutMask
        for (i in entities.indices) {
            if (keep != null && !keep.getOrElse(i) { false }) continue
            val eb = precomputed?.getOrNull(i) ?: if (precomputed == null) Geo.boundsOf(entities[i]) else null
            b = b?.union(eb ?: continue) ?: eb
        }
        return b
    }

    /**
     * 稳健包围盒：给"适应屏幕"用。
     *
     * 真实施工图里常有几处零散实体离主体很远（我们接手的一张 20MB 图，主体在
     * x≈5.98M/y≈2.96M，却有几十个实体贴着原点、还有文字跑到 1310 万），
     * 按全体并集自适应会把整张图压成一个点。做法：以实体中心中位数为原点，
     * 取第 90 百分位离散半径 R，只保留 2R 以内的实体再求并集；
     * 若筛掉太多（保留不足 60%），说明就是拼排的多图框，退回全体包围盒。
     */
    fun robustContentBounds(): Bounds? = robustContentBoundsFrom(null)

    private fun robustContentBoundsFrom(precomputed: List<Bounds?>?): Bounds? {
        val all = ArrayList<Bounds>(entities.size)
        val keep = layoutMask
        for (i in entities.indices) {
            if (keep != null && !keep.getOrElse(i) { false }) continue
            val b = precomputed?.getOrNull(i) ?: if (precomputed == null) Geo.boundsOf(entities[i]) else null
            if (b != null) all.add(b)
        }
        if (all.isEmpty()) return null
        if (all.size <= 8) return all.reduce { a, b -> a.union(b) }

        val cx = DoubleArray(all.size) { (all[it].minX + all[it].maxX) / 2.0 }
        val cy = DoubleArray(all.size) { (all[it].minY + all[it].maxY) / 2.0 }
        val mx = median(cx)
        val my = median(cy)

        val dist = DoubleArray(all.size) {
            val dx = cx[it] - mx
            val dy = cy[it] - my
            kotlin.math.sqrt(dx * dx + dy * dy)
        }
        val r90 = median(dist)
        if (r90 <= 0.0) return all.reduce { a, b -> a.union(b) }
        val limit = r90 * 2.0

        var acc: Bounds? = null
        var kept = 0
        for (i in all.indices) {
            if (dist[i] > limit) continue
            acc = acc?.union(all[i]) ?: all[i]
            kept++
        }
        // 筛得太狠说明是多个图框并排，不能裁
        if (acc == null || kept * 100 < all.size * 60) return all.reduce { a, b -> a.union(b) }
        return acc
    }

    private fun median(values: DoubleArray): Double {
        val copy = values.copyOf()
        copy.sort()
        return copy[copy.size / 2]
    }

    /** 深拷贝：图元是不可变对象，浅拷贝 list 即可，代价很小 */
    fun deepCopy(): CadDocument {
        val d = CadDocument(LinkedHashMap(layers), ArrayList(entities), units, sourceName, sourceFormat)
        d.blocks.putAll(blocks)
        d.textStyles.putAll(textStyles)
        d.modelMask = modelMask
        d.layouts.addAll(layouts)
        return d
    }

    fun replaceAll(newEntities: List<CadEntity>) {
        entities.clear()
        entities.addAll(newEntities)
    }
}

/** 单位代码 → 中文名，用于状态栏显示 */
fun unitName(units: Int): String = when (units) {
    1 -> "英寸"
    2 -> "英尺"
    4 -> "毫米"
    5 -> "厘米"
    6 -> "米"
    0 -> "无单位"
    else -> "单位$units"
}

fun angleDegToRad(deg: Double) = deg * Math.PI / 180.0
fun angleRadToDeg(rad: Double) = rad * 180.0 / Math.PI

/** 归一化角度到 [0, 360) */
fun normalizeDeg(deg: Double): Double {
    var d = deg % 360.0
    if (d < 0) d += 360.0
    return d
}

internal fun pointOnCircle(center: Point2, radius: Double, deg: Double): Point2 {
    val r = angleDegToRad(deg)
    return Point2(center.x + radius * cos(r), center.y + radius * sin(r))
}

/** 判断角度是否落在逆时针圆弧 [start, end] 内 */
internal fun arcContainsAngle(startDeg: Double, endDeg: Double, testDeg: Double): Boolean {
    val s = normalizeDeg(startDeg)
    val e = normalizeDeg(endDeg)
    val t = normalizeDeg(testDeg)
    return if (s <= e) t in s..e else t >= s || t <= e
}

/** 判断颜色是否可忽略（保留工具函数给 UI 用） */
fun colorIsByLayer(aci: Int) = aci <= 0

/** 从 1~255 的 ACI 取一个"看起来对"的 RGB，仅用于大致正确的显示 */
internal fun aciToArgbPlaceholder(aci: Int): Int = when (aci) {
    1 -> 0xFFFF0000.toInt()
    2 -> 0xFFFFFF00.toInt()
    3 -> 0xFF00FF00.toInt()
    4 -> 0xFF00FFFF.toInt()
    5 -> 0xFF0000FF.toInt()
    6 -> 0xFFFF00FF.toInt()
    7 -> 0xFFFFFFFF.toInt()
    else -> 0xFFFF00FF.toInt()
}

internal fun absAci(aci: Int) = abs(aci)
