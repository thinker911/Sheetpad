package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.TextEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextStyleParseTest {
    @Test
    fun preservesStyleFontAndBigFontReferences() {
        val dxf = """
0
SECTION
2
TABLES
0
TABLE
2
STYLE
0
STYLE
2
ARCH
70
0
40
0
41
1
50
0
71
0
42
2.5
3
jzfz_ena.shx
4
gbcbig.shx
0
ENDTAB
0
ENDSEC
0
SECTION
2
ENTITIES
0
TEXT
8
NOTES
10
10
20
20
40
2.5
1
中文注释
7
ARCH
0
ENDSEC
0
EOF
""".trimIndent()

        val doc = DxfReader().readText(dxf)
        val style = doc.textStyles["ARCH"]
        assertTrue("STYLE table record should be retained", style != null)
        assertEquals("jzfz_ena.shx", style?.fontFile)
        assertEquals("gbcbig.shx", style?.bigFontFile)

        val text = doc.entities.filterIsInstance<TextEntity>().single()
        assertEquals("ARCH", text.styleName)
    }
}
