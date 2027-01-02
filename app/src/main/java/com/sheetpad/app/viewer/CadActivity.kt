package com.sheetpad.app.viewer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hongqi.cadtouch.io.CadFileIo
import com.hongqi.cadtouch.model.CadDocument
import com.hongqi.cadtouch.model.CadLayer
import com.hongqi.cadtouch.view.CadView
import com.hongqi.cadtouch.view.DrawDiagStats
import com.sheetpad.app.R
import com.sheetpad.app.data.DerivedCache
import com.sheetpad.app.data.ViewerPrefs
import com.sheetpad.app.ui.MessagePill
import com.sheetpad.app.ui.Palette
import com.sheetpad.app.ui.SheetpadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest

class CadActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"

        fun intent(context: Context, file: File, name: String): Intent =
            Intent(context, CadActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name)
    }

    /** 打开的源文件，供顶栏「分享」使用；外部打开/缓存副本会在分享时复制到 cache/shared。 */
    private var sourceFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: File(path).name
        sourceFile = File(path)
        val isDwg = name.substringAfterLast('.', "").equals("dwg", ignoreCase = true)
        // v1.2.14：极速包只存在于 Web 链路。手动把默认缓存设为“极速包”时，DWG 必须走 Web 页，
        // 否则即使选了极速包也永远生成/命中不到（DXF 仍按格式路由走原生，不受影响）。
        val manualAcex = ViewerPrefs.cacheMode(this) == ViewerPrefs.CACHE_MODE_MANUAL &&
            ViewerPrefs.manualCacheKind(this) == ViewerPrefs.CACHE_KIND_ACEX
        val useWebDwg = isDwg &&
            (ViewerPrefs.dwgEngine(this) == ViewerPrefs.ENGINE_WEB || manualAcex)
        if (useWebDwg) {
            startActivity(
                WebDwgShellActivity.intent(
                    this, File(path), name, allowAutoCompat = true
                )
            )
            finish()
            return
        }
        setContent {
            SheetpadTheme {
                CadScreen(path = path, name = name, onBack = { finish() }, onShare = { shareSourceFile() })
            }
        }
    }

    /**
     * 看图页顶栏「分享」：库内原件在 FileProvider 的 sheetpad/ 下可直接分享；
     * 外部打开/缓存副本先复制到 cache/shared（file_paths 已声明），避免路径未暴露导致分享失败。
     */
    private fun shareSourceFile() {
        val src = sourceFile
        if (src == null || !src.isFile || src.length() <= 0L) return
        val canDirect = runCatching { src.canonicalPath.contains("/sheetpad/") }.getOrDefault(false)
        val target = if (canDirect) {
            src
        } else {
            val dir = File(cacheDir, "shared").apply { mkdirs() }
            val safe = src.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "drawing.dwg" }
            val out = File(dir, safe)
            runCatching {
                src.inputStream().use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                out
            }.getOrNull() ?: return
        }
        com.sheetpad.app.data.ShareActions.shareFiles(this, listOf(target))
    }
}

/**
 * v1.0.39：DWG Web 页回到已验证 Demo 的原生 View 容器：
 * FrameLayout 全屏承载 WebView，Compose 只做透明悬浮层，不用 AndroidView 包 WebView。
 * 解析期间不做 30 秒假就绪，避免把“仍在解析/桥未回调”显示成空白画布。
 */
/**
 * ACEX 预渲染极速包总开关（v1.2.0 重新启用）。
 *
 * v1.1.5 曾因真机“命中 ACEX 包后空白”整体关闭。v1.2.0 的保护措施：
 *  - 生成资格由缓存模式决定（v1.2.13 起：自动按大小/二次打开/慢首帧，手动极速包不限大小）；
 *    命中只看包是否存在，小图只要已有包也直接走极速包；
 *  - /acex 资源补全 MIME，viewer.html 注入统一皮肤；
 *  - 主文档/几何块加载失败、渲染进程死亡或运行时致命错误时删包并自动回退普通 Web 打开一次。
 */
private const val ACEX_ENABLED = true

/** 大图自动固化 ACEX 的体积门槛（方案 A 现有策略）；已有极速包的命中不受此限。 */
private const val ACEX_MIN_SOURCE_BYTES = 8L * 1024 * 1024

/** 源文件大于该体积时不再调度延迟 dxfOut（20MB 图 dxfOut 约 111MB，序列化必被缓存上限拒绝且白卡数秒）。 */
private const val DXF_DELAYED_EXPORT_MAX_SOURCE_BYTES = 6L * 1024 * 1024

/** v1.2.02 方案 C：非大图首次打开首帧超过该秒数，也在空闲后固化极速包。 */
private const val ACEX_ADOPT_SLOW_SECONDS = 8.0

/**
 * v1.2.01：ACEX 自动导出的原生兜底延迟。前端还会再等“几何转换稳定 + 手势静默”，
 * 因此这里只需在首帧后较早把导出请求发下去，不必像旧版固定等 90s。
 */
private const val ACEX_EXPORT_DELAY_MS = 600L

/** v1.2.29：前端因持续操作/未就绪放弃打包时，原生侧最多自动重试次数。 */
private const val ACEX_EXPORT_MAX_ATTEMPTS = 3

/**
 * v1.2.36：前端打包是 async（最坏 geometry 240s + 静默等待 180s + 写盘），
 * 同步 evaluateJavascript 只会立刻拿到 Promise 占位 {}。用结果桥 + 8 分钟看门狗兜底。
 */
private const val ACEX_EXPORT_WATCHDOG_MS = 480_000L

/** v1.2.36：前端 Promise 结果经 onLog 回传时使用的消息前缀。 */
private const val ACEX_RESULT_PREFIX = "acex-result:"

/** v1.2.14：图纸加载完成即生成极速包，不再等“空闲”或固定 40s；前端只保留极短手势静默窗口。 */

class WebDwgShellActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_FORCE_COMPAT_DWG = "forceCompatDwg"
        private const val EXTRA_DISABLE_ACEX = "disableAcex"
        private const val EXTRA_FORCE_ACEX = "forceAcex"
        private const val EXTRA_INITIAL_PANEL = "initialPanel"
        private const val EXTRA_ALLOW_AUTO_COMPAT = "allowAutoCompat"
        private const val EXTRA_TABLE_CHANNEL = "tableChannel"
        private const val EXTRA_REGEN_ACEX = "regenAcex"

        /**
         * v1.2.26 表格试验：超过该体积的 DWG 从首页进入 Web 时，自动走内置
         * DWG→DXF(C 层) 兼容解析，并跳过可能把表格固化成空壳的极速包/旧 DXF 缓存。
         * 仅试验阈值，真机验证后再决定是否按表格实体精确判定。
         */
        private const val AUTO_COMPAT_DWG_BYTES = 20L * 1024 * 1024

        /** 缓存方式位掩码，与首页 CacheBadgeIcons / HomeViewModel 保持一致。 */
        const val KIND_ACEX = 1
        const val KIND_NATIVE = 2
        const val KIND_WEB = 4

        fun intent(
            context: Context,
            file: File,
            name: String,
            forceCompatDwg: Boolean = false,
            disableAcex: Boolean = false,
            forceAcex: Boolean = false,
            initialPanel: String? = null,
            allowAutoCompat: Boolean = false,
            tableChannel: Boolean = false,
            regenAcex: Boolean = false
        ): Intent =
            Intent(context, WebDwgShellActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_FORCE_COMPAT_DWG, forceCompatDwg)
                .putExtra(EXTRA_DISABLE_ACEX, disableAcex)
                .putExtra(EXTRA_FORCE_ACEX, forceAcex)
                .putExtra(EXTRA_INITIAL_PANEL, initialPanel)
                .putExtra(EXTRA_ALLOW_AUTO_COMPAT, allowAutoCompat)
                .putExtra(EXTRA_TABLE_CHANNEL, tableChannel)
                .putExtra(EXTRA_REGEN_ACEX, regenAcex)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val logs = androidx.compose.runtime.mutableStateListOf<String>()

    private var webView: WebView? = null
    private var readyCheck: Runnable? = null
    private var sourceFile: File? = null
    private var displayName: String = "drawing.dwg"
    private var cacheKey: String? = null
    // v1.2.28：物化通道的 DXF/源指纹键；cacheKey 在该通道是独立的 ACEX 派生键。
    private var sourceCacheKey: String? = null
    private var cacheWriterEnabled = false
    private var cacheHit = false
    private var forceCompatDwg = false
    private var cacheFallbackUsed = false
    // v1.1.14：libredwg 的 wasm 起不来时（WASM 取不到 / Aborted），自动改走原生转 DXF 的兼容路径，
    // 不再把一张空画布丢给用户。只重试一次，避免来回重启。
    private var wasmFallbackUsed = false
    // v1.2.0：ACEX 极速包加载失败时删包回退普通 Web 链路，只重试一次，避免再次白屏。
    private var acexFallbackUsed = false
    private var disableAcex = false
    // v1.2.33：缓存菜单显式选“极速缓存”时的一次性覆盖，优先级高于“完整显示优先”设置；
    // 与 disableAcex 互斥，坏包自动回退（disableAcex）始终最高优先。
    private var forceAcex = false
    // v1.2.35：缓存菜单“重新生成极速缓存”在完整 Web 首帧后强制执行一次打包（一次性）。
    private var regenAcexRequested = false
    // v1.2.36：异步打包的代次/上下文与待发重试，成功或放弃后取消看门狗与重试。
    private var acexExportGen = 0
    private var acexExportKey: String? = null
    private var acexExportReason: String = "auto"
    private var acexExportAttempt: Int = 1
    private var acexRetryRunnable: Runnable? = null
    // v1.2.26：首页打开超大 DWG 时自动进入 DXF 兼容解析的一次性标记；
    // 用于额外跳过 JS 模型导出的旧 DXF 缓存（表格可能同样是空壳）。
    private var autoLargeCompat = false
    private var loadStartedAt = 0L
    private var lastWebPhase = ""
    private var dxfCacheStore: WebDxfCacheStore? = null
    private var acexMode = false

    /** v1.2.05：本文件当前可用的缓存方式位掩码，以及正在使用的那一种；0 表示暂无缓存。 */
    private var availableCacheKinds by mutableStateOf(0)
    private var currentCacheKind by mutableStateOf(0)

    /** 从 ACEX 三键切回完整 Web 时要求自动展开的面板：layer/measure/layout。 */
    private var initialPanel: String? = null
    private var initialPanelApplied = false

    /** 首帧前盖住 WebView 黑色硬件 surface 的同色垫层，ready 后随快照一起淡出。 */
    private var loadingScrim: View? = null

    /** ACEX 网页底部工具条实测占位（dp），用于把完成提示停在工具条上方 3dp。 */
    private var acexChromeDp by mutableStateOf(0f)

    /**
     * 闪电缓存导出进行中：图纸完整显示后顶部进度条按此显示。
     * acexProgress 为 null 表示进度未知（前端还在等几何稳定/手势静默），0~1 为按文件完成比例。
     */
    private var acexBusy by mutableStateOf(false)
    private var acexProgress by mutableStateOf<Float?>(null)
    private var acexTotalFiles = 0
    private var acexDoneFiles = 0

    /** 首帧快照（v1.1.0）：上次渲染画面先顶上屏，真场景建好后再淡出。 */
    private var snapshotView: ImageView? = null
    private var snapshotCaptureRequested = false

    private var preparedFile by mutableStateOf<File?>(null)
    private var ready by mutableStateOf(false)
    private var bridgeReady by mutableStateOf(false)
    private var status by mutableStateOf("正在读取图纸…")
    private var error by mutableStateOf<String?>(null)
    private var panel by mutableIntStateOf(0)
    private var measure by mutableStateOf(false)
    private var measureMode by mutableStateOf("distance")
    private var note by mutableStateOf<String?>(null)
    private var layers by mutableStateOf<List<CadLayer>>(emptyList())
    private var layerCurrent by mutableStateOf("")
    private var layouts by mutableStateOf<List<String>>(emptyList())
    private var activeLayout by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        // v1.2.04：与首页一致，显式透明系统栏并关闭系统对比度遮罩。targetSdk 36 强制
        // edge-to-edge 后，系统会在状态栏/导航栏自动压一层近黑 scrim，解析期上下就出现
        // 比图纸底色更深的两条边；这里让 root(#0B1013) 直接铺到系统栏后方。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
        }
        val path = intent.getStringExtra(EXTRA_PATH)
        val name = intent.getStringExtra(EXTRA_NAME) ?: "drawing.dwg"
        forceCompatDwg = intent.getBooleanExtra(EXTRA_FORCE_COMPAT_DWG, false)
        disableAcex = intent.getBooleanExtra(EXTRA_DISABLE_ACEX, false)
        forceAcex = intent.getBooleanExtra(EXTRA_FORCE_ACEX, false)
        regenAcexRequested = intent.getBooleanExtra(EXTRA_REGEN_ACEX, false)
        // 缓存菜单/面板触发的内部重启显式透传物化通道；回退普通 DWG 的重启不带该 extra。
        autoLargeCompat = intent.getBooleanExtra(EXTRA_TABLE_CHANNEL, false)
        initialPanel = intent.getStringExtra(EXTRA_INITIAL_PANEL)
        if (path.isNullOrBlank()) {
            finish()
            return
        }

        sourceFile = File(path)
        displayName = name
        run {
            // 仅首页/主动切 Web 入口放行自动兼容；wasm/缓存/极速包回退与手动切换都显式带
            // forceCompatDwg/disableAcex，且 allowAutoCompat 默认 false，不会被这里改写。
            val allowAutoCompat = intent.getBooleanExtra(EXTRA_ALLOW_AUTO_COMPAT, false)
            val isDwg = name.lowercase().endsWith(".dwg") ||
                path.lowercase().endsWith(".dwg")
            val largeEnough = (sourceFile?.length() ?: 0L) >= AUTO_COMPAT_DWG_BYTES
            if (allowAutoCompat && isDwg && largeEnough &&
                !forceCompatDwg && !disableAcex
            ) {
                // v1.2.28：走 native DXF + 表格/引线物化通道；ACEX 使用独立派生键，
                // 首次渲染后正常生成闪电包，不再全局禁用极速缓存。
                forceCompatDwg = true
                autoLargeCompat = true
                appendLog(
                    "large dwg(${sourceFile?.length()?.div(1024 * 1024)}MB): " +
                        "table/leader materialize channel, isolated acex namespace"
                )
            }
        }
        val holder = FrameLayout(this)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SheetpadTheme {
                    WebDwgShellOverlay(
                        prepared = preparedFile,
                        ready = ready,
                        status = status,
                        error = error,
                        diagnostics = logs.joinToString("\n"),
                        lastLog = logs.lastOrNull().orEmpty(),
                        panel = panel,
                        measure = measure,
                        measureMode = measureMode,
                        onMeasureMode = { mode ->
                            measureMode = mode
                            measure = true
                            evalString("window.Sheetpad?.startMeasure?.(${JSONObject.quote(mode)})")
                        },
                        note = note,
                        layers = layers,
                        layerCurrent = layerCurrent,
                        layouts = layouts,
                        activeLayout = activeLayout,
                        onBack = { finish() },
                        onPanelLayer = {
                            // v1.2.05：ACEX 极速包的图层/测量/布局桥不可用，点三键直接带
                            // disableAcex 切回完整 Web 内核，并在就绪后自动展开对应面板。
                            if (acexMode) openFullWebWithPanel("layer")
                            else panel = if (panel == 1) 0 else 1
                        },
                        onPanelMeasure = {
                            if (acexMode) {
                                openFullWebWithPanel("measure")
                            } else {
                                val next = !measure
                                measure = next
                                evalString(
                                    if (next) "window.Sheetpad?.startMeasure?.(${JSONObject.quote(measureMode)})"
                                    else "window.Sheetpad?.clearMeasure?.()"
                                )
                            }
                        },
                        onPanelLayout = {
                            if (acexMode) openFullWebWithPanel("layout")
                            else panel = if (panel == 2) 0 else 2
                        },
                        acexMode = acexMode,
                        acexChromeDp = acexChromeDp,
                        acexBusy = acexBusy,
                        acexProgress = acexProgress,
                        cacheKinds = availableCacheKinds,
                        currentCacheKind = currentCacheKind,
                        onSelectCache = ::selectCacheKind,
                        onCacheSingle = ::onCacheIconSingle,
                        onRegenerateAcex = ::regenerateAcex,
                        onShare = { shareSourceFile() },
                        onClearMeasure = {
                            measure = false
                            evalString("window.Sheetpad?.clearMeasure?.()")
                        },
                        onToggleLayer = { layer, visible ->
                            layers = layers.map {
                                if (it.name == layer) it.copy(visible = visible) else it
                            }
                            evalString(
                                "window.Sheetpad?.setLayerVisible?.(${JSONObject.quote(layer)}, $visible)"
                            ) { ok -> if (ok != "true") refreshLayers() }
                        },
                        onPickLayer = { layer ->
                            layerCurrent = layer
                            evalString(
                                "window.Sheetpad?.setCurrentLayer?.(${JSONObject.quote(layer)})"
                            )
                            note = "当前层：$layer"
                        },
                        onPickLayout = { picked ->
                            val actual = if (picked == "模型") "Model" else picked
                            activeLayout = actual
                            measure = false
                            evalString("window.Sheetpad?.clearMeasure?.()")
                            panel = 0
                            evalString(
                                "window.Sheetpad?.setLayout?.(${JSONObject.quote(actual)})"
                            )
                            note = "已切换布局：$picked"
                        },
                        onUseNative = {
                            ViewerPrefs.setDwgEngine(this@WebDwgShellActivity, ViewerPrefs.ENGINE_NATIVE)
                            val source = sourceFile
                            if (source != null) {
                                startActivity(CadActivity.intent(this@WebDwgShellActivity, source, displayName))
                            }
                            finish()
                        }
                    )
                }
            }
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
            addView(
                holder,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        setContentView(root)

        val source = sourceFile ?: return
        Thread({
            val result = runCatching {
                prepareWebDwgOpen(
                    this,
                    source,
                    ignoreConvertedDxf = autoLargeCompat,
                    materializeTables = autoLargeCompat
                )
            }
            mainHandler.post {
                result.onSuccess { prepared ->
                    preparedFile = prepared.file
                    cacheKey = prepared.acexKey
                    sourceCacheKey = prepared.sourceKey
                    cacheWriterEnabled = prepared.canWriteDxf
                    cacheHit = !prepared.canWriteDxf
                    if (cacheHit) addCacheKind(KIND_WEB, asCurrent = true)
                    loadStartedAt = SystemClock.elapsedRealtime()
                    status = when {
                        cacheHit -> "正在读取 Web 转换缓存…"
                        forceCompatDwg -> "正在兼容转换 DWG…"
                        else -> "正在读取图纸…"
                    }
                    dxfCacheStore = WebDxfCacheStore(applicationContext, source) { message ->
                        mainHandler.post {
                            appendLog(message)
                            if (message.startsWith("dxf cache saved")) {
                                addCacheKind(KIND_WEB, asCurrent = !acexMode)
                                note = "Web 转换缓存已保存，下次可跳过 DWG 转换"
                            }
                        }
                    }
                    // 原生派生缓存（model.bin）只在库内 64 位 SHA 文件名下可直接对应；
                    // 命中后作为菜单第三项，点击走原有切原生链路。
                    Thread({
                        val sha = sourceFile?.nameWithoutExtension
                            ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
                        val hasNative = sha != null &&
                            runCatching { DerivedCache(applicationContext).has(sha) }.getOrDefault(false)
                        if (hasNative) mainHandler.post { addCacheKind(KIND_NATIVE) }
                    }, "sheetpad-native-cache-probe").start()
                    appendLog(
                        if (prepared.canWriteDxf) {
                            "dwg source ready: ${prepared.file.length()} bytes, compat=$forceCompatDwg"
                        } else {
                            "dxf cache hit: ${prepared.file.length()} bytes"
                        }
                    )
                    attachWebView(
                        holder,
                        prepared.file,
                        prepared.displayName,
                        prepared.acexKey,
                        prepared.canWriteDxf,
                        forceCompatDwg
                    )
                    // v1.2.07：解析期不再把上次画面铺到画布上。
                    // 快照仍照常截取与缓存（captureSnapshot / writeFrame 全部保留），只是不再显示：
                    // 那张图只含画布中段、上下各缺 96dp/120dp，铺回时 padding 区是不透明实色，
                    // 会遮住图纸上下内容并造成错位。
                }.onFailure { failure ->
                    error = "无法读取图纸文件：${failure.message ?: "文件不存在或没有读取权限"}"
                }
            }
        }, "sheetpad-dwg-prepare").start()
    }

    private fun attachWebView(
        holder: FrameLayout,
        file: File,
        name: String,
        cacheKey: String,
        cacheWriterEnabled: Boolean,
        forceCompatDwg: Boolean
    ) {
        if (webView != null) return
        // v1.2.02：命中与“是否自动生成”解耦——只要已有合法极速包就直接用，不再受 8MB 门槛限制；
        // 生成资格（大小/全量实验/二次打开/高耗时）在首帧后的调度处单独判断。
        // disableAcex 是坏包自动回退时带的一次性标志，避免删包重启后再次命中。
        val sourceSize = sourceFile?.length() ?: file.length()
        // v1.2.37：只要本地存在可用闪电包，普通进入一律默认命中闪电线路（秒开/流畅）。
        // “完整显示优先”与“按图记住 Web”不再拦截已有闪电包；它们只在尚无闪电包时影响
        // 完整 Web 解析与后台自动固化（见 onDocumentReady 的 suppressAutoAcex）。
        // 仅 disableAcex 保持最高优先：坏包自动回退、菜单本次手动用 Web、手动重建过程。
        val stableSourceKey = sourceCacheKey ?: cacheKey.orEmpty()
        val globalFullWeb = ViewerPrefs.openFullWebFirst(applicationContext)
        val rememberedFullWeb = stableSourceKey.isNotBlank() &&
            ViewerPrefs.isRememberedFullWeb(applicationContext, stableSourceKey)
        if ((globalFullWeb || rememberedFullWeb) && !disableAcex) {
            appendLog(
                "acex preference note: full-web(${if (globalFullWeb) "global" else "per-file"})" +
                    " only applies when no acex package exists"
            )
        }
        val acexPackage = if (ACEX_ENABLED &&
            !disableAcex &&
            WebAcexStore.has(applicationContext, cacheKey)
        ) {
            appendLog("acex cache hit (source=${sourceSize / 1024 / 1024}MB)")
            WebAcexStore.dir(applicationContext, cacheKey)
        } else {
            if (disableAcex) appendLog("acex skipped: one-shot web/fallback without acex")
            null
        }
        acexMode = acexPackage != null
        if (acexPackage != null) probeAcexManifest(acexPackage)
        if (acexMode) addCacheKind(KIND_ACEX, asCurrent = true)
        // v1.2.28：物化通道的 ACEX 落在独立派生键下，与旧普通/wasm 包隔离，
        // 命中即秒开；未命中则在首帧后按既有策略正常生成，不再删包或禁写。
        val web = createDwgCanvasWebView(
            context = this,
            file = file,
            displayName = name,
            cacheKey = cacheKey,
            cacheWriterEnabled = cacheWriterEnabled,
            forceCompatDwg = forceCompatDwg,
            cacheStore = dxfCacheStore,
            onBridgeReady = {
                bridgeReady = true
                appendLog("bridge ready")
                scheduleReadyCheck(400)
            },
            onDocumentActivated = {
                appendLog("document activated")
                scheduleReadyCheck(300)
            },
            onLog = { message ->
                // v1.2.36：前端导出 Promise 结果先走状态机，避免把结果桥消息当普通日志。
                if (!consumeAcexResult(message)) {
                appendLog(message)
                // v1.2.05：极速包本次固化成功，缓存菜单立即多出“极速缓存”，无需重进页面。
                // v1.2.30：完成后直接切到极速缓存图标，并收起导出进度条。
                if (message.contains("package saved")) {
                    markAcexExportBusy(false)
                    addCacheKind(KIND_ACEX, asCurrent = true)
                    clearRememberedWebAfterAcexSaved()
                }
                }
            },
            onChromeInset = { dp -> acexChromeDp = dp },
            onAcexBegin = ::onAcexExportBegin,
            onAcexFileDone = ::onAcexFileDone,
            onAcexFinished = ::onAcexExportFinished,
            onAcexAborted = ::onAcexExportAborted,
            onWasmFailed = { detail ->
                appendLog("wasm unavailable: $detail")
                val source = sourceFile
                if (!forceCompatDwg && !wasmFallbackUsed && source != null) {
                    wasmFallbackUsed = true
                    appendLog("retry as compat dxf (native conversion)")
                    readyCheck?.let(mainHandler::removeCallbacks)
                    startActivity(
                        intent(
                            this@WebDwgShellActivity,
                            source,
                            displayName,
                            forceCompatDwg = true
                        )
                    )
                    finish()
                }
            },
            onError = { message ->
                appendLog("error: $message")
                if (fallbackFromAcex(message)) {
                    // 已删坏包并带 disableAcex 重启回普通 Web 链路，不再走 DXF/错误页分支
                } else {
                val source = sourceFile
                val key = cacheKey
                if (cacheHit && !cacheFallbackUsed && source != null && key != null) {
                    cacheFallbackUsed = true
                    if (autoLargeCompat) {
                        // v1.2.27：物化 DXF 不被网页接受时，删掉试验产物，退回普通 DWG
                        // 渲染（主图/引线完整），不再走会丢 Leader 的 wasm DXF 兼容转换。
                        appendLog("patched table dxf failed; fallback normal web dwg")
                        deletePatchedTableDxf(
                            applicationContext,
                            sourceCacheKey ?: key
                        )
                        readyCheck?.let(mainHandler::removeCallbacks)
                        startActivity(
                            intent(
                                this@WebDwgShellActivity,
                                source,
                                displayName,
                                forceCompatDwg = false,
                                disableAcex = true
                            )
                        )
                        finish()
                    } else {
                    appendLog("cached dxf failed; invalidate and retry source dwg")
                    WebDxfCacheStore.deleteKey(applicationContext, key)
                    startActivity(
                        intent(
                            this@WebDwgShellActivity,
                            source,
                            displayName,
                            forceCompatDwg = true
                        )
                    )
                    finish()
                    }
                } else {
                    error = message
                    hideFirstFrameSnapshot()
                    hideLoadingScrim()
                    readyCheck?.let(mainHandler::removeCallbacks)
                }
                }
            },
            onCreated = { created -> webView = created },
            onFirstFrame = {
                if (!acexMode) {
                    scheduleSnapshotCapture()
                    probeWebTableBridge()
                }
            },
            acexDir = acexPackage
        )
        holder.addView(
            web,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        // v1.2.05：WebView 首帧前是黑色硬件 surface，会在快照上下留空区露出近黑边。
        // 在 WebView 之上、快照之下铺一层与图纸底色一致的垫层，首帧就绪后淡出移除。
        val scrim = View(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
            isClickable = false
            isFocusable = false
        }
        holder.addView(
            scrim,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        loadingScrim = scrim
    }

    /**
     * v1.2.0：ACEX 极速包资源缺失/渲染进程崩溃/运行时致命错误时，删掉坏包并带
     * disableAcex 重启回普通 Web DWG 链路，只自动回退一次，避免再次白屏或循环重启。
     * 返回是否已接管本次错误。
     */
    private fun fallbackFromAcex(reason: String?): Boolean {
        if (!acexMode || acexFallbackUsed) return false
        val source = sourceFile ?: return false
        acexFallbackUsed = true
        val key = cacheKey
        appendLog("acex fallback to normal web: ${reason?.take(160) ?: "unknown"}")
        if (key != null) runCatching { WebAcexStore.delete(applicationContext, key) }
        readyCheck?.let(mainHandler::removeCallbacks)
        mainHandler.post {
            runCatching {
                startActivity(
                    intent(
                        this@WebDwgShellActivity,
                        source,
                        displayName,
                        forceCompatDwg = false,
                        disableAcex = true
                    )
                )
            }
            finish()
        }
        return true
    }

    /**
     * v1.2.29：调用前端 ACEX 打包并读取其同步返回状态。前端会先等几何稳定、再等手势
     * 静默；用户持续拖动时返回 user-kept-interacting。把结果写进诊断日志，并对可恢复
     * 原因做有限次重试，避免“手动选了极速缓存却静默不生成、也无提示”。
     */
    private fun requestAcexExport(key: String, reason: String, attempt: Int) {
        if (isFinishing || acexMode || cacheKey != key) return
        acexExportGen++
        acexExportKey = key
        acexExportReason = reason
        acexExportAttempt = attempt
        markAcexExportBusy(true)
        appendLog("acex export scheduled ($reason, attempt=$attempt)")
        // v1.2.36：exportAcexPackage 返回 Promise，evaluateJavascript 同步拿到的是 {}。
        // 用 then/catch 经 onLog(ACEX_RESULT_PREFIX) 回传真实成败；看门狗兜底无回调。
        val keyJson = JSONObject.quote(key)
        val js = """
            (function(){
              try{
                var p = (window.Sheetpad && window.Sheetpad.exportAcexPackage)
                  ? window.Sheetpad.exportAcexPackage($keyJson) : null;
                Promise.resolve(p).then(function(r){
                  try{ window.SheetpadNative.onLog("acex-result", "ok " + String(r == null ? "" : r)); }catch(e){}
                }, function(e){
                  try{ window.SheetpadNative.onLog("acex-result", "err " + String((e && e.message) || e)); }catch(_){}
                });
              }catch(e){
                try{ window.SheetpadNative.onLog("acex-result", "err dispatch:" + String((e && e.message) || e)); }catch(_){}
              }
            })();
        """.trimIndent()
        evalString(js)
        val gen = acexExportGen
        mainHandler.postDelayed({
            if (gen == acexExportGen && !isFinishing && !acexMode && cacheKey == key) {
                appendLog("acex export watchdog timeout ($reason, attempt=$attempt)")
                scheduleAcexRetry(key, reason, attempt, "timeout")
            }
        }, ACEX_EXPORT_WATCHDOG_MS)
    }

    /**
     * v1.2.36：消费前端 Promise 结果消息（在 onLog 最前面拦截，不重复落普通日志）。
     * 返回 true 表示该消息是导出结果，已由状态机处理。
     */
    private fun consumeAcexResult(message: String): Boolean {
        if (!message.startsWith(ACEX_RESULT_PREFIX)) return false
        val payload = message.removePrefix(ACEX_RESULT_PREFIX).trim()
        val ok = payload.startsWith("ok")
        val body = if (payload.length > 2) payload.substring(2).trim() else ""
        val key = acexExportKey
        val reason = acexExportReason
        val attempt = acexExportAttempt

        acexExportGen++ // 无论成败，本次看门狗作废
        var code = if (ok) "ok" else "failed"
        if (body.startsWith("{")) {
            runCatching { JSONObject(body) }.getOrNull()?.let { obj ->
                if (obj.optBoolean("ok", ok)) {
                    code = "ok"
                } else {
                    code = obj.optString("reason", obj.optString("error", "failed"))
                }
            }
        } else if (!ok && body.isNotBlank()) {
            code = body.take(160)
        }
        appendLog("acex export result: $code")
        if (code != "ok" && body.isNotBlank()) {
            appendLog("acex export raw: ${body.take(1400)}")
        }
        if (code == "ok") {
            // 真正的写盘完成仍以 acexFinish/package saved 为准；这里只解除看门狗与重试。
            cancelAcexRetry()
        } else if (key != null) {
            scheduleAcexRetry(key, reason, attempt, code)
        }
        return true
    }

    private fun scheduleAcexRetry(
        key: String,
        baseReason: String,
        attempt: Int,
        failReason: String
    ) {
        cancelAcexRetry()
        if (attempt >= ACEX_EXPORT_MAX_ATTEMPTS) {
            markAcexExportBusy(false)
            appendLog("acex export give up after $attempt attempts ($failReason)")
            return
        }
        // running 表示上一次调用仍在前端等待静默或打包中，不能并发再发起。
        if (failReason == "running") return
        val delayMs = when (failReason) {
            "not-ready", "no-response" -> 5_000L
            else -> 15_000L // user-kept-interacting / busy / geometry / timeout：留出停手时间
        }
        appendLog("acex export retry in ${delayMs / 1000}s ($failReason)")
        val runnable = Runnable {
            acexRetryRunnable = null
            requestAcexExport(key, "$baseReason/retry", attempt + 1)
        }
        acexRetryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelAcexRetry() {
        acexRetryRunnable?.let(mainHandler::removeCallbacks)
        acexRetryRunnable = null
    }

    /** v1.2.05：登记一种已可用缓存；首个登记的类型作为当前方式。 */
    private fun addCacheKind(kind: Int, asCurrent: Boolean = false) {
        availableCacheKinds = availableCacheKinds or kind
        if (asCurrent || currentCacheKind == 0) currentCacheKind = kind
    }

    /** 进入/退出闪电缓存导出流程；退出时清空比例进度、看门狗与待发重试。 */
    private fun markAcexExportBusy(busy: Boolean) {
        acexBusy = busy
        if (!busy) {
            acexProgress = null
            acexExportGen++
            cancelAcexRetry()
        }
    }

    /** 前端开始打包：拿到文件总数，进度条从 0 开始。 */
    private fun onAcexExportBegin(total: Int) {
        acexBusy = true
        acexTotalFiles = total
        acexDoneFiles = 0
        acexProgress = if (total > 0) 0f else null
    }

    /** 打包完成一个分块文件，按比例推进进度条。 */
    private fun onAcexFileDone() {
        if (acexTotalFiles <= 0) return
        acexDoneFiles++
        acexProgress = (acexDoneFiles.toFloat() / acexTotalFiles).coerceIn(0f, 1f)
    }

    /** 打包结束（成功/拒绝），收起进度条。 */
    private fun onAcexExportFinished(ok: Boolean) = markAcexExportBusy(false)

    /** 打包中止，收起进度条。 */
    private fun onAcexExportAborted() = markAcexExportBusy(false)

    private fun onCacheIconSingle(kind: Int) {
        note = when (kind) {
            KIND_ACEX -> "当前为极速缓存"
            KIND_WEB -> "当前为 Web 转换缓存"
            KIND_NATIVE -> "当前为原生缓存"
            else -> null
        }
    }

    /** 缓存选择菜单：在极速包 / 完整 Web / 原生之间重开。 */
    private fun selectCacheKind(kind: Int) {
        if (kind == currentCacheKind) return
        // v1.2.34：Web/闪电选择按稳定源键记住（原生内核是另一套引擎，不写该偏好）。
        // v1.2.35：全局已是“完整显示优先”时，手动切闪电只作为本次临时覆盖（forceAcex），
        // 不清除该图长期 Web 记忆；默认“闪电优先”下，从按图 Web 手动切回闪电才取消特殊记忆。
        val stableKey = sourceCacheKey ?: cacheKey
        if (!stableKey.isNullOrBlank()) {
            when (kind) {
                KIND_WEB -> ViewerPrefs.setRememberedFullWeb(applicationContext, stableKey, true)
                KIND_ACEX -> if (!ViewerPrefs.openFullWebFirst(applicationContext)) {
                    ViewerPrefs.setRememberedFullWeb(applicationContext, stableKey, false)
                }
            }
        }
        when (kind) {
            KIND_ACEX -> relaunchWeb(disableAcex = false, forceAcex = true)
            KIND_WEB -> relaunchWeb(disableAcex = true)
            KIND_NATIVE -> switchToNative()
        }
    }

    /**
     * v1.2.37：闪电包真正写盘成功后，若全局仍是默认的闪电优先（未开“完整显示优先”），
     * 清掉该图历史“记住完整 Web”。典型场景：旧版本因取景缺陷记住了 Web，手动重建出
     * 正确的新闪电包后，返回重进不再被旧记忆留在 Web。全局完整优先开启时不自动改选择。
     */
    private fun clearRememberedWebAfterAcexSaved() {
        if (ViewerPrefs.openFullWebFirst(applicationContext)) return
        val sk = sourceCacheKey ?: cacheKey
        if (sk.isNullOrBlank()) return
        if (ViewerPrefs.isRememberedFullWeb(applicationContext, sk)) {
            ViewerPrefs.setRememberedFullWeb(applicationContext, sk, false)
            appendLog("acex preference cleared: per-file full-web memory reset after package saved")
        }
    }

    /** ACEX 三键：切回完整 Web 内核并在首帧后展开指定面板。 */
    private fun openFullWebWithPanel(panelName: String) {
        relaunchWeb(disableAcex = true, initialPanel = panelName)
    }

    private fun relaunchWeb(
        disableAcex: Boolean,
        initialPanel: String? = null,
        forceAcex: Boolean = false,
        regenAcex: Boolean = false
    ) {
        val source = sourceFile ?: return
        readyCheck?.let(mainHandler::removeCallbacks)
        // 物化通道内切换“极速缓存 / 完整 Web / 面板”时保留通道与 DXF 兼容标志；
        // 失败回退类重启走独立 intent（tableChannel 默认 false），不会回到这里。
        val keepTableChannel = autoLargeCompat
        runCatching {
            startActivity(
                intent(
                    this,
                    source,
                    displayName,
                    forceCompatDwg = keepTableChannel,
                    disableAcex = disableAcex,
                    forceAcex = forceAcex,
                    initialPanel = initialPanel,
                    tableChannel = keepTableChannel,
                    regenAcex = regenAcex
                )
            )
        }
        finish()
    }

    /**
     * v1.2.35：手动重建极速包。快照壳内没有可打包的完整文档，先删旧包并以完整 Web 重开，
     * 首帧稳定后由 [regenAcexRequested] 强制导出；完整 Web 会话内直接删包并重新导出。
     */
    private fun regenerateAcex() {
        val key = cacheKey
        if (key.isNullOrBlank()) {
            appendLog("acex regenerate skipped: no cache key")
            return
        }
        if (acexMode) {
            WebAcexStore.delete(applicationContext, key)
            appendLog("acex regenerate: stale package removed, reopen full web first")
            relaunchWeb(disableAcex = true, regenAcex = true)
            return
        }
        WebAcexStore.delete(applicationContext, key)
        appendLog("acex regenerate: old package removed, export requested")
        markAcexExportBusy(true)
        mainHandler.postDelayed({
            requestAcexExport(key, "manual-regenerate", 1)
        }, 800L)
    }

    private fun switchToNative() {
        ViewerPrefs.setDwgEngine(this, ViewerPrefs.ENGINE_NATIVE)
        val source = sourceFile ?: return
        startActivity(CadActivity.intent(this, source, displayName))
        finish()
    }

    /** 从 ACEX 三键切回时，Web 首帧就绪后自动展开对应面板 / 进入测量。 */
    private fun applyInitialPanelIfNeeded() {
        val target = initialPanel ?: return
        if (initialPanelApplied) return
        initialPanelApplied = true
        when (target) {
            "layer" -> {
                panel = 1
                refreshLayers()
            }
            "layout" -> {
                panel = 2
                refreshLayouts()
            }
            "measure" -> {
                measure = true
                evalString("window.Sheetpad?.startMeasure?.()")
            }
        }
    }

    /**
     * v1.1.0 首帧快照：上次渲染画面直接铺在 WebView 之上，等真场景首屏就绪再淡出。
     * 只做“感知秒开”，不影响任何解析与渲染逻辑；没有快照时行为与之前完全一致。
     *
     * 只截画布中段：顶栏/底部工具条会随截图一起被烤进图片，
     * 所以上下按 chrome 高度留空，和原生浮层位置对齐。
     */
    private fun showFirstFrameSnapshot(holder: FrameLayout, key: String) {
        // v1.2.07：解析期不再显示这张“上次画面”。方法与其读取逻辑保留，仅当前没有调用点。
        if (snapshotView != null) return
        val bytes = WebDxfCacheStore.readFrame(applicationContext, key) ?: return
        val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull() ?: return
        val view = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
            setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
            isClickable = false
            isFocusable = false
            contentDescription = null
        }
        val density = resources.displayMetrics.density
        val insetTop = (SNAPSHOT_INSET_TOP_DP * density).toInt()
        val insetBottom = (SNAPSHOT_INSET_BOTTOM_DP * density).toInt()
        // v1.2.05：不再用上下 margin 把 ImageView 缩小（margin 区会露出 WebView 黑底）。
        // View 全铺并用 padding 把图片压到画布中段，padding 区由自身 #0B1013 背景填满。
        view.setPadding(0, insetTop, 0, insetBottom)
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        holder.addView(view, params)
        snapshotView = view
        if (cacheHit) status = "已显示上次画面，正在解析 Web 缓存 DXF…"
        appendLog("first frame snapshot restored: ${bytes.size} bytes")
    }

    private fun hideFirstFrameSnapshot() {
        val view = snapshotView ?: return
        snapshotView = null
        view.animate().alpha(0f).setDuration(240).withEndAction {
            (view.parent as? ViewGroup)?.removeView(view)
        }.start()
    }

    private fun hideLoadingScrim() {
        val view = loadingScrim ?: return
        loadingScrim = null
        view.animate().alpha(0f).setDuration(220).withEndAction {
            (view.parent as? ViewGroup)?.removeView(view)
        }.start()
    }

    private fun scheduleSnapshotCapture() {
        if (snapshotCaptureRequested) return
        snapshotCaptureRequested = true
        // 首帧回调紧跟一帧渲染，多等 600ms 让管线把线框彻底画完再截图。
        mainHandler.postDelayed({ captureSnapshot() }, 600)
    }

    private fun captureSnapshot() {
        val web = webView ?: return
        val key = cacheKey ?: return
        val width = web.width
        val height = web.height
        if (width <= 0 || height <= 0) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val density = resources.displayMetrics.density
        val insetTop = (SNAPSHOT_INSET_TOP_DP * density).toInt()
        val insetBottom = (SNAPSHOT_INSET_BOTTOM_DP * density).toInt()
        val shotHeight = height - insetTop - insetBottom
        if (shotHeight <= 0) return
        val bitmap = runCatching {
            Bitmap.createBitmap(width, shotHeight, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return
        val location = IntArray(2)
        web.getLocationInWindow(location)
        val rect = Rect(
            location[0],
            location[1] + insetTop,
            location[0] + width,
            location[1] + insetTop + shotHeight
        )
        val window = window ?: return
        runCatching {
            PixelCopy.request(window, rect, bitmap, { result ->
                if (result == PixelCopy.SUCCESS) {
                    val scaled = runCatching {
                        Bitmap.createScaledBitmap(bitmap, width / 2, shotHeight / 2, true)
                    }.getOrNull()
                    val output = scaled ?: bitmap
                    val bytes = runCatching {
                        ByteArrayOutputStream().use { stream ->
                            output.compress(Bitmap.CompressFormat.JPEG, 82, stream)
                            stream.toByteArray()
                        }
                    }.getOrNull()
                    if (bytes != null && WebDxfCacheStore.writeFrame(applicationContext, key, bytes)) {
                        appendLog("first frame snapshot saved: ${bytes.size} bytes")
                    }
                    if (scaled != null && scaled !== bitmap) scaled.recycle()
                } else {
                    appendLog("first frame snapshot skipped: result=$result")
                }
                bitmap.recycle()
            }, mainHandler)
        }.onFailure { failure ->
            bitmap.recycle()
            appendLog("first frame snapshot failed: ${failure.message}")
        }
    }

    private fun appendLog(message: String) {
        val line = message.take(2000)
        logs.add(line)
        // v1.2.34：内存保留最近 500 行（诊断面板可滚动），同时完整落盘，避免关键取景日志被刷掉。
        if (logs.size > 500) logs.removeAt(0)
        Log.i("SheetpadWeb", line)
        runCatching { DiagnosticLogStore.append(applicationContext, line) }
    }

    /**
     * v1.2.38：离线闪电包取景探针——只读磁盘 manifest，把 meta.initialView/viewState/
     * viewExtents/extents、各布局 savedView/fitExtents 与活动布局落诊断日志，用于判定
     * 离线首屏用的是完整 fitBox 还是旧的小保存视图。只读，不改画面。
     */
    private fun probeAcexManifest(pkgDir: File) {
        runCatching {
            val mf = File(pkgDir, ACEX_MANIFEST_FILE)
            if (!mf.isFile) {
                appendLog("acex-manifest: missing ${mf.name}")
                return
            }
            val root = JSONObject(mf.readText())
            val meta = root.optJSONObject("meta")

            fun box(o: JSONObject?, key: String): JSONObject? {
                val v = o?.optJSONObject(key) ?: return null
                return JSONObject().apply {
                    put("minX", v.optDouble("minX", Double.NaN))
                    put("minY", v.optDouble("minY", Double.NaN))
                    put("maxX", v.optDouble("maxX", Double.NaN))
                    put("maxY", v.optDouble("maxY", Double.NaN))
                }
            }

            val vs = meta?.optJSONObject("viewState")
            val viewStateOut = if (vs != null) JSONObject().apply {
                put("centerX", vs.optDouble("centerX", Double.NaN))
                put("centerY", vs.optDouble("centerY", Double.NaN))
                put("zoom", vs.optDouble("zoom", Double.NaN))
                put("fitBox", box(vs, "fitBox"))
            } else null

            val layoutOut = org.json.JSONArray()
            root.optJSONArray("layouts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val l = arr.optJSONObject(i) ?: continue
                    layoutOut.put(JSONObject().apply {
                        put("btrId", l.optString("btrId"))
                        put("name", l.optString("name"))
                        put("model", l.optBoolean("isModelSpace"))
                        put("savedView", box(l, "savedView"))
                        put("fitExtents", box(l, "fitExtents"))
                    })
                }
            }

            val out = JSONObject().apply {
                put("active", root.optString("activeLayoutBtrId"))
                put("initialView", meta?.optString("initialView"))
                put("viewExtents", box(meta, "viewExtents"))
                put("extents", box(meta, "extents"))
                put("viewState", viewStateOut)
                put("layouts", layoutOut)
            }
            appendLog("acex-manifest: $out")
            probeAcexDisk(pkgDir, root)
        }.onFailure {
            appendLog("acex-manifest: err ${it.javaClass.simpleName} ${it.message}")
        }
    }

    /**
     * v1.2.44：只读核对落盘闪电包文件——文件数/总字节、manifest 声明的 chunk 数、
     * 0 字节文件与最小的若干文件，用于判断重进缺几何是否对应分片缺失/截断。
     * 不修改任何文件，也不改变启用/回退逻辑。
     */
    private fun probeAcexDisk(pkgDir: File, manifest: JSONObject?) {
        runCatching {
            val files = pkgDir.walkTopDown().filter { it.isFile }.toList()
            val totalBytes = files.sumOf { it.length() }
            val zeroNames = files.filter { it.length() <= 0L }
                .map { it.relativeTo(pkgDir).path }
            val smallest = files.sortedBy { it.length() }.take(8)
                .joinToString(",") { "${it.relativeTo(pkgDir).path}:${it.length()}" }
            var declaredChunks = -1
            var declaredChunkIds = -1
            if (manifest != null) {
                declaredChunks = manifest.optJSONArray("chunks")?.length() ?: -1
                var ids = 0
                manifest.optJSONArray("layouts")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val l = arr.optJSONObject(i) ?: continue
                        ids += l.optJSONArray("chunkIds")?.length() ?: 0
                    }
                }
                declaredChunkIds = ids
            }
            val out = JSONObject().apply {
                put("files", files.size)
                put("bytes", totalBytes)
                put("declaredChunks", declaredChunks)
                put("declaredChunkIds", declaredChunkIds)
                put("zeroCount", zeroNames.size)
                put("zeroNames", org.json.JSONArray(zeroNames.take(10)))
                put("smallest", smallest)
            }
            appendLog("acex-disk: $out")
        }.onFailure {
            appendLog("acex-disk: err ${it.javaClass.simpleName} ${it.message}")
        }
    }

    private fun evalString(script: String, onValue: (String?) -> Unit = {}) {
        val web = webView ?: return
        web.evaluateJavascript(script) { raw -> onValue(decodeJsString(raw)) }
    }

    // 表格补画探路：只读枚举网页内核暴露的全局对象 / Sheetpad 桥方法 / 当前打开状态，
    // 结果进“运行诊断”日志，用于确定 ACAD_TABLE->*T 块数据的注入入口。不修改画面。
    private var tableProbeDone = false
    private fun probeWebTableBridge() {
        if (tableProbeDone) return
        tableProbeDone = true
        val web = webView ?: return
        web.postDelayed({
            val js = """
            (function(){
              try{
                var r={};
                r.globals=Object.getOwnPropertyNames(window).filter(function(k){
                  return /doc|cad|sheet|viewer|mlight|scene|three|database/i.test(k);
                }).slice(0,60);
                var sp=window.Sheetpad;
                r.spKeys=sp?Object.keys(sp):null;
                try{
                  var st=sp&&sp.getOpenState?sp.getOpenState():null;
                  if(st){
                    var o=(typeof st==='string')?JSON.parse(st):st;
                    r.stateKeys=Object.keys(o);
                    r.state={};
                    ['ready','entities','activeEntities','modelEntities','paperEntities','layout','activeLayout','layoutName','acexState','name','source'].forEach(function(k){
                      if(o[k]!==undefined) r.state[k]=o[k];
                    });
                  }
                }catch(e){ r.stateErr=''+e; }
                ['docManager','dm','viewer','cadViewer','app','__docManager','cadApp'].forEach(function(g){
                  try{
                    var v=window[g];
                    if(v){
                      r[g]=Object.keys(v).filter(function(k){
                        return /data|doc|scene|layout|table|block|database|session|viewer|render|entity/i.test(k);
                      }).slice(0,40);
                    }
                  }catch(e){}
                });
                return JSON.stringify(r);
              }catch(e){ return 'PROBE_ERR '+e; }
            })();
            """.trimIndent()
            evalString(js) { raw ->
                if (!raw.isNullOrBlank()) appendLog("表格探针: ${raw.take(3000)}")
            }
        }, 3500)
    }

    private fun refreshLayers() {
        evalString("window.Sheetpad?.getLayers?.()") { jsonText ->
            val json = jsonText?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@evalString
            layerCurrent = json.optString("current").orEmpty()
            val array = json.optJSONArray("layers") ?: return@evalString
            val result = ArrayList<CadLayer>(array.length())
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                result += CadLayer(
                    name = row.optString("name"),
                    visible = row.optBoolean("visible", true)
                )
            }
            layers = result
        }
    }

    private fun refreshLayouts() {
        evalString("window.Sheetpad?.getLayouts?.()") { jsonText ->
            val json = jsonText?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@evalString
            activeLayout = json.optString("current").orEmpty()
            val array = json.optJSONArray("layouts")
            val result = buildList {
                if (array != null) {
                    for (i in 0 until array.length()) {
                        array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                if (isEmpty() && activeLayout.isNotBlank()) add(activeLayout)
            }
            layouts = result
        }
    }

    private fun scheduleReadyCheck(delayMillis: Long) {
        if (ready || error != null) return
        readyCheck?.let(mainHandler::removeCallbacks)
        val check = object : Runnable {
            override fun run() = pollDocumentState()
        }
        readyCheck = check
        mainHandler.postDelayed(check, delayMillis)
    }

    private fun pollDocumentState() {
        if (ready || error != null) return
        val web = webView ?: return
        web.evaluateJavascript("window.Sheetpad?.getOpenState?.()") { raw ->
            if (ready || error != null) return@evaluateJavascript
            val json = decodeJsString(raw)?.let { runCatching { JSONObject(it) }.getOrNull() }
            val entityCount = json?.optInt("entities", 0) ?: 0
            val activeEntities = json?.optInt("activeEntities", entityCount) ?: entityCount
            val modelEntities = json?.optInt("modelEntities", entityCount) ?: entityCount
            val extentsReady = json?.optBoolean("extentsReady", false) ?: false
            val jsReady = json?.optBoolean("ready", false) ?: false
            val drawable = if (json?.has("drawable") == true) {
                json.optBoolean("drawable", false)
            } else {
                jsReady || activeEntities > 0 || modelEntities > 0 || extentsReady
            }
            if (drawable) {
                onDocumentReady(json)
            } else {
                val phase = json?.optString("phase").orEmpty().ifBlank { "parsing" }
                if (phase != lastWebPhase) {
                    val converting = json?.optBoolean("converting", false) ?: false
                    val processing = json?.optBoolean("processing", false) ?: false
                    appendLog(
                        "web phase: $phase, active=$activeEntities, model=$modelEntities, " +
                            "extents=$extentsReady, converting=$converting, processing=$processing"
                    )
                    lastWebPhase = phase
                }
                status = webLoadingStatus(phase)
                scheduleReadyCheck(600)
            }
        }
    }

    private fun webLoadingStatus(phase: String): String {
        return when (phase) {
            "building" -> when {
                cacheHit -> "正在构建缓存 DXF 图形与文字…"
                forceCompatDwg -> "正在转换 DWG 并构建图形…"
                else -> "正在构建 DWG 图形与文字，大图可能需要数十秒…"
            }
            "text" -> "正在补全文字与标注…"
            "framing" -> "正在取景并渲染首帧…"
            else -> when {
                cacheHit -> "正在解析 Web 缓存 DXF…"
                forceCompatDwg -> "正在兼容转换 DWG…"
                else -> "正在解析 DWG，大图可能需要数十秒…"
            }
        }
    }

    private fun onDocumentReady(state: JSONObject? = null) {
        if (ready) return
        ready = true
        hideFirstFrameSnapshot()
        hideLoadingScrim()
        status = ""
        appendLog("drawable first frame ready: $state")
        refreshLayers()
        refreshLayouts()
        refreshDiagnostics()
        applyInitialPanelIfNeeded()
        val elapsedSeconds = if (loadStartedAt > 0L) {
            (SystemClock.elapsedRealtime() - loadStartedAt) / 1000.0
        } else {
            0.0
        }
        val elapsedText = String.format(java.util.Locale.US, "%.1f", elapsedSeconds)
        if (acexMode) {
            note = "极速包 · ${elapsedText}s"
            return
        }
        // v1.2.02：完成提示压成一行短文案，技术细节仍在诊断面板。
        note = when {
            cacheHit -> "缓存命中 · ${elapsedText}s"
            forceCompatDwg -> "兼容转换 · ${elapsedText}s"
            else -> "打开用时 ${elapsedText}s"
        }
        if (cacheKey != null) {
            // cacheKey 是可变成员，这里用非空取值固定成本次调度的局部键。
            val key = cacheKey ?: return
            val sourceBytes = sourceFile?.length() ?: 0L

            // v1.2.13 缓存模式：
            //  自动——大小分界（默认 8MB，可在缓存设置调整）/ 二次打开 / 慢首帧 触发极速包固化；
            //  手动极速包——不限大小，等同旧“全量极速缓存实验”；
            //  手动 Web / 原生——不主动调度极速包，DXF 安全转换与原生内核缓存按各自链路进行。
            // 已生成缓存的命中、解析兜底与下方 DXF 延迟导出保护不受影响。
            val openCount = ViewerPrefs.bumpAcexOpenCount(applicationContext, key)
            val cacheMode = ViewerPrefs.cacheMode(applicationContext)
            val manualKind = ViewerPrefs.manualCacheKind(applicationContext)
            val acexThresholdBytes =
                ViewerPrefs.acexSizeThresholdMb(applicationContext) * 1024L * 1024L
            val largeSource = sourceBytes >= acexThresholdBytes
            val slowFirstFrame = elapsedSeconds >= ACEX_ADOPT_SLOW_SECONDS
            val manualAcexAll = cacheMode == ViewerPrefs.CACHE_MODE_MANUAL &&
                manualKind == ViewerPrefs.CACHE_KIND_ACEX
            val adoptReason = when {
                manualAcexAll -> "manual-acex"
                cacheMode == ViewerPrefs.CACHE_MODE_AUTO && largeSource -> "large"
                cacheMode == ViewerPrefs.CACHE_MODE_AUTO && openCount >= 2 -> "reopen#$openCount"
                cacheMode == ViewerPrefs.CACHE_MODE_AUTO && slowFirstFrame ->
                    "slow-${elapsedText}s"
                else -> null
            }
            // v1.2.35：完整显示优先（全局或按图记忆），且本次不是显式要闪电/手动重建时，
            // 首帧后不再自动固化极速包（包括全局“手动极速包”模式），避免后台反复导出失败抢资源。
            val prefStableKey = sourceCacheKey ?: key
            val globalFullWeb = ViewerPrefs.openFullWebFirst(applicationContext)
            val rememberedFullWeb = prefStableKey.isNotBlank() &&
                ViewerPrefs.isRememberedFullWeb(applicationContext, prefStableKey)
            val forceRegen = regenAcexRequested
            regenAcexRequested = false
            val suppressAutoAcex = !forceAcex && !forceRegen &&
                (globalFullWeb || rememberedFullWeb)

            val adoptWanted = ACEX_ENABLED && adoptReason != null &&
                !suppressAutoAcex && !forceRegen
            // v1.2.29：手动指定极速缓存是用户显式选择，不被自动失败退避挡住；
            // 自动（大图/二次打开/慢首帧）策略仍按 WebAcexExportPolicy 冷却。
            val policyBlocked = adoptWanted && !manualAcexAll &&
                !WebAcexExportPolicy.shouldAutoExport(applicationContext, key)
            val acexAllowed = adoptWanted && !policyBlocked

            if (forceRegen && ACEX_ENABLED) {
                markAcexExportBusy(true)
                mainHandler.postDelayed({
                    requestAcexExport(key, "manual-regenerate", 1)
                }, ACEX_EXPORT_DELAY_MS)
            } else if (suppressAutoAcex && adoptReason != null) {
                appendLog("acex auto-export skipped: full-web preference ($adoptReason)")
            }

            if (policyBlocked) {
                val mins = WebAcexExportPolicy.backoffRemainingMs(applicationContext, key) / 60000L
                appendLog("acex export backed off ($adoptReason), retry after ${mins}min")
            } else if (acexAllowed) {
                val acexKey = key
                // v1.2.14：加载完成即打包，不再按大小/空闲延迟。是否真的可以打包由前端判断：
                // 几何转换稳定（entity 计数连续稳定）后才动手，避免导出半成品极速包。
                // v1.2.30：调度后顶部进度条即开始显示，让用户知道闪电缓存正在生成。
                markAcexExportBusy(true)
                val delay = ACEX_EXPORT_DELAY_MS
                val reason = adoptReason ?: "auto"
                mainHandler.postDelayed({
                    requestAcexExport(acexKey, reason, 1)
                }, delay)
            }

            // DXF 延迟导出只留给“小文件且本次不固化极速包”的情况，避免 dxfOut 与 ACEX 打包
            // 在用户停手时并发抢占主线程/内存。命中 Web 缓存时本来就没有源 DWG 可写，跳过。
            when {
                acexAllowed ->
                    appendLog("skip delayed dxfOut: acex adoption scheduled ($adoptReason)")
                cacheWriterEnabled && sourceBytes <= DXF_DELAYED_EXPORT_MAX_SOURCE_BYTES ->
                    mainHandler.postDelayed({
                        appendLog("dxf cache export scheduled")
                        evalString("window.Sheetpad?.exportDxfCache?.(${JSONObject.quote(key)})")
                    }, 60000)
                else ->
                    appendLog("skip delayed dxfOut (cacheHit=$cacheHit, source=${sourceBytes / 1024 / 1024}MB)")
            }
        }
    }

    private fun refreshDiagnostics() {
        evalString("window.Sheetpad?.getDiagnostics?.()") { jsonText ->
            if (!jsonText.isNullOrBlank()) appendLog("diagnostics: $jsonText")
        }
    }

    /**
     * v1.2.02：看图页三点菜单只保留「分享文件」。库内原件在 FileProvider 的 sheetpad/ 下可直接分享；
     * 外部打开/缓存副本先复制到 cache/shared（file_paths 已声明），避免路径未暴露导致分享失败。
     */
    private fun shareSourceFile() {
        val src = sourceFile
        if (src == null || !src.isFile || src.length() <= 0L) {
            appendLog("share skipped: source missing")
            return
        }
        val canDirect = runCatching {
            src.canonicalPath.contains("/sheetpad/")
        }.getOrDefault(false)
        val target = if (canDirect) {
            src
        } else {
            val dir = File(cacheDir, "shared").apply { mkdirs() }
            val safe = src.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "drawing.dwg" }
            val out = File(dir, safe)
            runCatching {
                src.inputStream().use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                out
            }.getOrElse {
                appendLog("share copy failed: ${it.message}")
                return
            }
        }
        val ok = com.sheetpad.app.data.ShareActions.shareFiles(this, listOf(target))
        if (!ok) appendLog("share failed: no receiving app or provider error")
    }

    override fun onDestroy() {
        readyCheck?.let(mainHandler::removeCallbacks)
        mainHandler.removeCallbacksAndMessages(null)
        webView?.apply {
            stopLoading()
            (parent as? ViewGroup)?.removeView(this)
            destroy()
        }
        webView = null
        dxfCacheStore?.close()
        dxfCacheStore = null
        super.onDestroy()
    }
}

