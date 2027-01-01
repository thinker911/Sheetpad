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
 * v1.2.27/v1.2.28 大图 DXF 物化（B 方案）：
 *
 * 网页内核对两类实体支持不好，但 native 0.15 `dwg_write_dxf` 产物里数据完整：
 *  1. ACAD_TABLE 被读成空壳：每个表在 `100 AcDbBlockReference` 下带插入点与 `*T` 块名，
 *     表格线/文字几何完整保留在 BLOCKS 段。这里在表实体后补一条等价普通 INSERT。
 *  2. 老式 LEADER（AcDbLeader）在网页转换层被跳过（真机表现为“指引线没了”）。
 *     其折点就是 AcDbLeader 子类下连续的 10/20，这里补一条同图层/线型/颜色/空间归属的
 *     LWPOLYLINE，走网页已验证可用的多段线渲染路径。原 LEADER 保留（网页不支持时忽略，
 *     支持时与补出的折线重合，视觉上仅略深，不影响正确性）。
 *
 * 同时跳过 310 二进制组（表格内嵌二进制/代理图形，网页不渲染）。
 *
 * 纯文本流式改写，不把几百 MB DXF 读进内存；字节按 ISO-8859-1 逐字符往返，
 * 不破坏 UTF-8/GBK 中文（DXF 文本字节原样保留）。
 */
object DxfTableMaterializer {

    data class Stats(
        val tables: Int = 0,
        val inserts: Int = 0,
        val leaders: Int = 0,
        val polylines: Int = 0,
        val skippedBinaryPairs: Long = 0L,
        val inputBytes: Long = 0L,
        val outputBytes: Long = 0L
    )

    private const val TAG = "DxfTableMaterializer"

