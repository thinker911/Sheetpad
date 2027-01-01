package com.hongqi.cadtouch.io

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.hongqi.cadtouch.model.CadDocument
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/**
 * 文件读写：负责"系统文件选择器的 Uri" ↔ "本地可随机读写的文件"，
 * 并把 DWG / DXF / PDF / ZIP 分派到对应的处理路径。
 *
 * 压缩包处理策略（v1.3 改）：不再一次性全解压平铺，
 * 而是建索引交给界面，一层一层点进去、点哪个解哪个；包里套包也能继续进。
 *
 * 所有解析都在后台线程调用（见 MainActivity 的 coroutine）。
 */
class CadFileIo {

    sealed class OpenResult {
        class Drawing(val doc: CadDocument, val warnings: List<String>, val name: String) : OpenResult()

        /** 压缩包：交给界面逐层浏览，用户点哪张再解哪张 */
        class Archive(val book: ArchiveBook) : OpenResult() {
            val archiveName: String get() = book.displayName
        }
    }

    /** 打开文件；失败抛 IOException，消息可直接展示给用户 */
    fun open(context: Context, uri: Uri): OpenResult {
        val displayName = queryDisplayName(context, uri) ?: "drawing.dxf"
        val ext = displayName.substringAfterLast('.', "").lowercase()

        val cacheDir = File(context.cacheDir, "cad_import").apply { mkdirs() }
        val local = File(cacheDir, safeName(displayName))
        copyToLocal(context, uri, local)

        // 压缩包：ZIP / RAR / 7Z 都按文件头魔数判定，不信扩展名
        val kind = ArchiveBook.detect(local)
        val looksArchive = kind != ArchiveKind.UNKNOWN || ext in ARCHIVE_EXT

        if (looksArchive) {
            val book = ArchiveBook.open(local, displayName)
            if (book.drawingCount == 0 && book.archiveCount == 0) {
                throw IOException(
                    "这个压缩包里没有 DWG / DXF / PDF，也没有子压缩包。\n" +
                        "包内共有 ${book.entryCount} 个文件，确认一下是不是选错了包。"
                )
            }
            // 根目录就孤零零一张图时，直接打开，少点一次
            book.singleRootDrawing()?.let { return openArchiveItem(context, book, it) }
            return OpenResult.Archive(book)
        }

        return openLocal(local, displayName, conversionCacheDir = File(context.cacheDir, "dwg_conversion_cache"))
    }

    /**
     * 打开压缩包里的某一个条目（用户点中的那个）。
     * 只在此时解压这一个文件；如果它本身是 zip，就再建一层索引继续浏览。
     */
    fun openArchiveItem(context: Context, book: ArchiveBook, item: ZipItem): OpenResult {
        val cacheDir = File(context.cacheDir, "cad_import").apply { mkdirs() }
        val dir = File(cacheDir, "item_${System.currentTimeMillis()}").apply { mkdirs() }
        val f = book.extract(item, dir)

        // 包里套包：解出来的东西也可能是 ZIP / RAR / 7Z，同样按魔数认
        val innerKind = ArchiveBook.detect(f)
        if (item.isNestedArchive || innerKind != ArchiveKind.UNKNOWN) {
            val inner = ArchiveBook.open(f, item.name)
            if (inner.drawingCount == 0 && inner.archiveCount == 0) {
                throw IOException("「${item.name}」里没有 DWG / DXF / PDF 图纸")
            }
            inner.singleRootDrawing()?.let { return openArchiveItem(context, inner, it) }
            return OpenResult.Archive(inner)
        }
        return openLocal(f, item.name, conversionCacheDir = File(context.cacheDir, "dwg_conversion_cache"))
    }

