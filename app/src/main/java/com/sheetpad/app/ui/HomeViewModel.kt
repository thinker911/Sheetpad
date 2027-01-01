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
import com.sheetpad.app.viewer.WebAcexStore
import com.sheetpad.app.viewer.WebDxfCacheStore
import java.io.File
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

    /** v1.2.02：ACEX 极速包占用与份数。 */
    var acexCacheBytes by mutableStateOf(0L)
        private set

    var acexCacheCount by mutableStateOf(0)
        private set

    /**
     * 首页文件行缓存角标：sha -> 位掩码（[BADGE_ACEX]/[BADGE_NATIVE]/[BADGE_WEB]）。
     * 只表示“已有对应可用缓存”，没有的类型不占位。
     */
    var cacheBadges by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    var cacheLimitMb by mutableStateOf(DerivedCache.DEFAULT_LIMIT_MB)
        private set

    companion object {
        const val BADGE_ACEX = 1
        const val BADGE_NATIVE = 2
        const val BADGE_WEB = 4
    }

    init {
        // v1.2.04：只先加载列表；缓存角标在 refreshNow() 拿到 files 后再算。
        // 之前 refresh() 与 refreshCache() 并发，缓存协程可能在 files 还是空表时执行，
        // 算出空角标后列表加载完又不重算，导致冷启动首屏缓存图标缺失（要等 onResume）。
        refresh()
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
        // 列表就位后再统计角标，避免用空 files 得到一版空 Map。
        refreshCache()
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
            refreshCache()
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
                // 同一源文件分别有原生模型、Web DXF 转换缓存和 ACEX 极速包，删除时一起清理。
                cache.delete(shas)
                WebDxfCacheStore.deleteForSourceShas(getApplication(), shas)
                WebAcexStore.deleteForSourceShas(getApplication(), shas)
            }
            files = withContext(Dispatchers.IO) { store.list() }
            refreshCache()
            message = "已删除 ${shas.size} 个文件"
        }
    }

    fun refreshCache() {
        viewModelScope.launch {
            val shas = files.map { it.sha }
            val stats = withContext(Dispatchers.IO) {
                val nativeBytes = cache.totalBytes()
                val nativeCount = cache.count()
                val web = WebDxfCacheStore.stats(getApplication())
                val tempBytes = WebDxfCacheStore.tempSourceBytes(getApplication())
                val acex = WebAcexStore.stats(getApplication())
                val badges = HashMap<String, Int>()
                shas.forEach { sha ->
                    var mask = 0
                    if (runCatching { WebAcexStore.hasAcexForSource(getApplication(), sha) }.getOrDefault(false)) {
                        mask = mask or BADGE_ACEX
                    }
                    if (runCatching { cache.has(sha) }.getOrDefault(false)) {
                        mask = mask or BADGE_NATIVE
                    }
                    if (webDxfReady(sha)) mask = mask or BADGE_WEB
                    if (mask != 0) badges[sha] = mask
                }
                CacheStats(
                    nativeBytes = nativeBytes,
                    nativeCount = nativeCount,
                    webBytes = web.bytes,
                    webCount = web.count,
                    tempBytes = tempBytes,
                    acexBytes = acex.bytes,
                    acexCount = acex.packages,
                    limitMb = cache.limitMb(),
                    badges = badges
                )
            }
            nativeCacheBytes = stats.nativeBytes
            nativeCacheCount = stats.nativeCount
            webCacheBytes = stats.webBytes
            webCacheCount = stats.webCount
            tempCacheBytes = stats.tempBytes
            acexCacheBytes = stats.acexBytes
            acexCacheCount = stats.acexCount
            cacheBytes = stats.nativeBytes + stats.webBytes + stats.tempBytes + stats.acexBytes
            cacheCount = stats.nativeCount + stats.webCount + stats.acexCount
            cacheLimitMb = stats.limitMb
            cacheBadges = stats.badges
        }
    }

    /** Web/DXF 缓存是否已完整落盘：目录下存在非 .part 的 dxf 即视为可用。 */
    private fun webDxfReady(sha: String): Boolean {
        val dir = File(getApplication<Application>().filesDir, "web-dxf/$sha")
        return dir.listFiles()?.any {
            it.isFile && it.name.endsWith(".dxf") && it.length() > 0L
        } == true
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
                WebAcexStore.clearAll(getApplication())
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
        val acexBytes: Long,
        val acexCount: Int,
        val limitMb: Int,
        val badges: Map<String, Int>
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
