package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 布局（v1.0.11）：模型空间与图纸空间要能分开看。
 *
 * 两个约定靠这组用例兜住：
 * 1. 带 67=1 的实体归图纸空间，同一份 DXF 里若只有它，模型空间就应该是空的；
 * 2. OBJECTS 里的 LAYOUT 名要跟实体 owner 句柄（330）对上，否则只能退化成一条「布局」。
 */
class LayoutParseTest {

    private val dxf = """
        0
        SECTION
        2
        ENTITIES
        0
        LINE
        8
        0
        10
        0.0
        20
        0.0
        11
        10.0
        21
        10.0
        0
        LINE
        8
        PAPER
        67
        1
        330
        AB
        10
        100.0
        20
        100.0
        11
        120.0
        21
        120.0
        0
        ENDSEC
        0
        SECTION
        2
        OBJECTS
        0
        LAYOUT
        5
        1F
        330
        AA
        100
        AcDbPlotSettings
        1
        LayoutA
        100
        AcDbLayout
        330
        AB
        71
        1
        0
        ENDSEC
        0
        EOF
    """.trimIndent()

    @Test
    fun paperSpaceGoesToNamedLayout() {
        val doc = DxfReader().readText(dxf, "layout.dxf")
        // 模型空间 + LayoutA
        assertEquals(2, doc.layouts.size)
        assertTrue(doc.layouts[0].isModel)
        assertEquals("LayoutA", doc.layouts[1].name)

        // 模型空间只剩那条非图纸空间实体的线
        doc.applyLayout(null)
        assertTrue(doc.isAllowed(0))
        assertFalse(doc.isAllowed(1))

        // 切到 LayoutA 只剩图框那条
        doc.applyLayout("LayoutA")
        assertFalse(doc.isAllowed(0))
        assertTrue(doc.isAllowed(1))
    }

    @Test
    fun paperSpaceWithoutLayoutNameFallsBack() {
        val noObjects = dxf.substringBefore("0\nSECTION\n2\nOBJECTS").trimEnd() + "\n0\nEOF\n"
        val doc = DxfReader().readText(noObjects, "plain.dxf")
        assertEquals(2, doc.layouts.size)
        assertEquals("布局", doc.layouts[1].name)
        assertEquals(1, doc.layouts[1].entityCount)
    }

    @Test
    fun noPaperSpaceKeepsModelOnly() {
        val plain = """
            0
            SECTION
            2
            ENTITIES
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
            ENDSEC
            0
            EOF
        """.trimIndent()
        val doc = DxfReader().readText(plain, "plain.dxf")
        assertEquals(1, doc.layouts.size)
        assertTrue(doc.layouts[0].isModel)
        doc.applyLayout(null)
        assertTrue(doc.isAllowed(0))
    }
}