    /**
     * 打开一个本地文件（压缩包解出来的也走这里）。
     * displayName 只用于界面显示，真实解析以内容头 / 扩展名为准。
     */
    fun openLocal(
        file: File,
        displayName: String = file.name,
        onProgress: ((Int) -> Unit)? = null,
        conversionCacheDir: File? = null
    ): OpenResult {
        val ext = displayName.substringAfterLast('.', "").lowercase()

        // PDF 走独立的阅读内核（libs/pdfreader），CAD 这边不再接底图
        if (ext == "pdf" || (ext.isBlank() && looksLikePdf(file))) {
            throw IOException("这是 PDF，请用 PDF 阅读器打开")
        }

        val isDwg = when (ext) {
            "dwg" -> true
            "dxf" -> false
            else -> looksLikeDwg(file)
        }

        if (isDwg) {
            // 原生直写目前保持关闭：C++ 端尚未覆盖完整图元、布局、文字样式和块元数据。
            // 不完整结果即使更快也会造成缺图；待原生输出与 CadBinary v5 对齐并通过完整性
            // 对照测试后，才允许启用。当前始终走完整 DWG→DXF→DxfReader 回退基准。
            if (false) {
                val nativeDoc = tryNative(file, displayName, onProgress)
                if (nativeDoc != null) {
                    return OpenResult.Drawing(nativeDoc, emptyList(), displayName)
                }
            }

            // SHA-256 内容指纹同时用于转换缓存和解析结果缓存。解析缓存版本独立递增：
            // DxfReader 的语义或 CadBinary 的字段格式变化时，旧快照自动失效。
            val cacheKey = conversionCacheDir?.let { dwgCacheKey(file) }
            val parsedCache = if (cacheKey != null && conversionCacheDir != null) {
                File(conversionCacheDir, "${cacheKey}_parsed_v${DWG_PARSE_CACHE_REVISION}_cadbin_v${CadBinary.VERSION}.bin")
            } else null
            if (parsedCache != null && parsedCache.isFile && parsedCache.length() > 0L) {
                val cachedDoc = runCatching { CadBinary.read(parsedCache) }.getOrNull()
                if (cachedDoc != null && cachedDoc.entities.isNotEmpty()) {
                    cachedDoc.sourceFormat = "DWG"
                    cachedDoc.sourceName = displayName
                    parsedCache.setLastModified(System.currentTimeMillis())
                    onProgress?.invoke(100)
                    android.util.Log.i(
                        "SheetpadDwgDiag",
                        "file=${displayName.take(80)} inputBytes=${file.length()} " +
                            "parsedCacheHit=true entities=${cachedDoc.entities.size} blocks=${cachedDoc.blocks.size}"
                    )
                    return OpenResult.Drawing(cachedDoc, emptyList(), displayName)
                }
                // 版本不符、截断或校验失败：删除坏快照，继续走原始完整解析链路。
                runCatching { parsedCache.delete() }
            }
            val cachedDxf = if (cacheKey != null && conversionCacheDir != null) {
                File(conversionCacheDir, "$cacheKey.dxf").takeIf { it.isFile && it.length() > 0L }
            } else null
            if (!DwgBridge.isAvailable && cachedDxf == null) {
                throw IOException(
                    "这台设备没能加载 DWG 解码库（LibreDWG），可能是 CPU 架构不在支持范围内。\n" +
                        "本包内置 arm64-v8a 与 armeabi-v7a 两种；\n" +
                        "临时办法：把图纸另存为 DXF 后再打开，其它功能不受影响。"
                )
            }
            val cacheHit = cachedDxf != null
            if (cacheHit) cachedDxf?.setLastModified(System.currentTimeMillis())
            val dxfFile = cachedDxf ?: try {
                File.createTempFile("converted_", ".dxf")
            } catch (t: Throwable) {
                File(file.parentFile ?: file, "converted_${System.currentTimeMillis()}.dxf")
            }
            onProgress?.invoke(0)
            val convertStartedAt = System.currentTimeMillis()
            var code = if (cacheHit) 0 else DwgBridge.dwgToDxf(file.absolutePath, dxfFile.absolutePath)
            var convertMs = 0L
            // v1.0.17：读大图失败后重试一次。
            // LibreDWG 在手机上读 70 万级图元的图纸时会因为瞬时内存压力在读取阶段报
            // INTERNALERROR（错误码 1000 + 别的位，例如 39MB 那张的 1444），
            // 第一次尝试那批中间结构被系统回收之后，第二次往往就能读完。
            if (!cacheHit && code != 0 && (!dxfFile.exists() || dxfFile.length() == 0L)) {
                runCatching { dxfFile.delete() }
                System.gc()
                System.runFinalization()
                runCatching { Thread.sleep(250) }
                onProgress?.invoke(0)
                code = DwgBridge.dwgToDxf(file.absolutePath, dxfFile.absolutePath)
            }
            if (!cacheHit) convertMs = System.currentTimeMillis() - convertStartedAt
            // 非空转换结果以 .part 暂存后改名，避免中断时留下可命中的半文件。
            if (!cacheHit && dxfFile.exists() && dxfFile.length() > 0L && conversionCacheDir != null && cacheKey != null) {
                runCatching {
                    conversionCacheDir.mkdirs()
                    val target = File(conversionCacheDir, "$cacheKey.dxf")
                    val part = File(conversionCacheDir, "$cacheKey.dxf.part")
                    dxfFile.copyTo(part, overwrite = true)
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                    pruneDwgConversionCache(conversionCacheDir, target)
                }
            }
            // LibreDWG 的写出返回值是"错误位掩码"：1444 这类非致命位（个别对象不认识、
            // 个别段缺失）文本照样写出来了。老实现只要非 0 就抛错，等于把一份能用的 DXF 判死，
            // 38MB 天正图就是这么被挡在门外的。改成"文件有内容就继续解析"。
            if (!dxfFile.exists() || dxfFile.length() == 0L) {
                throw IOException(dwgConvertFailureMessage(code))
            }
            // LibreDWG 写长文字时按 250 字节切块（组码 3），切点会落在汉字中间：
            // 一个汉字变成「半个字节序列 + \r\n  3\r\n + 剩下的字节」，解码出来就是两个 U+FFFD，
            // 手机上显示成一串 ◆?（用户反馈"符号不对"）。这里先做一遍字节级缝合。
            val repaired = repairSplitUtf8(dxfFile) ?: dxfFile
            val reader = DxfReader().also { it.onProgress = onProgress }
            val parseStartedAt = System.currentTimeMillis()
            val doc = try {
                reader.readFile(repaired)
            } catch (t: Throwable) {
                // 损坏的缓存不能反复命中；下次打开时会重新执行 DWG 转换。
                if (cacheKey != null && conversionCacheDir != null) {
                    File(conversionCacheDir, "$cacheKey.dxf").delete()
                }
                throw t
            }
            val parseMs = System.currentTimeMillis() - parseStartedAt
            doc.sourceFormat = "DWG"
            doc.sourceName = displayName
            val dxfBytes = dxfFile.length()
            val dxfKb = dxfBytes / 1024
            // Avoid three additional full-entity passes just to assemble diagnostic log maps.
            // Keep lightweight timing and document-size metrics; detailed breakdown belongs in profiling builds.
            android.util.Log.i(
                "SheetpadDwgDiag",
                "file=${displayName.take(80)} inputBytes=${file.length()} dxfBytes=${dxfBytes} " +
                    "convertMs=${convertMs} parseMs=${parseMs} code=${code} " +
                    "entities=${doc.entities.size} blocks=${doc.blocks.size} " +
                    "textStyles=${doc.textStyles.size} warnings=${reader.collectedWarnings().size}"
            )
            if (!cacheHit) dxfFile.delete()
            if (repaired !== dxfFile) repaired.delete()
            // 转出来了却一个图形都没有 = 打开必然一片空白，与其让用户对着白屏发呆，不如说清楚
            if (doc.entities.isEmpty()) {
                if (cacheKey != null && conversionCacheDir != null) {
                    File(conversionCacheDir, "$cacheKey.dxf").delete()
                }
                throw IOException(
                    "「$displayName」转成 DXF 了（${dxfKb} KB，转换码 $code），但一个图形都没解析出来。\n" +
                        "常见原因：图纸加了密码、只有外部参照（XREF）、或版本格式太特殊。\n" +
                        "建议在电脑上另存为 DXF 后再打开，其它功能不受影响。"
                )
            }
            // 只缓存成功解析且含有顶层图元的完整 CadDocument；原始 DXF 缓存仍保留，
            // 快照损坏或版本升级时可无损回退，不会再次触发 DWG 转换。
            if (parsedCache != null && reader.collectedWarnings().isEmpty()) {
                runCatching {
                    CadBinary.write(doc, parsedCache)
                    parsedCache.setLastModified(System.currentTimeMillis())
                    pruneDwgConversionCache(conversionCacheDir!!, parsedCache)
                }.onFailure { error ->
                    android.util.Log.w("SheetpadDwgDiag", "parsed snapshot cache write failed", error)
                    runCatching { File(parsedCache.parentFile, parsedCache.name + ".part").delete() }
                }
            }
            return OpenResult.Drawing(doc, reader.collectedWarnings(), displayName)
        }

        val reader = DxfReader().also { it.onProgress = onProgress }
        val doc = reader.readFile(file)
        doc.sourceFormat = "DXF"
        doc.sourceName = displayName
        return OpenResult.Drawing(doc, reader.collectedWarnings(), displayName)
    }


