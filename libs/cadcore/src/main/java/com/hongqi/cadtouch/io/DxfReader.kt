package com.hongqi.cadtouch.io

import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CadLayer
import com.hongqi.cadtouch.model.CadLayout
import com.hongqi.cadtouch.model.CircleEntity
import com.hongqi.cadtouch.model.Geo
import com.hongqi.cadtouch.model.LineEntity
import com.hongqi.cadtouch.model.Point2
import com.hongqi.cadtouch.model.PointEntity
import com.hongqi.cadtouch.model.PolylineEntity
import com.hongqi.cadtouch.model.TextEntity
import com.hongqi.cadtouch.model.normalizeDeg
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * DXF 解析器（纯 Kotlin，无第三方依赖，可在手机上离线跑）。
 *
 * 支持版本：AC1009 ~ AC1032 的常见图元子集
 * 图元：LINE / POINT / LWPOLYLINE / POLYLINE+VERTEX / CIRCLE / ARC /
 *      TEXT / MTEXT / SOLID / 3DFACE / ELLIPSE(离散) / SPLINE(按控制点离散) /
 *      INSERT(展开为实体) / DIMENSION(按匿名块展开)
 *
 * 未实现（会在 warnings 中提示）：HATCH 填充、真实颜色(420)、线型虚线段、
 * LWPOLYLINE 的凸度(bulge)圆弧、属性块 ATTRIB。
 */
class DxfReader {

    private data class G(val code: Int, val value: String)

    /**
     * 流式游标：一次只持有一行，不再把整份 DXF 拆成字符串列表。
     *
     * 早先的实现按"下标 +2"取码/值对，遇到一行不是数字就整对跳过，
     * 从此整份文件错位（真实施工图里 MTEXT 内容带裸换行就会触发，实测 11 万实体的图
     * 解析出 0 个实体）。现在遇到非数字行只前进一行，靠"码必须是数字"这个强约束自动重同步。
     */
    private class Cursor(private val reader: BufferedReader) {
        fun next(): G? {
            while (true) {
                val codeText = reader.readLine() ?: return null
                val code = codeText.trim().toIntOrNull() ?: continue
                val value = reader.readLine() ?: return null
                return G(code, value.trim())
            }
        }
    }

    private val blocks = LinkedHashMap<String, List<CadEntity>>()

    // ---------------- 布局（v1.0.11，归属判定 v1.0.12 重写） ----------------
    /**
     * owner 句柄 -> 实体下标集合。
     *
     * 早先只认 67=1 的"图纸空间实体"，但 LibreDWG 从 DWG 转出的 DXF 常常不带这个标记，
     * 于是纸面实体全被判成模型空间：布局列表里有条目，点进去却是整张图（v1.0.11 的现场）。
     * 现在改成按实体自己的 330（owner 块记录句柄）归属：谁的 owner 是某个 LAYOUT 指向的
     * 块记录，这条实体就属于那个布局，不再依赖 67。
     */
    private val ownerSets = LinkedHashMap<String, MutableList<Int>>()
    /** 带 67=1 的 owner（owner 认不到布局时，作为"纸面孤儿"兜底） */
    private val ownerPaper = HashSet<String>()
    /** 连 owner 都没有的纸面实体下标 */
    private val orphanPaper = ArrayList<Int>()
    /** BLOCK_RECORD 表：块记录句柄 -> 块名（*Model_Space / *Paper_Space0 ...） */
    private val blockRecordNames = LinkedHashMap<String, String>()
    /** LAYOUT 对象：块记录句柄 -> 布局名（按文件里的 tab 顺序） */
    private val layoutByHandle = LinkedHashMap<String, String>()
    private val warnings = LinkedHashSet<String>()
    private var expandedCount = 0
    private val maxExpanded = 400_000

    /** 解析进度（0~100），可选；大图在手机上看一眼进度条比干等强 */
    var onProgress: ((Int) -> Unit)? = null