@Composable
private fun WebDwgShellOverlay(
    prepared: File?,
    ready: Boolean,
    status: String,
    error: String?,
    diagnostics: String,
    lastLog: String,
    panel: Int,
    measure: Boolean,
    measureMode: String,
    onMeasureMode: (String) -> Unit,
    note: String?,
    layers: List<CadLayer>,
    layerCurrent: String,
    layouts: List<String>,
    activeLayout: String,
    onBack: () -> Unit,
    onPanelLayer: () -> Unit,
    onPanelMeasure: () -> Unit,
    onPanelLayout: () -> Unit,
    onClearMeasure: () -> Unit,
    onToggleLayer: (String, Boolean) -> Unit,
    onPickLayer: (String) -> Unit,
    onPickLayout: (String) -> Unit,
    onUseNative: () -> Unit,
    onShare: () -> Unit = {},
    acexMode: Boolean = false,
    acexChromeDp: Float = 0f,
    acexBusy: Boolean = false,
    acexProgress: Float? = null,
    cacheKinds: Int = 0,
    currentCacheKind: Int = 0,
    onSelectCache: (Int) -> Unit = {},
    onCacheSingle: (Int) -> Unit = {},
    onRegenerateAcex: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    // 空白但不报错时没有入口看日志，真机问题就无法定位。这里给一个常显的「诊断」入口。
    var showDiagnostics by remember { mutableStateOf(false) }
    // v1.1.12：诊断日志一键复制到剪贴板，方便直接发出来。
    var logCopied by remember { mutableStateOf(false) }
    LaunchedEffect(logCopied) {
        if (logCopied) {
            delay(1400)
            logCopied = false
        }
    }
    var localNote by remember { mutableStateOf(note) }
    LaunchedEffect(note) {
        localNote = note
        if (note != null) {
            delay(1800)
            localNote = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (prepared == null || error != null) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                if (error != null) {
                    WebDwgErrorPane(
                        message = error,
                        diagnostics = diagnostics,
                        onBack = onBack,
                        onUseNative = onUseNative
                    )
                } else {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Palette.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(status, fontSize = 13.sp, color = Palette.sub, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        if (error == null) {
            // v1.2.03：短状态文案悬浮在诊断胶囊下方，不参与顶栏测量，避免左右圆钮被挤下移。
            val brief = if (ready) null else briefLoadingText(status)
            // 进度只保留主题色活动条，不画灰色轨道，顶部也不铺底色。
            // v1.2.30：图纸就绪后，闪电缓存导出中继续显示同款顶部进度条；比例未知时走不确定动画。
            val barModifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 1.dp, start = 14.dp, end = 14.dp)
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
            if (!ready || acexBusy) {
                val barProgress = acexProgress
                if (!ready || barProgress == null) {
                    LinearProgressIndicator(
                        modifier = barModifier,
                        color = Palette.accent,
                        trackColor = Color.Transparent
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { barProgress },
                        modifier = barModifier,
                        color = Palette.accent,
                        trackColor = Color.Transparent
                    )
                }
            }
            if (brief != null) {
                Text(
                    brief,
                    fontSize = 10.sp,
                    color = Palette.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 55.dp)
                        .widthIn(max = 230.dp)
                )
            }
            // v1.2.05：顶栏改为叠放——左组（返回 + 缓存方式）、诊断相对整行居中、右组内核/更多。
            Box(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .height(42.dp)
            ) {
                Row(
                    Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(SHELL_CHIP_BG)
                        .border(androidx.compose.foundation.BorderStroke(1.dp, SHELL_CHIP_LINE), RoundedCornerShape(21.dp))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_back),
                        contentDescription = "返回",
                        tint = Palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                CacheKindEntry(
                    kinds = cacheKinds,
                    current = currentCacheKind,
                    onSelect = onSelectCache,
                    onSingle = onCacheSingle,
                    onRegenerateAcex = onRegenerateAcex
                )
                }

                Box(
                    Modifier
                        .align(Alignment.Center)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(SHELL_CHIP_BG)
                        .border(androidx.compose.foundation.BorderStroke(1.dp, SHELL_CHIP_LINE), RoundedCornerShape(21.dp))
                        .clickable { showDiagnostics = true }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("诊断", fontSize = 12.sp, color = Palette.sub)
                }

                Row(
                    Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 当前是 Web/ACEX 内核，按钮显示层叠图纸；点击切到原生。
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .background(SHELL_CHIP_BG)
                            .border(androidx.compose.foundation.BorderStroke(1.dp, SHELL_CHIP_LINE), RoundedCornerShape(21.dp))
                            .clickable(onClick = onUseNative),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_sp_layers_doc),
                            contentDescription = "切换到原生内核",
                            tint = WEB_KIND_COLOR,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .background(if (menuOpen) Color(0xF21B3A48) else SHELL_CHIP_BG)
                                .border(
                                    androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (menuOpen) Palette.accentLine else SHELL_CHIP_LINE
                                    ),
                                    RoundedCornerShape(21.dp)
                                )
                                .clickable { menuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_more),
                                contentDescription = "更多",
                                tint = Palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        // v1.2.08：换成与 PDF 阅读页同一套「图标 + 文字」下拉面板，文字同步收短为「分享」。
                        SpMenuPanel(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                            SpMenuRow(
                                label = "分享",
                                iconRes = R.drawable.ic_share,
                                onClick = {
                                    menuOpen = false
                                    onShare()
                                }
                            )
                        }
                    }
                }
            }
        }

        // v1.2.02：加载状态/进度移到顶部（诊断胶囊下方 + 状态栏细条），
        // 原始 phase/JSON 只保留在「诊断」面板，不再在画布底部堆叠。

        if (showDiagnostics) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xF20B1013))
                    .clickable { showDiagnostics = false }
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("运行诊断", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (logCopied) {
                                Text("已复制", fontSize = 11.sp, color = Palette.accent)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                "复制",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(
                                        androidx.compose.foundation.BorderStroke(1.dp, Palette.accentLine),
                                        RoundedCornerShape(11.dp)
                                    )
                                    .clickable {
                                        val text = diagnostics.ifBlank { "（还没有日志）" }
                                        runCatching {
                                            val cm = context.getSystemService(
                                                android.content.Context.CLIPBOARD_SERVICE
                                            ) as android.content.ClipboardManager
                                            cm.setPrimaryClip(
                                                android.content.ClipData.newPlainText("Sheetpad CAD 诊断", text)
                                            )
                                        }
                                        logCopied = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "分享文件",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(
                                        androidx.compose.foundation.BorderStroke(1.dp, Palette.accentLine),
                                        RoundedCornerShape(11.dp)
                                    )
                                    .clickable {
                                        val share = DiagnosticLogStore.shareIntent(context)
                                        if (share != null) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent.createChooser(share, "分享诊断日志")
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text("点空白处关闭", fontSize = 11.sp, color = Palette.sub)
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            diagnostics.ifBlank { "（还没有日志）" },
                            fontSize = 10.sp,
                            color = Color(0xB3C8D2DA),
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        // v1.2.05：ACEX 极速包也显示统一的原生三键（图层/测量/布局）。其桥接不完整，
        // 点击由 Activity 带 disableAcex 切回完整 Web 并自动展开面板，因此这里不在 ACEX
        // 下挂载依赖 Web 数据的图层/布局面板。
        if (ready && error == null) {
            CadTools(
                layerCount = layers.size,
                measure = measure,
                // Web 内核不向原生层暴露测量点数；null 表示数量未知，而不是 0。
                measureCount = null,
                measureMode = measureMode,
                onMeasureMode = onMeasureMode,
                panel = panel,
                onLayer = onPanelLayer,
                onMeasure = onPanelMeasure,
                onLayout = onPanelLayout,
                onClearMeasure = onClearMeasure
            )

            if (!acexMode) {
                when (panel) {
                    1 -> LayerPanel(
                        layers = layers,
                        current = layerCurrent,
                        onToggle = onToggleLayer,
                        onPick = onPickLayer
                    )

                    2 -> {
                        val labels = layouts.associateWith { if (it == "Model") "模型" else it }
                        val rows = layouts.map { (labels[it] ?: it) to -1 }
                        LayoutPanel(
                            rows = rows,
                            current = labels[activeLayout] ?: activeLayout,
                            showCounts = false,
                            onPick = onPickLayout
                        )
                    }
                }
            }
        }

        localNote?.let { text ->
            // v1.2.05：ACEX 自带网页工具条已隐藏，底部统一为原生三键，提示条用同一避让高度。
            val noteModifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp)
            Box(noteModifier) {
                MessagePill(text)
            }
        }
    }
}

/** Web/ACEX 内核标识色（层叠图纸，琥珀）；原生芯片绿见 CanvasShell。 */
private val WEB_KIND_COLOR = Color(0xFFE7B36A)

/** 顶部诊断下方的一句话状态：去掉实体数/耗时等技术细节，完整内容在诊断面板。 */
private fun briefLoadingText(status: String?): String? {
    val s = status?.trim().orEmpty()
    if (s.isBlank()) return null
    return when {
        s.contains("兼容转换") || s.contains("转换 DWG") -> "正在兼容转换…"
        s.contains("缓存 DXF") && (s.contains("构建") || s.contains("图形")) -> "正在构建图形…"
        s.contains("解析 Web 缓存") || s.contains("读取 Web") || s.contains("缓存") -> "正在读取缓存…"
        s.contains("构建") || s.contains("图形与文字") -> "正在构建图形…"
        s.contains("补全文字") -> "正在补全文字…"
        s.contains("取景") || s.contains("首帧") || s.contains("渲染") -> "正在渲染…"
        s.contains("解析") || s.contains("DWG") -> "正在解析图纸…"
        s.contains("打开") -> "正在打开…"
        else -> s.take(14)
    }
}

@Composable
private fun CadScreen(path: String, name: String, onBack: () -> Unit, onShare: () -> Unit) {
    val context = LocalContext.current
    val cache = remember { DerivedCache(context) }

    var doc by remember { mutableStateOf<CadDocument?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("正在打开…") }
    var progress by remember { mutableStateOf<Float?>(null) }
    var cadView by remember { mutableStateOf<CadView?>(null) }
    var panel by remember { mutableStateOf(0) }          // 0 收起 / 1 图层 / 2 布局 / 3 诊断
    var measure by remember { mutableStateOf(false) }
    var measureCount by remember { mutableStateOf(0) }
    var activeLayout by remember { mutableStateOf<String?>(null) }
    var layerRows by remember { mutableStateOf<List<CadLayer>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    // 长告警（例如天正对象缺失）挂在图层/布局面板底部，不抢提示条的位置
    var warnText by remember { mutableStateOf<String?>(null) }
    // v1.2.23 临时诊断：解析告警原样保留，供原生诊断面板对照（基准图 warnings=1）
    var diagWarnings by remember { mutableStateOf<List<String>>(emptyList()) }

    // v1.2.06：返回旁缓存方式图标。仅 DWG 链路存在极速/Web 转换缓存；磁盘探测到任一才显示。
    val isDwg = name.substringAfterLast('.', "").equals("dwg", ignoreCase = true)
    var cacheKinds by remember { mutableStateOf(0) }
    LaunchedEffect(path) {
        if (!isDwg) return@LaunchedEffect
        cacheKinds = withContext(Dispatchers.IO) { probeDwgCacheKinds(context, File(path)) }
    }
    val switchCacheKind: (Int) -> Unit = { kind ->
        when (kind) {
            WebDwgShellActivity.KIND_NATIVE -> note = "当前为原生缓存"
            WebDwgShellActivity.KIND_ACEX, WebDwgShellActivity.KIND_WEB -> {
                ViewerPrefs.setDwgEngine(context, ViewerPrefs.ENGINE_WEB)
                context.startActivity(
                    WebDwgShellActivity.intent(
                        context = context,
                        file = File(path),
                        name = name,
                        disableAcex = kind == WebDwgShellActivity.KIND_WEB,
                        forceAcex = kind == WebDwgShellActivity.KIND_ACEX
                    )
                )
                (context as? android.app.Activity)?.finish()
            }
        }
    }

    LaunchedEffect(path) {
        val file = File(path)
        progress = -1f
        status = "正在打开…"
        // 应用库文件名就是内容 SHA；只有外部直接打开的临时文件才需要现场通读计算。
        val sha = sourceFingerprint(file).third
            ?: withContext(Dispatchers.IO) { sha256(file) }

        // 1) 先看缓存：导入时已经预处理过，这里只读几 MB 二进制
        if (sha != null) {
            val cached = withContext(Dispatchers.IO) { cache.load(sha) }
            if (cached != null) {
                doc = cached
                diagWarnings = emptyList()
                status = "${cached.entities.size} 个图形 · ${cached.sourceFormat} · 已用缓存"
                progress = null
                return@LaunchedEffect
            }
        }

        // 2) 没缓存就解析：DWG 要先转 DXF（拿不到百分比，走不确定进度），解析本身有百分比
        status = "正在转换 DWG…"
        val result = withContext(Dispatchers.IO) {
            runCatching {
                CadFileIo().openLocal(file, name, onProgress = { percent: Int ->
                    progress = percent / 100f
                    status = "正在解析图纸… $percent%"
                })
            }
        }
        result.onSuccess { opened ->
            when (opened) {
                is CadFileIo.OpenResult.Drawing -> {
                    doc = opened.doc
                    diagWarnings = opened.warnings
                    status = "${opened.doc.entities.size} 个图形 · ${opened.doc.sourceFormat}"
                    // v1.0.33：把解析告警里最要紧的一条回显出来（原来攒了 warnings 但一条都没给用户看）。
                    // 这份图最典型的是"含天正自定义对象、没有代理图形"——平面图成片消失就是这么来的，
                    // 不说明白用户只会以为是我们少画了。告警本身很长，提示条只放前半句。
                    opened.warnings.firstOrNull { it.contains("天正") }?.let { w ->
                        note = "图里有天正自定义对象，平面图需另存 DXF 才能显示"
                        warnText = w
                    }
                    progress = null
                    if (sha != null) {
                        withContext(Dispatchers.IO) { cache.save(sha, opened.doc) }
                    }
                }

                is CadFileIo.OpenResult.Archive -> error = "这个文件是压缩包，先进压缩包再点里面的图纸"
            }
        }.onFailure { failure ->
            progress = null
            error = friendly(failure)
        }
    }

    LaunchedEffect(note) {
        if (note != null) {
            delay(2600)
            note = null
        }
    }

    LaunchedEffect(panel, doc) {
        if (panel == 1) layerRows = collectLayers(doc)
    }

    // 测量点名册在 CadView 里，点图时不会主动回来，测量态下低频同步一次
    LaunchedEffect(measure, cadView) {
        while (measure) {
            measureCount = cadView?.measureCount ?: 0
            delay(300)
        }
        measureCount = 0
    }

    CanvasShell(
        onBack = onBack,
        progress = if (doc == null && error == null) progress else null,
        progressLabel = if (doc == null && error == null) status else null,
        onDiagnostics = { panel = if (panel == 3) 0 else 3 },
        actions = listOf(
            ViewerAction(label = "分享", iconRes = R.drawable.ic_share, onClick = onShare)
        ),
        onSwitchEngine = if (name.substringAfterLast('.', "").equals("dwg", ignoreCase = true)) {
            {
                ViewerPrefs.setDwgEngine(context, ViewerPrefs.ENGINE_WEB)
                context.startActivity(
                    WebDwgShellActivity.intent(
                        context, File(path), name, allowAutoCompat = true
                    )
                )
                (context as? android.app.Activity)?.finish()
            }
        } else {
            null
        },
        leftLeading = if (isDwg && cacheKinds != 0) {
            {
                CacheKindEntry(
                    kinds = cacheKinds,
                    current = WebDwgShellActivity.KIND_NATIVE,
                    onSelect = switchCacheKind,
                    onSingle = switchCacheKind
                )
            }
        } else {
            null
        }
    ) {
        when {
            error != null -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                ErrorPane(error!!, onBack)
            }

            doc == null -> Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
                Veil(status, spinner = false)
            }

            else -> Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        CadView(ctx).also { view ->
                            view.setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
                            // v1.2.07：原生内核同样跟「CAD 缩放设置」的倍速走。
                            view.zoomSpeed = ViewerPrefs.cadZoomSpeed(ctx)
                            cadView = view
                        }
                    },
                    update = { view ->
                        val target = doc
                        if (target != null && view.doc !== target) {
                            view.onStatus = { msg -> status = msg }
                            view.setDocument(target, fit = true)
                            // 与 CadView 保持一致：默认页是图元最多的那一页，面板要跟着高亮
                            activeLayout = target.primaryLayoutName()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 选中的布局里一个图元都没有：给一句人话，免得用户以为图丢了
        val emptyLayout = doc?.let { d ->
            activeLayout != null && (d.layouts.firstOrNull { it.name == activeLayout }?.entityCount ?: 0) == 0
        } ?: false
        if (emptyLayout) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xB30F1618))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    "「$activeLayout」里没有图形\n切回模型空间，或在电脑上检查这张布局有没有视口",
                    fontSize = 12.sp,
                    color = Palette.sub,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }

        // 底部工具条：三个图标（图层 / 测量 / 布局），常显；图层与布局的面板从图标上方弹出。
        val loaded = doc
        if (loaded != null) {
            CadTools(
                layerCount = loaded.layers.size,
                measure = measure,
                measureCount = measureCount,
                panel = panel,
                onLayer = { panel = if (panel == 1) 0 else 1 },
                onMeasure = {
                    panel = 0
                    measure = !measure
                    cadView?.setMode(if (measure) CadView.Mode.MEASURE else CadView.Mode.PAN)
                    if (!measure) cadView?.clearMeasure()
                },
                onLayout = { panel = if (panel == 2) 0 else 2 },
                onClearMeasure = {
                    cadView?.clearMeasure()
                    measureCount = 0
                }
            )

            when (panel) {
                1 -> LayerPanel(
                    layers = layerRows,
                    current = cadView?.currentLayer ?: "0",
                    onToggle = { name, visible ->
                        cadView?.setLayerVisible(name, visible)
                        layerRows = collectLayers(loaded)
                    },
                    onPick = { name ->
                        cadView?.applyCurrentLayer(name)
                        note = "当前层：$name"
                    }
                )

                2 -> LayoutPanel(
                    warning = warnText,
                    rows = loaded.layouts.map { it.name to it.entityCount },
                    current = activeLayout ?: loaded.layouts.firstOrNull()?.name ?: "模型空间",
                    onPick = { layoutName ->
                        activeLayout = layoutName
                        measure = false
                        cadView?.setMode(CadView.Mode.PAN)
                        cadView?.clearMeasure()
                        cadView?.setActiveLayout(layoutName)
                        panel = 0
                        note = "已切到「$layoutName」"
                    }
                )

                3 -> DiagnosticsPanel(loaded, diagWarnings, activeLayout, cadView?.drawDiag)
            }
        }

        note?.let { text ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) { MessagePill(text) }
        }
    }
}