    /**
     * 原生直写通道。失败（老版本 so 缺失、加密图纸、一个图元都没解出来）返回 null，
     * 调用方自然回退到 DXF 中转的通道。
     */
    private fun tryNative(
        file: File,
        displayName: String,
        onProgress: ((Int) -> Unit)?
    ): CadDocument? {
        if (!CadBinBridge.isAvailable) return null
        val bin = try {
            File.createTempFile("native_", ".bin")
        } catch (t: Throwable) {
            File(file.parentFile ?: file, "native_${System.currentTimeMillis()}.bin")
        }
        return try {
            onProgress?.invoke(10)
            val code = CadBinBridge.nativeDwgToCadBinary(file.absolutePath, bin.absolutePath)
            onProgress?.invoke(80)
            if (code != 0 || bin.length() == 0L) {
                null
            } else {
                val doc = CadBinary.read(bin)
                if (doc == null || doc.entities.isEmpty()) {
                    null
                } else {
                    doc.sourceFormat = "DWG"
                    doc.sourceName = displayName
                    onProgress?.invoke(100)
                    doc
                }
            }
        } catch (t: Throwable) {
            null
        } finally {
            bin.delete()
        }
    }

    /** 保存 DXF（返回写入字节数） */
    fun saveDxf(doc: CadDocument, context: Context, uri: Uri): Long {
        val tmp = File(context.cacheDir, "export.dxf")
        DxfWriter().write(doc, tmp)
        return copyToUri(context, tmp, uri).also { tmp.delete() }
    }