    fun readFile(file: File): CadDocument {
        val charset = sniffCharset(file)
        val total = file.length().coerceAtLeast(1L)
        var lastPercent = -1
        FileInputStream(file).use { input ->
            val counting = object : FilterInputStream(input) {
                var read = 0L
                override fun read(): Int = super.read().also { if (it >= 0) bump(1) }
                override fun read(b: ByteArray, off: Int, len: Int): Int =
                    super.read(b, off, len).also { if (it > 0) bump(it) }

                fun bump(n: Int) {
                    read += n
                    val p = (read * 100 / total).toInt().coerceIn(0, 100)
                    if (p != lastPercent) {
                        lastPercent = p
                        onProgress?.invoke(p)
                    }
                }
            }
            val reader = BufferedReader(InputStreamReader(counting, charset), 1 shl 16)
            return read(reader, file.name)
        }
    }

    fun readText(text: String, name: String? = null): CadDocument =
        read(BufferedReader(StringReader(text), 1 shl 16), name)

    private fun read(reader: BufferedReader, name: String?): CadDocument {
        val doc = CadDocument()
        doc.sourceName = name
        doc.sourceFormat = "DXF"
        ownerSets.clear()
        ownerPaper.clear()
        orphanPaper.clear()
        blockRecordNames.clear()
        layoutByHandle.clear()
        val cur = Cursor(reader)

        while (true) {
            val g = cur.next() ?: break
            if (g.code != 0 || g.value != "SECTION") continue
            val nameGroup = cur.next() ?: break
            val section = nameGroup.value.uppercase()
            when (section) {
                "HEADER" -> readHeader(cur, doc)
                "TABLES" -> readTables(cur, doc)
                "BLOCKS" -> readBlocks(cur)
                "ENTITIES" -> readEntities(cur, doc)
                // OBJECTS 只挑 LAYOUT 读：布局名 + 它指向的图纸空间块记录句柄
                "OBJECTS" -> readObjects(cur)
                else -> skipSection(cur)
            }
        }

        doc.ensureLayerRefs()
        if (!doc.layers.containsKey("0")) doc.layers["0"] = CadLayer("0")
        buildLayouts(doc)
        onProgress?.invoke(100)
        return doc
    }

    fun collectedWarnings(): List<String> = warnings.toList()

    // ---------------------------------------------------------------- 解码

    /**
     * 只嗅探文件头 64KB 决定编码，然后整份按该编码流式读 —— 不再整文件建字符串。
     *
     * DXF 2007+ 名义上是 UTF-8，2004 及更早按 $DWGCODEPAGE。坑在于 LibreDWG 从 DWG
     * 转出的 DXF 常见「AC1021 版本号 + ANSI_936 代码页」的组合，只认版本号会把 GBK
     * 中文读成乱码，所以先按 $DWGCODEPAGE 定，再拿 UTF-8 兜底。
     */
    private fun sniffCharset(file: File): Charset {
        val head = ByteArray(minOf(file.length(), 64L * 1024).toInt())
        if (head.isEmpty()) return Charsets.UTF_8
        FileInputStream(file).use { it.read(head) }
        val latin = String(head, Charsets.ISO_8859_1)
        val cpText = scanTagValue(latin, "\$DWGCODEPAGE")?.uppercase() ?: ""
        val acadVer = scanTagValue(latin, "\$ACADVER")?.uppercase() ?: ""

        val ordered = ArrayList<Charset>()
        when {
            cpText.contains("936") || cpText.contains("GB2312") || cpText.contains("EUC-CN") ->
                addCharset(ordered, "GBK")
            cpText.contains("950") || cpText.contains("BIG5") -> addCharset(ordered, "Big5")
            cpText.contains("932") || cpText.contains("SHIFT") -> addCharset(ordered, "Shift_JIS")
            cpText.contains("949") -> addCharset(ordered, "EUC-KR")
            cpText.contains("1252") || cpText.contains("1250") || cpText.contains("1251") ||
                cpText.contains("1253") || cpText.contains("1254") || cpText.contains("1255") ||
                cpText.contains("1256") || cpText.contains("1257") || cpText.contains("1258") ->
                addCharset(ordered, "windows-1252")
        }
        if (acadVer >= "AC1021") addCharset(ordered, "UTF-8")
        addCharset(ordered, "UTF-8")
        addCharset(ordered, "GBK")
        return ordered.firstOrNull() ?: Charsets.UTF_8
    }

