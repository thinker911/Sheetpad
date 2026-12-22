package com.sheetpad.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * 全机扫描图纸/PDF/压缩包。
 *
 * v1.0.15 起导入不再走系统文件选择器：进「本地文件」页就主动扫一遍，按 CAD / PDF / ZIP
 * 三类分好，用户勾选后导入。扫描必须自己做，因为 SAF 一次只能选一个目录，用户根本不知道
 * 图在哪个文件夹里。
 *
 * 两条纪律：
 * 1. 只在 IO 线程跑，并且带深度上限与目录黑名单（Android/data、obb、缓存目录），
 *    几十万个文件的机器上不能在主线程上数文件名；
 * 2. 扫不到就返回空列表，由界面给出"去设置里开权限"的出口，不在这里弹窗。
 *
 * v1.0.16：① 结果做进程级缓存，进页面先显示上次结果，只有点「重新扫描」才全量重扫；
 * ② 放开 Android/media（微信、浏览器下载的压缩包八成在那儿），只跳 Android/data 与 obb；
 * ③ 不再按目录名跳 temp/tmp，某些相机的原图就存在这种目录里。
 */
object LocalScanner {

    /** 扫到的一个文件 */
    data class Found(
        val path: String,
        val name: String,
        val size: Long,
        val modified: Long,
        val kind: FileKind
    )

    /** 目录深度上限：图纸基本都在 6 层以内，再深就是别人的缓存 */
    private const val MAX_DEPTH = 7
    /** 最多收多少个：再多也没人勾，反而拖慢列表 */
    private const val MAX_FILES = 3000
    private const val TAG = "SheetpadScan"

    /** 列目录用的旁路线程池：卡住的读取不拖累主扫描循环 */
    private val probePool = java.util.concurrent.Executors.newCachedThreadPool { r ->
        java.lang.Thread(r, "sheetpad-scan-probe").apply { isDaemon = true }
    }

    /**
     * 按目录名直接跳过的黑名单。
     *
     * 注意这里**不含** Android / media / temp / tmp：v1.0.15 把它们一起跳了，
     * 结果微信、浏览器、相机落在 Android/media 或 temp 里的文件全扫不到。
     */
    private val SKIP_DIRS = setOf(
        "LOST.DIR", ".thumbnails", ".trash", ".cache", ".temp", "obb"
    )

    /** Android 目录下只跳这两个：一个是别的 App 的私有数据，一个是应用扩展包 */
    private val SKIP_IN_ANDROID = setOf("data", "obb")

    /** 进程级缓存：进页面先显示上次结果，避免每次都等十几秒 */
    @Volatile
    var cache: List<Found>? = null
        private set

    @Volatile
    var cacheAt: Long = 0L
        private set

    fun invalidate() {
        cache = null
        cacheAt = 0L
    }

