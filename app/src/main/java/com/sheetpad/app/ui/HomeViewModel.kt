package com.sheetpad.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sheetpad.app.data.DerivedCache
import com.sheetpad.app.data.Importer
import com.sheetpad.app.data.LibraryFile
import com.sheetpad.app.data.LibraryStore
import com.sheetpad.app.viewer.WebDxfCacheStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val store = LibraryStore(app)
    private val cache = DerivedCache(app)
    private val importer = Importer(app, store, cache)

    data class Progress(val done: Int, val total: Int, val label: String)

    var files by mutableStateOf<List<LibraryFile>>(emptyList())
        private set

    var loading by mutableStateOf(true)
        private set

    var progress by mutableStateOf<Progress?>(null)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    /** 设置页用的缓存情况：原生模型、Web 转换结果和临时源文件分开统计。 */
    var cacheBytes by mutableStateOf(0L)
        private set

    var cacheCount by mutableStateOf(0)
        private set

    var nativeCacheBytes by mutableStateOf(0L)
        private set

    var nativeCacheCount by mutableStateOf(0)
        private set

    var webCacheBytes by mutableStateOf(0L)
        private set

    var webCacheCount by mutableStateOf(0)
        private set

    var tempCacheBytes by mutableStateOf(0L)
        private set

    var cacheLimitMb by mutableStateOf(DerivedCache.DEFAULT_LIMIT_MB)
        private set

    init {
        refresh()
        refreshCache()
    }

    /** 打开文件时记一次“最近查看”，回到首页后列表会把它顶到最前面。 */
    fun markViewed(sha: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.touchViewed(sha) }
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch { refreshNow() }
    }

    /**
     * v1.1.12：读一次索引并更新列表，挂起版 —— 供下拉刷新等待完成后再收指示器。
     * 只读库索引 + 校验文件还在（几十毫秒），不扫手机目录。
     */
    suspend fun refreshNow() {
        val loaded = withContext(Dispatchers.IO) { store.list() }
        files = loaded
        loading = false
    }

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            progress = Progress(0, uris.size, "")
            val outcome = importer.import(uris) { done, total, label ->
                progress = Progress(done, total, label)
            }
            progress = null
            files = withContext(Dispatchers.IO) { store.list() }
            message = buildMessage(outcome)
        }
    }

    /** 外部打开/分享进来：导入（按内容去重）后回调给界面直接打开 */
    fun importAndOpen(uri: Uri, onReady: (LibraryFile) -> Unit) {
        viewModelScope.launch {
            progress = Progress(0, 1, "正在接收文件")
            val item = importer.importOne(uri)
            progress = null
            if (item == null) {
                message = "这个文件打不开，可能不是图纸或格式不受支持"
                return@launch
            }
            files = withContext(Dispatchers.IO) { store.list() }
            refreshCache()
            onReady(item)
        }
    }

    fun toggleFavorite(file: LibraryFile) {
        val target = !file.favorite
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.setFavorite(file.sha, target) }
            files = files.map { if (it.sha == file.sha) it.copy(favorite = target) else it }
            message = if (target) "已收藏「${file.name}」" else "已取消收藏"
        }
    }

    fun delete(shas: Collection<String>) {
        if (shas.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.delete(shas)
                // 同一源文件分别有原生模型缓存和 Web DXF 转换缓存，删除时两边一起清理。
                cache.delete(shas)
                WebDxfCacheStore.deleteForSourceShas(getApplication(), shas)
            }
            files = withContext(Dispatchers.IO) { store.list() }
            refreshCache()
            message = "已删除 ${shas.size} 个文件"
        }
    }

    fun refreshCache() {
        viewModelScope.launch {
            val stats = withContext(Dispatchers.IO) {
                val nativeBytes = cache.totalBytes()
                val nativeCount = cache.count()
                val web = WebDxfCacheStore.stats(getApplication())
                val tempBytes = WebDxfCacheStore.tempSourceBytes(getApplication())
                CacheStats(
                    nativeBytes = nativeBytes,
                    nativeCount = nativeCount,
                    webBytes = web.bytes,
                    webCount = web.count,
                    tempBytes = tempBytes,
                    limitMb = cache.limitMb()
                )
            }
            nativeCacheBytes = stats.nativeBytes
            nativeCacheCount = stats.nativeCount
            webCacheBytes = stats.webBytes
            webCacheCount = stats.webCount
            tempCacheBytes = stats.tempBytes
            cacheBytes = stats.nativeBytes + stats.webBytes + stats.tempBytes
            cacheCount = stats.nativeCount + stats.webCount
            cacheLimitMb = stats.limitMb
        }
    }

    fun updateCacheLimit(mb: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { cache.setLimitMb(mb) }
            refreshCache()
            message = "缓存上限已设为 $mb MB"
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cache.clear()
                WebDxfCacheStore.clearAll(getApplication())
                WebDxfCacheStore.clearTempSources(getApplication())
            }
            refreshCache()
            message = "缓存已清理"
        }
    }

    fun consumeMessage() {
        message = null
    }

    fun fileOf(file: LibraryFile) = store.fileOf(file)

    private data class CacheStats(
        val nativeBytes: Long,
        val nativeCount: Int,
        val webBytes: Long,
        val webCount: Int,
        val tempBytes: Long,
        val limitMb: Int
    )

    private fun buildMessage(outcome: Importer.Outcome): String {
        val parts = mutableListOf<String>()
        if (outcome.added > 0) parts += "已导入 ${outcome.added} 个文件"
        if (outcome.duplicates > 0) parts += "跳过 ${outcome.duplicates} 个重复"
        if (outcome.skipped > 0) parts += "跳过 ${outcome.skipped} 个非图纸文件"
        if (outcome.failures.isNotEmpty()) parts += "${outcome.failures.size} 个失败"
        if (parts.isEmpty()) return "没有可导入的文件"
        return parts.joinToString("，")
    }
}
