package com.hongqi.cadtouch.model

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 2×3 仿射变换：
 *
 *     x' = a*x + c*y + tx
 *     y' = b*x + d*y + ty
 *
 * 块参照（INSERT）不再把图元炸开复制到模型空间，而是每层只记一个变换矩阵，
 * 绘制时按矩阵叠加。几十万个图元的图纸因此只需要存一份块定义。
 */
class Affine(
    val a: Double = 1.0,
    val b: Double = 0.0,
    val c: Double = 0.0,
    val d: Double = 1.0,
    val tx: Double = 0.0,
    val ty: Double = 0.0
) {

    fun apply(p: Point2): Point2 = Point2(a * p.x + c * p.y + tx, b * p.x + d * p.y + ty)

    /** 只取线性部分（忽略平移），用于方向/长度换算 */
    fun applyVector(x: Double, y: Double): Point2 = Point2(a * x + c * y, b * x + d * y)

    /** this ∘ other：先做 other，再做 this */
    fun compose(other: Affine): Affine = Affine(
        a * other.a + c * other.b,
        b * other.a + d * other.b,
        a * other.c + c * other.d,
        b * other.c + d * other.d,
        a * other.tx + c * other.ty + tx,
        b * other.tx + d * other.ty + ty
    )

    val det: Double get() = a * d - b * c

    fun inverse(): Affine? {
        val det = det
        if (abs(det) < 1e-12) return null
        val ia = d / det
        val ib = -b / det
        val ic = -c / det
        val id = a / det
        return Affine(ia, ib, ic, id, -(ia * tx + ic * ty), -(ib * tx + id * ty))
    }

    /** x 方向的缩放长度（含镜像时取绝对值） */
    val scaleX: Double get() = hypot(a, b)

    /** y 方向的缩放长度 */
    val scaleY: Double get() = hypot(c, d)

    /** 线性部分的旋转角（弧度） */
    val rotationRad: Double get() = atan2(b, a)

    fun mapBounds(b: Bounds): Bounds = Bounds.of(
        listOf(
            apply(Point2(b.minX, b.minY)),
            apply(Point2(b.maxX, b.minY)),
            apply(Point2(b.maxX, b.maxY)),
            apply(Point2(b.minX, b.maxY))
        )
    )!!

    companion object {
        val IDENTITY = Affine()

        /** 块参照：先按 (sx, sy) 缩放，再旋转 rotRad，再平移到 p */
        fun insert(p: Point2, sx: Double, sy: Double, rotRad: Double): Affine {
            val c = cos(rotRad)
            val s = sin(rotRad)
            return Affine(c * sx, s * sx, -s * sy, c * sy, p.x, p.y)
        }
    }
}
