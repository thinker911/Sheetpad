package com.hongqi.cadtouch.io

import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadBlock
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CadLayer
import com.hongqi.cadtouch.model.CadTextStyle
import com.hongqi.cadtouch.model.CadLayout
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.InsertEntity
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.model.ViewportEntity
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.EOFException

/**
 * 解析结果的紧凑二进制快照。
 *
 * 为什么要有它：一张 20MB 的施工图，LibreDWG 转出来的 DXF 有 113MB 文本，重新解析
 * 要好几秒。解析完把"实体 + 图层 + 布局 + 块定义"按二进制存下来，下次打开直接读，
 * 不再碰 DXF。文件头带格式版本，格式一变旧缓存自动作废。
 */
object CadBinary {

    /**
     * 格式版本：改字段顺序 / 新增图元类型时必须 +1，否则旧缓存会被读成垃圾。
     *
     * v1：实体 + 图层
     * v2：图层之后追加布局清单
     * v4（v1.0.15）：文字多存一个字宽因子（41），块被非等比缩放时字宽才对得上。
     *
     * v3（v1.0.14）：追加块定义表，并支持块参照 / 视口两种图元。
     *    v2 快照遇到块参照会写着实体数却一个字节都不写，读回来就少了所有块 ——
     *    表现为"大图第二次打开一片空白"，所以这里必须升版，让旧缓存全部失效。
     */
    const val VERSION = 5

    private const val MAGIC = 0x53504231 // "SPB1"

    private const val T_LINE = 1
    private const val T_POINT = 2
    private const val T_POLYLINE = 3
    private const val T_CIRCLE = 4
    private const val T_ARC = 5
    private const val T_TEXT = 6
    private const val T_INSERT = 7
    private const val T_VIEWPORT = 8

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

            // 文字样式是文字渲染的必要元数据，不能只保存 TextEntity.styleName。
            out.writeInt(doc.textStyles.size)
            doc.textStyles.values.forEach { style ->
                out.writeString(style.name)
                out.writeString(style.fontFile)
                out.writeString(style.bigFontFile)
                out.writeInt(style.flags)
            }

            out.writeInt(doc.layouts.size)
            doc.layouts.forEach { layout ->
                out.writeString(layout.name)
                out.writeBoolean(layout.isModel)
                val idx = layout.entityIndices
                out.writeInt(idx?.size ?: -1)
                idx?.forEach { out.writeInt(it) }
            }

            // 块定义：块参照只存名字，图元留在这里共用一份
            out.writeInt(doc.blocks.size)
            doc.blocks.values.forEach { block ->
                out.writeString(block.name)
                out.writeInt(block.entities.size)
                block.entities.forEach { out.writeEntity(it) }
            }

            out.writeInt(doc.entities.size)
            doc.entities.forEach { out.writeEntity(it) }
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
                repeat(input.readCount("图层数", 100_000)) {
                    val n = input.readString() ?: "0"
                    layers[n] = CadLayer(
                        name = n,
                        colorAci = input.readInt(),
                        visible = input.readBoolean(),
                        locked = input.readBoolean(),
                        lineWeight = input.readFloat()
                    )
                }

                val textStyles = LinkedHashMap<String, CadTextStyle>()
                repeat(input.readCount("文字样式数", 100_000)) {
                    val styleName = input.readString() ?: ""
                    val fontFile = input.readString().orEmpty()
                    val bigFontFile = input.readString().orEmpty()
                    val flags = input.readInt()
                    if (styleName.isNotBlank()) {
                        textStyles[styleName.uppercase()] = CadTextStyle(styleName, fontFile, bigFontFile, flags)
                    }
                }

                val layouts = ArrayList<CadLayout>()
                repeat(input.readCount("布局数", 100_000)) {
                    val layoutName = input.readString() ?: "模型空间"
                    val isModel = input.readBoolean()
                    val count = input.readInt()
                    val indices = when {
                        count == -1 -> null
                        count in 0..10_000_000 -> IntArray(count) { input.readInt() }
                        else -> throw IOException("布局图元索引数异常：$count")
                    }
                    layouts.add(CadLayout(layoutName, isModel, indices))
                }

                val rawBlocks = LinkedHashMap<String, List<CadEntity>>()
                repeat(input.readInt().coerceAtLeast(0)) {
                    val blockName = input.readString() ?: ""
                    val n = input.readCount("块图元数")
                    val list = ArrayList<CadEntity>(n)
                    repeat(n) { list.add(input.readEntity() ?: throw EOFException("块图元数据不完整")) }
                    if (blockName.isNotEmpty()) rawBlocks[blockName.uppercase()] = list
                }

                val entityCount = input.readCount("顶层图元数")
                val entities = ArrayList<CadEntity>(entityCount)
                repeat(entityCount) {
                    entities.add(input.readEntity() ?: throw EOFException("顶层图元数据不完整"))
                }
                if (input.read() != -1) throw IOException("二进制快照包含未识别的尾随数据")