    private fun addCharset(list: MutableList<Charset>, name: String) {
        val cs = runCatching { Charset.forName(name) }.getOrNull() ?: return
        if (list.none { it.name().equals(cs.name(), ignoreCase = true) }) list.add(cs)
    }

    /** 在无损文本里找某个 header 变量后面那行的值，例如 $DWGCODEPAGE -> ANSI_936 */
    private fun scanTagValue(text: String, tag: String): String? {
        var from = 0
        while (true) {
            val i = text.indexOf(tag, from)
            if (i < 0) return null
            val codeEnd = text.indexOf('\n', i)
            if (codeEnd < 0) return null
            var valueEnd = text.indexOf('\n', codeEnd + 1)
            if (valueEnd < 0) valueEnd = text.length
            val value = text.substring(codeEnd + 1, valueEnd).trim()
            if (value.isNotEmpty()) return value
            from = valueEnd
        }
    }

    // ---------------------------------------------------------------- HEADER

    private fun readHeader(c: Cursor, doc: CadDocument) {
        var expectUnits = false
        while (true) {
            val g = c.next() ?: return
            if (g.code == 0 && g.value == "ENDSEC") return
            if (g.code == 9) {
                expectUnits = g.value == "\$INSUNITS"
            } else if (expectUnits) {
                g.value.toIntOrNull()?.let { doc.units = it }
                expectUnits = false
            }
        }
    }

    /**
     * OBJECTS 段：只认 LAYOUT。
     *
     * 一个 LAYOUT 里有两个 330：第一个是字典 owner，真正的图纸空间块记录句柄
     * 在 AcDbLayout 子类标记之后。所以按"看到 AcDbLayout 之后的 330"取值。
     */
    private fun readObjects(c: Cursor) {
        var type = ""
        var rec: MutableList<G>? = null

        fun flush() {
            if (type != "LAYOUT") return
            val r = rec ?: return
            if (r.isEmpty()) return
            val name = r.firstOrNull { it.code == 1 }?.value ?: return
            var handle = ""
            var inLayout = false
            for (g in r) {
                if (g.code == 100 && g.value == "AcDbLayout") {
                    inLayout = true
                    continue
                }
                if (inLayout && g.code == 330) handle = g.value.uppercase()
            }
            if (handle.isEmpty()) handle = r.lastOrNull { it.code == 330 }?.value?.uppercase() ?: ""
            if (handle.isNotEmpty()) layoutByHandle[handle] = name
        }

        while (true) {
            val g = c.next() ?: return
            if (g.code == 0) {
                flush()
                if (g.value == "ENDSEC") return
                type = g.value
                rec = mutableListOf()
            } else {
                rec?.add(g)
            }
        }
    }

