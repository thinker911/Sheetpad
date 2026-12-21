package com.sheetpad.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 库里的一个文件。
 *
 * 文件本身落在 files/sheetpad/<sha>.<ext>，名字单独记在索引里 —— 这样同名不同内容的
 * 两份图纸不会互相覆盖，按内容去重也只需要比 sha。
 */
data class LibraryFile(
    val sha: String,
    val name: String,
    val ext: String,
    val size: Long,
    val savedAt: Long,
    val favorite: Boolean = false,
    /** 最近一次打开的时间；0 表示还没打开过（v1.0.11 新增，旧索引读出来是 0）。 */
    val viewedAt: Long = 0L
) {
    val kind: FileKind? get() = FileKinds.of(ext)

    /** 排序用的时间：看过就按最后一次打开，没看过就按导入时间。 */
    val sortAt: Long get() = maxOf(viewedAt, savedAt)
}

/**
 * 文件库：私有目录 + 一份 JSON 索引 + 收藏集合。
 *
 * 没上数据库是刻意的：一个"看图纸"的 App 文件量在几十到几百，JSON 足够，
 * 还能直接拷出来看，出问题好查。
 */
class LibraryStore(context: Context) {

    private val prefs = context.getSharedPreferences("sheetpad", Context.MODE_PRIVATE)

    /** 图纸本体目录：files/sheetpad/ */
    val root: File = File(context.filesDir, "sheetpad").apply { mkdirs() }

    private val indexFile = File(context.filesDir, "sheetpad-index.json")

    fun blobsRoot(): File = root

    fun fileOf(sha: String, ext: String): File = File(root, "$sha.$ext")

    fun fileOf(item: LibraryFile): File = fileOf(item.sha, item.ext)

    @Synchronized
    fun list(): List<LibraryFile> {
        val favorites = favorites()
        return readIndex()
            .filter { fileOf(it.sha, it.ext).exists() }
            .map { it.copy(favorite = it.sha in favorites) }
            // 最近查看的置顶：看过的按打开时间，没看过的按导入时间。
            .sortedByDescending { it.sortAt }
    }

    @Synchronized
    fun has(sha: String): Boolean =
        readIndex().firstOrNull { it.sha == sha }?.let { fileOf(it.sha, it.ext).exists() } ?: false

    @Synchronized
    fun add(item: LibraryFile) {
        val all = readIndex().filterNot { it.sha == item.sha } + item.copy(favorite = false)
        writeIndex(all)
    }

    /** 删除只动 APP 私有副本和索引，手机里用户原来的文件不受影响。 */
    @Synchronized
    fun delete(shas: Collection<String>) {
        val set = shas.toSet()
        if (set.isEmpty()) return
        val all = readIndex()
        all.filter { it.sha in set }.forEach { runCatching { fileOf(it.sha, it.ext).delete() } }
        writeIndex(all.filterNot { it.sha in set })
        prefs.edit().apply {
            val kept = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty() - set
            putStringSet(KEY_FAVORITES, kept)
        }.apply()
    }

    /** 打开文件时记一次“最近查看”，失败不影响打开本身。 */
    @Synchronized
    fun touchViewed(sha: String) {
        val all = readIndex()
        val idx = all.indexOfFirst { it.sha == sha }
        if (idx < 0) return
        val now = System.currentTimeMillis()
        writeIndex(all.toMutableList().also { it[idx] = it[idx].copy(viewedAt = now) })
    }

    @Synchronized
    fun setFavorite(sha: String, favorite: Boolean) {
        val set = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toMutableSet()
        if (favorite) set.add(sha) else set.remove(sha)
        prefs.edit().putStringSet(KEY_FAVORITES, set).apply()
    }

    private fun favorites(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()

    private fun readIndex(): List<LibraryFile> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        LibraryFile(
                            sha = o.getString("sha"),
                            name = o.getString("name"),
                            ext = o.optString("ext"),
                            size = o.optLong("size"),
                            savedAt = o.optLong("savedAt"),
                            viewedAt = o.optLong("viewedAt")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(items: List<LibraryFile>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("sha", item.sha)
                    .put("name", item.name)
                    .put("ext", item.ext)
                    .put("size", item.size)
                    .put("savedAt", item.savedAt)
                    .put("viewedAt", item.viewedAt)
            )
        }
        runCatching { indexFile.writeText(arr.toString()) }
    }

    private companion object {
        const val KEY_FAVORITES = "favorites"
    }
}
