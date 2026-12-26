package com.hongqi.cadtouch.render

/**
 * AutoCAD 颜色索引（ACI 1~255）→ ARGB。
 * 1~9 为标准固定色；10~255 按"24 色相 × 10 明度阶"的规律近似生成，
 * 视觉上与 AutoCAD 调色板基本一致，足够手机端显示使用。
 */
object AciColors {

    private val BASIC = intArrayOf(
        0xFF000000.toInt(), // 0 占位
        0xFFFF0000.toInt(), // 1 红
        0xFFFFFF00.toInt(), // 2 黄
        0xFF00FF00.toInt(), // 3 绿
        0xFF00FFFF.toInt(), // 4 青
        0xFF0000FF.toInt(), // 5 蓝
        0xFFFF00FF.toInt(), // 6 洋红
        0xFFFFFFFF.toInt(), // 7 白/黑（随背景）
        0xFF808080.toInt(), // 8 深灰
        0xFFC0C0C0.toInt()  // 9 浅灰
    )

    // 深色画布调色板固定不变。预先生成 0..255 的结果，避免每个图元每帧
    // 重复执行 HSV 转换（其中还会创建临时 Triple 对象）。
    private val DARK_CANVAS = IntArray(256) { aci ->
        val color = of(aci)
        if (color == 0xFF000000.toInt()) BASIC[7] else color
    }

    fun of(aci: Int): Int {
        if (aci in 0..9) return BASIC[aci]
        if (aci < 0 || aci > 255) return BASIC[7]
        val idx = aci - 10
        val hueIndex = idx / 10          // 0..24
        val shade = idx % 10             // 0..9
        val hue = (hueIndex * 15.0) % 360.0

        // 明度/饱和度随阶数变化：0 最暗，5 最饱和，9 最亮
        val saturation = when {
            shade <= 5 -> 0.55 + shade * 0.09
            else -> 1.0 - (shade - 5) * 0.16
        }.coerceIn(0.15, 1.0)
        val value = when {
            shade <= 5 -> 0.35 + shade * 0.13
            else -> 1.0
        }.coerceIn(0.2, 1.0)
        return hsvToArgb(hue.toFloat(), saturation.toFloat(), value.toFloat())
    }

    /**
     * 白底（打印 / 导出 PDF）配色：白色转黑，高亮度色压暗。
     * 图纸里大量 ACI 2 黄、4 青在白纸上几乎看不见，不压暗打出来就是空白。
     */
    fun forLightCanvas(aci: Int): Int {
        val c = of(aci)
        if (c == 0xFFFFFFFF.toInt()) return 0xFF000000.toInt()
        val r = android.graphics.Color.red(c)
        val g = android.graphics.Color.green(c)
        val b = android.graphics.Color.blue(c)
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        if (lum <= 0.70f) return c
        val k = 0.55f
        return android.graphics.Color.rgb((r * k).toInt(), (g * k).toInt(), (b * k).toInt())
    }

    /** 深色画布上，纯黑线（ACI 7 在某些图纸里代表黑）统一显示成浅色 */
    fun forDarkCanvas(aci: Int): Int =
        if (aci in DARK_CANVAS.indices) DARK_CANVAS[aci] else BASIC[7]

    private fun hsvToArgb(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val hp = (h % 360f) / 60f
        val x = c * (1 - kotlin.math.abs(hp % 2f - 1f))
        val (r1, g1, b1) = when {
            hp < 1 -> Triple(c, x, 0f)
            hp < 2 -> Triple(x, c, 0f)
            hp < 3 -> Triple(0f, c, x)
            hp < 4 -> Triple(0f, x, c)
            hp < 5 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        val r = ((r1 + m) * 255).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }
}