    /**
     * 把"图纸空间实体 + LAYOUT 名"拼成布局清单。
     *
     * LibreDWG 转出来的 DXF 有时没有 OBJECTS/LAYOUT，这时退化成一条叫"布局"的项，
     * 至少让用户能把图纸空间那堆图框单独拎出来看，而不是永远糊在模型空间上。
     */
    private fun buildLayouts(doc: CadDocument) {
        // 布局名先按文件顺序建好：没有实体的空布局也要出现在列表里，否则用户会以为图丢了
        val grouped = LinkedHashMap<String, MutableList<Int>>()
        for (name in layoutByHandle.values) grouped.getOrPut(name) { ArrayList() }
        val orphans = ArrayList<Int>(orphanPaper)

        for ((owner, ranges) in ownerSets) {
            val name = layoutByHandle[owner]
            if (name != null) {
                grouped.getOrPut(name) { ArrayList() }.addAll(ranges)
                continue
            }
            // owner 认不到布局：纸面（67=1 或 *Paper_Space* 块）才算孤儿，模型空间的丢掉
            val blockName = blockRecordNames[owner]
            val isPaper = ownerPaper.contains(owner) ||
                (blockName != null && blockName.startsWith("*Paper_Space", ignoreCase = true))
            if (isPaper) orphans.addAll(ranges)
        }

        // 一个布局名都没认到：把这堆纸面实体归到一条"布局"，至少能单独看
        if (grouped.isEmpty() && orphans.isNotEmpty()) {
            grouped["布局"] = ArrayList(orphans)
            orphans.clear()
        }
        if (grouped.isEmpty()) {
            doc.layouts.clear()
            doc.layouts.add(CadLayout("模型空间", isModel = true))
            doc.applyLayout(null)
            return
        }

        val layouts = ArrayList<CadLayout>()
        layouts.add(CadLayout("模型空间", isModel = true))
        for ((name, list) in grouped) {
            layouts.add(CadLayout(name, isModel = false, entityIndices = list.sorted().distinct().toIntArray()))
        }
        // 找不到归属的零散纸面实体，并入第一条具名布局，避免"看不见也选不到"
        if (orphans.isNotEmpty()) {
            val first = layouts.getOrNull(1)
            if (first != null) {
                val merged = (first.entityIndices?.toList().orEmpty() + orphans).sorted().distinct().toIntArray()
                layouts[1] = CadLayout(first.name, isModel = false, entityIndices = merged)
            }
        }
        doc.layouts.clear()
        doc.layouts.addAll(layouts)
        doc.applyLayout(null)
    }

    private fun skipSection(c: Cursor) {
        while (true) {
            val g = c.next() ?: return
            if (g.code == 0 && g.value == "ENDSEC") return
        }
    }

    // ---------------------------------------------------------------- TABLES

    private fun readTables(c: Cursor, doc: CadDocument) {
        var record: MutableList<G>? = null
        var recordType = ""
        while (true) {
            val g = c.next() ?: return
            if (g.code == 0) {
                record?.let {
                    if (recordType == "BLOCK_RECORD") applyBlockRecord(it) else applyLayerRecord(it, doc)
                }
                recordType = g.value
                record = when (g.value) {
                    "LAYER", "BLOCK_RECORD" -> mutableListOf()
                    "ENDSEC" -> return
                    else -> null
                }
            } else {
                record?.add(g)
            }
        }
    }

    /** 块记录表只要"句柄 -> 块名"，用来认出 *Paper_Space* 系列 */
    private fun applyBlockRecord(rec: List<G>) {
        val handle = rec.firstOrNull { it.code == 5 }?.value?.uppercase() ?: return
        val name = rec.firstOrNull { it.code == 2 }?.value ?: return
        blockRecordNames[handle] = name
    }

    private fun applyLayerRecord(rec: List<G>, doc: CadDocument) {
        val name = rec.firstOrNull { it.code == 2 }?.value ?: return
        val rawColor = rec.firstOrNull { it.code == 62 }?.value?.toIntOrNull() ?: 7
        val flags = rec.firstOrNull { it.code == 70 }?.value?.toIntOrNull() ?: 0
        val lw = rec.firstOrNull { it.code == 370 }?.value?.toIntOrNull()
            ?.let { if (it < 0) 0.25f else it / 100f } ?: 0.25f
        doc.layers[name] = CadLayer(
            name = name,
            colorAci = abs(rawColor).coerceIn(1, 255),
            visible = rawColor >= 0 && (flags and 1) == 0,
            locked = (flags and 4) != 0,
            lineWeight = lw
        )
    }

    // ---------------------------------------------------------------- BLOCKS

