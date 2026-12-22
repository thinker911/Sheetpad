package com.hongqi.cadtouch.model

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 几何工具：包围盒、点到图元距离（命中测试）、捕捉点、块参照变换。
 */
object Geo {

    fun boundsOf(e: CadEntity): Bounds? = when (e) {
        is LineEntity -> Bounds.of(listOf(e.start, e.end))
        is PointEntity -> Bounds(e.position.x, e.position.y, e.position.x, e.position.y)
        is PolylineEntity -> Bounds.of(e.points)
        is CircleEntity -> Bounds(
            e.center.x - e.radius, e.center.y - e.radius,
            e.center.x + e.radius, e.center.y + e.radius
        )
        is ArcEntity -> arcBounds(e)
        is TextEntity -> textBounds(e)
        // 块参照的包围盒读入时就按变换算好，这里直接复用
        is InsertEntity -> e.bounds
        is ViewportEntity -> e.boundsBox()
    }

    private fun arcBounds(a: ArcEntity): Bounds {
        val pts = ArrayList<Point2>(4)
        pts.add(pointOnCircle(a.center, a.radius, a.startAngle))
        pts.add(pointOnCircle(a.center, a.radius, a.endAngle))
        for (q in intArrayOf(0, 90, 180, 270)) {
            if (arcContainsAngle(a.startAngle, a.endAngle, q.toDouble())) {
                pts.add(pointOnCircle(a.center, a.radius, q.toDouble()))
            }
        }
        return Bounds.of(pts)!!
    }

    private fun textBounds(t: TextEntity): Bounds {
        val h = if (t.height > 0) t.height else 2.5
        val len = max(1, t.text.length) * h * 0.62
        val r = angleDegToRad(t.rotation)
        val c = cos(r)
        val s = sin(r)
        val corners = listOf(
            Point2(0.0, 0.0), Point2(len, 0.0), Point2(len, h), Point2(0.0, h)
        ).map { Point2(t.position.x + it.x * c - it.y * s, t.position.y + it.x * s + it.y * c) }
        return Bounds.of(corners)!!
    }

