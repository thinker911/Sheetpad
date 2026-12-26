package com.hongqi.cadtouch.render

import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.model.ViewportEntity
import java.util.IdentityHashMap

/**
 * 图元路径构建与缓存。
 * 路径坐标以 (origin) 为原点，避免大坐标（如大地坐标 3000000+）在 float 上丢精度。
 * 缓存基于对象身份：图元不可变，身份稳定，编辑后新对象自然失效。
 */
class CadRenderer {

    /**
     * Path 对象包含 native 图形内存。不能随用户平移而无限累积整张图纸的路径；
     * 用图元身份作为 key，按几何复杂度估算成本，限制最近使用的路径缓存。
     * 淘汰只丢弃派生 Path，不影响原始图元、空间索引或图纸显示完整性。
     */
    private class IdentityKey(val entity: CadEntity) {
        override fun equals(other: Any?): Boolean =
            other is IdentityKey && entity === other.entity

        override fun hashCode(): Int = System.identityHashCode(entity)
    }

    // Keep one reusable wrapper per cached entity so a hot redraw does not allocate a key each frame.
    private val identityKeys = IdentityHashMap<CadEntity, IdentityKey>()

    private val cache = object : LruCache<IdentityKey, Path>(16 * 1024 * 1024) {
        override fun sizeOf(key: IdentityKey, value: Path): Int =
            estimatedPathBytes(key.entity)

        override fun entryRemoved(
            evicted: Boolean,
            key: IdentityKey,
            oldValue: Path,
            newValue: Path?
        ) {
            if (newValue == null && identityKeys[key.entity] === key) {
                identityKeys.remove(key.entity)
            }
        }
    }

    private fun estimatedPathBytes(entity: CadEntity): Int {
        val bytes = when (entity) {
            is PolylineEntity -> 128L + entity.points.size.toLong() * 32L
            is LineEntity, is PointEntity -> 192L
            is CircleEntity, is ArcEntity -> 256L
            is ViewportEntity -> 320L
            else -> 128L
        }
        return bytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    var origin: Point2 = Point2(0.0, 0.0)
        private set

    fun setOrigin(o: Point2) {
        if (o.x == origin.x && o.y == origin.y) return
        origin = o
        cache.evictAll()
    }

    fun invalidate() {
        cache.evictAll()
    }

    fun pathFor(e: CadEntity): Path? {
        val key = identityKeys[e]
        if (key != null) cache.get(key)?.let { return it }
        val p = build(e) ?: return null
        val cacheKey = key ?: IdentityKey(e).also { identityKeys[e] = it }
        cache.put(cacheKey, p)
        return p
    }

    private fun local(p: Point2) = Point2(p.x - origin.x, p.y - origin.y)

    private fun build(e: CadEntity): Path? = when (e) {
        is LineEntity -> {
            val a = local(e.start)
            val b = local(e.end)
            Path().apply {
                moveTo(a.x.toFloat(), a.y.toFloat())
                lineTo(b.x.toFloat(), b.y.toFloat())
            }
        }

        is PointEntity -> {
            val a = local(e.position)
            Path().apply {
                moveTo(a.x.toFloat(), a.y.toFloat())
                lineTo(a.x.toFloat() + 0.01f, a.y.toFloat())
            }
        }

        is PolylineEntity -> {
            if (e.points.size < 2) null else Path().apply {
                val first = local(e.points[0])
                moveTo(first.x.toFloat(), first.y.toFloat())
                for (i in 1 until e.points.size) {
                    val q = local(e.points[i])
                    lineTo(q.x.toFloat(), q.y.toFloat())
                }
                if (e.closed) close()
            }
        }

        is CircleEntity -> {
            val c = local(e.center)
            val r = e.radius.toFloat()
            if (r <= 0f) null else Path().apply {
                addCircle(c.x.toFloat(), c.y.toFloat(), r, Path.Direction.CW)
            }
        }

        is ArcEntity -> {
            val c = local(e.center)
            val r = e.radius.toFloat()
            if (r <= 0f) null else Path().apply {
                val oval = android.graphics.RectF(c.x.toFloat() - r, c.y.toFloat() - r, c.x.toFloat() + r, c.y.toFloat() + r)
                var sweep = (e.endAngle - e.startAngle) % 360.0
                if (sweep <= 0.0) sweep += 360.0
                // Y 轴翻转后，canvas 角度方向与数学角度一致，直接使用
                addArc(oval, e.startAngle.toFloat(), sweep.toFloat())
            }
        }

        is TextEntity -> null // 文字在屏幕空间单独绘制

        // 块参照与视口不产生路径：块内容在绘制时按矩阵逐层画出，视口只是纸面上的一个框
        is InsertEntity -> null
        is ViewportEntity -> {
            val b = e.boundsBox()
            val p0 = local(Point2(b.minX, b.minY))
            val p1 = local(Point2(b.maxX, b.maxY))
            Path().apply {
                moveTo(p0.x.toFloat(), p0.y.toFloat())
                lineTo(p1.x.toFloat(), p0.y.toFloat())
                lineTo(p1.x.toFloat(), p1.y.toFloat())
                lineTo(p0.x.toFloat(), p1.y.toFloat())
                close()
            }
        }
    }

    /** 生成一条可复用的画笔（避免每帧 new） */
    fun strokePaint(color: Int, widthPx: Float, dashed: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            this.color = color
            strokeWidth = widthPx
            if (dashed) {
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 6f), 0f)
            }
        }
}