    fun materialize(src: File, dst: File): Stats {
        val part = File(dst.parentFile, dst.name + ".part")
        var tables = 0
        var inserts = 0
        var leaders = 0
        var polylines = 0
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

                // 通用实体属性（AcDbEntity / 空间归属 / 法向）
                var layer = "0"
                var linetype: String? = null
                var color: String? = null
                var lineweight: String? = null
                var linetypeScale: String? = null
                var paperSpace = false
                var owner: String? = null
                var nx = "0.0"
                var ny = "0.0"
                var nz = "1.0"

                // ACAD_TABLE -> INSERT 专有
                var blockName: String? = null
                var tx: String? = null
                var ty: String? = null
                var tz = "0.0"
                var rotation = "0.0"

                // LEADER -> LWPOLYLINE 专有
                val leaderPoints = ArrayList<Pair<String, String>>()
                var pendingLeaderX: String? = null
                var leaderElevation: String? = null

                fun writePair(code: String, value: String?) {
                    writer.write(code)
                    writer.write("\r\n")
                    if (value != null) writer.write(value)
                    writer.write("\r\n")
                }

                fun resetEntity() {
                    subclass = ""
                    layer = "0"
                    linetype = null
                    color = null
                    lineweight = null
                    linetypeScale = null
                    paperSpace = false
                    owner = null
                    nx = "0.0"
                    ny = "0.0"
                    nz = "1.0"
                    blockName = null
                    tx = null
                    ty = null
                    tz = "0.0"
                    rotation = "0.0"
                    leaderPoints.clear()
                    pendingLeaderX = null
                    leaderElevation = null
                }

                fun flushTableInsert() {
                    if (section != "ENTITIES") return
                    val name = blockName ?: return
                    val px = tx ?: return
                    val py = ty ?: return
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
                    writePair("30", tz)
                    writePair("50", rotation)
                    writePair("41", "1.0")
                    writePair("42", "1.0")
                    writePair("43", "1.0")
                    writePair("210", nx)
                    writePair("220", ny)
                    writePair("230", nz)
                }

                fun flushLeaderPolyline() {
                    if (section != "ENTITIES") return
                    if (leaderPoints.size < 2) return
                    polylines++
                    val handle = "7B" + String.format("%06X", polylines and 0xFFFFFF)
                    // 完整复制空间归属（67=1 图纸空间、330=所属 BTR），避免被归到模型空间。
                    writePair("0", "LWPOLYLINE")
                    writePair("5", handle)
                    owner?.let { writePair("330", it) }
                    writePair("100", "AcDbEntity")
                    if (paperSpace) writePair("67", "1")
                    writePair("8", layer.ifBlank { "0" })
                    linetype?.let { writePair("6", it) }
                    color?.let { writePair("62", it) }
                    lineweight?.let { writePair("370", it) }
                    // 48 实体线型比例：必须透传，否则在 $LTSCALE=50 的图上虚线间隔被放大，
                    // 视觉上变成彼此断开的稀疏线段。
                    linetypeScale?.let { writePair("48", it) }
                    writePair("100", "AcDbPolyline")
                    writePair("90", leaderPoints.size.toString())
                    // 70 bit7(128)=PLINEGEN：线型沿整条多段线连续生成，避免折点处相位重置断口。
                    writePair("70", "128")
                    leaderElevation?.let { writePair("38", it) }
                    leaderPoints.forEach { (px, py) ->
                        writePair("10", px)
                        writePair("20", py)
                    }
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
                        // 新实体/段控制开始前，收尾上一个实体并补等价基础图元。
                        if (entType == "ACAD_TABLE") {
                            tables++
                            runCatching { flushTableInsert() }
                                .onFailure { Log.w(TAG, "flush insert failed for table #$tables", it) }
                        } else if (entType == "LEADER") {
                            leaders++
                            runCatching { flushLeaderPolyline() }
                                .onFailure { Log.w(TAG, "flush polyline failed for leader #$leaders", it) }
                        }

                        lastZeroValue = value
                        if (value != "SECTION" && value != "ENDSEC" &&
                            value != "ENDTAB" && value != "EOF"
                        ) {
                            entType = value.uppercase()
                        } else {
                            entType = null
                        }
                        resetEntity()
                        writePair("0", valueLine)
                        continue
                    }

                    // 310 = 二进制数据组（值可能极长），网页渲染不需要，跳过这一对瘦身。
                    if (code == "310") {
                        skippedBinary++
                        continue
                    }

                    if (entType != null) {
                        if (code == "100") {
                            subclass = value
                        }

                        // 通用属性：首个 330 是实体所属 BTR；210/220/230 为法向。
                        when (code) {
                            "8" -> if (value.isNotBlank()) layer = value
                            "6" -> if (value.isNotBlank()) linetype = value
                            "62" -> color = value
                            "370" -> lineweight = value
                            "48" -> if (value.isNotBlank()) linetypeScale = value
                            "67" -> paperSpace = (value == "1")
                            "330" -> if (owner == null && value.isNotBlank()) owner = value
                            "210" -> nx = value
                            "220" -> ny = value
                            "230" -> nz = value
                        }

                        if (entType == "ACAD_TABLE" && subclass == "AcDbBlockReference") {
                            when (code) {
                                "2" -> blockName = value
                                "10" -> tx = value
                                "20" -> ty = value
                                "30" -> tz = value
                                "50" -> rotation = value
                            }
                        }

                        if (entType == "LEADER" && subclass == "AcDbLeader") {
                            when (code) {
                                "10" -> pendingLeaderX = value
                                "20" -> {
                                    val px = pendingLeaderX
                                    if (px != null) leaderPoints.add(Pair(px, value))
                                    pendingLeaderX = null
                                }
                                "30" -> if (leaderElevation == null) leaderElevation = value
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
            leaders = leaders,
            polylines = polylines,
            skippedBinaryPairs = skippedBinary,
            inputBytes = src.length(),
            outputBytes = dst.length()
        )
        Log.i(TAG, "materialized: $stats")
        return stats
    }
}
