package com.hongqi.cadtouch

import com.hongqi.cadtouch.io.DxfReader
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * 临时探针：把"某一页里的图元到底归到了模型还是纸面"数清楚。
 * 用法：
 * ./gradlew :libs:cadcore:testDebugUnitTest --tests '*PageProbeTest*' \
 *   -Dcad.probe.dxf=/path/out-20m.dxf --no-daemon
 */
class PageProbeTest {

    @Test
    fun probePage() {
        val path = System.getProperty("cad.probe.dxf")
        assumeTrue("未指定 -Dcad.probe.dxf", !path.isNullOrBlank())
        val doc = DxfReader().readFile(File(path!!))

        println("== layouts ==")
        doc.layouts.forEach { println("  ${it.name} model=${it.isModel} n=${it.entityIndices?.size ?: 0}") }
        val m0 = doc.modelMask
        val mask: BooleanArray = m0 ?: BooleanArray(doc.entities.size) { true }
        println("modelMask true = ${mask.count { it }}  total=${doc.entities.size}  hasMask=${m0 != null}")

        // 第一页纸带：y in (-5300,-5000), x in (-1000,6500)
        val bandIdx = ArrayList<Int>()
        doc.entities.forEachIndexed { i, e ->
            val c = when (e) {
                is LineEntity -> e.start
                is TextEntity -> e.position
                is InsertEntity -> e.position
                is PolylineEntity -> e.points.firstOrNull()
                else -> null
            } ?: return@forEachIndexed
            if (c.y > -5300 && c.y < -5000 && c.x > -1000 && c.x < 6500) bandIdx.add(i)
        }
        val inModel = bandIdx.count { mask.getOrElse(it) { false } }
        println("band(y -5300..-5000) n=${bandIdx.size} inModel=$inModel inPaper=${bandIdx.size - inModel}")
        val byType = bandIdx.groupingBy { doc.entities[it]::class.simpleName ?: "?" }.eachCount()
        println("band byType=$byType")

        println("== band text sample ==")
        bandIdx.map { doc.entities[it] }.filterIsInstance<TextEntity>().take(6).forEach {
            println("  h=${"%.2f".format(it.height)} box=${"%.1f".format(it.boxWidth)} txt=${it.text.take(40).replace("\n", "\\n")}")
        }
        println("== band inserts ==")
        bandIdx.map { doc.entities[it] }.filterIsInstance<InsertEntity>().take(12).forEach {
            val b = doc.block(it.blockName)
            println("  ${it.blockName} def=${b?.entities?.size ?: -1} at=(${"%.0f".format(it.position.x)},${"%.0f".format(it.position.y)})")
        }
    }
}
