package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.InsertEntity
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * 宿主机诊断：拿一张真实的大图纸，报出解析耗时、图元数、图层数、块与布局、内存占用。
 *
 * 平时不跑（没有 -Dcad.diagnostic.dxf 就 assume 跳过），
 * 排查"大图打不开 / 显示不全"这类问题时用：
 *
 * ```
 * ./gradlew :libs:cadcore:testDebugUnitTest --tests '*DxfDiagnosticTest*' \
 *   -Dcad.diagnostic.dxf=/path/to/xxx.dxf --no-daemon
 * ```
 *
 * 输出在 build/test-results/testDebugUnitTest 下的 xml 报告里（system-out 节点），控制台不打印。
 */
class DxfDiagnosticTest {

    @Test
    fun reportLargeDrawing() {
        val path = System.getProperty("cad.diagnostic.dxf")
        assumeTrue("未指定 -Dcad.diagnostic.dxf，跳过", !path.isNullOrBlank())
        val file = File(path!!)
        assumeTrue("文件不存在：$path", file.isFile)

        val rt = Runtime.getRuntime()
        var progress = 0
        val reader = DxfReader()
        reader.onProgress = { progress = it }

        val t0 = System.currentTimeMillis()
        val doc = reader.readFile(file)
        val ms = System.currentTimeMillis() - t0

        val byType = doc.entities.groupingBy { it::class.simpleName ?: "?" }.eachCount()
            .entries.sortedByDescending { it.value }

        val blocks = doc.blocks
        val biggest = blocks.values.sortedByDescending { it.entities.size }.take(8)
            .map { "${it.name}=${it.entities.size}" }

        println("=== 诊断 ${file.name} ${file.length() / 1024 / 1024} MB ===")
        println("解析耗时 $ms ms，进度停在 $progress%")
        println("顶层图元 ${doc.entities.size}，图层 ${doc.layers.size}，已解析块 ${blocks.size} 个")
        println("按类型：$byType")
        println("布局：${doc.layouts.map { "${it.name}(${it.entityCount})" }}")
        println("文字样式 ${doc.textStyles.size} 个：${doc.textStyles.values.map { "${it.name} -> ${it.fontFile}" + if (it.bigFontFile.isNotBlank()) " + ${it.bigFontFile}" else "" }}")
        val usedStyles = doc.entities.filterIsInstance<com.hongqi.cadtouch.model.TextEntity>()
            .map { it.styleName.uppercase() }.toSet()
        val missingStyles = usedStyles - doc.textStyles.keys
        println("文字实体样式引用：${usedStyles.size} 种；STYLE 表未定义：${missingStyles.take(20)}")
        println("包围盒：${doc.contentBounds()}")
        println("模型空间子集 ${doc.modelMask?.count { it } ?: -1} 个（-1 表示未按布局遮罩）")
        println("块内图元合计 ${blocks.values.sumOf { it.entities.size }}")
        println("最大的 8 个块：$biggest")
        val missing = doc.entities.filterIsInstance<InsertEntity>()
            .map { it.blockName.uppercase() }
            .filter { it !in blocks }
            .distinct()
        println("缺块的块参照 ${missing.size} 个：${missing.take(8)}")
        run {
            val acc = HashMap<String, DoubleArray>()
            for (e in doc.entities) {
                val b = com.hongqi.cadtouch.model.Geo.boundsOf(e) ?: continue
                val k = e::class.simpleName ?: "?"
                val a = acc.getOrPut(k) { doubleArrayOf(b.minX, b.minY, b.maxX, b.maxY) }
                a[0] = minOf(a[0], b.minX); a[1] = minOf(a[1], b.minY)
                a[2] = maxOf(a[2], b.maxX); a[3] = maxOf(a[3], b.maxY)
            }
            doc.entities.filterIsInstance<InsertEntity>()
                .sortedByDescending { (it.bounds?.let { b -> (b.maxX - b.minX) } ?: 0.0) }
                .take(6).forEach {
                    println("  INS ${it.blockName} pos=${it.position} s=${it.scaleX} b=${it.bounds}")
                }
            println("按类型的包围盒：")
            acc.entries.sortedByDescending { it.value[2] - it.value[0] }.forEach {
                println("  ${it.key} ${it.value.toList()}")
            }
        }
        for (lay in doc.layouts) {
            val list = ArrayList<com.hongqi.cadtouch.model.CadEntity>()
            lay.entityIndices?.forEach { idx -> doc.entities.getOrNull(idx)?.let { list.add(it) } }
            val byT = list.groupingBy { it::class.simpleName ?: "?" }.eachCount()
                .entries.sortedByDescending { it.value }
            var b: com.hongqi.cadtouch.model.Bounds? = null
            for (e in list) {
                val eb = com.hongqi.cadtouch.model.Geo.boundsOf(e) ?: continue
                b = b?.union(eb) ?: eb
            }
            println("布局[${lay.name}] ${list.size} 个 $byT")
            println("   包围盒 $b")
        }
        val warnings = reader.collectedWarnings()
        println("警告 ${warnings.size} 条：${warnings.take(8)}")
        println(
            "内存 used=${(rt.totalMemory() - rt.freeMemory()) / 1024 / 1024} MB" +
                " max=${rt.maxMemory() / 1024 / 1024} MB"
        )
    }
}