/** 图层按"图元多的在前"排，空图层沉底 */
private fun collectLayers(doc: CadDocument?): List<CadLayer> {
    val d = doc ?: return emptyList()
    val count = HashMap<String, Int>()
    for (e in d.entities) count[e.layer] = (count[e.layer] ?: 0) + 1
    return d.layers.values.sortedWith(
        compareByDescending<CadLayer> { count[it.name] ?: 0 }.thenBy { it.name }
    )
}

/**
 * v1.2.05：返回按钮旁的“当前缓存方式”入口。
 * 无缓存（kinds=0）时不显示；存在两种及以上缓存时点击弹出选择，仅一种时交由调用方处理。
 *
 * v1.2.06：改为 internal 供原生 [CadScreen] 的 CanvasShell 复用。current 表示当前查看内核，
 * 允许它不在 kinds 中（例如原生实时解析、尚未落 model.bin）：图标仍按当前内核显示，
 * 但菜单只对 kinds 内且与 current 相同的项打勾。
 */
@Composable
internal fun CacheKindEntry(
    kinds: Int,
    current: Int,
    onSelect: (Int) -> Unit,
    onSingle: (Int) -> Unit,
    onRegenerateAcex: (() -> Unit)? = null
) {
    if (kinds == 0 && onRegenerateAcex == null) return
    var expanded by remember { mutableStateOf(false) }
    val known = current == WebDwgShellActivity.KIND_ACEX ||
        current == WebDwgShellActivity.KIND_WEB ||
        current == WebDwgShellActivity.KIND_NATIVE
    val iconKind = if (known) current else Integer.lowestOneBit(kinds)
    val icon = when (iconKind) {
        WebDwgShellActivity.KIND_NATIVE -> R.drawable.ic_sp_chip
        WebDwgShellActivity.KIND_WEB -> R.drawable.ic_sp_layers_doc
        else -> R.drawable.ic_sp_bolt
    }
    val tint = when (iconKind) {
        WebDwgShellActivity.KIND_NATIVE -> Color(0xFF5FD39A)
        WebDwgShellActivity.KIND_WEB -> Color(0xFFE7B36A)
        else -> Color(0xFF1FA8E4)
    }
    Box {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(if (expanded) Color(0xF21B3A48) else SHELL_CHIP_BG)
                .border(
                    androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (expanded) Palette.accentLine else SHELL_CHIP_LINE
                    ),
                    RoundedCornerShape(21.dp)
                )
                .clickable {
                    if (Integer.bitCount(kinds) >= 2 || onRegenerateAcex != null) {
                        expanded = true
                    } else {
                        // 单项时回调实际存在的那一种缓存，而不是可能未落盘的当前内核。
                        onSingle(Integer.lowestOneBit(kinds))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon),
                contentDescription = "缓存方式",
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        // v1.2.08：与顶栏三点菜单统一成同一套下拉面板（深色底 + 20dp 图标 + 48dp 行高）。
        SpMenuPanel(expanded = expanded, onDismiss = { expanded = false }, width = 218.dp) {
            if (kinds and WebDwgShellActivity.KIND_ACEX != 0) {
                CacheMenuRow(
                    WebDwgShellActivity.KIND_ACEX, "极速缓存",
                    R.drawable.ic_sp_bolt, Color(0xFF1FA8E4), current
                ) { expanded = false; onSelect(it) }
            }
            if (kinds and WebDwgShellActivity.KIND_WEB != 0) {
                CacheMenuRow(
                    WebDwgShellActivity.KIND_WEB, "Web 转换缓存",
                    R.drawable.ic_sp_layers_doc, Color(0xFFE7B36A), current
                ) { expanded = false; onSelect(it) }
            }
            if (kinds and WebDwgShellActivity.KIND_NATIVE != 0) {
                CacheMenuRow(
                    WebDwgShellActivity.KIND_NATIVE, "原生缓存",
                    R.drawable.ic_sp_chip, Color(0xFF5FD39A), current
                ) { expanded = false; onSelect(it) }
            }
            // v1.2.35：手动删旧包并重建闪电，失败原因写入诊断日志。
            if (onRegenerateAcex != null) {
                SpMenuRow(
                    label = "闪电显示异常？重新生成",
                    iconRes = R.drawable.ic_refresh,
                    iconTint = Color(0xFF8FB6C4),
                    active = false,
                    onClick = {
                        expanded = false
                        onRegenerateAcex()
                    }
                )
            }
        }
    }
}

