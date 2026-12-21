package com.hongqi.cadtouch.io

import android.os.ParcelFileDescriptor
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import me.zhanghai.android.libarchive.ArchiveException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.util.zip.ZipFile

/** 支持的压缩格式 */
enum class ArchiveKind(val label: String) {
    ZIP("ZIP"),
    RAR("RAR"),
    SEVEN_Z("7Z"),
    UNKNOWN("压缩包")
}

/**
 * 压缩包里的一个条目（名字已做过编码校正）。
 *
 * @param path 包内完整路径，统一用 '/' 分隔，如 "二层/结构/平面图.dwg"
 * @param name 末级名字
 * @param isDir 是否是目录（目录是推导出来的，包里可能没有显式目录条目）
 * @param size 原始大小，目录或未知为 -1
 */
data class ZipItem(
    val path: String,
    val name: String,
    val isDir: Boolean,
    val size: Long
) {
    val ext: String get() = if (isDir) "" else name.substringAfterLast('.', "").lowercase()

    /** 包内还套着压缩包 */
    val isNestedArchive: Boolean get() = !isDir && ext in ARCHIVE_EXT

    /** 能直接画的文件 */
    val isDrawing: Boolean get() = !isDir && ext in DRAWING_EXT

    companion object {
        val DRAWING_EXT = setOf("dwg", "dxf", "pdf")
        val ARCHIVE_EXT = setOf("zip", "rar", "7z")
    }
}

/**
 * 一个压缩包的索引，支持 **ZIP / RAR4 / RAR5 / 7Z**。
 *
 * 两条后端：
 * - **ZIP** 走 JDK。只有 ZIP 会有中文名乱码问题：同时用 UTF-8 和 GB18030 各读一遍，
 *   按"名字像不像人话"打分选一套，而不是靠 catch 异常——Android 的 ZipFile
 *   遇到非法 UTF-8 只做替换、不抛异常，靠异常永远回退不到 GBK。
 * - **RAR / 7Z** 走 libarchive（原生库，ODA 之外最全的开源解压内核）。
 *   它能吃 RAR4、RAR5、7Z（LZMA / LZMA2 / XZ），名字按 UTF-8 交回来，天生不乱码。
 *   junrar / commons-compress 只能做 RAR4 和 7Z，手机上的 RAR 几乎都是 RAR5，所以换掉。
 *
 * 界面层只认 [children] / [startDir] / [singleRootDrawing] / [extract]，
 * 完全不知道底下是哪种格式。
 */
