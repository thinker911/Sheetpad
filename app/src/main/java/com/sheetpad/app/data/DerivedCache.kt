package com.sheetpad.app.data

import android.content.Context
import com.hongqi.cadtouch.io.CadBinary
import com.hongqi.cadtouch.model.CadDocument
import java.io.File

/**
 * 解析结果缓存（派生数据）。
 *
 * 位置：files/derived/<sha 前 16 位>/model.bin —— 用 filesDir 而不是 cacheDir，
 * 系统清缓存时不会把它扫掉；卸载 App 会一起删，不碰用户自己的文件。
 *
 * 为什么存二进制而不是 DXF：一张 20MB 施工图的 DXF 有 113MB 文本，二进制只要 6~8MB，
 * 打开时也不再有"解析 11 万实体"那几秒。
 *
 * 上限默认 1G，可手动改；超出按最后打开时间淘汰。删文件时按内容哈希精确删掉它那份。
 */
class DerivedCache(context: Context) {

    private val prefs = context.getSharedPreferences("sheetpad", Context.MODE_PRIVATE)

    private val root: File = File(context.filesDir, "derived").apply { mkdirs() }

    private fun dirOf(sha: String) = File(root, sha.take(16))

    fun limitMb(): Int = prefs.getInt(KEY_LIMIT_MB, DEFAULT_LIMIT_MB)

    /** 改上限：缩小时立刻按 LRU 清一轮，不等下次打开文件 */
    fun setLimitMb(mb: Int) {
        prefs.edit().putInt(KEY_LIMIT_MB, mb.coerceIn(MIN_LIMIT_MB, MAX_LIMIT_MB)).apply()
        trim()
    }

    fun has(sha: String): Boolean = File(dirOf(sha), NAME).exists()

    /** 命中就把访问时间刷新，LRU 靠它排序 */
    fun load(sha: String): CadDocument? {
        val file = File(dirOf(sha), NAME)
        if (!file.exists()) return null
        val doc = runCatching { CadBinary.read(file) }.getOrNull()
        if (doc == null) {
            // 版本不符或文件损坏：删掉，让调用方重新解析
            runCatching { dirOf(sha).deleteRecursively() }
            return null
        }
        runCatching { file.setLastModified(System.currentTimeMillis()) }
        return doc
    }

    fun save(sha: String, doc: CadDocument) {
        val dir = dirOf(sha)
        runCatching { dir.mkdirs() }
        val file = File(dir, NAME)
        runCatching { CadBinary.write(doc, file) }
        runCatching { file.setLastModified(System.currentTimeMillis()) }
        trim()
    }

    fun delete(shas: Collection<String>) {
        shas.forEach { sha -> runCatching { dirOf(sha).deleteRecursively() } }
    }

    fun clear() {
        runCatching { root.listFiles()?.forEach { it.deleteRecursively() } }
    }

    fun totalBytes(): Long = root.listFiles()?.sumOf { dir ->
        File(dir, NAME).let { if (it.exists()) it.length() else 0L }
    } ?: 0L

    fun count(): Int = root.listFiles()?.count { File(it, NAME).exists() } ?: 0

    /** 超出上限就按最后打开时间从旧到新删 */
    fun trim() {
        val limit = limitMb().toLong() * 1024 * 1024
        val dirs = root.listFiles()?.mapNotNull { dir ->
            val f = File(dir, NAME)
            if (f.exists()) dir to f.lastModified() else null
        }?.sortedBy { it.second } ?: return
        var total = dirs.sumOf { File(it.first, NAME).length() }
        for ((dir, _) in dirs) {
            if (total <= limit) break
            val size = File(dir, NAME).length()
            if (runCatching { dir.deleteRecursively() }.getOrDefault(false)) total -= size
        }
    }

    companion object {
        const val DEFAULT_LIMIT_MB = 1024
        const val MIN_LIMIT_MB = 64
        const val MAX_LIMIT_MB = 8192

        private const val NAME = "model.bin"
        private const val KEY_LIMIT_MB = "cache_limit_mb"
    }
}
