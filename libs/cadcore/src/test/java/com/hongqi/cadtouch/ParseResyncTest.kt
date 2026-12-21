package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.CadBinary
import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.CadLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.TextEntity

/**
 * 真实施工图里 MTEXT 内容会带裸换行，老实现按"码/值固定成对"取数，一遇到这种行就整份错位。
 * 这个用例保证：杂行之后仍能继续解析。
 */
class ParseResyncTest {

    @Test
    fun resumeAfterJunkLine() {
        val dxf = """
            0
            SECTION
            2
            ENTITIES
            0
            MTEXT
            8
            0
            1
            hello
            world
            0
            LINE
            8
            0
            10
            1.5
            20
            2.5
            11
            101.5
            21
            102.5
            0
            ENDSEC
            0
            EOF
        """.trimIndent()

        val doc = DxfReader().readText(dxf)
        val lines = doc.entities.filterIsInstance<LineEntity>()
        assertEquals(1, lines.size)
        assertEquals(1.5, lines[0].start.x, 1e-6)
        assertEquals(102.5, lines[0].end.y, 1e-6)
    }

    /** 缓存二进制：写出去再读回来，图层、坐标、中文文本都要一模一样 */
    @Test
    fun binaryRoundTrip() {
        val doc = com.hongqi.cadtouch.model.CadDocument()
        doc.layers["墙体"] = CadLayer("墙体", colorAci = 3, lineWeight = 0.35f)
        doc.layers["标注"] = CadLayer("标注", colorAci = 2, visible = false)
        doc.entities.add(LineEntity("墙体", Point2(1.0, 2.0), Point2(3.0, 4.0), 5))
        doc.entities.add(TextEntity("标注", Point2(7.0, 8.0), 250.0, "剖面 A-A", 30.0))
        doc.units = 4
        doc.sourceFormat = "DWG"

        val tmp = File.createTempFile("spb", ".bin")
        try {
            CadBinary.write(doc, tmp)
            val back = CadBinary.read(tmp)
            assertTrue(back != null)
            back!!
            assertEquals(4, back.units)
            assertEquals("DWG", back.sourceFormat)
            assertEquals(doc.layers.size, back.layers.size)
            assertEquals(3, back.layers["墙体"]!!.colorAci)
            assertTrue(!back.layers["标注"]!!.visible)
            assertEquals(doc.entities.size, back.entities.size)
            val line = back.entities[0] as LineEntity
            assertEquals(3.0, line.end.x, 1e-9)
            assertEquals(5, line.colorAci)
            val text = back.entities[1] as TextEntity
            assertEquals("剖面 A-A", text.text)
            assertEquals(30.0, text.rotation, 1e-9)
        } finally {
            tmp.delete()
        }
    }
}
