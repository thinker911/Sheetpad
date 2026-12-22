package com.hongqi.cadtouch.io

import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.ViewportEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import java.io.File
import java.io.Writer
import java.util.Locale

/**
 * DXF 写出器：输出 AC1021（AutoCAD 2007，UTF-8 编码）格式。
 * 只用最通用的 R12 级图元写法（LINE / POLYLINE / CIRCLE / ARC / TEXT / POINT），
 * 因此 AutoCAD、中望、浩辰、CAXA、BricsCAD 等都能直接打开。
 *
 * 注意：写出的文件不保留原图的块定义、标注样式、填充等高级对象，
 * 只保留"看得见、量得出"的几何，属于"编辑后可交付"的实用输出。
 */
class DxfWriter {

    fun write(doc: CadDocument, file: File) {
        file.parentFile?.mkdirs()
        file.bufferedWriter(Charsets.UTF_8).use { w -> write(doc, w) }
    }

    fun toText(doc: CadDocument): String {
        val sb = StringBuilder(64 * 1024)
        val w = StringBuilderWriter(sb)
        write(doc, w)
        return sb.toString()
    }

    private fun write(doc: CadDocument, w: Writer) {
        writeHeader(doc, w)
        writeTables(doc, w)
        writeEntities(doc, w)
        p(w, 0, "EOF")
    }

    // ------------------------------------------------------------ 结构段

    private fun writeHeader(doc: CadDocument, w: Writer) {
        p(w, 0, "SECTION")
        p(w, 2, "HEADER")
        p(w, 9, "\$ACADVER")
        p(w, 1, "AC1021")
        p(w, 9, "\$INSUNITS")
        p(w, 70, doc.units.toString())
        p(w, 9, "\$DWGCODEPAGE")
        p(w, 3, "ANSI_936")
        p(w, 0, "ENDSEC")
    }

    private fun writeTables(doc: CadDocument, w: Writer) {
        p(w, 0, "SECTION")
        p(w, 2, "TABLES")

        p(w, 0, "TABLE")
        p(w, 2, "LAYER")
        p(w, 70, doc.layers.size.toString())
        for (layer in doc.layers.values) {
            p(w, 0, "LAYER")
            p(w, 2, layer.name)
            p(w, 70, if (layer.locked) "4" else "0")
            val color = if (layer.visible) layer.colorAci else -layer.colorAci
            p(w, 62, color.toString())
            p(w, 6, "CONTINUOUS")
        }
        p(w, 0, "ENDTAB")
        p(w, 0, "ENDSEC")
    }

    private fun writeEntities(doc: CadDocument, w: Writer) {
        p(w, 0, "SECTION")
        p(w, 2, "ENTITIES")
        var handle = 0x100
        for (e in doc.entities) {
            val h = (handle++).toString(16).uppercase(Locale.US)
            when (e) {
                is LineEntity -> {
                    p(w, 0, "LINE")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 10, num(e.start.x)); p(w, 20, num(e.start.y)); p(w, 30, "0.0")
                    p(w, 11, num(e.end.x)); p(w, 21, num(e.end.y)); p(w, 31, "0.0")
                }

                is PointEntity -> {
                    p(w, 0, "POINT")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 10, num(e.position.x)); p(w, 20, num(e.position.y)); p(w, 30, "0.0")
                }

                is PolylineEntity -> {
                    if (e.points.size < 2) continue
                    p(w, 0, "POLYLINE")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 66, "1")
                    p(w, 10, "0.0"); p(w, 20, "0.0"); p(w, 30, "0.0")
                    p(w, 70, if (e.closed) "1" else "0")
                    for (pt in e.points) {
                        p(w, 0, "VERTEX")
                        p(w, 8, e.layer)
                        p(w, 10, num(pt.x)); p(w, 20, num(pt.y)); p(w, 30, "0.0")
                    }
                    p(w, 0, "SEQEND")
                    p(w, 8, e.layer)
                }

                is CircleEntity -> {
                    p(w, 0, "CIRCLE")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 10, num(e.center.x)); p(w, 20, num(e.center.y)); p(w, 30, "0.0")
                    p(w, 40, num(e.radius))
                }

                is ArcEntity -> {
                    p(w, 0, "ARC")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 10, num(e.center.x)); p(w, 20, num(e.center.y)); p(w, 30, "0.0")
                    p(w, 40, num(e.radius))
                    p(w, 50, num(e.startAngle))
                    p(w, 51, num(e.endAngle))
                }

                // 块参照：只写 INSERT 一行，块定义另写进 BLOCKS（只读看图不需要回写块，这里留个占位）
                is InsertEntity -> {
                    p(w, 0, "INSERT")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 2, e.blockName)
                    p(w, 10, num(e.position.x)); p(w, 20, num(e.position.y)); p(w, 30, "0.0")
                    p(w, 41, num(e.scaleX)); p(w, 42, num(e.scaleY)); p(w, 43, num(e.scaleX))
                    p(w, 50, num(Math.toDegrees(e.rotationRad)))
                }

                // 视口属于纸面空间对象，导出模型空间时不写
                is ViewportEntity -> Unit

                is TextEntity -> {
                    p(w, 0, "TEXT")
                    p(w, 5, h)
                    p(w, 8, e.layer)
                    color(w, e.colorAci)
                    p(w, 10, num(e.position.x)); p(w, 20, num(e.position.y)); p(w, 30, "0.0")
                    p(w, 40, num(if (e.height > 0) e.height else 2.5))
                    p(w, 1, e.text.replace("\n", " "))
                    if (e.rotation != 0.0) p(w, 50, num(e.rotation))
                }
            }
        }
        p(w, 0, "ENDSEC")
    }

    // ------------------------------------------------------------ 工具

    private fun color(w: Writer, aci: Int) {
        if (aci > 0) p(w, 62, aci.toString())
    }

    private fun num(v: Double): String = String.format(Locale.US, "%.6f", v)

    private fun p(w: Writer, code: Int, value: String) {
        w.write(code.toString())
        w.write("\n")
        w.write(value)
        w.write("\n")
    }

    private class StringBuilderWriter(private val sb: StringBuilder) : Writer() {
        override fun write(cbuf: CharArray, off: Int, len: Int) {
            sb.append(cbuf, off, len)
        }

        override fun flush() {}

        override fun close() {}
    }
}