    /**
     * 有没有扫描所需权限。
     *
     * Android 11 起普通读权限已经看不到别家 App 的目录，必须「所有文件访问权限」；
     * 10 及以下用 READ_EXTERNAL_STORAGE。
     */
    fun hasPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }

    /**
     * 能扫的根目录。
     *
     * v1.0.17：只留外置存储根一个入口。以前把「外置根 + 每个一级目录 + Android + Download +
     * Documents」全塞进队列，同一棵子树要被走三四遍，扩散到几十万文件时就是十几秒的
     * 「正在扫描…」；Download / Documents / Android/media 本来就在根下面，走一遍足够。
     */
    /**
     * v1.0.29：带超时的列目录。
     * 超时就放弃这次读取（线程留在池里自己结束），保证扫描队列继续往下走。
     */
    private fun listFilesTimed(dir: File, timeoutMs: Long = 2000L): Array<File>? {
        val future = probePool.submit(java.util.concurrent.Callable { dir.listFiles() })
        return try {
            future.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (e: Exception) {
            future.cancel(true)
            Log.w(TAG, "目录读取超时，跳过: " + dir.absolutePath)
            null
        }
    }

    private fun roots(): List<File> {
        val list = ArrayList<File>()
        val ext = Environment.getExternalStorageDirectory()
        if (ext.isDirectory) list.add(ext)
        return list
    }

    /**
     * 扫一遍。
     *
     * [onCount] 报当前累计数量，[onPartial] 把「扫到现在的结果快照」交出去，
     * 界面靠它边扫边出列表，不再干等整棵树走完。
     *
     * v1.0.17 两处提速：
     * ① 目录按 canonicalPath 去重——以前只对文件去重，符号链接或挂载点会把同一棵子树
     *    反复走进来，深度上限只是兜底，仍然白扫很多遍；
     * ② 分批回吐结果（每 200 个文件或每 300ms 一次），首屏在几百毫秒内就有内容。
     */
    suspend fun scan(
        onCount: (Int) -> Unit = {},
        onDirs: (Int) -> Unit = {},
        onPartial: (List<Found>) -> Unit = {}
    ): List<Found> = withContext(Dispatchers.IO) {
        val out = ArrayList<Found>()
        val seenFiles = HashSet<String>()
        val visitedDirs = HashSet<String>()
        val queue = ArrayDeque<Pair<File, Int>>()
        roots().forEach { queue.add(it to 0) }

        var lastEmitAt = 0L
        var lastEmitSize = 0
        var dirs = 0

        fun snapshot(): List<Found> =
            ArrayList(out).also { it.sortWith(compareByDescending<Found> { f -> f.modified }.thenBy { f -> f.name }) }

        fun emit(force: Boolean) {
            val now = System.currentTimeMillis()
            if (!force && out.size - lastEmitSize < 200 && now - lastEmitAt < 300L) return
            lastEmitAt = now
            lastEmitSize = out.size
            onCount(out.size)
            onPartial(snapshot())
        }

        while (queue.isNotEmpty() && out.size < MAX_FILES) {
            val (dir, depth) = queue.removeFirst()
            val dirKey = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (!visitedDirs.add(dirKey)) continue
            // v1.0.29：listFiles() 在某些挂载点 / 目录上会长时间阻塞（不是抛异常，是干等），
            // 以前一个目录卡住整条扫描队列就永远停在那儿，界面只剩「正在扫描…」。
            // 现在放到独立线程里取，2 秒拿不到就当这个目录读不了，跳过继续。
            val dirStartedAt = System.currentTimeMillis()
            val children = listFilesTimed(dir) ?: continue
            val dirCost = System.currentTimeMillis() - dirStartedAt
            dirs++
            onDirs(dirs)
            if (dirCost > 800L) {
                Log.w(TAG, "目录读取耗时 ${dirCost}ms: " + dir.absolutePath)
            }
            val inAndroid = dir.name.equals("Android", ignoreCase = true)
            for (child in children) {
                if (out.size >= MAX_FILES) break
                if (child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (depth + 1 > MAX_DEPTH) continue
                    if (child.name in SKIP_DIRS) continue
                    if (inAndroid && child.name.lowercase(Locale.ROOT) in SKIP_IN_ANDROID) continue
                    queue.add(child to depth + 1)
                    continue
                }
                val ext = child.extension.lowercase(Locale.ROOT)
                val kind = FileKinds.of(ext) ?: continue
                val path = child.absolutePath
                if (!seenFiles.add(path)) continue
                out.add(Found(path, child.name, child.length(), child.lastModified(), kind))
            }
            // 第一个目录扫完先强制回吐一次：哪怕 0 个文件，界面也能立刻知道扫描真的在跑
            emit(dirs <= 1)
        }
        // 新的在前：刚收到的图纸基本就是用户要找的那张
        val result = snapshot()
        cache = result
        cacheAt = System.currentTimeMillis()
        onCount(result.size)
        onPartial(result)
        result
    }
}