    private fun readBlocks(c: Cursor) {
        var type = ""
        var rec: MutableList<G>? = null
        var blockName: String? = null
        val acc = ArrayList<CadEntity>()

        fun flush() {
            val r = rec ?: return
            if (r.isEmpty()) return
            when (type) {
                "BLOCK" -> {
                    blockName = r.firstOrNull { it.code == 2 }?.value?.uppercase()
                    acc.clear()
                }
                "ENDBLK" -> {
                    blockName?.let { blocks[it] = acc.toList() }
                    blockName = null
                    acc.clear()
                }
                else -> acc.addAll(parseEntities(type, r))
            }
        }

        while (true) {
            val g = c.next() ?: return
            if (g.code == 0) {
                flush()
                if (g.value == "ENDSEC") return
                type = g.value
                rec = mutableListOf()
            } else {
                rec?.add(g)
            }
        }
    }

    // ---------------------------------------------------------------- ENTITIES

    private fun readEntities(c: Cursor, doc: CadDocument) {
        var type = ""
        var rec: MutableList<G>? = null
        var polyHeader: List<G>? = null
        val vertices = ArrayList<List<G>>()
        var skipAttribs = false

        fun finishPolyline() {
            val h = polyHeader ?: return
            val layer = h.firstOrNull { it.code == 8 }?.value ?: "0"
            val color = h.firstOrNull { it.code == 62 }?.value?.toIntOrNull()?.let { abs(it) } ?: -1
            val flags = h.firstOrNull { it.code == 70 }?.value?.toIntOrNull() ?: 0
            val pts = ArrayList<Point2>(vertices.size)
            for (v in vertices) {
                val x = v.firstOrNull { it.code == 10 }?.value?.toDoubleOrNull() ?: continue
                val y = v.firstOrNull { it.code == 20 }?.value?.toDoubleOrNull() ?: continue
                pts.add(Point2(x, y))
            }
            if (pts.size >= 2) {
                val start = doc.entities.size
                doc.entities.add(PolylineEntity(layer, pts, (flags and 1) != 0, color))
                noteOwner(h, start, doc.entities.size)
            }
            polyHeader = null
            vertices.clear()
        }

        fun flush() {
            val r = rec ?: return
            if (r.isEmpty()) return
            when (type) {
                "VERTEX" -> if (polyHeader != null) vertices.add(r)
                "SEQEND" -> {
                    finishPolyline()
                    skipAttribs = false
                }
                "POLYLINE" -> {
                    finishPolyline()
                    polyHeader = r
                }
                "ATTRIB" -> Unit
                else -> {
                    val start = doc.entities.size
                    doc.entities.addAll(parseEntities(type, r))
                    noteOwner(r, start, doc.entities.size)
                }
            }
            if (type == "INSERT") {
                val hasAttribs = (r.firstOrNull { it.code == 66 }?.value?.toIntOrNull() ?: 0) != 0
                if (hasAttribs) skipAttribs = true
            }
        }

        while (true) {
            val g = c.next() ?: break
            if (g.code == 0) {
                flush()
                if (g.value == "ENDSEC") break
                type = g.value.uppercase()
                rec = mutableListOf()
            } else {
                rec?.add(g)
            }
        }
        finishPolyline()
    }

    /**
     * 记下"这批实体的 owner 是谁"。
     *
     * owner（330）指向块记录句柄：模型空间的实体指向 *Model_Space，纸面的指向 *Paper_SpaceN。
     * OBJECTS 里的 LAYOUT 又各自带一个 330 指向自己的块记录，两边一对就定位到布局。
     * 不再看 67=1 —— 那个标记 LibreDWG 经常不写，是 v1.0.11「点进去还是整张图」的根因。
     */
    private fun noteOwner(rec: List<G>, start: Int, end: Int) {
        if (end <= start) return
        val paper = rec.any { it.code == 67 && it.value.trim() == "1" }
        val owner = rec.firstOrNull { it.code == 330 }?.value?.uppercase().orEmpty()
        if (owner.isEmpty()) {
            if (paper) for (i in start until end) orphanPaper.add(i)
            return
        }
        val list = ownerSets.getOrPut(owner) { ArrayList() }
        for (i in start until end) list.add(i)
        if (paper) ownerPaper.add(owner)
    }