class ArchiveBook private constructor(
    val file: File,
    val displayName: String,
    val kind: ArchiveKind,
    private val zipCharset: Charset?,
    val items: List<ZipItem>
) {

    private val dirs: Set<String> = buildDirs(items)

    /** 包内可直接打开的图纸数 */
    val drawingCount: Int = items.count { it.isDrawing }

    /** 包内嵌套压缩包数 */
    val archiveCount: Int = items.count { it.isNestedArchive }

    /** 包内总条目（不含目录） */
    val entryCount: Int = items.count { !it.isDir }

    /** 列出某个目录下的直接子项：目录在前，再按名字排 */
    fun children(dir: String): List<ZipItem> {
        val out = ArrayList<ZipItem>()
        for (d in dirs) {
            if (parentOf(d) == dir) out.add(ZipItem(d, d.substringAfterLast('/'), true, -1))
        }
        for (i in items) {
            if (!i.isDir && parentOf(i.path) == dir) out.add(i)
        }
        return out.sortedWith(compareBy({ !it.isDir }, { it.name.lowercase() }))
    }

    /**
     * 起始目录。很多包外面还套着一层「XX项目图纸」的壳，
     * 若当前层只有一个子目录、且没有文件，就直接钻进去，省用户一次点击。
     */
    fun startDir(): String {
        var d = ""
        var guard = 0
        while (guard++ < 8) {
            val kids = children(d)
            if (kids.isEmpty()) return d
            val dirKids = kids.filter { it.isDir }
            val hasFile = kids.any { !it.isDir }
            if (dirKids.size == 1 && !hasFile) {
                d = dirKids.first().path
                continue
            }
            return d
        }
        return d
    }

    /** 根目录就孤零零一个图纸文件时，直接打开，不必再点一次 */
    fun singleRootDrawing(): ZipItem? {
        val root = children("")
        if (root.size != 1) return null
        val only = root.first()
        return if (!only.isDir && only.isDrawing) only else null
    }

    /** 把某个条目解到 targetDir，返回落地文件 */
    fun extract(item: ZipItem, targetDir: File): File {
        if (item.isDir) throw IOException("「${item.name}」是文件夹，请点进去再选图")
        targetDir.mkdirs()
        val safe = item.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "file" }
        val target = uniqueFile(targetDir, safe)

        try {
            when (kind) {
                ArchiveKind.ZIP -> extractZip(item, target)
                ArchiveKind.RAR, ArchiveKind.SEVEN_Z ->
                    NativeArchive.extract(file, item.path, item.name, target)
                ArchiveKind.UNKNOWN -> throw IOException("认不出这个压缩包的格式")
            }
        } catch (e: IOException) {
            target.delete()
            throw e
        } catch (e: Throwable) {
            target.delete()
            throw IOException(
                "解压「${item.name}」失败：包可能加了密码，或数据已损坏。\n（${e.javaClass.simpleName}）"
            )
        }

        if (!target.exists() || target.length() == 0L) {
            target.delete()
            throw IOException("「${item.name}」解出来是空文件，无法打开")
        }
        return target
    }

    // ------------------------------------------------------------ ZIP

    private fun extractZip(item: ZipItem, target: File) {
        val cs = zipCharset ?: Charsets.UTF_8
        ZipFile(file, cs).use { zf ->
            val entry = findZipEntry(zf, item.path)
                ?: throw IOException("包内找不到「${item.name}」，压缩包可能已被改动")
            zf.getInputStream(entry).use { ins -> FileOutputStream(target).use { ins.copyTo(it) } }
        }
    }

    private fun findZipEntry(zf: ZipFile, path: String): java.util.zip.ZipEntry? {
        val wanted = normalize(path)
        var fallback: java.util.zip.ZipEntry? = null
        val en = zf.entries()
        while (en.hasMoreElements()) {
            val e = en.nextElement()
            val n = normalize(e.name)
            if (n == wanted) return e
            if (fallback == null && n.equals(wanted, ignoreCase = true)) fallback = e
        }
        return fallback
    }

    companion object {

        /** 只读文件头几个字节判断真实格式——不看扩展名，改过名的包也能认 */
        fun detect(file: File): ArchiveKind {
            val h = ByteArray(8)
            val n = try {
                file.inputStream().use { it.read(h) }
            } catch (t: Throwable) {
                -1
            }
            if (n < 2) return ArchiveKind.UNKNOWN
            val b = h.map { it.toInt() and 0xFF }
            if (b[0] == 0x50 && b[1] == 0x4B) return ArchiveKind.ZIP            // "PK"
            if (b[0] == 0x52 && b[1] == 0x61 && b[2] == 0x72 && b[3] == 0x21) {
                return ArchiveKind.RAR                                           // "Rar!"（RAR4 / RAR5 同头）
            }
            if (n >= 6 && b[0] == 0x37 && b[1] == 0x7A && b[2] == 0xBC && b[3] == 0xAF &&
                b[4] == 0x27 && b[5] == 0x1C
            ) {
                return ArchiveKind.SEVEN_Z                                       // 7z\xBC\xAF\x27\x1C
            }
            return ArchiveKind.UNKNOWN
        }

        /** 打开压缩包并建立索引；读不出来抛 IOException，消息可直接展示 */
        fun open(file: File, displayName: String): ArchiveBook {
            if (!file.exists() || file.length() == 0L) throw IOException("压缩包为空或已丢失")

            val book = when (val kind = detect(file)) {
                ArchiveKind.ZIP -> openZip(file, displayName)
                ArchiveKind.RAR -> openNative(file, displayName, kind)
                ArchiveKind.SEVEN_Z -> openNative(file, displayName, kind)
                ArchiveKind.UNKNOWN -> throw IOException(
                    "这个文件不是 ZIP / RAR / 7Z 压缩包。\n" +
                        "如果是 TAR / GZ / 分卷包（.z01、.part1），请先在电脑上转成 ZIP 再传。"
                )
            }
            if (book.items.isEmpty()) throw IOException("压缩包里没有文件")
            return book
        }

        private fun openNative(file: File, displayName: String, kind: ArchiveKind): ArchiveBook {
            val pairs = try {
                NativeArchive.list(file)
            } catch (e: IOException) {
                throw e
            } catch (e: Throwable) {
                throw IOException(
                    "${kind.label} 读不出来：可能加了密码、是分卷包（.part1.rar / .r00），" +
                        "或文件传输时损坏了。\n请在电脑上解压后把图纸传过来。" +
                        "（${e.javaClass.simpleName}）"
                )
            }
            return ArchiveBook(file, displayName, kind, null, toItems(pairs))
        }

        private fun openZip(file: File, displayName: String): ArchiveBook {
            val utf8 = readZip(file, Charsets.UTF_8)
            val gb = readZip(file, Charset.forName("GB18030"))
            if (utf8.isEmpty() && gb.isEmpty()) {
                throw IOException("这个 ZIP 读不出来：可能加了密码，或文件已损坏。")
            }
            val charset: Charset
            val entries: List<Pair<String, Long>>
            if (utf8.isEmpty()) {
                charset = Charset.forName("GB18030"); entries = gb
            } else if (gb.isEmpty()) {
                charset = Charsets.UTF_8; entries = utf8
            } else {
                var scoreUtf8 = 0
                var scoreGb = 0
                val n = minOf(utf8.size, gb.size)
                for (i in 0 until n) {
                    scoreUtf8 += nameQuality(utf8[i].first)
                    scoreGb += nameQuality(gb[i].first)
                }
                if (scoreGb > scoreUtf8) {
                    charset = Charset.forName("GB18030"); entries = gb
                } else {
                    charset = Charsets.UTF_8; entries = utf8
                }
            }
            return ArchiveBook(file, displayName, ArchiveKind.ZIP, charset, toItems(entries))
        }

        private fun readZip(file: File, cs: Charset): List<Pair<String, Long>> = try {
            ZipFile(file, cs).use { zf ->
                val out = ArrayList<Pair<String, Long>>()
                val en = zf.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    if (!e.isDirectory) out.add(e.name to e.size)
                }
                out
            }
        } catch (t: Throwable) {
            emptyList()
        }

        private fun toItems(pairs: List<Pair<String, Long>>): List<ZipItem> =
            pairs.mapNotNull { (rawName, size) ->
                val p = normalize(rawName)
                if (p.isEmpty()) return@mapNotNull null
                if (shouldSkip(p)) return@mapNotNull null
                ZipItem(p, p.substringAfterLast('/'), false, size)
            }

        internal fun normalize(raw: String): String {
            var p = raw.replace('\\', '/').trim()
            while (p.startsWith("./")) p = p.removePrefix("./")
            p = p.trimStart('/').trimEnd('/')
            return p
        }

        /** macOS / Windows 自动生成的垃圾文件，列表里没必要污染视线 */
        private fun shouldSkip(p: String): Boolean {
            val lower = p.lowercase()
            if (lower.startsWith("__macosx/")) return true
            val fileName = lower.substringAfterLast('/')
            if (fileName.startsWith("._")) return true
            if (fileName == ".ds_store" || fileName == "thumbs.db" || fileName == "desktop.ini") return true
            return false
        }

        private fun buildDirs(items: List<ZipItem>): Set<String> {
            val out = LinkedHashSet<String>()
            for (i in items) {
                var p = parentOf(i.path)
                while (p.isNotEmpty()) {
                    out.add(p)
                    p = parentOf(p)
                }
            }
            return out
        }

        /**
         * 名字像不像人话。
         * 判据来自实测：GBK 中文名按 UTF-8 解 → 大量 U+FFFD；UTF-8 中文名按 GB18030 解 →
         * 冒出一堆私用区字符（U+E000~U+F8FF）。两个都是死罪，汉字和常规 ASCII 是加分项。
         */
        private fun nameQuality(s: String): Int {
            if (s.isEmpty()) return 0
            var q = 0
            for (ch in s) {
                val c = ch.code
                q += when {
                    c == 0xFFFD -> -100
                    c < 0x20 -> -60
                    c in 0xE000..0xF8FF -> -30
                    c in 0x4E00..0x9FFF -> 6
                    c in 0x3000..0x303F -> 4
                    c in 0xFF00..0xFFEF -> 3
                    c < 0x80 -> 2
                    else -> 1
                }
            }
            return q
        }

        private fun uniqueFile(dir: File, name: String): File {
            var f = File(dir, name)
            if (!f.exists()) return f
            val base = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "")
            var i = 1
            while (f.exists()) {
                f = File(dir, if (ext.isEmpty()) "${base}_$i" else "${base}_$i.$ext")
                i++
            }
            return f
        }
    }
}

