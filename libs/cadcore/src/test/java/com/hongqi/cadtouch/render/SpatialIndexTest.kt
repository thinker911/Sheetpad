package com.hongqi.cadtouch.render

import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.IdentityHashMap

/**
 * 空间索引的正确性与性能对照。
 *
 * 正确性：索引查询结果必须与全表扫描完全一致（逐个数出来比）。
 * 性能：20 万实体、200 个随机视口，统计两种方式的平均单帧代价。
 */
class SpatialIndexTest {

    private fun buildDocument(count: Int, extent: Double = 100_000.0, seed: Long = 42L) =
        ArrayList<CadEntity>(count).also { list ->
            val r = Random(seed)
            repeat(count) {
                val x1 = r.nextDouble() * extent
                val y1 = r.nextDouble() * extent
                val x2 = x1 + r.nextDouble() * extent * 0.004
                val y2 = y1 + r.nextDouble() * extent * 0.004
                list.add(LineEntity("0", Point2(x1, y1), Point2(x2, y2)))
            }
        }

    private fun boundsOfAll(list: List<CadEntity>): Bounds {
        var b: Bounds? = null
        for (e in list) {
            val eb = Geo.boundsOf(e) ?: continue
            b = b?.union(eb) ?: eb
        }
        return b ?: error("empty")
    }

    private fun bruteForce(entities: List<CadEntity>, view: Bounds): Int {
        var n = 0
        for (e in entities) {
            val b = Geo.boundsOf(e) ?: continue
            if (b.maxX >= view.minX && b.minX <= view.maxX &&
                b.maxY >= view.minY && b.minY <= view.maxY
            ) n++
        }
        return n
    }

    @Test
    fun 查询结果与全表扫描一致() {
        val entities = buildDocument(20_000)
        val bounds = boundsOfAll(entities)
        val index = SpatialIndex(entities, bounds)
        val r = Random(7)
        repeat(50) {
            val w = bounds.maxX - bounds.minX
            val h = bounds.maxY - bounds.minY
            val cw = w * (0.02 + r.nextDouble() * 0.2)
            val ch = h * (0.02 + r.nextDouble() * 0.2)
            val x = bounds.minX + r.nextDouble() * (w - cw)
            val y = bounds.minY + r.nextDouble() * (h - ch)
            val view = Bounds(x, y, x + cw, y + ch)

            var fromIndex = 0
            index.forEachIn(view) { _, _ -> fromIndex++ }
            assertEquals("视口 $view 命中数不一致", bruteForce(entities, view), fromIndex)
        }
    }

    @Test
    fun 二十万实体视口查询应远快于全表扫描() {
        val entities = buildDocument(200_000)
        val bounds = boundsOfAll(entities)
        val index = SpatialIndex(entities, bounds)

        val w = bounds.maxX - bounds.minX
        val h = bounds.maxY - bounds.minY
        val r = Random(11)
        val views = ArrayList<Bounds>(200)
        repeat(200) {
            val cw = w * 0.08
            val ch = h * 0.08
            val x = bounds.minX + r.nextDouble() * (w - cw)
            val y = bounds.minY + r.nextDouble() * (h - ch)
            views.add(Bounds(x, y, x + cw, y + ch))
        }

        // 预热，避免 JIT 把第一次算进结果
        repeat(5) { views.take(10).forEach { bruteForce(entities, it) } }
        repeat(5) { views.take(10).forEach { v -> index.forEachIn(v) { _, _ -> } } }

        var sink = 0
        val t0 = System.nanoTime()
        for (v in views) sink += bruteForce(entities, v)
        val bruteMs = (System.nanoTime() - t0) / 1e6 / views.size

        val t1 = System.nanoTime()
        for (v in views) index.forEachIn(v) { _, _ -> sink++ }
        val indexMs = (System.nanoTime() - t1) / 1e6 / views.size

        println("=== 20 万实体，视口 8% 面积 ===")
        println("全表扫描  平均 %.2f ms/帧".format(bruteMs))
        println("空间索引  平均 %.2f ms/帧".format(indexMs))
        println("提速      %.1f× （sink=%d）".format(bruteMs / indexMs, sink))

        assertTrue("索引应至少快 5 倍", indexMs * 5 < bruteMs)
        assertTrue("索引单帧应低于 16ms", indexMs < 16.0)
    }

    @Test
    fun 超大包围盒走独立候选且查询完整并保持绘制顺序() {
        val entities = buildDocument(10_000, extent = 1_000.0)
        // 这个实体的 AABB 覆盖绝大多数网格；不应被重复塞入每个 CSR 单元。
        entities.add(LineEntity("0", Point2(-10_000.0, -10_000.0), Point2(10_000.0, 10_000.0)))
        val bounds = boundsOfAll(entities)
        val index = SpatialIndex(entities, bounds)
        val view = Bounds(490.0, 490.0, 510.0, 510.0)

        val order = IdentityHashMap<CadEntity, Int>()
        entities.forEachIndexed { i, entity -> order[entity] = i }
        val actual = ArrayList<Int>()
        index.forEachIn(view) { entity, _ -> actual.add(order[entity] ?: error("unknown entity")) }

        val expected = entities.mapIndexedNotNull { i, entity ->
            val b = Geo.boundsOf(entity) ?: return@mapIndexedNotNull null
            if (b.maxX >= view.minX && b.minX <= view.maxX &&
                b.maxY >= view.minY && b.minY <= view.maxY
            ) i else null
        }
        assertEquals(expected, actual)
        assertEquals(expected.toIntArray().toList(), index.indicesIn(view).toList())
    }
}