    /** 点到线段距离 */
    fun segmentDistance(p: Point2, a: Point2, b: Point2): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 < 1e-12) return p.distanceTo(a)
        var t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2
        t = t.coerceIn(0.0, 1.0)
        return p.distanceTo(Point2(a.x + t * dx, a.y + t * dy))
    }

    /** 点到图元的最短距离（世界单位），用于点选 */
    fun distanceTo(e: CadEntity, p: Point2): Double = when (e) {
        is LineEntity -> segmentDistance(p, e.start, e.end)
        is PointEntity -> p.distanceTo(e.position)
        is PolylineEntity -> {
            var d = Double.MAX_VALUE
            for (i in 0 until e.points.size - 1) {
                d = min(d, segmentDistance(p, e.points[i], e.points[i + 1]))
            }
            if (e.closed && e.points.size > 2) {
                d = min(d, segmentDistance(p, e.points.last(), e.points.first()))
            }
            d
        }
        is CircleEntity -> abs(p.distanceTo(e.center) - e.radius)
        is ArcEntity -> {
            val ang = angleRadToDeg(
                kotlin.math.atan2(p.y - e.center.y, p.x - e.center.x)
            )
            if (arcContainsAngle(e.startAngle, e.endAngle, ang)) {
                abs(p.distanceTo(e.center) - e.radius)
            } else {
                min(
                    p.distanceTo(pointOnCircle(e.center, e.radius, e.startAngle)),
                    p.distanceTo(pointOnCircle(e.center, e.radius, e.endAngle))
                )
            }
        }
        is TextEntity -> {
            val b = textBounds(e)
            if (b.contains(p)) 0.0 else b.distanceTo(p)
        }
        // 块参照内部图元的点选/测量由 CadView 递归进去做，这里只做粗判
        is InsertEntity -> e.bounds?.distanceTo(p) ?: Double.MAX_VALUE
        is ViewportEntity -> {
            val b = e.boundsBox()
            if (b.contains(p)) 0.0 else b.distanceTo(p)
        }
    }

    /** 对象捕捉点：端点、中点、圆心、象限点 */
    fun snapPoints(e: CadEntity): List<Point2> = when (e) {
        is LineEntity -> listOf(e.start, e.end, e.start.midOf(e.end))
        is PointEntity -> listOf(e.position)
        is PolylineEntity -> buildList {
            addAll(e.points)
            for (i in 0 until e.points.size - 1) add(e.points[i].midOf(e.points[i + 1]))
            if (e.closed && e.points.size > 2) add(e.points.last().midOf(e.points.first()))
        }
        is CircleEntity -> listOf(
            e.center,
            Point2(e.center.x + e.radius, e.center.y),
            Point2(e.center.x - e.radius, e.center.y),
            Point2(e.center.x, e.center.y + e.radius),
            Point2(e.center.x, e.center.y - e.radius)
        )
        is ArcEntity -> listOf(
            e.center,
            pointOnCircle(e.center, e.radius, e.startAngle),
            pointOnCircle(e.center, e.radius, e.endAngle)
        )
        is TextEntity -> listOf(e.position)
        is InsertEntity -> emptyList()   // 块内捕捉点由 CadView 递归取
        is ViewportEntity -> {
            val b = e.boundsBox()
            listOf(
                Point2(b.minX, b.minY), Point2(b.maxX, b.minY),
                Point2(b.maxX, b.maxY), Point2(b.minX, b.maxY), b.center
            )
        }
    }

    /**
     * 块参照展开用的仿射变换：先缩放，再旋转，再平移。
     */
    fun transform(
        e: CadEntity, sx: Double, sy: Double, rotRad: Double, tx: Double, ty: Double
    ): CadEntity {
        val c = cos(rotRad)
        val s = sin(rotRad)
        fun tp(p: Point2): Point2 {
            val x = p.x * sx
            val y = p.y * sy
            return Point2(x * c - y * s + tx, x * s + y * c + ty)
        }
        val k = (abs(sx) + abs(sy)) / 2.0
        return when (e) {
            is LineEntity -> e.copy(start = tp(e.start), end = tp(e.end))
            is PointEntity -> e.copy(position = tp(e.position))
            is PolylineEntity -> e.copy(points = e.points.map { tp(it) })
            is CircleEntity -> e.copy(center = tp(e.center), radius = e.radius * k)
            is ArcEntity -> e.copy(
                center = tp(e.center),
                radius = e.radius * k,
                startAngle = normalizeDeg(e.startAngle + angleRadToDeg(rotRad)),
                endAngle = normalizeDeg(e.endAngle + angleRadToDeg(rotRad))
            )
            is TextEntity -> e.copy(
                position = tp(e.position),
                height = e.height * k,
                rotation = normalizeDeg(e.rotation + angleRadToDeg(rotRad))
            )
            // 块参照被移动/复制时整体带过去：位置变换、比例缩放、角度累加
            is InsertEntity -> e.copy(
                position = tp(e.position),
                scaleX = e.scaleX * k,
                scaleY = e.scaleY * k,
                rotationRad = e.rotationRad + rotRad
            )
            is ViewportEntity -> e.copy(
                center = tp(e.center),
                width = e.width * k,
                height = e.height * k,
                viewCenter = tp(e.viewCenter),
                viewHeight = e.viewHeight * k
            )
        }
    }

    fun translate(e: CadEntity, dx: Double, dy: Double): CadEntity =
        transform(e, 1.0, 1.0, 0.0, dx, dy)

    /** 鞋带公式求闭合多边形面积 */
    fun polygonArea(pts: List<Point2>): Double {
        if (pts.size < 3) return 0.0
        var s = 0.0
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            s += a.x * b.y - b.x * a.y
        }
        return abs(s) / 2.0
    }

    /** 三点定圆弧：返回 (圆心, 半径, 起始角, 终止角)，三点共线返回 null */
    fun arcFrom3Points(p1: Point2, p2: Point2, p3: Point2): ArcEntity? {
        val a = p1
        val b = p2
        val c = p3
        val d = 2 * (a.x * (b.y - c.y) + b.x * (c.y - a.y) + c.x * (a.y - b.y))
        if (abs(d) < 1e-9) return null
        val ux = ((a.x * a.x + a.y * a.y) * (b.y - c.y) +
                (b.x * b.x + b.y * b.y) * (c.y - a.y) +
                (c.x * c.x + c.y * c.y) * (a.y - b.y)) / d
        val uy = ((a.x * a.x + a.y * a.y) * (c.x - b.x) +
                (b.x * b.x + b.y * b.y) * (a.x - c.x) +
                (c.x * c.x + c.y * c.y) * (b.x - a.x)) / d
        val center = Point2(ux, uy)
        val radius = center.distanceTo(a)
        val a1 = angleRadToDeg(kotlin.math.atan2(a.y - center.y, a.x - center.x))
        val a2 = angleRadToDeg(kotlin.math.atan2(c.y - center.y, c.x - center.x))
        // 保证圆弧经过 p2：若 p2 不在 a1->a2 的逆时针区间，则交换起止角
        val am = angleRadToDeg(kotlin.math.atan2(b.y - center.y, b.x - center.x))
        return if (arcContainsAngle(a1, a2, am)) {
            ArcEntity("0", center, radius, normalizeDeg(a1), normalizeDeg(a2))
        } else {
            ArcEntity("0", center, radius, normalizeDeg(a2), normalizeDeg(a1))
        }
    }

    /** 单位换算：图纸单位 → 毫米，用于测量结果显示 */
    fun unitToMillimeter(units: Int): Double = when (units) {
        1 -> 25.4
        2 -> 304.8
        4 -> 1.0
        5 -> 10.0
        6 -> 1000.0
        else -> 1.0
    }

    // ------------------------------------------------------------ 编辑变换

    /** 绕一点旋转（角度为逆时针正） */
    fun rotate(e: CadEntity, center: Point2, deg: Double): CadEntity {
        val rad = angleDegToRad(deg)
        return when (e) {
            is LineEntity -> e.copy(
                start = e.start.rotate(rad, center),
                end = e.end.rotate(rad, center)
            )

            is PointEntity -> e.copy(position = e.position.rotate(rad, center))

            is PolylineEntity -> e.copy(points = e.points.map { it.rotate(rad, center) })

            is CircleEntity -> e.copy(center = e.center.rotate(rad, center))

            is ArcEntity -> e.copy(
                center = e.center.rotate(rad, center),
                startAngle = normalizeDeg(e.startAngle + deg),
                endAngle = normalizeDeg(e.endAngle + deg)
            )

            is TextEntity -> e.copy(
                position = e.position.rotate(rad, center),
                rotation = normalizeDeg(e.rotation + deg)
            )

            is InsertEntity -> e.copy(
                position = e.position.rotate(rad, center),
                rotationRad = e.rotationRad + rad
            )

            is ViewportEntity -> e.copy(center = e.center.rotate(rad, center), rotationRad = e.rotationRad + rad)
        }
    }

    /**
     * 偏移（OFFSET）：沿法线方向复制出一条平行线。
     * sidePoint 用于判断偏到哪一侧 —— 用户点哪边就偏哪边，和桌面 CAD 手感一致。
     * 不支持的图元（文字、点）返回 null。
     */
    fun offsetEntity(e: CadEntity, distance: Double, sidePoint: Point2): CadEntity? {
        if (distance <= 1e-9) return null
        return when (e) {
            is LineEntity -> {
                val d = e.end - e.start
                val len = hypot(d.x, d.y)
                if (len < 1e-9) null else {
                    val n = Point2(-d.y / len, d.x / len)
                    val sign = sideSign(e.start, n, sidePoint)
                    val dx = n.x * distance * sign
                    val dy = n.y * distance * sign
                    e.copy(
                        start = Point2(e.start.x + dx, e.start.y + dy),
                        end = Point2(e.end.x + dx, e.end.y + dy)
                    )
                }
            }

            is CircleEntity -> {
                val inside = sidePoint.distanceTo(e.center) < e.radius
                val r = if (inside) e.radius - distance else e.radius + distance
                if (r <= 1e-9) null else e.copy(radius = r)
            }

            is ArcEntity -> {
                val inside = sidePoint.distanceTo(e.center) < e.radius
                val r = if (inside) e.radius - distance else e.radius + distance
                if (r <= 1e-9) null else e.copy(radius = r)
            }

            is PolylineEntity -> offsetPolyline(e, distance, sidePoint)

            is TextEntity, is PointEntity, is InsertEntity, is ViewportEntity -> null
        }
    }

    private fun sideSign(onLine: Point2, normal: Point2, side: Point2): Double {
        val vx = side.x - onLine.x
        val vy = side.y - onLine.y
        val dot = vx * normal.x + vy * normal.y
        return if (dot >= 0) 1.0 else -1.0
    }

    private fun closestOnSegment(p: Point2, a: Point2, b: Point2): Pair<Point2, Double> {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 < 1e-12) return a to p.distanceTo(a)
        var t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2
        t = t.coerceIn(0.0, 1.0)
        val q = Point2(a.x + t * dx, a.y + t * dy)
        return q to p.distanceTo(q)
    }

    /** 两直线（点+方向上的点）求交点，平行返回 null */
    private fun intersectLine(a1: Point2, a2: Point2, b1: Point2, b2: Point2): Point2? {
        val d1x = a2.x - a1.x
        val d1y = a2.y - a1.y
        val d2x = b2.x - b1.x
        val d2y = b2.y - b1.y
        val den = d1x * d2y - d1y * d2x
        if (abs(den) < 1e-12) return null
        val t = ((b1.x - a1.x) * d2y - (b1.y - a1.y) * d2x) / den
        return Point2(a1.x + t * d1x, a1.y + t * d1y)
    }

    /**
     * 多段线偏移：把每段平移后，用相邻段的交点做斜接（miter）拼接，
     * 这样直角、锐角处的拐角才是"真偏移"，不会出现缺口或重叠。
     */
    private fun offsetPolyline(pl: PolylineEntity, distance: Double, sidePoint: Point2): CadEntity? {
        val pts = pl.points
        if (pts.size < 2) return null

        // 1. 找离点击点最近的一段，用它决定偏移方向
        var bestD = Double.MAX_VALUE
        var bestIdx = 0
        var bestProj = pts[0]
        val segCount = if (pl.closed) pts.size else pts.size - 1
        for (i in 0 until segCount) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val (proj, d) = closestOnSegment(sidePoint, a, b)
            if (d < bestD) {
                bestD = d
                bestIdx = i
                bestProj = proj
            }
        }

        val sa = pts[bestIdx]
        val sb = pts[(bestIdx + 1) % pts.size]
        val dirLen = hypot(sb.x - sa.x, sb.y - sa.y)
        if (dirLen < 1e-9) return null
        val nx = -(sb.y - sa.y) / dirLen
        val ny = (sb.x - sa.x) / dirLen
        val sign = sideSign(bestProj, Point2(nx, ny), sidePoint)
        val ox = nx * distance * sign
        val oy = ny * distance * sign

        // 2. 每段按"各自法线"平移（拐角两侧方向不同，不能共用一个偏移向量）
        val lines = ArrayList<Pair<Point2, Point2>>(segCount)
        for (i in 0 until segCount) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val sdx = b.x - a.x
            val sdy = b.y - a.y
            val len = hypot(sdx, sdy)
            if (len < 1e-9) {
                lines.add(a to b)
                continue
            }
            val mx = -sdy / len * distance * sign
            val my = sdx / len * distance * sign
            lines.add(Point2(a.x + mx, a.y + my) to Point2(b.x + mx, b.y + my))
        }

        // 3. 拼接顶点：斜接交点
        val out = ArrayList<Point2>(pts.size)
        if (!pl.closed) {
            out.add(lines.first().first)
            for (i in 1 until pts.size - 1) {
                val prev = lines[i - 1]
                val cur = lines[i]
                val p = intersectLine(prev.first, prev.second, cur.first, cur.second)
                out.add(p ?: Point2(pts[i].x + ox, pts[i].y + oy))
            }
            out.add(lines.last().second)
        } else {
            for (i in 0 until pts.size) {
                val prev = lines[(i - 1 + lines.size) % lines.size]
                val cur = lines[i]
                val p = intersectLine(prev.first, prev.second, cur.first, cur.second)
                out.add(p ?: Point2(pts[i].x + ox, pts[i].y + oy))
            }
        }
        return pl.copy(points = out)
    }

    fun formatLength(v: Double): String = when {
        abs(v) >= 1000 -> String.format(java.util.Locale.US, "%.3f m", v / 1000.0)
        abs(v) >= 1 -> String.format(java.util.Locale.US, "%.1f mm", v)
        else -> String.format(java.util.Locale.US, "%.3f mm", v)
    }

    fun formatArea(v: Double): String {
        // v 是平方图纸单位，换算成平方米
        val m2 = v / 1_000_000.0
        return if (m2 >= 1) String.format(java.util.Locale.US, "%.2f m²", m2)
        else String.format(java.util.Locale.US, "%.4f m²", m2)
    }

    /** 屏幕像素容差换算成世界单位 */
    fun tolerancePx(px: Float, scale: Double): Double =
        if (scale <= 0) px.toDouble() else px / scale

    /** 判断两点是否几乎重合 */
    fun nearlySame(a: Point2, b: Point2, eps: Double = 1e-6) =
        abs(a.x - b.x) < eps && abs(a.y - b.y) < eps

    /** 圆的近似外接矩形对角线长度（用于自适应缩放） */
    fun approxSize(b: Bounds): Double = hypot(b.width, b.height).let { if (it <= 0) 1.0 else it }

    fun normalizeVector(x: Double, y: Double): Pair<Double, Double> {
        val len = sqrt(x * x + y * y)
        return if (len < 1e-12) 0.0 to 0.0 else x / len to y / len
    }
}
