package com.hongqi.cadtouch.io

import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CadLayer
import com.hongqi.cadtouch.model.CadLayout
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * 解析结果的紧凑二进制快照。
 *
 * 为什么要有它：一张 20MB 的施工图，LibreDWG 转出来的 DXF 有 113MB 文本，重新解析
 * 要好几秒。解析完把"实体 + 图层"按二进制存下来（这张图约 6~8MB），下次打开直接读，
 * 不再碰 DXF。文件头带格式版本，格式一变旧缓存自动作废。
 */
object CadBinary {

    /** 格式版本：改字段顺序 / 新增图元类型时必须 +1，否则旧缓存会被读成垃圾 */
    const val VERSION = 2  // v2：图层之后追加布局清单（v1.0.11）

    private const val MAGIC = 0x53504231 // "SPB1"

    private const val T_LINE = 1
    private const val T_POINT = 2
    private const val T_POLYLINE = 3
    private const val T_CIRCLE = 4
    private const val T_ARC = 5
    private const val T_TEXT = 6

    fun write(doc: CadDocument, file: File) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".part")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 1 shl 16)).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeInt(doc.units)
            out.writeString(doc.sourceFormat)
            out.writeString(doc.sourceName)

            out.writeInt(doc.layers.size)
            doc.layers.values.forEach { layer ->
                out.writeString(layer.name)
                out.writeInt(layer.colorAci)
                out.writeBoolean(layer.visible)
                out.writeBoolean(layer.locked)
                out.writeFloat(layer.lineWeight)
            }

            out.writeInt(doc.layouts.size)
            doc.layouts.forEach { layout ->
                out.writeString(layout.name)
                out.writeBoolean(layout.isModel)
                val idx = layout.entityIndices
                out.writeInt(idx?.size ?: -1)
                idx?.forEach { out.writeInt(it) }
            }

            out.writeInt(doc.entities.size)
            doc.entities.forEach { e ->
                when (e) {
                    is LineEntity -> {
                        out.writeByte(T_LINE)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writePoint(e.start)
                        out.writePoint(e.end)
                    }
                    is PointEntity -> {
                        out.writeByte(T_POINT)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writePoint(e.position)
                    }
                    is PolylineEntity -> {
                        out.writeByte(T_POLYLINE)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writeBoolean(e.closed)
                        out.writeInt(e.points.size)
                        e.points.forEach { out.writePoint(it) }
                    }
                    is CircleEntity -> {
                        out.writeByte(T_CIRCLE)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writePoint(e.center)
                        out.writeDouble(e.radius)
                    }
                    is ArcEntity -> {
                        out.writeByte(T_ARC)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writePoint(e.center)
                        out.writeDouble(e.radius)
                        out.writeDouble(e.startAngle)
                        out.writeDouble(e.endAngle)
                    }
                    is TextEntity -> {
                        out.writeByte(T_TEXT)
                        out.writeHead(e.layer, e.colorAci, e.handle)
                        out.writePoint(e.position)
                        out.writeDouble(e.height)
                        out.writeDouble(e.rotation)
                        out.writeString(e.text)
                    }
                    else -> Unit // 以后再扩图元类型时，老快照只是少画这一种，不炸
                }
            }
        }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    /** 读不出来（版本不符 / 文件损坏）返回 null，调用方回退到重新解析 */
    fun read(file: File): CadDocument? {
        if (!file.exists() || file.length() < 12) return null
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file), 1 shl 16)).use { input ->
                if (input.readInt() != MAGIC) return null
                if (input.readInt() != VERSION) return null

                val units = input.readInt()
                val format = input.readString()
                val name = input.readString()

                val layers = LinkedHashMap<String, CadLayer>()
                repeat(input.readInt()) {
                    val n = input.readString() ?: "0"
                    layers[n] = CadLayer(
                        name = n,
                        colorAci = input.readInt(),
                        visible = input.readBoolean(),
                        locked = input.readBoolean(),
                        lineWeight = input.readFloat()
                    )
                }

                val layouts = ArrayList<CadLayout>()
                repeat(input.readInt().coerceAtLeast(0)) {
                    val layoutName = input.readString() ?: "模型空间"
                    val isModel = input.readBoolean()
                    val count = input.readInt()
                    val indices = if (count >= 0) IntArray(count) { input.readInt() } else null
                    layouts.add(CadLayout(layoutName, isModel, indices))
                }

                val entities = ArrayList<CadEntity>(input.readInt().coerceAtLeast(0))
                while (true) {
                    val type = input.read()
                    if (type < 0) break
                    val layer = input.readString() ?: "0"
                    val color = input.readInt()
                    val handle = input.readString()
                    val e: CadEntity? = when (type) {
                        T_LINE -> LineEntity(layer, input.readPoint(), input.readPoint(), color, handle)
                        T_POINT -> PointEntity(layer, input.readPoint(), color, handle)
                        T_POLYLINE -> {
                            val closed = input.readBoolean()
                            val n = input.readInt()
                            val pts = ArrayList<Point2>(n)
                            repeat(n) { pts.add(input.readPoint()) }
                            PolylineEntity(layer, pts, closed, color, handle)
                        }
                        T_CIRCLE -> CircleEntity(layer, input.readPoint(), input.readDouble(), color, handle)
                        T_ARC -> ArcEntity(
                            layer, input.readPoint(), input.readDouble(),
                            input.readDouble(), input.readDouble(), color, handle
                        )
                        T_TEXT -> {
                            val pos = input.readPoint()
                            val height = input.readDouble()
                            val rotation = input.readDouble()
                            val content = input.readString().orEmpty()
                            TextEntity(layer, pos, height, content, rotation, color, handle)
                        }
                        else -> throw IOException("未知图元类型 $type")
                    }
                    if (e != null) entities.add(e)
                }

                CadDocument(layers, entities, units, name, format.orEmpty().ifBlank { "DXF" }).also { doc ->
                    doc.layouts.addAll(layouts)
                    doc.ensureModelLayout()
                    doc.applyLayout(null)
                }
            }
        }.getOrNull()
    }

    private fun DataOutputStream.writeString(value: String?) {
        if (value == null) {
            writeInt(-1)
            return
        }
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String? {
        val n = readInt()
        if (n < 0) return null
        if (n > 8 shl 20) throw IOException("字符串长度异常 $n")
        val bytes = ByteArray(n)
        readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun DataOutputStream.writePoint(p: Point2) {
        writeDouble(p.x)
        writeDouble(p.y)
    }

    private fun DataInputStream.readPoint() = Point2(readDouble(), readDouble())

    private fun DataOutputStream.writeHead(layer: String, color: Int, handle: String?) {
        writeString(layer)
        writeInt(color)
        writeString(handle)
    }
}
