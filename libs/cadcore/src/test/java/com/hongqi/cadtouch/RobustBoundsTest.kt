package com.hongqi.cadtouch

import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.render.SpatialIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「打开没内容」那次事故的回归测试。
 *
 * 现场：一张 20MB 施工图里主体集中在 (5.98M, 2.81M) 附近约 530k × 160k 的区域，
 * 但有几十个实体贴在原点附近、还有文字跑到 x≈13.1M。
 * 旧 fitToView 按全体并集缩放 → 整张图被压成一个点 → 用户看到"空白"。
 */
class RobustBoundsTest {

    private fun line(x: Double, y: Double, len: Double = 1000.0) = LineEntity(
        layer = "0",
        start = Point2(x, y),
        end = Point2(x + len, y + len)
    )

    @Test
    fun outliersDoNotBlowUpBounds() {
        val doc = CadDocument()
        // 主体：200 条线，均匀铺在 500k × 150k 内
        for (i in 0 until 200) {
            val x = 5_900_000.0 + (i % 20) * 25_000.0
            val y = 2_800_000.0 + (i / 20) * 14_000.0
            doc.entities.add(line(x, y))
        }
        // 远端点：贴在原点附近
        for (i in 0 until 20) doc.entities.add(line(-3000.0 + i * 200, -8000.0))
        // 极远文字（用线模拟同等的远处实体）
        doc.entities.add(line(13_000_000.0, 900_000.0))

        val b = requireNotNull(doc.robustContentBounds())
        // 结果必须贴近主体，而不是横跨 13M
        assertTrue("宽度应回到主体量级，实际 ${b.width}", b.width < 1_200_000.0)
        assertTrue("左边界不应被原点附近的散点拉走，实际 ${b.minX}", b.minX > 5_000_000.0)
        assertTrue("中心应落在主体附近，实际 ${b.center.x}", b.center.x in 5_800_000.0..6_600_000.0)
    }

    @Test
    fun normalDrawingKeepsFullExtent() {
        // 普通图纸没有离群点，包围盒必须和全体并集一致（不能被裁掉边角）
        val doc = CadDocument()
        for (i in 0 until 50) doc.entities.add(line(i * 100.0, i * 60.0))

        val robust = requireNotNull(doc.robustContentBounds())
        val exact = requireNotNull(doc.contentBounds())
        assertEquals(exact.minX, robust.minX, 1.0)
        assertEquals(exact.minY, robust.minY, 1.0)
        assertEquals(exact.maxX, robust.maxX, 1.0)
        assertEquals(exact.maxY, robust.maxY, 1.0)
    }

    @Test
    fun emptyDocumentReturnsNull() {
        assertEquals(null, CadDocument().robustContentBounds())
    }

    /**
     * v1.0.16：主体 + 远处图例簇 + 一个横跨千万单位的垃圾块参照。
     * fitBounds 必须落在原点那一簇上，不能被远处图例或垃圾块带走。
     */
    @Test
    fun focusBoundsPrefersMainCluster() {
        val doc = CadDocument()
        // 主体：400 条线铺在 16000 × 8000 内，贴着原点（跟真机那两份图一样，主体占多数）
        for (i in 0 until 400) {
            val x = -3000.0 + (i % 20) * 800.0
            val y = -7800.0 + (i / 20) * 420.0
            doc.entities.add(line(x, y, len = 300.0))
        }
        // 远处图例簇：300 条线挤在 x≈650 万
        for (i in 0 until 300) {
            val x = 6_500_000.0 + (i % 20) * 1200.0
            val y = 2_900_000.0 + (i / 20) * 900.0
            doc.entities.add(line(x, y, len = 400.0))
        }
        // 复制产生的垃圾块：外框横跨 1800 万单位
        doc.entities.add(line(-1_800_000.0, -660_000.0, len = 18_000_000.0))

        val b = requireNotNull(doc.focusBounds())
        assertTrue("宽度应回到主体量级，实际 ${b.width}", b.width < 60_000.0)
        assertTrue("中心应落在原点附近，实际 ${b.center.x}", b.center.x in -20_000.0..20_000.0)
        assertTrue("上边界不能被 650 万那簇拉走，实际 ${b.maxX}", b.maxX < 100_000.0)
    }

    @Test
    fun focusBoundsHandlesPlainDrawing() {
        val doc = CadDocument()
        for (i in 0 until 50) doc.entities.add(line(i * 100.0, i * 60.0))
        val b = requireNotNull(doc.focusBounds())
        val exact = requireNotNull(doc.contentBounds())
        assertEquals(exact.minX, b.minX, 1.0)
        assertEquals(exact.maxX, b.maxX, 1.0)
    }

    @Test
    fun fitBoundsFromSpatialIndexMatchesDirectCalculation() {
        val doc = CadDocument()
        for (i in 0 until 120) {
            val x = (i % 12) * 900.0
            val y = (i / 12) * 700.0
            doc.entities.add(line(x, y, len = 240.0))
        }
        // 加入远处簇和跨图垃圾线，确保复用 bounds 不改变主体簇选择。
        for (i in 0 until 24) {
            doc.entities.add(line(6_500_000.0 + i * 500.0, 2_900_000.0, len = 300.0))
        }
        doc.entities.add(line(-1_800_000.0, -660_000.0, len = 18_000_000.0))

        val direct = requireNotNull(doc.fitBounds())
        val index = SpatialIndex(doc.entities, null)
        val reused = requireNotNull(doc.fitBoundsFrom(index.boundsSnapshot()))
        assertEquals(direct.minX, reused.minX, 0.001)
        assertEquals(direct.minY, reused.minY, 0.001)
        assertEquals(direct.maxX, reused.maxX, 0.001)
        assertEquals(direct.maxY, reused.maxY, 0.001)
    }

    @Test
    fun fitBoundsCacheInvalidatesWhenTrackedEntitiesChange() {
        val doc = CadDocument()
        doc.entities.add(line(0.0, 0.0, len = 10.0))
        doc.entities.add(line(20.0, 20.0, len = 10.0))

        val before = requireNotNull(doc.fitBounds())
        assertEquals(30.0, before.maxX, 0.001)

        // EntityList 的 revision 必须让缓存失效，新的图元不能被旧包围盒漏掉。
        doc.entities.add(line(100.0, 100.0, len = 10.0))
        val after = requireNotNull(doc.fitBounds())
        assertEquals(110.0, after.maxX, 0.001)
        assertEquals(110.0, after.maxY, 0.001)
    }

    @Test
    fun emptyDocumentHasNoFocusBounds() {
        assertEquals(null, CadDocument().focusBounds())
    }
}