@Composable
private fun CacheMenuRow(
    kind: Int,
    label: String,
    iconRes: Int,
    tint: Color,
    activeKind: Int,
    onPick: (Int) -> Unit
) {
    val active = kind == activeKind
    // v1.2.08：行样式收敛到 SpMenuRow（48dp 行高 / 行内圆角 12 / 20dp 图标 / 14sp）。
    SpMenuRow(
        label = label,
        iconRes = iconRes,
        iconTint = tint,
        active = active,
        onClick = { onPick(kind) }
    )
}

/** 底部工具条：三个纯图标按钮，常显；选中态天青底 + 天青描边 */
@Composable
private fun BoxScope.CadTools(
    layerCount: Int,
    measure: Boolean,
    measureCount: Int?,
    measureMode: String = "distance",
    onMeasureMode: ((String) -> Unit)? = null,
    panel: Int,
    onLayer: () -> Unit,
    onMeasure: () -> Unit,
    onLayout: () -> Unit,
    onClearMeasure: () -> Unit
) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (measure) {
            MeasureHint(count = measureCount, onClear = onClearMeasure)
            if (onMeasureMode != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xEB0F1618))
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf("distance" to "距离", "continuous" to "连续", "area" to "面积").forEach { (mode, label) ->
                        val selected = measureMode == mode
                        Text(
                            label,
                            fontSize = 11.sp,
                            color = if (selected) Palette.accent else Palette.sub,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Palette.accentSoft else Color.Transparent)
                                .clickable { onMeasureMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(26.dp))
                .background(SHELL_CHIP_BG)
                .border(androidx.compose.foundation.BorderStroke(1.dp, SHELL_CHIP_LINE), RoundedCornerShape(26.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolCell(R.drawable.ic_layer, "图层", panel == 1, onLayer)
            ToolCell(R.drawable.ic_measure, "测量", measure, onMeasure)
            ToolCell(R.drawable.ic_layout, "布局", panel == 2, onLayout)
        }
    }
}

@Composable
private fun ToolCell(iconRes: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(15.dp))
            .then(
                if (selected) Modifier
                    .background(Palette.accentSoft)
                    .border(androidx.compose.foundation.BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(15.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = label,
            tint = if (selected) Palette.accent else Palette.sub,
            modifier = Modifier.size(21.dp)
        )
    }
}

/** 测量态下的一条细提示 + 清空 */
@Composable
private fun MeasureHint(count: Int?, onClear: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xEB0F1618))
            .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            when {
                count == null -> "测量中 · 点选图纸测量"
                count == 0 -> "点两点测距；继续加点测连续长度与面积"
                else -> "已测 $count 个点"
            },
            fontSize = 11.sp,
            color = Palette.sub
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "清空",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (count == null || count > 0) Palette.accent else Palette.sub,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                // Web 测量点数未知时仍允许清空，避免只能关闭测量模式才能清除。
                .clickable(enabled = count == null || count > 0, onClick = onClear)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/** 图层面板：贴在工具条上方，眼睛开关显隐，点名字切当前层 */
@Composable
private fun BoxScope.LayerPanel(
    layers: List<CadLayer>,
    current: String,
    onToggle: (String, Boolean) -> Unit,
    onPick: (String) -> Unit
) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 104.dp, start = 16.dp, end = 16.dp)
            .width(268.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF20F1618))
            .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp)
    ) {
        Text(
            "图层 · ${layers.size}",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Palette.text,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
        )
        if (layers.isEmpty()) {
            Text(
                "这张图没有图层信息",
                fontSize = 12.sp,
                color = Palette.sub,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            layers.forEach { layer ->
                val isCurrent = layer.name == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(layer.name) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        layer.name,
                        fontSize = 12.5.sp,
                        color = when {
                            !layer.visible -> Color(0xFF5D6A72)
                            isCurrent -> Palette.accentText
                            else -> Palette.text
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCurrent) {
                        Text("当前", fontSize = 10.sp, color = Palette.accent, modifier = Modifier.padding(end = 6.dp))
                    }
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onToggle(layer.name, !layer.visible) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(if (layer.visible) R.drawable.ic_eye else R.drawable.ic_eye_off),
                            contentDescription = if (layer.visible) "隐藏" else "显示",
                            tint = if (layer.visible) Palette.accent else Color(0xFF4C5860),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 布局面板：模型空间 + 各具名布局 */
@Composable
private fun BoxScope.LayoutPanel(
    rows: List<Pair<String, Int>>,
    current: String,
    warning: String? = null,
    showCounts: Boolean = true,
    onPick: (String) -> Unit
) {
    val names = rows
    Column(
        Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(bottom = 104.dp, end = 14.dp)
            .width(250.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF20F1618))
            .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp)
    ) {
        Text(
            "布局 · ${names.size}",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Palette.text,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
        )
        Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
            rows.forEachIndexed { index, row ->
                val item = row.first
                val count = row.second
                val selected = item == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (selected) Modifier
                                .background(Palette.accentSoft)
                                .border(androidx.compose.foundation.BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .clickable { onPick(item) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item,
                        fontSize = 12.5.sp,
                        color = if (selected) Palette.accentText else Palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val trailing = when {
                        index == 0 -> "模型"
                        showCounts && count == 0 -> "空"
                        showCounts -> "$count"
                        else -> ""
                    }
                    if (trailing.isNotBlank()) {
                        Text(
                            trailing,
                            fontSize = 10.sp,
                            color = if (selected) Palette.accent else Palette.sub
                        )
                    }
                }
            }
        }
        Text(
            "切换后只显示该布局里的图形",
            fontSize = 10.5.sp,
            color = Palette.sub,
            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
        )
        // v1.0.33：文件级告警挂在这里（天正对象缺失等），比一闪而过的提示条更有用
        if (!warning.isNullOrBlank()) {
            Text(
                warning,
                fontSize = 10.sp,
                color = Color(0xFFFFB74D),
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)
            )
        }
    }
}

/**
 * v1.2.23 临时诊断面板：把真机解析出来的实体总数 / 类型计数 / 布局归属 / 图层可见性 /
 * 告警原样摊开，用于和沙箱基准（4787：Line 2296 / Polyline 901 / Arc 538 / Text 385 /
 * Insert 354 / Circle 270 / Point 36 / Viewport 7）对照，区分"真机解析少"还是"没画出来"。
 */
@Composable
private fun BoxScope.DiagnosticsPanel(
    doc: CadDocument,
    warnings: List<String>,
    activeLayout: String?,
    diagStats: DrawDiagStats?
) {
    val typeCount = LinkedHashMap<String, Int>()
    val layerCount = HashMap<String, Int>()
    var allowed = 0
    doc.entities.forEachIndexed { i, e ->
        val t = e::class.simpleName?.removeSuffix("Entity") ?: e.javaClass.simpleName
        typeCount[t] = (typeCount[t] ?: 0) + 1
        layerCount[e.layer] = (layerCount[e.layer] ?: 0) + 1
        if (doc.isAllowed(i)) allowed++
    }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 104.dp, start = 16.dp, end = 16.dp)
            .width(300.dp)
            .heightIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF20F1618))
            .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp)
    ) {
        Text(
            "诊断 · 原生",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Palette.text,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            DiagLine("实体总数", "${doc.entities.size}")
            DiagLine("当前布局允许", "$allowed / ${doc.entities.size}")
            DiagLine("块定义", "${doc.blocks.size}")
            DiagLine("图层数", "${doc.layers.size}")
            DiagLine("文字样式", "${doc.textStyles.size}")
            DiagLine("当前布局", activeLayout ?: "模型空间")

            diagStats?.let { s ->
                DiagSection("绘制侧 · 最近一帧")
                DiagLine("索引回调", "${s.indexEmitted}")
                DiagLine("布局滤除", "${s.layoutFiltered}")
                DiagLine("图层滤除", "${s.layerFiltered}")
                DiagLine("路径生成失败", "${s.pathNull}")
                DiagLine("实际画出", "${s.drew}")
                s.byType.forEach { (k, t) ->
                    DiagLine(k, "画出 ${t.drew} · 失败 ${t.pathNull}")
                }
            }

            DiagSection("按类型")
            typeCount.forEach { (k, v) -> DiagLine(k, "$v") }

            DiagSection("布局")
            doc.layouts.forEach { DiagLine(it.name, "${it.entityCount}") }

            DiagSection("图层")
            doc.layers.values.sortedByDescending { layerCount[it.name] ?: 0 }.forEach { layer ->
                val visible = if (layer.visible) "开" else "关"
                DiagLine(
                    layer.name,
                    "$visible · ACI ${layer.colorAci} · ${layerCount[layer.name] ?: 0}",
                    dim = !layer.visible
                )
            }

            if (warnings.isNotEmpty()) {
                DiagSection("告警")
                warnings.forEach { w ->
                    Text(
                        w,
                        fontSize = 10.sp,
                        color = Color(0xFFFFB74D),
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagSection(title: String) {
    Text(
        title,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = Palette.sub,
        modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 3.dp)
    )
}

@Composable
private fun DiagLine(label: String, value: String, dim: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 11.5.sp,
            color = if (dim) Color(0xFF5D6A72) else Palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(value, fontSize = 11.5.sp, color = Palette.sub)
    }
}

private fun sha256(file: File): String? = runCatching {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}.getOrNull()

/** 把技术性异常翻成人话：OOM 就是图太大，别把 ART 原文糊到用户脸上 */
private fun friendly(t: Throwable): String {
    if (t is OutOfMemoryError || t.cause is OutOfMemoryError) {
        return "这张图纸太大，内存不够解析。\n" +
            "可以先在设置里清一下缓存，或者在电脑上另存为 DXF、按图框拆成几份再打开。"
    }
    val msg = t.message ?: t.javaClass.simpleName
    return if (msg.contains("OutOfMemory", ignoreCase = true)) {
        "这张图纸太大，内存不够解析。\n建议在电脑上另存为 DXF 后重试。"
    } else {
        msg
    }
}

/**
 * v1.0.36：复杂 DWG 使用 mlightcad Web 内核，但画布外的所有交互仍是阅图 v34 原生外壳。
 * Web 自带 ribbon / 状态栏 / 布局条已在前端 CSS 中隐藏，这里只通过 window.Sheetpad 桥调用。
 */
@Composable
private fun WebDwgScreen(path: String, name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var bridgeReady by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("正在读取图纸…") }
    var error by remember { mutableStateOf<String?>(null) }
    var preparedFile by remember { mutableStateOf<File?>(null) }
    var panel by remember { mutableIntStateOf(0) }
    var measure by remember { mutableStateOf(false) }
    var measureMode by remember { mutableStateOf("distance") }
    var note by remember { mutableStateOf<String?>(null) }
    var layers by remember { mutableStateOf<List<CadLayer>>(emptyList()) }
    var layerCurrent by remember { mutableStateOf("") }
    var layouts by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeLayout by remember { mutableStateOf("") }
    val logs = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val webRef = remember { mutableStateOf<WebView?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val sourceFile = remember(path) { File(path) }

    fun appendLog(message: String) {
        val line = message.take(500)
        logs.add(line)
        if (logs.size > 24) logs.removeAt(0)
        Log.i("SheetpadWeb", line)
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        webCacheNotice = { message -> appendLog("$message") }
        onDispose { webCacheNotice = null }
    }

    fun evalString(script: String, onValue: (String?) -> Unit = {}) {
        val web = webRef.value ?: return
        web.evaluateJavascript(script) { raw -> onValue(decodeJsString(raw)) }
    }

    fun refreshLayers() {
        evalString("window.Sheetpad?.getLayers?.()") { jsonText ->
            val json = jsonText?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@evalString
            layerCurrent = json.optString("current").orEmpty()
            val array = json.optJSONArray("layers") ?: return@evalString
            val result = ArrayList<CadLayer>(array.length())
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                result += CadLayer(
                    name = row.optString("name"),
                    visible = row.optBoolean("visible", true)
                )
            }
            layers = result
        }
    }

    fun refreshLayouts() {
        evalString("window.Sheetpad?.getLayouts?.()") { jsonText ->
            val json = jsonText?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@evalString
            activeLayout = json.optString("current").orEmpty()
            val array = json.optJSONArray("layouts")
            val result = buildList {
                if (array != null) {
                    for (i in 0 until array.length()) {
                        array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                if (isEmpty() && activeLayout.isNotBlank()) add(activeLayout)
            }
            layouts = result
        }
    }

    LaunchedEffect(path) {
        status = "正在读取图纸…"
        val result = withContext(Dispatchers.IO) {
            runCatching { prepareWebDwgOpen(context, sourceFile) }
        }
        result.onSuccess { prepared ->
            preparedFile = prepared.file
            status = "正在启动 CAD 内核…"
            appendLog("dwg open file ready: ${prepared.file.length()} bytes")
        }.onFailure {
            error = "无法读取图纸文件：${it.message ?: "文件不存在或没有读取权限"}"
        }
    }

    // 初始空库也有 0 图层；多布局图纸可能只有图纸空间实体，因此同时参考活动空间、
    // 模型空间和绘图范围。文档激活事件会唤醒一次轮询，常规轮询作为兜底。
    fun pollUntilDocumentReady() {
        if (ready || error != null) return
        evalString("window.Sheetpad?.getOpenState?.()") { jsonText ->
            if (ready || error != null) return@evalString
            val json = jsonText?.let { runCatching { JSONObject(it) }.getOrNull() }
            val entityCount = json?.optInt("entities", 0) ?: 0
            val activeEntities = json?.optInt("activeEntities", entityCount) ?: entityCount
            val modelEntities = json?.optInt("modelEntities", entityCount) ?: entityCount
            val extentsReady = json?.optBoolean("extentsReady", false) ?: false
            val jsReady = json?.optBoolean("ready", false) ?: false
            val drawable = if (json?.has("drawable") == true) {
                json.optBoolean("drawable", false)
            } else {
                jsReady || activeEntities > 0 || modelEntities > 0 || extentsReady
            }
            if (drawable) {
                ready = true
                status = ""
                refreshLayers()
                refreshLayouts()
            } else {
                status = when (json?.optString("phase").orEmpty()) {
                    "building" -> "正在构建图形与文字，大图可能需要数十秒…"
                    "text" -> "正在补全文字与标注…"
                    "framing" -> "正在取景并渲染首帧…"
                    else -> "正在解析 DWG，大图可能需要数十秒…"
                }
                mainHandler.postDelayed({ pollUntilDocumentReady() }, 600)
            }
        }
    }

    LaunchedEffect(panel, ready) {
        if (!ready) return@LaunchedEffect
        when (panel) {
            1 -> refreshLayers()
            2 -> refreshLayouts()
        }
    }

    LaunchedEffect(note) {
        if (note != null) {
            delay(1800)
            note = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            webRef.value?.apply {
                stopLoading()
                destroy()
            }
            webRef.value = null
        }
    }

    CanvasShell(
        onBack = onBack,
        actions = emptyList(),
        progress = if (error == null && !ready) -1f else null,
        progressLabel = if (error == null && !ready) status else null
    ) {
        val dwg = preparedFile
        if (dwg != null && error == null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { webContext ->
                    createDwgCanvasWebView(
                        context = webContext,
                        file = dwg,
                        displayName = dwg.name,
                        cacheKey = "",
                        cacheWriterEnabled = false,
                        forceCompatDwg = false,
                        cacheStore = null,
                        onBridgeReady = {
                            bridgeReady = true
                            pollUntilDocumentReady()
                            mainHandler.postDelayed({
                                if (!ready) {
                                    ready = true
                                    status = ""
                                }
                            }, 30_000)
                        },
                        onDocumentActivated = { pollUntilDocumentReady() },
                        onLog = ::appendLog,
                        onError = { message ->
                            appendLog("error: $message")
                            error = message
                        },
                        onCreated = { web -> webRef.value = web },
                        onFirstFrame = { }
                    )
                }
            )
        } else if (error == null) {
            Veil(status)
        }

        error?.let {
            WebDwgErrorPane(
                message = it,
                diagnostics = logs.joinToString("\n"),
                onBack = onBack,
                onUseNative = {
                    ViewerPrefs.setDwgEngine(context, ViewerPrefs.ENGINE_NATIVE)
                    (context as? android.app.Activity)?.recreate()
                }
            )
        }

        if (bridgeReady && error == null) {
            CadTools(
                layerCount = layers.size,
                measure = measure,
                // Web 内核不暴露测量点数，未知状态不能伪装成 0。
                measureCount = null,
                measureMode = measureMode,
                onMeasureMode = { mode ->
                    measureMode = mode
                    measure = true
                    evalString("window.Sheetpad?.startMeasure?.(${JSONObject.quote(mode)})")
                },
                panel = panel,
                onLayer = { panel = if (panel == 1) 0 else 1 },
                onMeasure = {
                    val next = !measure
                    measure = next
                    evalString(
                        if (next) "window.Sheetpad?.startMeasure?.(${JSONObject.quote(measureMode)})"
                        else "window.Sheetpad?.clearMeasure?.()"
                    )
                },
                onLayout = { panel = if (panel == 2) 0 else 2 },
                onClearMeasure = {
                    measure = false
                    evalString("window.Sheetpad?.clearMeasure?.()")
                }
            )

            when (panel) {
                1 -> LayerPanel(
                    layers = layers,
                    current = layerCurrent,
                    onToggle = { layer, visible ->
                        layers = layers.map {
                            if (it.name == layer) it.copy(visible = visible) else it
                        }
                        evalString(
                            "window.Sheetpad?.setLayerVisible?.(${JSONObject.quote(layer)}, $visible)"
                        ) { ok -> if (ok != "true") refreshLayers() }
                    },
                    onPick = { layer ->
                        layerCurrent = layer
                        evalString(
                            "window.Sheetpad?.setCurrentLayer?.(${JSONObject.quote(layer)})"
                        )
                        note = "当前层：$layer"
                    }
                )

                2 -> {
                    // mlightcad 的模型布局内部名是 Model；面板仍沿用 v34 的“模型”文案。
                    val labels = layouts.associateWith { if (it == "Model") "模型" else it }
                    val rows = layouts.map { (labels[it] ?: it) to -1 }
                    val currentLabel = labels[activeLayout] ?: activeLayout
                    LayoutPanel(
                        rows = rows,
                        current = currentLabel,
                        showCounts = false,
                        onPick = { pickedLabel ->
                            val actual = labels.entries.firstOrNull { it.value == pickedLabel }?.key
                                ?: pickedLabel
                            activeLayout = actual
                            measure = false
                            evalString("window.Sheetpad?.clearMeasure?.()")
                            panel = 0
                            evalString(
                                "window.Sheetpad?.setLayout?.(${JSONObject.quote(actual)})"
                            )
                            note = "已切换布局：$pickedLabel"
                        }
                    )
                }
            }
        }

        note?.let { text ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 92.dp)
            ) {
                MessagePill(text)
            }
        }
    }
}

@Composable
private fun WebDwgErrorPane(
    message: String,
    diagnostics: String,
    onBack: () -> Unit,
    onUseNative: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Web 内核未能打开图纸", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        Spacer(Modifier.height(12.dp))
        Text(
            message,
            fontSize = 12.5.sp,
            color = Palette.sub,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        if (diagnostics.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                diagnostics,
                fontSize = 10.sp,
                color = Color(0x8A97A3),
                lineHeight = 15.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x660B1013))
                    .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x14FFFFFF)), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(androidx.compose.foundation.BorderStroke(1.dp, Color(0x29FFFFFF)), RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text("返回", fontSize = 13.sp, color = Color(0xFFC7D3D9))
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.accentSoft)
                    .border(androidx.compose.foundation.BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(12.dp))
                    .clickable(onClick = onUseNative)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text("切原生重开", fontSize = 13.sp, color = Palette.accentText)
            }
        }
    }
}

