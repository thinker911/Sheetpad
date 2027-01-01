package com.sheetpad.app.viewer

import android.util.Log
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/**
 * v1.2.27 表格修复（B 方案）：
 *
 * 网页内核（mlight/libredwg-web 的 JS 绑定）把 ACAD_TABLE 读成空壳：没有行列、
 * 也不展开它背后的匿名 *T 块。但 native 0.15 `dwg_write_dxf` 产物里数据是完整的——
 * 每个 ACAD_TABLE 实体在 `100 AcDbBlockReference` 子类下带：
 *   10/20/30 插入点、210/220/230 法向、2 块名（如 *T514），
 * 而 *T 块的 LINE/MTEXT 几何完整保留在 BLOCKS 段。
 *
 * 这里做一次纯文本流式改写（不把几百 MB DXF 读进内存）：
 *  1. 跳过 310 二进制组（表格内嵌二进制/代理图形，网页不渲染，且是体积主要来源）；
 *  2. 在 ENTITIES 段每个 ACAD_TABLE 之后追加一条等价的普通 INSERT，
 *     引用同一个 *T 块并使用原插入点/图层/法向，走网页已验证可用的块引用渲染路径。
 *
 * 字节按 ISO-8859-1 逐字符往返，不破坏 UTF-8/GBK 中文（DXF 文本字节原样保留）。
 */
object DxfTableMaterializer {

    data class Stats(
        val tables: Int = 0,
        val inserts: Int = 0,
        val skippedBinaryPairs: Long = 0L,
        val inputBytes: Long = 0L,
        val outputBytes: Long = 0L
    )

    private const val TAG = "DxfTableMaterializer"

    fun materialize(src: File, dst: File): Stats {
        val part = File(dst.parentFile, dst.name + ".part")
        var tables = 0
        var inserts = 0
        var skippedBinary = 0L

        BufferedReader(
            InputStreamReader(FileInputStream(src), StandardCharsets.ISO_8859_1),
            1 shl 20
        ).use { reader ->
            BufferedWriter(
                OutputStreamWriter(FileOutputStream(part), StandardCharsets.ISO_8859_1),
                1 shl 20
            ).use { writer ->

                var section = ""
                var lastZeroValue = ""

                // 当前实体收集状态
                var entType: String? = null
                var subclass = ""
                var layer = "0"
                var blockName: String? = null
                var x: String? = null
                var y: String? = null
                var z = "0.0"
                var nx = "0.0"
                var ny = "0.0"
                var nz = "1.0"
                var rotation = "0.0"
                var tableCount = 0

                fun writePair(code: String, value: String?) {
                    writer.write(code)
                    writer.write("\r\n")
                    if (value != null) writer.write(value)
                    writer.write("\r\n")
                }

                fun resetEntity() {
                    subclass = ""
                    layer = "0"
                    blockName = null
                    x = null
                    y = null
                    z = "0.0"
                    nx = "0.0"
                    ny = "0.0"
                    nz = "1.0"
                    rotation = "0.0"
                }

                fun flushTableInsert() {
                    if (section != "ENTITIES") return
                    val name = blockName ?: return
                    val px = x ?: return
                    val py = y ?: return
                    inserts++
                    val handle = "7A" + String.format("%06X", inserts and 0xFFFFFF)
                    // 最小合法 INSERT：AcDbEntity(8 图层) + AcDbBlockReference(2 块名 + 变换)。
                    writePair("0", "INSERT")
                    writePair("5", handle)
                    writePair("100", "AcDbEntity")
                    writePair("8", layer.ifBlank { "0" })
                    writePair("100", "AcDbBlockReference")
                    writePair("66", "0")
                    writePair("2", name)
                    writePair("10", px)
                    writePair("20", py)
                    writePair("30", z)
                    writePair("50", rotation)
                    writePair("41", "1.0")
                    writePair("42", "1.0")
                    writePair("43", "1.0")
                    writePair("210", nx)
                    writePair("220", ny)
                    writePair("230", nz)
                }

                while (true) {
                    val codeLine = reader.readLine() ?: break
                    val valueLine = reader.readLine() ?: ""
                    val code = codeLine.trim()
                    val value = valueLine.trim()

                    // 段名跟踪：0/SECTION 后的 2/<NAME>
                    if (code == "2" && lastZeroValue == "SECTION") {
                        section = value.uppercase()
                    }

                    if (code == "0") {
                        // 新实体/段控制开始前，收尾上一个表并补 INSERT。
                        if (entType == "ACAD_TABLE") {
                            tables++
                            tableCount++
                            runCatching { flushTableInsert() }
                                .onFailure { Log.w(TAG, "flush insert failed for table #$tableCount", it) }
                        }

                        lastZeroValue = value
                        if (value != "SECTION" && value != "ENDSEC" &&
                            value != "ENDTAB" && value != "EOF"
                        ) {
                            entType = value.uppercase()
                        } else {
                            entType = null
                        }
                        subclass = ""
                        resetEntity()
                        writePair("0", valueLine)
                        continue
                    }

                    // 310 = 二进制数据组（值可能极长），网页渲染不需要，跳过这一对瘦身。
                    if (code == "310") {
                        skippedBinary++
                        continue
                    }

                    if (entType == "ACAD_TABLE") {
                        if (code == "100") {
                            subclass = value
                        } else {
                            when (code) {
                                "8" -> if (value.isNotBlank()) layer = valueLine
                                "50" -> if (subclass == "AcDbBlockReference") rotation = valueLine
                            }
                            if (subclass == "AcDbBlockReference") {
                                when (code) {
                                    "2" -> blockName = valueLine.trim()
                                    "10" -> x = valueLine
                                    "20" -> y = valueLine
                                    "30" -> z = valueLine
                                    "210" -> nx = valueLine
                                    "220" -> ny = valueLine
                                    "230" -> nz = valueLine
                                }
                            }
                        }
                    }

                    writePair(codeLine.trim(), valueLine)
                }
                writer.flush()
            }
        }

        if (!part.renameTo(dst)) {
            part.copyTo(dst, overwrite = true)
            part.delete()
        }
        val stats = Stats(
            tables = tables,
            inserts = inserts,
            skippedBinaryPairs = skippedBinary,
            inputBytes = src.length(),
            outputBytes = dst.length()
        )
        Log.i(TAG, "materialized: $stats")
        return stats
    }
}
