package com.sheetpad.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import com.hongqi.cadtouch.io.CadFileIo
import java.security.MessageDigest

/**
 * 导入：把系统文件选择器给的 Uri 复制进 APP 私有目录。
 *
 * 三条硬规矩（用户定稿）：
 * 1. 只复制，不删手机里的原件；
 * 2. 按文件内容 SHA-256 去重，同一份图纸不会存两遍；
 * 3. 不做数量上限，多个文件按顺序来，界面显示 3/7 这样的进度。
 */
class Importer(
    private val context: Context,
    private val store: LibraryStore,
    private val cache: DerivedCache? = null
) {

    data class Outcome(
        val added: Int,
        val duplicates: Int,
        val skipped: Int,          // 不是图纸 / PDF / 压缩包，直接不收
        val failures: List<String>
    )

    /**
     * 压缩包不靠扩展名认：甲方发来的「整套图纸.dat」、改过名的 rar 都按魔数走，
     * 和 CadFileIo 的判定保持一致。
     */
    private fun looksArchive(file: File): Boolean = runCatching {
        com.hongqi.cadtouch.io.ArchiveBook.detect(file) != com.hongqi.cadtouch.io.ArchiveKind.UNKNOWN
    }.getOrDefault(false)

    suspend fun import(
        uris: List<Uri>,
        onProgress: (done: Int, total: Int, label: String) -> Unit = { _, _, _ -> }
    ): Outcome = withContext(Dispatchers.IO) {
        var added = 0
        var duplicates = 0
        var skipped = 0
        val failures = mutableListOf<String>()

        uris.forEachIndexed { index, uri ->
            val name = queryName(uri) ?: "未命名-${index + 1}"
            onProgress(index, uris.size, name)
            // 临时 part 直接落在图纸库目录，算出哈希后原地改名；
            // 不再先写 cacheDir 再跨目录搬移，避免 rename 失败时再全量复制一遍。
            val part = File(store.root, ".import-${System.nanoTime()}.part")
            try {
                val sha = copyAndHash(uri, part)
                val ext = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
                val kind = FileKinds.of(ext) ?: if (looksArchive(part)) FileKind.ZIP else null
                if (sha == null) {
                    failures += name
                } else if (kind == null) {
                    // 只收 CAD / PDF / 压缩包：相册照片、聊天里的文档一律不进库，
                    // 免得首页混进一堆打不开的东西
                    skipped++
                } else if (store.has(sha)) {
                    duplicates++
                } else {
                    val extSafe = ext.ifBlank { "dat" }
                    val target = store.fileOf(sha, extSafe)
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                    store.add(
                        LibraryFile(
                            sha = sha,
                            name = name,
                            ext = extSafe,
                            size = target.length(),
                            savedAt = System.currentTimeMillis()
                        )
                    )
                    added++
                    // 导入时就把它解析好存成二进制缓存，之后点开只读几 MB，不用干等十几秒。
                    // 失败不影响导入本身（压缩包、坏图、DWG 版本不支持都算），打开时再报。
                    preprocess(sha, target, name, index, uris.size, onProgress)
                }
            } catch (e: IOException) {
                failures += "$name（${e.message ?: "读取失败"}）"
            } catch (e: SecurityException) {
                failures += "$name（没有读取权限）"
            } finally {
                if (part.exists()) part.delete()
            }
            onProgress(index + 1, uris.size, name)
        }
        Outcome(added, duplicates, skipped, failures)
    }

    /**
     * 单个文件导入（给"用阅图打开 / 分享到阅图"用）：已在库里就复用，不重复存。
     * 返回库里的条目；读不了返回 null。
     */
    suspend fun importOne(uri: Uri): LibraryFile? = withContext(Dispatchers.IO) {
        val name = queryName(uri) ?: "未命名"
        val part = File(store.root, ".import-${System.nanoTime()}.part")
        try {
            val sha = copyAndHash(uri, part) ?: return@withContext null
            val extRaw = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
            // 外部"用阅图打开"进来的也守同一道门：不是图纸/PDF/压缩包就不收
            if (FileKinds.of(extRaw) == null && !looksArchive(part)) return@withContext null
            store.list().firstOrNull { it.sha == sha }?.let {
                part.delete()
                return@withContext it
            }
            val ext = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT).ifBlank { "dat" }
            val target = store.fileOf(sha, ext)
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            val item = LibraryFile(
                sha = sha,
                name = name,
                ext = ext,
                size = target.length(),
                savedAt = System.currentTimeMillis()
            )
            store.add(item)
            preprocess(sha, target, name, 0, 1) { _, _, _ -> }
            item
        } catch (e: Throwable) {
            null
        } finally {
            if (part.exists()) part.delete()
        }
    }

    /**
     * 预处理：DWG / DXF 解析一次并存成二进制快照。
     * 解析在导入线程（IO）里跑，进度复用导入进度条；任何异常都吞掉，交给打开时兜底。
     */
    private fun preprocess(
        sha: String,
        file: File,
        name: String,
        index: Int,
        total: Int,
        onProgress: (done: Int, total: Int, label: String) -> Unit
    ) {
        val hook = cache ?: return
        val ext = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        if (ext != "dwg" && ext != "dxf") return
        runCatching {
            onProgress(index, total, "预处理 $name")
            val opened = CadFileIo().openLocal(file, name, onProgress = { p: Int ->
                onProgress(index, total, "预处理 $name $p%")
            })
            if (opened is CadFileIo.OpenResult.Drawing) hook.save(sha, opened.doc)
        }
    }

    /** 边拷边算 sha，顺便把大小落到实处；读不到内容返回 null */
    private fun copyAndHash(uri: Uri, part: File): String? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { source ->
            part.outputStream().use { out ->
                val digest = MessageDigest.getInstance("SHA-256")
                // 512KiB 缓冲：减少跨应用流 + 哈希 + 写盘的系统调用次数
                val buffer = ByteArray(1 shl 19)
                while (true) {
                    val read = source.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                }
                out.flush()
                return digest.digest().joinToString("") { "%02x".format(it) }
            }
        }
    }

    private fun queryName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) return cursor.getString(index)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
