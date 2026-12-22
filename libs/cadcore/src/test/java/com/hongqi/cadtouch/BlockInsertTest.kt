package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.Affine
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.ViewportEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 块参照（v1.0.13）：块定义按引用画，不再展开进顶层列表。
 *
 * 这组用例兜住四件事：
 * 1. INSERT 只产一条 `InsertEntity`，块定义收进 `document.blocks`；
 * 2. 块参照的包围盒 = 块内包围盒经矩阵变换后的结果（缩放 + 平移）；
 * 3. 没人引用的块定义不留在内存里（那张 37MB 图有 2615 个块定义，只有 496 个真被用到）；
 * 4. 找不得到的块名不能崩，只是不画。
 */
class BlockInsertTest {

    private fun dxf(body: String) = """
        0
        SECTION
        2
        BLOCKS
        0
        BLOCK
        2
        LAMP
        10
        0.0
        20
        0.0
        0
        LINE
        8
        0
        10
        0.0
        20
        0.0
        11
        2.0
        21
        0.0
        0
        ENDBLK
        0
        BLOCK
        2
        NEVERUSED
        10
        0.0
        20
        0.0
        0
        LINE
        8
        0
        10
        0.0
        20
        0.0
        11
        5.0
        21
        5.0
        0
        ENDBLK
        0
        ENDSEC
        0
        SECTION
        2
        ENTITIES
        $body
        0
        ENDSEC
    """.trimIndent()

    @Test
    fun insertKeepsBlockAsReference() {
        val doc = DxfReader().readText(
            dxf(
                """
                0
                INSERT
                8
                0
                2
                LAMP
                10
                100.0
                20
                50.0
                41
                2.0
                42
                2.0
                0
                INSERT
                8
                0
                2
                MISSING
                10
                0.0
                20
                0.0
                """.trimIndent()
            )
        )

        val inserts = doc.entities.filterIsInstance<InsertEntity>()
        assertEquals(2, inserts.size)

        // 块定义按引用保留，没被引用的 NEVERUSED 丢掉
        assertTrue(doc.blocks.containsKey("LAMP"))
        assertNull(doc.block("NEVERUSED"))

        val lamp = inserts.first { it.blockName.equals("LAMP", true) }
        val b = lamp.bounds
        assertNotNull(b)
        // 块内 (0,0)-(2,0)，放大 2 倍再挪到 (100,50)
        assertEquals(100.0, b!!.minX, 1e-6)
        assertEquals(50.0, b.minY, 1e-6)
        assertEquals(104.0, b.maxX, 1e-6)
        assertEquals(50.0, b.maxY, 1e-6)

        // 缺块的参照照样留着（画的时候跳过即可），但不能影响别的块
        assertNotNull(inserts.firstOrNull { it.blockName.equals("MISSING", true) })
    }

    @Test
    fun affineInsertMatchesManualMath() {
        // 放在 (10,20)，x 放大 2、y 放大 3，顺时针/逆时针 90°
        val m = Affine.insert(Point2(10.0, 20.0), 2.0, 3.0, Math.PI / 2)
        val p = m.apply(Point2(1.0, 0.0))
        // 块内 (1,0) 先按 sx=2 放大到 2，再逆时针转 90° 指向 +Y ⇒ 相对基点是 (0,2)

        assertTrue(abs(p.x - 10.0) < 1e-9)
        assertTrue(abs(p.y - 22.0) < 1e-9)

        // 逆变换要能回原点
        val back = m.inverse()!!.apply(p)
        assertTrue(abs(back.x - 1.0) < 1e-9)
        assertTrue(abs(back.y) < 1e-9)
    }

    @Test
    fun viewportProjectsModelByViewHeight() {
        val doc = DxfReader().readText(
            dxf(
                """
                0
                VIEWPORT
                8
                0
                10
                140.0
                20
                90.0
                40
                60.0
                41
                200.0
                12
                1000.0
                22
                2000.0
                45
                100.0
                """.trimIndent()
            )
        )
        val vp = doc.entities.filterIsInstance<ViewportEntity>().single()
        // 幅面高 60 / 视图高 100 → 1:0.6
        assertEquals(0.6, vp.viewScale, 1e-9)
        val box = vp.boundsBox()

        assertEquals(140.0, box.center.x, 1e-9)
        assertEquals(90.0, box.center.y, 1e-9)
        assertNotNull(Geo.boundsOf(vp))
    }
}