/** 缓存层给上层抛的可读提示（诊断面板能看见）。 */
private var webCacheNotice: ((String) -> Unit)? = null

private const val WEB_CONVERSION_SCHEMA = "mlight-dxf-v3"
private const val WEB_CONVERSION_PARSER_VERSION = "libredwg-web-0.8.9"
private const val WEB_CONVERSION_MAX_FILES = 20
private const val WEB_CONVERSION_MAX_BYTES = 1024L * 1024L * 1024L
/**
 * v1.1.6：DXF 缓存可用上限。
 *
 * 20MB 施工图 dxfOut() 出来是 114,705,476 字符（约 114MB），把这份 DXF 喂回页面会直接把渲染进程
 * 打崩（本地 headless 复现：Target page, context or browser has been closed），真机表现就是
 * 「第二次打开不显示图纸」。超过这个上限的转换结果一律不写、不读，退回直接解析 DWG。
 */
private const val WEB_CONVERSION_USABLE_DXF_BYTES = 24L * 1024L * 1024L
private const val WEB_DXF_FILE_NAME = "converted.dxf"
private const val WEB_META_FILE_NAME = "meta.json"
private const val FRAME_FILE_NAME = "first-frame.jpg"
/** 首帧快照上下留空：顶栏返回/齿轮、底部三工具浮层在截图里会重影，按 chrome 高度裁掉。 */
private const val SNAPSHOT_INSET_TOP_DP = 96f
private const val SNAPSHOT_INSET_BOTTOM_DP = 120f
private const val WEB_TEMP_DWG_DIR_NAME = "web-dwg"
private const val ACEX_DIR_NAME = "web-acex"
private const val ACEX_VIEWER_FILE = "viewer.html"
private const val ACEX_MANIFEST_FILE = "drawing.acex.json"
/**
 * 包结构/内核算子变化时改这个值，旧包自动失效，回到 DWG 链路重新生成。
 * v1.2.0：v1.1.5 旧包曾致真机空白，提升到 2。
 * v1.2.11：v1.2.01～v1.2.09 累积了字体、布局视口、取景与块渲染修复，但旧 acex-view-2
 * 极速包仍会按文件指纹命中并复用早期固化画面（表现为墙线/设备缺失的稀疏图），提升到 3
 * 强制旧包失效，回到完整 Web 链路重新解析并在后台重建极速包。
 */
private const val ACEX_PACKAGE_SCHEMA = "acex-view-3"

/** v1.2.06：ACEX 只读控制器硬编码缩放速度，响应文本层统一替换为与完整 Web 一致的 0.7。 */
private const val ACEX_ZOOM_FROM = "zoomSpeed=5"
/** 注入脚本里的默认缩放缓速占位，响应时替换为用户设置值（v1.2.07）。 */
private const val ACEX_INJECT_ZOOM_FROM = "var ZOOM_SPEED=0.7;"

private fun acexZoomLiteral(speed: Float): String {
    val v = speed.coerceIn(ViewerPrefs.CAD_ZOOM_MIN, ViewerPrefs.CAD_ZOOM_MAX)
    return if (v % 1f == 0f) v.toInt().toString() else v.toString()
}

private fun patchAcexZoom(text: String, speed: Float): String {
    val to = "zoomSpeed=" + acexZoomLiteral(speed)
    return if (text.contains(ACEX_ZOOM_FROM)) text.replace(ACEX_ZOOM_FROM, to) else text
}
/** 只对小于该体积的外链 JS 做整读替换（viewer-runtime 约 1.7MB），更大的脚本走文件流。 */
private const val ACEX_RUNTIME_PATCH_MAX_BYTES = 6L * 1024 * 1024

/**
 * ACEX 只读运行时没有我们的 Sheetpad 桥。原生只关心"能不能看了"，
 * 这里补一个最小壳：状态立刻返回 drawable，导出类调用直接拒绝。
 */
private val ACEX_BRIDGE_STUB = """
(function () {
  if (window.Sheetpad && window.Sheetpad.__acexStub) return;
  window.Sheetpad = {
    __acexStub: true,
    isReady: function () { return true; },
    getOpenState: function () {
      return JSON.stringify({
        ready: true, drawable: true, entities: 1, activeEntities: 1, modelEntities: 1,
        space: '', spaceKind: '', extentsReady: true, activated: true, fileHanded: true,
        processing: false, converting: false, phase: 'ready', elapsedMs: 0,
        renderScale: 1, gestureFps: 0, frameMs: 0, frameMax: 0, acexState: 'cached'
      });
    },
    exportAcexPackage: function () { return JSON.stringify({ ok: true, reason: 'cached' }); },
    exportDxfCache: function () { return JSON.stringify({ ok: false, reason: 'acex-cache' }); },
    getLayers: function () { return JSON.stringify({ current: '', layers: [] }); }
  };
})();
""".trimIndent()

private data class PreparedWebFile(
    val file: File,
    val displayName: String,
    val key: String,
    val canWriteDxf: Boolean,
    // 物化通道：sourceKey 用于 DXF 产物/源指纹，acexKey 是独立闪电缓存命名空间；
    // 普通通道二者都等于 key。
    val sourceKey: String = key,
    val acexKey: String = key
)

/**
 * 与已验证 demo 对齐：WebView 不直接读外部路径，而是先把文件放到应用缓存，
 * 再由 /dwg/current 字节流返回。key 使用路径/大小/修改时间和转换格式版本，
 * 避免为了哈希再通读一遍大图；解析器或缓存结构变化时提升 schema。
 */
private val LIBRARY_SHA_NAME = Regex("[0-9a-fA-F]{64}")

/**
 * 应用库内文件名本身就是内容 SHA：重新复制/更新 mtime 不应导致缓存键漂移。
 * 外部扫描文件仍使用路径、大小和修改时间组成指纹。
 */
private fun sourceFingerprint(source: File): Triple<String, Long, String?> {
    val librarySha = source.nameWithoutExtension
        .takeIf { LIBRARY_SHA_NAME.matches(it) }
        ?.lowercase()
    return if (librarySha != null) {
        Triple("library|$librarySha|${source.length()}", -1L, librarySha)
    } else {
        Triple(
            "external|${source.absolutePath}|${source.length()}|${source.lastModified()}",
            source.lastModified(),
            null
        )
    }
}

private fun webSourceKey(source: File): String {
    val (identity, _, librarySha) = sourceFingerprint(source)
    // 应用库直接用内容 SHA 做目录名，删除文件时无需反查缓存键。
    if (librarySha != null) return librarySha
    val fingerprint = "$WEB_CONVERSION_SCHEMA|$WEB_CONVERSION_PARSER_VERSION|$identity"
    return MessageDigest.getInstance("SHA-1")
        .digest(fingerprint.toByteArray())
        .joinToString("") { "%02x".format(it) }
}

private fun webCacheRoot(context: Context): File =
    File(context.filesDir, "web-dxf").apply { mkdirs() }

private fun webCacheDir(context: Context, key: String): File =
    File(webCacheRoot(context), key)

private fun findConvertedDxf(context: Context, source: File, key: String): File? {
    val dir = webCacheDir(context, key)
    val metaFile = File(dir, WEB_META_FILE_NAME)
    val dxfFile = File(dir, WEB_DXF_FILE_NAME)
    if (!metaFile.isFile || !dxfFile.isFile || dxfFile.length() < 64L) return null
    if (dxfFile.length() > WEB_CONVERSION_USABLE_DXF_BYTES) {
        val megabytes = dxfFile.length() / (1024 * 1024)
        webCacheNotice?.invoke(
            "web 缓存 DXF 过大（${megabytes}MB > ${WEB_CONVERSION_USABLE_DXF_BYTES / (1024 * 1024)}MB），已丢弃并改走 DWG 解析"
        )
        runCatching { dir.deleteRecursively() }
        Log.w("SheetpadCache", "drop oversized dxf: ${dxfFile.length()} bytes")
        return null
    }
    val metadata = runCatching { JSONObject(metaFile.readText()) }.getOrNull() ?: return null
    val (_, expectedMtime, expectedSha) = sourceFingerprint(source)
    val mtimeValid = expectedMtime < 0L || metadata.optLong("sourceMtime") == expectedMtime
    val shaValid = expectedSha == null || metadata.optString("sourceSha") == expectedSha
    val valid = metadata.optString("schema") == WEB_CONVERSION_SCHEMA &&
        metadata.optString("parserVersion") == WEB_CONVERSION_PARSER_VERSION &&
        metadata.optLong("sourceSize") == source.length() &&
        mtimeValid &&
        shaValid &&
        metadata.optLong("dxfBytes") == dxfFile.length()
    return if (valid) dxfFile else null
}

/**
 * v1.2.06：原生查看页返回旁缓存图标的磁盘探测，位掩码与
 * [WebDwgShellActivity.KIND_ACEX]/KIND_WEB/KIND_NATIVE 一致。
 * ACEX/Web 仅存在于 DWG 链路；原生 model.bin 只在库内 64 位 SHA 文件名下可直接对应。
 */
private fun probeDwgCacheKinds(context: Context, source: File): Int {
    var mask = 0
    runCatching {
        val key = webSourceKey(source)
        if (findConvertedDxf(context, source, key) != null) {
            mask = mask or WebDwgShellActivity.KIND_WEB
        }
        // 大图物化通道的闪电包在独立派生键下，两个命名空间任一命中都算有极速缓存。
        if (WebAcexStore.has(context, key) ||
            WebAcexStore.has(context, tableAcexKey(key))
        ) {
            mask = mask or WebDwgShellActivity.KIND_ACEX
        }
    }
    val sha = source.nameWithoutExtension
        .takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
    if (sha != null &&
        runCatching { DerivedCache(context).has(sha) }.getOrDefault(false)
    ) {
        mask = mask or WebDwgShellActivity.KIND_NATIVE
    }
    return mask
}

private fun copySourceToWebCache(context: Context, source: File, key: String): File {
    val dir = File(context.cacheDir, WEB_TEMP_DWG_DIR_NAME).apply { mkdirs() }
    val target = File(dir, "$key.dwg")
    if (target.isFile && target.length() == source.length()) return target

    val tmp = File(dir, "$key.part")
    source.inputStream().use { input ->
        tmp.outputStream().use { output -> input.copyTo(output, 1 shl 16) }
    }
    if (!tmp.renameTo(target)) {
        tmp.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output, 1 shl 16) }
        }
        tmp.delete()
    }
    return target
}

// v3：引线补实体线型比例 48/标高 38、PLINEGEN 连续线型；产物/ACEX 键与旧版隔离。
private const val WEB_TABLE_DXF_SCHEMA = "table-materialize-v3"
private const val WEB_TABLE_DXF_LEADER_VERSION = "leader-ltscale-v2"

/**
 * v1.2.32：闪电快照取景对齐完整 Web——打包时复用当前相机（initialView=current + viewState），
 * 不再用多视口 Paper 图上退化的重算包围盒。隔代 ACEX 命名空间，强制重建旧的偏小快照。
 */
private const val WEB_TABLE_ACEX_VIEW_VERSION = "acex-fitbox-v3"
private const val WEB_TABLE_DXF_SCHEMA_V1 = "table-materialize-v1"
private const val WEB_TABLE_DXF_SCHEMA_V2 = "table-materialize-v2"

private fun webTableDxfDir(context: Context): File =
    File(context.filesDir, "web-table-dxf").apply { mkdirs() }

/**
 * 物化通道的独立 ACEX 命名空间：必须是 64 位 hex 以满足 ACEX 键校验。
 * 与普通 DWG/wasm 通道的原 SHA 键隔离，避免旧的缺表格/引线闪电包被命中或覆盖。
 */