/**
 * RAR / 7Z 的读取后端：libarchive（原生库）。
 *
 * 调用的都是 me.zhanghai.android.libarchive 的 C 接口直译方法，语义照 C 来：
 * - `readNextHeader` 返回 0 表示到底了，不抛异常
 * - `readDataIntoFd` 一次性把当前条目的内容写进文件描述符，由内核直接落盘，不经过 Java 堆
 * - 用完必须 `free`，否则原生内存泄漏
 */
private object NativeArchive {

    /** 列出包内所有非目录条目（原始名字 + 大小） */
    fun list(file: File): List<Pair<String, Long>> {
        val out = ArrayList<Pair<String, Long>>()
        withArchive(file) { a ->
            var entry = Archive.readNextHeader(a)
            while (entry != 0L) {
                val name = entryName(entry)
                if (!isDir(entry) && name.isNotEmpty()) {
                    out.add(name to ArchiveEntry.size(entry))
                }
                entry = Archive.readNextHeader(a)
            }
        }
        return out
    }

    /** 只解压名字匹配的那一个条目 */
    fun extract(file: File, wantedPath: String, displayName: String, target: File) {
        var hit = false
        withArchive(file) { a ->
            var entry = Archive.readNextHeader(a)
            while (entry != 0L) {
                if (!isDir(entry) && ArchiveBook.normalize(entryName(entry)) == wantedPath) {
                    hit = true
                    val fd = ParcelFileDescriptor.open(
                        target,
                        ParcelFileDescriptor.MODE_WRITE_ONLY or
                            ParcelFileDescriptor.MODE_CREATE or
                            ParcelFileDescriptor.MODE_TRUNCATE
                    )
                    try {
                        Archive.readDataIntoFd(a, fd.fd)
                    } finally {
                        fd.close()
                    }
                    return@withArchive
                }
                entry = Archive.readNextHeader(a)
            }
        }
        if (!hit) throw IOException("包内找不到「$displayName」，压缩包可能已被改动")
    }

