package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.TextEntity
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * 宿主模拟"适应屏幕后能不能看到东西"：按手机竖屏 1080×2200 算出缩放与可见图元数。
 * 只在给了 -Dcad.diagnostic.dxf 时跑。
 */
class RenderProbeTest {

    @Test
    fun whatWouldShow() {
        val path = System.getProperty("cad.diagnostic.dxf")
        assumeTrue("未指定 dxf", !path.isNullOrBlank())
        val file = File(path!!)
        assumeTrue("文件不存在", file.isFile)
        val doc = DxfReader().readFile(file)

        val w = 1080.0
        val h = 2200.0
        for (lay in doc.layouts) {
            doc.applyLayout(lay.name)
            val robust = doc.robustContentBounds()
            val full = doc.contentBounds()
            println("--- 布局[${lay.name}] 图元 ${lay.entityCount}/${doc.entities.size}")
            println("    full=$full")
            println("    robust=$robust")
            if (robust == null) { println("    → 无可画内容（bounds 全空）"); continue }
            val bw = max(robust.maxX - robust.minX, 1e-9)
            val bh = max(robust.maxY - robust.minY, 1e-9)
            val scale = min(w / bw, h / bh) * 0.92
            val cx = (robust.minX + robust.maxX) / 2
            val cy = (robust.minY + robust.maxY) / 2
            val view = Bounds(cx - w / 2 / scale, cy - h / 2 / scale, cx + w / 2 / scale, cy + h / 2 / scale)
            var visible = 0
            var nullBounds = 0
            var offscreen = 0
            var inserts = 0
            var insertVisible = 0
            for (e in doc.entities) {
                if (e !is InsertEntity) {
                    val b = Geo.boundsOf(e)
                    if (b == null) { nullBounds++; continue }
                    if (b.maxX < view.minX || b.minX > view.maxX || b.maxY < view.minY || b.minY > view.maxY) offscreen++
                    else visible++
                } else {
                    inserts++
                    val b = e.bounds
                    if (b != null && b.maxX >= view.minX && b.minX <= view.maxX &&
                        b.maxY >= view.minY && b.minY <= view.maxY
                    ) insertVisible++
                }
            }
            println("    scale=$scale  可见=$visible 屏幕外=$offscreen bounds空=$nullBounds")
            println("    块参照=$inserts 其中落在视野=$insertVisible")
            // 文字：按 v1.0.14 的 2.2px 门槛算，看看一页里有多少字能落到屏幕上
            var textOnScreen = 0
            var textFiltered = 0
            var textTotal = 0
            for (e in doc.entities) {
                if (e !is TextEntity) continue
                textTotal++
                val sizePx = e.height * scale
                if (sizePx < 2.2) { textFiltered++; continue }
                val b = Geo.boundsOf(e)
                if (b == null) { textFiltered++; continue }
                if (b.maxX >= view.minX && b.minX <= view.maxX && b.maxY >= view.minY && b.minY <= view.maxY) {
                    textOnScreen++
                }
            }
            println("    文字 总计=$textTotal 屏幕上=$textOnScreen 被门槛滤掉=$textFiltered")
            // 笔宽：1.1px 起，图元本身小于 1px 时就是"看不见"
            val smallestPx = 1.0 / scale
            println("    1px 对应世界长度=$smallestPx")
        }
    }
}