internal fun tableAcexKey(sourceKey: String): String {
    val identity = "$WEB_TABLE_DXF_SCHEMA|$WEB_TABLE_DXF_LEADER_VERSION|" +
        "$WEB_TABLE_ACEX_VIEW_VERSION|$sourceKey"
    return MessageDigest.getInstance("SHA-256")
        .digest(identity.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

private fun deletePatchedTableDxf(context: Context, key: String) {
    val dir = webTableDxfDir(context)
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA.dxf").delete()
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA.done").delete()
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA_V1.dxf").delete()
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA_V1.done").delete()
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA_V2.dxf").delete()
    File(dir, "$key.$WEB_TABLE_DXF_SCHEMA_V2.done").delete()
    File(dir, "$key.raw.dxf.part").delete()
}

/**
 * v1.2.27 B 方案：native 0.15 转 DXF -> 流式跳过 310 二进制并把 ACAD_TABLE
 * 物化为普通 INSERT，产出网页可直接按 DXF 打开的修补文件。任何失败都返回 null，
 * 由上层回退普通 DWG 链路，不阻断看图。
 */
private fun materializedTableDxf(context: Context, source: File, key: String): File? {
    val dir = webTableDxfDir(context)
    // 新版本生成前清掉同图旧版大产物（实测单份 200MB+），避免新旧产物与 raw 同时占满空间。
    runCatching {
        listOf(WEB_TABLE_DXF_SCHEMA_V1, WEB_TABLE_DXF_SCHEMA_V2).forEach { old ->
            File(dir, "$key.$old.dxf").delete()
            File(dir, "$key.$old.done").delete()
        }
    }
    val out = File(dir, "$key.$WEB_TABLE_DXF_SCHEMA.dxf")
    val done = File(dir, "$key.$WEB_TABLE_DXF_SCHEMA.done")
    if (done.isFile && out.isFile && out.length() > 64L) return out

    // raw 与修补产物短暂共存（实测大图 raw≈241MB、产物同量级），外加源 DWG；预留充足空间。
    if (dir.usableSpace < 700L * 1024 * 1024) {
        Log.w("SheetpadTable", "skip materialize: low disk ${dir.usableSpace}")
        return null
    }

    val raw = File(dir, "$key.raw.dxf.part")
    return try {
        val bridge = com.hongqi.cadtouch.io.DwgBridge
        var code = bridge.dwgToDxf(source.absolutePath, raw.absolutePath)
        if ((!raw.exists() || raw.length() == 0L)) {
            System.gc()
            System.runFinalization()
            Thread.sleep(300)
            code = bridge.dwgToDxf(source.absolutePath, raw.absolutePath)
        }
        if (!raw.exists() || raw.length() == 0L) {
            Log.w("SheetpadTable", "dwgToDxf empty, code=$code")
            raw.delete()
            return null
        }
        val stats = DxfTableMaterializer.materialize(raw, out)
        raw.delete()
        if (!out.isFile || out.length() < 64L || stats.inserts <= 0) {
            // 没有补出任何 INSERT（字段结构不符）时不启用该产物，避免无意义大文件。
            Log.w("SheetpadTable", "materialize unusable: $stats")
            out.delete()
            done.delete()
            return null
        }
        done.writeText(
            JSONObject().apply {
                put("schema", WEB_TABLE_DXF_SCHEMA)
                put("sourceSize", source.length())
                put("sourceMtime", source.lastModified())
                put("tables", stats.tables)
                put("inserts", stats.inserts)
                put("outputBytes", stats.outputBytes)
            }.toString()
        )
        Log.i("SheetpadTable", "patched dxf ready: $stats")
        out
    } catch (t: Throwable) {
        Log.w("SheetpadTable", "materialize failed: ${t.message}")
        runCatching { raw.delete() }
        runCatching { out.delete() }
        runCatching { done.delete() }
        null
    }
}

private fun prepareWebDwgOpen(
    context: Context,
    source: File,
    ignoreConvertedDxf: Boolean = false,
    materializeTables: Boolean = false
): PreparedWebFile {
    if (!source.isFile || source.length() <= 0L) {
        throw java.io.FileNotFoundException(source.absolutePath)
    }
    val key = webSourceKey(source)

    if (materializeTables) {
        val patched = materializedTableDxf(context, source, key)
        if (patched != null) {
            val baseName = source.nameWithoutExtension.ifBlank { "drawing" }
            // 以 .dxf 结尾：前端据此跳过 wasm DWG 转换，直接走 DXF 解析。
            // ACEX 使用独立派生键，首次生成后二次直接走闪电缓存。
            return PreparedWebFile(
                file = patched,
                displayName = "$baseName.compat.dxf",
                key = key,
                canWriteDxf = false,
                sourceKey = key,
                acexKey = tableAcexKey(key)
            )
        }
    }

    // v1.2.26：大图自动兼容时忽略此前由网页 JS 模型 dxfOut 落盘的缓存——
    // 那份模型可能同样把 ACAD_TABLE 写成空壳；本次强制用原始 DWG 走 C 层 dwg_write_dxf。
    val converted = if (ignoreConvertedDxf) {
        Log.i("SheetpadCache", "ignore converted dxf cache for compat reparse: $key")
        null
    } else {
        findConvertedDxf(context, source, key)
    }
    return if (converted != null) {
        val baseName = source.nameWithoutExtension.ifBlank { "drawing" }
        PreparedWebFile(converted, "$baseName.cached.dxf", key, false)
    } else {
        val copied = copySourceToWebCache(context, source, key)
        PreparedWebFile(copied, source.name, key, true)
    }
}

/**
 * 接收 JS 分块导出的 DXF。WebView Binder 单次传字符串有大小限制，
 * 因此前端按 128K 字符切片，这里按序号顺序写入临时文件并在完成后原子改名。
 */
internal class WebDxfCacheStore(
    context: Context,
    private val source: File,
    private val onEvent: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val root = webCacheRoot(appContext)
    private val lock = Any()
    private var activeKey: String? = null
    private var output: FileOutputStream? = null
    private var tempFile: File? = null
    private var nextIndex = 0
    private var charCount = 0L
    private var writtenBytes = 0L
    private var activeDir: File? = null

    fun begin(key: String, expectedChars: Long) = synchronized(lock) {
        require(KEY_REGEX.matches(key)) { "invalid cache key" }
        closeLocked(deleteTemp = true)
        val dir = File(root, key).apply { mkdirs() }
        activeDir = dir
        val usable = dir.usableSpace
        val estimatedBytes = if (expectedChars > 0L) expectedChars * 3L else 0L
        if (expectedChars > 0L &&
            expectedChars * 3L > WEB_CONVERSION_USABLE_DXF_BYTES * 2L
        ) {
            throw IllegalStateException("转换结果过大，跳过 DXF 缓存")
        }
        if (usable < 300L * 1024L * 1024L ||
            (estimatedBytes > 0L && estimatedBytes + 100L * 1024L * 1024L > usable)
        ) {
            throw IllegalStateException("存储空间不足，未写入转换缓存")
        }
        val tmp = File(dir, "converted.dxf.part")
        activeKey = key
        tempFile = tmp
        output = FileOutputStream(tmp)
        nextIndex = 0
        charCount = 0L
        writtenBytes = 0L
    }

    fun append(key: String, index: Int, chunk: String) = synchronized(lock) {
        // 超上限被丢弃后，剩余分块直接静默丢弃，不向上抛错刷日志。
        val stream = output ?: return@synchronized
        if (key != activeKey || index != nextIndex) {
            throw IllegalStateException("cache chunk sequence mismatch: $index != $nextIndex")
        }
        val bytes = chunk.toByteArray(Charsets.UTF_8)
        stream.write(bytes)
        nextIndex++
        writtenBytes += bytes.size.toLong()
        charCount += chunk.length.toLong()
        if (writtenBytes > WEB_CONVERSION_USABLE_DXF_BYTES) {
            closeLocked(deleteTemp = true)
            onEvent("dxf cache dropped: 超过 ${WEB_CONVERSION_USABLE_DXF_BYTES / (1024 * 1024)}MB 上限")
        }
    }

    fun finish(key: String, entities: Int, layouts: Int, reportedChars: Long): Boolean = synchronized(lock) {
        val stream = output ?: return@synchronized false
        val tmp = tempFile ?: return@synchronized false
        try {
            stream.flush()
            stream.fd.sync()
            stream.close()
            output = null

            val dir = tmp.parentFile ?: activeDir ?: return@synchronized false
            val target = File(dir, WEB_DXF_FILE_NAME)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.inputStream().use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output, 1 shl 16) }
                }
                tmp.delete()
            }

            val sourceSha = sourceFingerprint(source).third
            val metadata = JSONObject().apply {
                put("schema", WEB_CONVERSION_SCHEMA)
                put("parserVersion", WEB_CONVERSION_PARSER_VERSION)
                put("sourceName", source.name)
                put("sourceSha", sourceSha)
                put("sourceSize", source.length())
                put("sourceMtime", source.lastModified())
                put("dxfBytes", target.length())
                put("reportedChars", reportedChars)
                put("charCount", charCount)
                put("entities", entities)
                put("layouts", layouts)
                put("createdAt", System.currentTimeMillis())
            }
            File(dir, WEB_META_FILE_NAME).writeText(metadata.toString(), Charsets.UTF_8)
            cleanupLruLocked(key)
            onEvent("dxf cache saved: ${target.length()} bytes, entities=$entities, layouts=$layouts")
            activeKey = null
            tempFile = null
            true
        } catch (error: Exception) {
            closeLocked(deleteTemp = true)
            onEvent("dxf cache finalize failed: ${error.message}")
            false
        }
    }

    fun abort(key: String, reason: String?) = synchronized(lock) {
        if (key == activeKey) {
            closeLocked(deleteTemp = true)
            onEvent("dxf cache aborted: ${reason?.take(160) ?: "unknown"}")
        }
    }

    fun close() = synchronized(lock) {
        closeLocked(deleteTemp = true)
    }

    private fun closeLocked(deleteTemp: Boolean) {
        runCatching { output?.flush() }
        runCatching { output?.close() }
        output = null
        if (deleteTemp) tempFile?.delete()
        tempFile = null
        activeDir = null
        activeKey = null
        nextIndex = 0
        charCount = 0L
    }

    private fun cleanupLruLocked(currentKey: String) {
        val cacheDirs = root.listFiles { file -> file.isDirectory }
            ?.mapNotNull { dir ->
                val dxf = File(dir, WEB_DXF_FILE_NAME)
                if (dxf.isFile) Triple(dir, dxf, dxf.lastModified()) else null
            }
            ?.sortedByDescending { it.third }
            ?: return
        var usedBytes = 0L
        cacheDirs.forEachIndexed { index, (dir, dxf, _) ->
            val withinCount = index < WEB_CONVERSION_MAX_FILES
            val withinSize = usedBytes + dxf.length() <= WEB_CONVERSION_MAX_BYTES
            if (dir.name == currentKey || (withinCount && withinSize)) {
                usedBytes += dxf.length()
            } else {
                dir.deleteRecursively()
            }
        }
    }

    data class Stats(val bytes: Long, val count: Int)

    companion object {
        private val KEY_REGEX = Regex("[0-9a-f]{40}(?:[0-9a-f]{24})?")

        fun stats(context: Context): Stats {
            val root = webCacheRoot(context)
            var bytes = 0L
            var count = 0
            root.listFiles { file -> file.isDirectory }?.forEach { dir ->
                var hasDxf = false
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    bytes += file.length()
                    if (file.name == WEB_DXF_FILE_NAME) hasDxf = true
                }
                if (hasDxf) count++
            }
            return Stats(bytes, count)
        }

        fun clearAll(context: Context) {
            runCatching {
                webCacheRoot(context).listFiles()?.forEach { it.deleteRecursively() }
            }
        }

        fun deleteKey(context: Context, key: String) {
            if (!KEY_REGEX.matches(key)) return
            runCatching { webCacheDir(context, key).deleteRecursively() }
        }

        /**
         * v1.1.0 首帧快照：和 converted.dxf 放在同一个缓存目录，
         * 直接复用 LRU、清理缓存页与删除源文件的连带清理。
         */
        fun readFrame(context: Context, key: String): ByteArray? {
            if (!KEY_REGEX.matches(key)) return null
            val file = File(webCacheDir(context, key), FRAME_FILE_NAME)
            if (!file.isFile || file.length() <= 0L) return null
            return runCatching { file.readBytes() }.getOrNull()
        }

        fun writeFrame(context: Context, key: String, bytes: ByteArray): Boolean {
            if (!KEY_REGEX.matches(key) || bytes.isEmpty()) return false
            return runCatching {
                val dir = webCacheDir(context, key).apply { mkdirs() }
                val temp = File(dir, "$FRAME_FILE_NAME.part")
                temp.writeBytes(bytes)
                val target = File(dir, FRAME_FILE_NAME)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    target.writeBytes(bytes)
                    temp.delete()
                }
                true
            }.getOrDefault(false)
        }

        fun tempSourceBytes(context: Context): Long {
            val dir = File(context.cacheDir, WEB_TEMP_DWG_DIR_NAME)
            if (!dir.isDirectory) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }

        fun clearTempSources(context: Context) {
            runCatching {
                File(context.cacheDir, WEB_TEMP_DWG_DIR_NAME).listFiles()
                    ?.forEach { it.deleteRecursively() }
            }
        }

        /**
         * 删除首页文件时按内容 SHA 清理 Web 缓存。
         * v3 使用 web-dxf/<sha>/；旧版扁平 cad-converted 元数据里记录了 sourceSha，也一并清理。
         */
        fun deleteForSourceShas(context: Context, shas: Collection<String>) {
            val targets = shas.map { it.lowercase() }.toSet()
            if (targets.isEmpty()) return

            targets.forEach { sha ->
                runCatching { File(context.filesDir, "web-dxf/$sha").deleteRecursively() }
            }

            val legacy = File(context.filesDir, "cad-converted")
            legacy.listFiles { file -> file.isFile && file.name.endsWith(".json") }
                ?.forEach { metaFile ->
                    val sha = runCatching {
                        JSONObject(metaFile.readText()).optString("sourceSha").lowercase()
                    }.getOrNull()
                    if (sha in targets) {
                        val base = metaFile.nameWithoutExtension
                        runCatching {
                            metaFile.delete()
                            File(legacy, "$base.dxf").delete()
                            File(legacy, "$base.dxf.part").delete()
                        }
                    }
                }
        }
    }
}

private fun decodeJsString(raw: String?): String? {
    if (raw == null || raw == "null") return null
    return runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull() ?: raw
}

@SuppressLint("SetJavaScriptEnabled")
/**
 * v1.1.3：把前端导出的 ACEX 显示包（manifest + gzip 几何分块 + 只读 viewer.html）
 * 落到 filesDir/web-acex/<key>/。先写 <key>.part，整套写完再改名，
 * 中途失败不会留下"看着有包、其实不全"的缓存。
 *
 * 字节走 Latin-1 直通（charCode 0–255），Kotlin 侧用 ISO-8859-1 还原，
 * 比 base64 少三分之一体积，也没有分块 padding 拼接问题。
 */
internal class WebAcexWriter(context: Context, key: String) {
    private val appContext = context.applicationContext
    private val keySafe = key
    private val root = File(appContext.filesDir, ACEX_DIR_NAME)
    private val lock = Any()
    private var partDir: File? = null
    private var currentPath: String? = null
    private var currentStream: FileOutputStream? = null
    private var bytesWritten = 0L
    private var fileCount = 0
    // v1.2.35：finish 被拒时把可定位原因（缺入口文件/路径被过滤/IO）留给桥层写日志。
    @Volatile
    var lastError: String? = null
        private set
    private var rejectedFiles = 0
    private var firstRejectedPath: String? = null

    fun begin(expectedFiles: Int) = synchronized(lock) {
        require(ACEX_KEY_REGEX.matches(keySafe)) { "invalid acex key" }
        root.mkdirs()
        val part = File(root, "$keySafe.part")
        part.deleteRecursively()
        if (!part.mkdirs()) throw IllegalStateException("无法创建 ACEX 缓存目录")
        val usable = part.usableSpace
        if (usable < 200L * 1024L * 1024L) {
            part.deleteRecursively()
            throw IllegalStateException("存储空间不足，未写入 ACEX 缓存")
        }
        partDir = part
        bytesWritten = 0L
        fileCount = 0
        rejectedFiles = 0
        firstRejectedPath = null
        lastError = null
    }

    fun fileBegin(relativePath: String?, byteLength: Long) = synchronized(lock) {
        val part = partDir ?: return@synchronized
        val safe = sanitize(relativePath)
        if (safe == null) {
            rejectedFiles++
            if (firstRejectedPath == null) {
                firstRejectedPath = relativePath?.take(120) ?: "<null>"
            }
            return@synchronized
        }
        val target = File(part, safe)
        target.parentFile?.mkdirs()
        currentStream?.close()
        currentStream = FileOutputStream(target)
        currentPath = safe
        if (byteLength > 0) bytesWritten += byteLength
    }

    fun fileChunk(relativePath: String?, chunk: String) = synchronized(lock) {
        val stream = currentStream ?: return@synchronized
        if (sanitize(relativePath) != currentPath) return@synchronized
        stream.write(chunk.toByteArray(Charsets.ISO_8859_1))
    }

    fun fileEnd(relativePath: String?) = synchronized(lock) {
        if (sanitize(relativePath) != currentPath) return@synchronized
        currentStream?.flush()
        currentStream?.close()
        currentStream = null
        currentPath = null
        fileCount++
    }

    fun finish(key: String?, files: Int): Boolean = synchronized(lock) {
        currentStream?.runCatching { flush() }
        currentStream?.runCatching { close() }
        currentStream = null
        currentPath = null
        val part = partDir
        var reason: String? = when {
            key != keySafe -> "key-mismatch(expected=$keySafe, got=$key)"
            part == null -> "part-dir-null"
            else -> null
        }
        if (reason == null && part != null) {
            val html = File(part, ACEX_VIEWER_FILE)
            val manifest = File(part, ACEX_MANIFEST_FILE)
            if (!html.isFile || html.length() <= 0L || !manifest.isFile) {
                reason = "missing-output " +
                    "html(exists=${html.exists()},bytes=${html.length()}) " +
                    "manifest(exists=${manifest.exists()},bytes=${manifest.length()}) " +
                    "files=$fileCount reported=$files bytes=$bytesWritten " +
                    "rejected=$rejectedFiles firstRejected=$firstRejectedPath"
            }
        }
        if (reason != null) {
            lastError = reason
            runCatching { part?.deleteRecursively() }
            partDir = null
            return@synchronized false
        }
        check(part != null)
        WebAcexStore.trimToBudget(appContext, 1_400L * 1024L * 1024L)
        runCatching {
            val meta = JSONObject().apply {
                put("format", "acex-package")
                put("schema", ACEX_PACKAGE_SCHEMA)
                put("files", if (files > 0) files else fileCount)
                put("bytes", bytesWritten)
                put("createdAt", System.currentTimeMillis())
            }
            File(part, "sheetpad-acex.json").writeText(meta.toString(), Charsets.UTF_8)
        }
        val target = File(root, keySafe)
        val moved = runCatching {
            target.deleteRecursively()
            if (part.renameTo(target)) {
                true
            } else {
                part.copyRecursively(target, overwrite = true)
                part.deleteRecursively()
                true
            }
        }.getOrElse { e ->
            lastError = "move-failed: ${e.javaClass.simpleName}: ${e.message}"
            runCatching { part.deleteRecursively() }
            partDir = null
            return@synchronized false
        }
        partDir = null
        lastError = null
        moved
    }

    fun abort(reason: String?) = synchronized(lock) {
        currentStream?.runCatching { close() }
        currentStream = null
        currentPath = null
        partDir?.deleteRecursively()
        partDir = null
    }

    private fun sanitize(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val cleaned = path.replace('\\', '/').trimStart('/')
        if (cleaned.isEmpty() || cleaned.contains("..")) return null
        if (!ACEX_PATH_REGEX.matches(cleaned)) return null
        return cleaned
    }
}

private val ACEX_PATH_REGEX = Regex("^[A-Za-z0-9_./-]+$")
private val ACEX_KEY_REGEX = Regex("[0-9a-f]{40}(?:[0-9a-f]{24})?")

internal object WebAcexStore {
    fun dir(context: Context, key: String): File = File(File(context.filesDir, ACEX_DIR_NAME), key)

    fun has(context: Context, key: String): Boolean {
        if (!ACEX_KEY_REGEX.matches(key)) return false
        val dir = dir(context, key)
        val html = File(dir, ACEX_VIEWER_FILE)
        val manifest = File(dir, ACEX_MANIFEST_FILE)
        if (!(html.isFile && html.length() > 0L && manifest.isFile && manifest.length() > 0L)) return false
        val schema = runCatching {
            JSONObject(File(dir, "sheetpad-acex.json").readText()).optString("schema")
        }.getOrDefault("")
        return schema == ACEX_PACKAGE_SCHEMA
    }

    /** 库内 SHA/外部键：原键包或物化通道派生键任一命中，都算有极速缓存（首页角标用）。 */
    fun hasAcexForSource(context: Context, sourceKey: String): Boolean =
        has(context, sourceKey) || has(context, tableAcexKey(sourceKey))

    /** 包很占地方（大图十几 MB 起），超出预算按最近使用时间从旧到新删。 */
    fun trimToBudget(context: Context, maxBytes: Long = 1_500L * 1024L * 1024L) {
        val root = File(context.filesDir, ACEX_DIR_NAME)
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return
        var total = dirs.sumOf { folderSize(it) }
        if (total <= maxBytes) return
        dirs.sortedBy { it.lastModified() }.forEach { dir ->
            if (total <= maxBytes) return@forEach
            val size = folderSize(dir)
            dir.deleteRecursively()
            total -= size
        }
    }

    private fun folderSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun delete(context: Context, key: String) {
        dir(context, key).deleteRecursively()
    }

    data class Stats(val bytes: Long, val packages: Int)

    /** 占用统计：统计 web-acex 根下全部文件（含未完成/待清理临时块），与清理口径一致。 */
    fun stats(context: Context): Stats {
        val root = File(context.filesDir, ACEX_DIR_NAME)
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return Stats(0L, 0)
        var bytes = 0L
        dirs.forEach { bytes += folderSize(it) }
        // 根目录散文件（分块临时文件等）也计入。
        root.listFiles()?.filter { it.isFile }?.forEach { bytes += it.length() }
        return Stats(bytes, dirs.size)
    }

    fun clearAll(context: Context) {
        val root = File(context.filesDir, ACEX_DIR_NAME)
        root.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }

    /** 删除首页文件时按内容 SHA 连带清理极速包（库缓存键即 SHA；兼容带后缀的键）。 */
    fun deleteForSourceShas(context: Context, shas: Collection<String>) {
        val targets = shas.map { it.lowercase() }.toSet()
        if (targets.isEmpty()) return
        val root = File(context.filesDir, ACEX_DIR_NAME)
        root.listFiles()?.filter { it.isDirectory }?.forEach { folder ->
            val name = folder.name.lowercase()
            val match = name in targets || targets.any { sha ->
                name.startsWith("$sha-") || name.startsWith("${sha}_") || name.startsWith("$sha|")
            }
            if (match) runCatching { folder.deleteRecursively() }
        }
        // 物化通道的派生 ACEX 键不含原 SHA 前缀，按确定性别名一并清理。
        targets.forEach { sha ->
            runCatching { delete(context, tableAcexKey(sha)) }
        }
    }