    /** 保存 DWG（依赖原生库，返回 null 表示不可用） */
    fun saveDwg(doc: CadDocument, context: Context, uri: Uri): Long? {
        if (!DwgBridge.isAvailable) return null
        val tmpDxf = File(context.cacheDir, "export.dxf")
        val tmpDwg = File(context.cacheDir, "export.dwg")
        DxfWriter().write(doc, tmpDxf)
        val code = DwgBridge.dxfToDwg(tmpDxf.absolutePath, tmpDwg.absolutePath)
        return try {
            if (code != 0 || !tmpDwg.exists() || tmpDwg.length() == 0L) null
            else copyToUri(context, tmpDwg, uri)
        } finally {
            tmpDxf.delete()
            tmpDwg.delete()
        }
    }

    // ------------------------------------------------------------ 压缩包
    // 解压、文件名编码校正、目录索引全部在 ArchiveBook.kt 里；
    // 这里只保留"打开包内某个条目"的入口（见上面的 openArchiveItem）。

    // ------------------------------------------------------------ 内部工具

    /**
     * 把 LibreDWG 的失败码翻译成用户能看懂的分类提示。
     *
     * C++ 桥在读阶段失败时返回 `100 + err`（err 是 dwg.h 里的位掩码），101/102 是写临时文件失败。
     * 位掩码见 dwg.h Dwg_Error：8192 OUTOFMEM 内存不足；4096 IOERROR 文件读写失败；
     * 其余位（INVALIDDWG / INVALIDTYPE / INVALIDEED / UNHANDLEDCLASS …）多为图纸版本过新、
     * 含不认识的自定义图元（如天正对象）或格式不兼容。早期版本把 100 以上一律说成"内存撑爆"，
     * 但像 3492 并不含 OUTOFMEM 位，实际是解码不兼容，不能按内存问题误导用户。
     */
    private fun dwgConvertFailureMessage(code: Int): String {
        val err = if (code >= 100) code - 100 else code
        val isIoFailure = code == 101 || code == 102 || (err and 4096) != 0
        val isOutOfMem = (err and 8192) != 0
        return when {
            isOutOfMem ->
                "图纸太大，解码时内存不够（错误码 $code）。\n" +
                    "已自动重试过一次仍失败，通常是图元量太多。\n" +
                    "建议在电脑上先另存为 DXF，或只导出当前楼层的平面后再打开。"
            isIoFailure ->
                "图纸文件读取失败（错误码 $code），可能被占用、路径不可读，或文件拷贝不完整。\n" +
                    "请确认文件已完整拷贝、未加密后再试；必要时在电脑上另存为 DXF 再打开。"
            else ->
                "这张图的版本或自定义图元（如天正对象）当前解码库读不出来（错误码 $code），不一定是文件损坏。\n" +
                    "建议在电脑上另存为 DXF（或天正先导出 T3 / 存为低版本 DWG）后再打开，其它功能不受影响。"
        }
    }