    // ---------------------------------------------------------------- 图元工厂

    private fun parseEntities(type: String, g: List<G>): List<CadEntity> {
        val byLayer = g.firstOrNull { it.code == 8 }?.value ?: "0"
        val colorAci = g.firstOrNull { it.code == 62 }?.value?.toIntOrNull()?.let { abs(it) } ?: -1
        val handle = g.firstOrNull { it.code == 5 }?.value

        fun d(code: Int, def: Double = 0.0) =
            g.firstOrNull { it.code == code }?.value?.toDoubleOrNull() ?: def

        fun i(code: Int, def: Int = 0) =
            g.firstOrNull { it.code == code }?.value?.toIntOrNull() ?: def

        fun s(code: Int) = g.firstOrNull { it.code == code }?.value

        return when (type) {
            "LINE" -> listOf(
                LineEntity(byLayer, Point2(d(10), d(20)), Point2(d(11), d(21)), colorAci, handle)
            )

            "POINT" -> listOf(PointEntity(byLayer, Point2(d(10), d(20)), colorAci, handle))

            "CIRCLE" -> {
                val r = d(40)
                if (r <= 0) emptyList()
                else listOf(CircleEntity(byLayer, Point2(d(10), d(20)), r, colorAci, handle))
            }

            "ARC" -> {
                val r = d(40)
                if (r <= 0) emptyList()
                else listOf(
                    ArcEntity(byLayer, Point2(d(10), d(20)), r, d(50), d(51), colorAci, handle)
                )
            }

            "LWPOLYLINE" -> {
                val pts = ArrayList<Point2>()
                var x: Double? = null
                for (item in g) {
                    when (item.code) {
                        10 -> x = item.value.toDoubleOrNull()
                        20 -> {
                            val y = item.value.toDoubleOrNull()
                            if (x != null && y != null) pts.add(Point2(x!!, y))
                        }
                    }
                }
                if (pts.size >= 2) {
                    listOf(PolylineEntity(byLayer, pts, (i(70) and 1) != 0, colorAci, handle))
                } else emptyList()
            }

            "POLYLINE" -> emptyList() // 由调用方状态机处理

            "SOLID", "3DFACE" -> {
                val p3 = Point2(d(12), d(22))
                val p4 = Point2(d(13), d(23))
                val pts = listOf(
                    Point2(d(10), d(20)),
                    Point2(d(11), d(21)),
                    if (d(13) == 0.0 && d(23) == 0.0) p3 else p4,
                    p3
                ).distinct()
                if (pts.size >= 3) listOf(PolylineEntity(byLayer, pts, true, colorAci, handle))
                else emptyList()
            }

            "TEXT" -> {
                val content = s(1) ?: ""
                val h = d(40, 2.5).let { if (it <= 0) 2.5 else it }
                listOf(
                    TextEntity(byLayer, Point2(d(10), d(20)), h, content, d(50), colorAci, handle)
                )
            }

            "MTEXT" -> {
                val sb = StringBuilder()
                for (item in g) {
                    if (item.code == 3) sb.append(item.value)
                }
                g.firstOrNull { it.code == 1 }?.let { sb.append(it.value) }
                val h = d(40, 2.5).let { if (it <= 0) 2.5 else it }
                val text = cleanMText(sb.toString())
                if (text.isBlank()) emptyList()
                else listOf(
                    TextEntity(byLayer, Point2(d(10), d(20)), h, text, d(50), colorAci, handle)
                )
            }

            "ELLIPSE" -> {
                val cx = d(10)
                val cy = d(20)
                val mx = d(11)
                val my = d(21)
                val ratio = d(40, 1.0).let { if (it <= 0) 1.0 else it }
                val start = d(41, 0.0)
                val end = d(42, Math.PI * 2)
                val majorLen = kotlin.math.hypot(mx, my)
                if (majorLen <= 0) emptyList() else {
                    val rot = kotlin.math.atan2(my, mx)
                    val steps = 72
                    val pts = ArrayList<Point2>(steps + 1)
                    var span = end - start
                    if (span <= 0) span += Math.PI * 2
                    for (k in 0..steps) {
                        val t = start + span * k / steps
                        val px = majorLen * cos(t)
                        val py = majorLen * ratio * sin(t)
                        pts.add(
                            Point2(
                                cx + px * cos(rot) - py * sin(rot),
                                cy + px * sin(rot) + py * cos(rot)
                            )
                        )
                    }
                    val closed = abs(span - Math.PI * 2) < 1e-3
                    listOf(PolylineEntity(byLayer, pts, closed, colorAci, handle))
                }
            }

            "SPLINE" -> {
                val ctrl = ArrayList<Point2>()
                val fit = ArrayList<Point2>()
                var x: Double? = null
                for (item in g) {
                    when (item.code) {
                        10 -> x = item.value.toDoubleOrNull()
                        20 -> {
                            val y = item.value.toDoubleOrNull()
                            if (x != null && y != null) ctrl.add(Point2(x!!, y))
                        }
                        11 -> x = item.value.toDoubleOrNull()
                        21 -> {
                            val y = item.value.toDoubleOrNull()
                            if (x != null && y != null) fit.add(Point2(x!!, y))
                        }
                    }
                }
                val src = if (ctrl.size >= 2) ctrl else fit
                if (src.size >= 2) listOf(PolylineEntity(byLayer, src, false, colorAci, handle))
                else emptyList()
            }

            "INSERT", "DIMENSION" -> expandBlock(byLayer, g)

            else -> {
                if (type !in SILENT_TYPES) warnings.add("跳过不支持图元：$type")
                emptyList()
            }
        }
    }