    /** 首页角标：在给定 SHA 中找出已有合法极速包的集合。 */
    fun cachedShas(context: Context, shas: Collection<String>): Set<String> {
        if (shas.isEmpty()) return emptySet()
        return shas.filter { sha -> runCatching { hasAcexForSource(context, sha) }.getOrDefault(false) }.toSet()
    }
}

/**
 * v1.2.01：ACEX 自动导出失败退避。
 *
 * 20MB 级图纸在低内存机型上可能在 snapshot/pack/分块写盘阶段反复失败或令渲染进程
 * 崩溃；若每次打开都在空闲后重试，会反复抢占资源。同一缓存键连续失败达到阈值后，
 * 在冷却期内不再自动调度导出；成功落盘立即清除计数。不影响已生成包的命中，也不影响
 * 坏包查看时的删包回退。用户持续操作导致的“繁忙跳过”由前端区分，不计入失败。
 */
internal object WebAcexExportPolicy {
    private const val PREFS_NAME = "sheetpad-acex-export-policy"
    private const val FAIL_LIMIT = 2
    private const val BACKOFF_MS = 24L * 60L * 60L * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun shouldAutoExport(context: Context, key: String): Boolean {
        if (key.isBlank()) return false
        val until = prefs(context).getLong(untilKey(key), 0L)
        // 冷却期内不自动导出；冷却过后放行一次重试（失败会重新计数并进入下一轮冷却）。
        return until <= System.currentTimeMillis()
    }

    fun backoffRemainingMs(context: Context, key: String): Long {
        if (key.isBlank()) return 0L
        return (prefs(context).getLong(untilKey(key), 0L) - System.currentTimeMillis())
            .coerceAtLeast(0L)
    }

    fun recordSuccess(context: Context, key: String) {
        if (key.isBlank()) return
        prefs(context).edit()
            .remove(failsKey(key))
            .remove(untilKey(key))
            .apply()
    }

    fun recordFailure(context: Context, key: String) {
        if (key.isBlank()) return
        val p = prefs(context)
        val fails = p.getInt(failsKey(key), 0) + 1
        val until = if (fails >= FAIL_LIMIT) {
            System.currentTimeMillis() + BACKOFF_MS
        } else {
            0L
        }
        p.edit()
            .putInt(failsKey(key), fails)
            .putLong(untilKey(key), until)
            .apply()
    }

    private fun failsKey(key: String) = "fails_$key"
    private fun untilKey(key: String) = "until_$key"
}

private fun createDwgCanvasWebView(
    context: Context,
    file: File,
    displayName: String,
    cacheKey: String,
    cacheWriterEnabled: Boolean,
    forceCompatDwg: Boolean,
    cacheStore: WebDxfCacheStore?,
    onBridgeReady: () -> Unit,
    onDocumentActivated: () -> Unit,
    onLog: (String) -> Unit,
    onError: (String) -> Unit,
    onWasmFailed: (String) -> Unit = {},
    onCreated: (WebView) -> Unit,
    onFirstFrame: () -> Unit,
    onAcexBegin: (Int) -> Unit = {},
    onAcexFileDone: () -> Unit = {},
    onAcexFinished: (Boolean) -> Unit = {},
    onAcexAborted: () -> Unit = {},
    acexDir: File? = null,
    onChromeInset: (Float) -> Unit = {},
    blockAcexWrite: Boolean = false
): WebView {
    val acexMode = acexDir != null
    val webView = WebView(context)
    webView.setBackgroundColor(android.graphics.Color.rgb(11, 16, 19))
    onCreated(webView)
    var acexWriter: WebAcexWriter? = null

    webView.setLayerType(WebView.LAYER_TYPE_HARDWARE, null)
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mediaPlaybackRequiresUserGesture = false
        cacheMode = WebSettings.LOAD_DEFAULT
    }
    webView.webChromeClient = object : WebChromeClient() {
        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            val line = "${consoleMessage.message()} @${consoleMessage.sourceId()}:${consoleMessage.lineNumber()}"
            Log.i("SheetpadWeb", line)
            if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                onLog("js: ${consoleMessage.message()}")
            }
            // v1.1.14：wasm 起不来时 emscripten 只会一直 Aborted、页面停在空画布，
            // 这里把失败接住，交给上层切兼容路径重开一次。
            val text = consoleMessage.message().orEmpty()
            if (text.contains("fetching of the wasm failed") ||
                text.contains("wasm streaming compile failed")
            ) {
                webView.post { onWasmFailed(text) }
            }
            return true
        }
    }

    // v1.1.15：wasm 字节。部分真机 WebView 经 shouldInterceptRequest 流式读 11MB
    // Asset 会中途失败（emscripten 把真实异常吞成 "both async and sync fetching failed"）。
    // 一次性读入内存：HTTP 拦截器走 ByteArray 响应，JS 还可经 Binder 分块桥直接取，
    // 完全绕开资源加载链路。11MB 常驻可接受（WebView 自身占用远大于此）。
    val wasmAssetPath = "assets/libredwg-web.wasm"
    val wasmBytes: ByteArray? by lazy {
        runCatching {
            context.assets.open(wasmAssetPath).use { it.readBytes() }
        }.onFailure { failure ->
            webView.post {
                onLog("wasm bridge load failed: ${failure.javaClass.simpleName}: ${failure.message}")
            }
        }.getOrNull()
    }

    webView.addJavascriptInterface(object {
        @JavascriptInterface
        fun onBridgeReady() {
            webView.post(onBridgeReady)
        }

        @JavascriptInterface
        fun onDocumentActivated() {
            webView.post(onDocumentActivated)
        }

        /** v1.1.0：首屏真的画出来了，交给原生截一张快照，下次打开先顶上屏。 */
        @JavascriptInterface
        fun onFirstFrameReady() {
            webView.post(onFirstFrame)
        }

        @JavascriptInterface
        fun onLog(level: String?, message: String?) {
            val text = message?.takeIf { it.isNotBlank() } ?: return
            webView.post { onLog("${level ?: "log"}: $text") }
        }

        @JavascriptInterface
        fun onError(message: String?) {
            webView.post { onError(message?.takeIf { it.isNotBlank() } ?: "图纸解析失败") }
        }

        @JavascriptInterface
        fun beginDxfCache(key: String?, expectedChars: Long) {
            if (!cacheWriterEnabled || key != cacheKey || cacheStore == null) return
            cacheStore.begin(key, expectedChars)
        }

        @JavascriptInterface
        fun appendDxfCacheChunk(key: String?, index: Int, chunk: String?) {
            if (!cacheWriterEnabled || key != cacheKey || cacheStore == null || chunk == null) return
            cacheStore.append(key, index, chunk)
        }

        @JavascriptInterface
        fun finishDxfCache(key: String?, entities: Int, layouts: Int, chars: Long): Boolean {
            if (!cacheWriterEnabled || key != cacheKey || cacheStore == null) return false
            return cacheStore.finish(key, entities, layouts, chars)
        }

        @JavascriptInterface
        fun acexBegin(key: String?, fileCount: Int) {
            // v1.2.27：表格物化 DXF 试验模式不生成极速快照，避免把未验证结果固化成闪电包。
            if (blockAcexWrite) return
            // v1.2.14：极速包写盘只看“本次查看是否还有源文件上下文”，不再要求 DWG→DXF 写盘能力。
            // 小图纸打开时会立刻落一份原始 DXF 缓存，命中后 cacheWriterEnabled=false；
            // 旧判断会让已经缓存的图纸永远不再生成极速包（手动极速包模式尤其明显）。
            if (acexMode || cacheKey == null || key != cacheKey) return
            acexWriter?.abort("restart")
            acexWriter = WebAcexWriter(context, key).also { it.begin(fileCount) }
            onAcexBegin(fileCount)
        }

        @JavascriptInterface
        fun acexFileBegin(path: String?, byteLength: Long) {
            acexWriter?.fileBegin(path, byteLength)
        }

        @JavascriptInterface
        fun acexFileChunk(path: String?, chunk: String?) {
            if (chunk == null) return
            acexWriter?.fileChunk(path, chunk)
        }

        @JavascriptInterface
        fun acexFileEnd(path: String?) {
            acexWriter?.fileEnd(path)
            onAcexFileDone()
        }

        @JavascriptInterface
        fun acexFinish(key: String?, files: Int): Boolean {
            if (blockAcexWrite) return true
            if (acexMode) return false
            val writer = acexWriter
            if (writer == null) {
                val detail = "finish-without-writer (begin blocked, acexMode=$acexMode, keyMatch=${key == cacheKey})"
                WebAcexExportPolicy.recordFailure(context, cacheKey)
                webView.post {
                    onLog("acex-policy: $detail")
                    onAcexFinished(false)
                }
                return false
            }
            acexWriter = null
            // v1.2.35：finish 失败的具体原因（缺入口文件/路径过滤/移动异常）直接进诊断日志。
            val error = try {
                if (writer.finish(key, files)) null else (writer.lastError ?: "finish-returned-false")
            } catch (e: Exception) {
                "finish-exception: ${e.javaClass.simpleName}: ${e.message}"
            }
            if (error == null) {
                WebAcexExportPolicy.recordSuccess(context, cacheKey)
                webView.post {
                    onLog("acex-policy: package saved, backoff cleared")
                    onAcexFinished(true)
                }
            } else {
                WebAcexExportPolicy.recordFailure(context, cacheKey)
                webView.post {
                    onLog("acex-policy: finish rejected: $error")
                    onAcexFinished(false)
                }
            }
            return error == null
        }

        @JavascriptInterface
        fun acexAbort(reason: String?) {
            acexWriter?.abort(reason)
            acexWriter = null
            if (acexMode) return
            onAcexAborted()
            val r = reason.orEmpty()
            // 前端“用户持续操作/繁忙跳过”不经过 abort；这里再防御一层，避免误计失败。
            if (r.contains("user-kept-interacting") || r.contains("busy", ignoreCase = true)) return
            WebAcexExportPolicy.recordFailure(context, cacheKey)
            webView.post { onLog("acex-policy: export aborted ($r), failure recorded") }
        }

        @JavascriptInterface
        fun abortDxfCache(key: String?, reason: String?) {
            if (!cacheWriterEnabled || key != cacheKey || cacheStore == null) return
            cacheStore.abort(key, reason)
        }

        /** v1.2.02：ACEX 网页底部工具条实测占位（CSS px），转 dp 供完成提示避让。 */
        @JavascriptInterface
        fun acexChromeInset(cssPx: Float) {
            if (cssPx <= 0f || cssPx > 800f) return
            val density = context.resources.displayMetrics.density.coerceAtLeast(0.01f)
            val dp = (cssPx / density).coerceIn(48f, 360f)
            webView.post { onChromeInset(dp) }
        }

        /** v1.1.15：wasm 字节分块下发，JS 侧组装后直接喂给 emscripten，绕开 HTTP 资源加载。 */
        @JavascriptInterface
        fun wasmSize(): Int = wasmBytes?.size ?: -1

        @JavascriptInterface
        fun wasmChunkBase64(offset: Int, length: Int): String {
            val data = wasmBytes ?: return ""
            if (offset < 0 || length <= 0 || offset >= data.size) return ""
            val end = minOf(data.size, offset + length)
            val chunk = data.copyOfRange(offset, end)
            return android.util.Base64.encodeToString(chunk, android.util.Base64.NO_WRAP)
        }
    }, "SheetpadNative")

    val acexRoot = File(context.filesDir, ACEX_DIR_NAME)
    val assetsPathHandler = WebViewAssetLoader.AssetsPathHandler(context)

    // v1.2.0：ACEX viewer.html 注入的 Sheetpad 皮肤/中文化片段（单一来源在 assets，便于离线验证）。
    val acexInjectBytes: ByteArray? by lazy {
        runCatching { context.assets.open("acex-inject.html").use { it.readBytes() } }
            .onFailure { failure ->
                webView.post { onLog("acex inject load failed: ${failure.message}") }
            }.getOrNull()
    }

    val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/acex/") { request ->
            val relative = request.removePrefix("/acex/").trimStart('/')
            val target = File(acexRoot, relative)
            val rootPath = acexRoot.canonicalPath + File.separator
            val ok = target.isFile && target.canonicalPath.startsWith(rootPath)
            if (!ok) {
                // 关键包文件缺失（manifest/几何块/入口 html）说明包损坏或被清理，通知上层删包回退；
                // favicon 等无关 404 不触发，避免误回退。
                val lower = relative.lowercase()
                if (lower.endsWith(ACEX_MANIFEST_FILE) ||
                    lower.endsWith(ACEX_VIEWER_FILE) ||
                    lower.contains("/chunks/")
                ) {
                    webView.post { onError("acex missing resource: $relative") }
                }
                WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null)
            } else {
                val mime = when {
                    target.name.endsWith(".html", true) -> "text/html"
                    target.name.endsWith(".json", true) -> "application/json"
                    target.name.endsWith(".gz", true) -> "application/gzip"
                    target.name.endsWith(".js", true) ||
                        target.name.endsWith(".mjs", true) -> "text/javascript"
                    target.name.endsWith(".css", true) -> "text/css"
                    target.name.endsWith(".wasm", true) -> "application/wasm"
                    target.name.endsWith(".svg", true) -> "image/svg+xml"
                    target.name.endsWith(".ico", true) -> "image/x-icon"
                    else -> "application/octet-stream" // .acex/.osnap/.bin 等
                }
                val headers = mapOf(
                    "Cache-Control" to "no-store",
                    "Access-Control-Allow-Origin" to "*"
                )
                runCatching {
                    // viewer.html 注入 Sheetpad 皮肤/中文化；几何块保持文件流，不整读内存。
                    val stream = when {
                        target.name == ACEX_VIEWER_FILE -> {
                            var html = String(target.readBytes(), Charsets.UTF_8)
                            val zoomSpeed = ViewerPrefs.cadZoomSpeed(context)
                            // v1.2.06：ACEX 只读控制器硬编码 zoomSpeed=5，运行时对象不可达，
                            // 直接在响应文本里改成设置页配置的倍速（旧包实时生效，无需重新生成）。
                            html = patchAcexZoom(html, zoomSpeed)
                            val inject = acexInjectBytes
                            if (inject != null && inject.isNotEmpty() &&
                                !html.contains("data-sheetpad-acex-skin")
                            ) {
                                // v1.2.07：注入脚本里的 ZOOM_SPEED 同步为用户设置值。
                                val snippet = String(inject, Charsets.UTF_8)
                                    .replace(
                                        ACEX_INJECT_ZOOM_FROM,
                                        "var ZOOM_SPEED=" + acexZoomLiteral(zoomSpeed) + ";"
                                    )
                                // 手动按匹配区间拼接，避免 replace 把注入 JS 里的 $ 当成组引用。
                                val headClose = Regex("(?i)</head>").find(html)
                                html = when {
                                    headClose != null ->
                                        html.substring(0, headClose.range.first) +
                                            snippet + "\n" +
                                            html.substring(headClose.range.first)
                                    else -> {
                                        val bodyOpen = Regex("(?i)<body").find(html)
                                        if (bodyOpen != null) {
                                            html.substring(0, bodyOpen.range.first) +
                                                snippet +
                                                html.substring(bodyOpen.range.first)
                                        } else {
                                            snippet + html
                                        }
                                    }
                                }
                            }
                            ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
                        }
                        // runtime 若以外链 .js 提供，同样替换缩放常量；限制只处理文本脚本，wasm/gz 走文件流。
                        target.name.endsWith(".js", ignoreCase = true) &&
                            target.length() <= ACEX_RUNTIME_PATCH_MAX_BYTES -> {
                            val raw = target.readBytes()
                            val text = String(raw, Charsets.UTF_8)
                            if (text.contains(ACEX_ZOOM_FROM)) {
                                ByteArrayInputStream(
                                    patchAcexZoom(text, ViewerPrefs.cadZoomSpeed(context))
                                        .toByteArray(Charsets.UTF_8)
                                )
                            } else {
                                ByteArrayInputStream(raw)
                            }
                        }
                        else -> FileInputStream(target)
                    }
                    WebResourceResponse(mime, "utf-8", 200, "OK", headers, stream)
                }.getOrElse { failure ->
                    webView.post { onError("acex resource read failed: ${failure.message}") }
                    WebResourceResponse("text/plain", "utf-8", 500, "Error", null, null)
                }
            }
        }
        .addPathHandler("/dwg/") {
            if (!file.isFile || file.length() <= 0L) {
                WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null)
            } else {
                runCatching {
                    WebResourceResponse(
                        "application/octet-stream",
                        null,
                        200,
                        "OK",
                        mapOf("Cache-Control" to "no-store"),
                        FileInputStream(file)
                    )
                }.getOrElse { failure ->
                    webView.post {
                        onError("图纸字节流读取失败：${failure.message ?: failure.javaClass.simpleName}")
                    }
                    WebResourceResponse("text/plain", "utf-8", 500, "Error", null, null)
                }
            }
        }
        .addPathHandler("/") { path ->
            // v1.1.14：wasm 单独给 application/wasm + 200；v1.1.15 改为整字节数组响应，
            // 避免真机 WebView 流式读取 11MB Asset 中途失败。JS 还可走 SheetpadNative 分块桥。
            if (!path.endsWith(".wasm", ignoreCase = true)) {
                val response = assetsPathHandler.handle(path)
                if (response == null) {
                    WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null)
                } else {
                    if (response.statusCode >= 400) {
                        webView.post { onLog("asset http ${response.statusCode}: $path") }
                    }
                    response
                }
            } else {
                val bytes = wasmBytes
                if (bytes == null) {
                    webView.post { onLog("wasm http unavailable: $path") }
                    WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null)
                } else {
                    webView.post {
                        onLog("wasm served: $path (${bytes.size} bytes, application/wasm)")
                    }
                    WebResourceResponse(
                        "application/wasm",
                        null,
                        200,
                        "OK",
                        mapOf(
                            "Cache-Control" to "no-store",
                            "Access-Control-Allow-Origin" to "*"
                        ),
                        ByteArrayInputStream(bytes)
                    )
                }
            }
        }
        .build()

    webView.webViewClient = object : WebViewClientCompat() {
        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest
        ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

        override fun onPageFinished(view: WebView, url: String?) {
            if (!acexMode) return
            // ACEX 只读运行时不知道我们的桥，这里补一个最小状态壳：
            // 原生轮询拿到 drawable 就撤加载层，其余工具留给运行时自己的界面。
            view.evaluateJavascript(ACEX_BRIDGE_STUB, null)
            // ACEX 运行时不会回调我们的 onBridgeReady / onDocumentActivated，
            // 这里替它把"文档已激活"补上，原生才开始轮询状态并撤加载层。
            view.postDelayed({
                onDocumentActivated()
                if (view.isAttachedToWindow) onFirstFrame()
            }, 400)
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: android.webkit.RenderProcessGoneDetail?
        ): Boolean {
            onError("Web 渲染进程已退出，可能是图纸过大导致内存不足。可在查看设置中切回原生内核后重试。")
            return true
        }
    }

    val encodedName = URLEncoder.encode(displayName, "UTF-8")
    val encodedKey = URLEncoder.encode(cacheKey, "UTF-8")
    val writerFlag = if (cacheWriterEnabled) "1" else "0"
    val compatFlag = if (forceCompatDwg) "1" else "0"
    val renderWorkerFlag =
        if (ViewerPrefs.webRenderWorkerExperimental(context)) "1" else "0"
    if (acexMode) {
        val encodedKey = URLEncoder.encode(cacheKey, "UTF-8")
        webView.loadUrl("https://appassets.androidplatform.net/acex/$encodedKey/$ACEX_VIEWER_FILE")
        return webView
    }

    webView.loadUrl(
        "https://appassets.androidplatform.net/index.html" +
            "?embed=1&name=$encodedName&cacheKey=$encodedKey" +
            "&cacheWriter=$writerFlag&compatDwg=$compatFlag&renderWorker=$renderWorkerFlag" +
            "&zoomSpeed=" + acexZoomLiteral(ViewerPrefs.cadZoomSpeed(context))
    )
    return webView
}
