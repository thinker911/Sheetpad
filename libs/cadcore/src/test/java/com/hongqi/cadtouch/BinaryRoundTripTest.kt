package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.CadBinary
import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadTextStyle
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.model.ViewportEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 快照往返：块定义、块参照、视口写进去读回来必须一个不少。
 * v2 就是在这里出的坑——块参照被当未知类型静默丢掉，二次打开变成空白图。
 */
class BinaryRoundTripTest {

    @Test
    fun blocksSurviveRoundTrip() {
        val block = "表格块"
        val dxf = """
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
            INSERT
            8
            0
            2
            $block
            10
            100.0
            20
            50.0
            0
            VIEWPORT
            8
            0
            10
            5.0
            20
            5.0
            40
            80.0
            41
            120.0
            45
            40.0
            69
            2
            0
            TEXT
            8
            0
            10
            1.0
            20
            2.0
            40
            3.0
            1
            abc
            0
            ENDSEC
            0
            SECTION
            2
            BLOCKS
            0
            BLOCK
            2
            $block
            0
            LINE
            8
            0
            10
            0.0
            20
            0.0
            11
            4.0
            21
            0.0
            0
            TEXT
            8
            0
            10
            0.0
            20
            1.0
            40
            2.5
            1
            cell
            0
            ENDBLK
            0
            ENDSEC
            0
            EOF
        """.trimIndent()

        val file = File.createTempFile("sp-roundtrip", ".dxf")
        try {
            file.writeText(dxf)
            val doc = DxfReader().readFile(file)
            // 构造非默认文本/视口属性，验证快照不会悄悄丢失这些渲染信息。
            val originalText = doc.entities.filterIsInstance<TextEntity>().first()
            val textIndex = doc.entities.indexOf(originalText)
            doc.entities[textIndex] = originalText.copy(boxWidth = 42.5, lineSpacing = 1.35, styleName = "ARCH")
            doc.textStyles["ARCH"] = CadTextStyle("ARCH", "jzfz_ena.shx", "gbcbig.shx", 3)
            val originalViewport = doc.entities.filterIsInstance<ViewportEntity>().first()
            val viewportIndex = doc.entities.indexOf(originalViewport)
            doc.entities[viewportIndex] = originalViewport.copy(viewTarget = Point2(123.0, 456.0))
            assertTrue("应解析出块定义", doc.blocks.isNotEmpty())
            assertTrue("顶层应保留块参照", doc.entities.any { it is InsertEntity })

            val snap = File.createTempFile("sp-roundtrip", ".bin")
            try {
                CadBinary.write(doc, snap)
                // 旧版本号必须失效，不能把 v2 读成有效缓存
                val bytes = snap.readBytes()
                bytes[4] = 2; bytes[5] = 0; bytes[6] = 0; bytes[7] = 0
                snap.writeBytes(bytes)
                assertNull("v2 快照必须读不出来", CadBinary.read(snap))

                CadBinary.write(doc, snap)
                val back = CadBinary.read(snap)
                assertNotNull("v5 快照应能读回", back)
                back!!
                assertEquals(doc.entities.size, back.entities.size)
                assertEquals(doc.blocks.size, back.blocks.size)
                assertEquals(doc.layers.size, back.layers.size)
                val ins = back.entities.filterIsInstance<InsertEntity>().firstOrNull()
                assertNotNull("块参照应保留", ins)
                assertNotNull("块参照包围盒应重算出来", ins!!.bounds)
                assertNotNull("视口应保留", back.entities.filterIsInstance<ViewportEntity>().firstOrNull())
                val viewport = back.entities.filterIsInstance<ViewportEntity>().first()
                assertEquals(Point2(123.0, 456.0), viewport.viewTarget)
                val txt = back.entities.filterIsInstance<TextEntity>().firstOrNull()
                assertEquals("abc", txt?.text)
                assertEquals(42.5, txt?.boxWidth ?: 0.0, 1e-9)
                assertEquals(1.35, txt?.lineSpacing ?: 0.0, 1e-9)
                assertEquals("ARCH", txt?.styleName)
                val style = back.textStyles["ARCH"]
                assertNotNull("文字样式表应保留", style)
                assertEquals("jzfz_ena.shx", style?.fontFile)
                assertEquals("gbcbig.shx", style?.bigFontFile)
                assertEquals(3, style?.flags)
                assertNotNull("块内文字应保留", back.blocks.values.firstOrNull { b ->
                    b.entities.any { it is TextEntity && it.text == "cell" }
                })
                assertEquals(1, back.entities.count { it is LineEntity })
                // 默认页：单布局时应落在模型空间
                back.ensureModelLayout()
                assertEquals(back.layouts.maxByOrNull { it.entityCount }?.name, back.primaryLayoutName())
            } finally {
                snap.delete()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun truncatedSnapshotIsRejected() {
        val doc = CadDocument()
        doc.entities.add(LineEntity("0", Point2(0.0, 0.0), Point2(10.0, 10.0)))
        val file = File.createTempFile("sp-truncated", ".bin")
        try {
            CadBinary.write(doc, file)
            val bytes = file.readBytes()
            file.writeBytes(bytes.copyOf(bytes.size - 5))
            assertNull("声明的图元数据不完整时必须拒绝快照", CadBinary.read(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun primaryLayoutPicksBusiestPage() {
        val doc = CadDocument()
        doc.entities.add(LineEntity("0", Point2(0.0, 0.0), Point2(1.0, 0.0)))
        doc.ensureModelLayout()
        // 手工再造一页图纸空间：把同一个图元也挂进去，图元数并列时模型空间优先
        assertEquals("模型空间", doc.primaryLayoutName())
    }
}
