package com.sheetpad.app

import com.sheetpad.app.data.FileKind
import com.sheetpad.app.data.FileKinds
import com.sheetpad.app.data.formatSize
import com.sheetpad.app.data.formatTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LibraryLogicTest {

    @Test
    fun 按扩展名分类() {
        assertEquals(FileKind.CAD, FileKinds.of("dwg"))
        assertEquals(FileKind.CAD, FileKinds.of("DXF"))
        assertEquals(FileKind.PDF, FileKinds.of("pdf"))
        assertEquals(FileKind.ZIP, FileKinds.of("zip"))
        assertEquals(FileKind.ZIP, FileKinds.of("rar"))
        assertEquals(FileKind.ZIP, FileKinds.of("7z"))
        assertEquals(null, FileKinds.of("jpg"))
        assertEquals(null, FileKinds.of(""))
    }

    @Test
    fun 选择器白名单不含通配() {
        assertFalse(FileKinds.PICKER_MIME.contains("*/*"))
        assertTrue(FileKinds.PICKER_MIME.contains("application/pdf"))
        assertTrue(FileKinds.PICKER_MIME.contains("image/vnd.dwg"))
        assertTrue(FileKinds.PICKER_MIME.contains("application/x-7z-compressed"))
    }

    @Test
    fun 文件大小写法() {
        assertEquals("860 KB", formatSize(880_640))
        assertEquals("4.2 MB", formatSize((4.2 * 1024 * 1024).toLong()))
        assertEquals("999 B", formatSize(999))
    }

    @Test
    fun 时间显示为绝对日期() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 1, 0, 0)
        }.timeInMillis
        val yesterdayLate = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 23, 50, 0)
        }.timeInMillis

        assertEquals("2026-12-21", formatTime(today, today))
        assertEquals("2026-12-20", formatTime(yesterdayLate, today))
    }
}
