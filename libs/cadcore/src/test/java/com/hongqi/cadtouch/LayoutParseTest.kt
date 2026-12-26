package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.ViewportEntity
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
    fun viewportTransformUsesWcsTargetDcsCenterAndTwist() {
        val viewport = ViewportEntity(
            layer = "0",
            center = Point2(50.0, 60.0),
            width = 20.0,
            height = 10.0,
            viewCenter = Point2(5.0, 7.0),
            viewHeight = 50.0,
            rotationRad = Math.PI / 2.0,
            viewTarget = Point2(1000.0, 2000.0)
        )
        val transform = viewport.modelToPaperTransform()

        // WCS target maps to viewport center minus the DCS center offset.
        val mappedTarget = transform.apply(viewport.viewTarget)
        assertEquals(49.0, mappedTarget.x, 1e-9)
        assertEquals(58.6, mappedTarget.y, 1e-9)

        // A one-unit WCS +X vector is rotated +90 degrees and scaled by 0.2.
        val mappedNext = transform.apply(Point2(1001.0, 2000.0))
        assertEquals(49.0, mappedNext.x, 1e-9)
        assertEquals(58.8, mappedNext.y, 1e-9)
    }


    @Test
    fun viewportParserPreservesWcsTargetAndDcsCenter() {
        val dxf = """
            0
            SECTION
            2
            ENTITIES
            0
            VIEWPORT
            8
            0
            10
            50
            20
            60
            40
            10
            41
            20
            69
            2
            12
            5
            22
            7
            45
            50
            51
            90
            17
            1000
            27
            2000
            0
            ENDSEC
            0
            EOF
        """.trimIndent()
        val viewport = DxfReader().readText(dxf, "viewport.dxf")
            .entities.filterIsInstance<ViewportEntity>().single()
        assertEquals(1000.0, viewport.viewTarget.x, 1e-9)
        assertEquals(2000.0, viewport.viewTarget.y, 1e-9)
        assertEquals(5.0, viewport.viewCenter.x, 1e-9)
        assertEquals(7.0, viewport.viewCenter.y, 1e-9)
        assertEquals(Math.PI / 2.0, viewport.rotationRad, 1e-9)
    }

    @Test
    fun paperSpaceGoesToNamedLayout() {
        val doc = DxfReader().readText(dxf, "layout.dxf")
        // 模型空间 + LayoutA
        assertEquals(2, doc.layouts.size)
        assertTrue(doc.layouts[0].isModel)
        assertEquals("LayoutA", doc.layouts[1].name)

        // v1.0.32：模型空间画全部（纸面图元也画），否则整张图纸面化的图会显示成空白
        doc.applyLayout(null)
        assertTrue(doc.isAllowed(0))
        assertTrue(doc.isAllowed(1))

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

    /**
     * v1.0.12：LibreDWG 转出的 DXF 常常不写 67=1，只靠实体 owner（330）归属。
     * 这份用例里纸面实体没有 67，必须照样归到 LayoutA，模型空间不能把它画进来。
     */
    @Test
    fun ownerAloneAssignsLayoutWithoutFlag67() {
        val noFlag = """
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
            CIRCLE
            8
            PAPER
            330
            AB
            10
            100.0
            20
            100.0
            40
            5.0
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
            AcDbLayout
            1
            LayoutA
            330
            AB
            0
            ENDSEC
            0
            EOF
        """.trimIndent()
        val doc = DxfReader().readText(noFlag, "owner.dxf")
        assertEquals(2, doc.layouts.size)
        assertEquals("LayoutA", doc.layouts[1].name)
        assertEquals(1, doc.layouts[1].entityCount)
        doc.applyLayout(null)
        assertTrue(doc.isAllowed(0))
        assertTrue(doc.isAllowed(1))
        doc.applyLayout("LayoutA")
        assertFalse(doc.isAllowed(0))
        assertTrue(doc.isAllowed(1))
    }

    /** 只有 *Paper_Space 块记录、没有 LAYOUT 名时，退化成一条「布局」而不是糊回模型空间 */
    @Test
    fun paperOwnerWithoutLayoutFallsBack() {
        val blockRecord = """
            0
            SECTION
            2
            TABLES
            0
            TABLE
            2
            BLOCK_RECORD
            0
            BLOCK_RECORD
            5
            AB
            2
            *Paper_Space0
            0
            ENDTAB
            0
            ENDSEC
        """.trimIndent()
        val body = """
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
            1.0
            21
            1.0
            0
            LINE
            8
            PAPER
            330
            AB
            10
            5.0
            20
            5.0
            11
            6.0
            21
            6.0
            0
            ENDSEC
            0
            EOF
        """.trimIndent()
        val doc = DxfReader().readText(blockRecord + "\n" + body, "paper.dxf")
        assertEquals(2, doc.layouts.size)
        assertEquals("布局", doc.layouts[1].name)
        assertEquals(1, doc.layouts[1].entityCount)
    }
}