                CadDocument(layers, entities, units, name, format.orEmpty().ifBlank { "DXF" }).also { doc ->
                    doc.textStyles.putAll(textStyles)
                    doc.layouts.addAll(layouts)
                    doc.ensureModelLayout()
                    resolveBlocks(doc, rawBlocks)
                    doc.applyLayout(null)
                }
            }
        }.getOrNull()
    }

    /**
     * 重建块表并补回块参照的包围盒。
     *
     * 快照里只存了块名和变换，包围盒是派生值（块内图元并集 × 矩阵），
     * 读回来现算一遍，省空间也不会跟原文不一致。
     */
    private fun resolveBlocks(doc: CadDocument, raw: Map<String, List<CadEntity>>) {
        if (raw.isEmpty()) return
        val resolved = LinkedHashMap<String, CadBlock>()
        val boundsCache = HashMap<String, Bounds?>()
        val visiting = HashSet<String>()

        fun resolve(name: String): Bounds? {
            val key = name.uppercase()
            if (boundsCache.containsKey(key)) return boundsCache[key]
            if (!visiting.add(key)) return null
            val list = raw[key]
            if (list == null) {
                visiting.remove(key)
                boundsCache[key] = null
                return null
            }
            var acc: Bounds? = null
            val out = ArrayList<CadEntity>(list.size)
            for (e in list) {
                if (e is InsertEntity) {
                    val child = resolve(e.blockName)
                    val withBounds = if (child == null) e else e.copy(bounds = e.matrix.mapBounds(child))
                    out.add(withBounds)
                    withBounds.bounds?.let { acc = acc?.union(it) ?: it }
                } else {
                    out.add(e)
                    Geo.boundsOf(e)?.let { acc = acc?.union(it) ?: it }
                }
            }
            visiting.remove(key)
            boundsCache[key] = acc
            resolved[key] = CadBlock(key, out, acc)
            return acc
        }

        for (i in doc.entities.indices) {
            val e = doc.entities[i]
            if (e is InsertEntity) {
                val b = resolve(e.blockName)
                if (b != null) doc.entities[i] = e.copy(bounds = e.matrix.mapBounds(b))
            }
        }
        doc.blocks.putAll(resolved)
    }

    // ---------------------------------------------------------------- 图元编解码

    private fun DataOutputStream.writeEntity(e: CadEntity) {
        when (e) {
            is LineEntity -> {
                writeByte(T_LINE)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.start)
                writePoint(e.end)
            }

            is PointEntity -> {
                writeByte(T_POINT)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.position)
            }

            is PolylineEntity -> {
                writeByte(T_POLYLINE)
                writeHead(e.layer, e.colorAci, e.handle)
                writeBoolean(e.closed)
                writeInt(e.points.size)
                e.points.forEach { writePoint(it) }
            }

            is CircleEntity -> {
                writeByte(T_CIRCLE)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.center)
                writeDouble(e.radius)
            }

            is ArcEntity -> {
                writeByte(T_ARC)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.center)
                writeDouble(e.radius)
                writeDouble(e.startAngle)
                writeDouble(e.endAngle)
            }

            is TextEntity -> {
                writeByte(T_TEXT)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.position)
                writeDouble(e.height)
                writeDouble(e.rotation)
                writeDouble(e.widthFactor)
                writeString(e.text)
                writeDouble(e.boxWidth)
                writeDouble(e.lineSpacing)
                writeString(e.styleName)
            }

            is InsertEntity -> {
                writeByte(T_INSERT)
                writeHead(e.layer, e.colorAci, e.handle)
                writeString(e.blockName)
                writePoint(e.position)
                writeDouble(e.scaleX)
                writeDouble(e.scaleY)
                writeDouble(e.rotationRad)
            }

            is ViewportEntity -> {
                writeByte(T_VIEWPORT)
                writeHead(e.layer, e.colorAci, e.handle)
                writePoint(e.center)
                writeDouble(e.width)
                writeDouble(e.height)
                writePoint(e.viewCenter)
                writeDouble(e.viewHeight)
                writeDouble(e.rotationRad)
                writePoint(e.viewTarget)
            }
        }
    }

    /** 读到流尾返回 null（正常结束），其它异常照常抛给上层 */
    private fun DataInputStream.readEntity(): CadEntity? {
        val type = read()
        if (type < 0) return null
        val layer = readString() ?: "0"
        val color = readInt()
        val handle = readString()
        return when (type) {
            T_LINE -> LineEntity(layer, readPoint(), readPoint(), color, handle)
            T_POINT -> PointEntity(layer, readPoint(), color, handle)
            T_POLYLINE -> {
                val closed = readBoolean()
                val n = readInt().coerceAtLeast(0)
                val pts = ArrayList<Point2>(n)
                repeat(n) { pts.add(readPoint()) }
                PolylineEntity(layer, pts, closed, color, handle)
            }
            T_CIRCLE -> CircleEntity(layer, readPoint(), readDouble(), color, handle)
            T_ARC -> ArcEntity(layer, readPoint(), readDouble(), readDouble(), readDouble(), color, handle)
            T_TEXT -> {
                val pos = readPoint()
                val height = readDouble()
                val rotation = readDouble()
                val wf = readDouble()
                TextEntity(
                    layer, pos, height, readString().orEmpty(), rotation, color, handle,
                    widthFactor = if (wf.isFinite() && wf > 0) wf else 1.0,
                    boxWidth = readDouble().let { if (it.isFinite() && it > 0.0) it else 0.0 },
                    lineSpacing = readDouble().let { if (it.isFinite() && it > 0.0) it else 1.0 },
                    styleName = readString().orEmpty().ifBlank { "STANDARD" }
                )
            }
            T_INSERT -> InsertEntity(
                layer = layer,
                blockName = readString() ?: "",
                position = readPoint(),
                scaleX = readDouble(),
                scaleY = readDouble(),
                rotationRad = readDouble(),
                colorAci = color,
                handle = handle,
                bounds = null
            )
            T_VIEWPORT -> ViewportEntity(
                layer = layer,
                center = readPoint(),
                width = readDouble(),
                height = readDouble(),
                viewCenter = readPoint(),
                viewHeight = readDouble(),
                rotationRad = readDouble(),
                colorAci = color,
                handle = handle,
                viewTarget = readPoint()
            )
            else -> throw IOException("未知图元类型 $type")
        }
    }

    private fun DataInputStream.readCount(label: String, max: Int = 10_000_000): Int {
        val count = readInt()
        if (count < 0 || count > max) throw IOException("$label异常：$count")
        return count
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