    private inline fun withArchive(file: File, block: (Long) -> Unit) {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        var a = 0L
        try {
            a = Archive.readNew()
            // ZIP 之外基本用不到，但设成 UTF-8 能少一层猜测
            Archive.setCharset(a, "UTF-8".toByteArray(Charsets.UTF_8))
            Archive.readSupportFilterAll(a)
            Archive.readSupportFormatAll(a)
            Archive.readOpenFd(a, pfd.fd, 8192L)
            block(a)
        } catch (e: ArchiveException) {
            throw IOException(
                "读不出来：包可能加了密码，或者是分卷包、文件不完整。\n" +
                    "请在电脑上解压后把图纸单独传过来。（${e.message}）"
            )
        } finally {
            if (a != 0L) {
                runCatching { Archive.readClose(a) }
                runCatching { Archive.free(a) }
            }
            runCatching { pfd.close() }
        }
    }

    private fun entryName(entry: Long): String {
        ArchiveEntry.pathnameUtf8(entry)?.let { return it }
        val raw = ArchiveEntry.pathname(entry) ?: return ""
        return String(raw, Charsets.UTF_8)
    }

    private fun isDir(entry: Long): Boolean =
        (ArchiveEntry.filetype(entry) and ArchiveEntry.AE_IFMT) == ArchiveEntry.AE_IFDIR
}

/** 取父目录路径，根目录返回 "" */
internal fun parentOf(path: String): String {
    val idx = path.lastIndexOf('/')
    return if (idx <= 0) "" else path.substring(0, idx)
}
