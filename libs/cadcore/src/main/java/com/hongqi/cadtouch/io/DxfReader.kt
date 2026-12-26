package com.hongqi.cadtouch.io

import com.hongqi.cadtouch.model.ArcEntity
import com.hongqi.cadtouch.model.Bounds
import com.hongqi.cadtouch.model.CadBlock
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadEntity
import com.hongqi.cadtouch.model.CadLayer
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
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * DXF 解析器（纯 Kotlin，无第三方依赖，可在手机上离线跑）。
 *
 * 支持版本：AC1009 ~ AC1032 的常见图元子集
 * 图元：LINE / POINT / LWPOLYLINE(含凸度) / POLYLINE+VERTEX(含凸度) / CIRCLE / ARC /
 *      TEXT / MTEXT / SOLID / 3DFACE / ELLIPSE(离散) / SPLINE(按 NURBS 采样) /
 *      HATCH(只画边界轮廓) / LEADER / INSERT / DIMENSION(按匿名块) / ACAD_TABLE(按匿名块) / VIEWPORT
 *
 * v1.0.13 的关键变化：**块参照不再展开**。
 * 之前把 INSERT 递归炸开成独立图元，3900 万字节的天正图纸展开量十万级，
 * 400000 的硬上限在块内部就被吃光，模型空间一个块都没画出来（实测只剩 6719 个图元）。
 * 现在 INSERT 只留一个变换矩阵，图元留在块定义里共用一份，绘制时按视口递归裁剪。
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
        /** 已读未消费的一行（peek 用） */
        private var pending: String? = null

        private fun take(): String? {
            val p = pending
            if (p != null) {
                pending = null
                return p
            }
            return reader.readLine()
        }

        private fun peek(): String? {
            val p = pending
            if (p != null) return p
            val line = reader.readLine() ?: return null
            pending = line
            return line
        }

        /** 合法的 DXF 组码：0..1071 之间的整数 */
        private fun isGroupCode(line: String): Boolean {
            val t = line.trim()
            if (t.isEmpty()) return false
            val v = t.toIntOrNull() ?: return false
            return v in 0..1071
        }

        fun next(): G? {
            while (true) {
                val codeText = take() ?: return null
                if (!isGroupCode(codeText)) continue
                val code = codeText.trim().toInt()
                var value = (take() ?: return null).trim()
                // v1.0.18：超长字符串的续行。
                // LibreDWG 写 DXF 时把 >250 字节的值切段，第二段起【不写 "  3" 续行组码】，
                // 直接当裸行输出。照"一行码一行值"读下去，从这一行起整份文件的码值配对
                // 就错开一行：码变成值、值变成码，后面几百万行全废——20MB 那张施工图从
                // 第 838 万行开始错位，表现是"图纸大面积空白 + 长斜线"。
                // 这里把"不是合法组码"的行并回上一个值，配对当场纠正。
                var merged = 0
                while (merged < 64) {
                    val p = peek() ?: break
                    if (isGroupCode(p)) break
                    value += (take() ?: break).trim()
                    merged++
                }
                return G(code, value)
            }
        }
    }

    /** 块定义原始表（块名大写）：块内图元还没算包围盒、还没解析嵌套参照 */
    private val rawBlocks = LinkedHashMap<String, List<CadEntity>>()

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

    /** CLASSES 里登记的天正/建筑自定义类（TCH_WALL 等），只用于提示，不参与绘制 */
    private val customClasses = LinkedHashSet<String>()

    /** 没有块引用、无法还原的表格数量（只用于诊断提示） */
    private var tablesWithoutBlock = 0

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
        rawBlocks.clear()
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
                // v1.0.33：CLASSES 里是天正/其它插件的自定义对象类名（TCH_WALL、TCH_OPENING…）。
                // 这些类的实体 LibreDWG 直接丢，转出来的 DXF 里连代理图形都没有——平面图就是
                // 这么"整片消失"的。至少要告诉用户为什么，别让人以为是我们少画了。
                "CLASSES" -> readClasses(cur)
                else -> skipSection(cur)
            }
        }

        // 块定义解析成"共用一份"的 CadBlock，并把块参照的世界包围盒算出来
        resolveBlocks(doc)
        doc.ensureLayerRefs()
        if (!doc.layers.containsKey("0")) doc.layers["0"] = CadLayer("0")
        buildLayouts(doc)
        if (customClasses.isNotEmpty()) {
            warnings.add(
                "这份图里有 ${customClasses.size} 类天正/建筑自定义对象（${customClasses.take(3).joinToString("、")}…），" +
                    "它们没有随文件保存代理图形，解码库读不出形状——平面图里成片的墙线就是这些。" +
                    "在电脑上用天正「图形导出」另存成 DXF 后再打开就能看到。"
            )
        }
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
     * 一个 LAYOUT 里会出现多个 1 和 330：AcDbPlotSettings 那段里 1 是打印样式表名（常常为空），
     * 真正的布局名在 `100 AcDbLayout` 之后。v1.0.12 取的是"第一个 1"，LibreDWG 转出的图纸
     * 于是全被命名成空字符串（布局列表里出现一条没有名字的项）——这里改成优先取 AcDbLayout 之后的。
     */
    private fun readObjects(c: Cursor) {
        var type = ""
        var rec: MutableList<G>? = null

        fun flush() {
            if (type != "LAYOUT") return
            val r = rec ?: return
            if (r.isEmpty()) return
            var afterLayout = false
            var handle = ""
            var nameAfter = ""
            var nameFirst = ""
            for (g in r) {
                if (g.code == 100 && g.value == "AcDbLayout") {
                    afterLayout = true
                    continue
                }
                if (g.code == 1 && g.value.isNotBlank()) {
                    if (nameFirst.isEmpty()) nameFirst = g.value
                    if (afterLayout) nameAfter = g.value
                }
                if (afterLayout && g.code == 330) handle = g.value.uppercase()
            }
            val name = nameAfter.ifEmpty { nameFirst }
            if (handle.isEmpty()) handle = r.lastOrNull { it.code == 330 }?.value?.uppercase() ?: ""
            if (handle.isNotEmpty() && name.isNotEmpty()) layoutByHandle[handle] = name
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
     * 把"图纸空间实体 + LAYOUT 名"拼成布局清单，并标出模型空间的顶层实体。
     *
     * LibreDWG 转出来的 DXF 有时没有 OBJECTS/LAYOUT，这时退化成一条叫"布局"的项，
     * 至少让用户能把图纸空间那堆图框单独拎出来看，而不是永远糊在模型空间上。
     */
    private fun buildLayouts(doc: CadDocument) {
        val n = doc.entities.size

        // 每条 LAYOUT 都挂在某个块记录上：*Model_Space 是模型页，其余（*Paper_Space*）是图纸页。
        // 布局名只认 LAYOUT 里 AcDbLayout 段之后的 1（前面的 1 可能是打印样式表名，常常是空的）。
        val modelOwners = HashSet<String>()
        val paperNames = LinkedHashMap<String, MutableList<Int>>()
        for ((owner, name) in layoutByHandle) {
            val rec = blockRecordNames[owner]
            if (rec != null && rec.equals("*Model_Space", true)) {
                modelOwners.add(owner)
            } else {
                paperNames.getOrPut(name) { ArrayList() }
            }
        }
        for ((handle, name) in blockRecordNames) {
            if (name.equals("*Model_Space", true)) modelOwners.add(handle)
        }

        val orphans = ArrayList<Int>(orphanPaper)
        val ownerLayout = HashMap<String, String>()
        for ((owner, name) in layoutByHandle) {
            if (!modelOwners.contains(owner)) ownerLayout[owner] = name
        }

        for ((owner, ranges) in ownerSets) {
            val name = ownerLayout[owner]
            if (name != null) {
                paperNames.getOrPut(name) { ArrayList() }.addAll(ranges)
                continue
            }
            if (modelOwners.contains(owner)) continue
            // 认不到 LAYOUT：纸面（67=1 或 *Paper_Space* 块）才算纸面实体，模型空间的归模型
            val blockName = blockRecordNames[owner]
            val isPaper = ownerPaper.contains(owner) ||
                (blockName != null && blockName.startsWith("*Paper_Space", ignoreCase = true))
            if (isPaper) {
                val first = paperNames.keys.firstOrNull()
                if (first != null) paperNames.getValue(first).addAll(ranges) else orphans.addAll(ranges)
            }
        }

        // 一页纸面都没认到：把这堆纸面实体归到一条"布局"，至少能单独看
        if (paperNames.isEmpty() && orphans.isNotEmpty()) {
            paperNames["布局"] = ArrayList(orphans)
            orphans.clear()
        }
        // 认不到布局的零散纸面实体，并入第一条具名布局，避免"看不见也选不到"
        if (orphans.isNotEmpty()) {
            val first = paperNames.keys.firstOrNull()
            if (first != null) paperNames.getValue(first).addAll(orphans)
            else paperNames["布局"] = ArrayList(orphans)
        }

        // 模型页 = 所有没被任何纸面布局占用的实体（布局视口要靠它把模型投影进纸面）
        val mask = BooleanArray(n) { true }
        for (list in paperNames.values) for (i in list) if (i in 0 until n) mask[i] = false
        var modelCount = 0
        for (b in mask) if (b) modelCount++
        val modelIndices = IntArray(modelCount)
        var k = 0
        for (i in 0 until n) if (mask[i]) modelIndices[k++] = i

        val layouts = ArrayList<CadLayout>()
        layouts.add(CadLayout("模型空间", isModel = true, entityIndices = modelIndices))
        for ((name, list) in paperNames) {
            layouts.add(
                CadLayout(name, isModel = false, entityIndices = list.sorted().distinct().toIntArray())
            )
        }

        doc.layouts.clear()
        doc.layouts.addAll(layouts)
        doc.modelMask = mask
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
                    when (recordType) { "BLOCK_RECORD" -> applyBlockRecord(it); "STYLE" -> applyTextStyleRecord(it, doc); "LAYER" -> applyLayerRecord(it, doc) }
                }
                recordType = g.value
                record = when (g.value) {
                    "LAYER", "BLOCK_RECORD", "STYLE" -> mutableListOf()
                    "ENDSEC" -> return
                    else -> null
                }
            } else {
                record?.add(g)
            }
        }
    }

    /** Keep the original STYLE table data so the renderer can resolve the requested font. */
    private fun applyTextStyleRecord(rec: List<G>, doc: CadDocument) {
        val name = rec.firstOrNull { it.code == 2 }?.value?.trim().orEmpty()
        if (name.isEmpty()) return
        val font = rec.firstOrNull { it.code == 3 }?.value?.trim().orEmpty()
        val bigFont = rec.firstOrNull { it.code == 4 }?.value?.trim().orEmpty()
        val flags = rec.firstOrNull { it.code == 70 }?.value?.toIntOrNull() ?: 0
        doc.textStyles[name.uppercase()] = com.hongqi.cadtouch.model.CadTextStyle(
            name = name,
            fontFile = font,
            bigFontFile = bigFont,
            flags = flags
        )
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
            when (type) {
                "BLOCK" -> {
                    blockName = r.firstOrNull { it.code == 2 }?.value?.uppercase()
                    acc.clear()
                }
                "ENDBLK" -> {
                    blockName?.let { rawBlocks[it] = acc.toList() }
                    blockName = null
                    acc.clear()
                }
                else -> if (r.isNotEmpty()) acc.addAll(parseEntities(type, r))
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

        fun finishPolyline() {
            val h = polyHeader ?: return
            val layer = h.firstOrNull { it.code == 8 }?.value ?: "0"
            val color = h.firstOrNull { it.code == 62 }?.value?.toIntOrNull()?.let { abs(it) } ?: -1
            val flags = h.firstOrNull { it.code == 70 }?.value?.toIntOrNull() ?: 0
            val pts = ArrayList<Point2>(vertices.size)
            val bulges = ArrayList<Double>(vertices.size)
            for (v in vertices) {
                val x = v.firstOrNull { it.code == 10 }?.value?.toDoubleOrNull() ?: continue
                val y = v.firstOrNull { it.code == 20 }?.value?.toDoubleOrNull() ?: continue
                pts.add(Point2(x, y))
                bulges.add(v.firstOrNull { it.code == 42 }?.value?.toDoubleOrNull() ?: 0.0)
            }
            if (pts.size >= 2) {
                val closed = (flags and 1) != 0
                val start = doc.entities.size
                doc.entities.add(
                    PolylineEntity(layer, bulgePoints(pts, bulges, closed), closed, color)
                )
                noteOwner(h, start, doc.entities.size)
            }
            polyHeader = null
            vertices.clear()
        }

        fun flush() {
            val r = rec ?: return
            when (type) {
                "VERTEX" -> if (polyHeader != null) vertices.add(r)
                "SEQEND" -> finishPolyline()
                "POLYLINE" -> {
                    finishPolyline()
                    polyHeader = r
                }
                // ATTRIB 走通用分支：转成文字并按 330 owner 归入对应布局，
                // 不能再直接丢弃（旧实现顶层属性文字全部缺失）。
                else -> {
                    val start = doc.entities.size
                    doc.entities.addAll(parseEntities(type, r))
                    noteOwner(r, start, doc.entities.size)
                }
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

    // ---------------------------------------------------------------- 块定义解析

    /**
     * 把原始块定义变成可复用的 [CadBlock]，顺带算出每个块参照的世界包围盒。
     *
     * 递归只走"实体真正引用到的块"，没人引用的块定义直接丢掉。
     * 这一步很值：真实施工图里两千多个块定义绝大多数是历史垃圾，全留着既费内存
     * 又会让包围盒算错。
     */
    private fun resolveBlocks(doc: CadDocument) {
        val resolved = LinkedHashMap<String, CadBlock>()
        val boundsCache = HashMap<String, Bounds?>()
        val visiting = HashSet<String>()

        fun resolve(name: String): Bounds? {
            val key = name.uppercase()
            if (boundsCache.containsKey(key)) return boundsCache[key]
            if (!visiting.add(key)) return null          // 循环引用
            val raw = rawBlocks[key]
            if (raw == null) {
                visiting.remove(key)
                boundsCache[key] = null
                return null
            }
            var acc: Bounds? = null
            val out = ArrayList<CadEntity>(raw.size)
            for (e in raw) {
                if (e is InsertEntity) {
                    val childBounds = resolve(e.blockName)
                    val withBounds = if (childBounds == null) e
                    else e.copy(bounds = e.matrix.mapBounds(childBounds))
                    out.add(withBounds)
                    val b = withBounds.bounds
                    if (b != null) acc = acc?.union(b) ?: b
                } else {
                    out.add(e)
                    val b = Geo.boundsOf(e)
                    if (b != null) acc = acc?.union(b) ?: b
                }
            }
            visiting.remove(key)
            boundsCache[key] = acc
            resolved[key] = CadBlock(key, out, acc)
            return acc
        }

        // 先把顶层实体里的块参照都解析一遍（同时把包围盒补进 InsertEntity）
        val n = doc.entities.size
        for (i in 0 until n) {
            val e = doc.entities[i]
            if (e is InsertEntity) {
                val b = resolve(e.blockName)
                if (b != null) doc.entities[i] = e.copy(bounds = e.matrix.mapBounds(b))
            }
        }
        doc.blocks.putAll(resolved)
        rawBlocks.clear()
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

        /** 这个组码在记录里出现过没有（区分"没写"和"写了 0"） */
        fun h(code: Int) = g.any { it.code == code }

        /** 坐标合理性：上亿的坐标是解析错位的痕迹，画出来就是一根贯穿全图的长线 */
        fun sane(x: Double, y: Double) = abs(x) < 1e10 && abs(y) < 1e10

        /**
         * ATTRIB / ATTDEF 转成文字。
         *
         * - ATTRIB 是块参照带出的属性值（设备编号、尺寸标注值等），按自身插入点绘制：
         *   块定义内的坐标与同块其它文字同系，渲染时由 CadView 的 INSERT 矩阵统一变换；
         *   ENTITIES 段的则就是图纸坐标。定位方式与普通 TEXT 完全一致，不额外猜变换，
         *   避免属性文字相对块图形错位。
         * - ATTDEF 是块定义里的"标签模板"（如 XSIZE/按键名）。普通属性在 INSERT 后由
         *   ATTRIB 实例替代，若把模板也画出来，会把参数标签泄漏到成品图并和真实值重叠；
         *   只有常量属性（70 位 2）在成品里本就固定可见，才作为静态文字保留。
         * - 70 位 1 = 不可见属性（常见于 XSIZE/YSIZE 这类仅参与计算的参数），跳过。
         */
        fun attribEntity(isDefinition: Boolean): TextEntity? {
            val flags = i(70)
            if ((flags and 1) != 0) return null
            if (isDefinition && (flags and 2) == 0) return null
            val x = d(10)
            val y = d(20)
            if (!sane(x, y)) return null
            val sb = StringBuilder()
            // 多行属性的值可能由若干组码 3 分片，最后一组在 1。
            for (item in g) if (item.code == 3) sb.append(item.value)
            sb.append(s(1) ?: "")
            val raw = sb.toString()
            if (raw.isBlank()) return null
            val text = if (raw.contains('\\') || raw.contains('{')) cleanMText(raw) else raw.trim()
            if (text.isBlank()) return null
            val hgt = d(40, 2.5).let { if (it <= 0) 2.5 else it }
            val wf = d(41, 1.0).let { if (it in 0.05..10.0) it else 1.0 }
            return TextEntity(
                byLayer, Point2(x, y), hgt, text, d(50), colorAci, handle,
                widthFactor = wf,
                styleName = s(7)?.ifBlank { "STANDARD" } ?: "STANDARD"
            )
        }

        return when (type) {
            // 起点/终点缺失时不许补 0：补出来的线全从世界原点射出去，画面上就是一片"扇形长线"
            "LINE" -> {
                if (!h(10) || !h(20) || !h(11) || !h(21)) emptyList()
                else if (!sane(d(10), d(20)) || !sane(d(11), d(21))) emptyList()
                else listOf(
                    LineEntity(byLayer, Point2(d(10), d(20)), Point2(d(11), d(21)), colorAci, handle)
                )
            }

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
                val bulges = ArrayList<Double>()
                var x: Double? = null
                var bulge = 0.0
                for (item in g) {
                    when (item.code) {
                        10 -> x = item.value.toDoubleOrNull()
                        20 -> {
                            val y = item.value.toDoubleOrNull()
                            if (x != null && y != null) {
                                pts.add(Point2(x!!, y))
                                bulges.add(bulge)
                                bulge = 0.0
                            }
                        }
                        42 -> bulge = item.value.toDoubleOrNull() ?: 0.0
                    }
                }
                if (pts.size >= 2) {
                    val closed = (i(70) and 1) != 0
                    listOf(PolylineEntity(byLayer, bulgePoints(pts, bulges, closed), closed, colorAci, handle))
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
                // 组码 41 是字宽因子（0.7/0.8 很常见），丢了字就比原图宽
                val wf = d(41, 1.0).let { if (it in 0.05..10.0) it else 1.0 }
                listOf(
                    TextEntity(
                        byLayer, Point2(d(10), d(20)), h, content, d(50), colorAci, handle,
                        widthFactor = wf,
                        styleName = s(7)?.ifBlank { "STANDARD" } ?: "STANDARD"
                    )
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
                // 组码 41 是参考矩形宽度：有它就按宽度折行，没有就只认 \P
                val boxW = d(41, 0.0).let { if (it > 0 && it.isFinite()) it else 0.0 }
                // 43 = 行距系数（1.0 单倍）。v1.0.31 直接信这个值翻车了：LibreDWG 写出来的
                // 43 常是几十上百（这份图里 255.3 / 188.2 / 37.4 都有），乘上去行距炸到 4 倍。
                // 现在只认 0.7~2.2 这个合理区间，超出就当没写。
                val rawSp = d(43, 1.0)
                val lineSp = if (rawSp.isFinite() && rawSp in 0.7..2.2) rawSp else 1.0
                if (text.isBlank()) emptyList()
                else listOf(
                    TextEntity(
                        byLayer, Point2(d(10), d(20)), h, text, d(50), colorAci, handle,
                        boxWidth = boxW, lineSpacing = lineSp,
                        styleName = s(7)?.ifBlank { "STANDARD" } ?: "STANDARD"
                    )
                )
            }

            "ATTRIB" -> listOfNotNull(attribEntity(isDefinition = false))

            "ATTDEF" -> listOfNotNull(attribEntity(isDefinition = true))

            "ELLIPSE" -> {
                val cx = d(10)
                val cy = d(20)
                val mx = d(11)
                val my = d(21)
                val ratio = d(40, 1.0).let { if (it <= 0) 1.0 else it }
                val start = d(41, 0.0)
                val end = d(42, Math.PI * 2)
                val majorLen = hypot(mx, my)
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

            // 样条：按 NURBS（de Boor）真实采样，老实现直接把控制点连成折线，弧线墙是歪的
            "SPLINE" -> {
                val ctrl = ArrayList<Point2>()
                val fit = ArrayList<Point2>()
                val knots = ArrayList<Double>()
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
                        40 -> item.value.toDoubleOrNull()?.let { knots.add(it) }
                    }
                }
                val degree = i(71, 3).coerceIn(1, 3)
                val curve = when {
                    ctrl.size >= degree + 1 -> nurbsSample(ctrl, knots, degree)
                    fit.size >= 2 -> fit
                    ctrl.size >= 2 -> ctrl
                    else -> emptyList()
                }
                if (curve.size >= 2) listOf(PolylineEntity(byLayer, curve, false, colorAci, handle))
                else emptyList()
            }

            // 填充：只画边界轮廓（只读看图够用，不解析图案线）
            //
            // v1.0.17 重写。老实现把所有 10/20 一律当轮廓顶点连起来，可 HATCH 里这个
            // 组码含义随上下文变：折线边是顶点、直线边是起点（终点在 11/21）、圆弧边是
            // **圆心**，末尾 98 之后还是"种子点"。混起来之后轮廓里跳进圆心和种子点，
            // 整块填充被拉成横穿图纸的长线——用户说的"扇形长线"就是它（一个块里几十个
            // 填充全朝同一个点放射）。现在按 92 的路径类型分开解析：折线路径取顶点，
            // 边路径按 72 的边类型取两端／采样圆弧；97（源对象）、98（种子点）之后不参与。
            "HATCH" -> {
                val result = ArrayList<PolylineEntity>(4)
                var path = ArrayList<Point2>(16)
                var i = 0
                fun flush() {
                    if (path.size >= 3 && path.size <= 4000) {
                        result.add(PolylineEntity(byLayer, ArrayList(path), true, colorAci, handle))
                    }
                    path = ArrayList(16)
                }
                fun num(at: Int): Double? = g.getOrNull(at)?.value?.toDoubleOrNull()
                while (i < g.size) {
                    val item = g[i]
                    if (item.code == 97 || item.code == 98) { flush(); break }
                    if (item.code != 92) { i++; continue }
                    flush()
                    val flags = item.value.toIntOrNull() ?: 0
                    var j = i + 1
                    // 92 的位含义：1=外部、2=折线路径、4=derived、8=文字框、16=最外层。
                    // v1.0.31：折线路径是 bit 2，之前按 bit 4（derived）判，
                    // 结果 92=5 的边路径被当成折线读、92=3 的折线路径被当成边路径读，
                    // 两边都把圆心/种子点串进轮廓，画出一个点放射出去的扇形长线。
                    if (flags and 2 != 0) {
                        // 折线路径：72 有无凸度、73 是否闭合、93 顶点数，随后是顶点
                        while (j < g.size && g[j].code != 93 && g[j].code != 97 && g[j].code != 98) j++
                        var count = 0
                        if (j < g.size && g[j].code == 93) { count = g[j].value.toIntOrNull() ?: 0; j++ }
                        var got = 0
                        while (j < g.size && got < count && g[j].code != 97 && g[j].code != 98) {
                            if (g[j].code == 10) {
                                val x = num(j)
                                val y = num(j + 1)?.takeIf { g.getOrNull(j + 1)?.code == 20 }
                                if (x != null && y != null) { path.add(Point2(x, y)); got++ }
                                j += 2
                            } else j++
                        }
                    } else {
                        // 边路径：72 = 边类型（1 直线 / 2 圆弧 / 3 折线）
                        while (j < g.size && g[j].code != 97 && g[j].code != 98 && g[j].code != 92) {
                            if (g[j].code != 72) { j++; continue }
                            val kind = g[j].value.toIntOrNull() ?: 0
                            var sx: Double? = null
                            var sy: Double? = null
                            var ex: Double? = null
                            var ey: Double? = null
                            var cx: Double? = null
                            var cy: Double? = null
                            var r = 0.0
                            var a0 = 0.0
                            var a1 = 0.0
                            val verts = ArrayList<Point2>(8)
                            var vertX: Double? = null
                            var k = j + 1
                            while (k < g.size) {
                                val c = g[k].code
                                if (c == 72 || c == 92 || c == 93 || c == 97 || c == 98) break
                                val v = g[k].value.toDoubleOrNull()
                                when (c) {
                                    10 -> if (kind == 2) cx = v else if (kind == 3) vertX = v else sx = v
                                    20 -> when {
                                        kind == 2 -> cy = v
                                        kind == 3 -> if (vertX != null && v != null) {
                                            verts.add(Point2(vertX!!, v))
                                        }
                                        else -> sy = v
                                    }
                                    11 -> ex = v
                                    21 -> ey = v
                                    40 -> if (v != null) r = v
                                    50 -> if (v != null) a0 = v
                                    51 -> if (v != null) a1 = v
                                }
                                k++
                            }
                            when (kind) {
                                1 -> if (sx != null && sy != null && ex != null && ey != null) {
                                    path.add(Point2(sx!!, sy!!))
                                    path.add(Point2(ex!!, ey!!))
                                }
                                2 -> if (cx != null && cy != null && r > 0) {
                                    var sweep = (a1 - a0) % 360.0
                                    if (sweep <= 0) sweep += 360.0
                                    val steps = (sweep / 15.0).toInt().coerceIn(2, 24)
                                    for (t in 0..steps) {
                                        val ang = Math.toRadians(a0 + sweep * t / steps)
                                        path.add(Point2(cx!! + r * cos(ang), cy!! + r * sin(ang)))
                                    }
                                }
                                else -> if (verts.size >= 2) path.addAll(verts)
                            }
                            j = k
                        }
                    }
                    i = j
                }
                flush()
                result
            }

            // 引线：顶点序列（10/20 重复出现）
            "LEADER" -> {
                val pts = ArrayList<Point2>()
                var x: Double? = null
                for (item in g) {
                    if (item.code == 10) x = item.value.toDoubleOrNull()
                    else if (item.code == 20) {
                        val y = item.value.toDoubleOrNull()
                        if (x != null && y != null) pts.add(Point2(x!!, y))
                    }
                }
                if (pts.size >= 2) listOf(PolylineEntity(byLayer, pts, false, colorAci, handle))
                else emptyList()
            }

            // 块参照：只留变换矩阵，图元留在块定义里（v1.0.13 的核心改动）
            "INSERT" -> {
                val name = s(2)?.uppercase()
                if (name.isNullOrBlank()) emptyList()
                else {
                    val sx = d(41, 1.0).let { if (abs(it) < 1e-9) 1.0 else it }
                    val sy = d(42, 1.0).let { if (abs(it) < 1e-9) 1.0 else it }
                    listOf(
                        InsertEntity(
                            layer = byLayer,
                            blockName = name,
                            position = Point2(d(10), d(20)),
                            scaleX = sx,
                            scaleY = sy,
                            rotationRad = Math.toRadians(d(50)),
                            colorAci = colorAci,
                            handle = handle
                        )
                    )
                }
            }

            // 尺寸标注：几何都在匿名块 *Dxx 里，按块参照画
            "DIMENSION" -> {
                val name = s(2)?.uppercase()
                if (name.isNullOrBlank()) emptyList()
                else listOf(
                    InsertEntity(
                        layer = byLayer,
                        blockName = name,
                        position = Point2(d(10), d(20)),
                        colorAci = colorAci,
                        handle = handle
                    )
                )
            }

            // 表格（ACAD_TABLE）：格子线、单元格文字都装在它引用的匿名块 *Txx 里。
            // 块内坐标本来就是世界坐标，这里用单位变换直接引用；找不到块就安静跳过。
            "ACAD_TABLE" -> {
                val byName = s(2)?.trim().orEmpty()
                val byHandle = listOfNotNull(s(343), s(342))
                    .map { blockRecordNames[it.uppercase()] }
                    .firstOrNull { !it.isNullOrBlank() }
                val name = byName.ifBlank { byHandle.orEmpty() }.uppercase()
                if (name.isBlank()) {
                    if (warnings.add("表格内容缺失：ACAD_TABLE 未带块引用（DWG→DXF 时丢的），只能跳过")) {
                        tablesWithoutBlock++
                    }
                    emptyList()
                } else listOf(
                    InsertEntity(
                        layer = byLayer,
                        blockName = name,
                        // v1.0.31：位置取表格自己的 10/20。原来写死 (0,0)，
                        // 一旦块内坐标是相对表格原点的，整张表会被搬到图纸原点去。
                        position = Point2(d(10), d(20)),
                        colorAci = colorAci,
                        handle = handle
                    )
                )
            }

            // 布局视口：纸面空间只有靠它才能看到模型内容
            "VIEWPORT" -> {
                // DXF 里 40 是视口高、41 是视口宽；早先按 40=宽 读，非方形视口会横竖颠倒
                val h = d(40)
                val w = d(41)
                val id = i(69)
                // id=1 是纸面整体视口，画它等于 1:1 把模型糊在图纸上，跳过
                if (w <= 0 || h <= 0 || id == 1) emptyList()
                else listOf(
                    ViewportEntity(
                        layer = byLayer,
                        center = Point2(d(10), d(20)),
                        width = w,
                        height = h,
                        // group 12/22 是 DCS 视图中心；group 17/27 是 WCS 目标点。
                        viewCenter = Point2(d(12), d(22)),
                        viewHeight = d(45),
                        rotationRad = Math.toRadians(d(51)),
                        viewTarget = Point2(d(17), d(27)),
                        colorAci = colorAci,
                        handle = handle
                    )
                )
            }

            else -> {
                if (type !in SILENT_TYPES) warnings.add("跳过不支持图元：$type")
                emptyList()
            }
        }
    }

    /** 记下 CLASSES 里的自定义类名（只关心天正/建筑系那批），用于给出"为什么看不到"的提示 */
    private fun readClasses(cur: Cursor) {
        while (true) {
            val g = cur.next() ?: return
            if (g.code == 0 && g.value == "ENDSEC") return
            if (g.code == 0 && g.value == "CLASS") {
                // CLASS 记录里 1 号组码是类名
                while (true) {
                    val x = cur.next() ?: return
                    if (x.code == 0) {
                        if (x.value == "CLASS" || x.value == "ENDSEC") {
                            if (x.value == "ENDSEC") return
                            break
                        }
                        break
                    }
                    if (x.code == 1) {
                        val cn = x.value.trim()
                        if (cn.startsWith("TCH_") || cn.startsWith("AEC_") ||
                            cn.startsWith("WALL") || cn == "TCH_KERNAL"
                        ) customClasses.add(cn)
                    }
                }
            }
        }
    }

    /**
     * 凸度（bulge）展开：把多段线的圆弧段采样成折线点。
     * bulge = tan(θ/4)，正数逆时针、负数顺时针；老实现直接丢掉凸度，圆角全变直角。
     */
    private fun bulgePoints(pts: List<Point2>, bulges: List<Double>, closed: Boolean): List<Point2> {
        if (pts.size < 2) return pts
        val segCount = if (closed) pts.size else pts.size - 1
        val out = ArrayList<Point2>(pts.size * 2)
        out.add(pts[0])
        for (k in 0 until segCount) {
            val a = pts[k]
            val b = pts[(k + 1) % pts.size]
            val bulge = bulges.getOrElse(k) { 0.0 }
            if (abs(bulge) < 1e-9) {
                out.add(b)
                continue
            }
            val theta = 4.0 * atan(bulge)
            val dx = b.x - a.x
            val dy = b.y - a.y
            val chord = hypot(dx, dy)
            if (chord < 1e-12) {
                out.add(b)
                continue
            }
            val radius = chord / (2.0 * abs(sin(theta / 2.0)))
            val mx = (a.x + b.x) / 2.0
            val my = (a.y + b.y) / 2.0
            val nx = -dy / chord
            val ny = dx / chord
            val h = radius * cos(theta / 2.0)
            val sign = if (theta > 0) 1.0 else -1.0
            val cx = mx + nx * h * sign
            val cy = my + ny * h * sign
            val a0 = kotlin.math.atan2(a.y - cy, a.x - cx)
            val steps = max(4, minOf(24, (abs(theta) * 8).toInt()))
            for (t in 1..steps) {
                val ang = a0 + theta * t / steps
                out.add(Point2(cx + radius * cos(ang), cy + radius * sin(ang)))
            }
        }
        return out
    }

    /**
     * NURBS 采样（de Boor 算法）。
     * knots 数量不对（LibreDWG 有时不写）就退化成夹紧均匀节点向量。
     */
    private fun nurbsSample(ctrl: List<Point2>, knotsIn: List<Double>, degree: Int): List<Point2> {
        val n = ctrl.size
        val p = degree.coerceAtMost(n - 1)
        val knots = ArrayList<Double>(n + p + 2)
        if (knotsIn.size == n + p + 2) {
            knots.addAll(knotsIn)
        } else {
            for (i in 0..p) knots.add(0.0)
            val inner = n - p - 1
            for (i in 1..inner) knots.add(i.toDouble() / (inner + 1))
            for (i in 0..p) knots.add(1.0)
        }
        val uStart = knots[p]
        val uEnd = knots[n]
        if (uEnd <= uStart) return ctrl

        val samples = (n * 4).coerceIn(8, 400)
        val out = ArrayList<Point2>(samples + 1)
        val d = Array(p + 1) { Point2(0.0, 0.0) }
        for (s in 0..samples) {
            val u = uStart + (uEnd - uStart) * s / samples
            var k = p
            for (i in p until n) {
                if (u >= knots[i] && u <= knots[i + 1]) {
                    k = i
                    break
                }
                if (u > knots[i + 1]) k = i + 1
            }
            k = k.coerceIn(p, n - 1)
            for (j in 0..p) d[j] = ctrl[(k - p + j).coerceIn(0, n - 1)]
            for (r in 1..p) {
                for (j in p downTo r) {
                    val denom = knots[k + 1 + j - r] - knots[k + j - p]
                    val alpha = if (abs(denom) < 1e-12) 0.0 else (u - knots[k + j - p]) / denom
                    d[j] = Point2(
                        (1 - alpha) * d[j - 1].x + alpha * d[j].x,
                        (1 - alpha) * d[j - 1].y + alpha * d[j].y
                    )
                }
            }
            out.add(d[p])
        }
        return out
    }

    private fun cleanMText(raw: String): String {
        var s = raw
        // 段落符只有大写 \P 是换行。v1.0.31：以前把小写 \p 也当换行，
        // 于是 \pxt0.888 这种段落格式串被劈成"一个空行 + xt0.888"，
        // 说明文字整段被拆成碎片、行距全乱——用户看到的"文字挤成一团"。
        s = s.replace("\\P", "\n")
        s = s.replace("\\~", " ")
        s = s.replace("\\\\", "\u0001")
        s = s.replace("\\{", "{").replace("\\}", "}")
        // 带分号的格式串：\fSimSun|b0|i0|c134|p2;  \H0.9x;  \pi-3.3,l3.3;
        s = Regex("\\\\[A-Za-z][^\\\\{}]*;").replace(s, "")
        // 不带分号的短参数码：\pxt0.888  \pxqc  \W1.2  \A1  \C3  \Q15  \L  \O
        s = Regex("\\\\[A-Za-z][-+.0-9,A-Za-z]*x?").replace(s, "")
        // 去掉堆叠与花括号
        s = s.replace("{", "").replace("}", "")
        return s.replace("\u0001", "\\").trim()
    }

    private companion object {
        /** 这些是结构标记或明确不画的图元，不当成"缺功能"报警 */
        val SILENT_TYPES = setOf(
            "HATCH", "VIEWPORT", "ATTDEF", "SEQEND", "VERTEX", "BLOCK", "ENDBLK",
            "ENDSEC", "SECTION", "TABLE", "ENDTAB", "LAYER", "STYLE", "LTYPE",
            "MLEADER", "WIPEOUT", "HELIX", "REGION", "3DSOLID",
            "BODY", "MULTILEADER", "OLE2FRAME", "IMAGE", "PDFUNDERLAY", "XLINE", "RAY"
        )
    }
}