    /** SHA-256 + 转换缓存版本；不使用文件名或长度作为缓存身份。 */
    private fun dwgCacheKey(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(1 shl 20).use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "libredwg_v1_$hash"
    }

    /** 最多保留 512 MiB 的转换缓存，优先淘汰最久未使用的文件。 */
    private fun pruneDwgConversionCache(dir: File, keep: File) {
        val files = dir.listFiles { f ->
            f.isFile && (f.name.endsWith(".dxf") || f.name.endsWith(".bin"))
        }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        val limit = 512L * 1024L * 1024L
        for (candidate in files) {
            if (total <= limit) break
            if (candidate == keep) continue
            val size = candidate.length()
            if (candidate.delete()) total -= size
        }
    }

    private fun copyToLocal(context: Context, uri: Uri, target: File) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法读取所选文件")
        input.use { ins ->
            FileOutputStream(target).use { outs -> ins.copyTo(outs) }
        }
        if (target.length() == 0L) throw IOException("文件为空")
    }

    private fun copyToUri(context: Context, src: File, uri: Uri): Long {
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("无法写入目标位置")
        output.use { outs ->
            src.inputStream().use { ins -> ins.copyTo(outs) }
        }
        return src.length()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
            }
        }
        val path = uri.lastPathSegment ?: return null
        return path.substringAfterLast('/')
    }

    private fun safeName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        return if (cleaned.length > 80) cleaned.takeLast(80) else cleaned
    }

    /** DWG 文件头是 "AC10xx" 六字节 */
    private fun looksLikeDwg(file: File): Boolean = readHead(file, 6).startsWith("AC10")

    private fun looksLikePdf(file: File): Boolean = readHead(file, 4) == "%PDF"

    private fun readHead(file: File, n: Int): String = runCatching {
        val buf = ByteArray(n)
        file.inputStream().use { it.read(buf) }
        String(buf, Charsets.ISO_8859_1).trimEnd('\u0000')
    }.getOrDefault("")

    private companion object {
        /** DxfReader 语义变更时递增，避免旧解析结果被误当作新格式缓存。 */
        const val DWG_PARSE_CACHE_REVISION = 1

        /** 扩展名先看一遍；真正的判定还是靠 ArchiveBook.detect 读文件头 */
        val ARCHIVE_EXT = setOf("zip", "rar", "7z")
    }
    /**
     * 把被 LibreDWG 切块切断的 UTF-8 汉字缝回去。
     *
     * DXF 的 MTEXT 长文本按 250 字节一段用组码 3 存放，切点不看字符边界：
     * "在设备上" 可能被切成 "在" + 半个"设" + 组码标记 + 剩下的半个"设" + "备上"。
     * 解码后两个半截都是 U+FFFD，画出来就是一串 ◆?。
     *
     * 判定：标记前的字节构成一个"没写完的 UTF-8 序列"（前导字节位数比后面跟的续字节多），
     * 标记后的第一个字节是续字节（0x80~0xBF）—— 这就是被切开的那一个字符。
     * 此时把整段组码标记删掉，两半在字节层面自然接回一个完整汉字。
     *
     * 只做一遍顺序扫描，1MB 缓冲；没找到任何切点就返回 null，调用方直接用原文件。
     */
    private fun repairSplitUtf8(src: File): File? {
        val out = File.createTempFile("fixed_", ".dxf")
        val m3 = "\r\n  3\r\n".toByteArray(Charsets.UTF_8)
        val m1 = "\r\n  1\r\n".toByteArray(Charsets.UTF_8)
        var changed = false
        try {
            java.io.BufferedInputStream(java.io.FileInputStream(src), 1 shl 20).use { input ->
                java.io.BufferedOutputStream(java.io.FileOutputStream(out), 1 shl 20).use { outs ->
                    val CHUNK = 1 shl 20
                    val TAIL = 48
                    val buf = ByteArray(CHUNK)
                    var pending = ByteArray(0)
                    while (true) {
                        val n = input.read(buf)
                        val data = if (n <= 0) pending else pending + buf.copyOf(n)
                        val proc = if (n <= 0) data.size else maxOf(0, data.size - TAIL)
                        var i = 0
                        var emitFrom = 0
                        while (i < proc) {
                            val ml = when {
                                markerAt(data, i, m3) -> m3.size
                                markerAt(data, i, m1) -> m1.size
                                else -> 0
                            }
                            if (ml > 0 && splitHere(data, i, ml)) {
                                outs.write(data, emitFrom, i - emitFrom)
                                i += ml
                                emitFrom = i
                                changed = true
                                continue
                            }
                            // 第二种脏数据：DWG 里的单字节 Latin-1 字符（"53×33mm" 的 ×=0xD7）
                            // 原样混进了 UTF-8，解码成 U+FFFD 后显示成 ◆?。这里按 Latin-1 补成真正的字符。
                            if (ml == 0) {
                                val need = utf8Len(data, i)
                                if (need > 0) {
                                    i += need
                                } else {
                                    val b = data[i].toInt() and 0xFF
                                    if (b >= 0x80) {
                                        outs.write(data, emitFrom, i - emitFrom)
                                        outs.write(String(byteArrayOf(data[i]), Charsets.ISO_8859_1).toByteArray(Charsets.UTF_8))
                                        i++
                                        emitFrom = i
                                        changed = true
                                    } else {
                                        i++
                                    }
                                }
                            } else {
                                i++
                            }
                        }
                        if (proc > emitFrom) outs.write(data, emitFrom, proc - emitFrom)
                        pending = if (n <= 0) ByteArray(0) else data.copyOfRange(proc, data.size)
                        if (n <= 0) break
                    }
                }
            }
        } catch (t: Throwable) {
            runCatching { out.delete() }
            return null
        }
        if (!changed) {
            runCatching { out.delete() }
            return null
        }
        return out
    }

    /** 返回从 at 开始的一个合法 UTF-8 序列的字节数；不合法返回 0 */
    private fun utf8Len(data: ByteArray, at: Int): Int {
        val b = data[at].toInt() and 0xFF
        if (b < 0x80) return 1
        val need = when {
            b in 0xC2..0xDF -> 2
            b in 0xE0..0xEF -> 3
            b in 0xF0..0xF4 -> 4
            else -> return 0
        }
        if (at + need > data.size) return 0
        for (k in 1 until need) {
            val c = data[at + k].toInt() and 0xFF
            if (c < 0x80 || c > 0xBF) return 0
        }
        return need
    }

    private fun markerAt(data: ByteArray, at: Int, m: ByteArray): Boolean {
        if (at + m.size > data.size) return false
        for (k in m.indices) if (data[at + k] != m[k]) return false
        return true
    }

    /** 标记处是不是正好切开了一个 UTF-8 字符 */
    private fun splitHere(data: ByteArray, at: Int, markerLen: Int): Boolean {
        val after = at + markerLen
        if (after >= data.size) return false
        val next = data[after].toInt() and 0xFF
        if (next < 0x80 || next > 0xBF) return false
        if (at == 0) return false
        var c = 0
        var j = at - 1
        while (j >= 0 && c < 3) {
            val b = data[j].toInt() and 0xFF
            if (b in 0x80..0xBF) { c++; j-- } else break
        }
        if (j < 0) return false
        val lead = data[j].toInt() and 0xFF
        val need = when {
            lead in 0xC2..0xDF -> 2
            lead in 0xE0..0xEF -> 3
            lead in 0xF0..0xF4 -> 4
            else -> 0
        }
        if (need == 0) return false
        return c + 1 < need
    }
}
