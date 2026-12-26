package com.hongqi.cadtouch.render

import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.Geo
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 均匀网格空间索引（阅图新增）。
 *
 * 为什么要有它：原实现在 onDraw 里遍历全部图元、每个图元现算一遍包围盒，
 * 二十万实体的总图每帧要做二十万次分配，拖动必掉帧。这里做两件事：
 * 1. 包围盒只在建索引时算一次，之后复用；
 * 2. 视口查询只碰命中的格子，代价与屏幕里有多少图元成正比，与图纸总量无关。
 *
 * 采用 CSR 布局（counts → offsets → order），构建期只有一次数组分配，查询期零分配。
 */
class SpatialIndex(
    private val entities: List<CadEntity>,
    drawingBounds: Bounds?
) {

    private val entityBounds: Array<Bounds?>
    private val cols: Int
    private val rows: Int
    private val minX: Double
    private val minY: Double
    private val cellW: Double
    private val cellH: Double
    private val offsets: IntArray      // 长度 = cols*rows + 1
    private val order: IntArray        // 每个格子里的图元下标，按升序
    private val stamp: IntArray
    // Keep oversized bounds out of the per-cell CSR lists.
    private val largeEntityIndices: IntArray
    private val candidateBuffer: IntArray
    private var stampSeed = 0

    init {
        val n = entities.size
        entityBounds = arrayOfNulls(n)
        var computed: Bounds? = null
        for (i in 0 until n) {
            val b = Geo.boundsOf(entities[i])
            entityBounds[i] = b
            if (b != null) computed = computed?.union(b) ?: b
        }
        val box = drawingBounds ?: computed ?: Bounds(0.0, 0.0, 1.0, 1.0)

        // 每格约 4 个图元，行列上限 256，避免极小图纸也铺满网格
        val target = max(1, n / 4)
        val side = ceil(sqrt(target.toDouble())).toInt().coerceIn(1, 256)
        cols = side
        rows = side
        minX = box.minX
        minY = box.minY
        val w = max(box.maxX - box.minX, 1e-6)
        val h = max(box.maxY - box.minY, 1e-6)
        cellW = w / cols
        cellH = h / rows

        val counts = IntArray(cols * rows)
        val largeFlags = BooleanArray(n)
        val largeCellThreshold = max(32, min(64, (cols * rows) / 1024))
        var largeCount = 0
        for (i in 0 until n) {
            val b = entityBounds[i] ?: continue
            if (coveredCellCount(b) > largeCellThreshold) {
                largeFlags[i] = true
                largeCount++
            } else {
                forEachCell(b) { c -> counts[c]++ }
            }
        }
        largeEntityIndices = IntArray(largeCount)
        var largeAt = 0
        for (i in largeFlags.indices) if (largeFlags[i]) largeEntityIndices[largeAt++] = i

        offsets = IntArray(cols * rows + 1)
        var acc = 0
        for (c in counts.indices) {
            offsets[c] = acc
            acc += counts[c]
        }
        offsets[cols * rows] = acc

        order = IntArray(acc)
        val cursor = offsets.copyOf()
        for (i in 0 until n) {
            if (largeFlags[i]) continue
            val b = entityBounds[i] ?: continue
            forEachCell(b) { c -> order[cursor[c]++] = i }
        }
        // order 按实体下标 i 从小到大填充；每个格子的 cursor 只向前递增，
        // 因此同一格内天然保持原始下标升序，无需再逐格排序。
        // 旧实现对最多 256×256 个格子分别调用 sort，实体越多、网格越密，
        // 这段重复排序越容易拉长首帧前的索引构建时间。
        stamp = IntArray(n)
        candidateBuffer = IntArray(n)
    }

    fun size(): Int = entities.size

    /** Read-only view of bounds computed during index construction, aligned to entity indices. */
    fun boundsSnapshot(): List<Bounds?> = entityBounds.asList()

    private fun coveredCellCount(b: Bounds): Int {
        val width = colOf(b.maxX) - colOf(b.minX) + 1
        val height = rowOf(b.maxY) - rowOf(b.minY) + 1
        return width * height
    }

    private inline fun forEachCell(b: Bounds, action: (Int) -> Unit) {
        val c0 = colOf(b.minX)
        val c1 = colOf(b.maxX)
        val r0 = rowOf(b.minY)
        val r1 = rowOf(b.maxY)
        for (r in r0..r1) {
            val base = r * cols
            for (c in c0..c1) action(base + c)
        }
    }

    private fun colOf(x: Double): Int =
        ((x - minX) / cellW).toInt().coerceIn(0, cols - 1)

    private fun rowOf(y: Double): Int =
        ((y - minY) / cellH).toInt().coerceIn(0, rows - 1)

    /**
     * 遍历与 [rect] 相交的图元，附带其缓存包围盒。
     * 顺序为图元原始下标升序；同一图元只回调一次。
     */
    fun forEachIn(rect: Bounds, action: (CadEntity, Bounds) -> Unit) {
        if (entities.isEmpty()) return
        stampSeed++
        if (stampSeed == Int.MAX_VALUE) {
            java.util.Arrays.fill(stamp, 0)
            stampSeed = 1
        }
        var candidateCount = 0
        fun addCandidate(i: Int) {
            if (stamp[i] == stampSeed) return
            stamp[i] = stampSeed
            candidateBuffer[candidateCount++] = i
        }

        val c0 = colOf(rect.minX)
        val c1 = colOf(rect.maxX)
        val r0 = rowOf(rect.minY)
        val r1 = rowOf(rect.maxY)
        for (r in r0..r1) {
            val base = r * cols
            for (c in c0..c1) {
                val cell = base + c
                for (k in offsets[cell] until offsets[cell + 1]) addCandidate(order[k])
            }
        }
        for (i in largeEntityIndices) {
            val b = entityBounds[i] ?: continue
            if (intersects(rect, b)) addCandidate(i)
        }

        // Merge candidates in original entity order to preserve CAD draw order.
        java.util.Arrays.sort(candidateBuffer, 0, candidateCount)
        for (k in 0 until candidateCount) {
            val i = candidateBuffer[k]
            val b = entityBounds[i] ?: continue
            if (intersects(rect, b)) action(entities[i], b)
        }
    }

    /** 命中测试用：返回与 [rect] 相交的图元下标（升序） */
    fun indicesIn(rect: Bounds): IntArray {
        if (entities.isEmpty()) return IntArray(0)
        val out = ArrayList<Int>(32)
        stampSeed++
        if (stampSeed == Int.MAX_VALUE) {
            java.util.Arrays.fill(stamp, 0)
            stampSeed = 1
        }
        val c0 = colOf(rect.minX)
        val c1 = colOf(rect.maxX)
        val r0 = rowOf(rect.minY)
        val r1 = rowOf(rect.maxY)
        for (r in r0..r1) {
            val base = r * cols
            for (c in c0..c1) {
                val cell = base + c
                for (k in offsets[cell] until offsets[cell + 1]) {
                    val i = order[k]
                    if (stamp[i] == stampSeed) continue
                    stamp[i] = stampSeed
                    val b = entityBounds[i] ?: continue
                    if (!intersects(rect, b)) continue
                    out.add(i)
                }
            }
        }
        for (i in largeEntityIndices) {
            val b = entityBounds[i] ?: continue
            if (stamp[i] == stampSeed) continue
            stamp[i] = stampSeed
            if (intersects(rect, b)) out.add(i)
        }
        out.sort()
        val arr = IntArray(out.size)
        for (i in out.indices) arr[i] = out[i]
        return arr
    }

    private fun intersects(r: Bounds, b: Bounds): Boolean =
        b.maxX >= r.minX && b.minX <= r.maxX && b.maxY >= r.minY && b.minY <= r.maxY

    companion object {
        /** 一个点周围的正方形查询框，供捕捉与点选用 */
        fun squareAround(x: Double, y: Double, r: Double) =
            Bounds(x - r, y - r, x + r, y + r)

        /** 把屏幕换算出来的视口矩形规整成 min/max 语义（RectF 的 top 在 y 向上时反而更大） */
        fun viewport(left: Float, top: Float, right: Float, bottom: Float) = Bounds(
            minOf(left, right).toDouble(),
            minOf(top, bottom).toDouble(),
            maxOf(left, right).toDouble(),
            maxOf(top, bottom).toDouble()
        )
    }
}