    private fun expandBlock(insertLayer: String, g: List<G>): List<CadEntity> {
        fun dd(code: Int, def: Double = 0.0) =
            g.firstOrNull { it.code == code }?.value?.toDoubleOrNull() ?: def

        val name = g.firstOrNull { it.code == 2 }?.value?.uppercase() ?: return emptyList()
        val def = blocks[name] ?: return emptyList()
        val sx = dd(41, 1.0).let { if (it == 0.0) 1.0 else it }
        val sy = dd(42, 1.0).let { if (it == 0.0) 1.0 else it }
        val rot = Math.toRadians(dd(50))
        val tx = dd(10)
        val ty = dd(20)
        if (expandedCount + def.size > maxExpanded) {
            warnings.add("块参照过多，已截断：$name")
            return emptyList()
        }
        expandedCount += def.size
        return def.map { e ->
            val t = Geo.transform(e, sx, sy, rot, tx, ty)
            when {
                e.layer == "0" -> t.withLayer(insertLayer)
                else -> t
            }
        }
    }

    private fun cleanMText(raw: String): String {
        var s = raw
        // 段落符 \P → 换行
        s = s.replace("\\P", "\n").replace("\\p", "\n")
        // 去掉字体/颜色等格式串，如 \fSimSun|b0|i0|c134|p2;
        s = Regex("\\\\[A-Za-z][^;\\\\{}]*;").replace(s, "")
        // 去掉堆叠与花括号
        s = s.replace("{", "").replace("}", "")
        s = s.replace("\\~", " ").replace("\\{", "{").replace("\\}", "}")
        return s.trim()
    }

    private companion object {
        val SILENT_TYPES = setOf(
            "HATCH", "VIEWPORT", "ATTDEF", "SEQEND", "VERTEX", "BLOCK", "ENDBLK",
            "ENDSEC", "SECTION", "TABLE", "ENDTAB", "LAYER", "STYLE", "LTYPE"
        )
    }
}
