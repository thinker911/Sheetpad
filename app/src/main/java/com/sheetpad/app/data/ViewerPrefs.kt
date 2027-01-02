package com.sheetpad.app.data

import android.content.Context

/**
 * CAD 查看引擎偏好。
 *
 * v1.0.35：复杂天正 DWG 走内置 mlightcad Web 内核；标准 DXF/DWG 仍走原生 cadcore。
 * 偏好只决定 DWG 路由，DXF 始终使用原生渲染，避免把成熟路径也拖进 WebView。
 */
object ViewerPrefs {
    const val ENGINE_WEB = "web"
    const val ENGINE_NATIVE = "native"

    private const val PREFS_NAME = "sheetpad"
    private const val KEY_DWG_ENGINE = "dwg_engine"
    private const val KEY_WEB_RENDER_WORKER = "web_render_worker_experimental"
    private const val KEY_ACEX_FULL_CACHE = "acex_full_cache_experimental"
    private const val KEY_ACEX_FULL_MIGRATED = "acex_full_migrated_v1213"
    private const val KEY_CACHE_MODE = "cad_cache_mode"
    private const val KEY_CACHE_MANUAL_KIND = "cad_cache_manual_kind"
    private const val KEY_OPEN_FULL_WEB_FIRST = "cad_open_full_web_first_v1"
    private const val KEY_REMEMBER_FULL_WEB_KEYS = "cad_remember_full_web_keys_v1"
    private const val KEY_ACEX_SIZE_THRESHOLD_MB = "acex_size_threshold_mb"
    private const val KEY_ACEX_OPENS_PREFIX = "acex_opens_v1_"
    private const val KEY_CAD_ZOOM_SPEED = "cad_zoom_speed"

    /** v1.2.13：CAD 默认缓存模式。自动=按大小/打开情况选首选固化轨道；手动=固定一种。 */
    const val CACHE_MODE_AUTO = "auto"
    const val CACHE_MODE_MANUAL = "manual"

    /** 三种缓存轨道：极速包 ACEX / Web(DXF) 转换 / 原生模型。 */
    const val CACHE_KIND_ACEX = "acex"
    const val CACHE_KIND_WEB = "web"
    const val CACHE_KIND_NATIVE = "native"

    /** 自动模式下 Web 转换与极速包的源文件大小分界，默认对齐原大图门槛 8MB。 */
    const val ACEX_SIZE_THRESHOLD_DEFAULT_MB = 8
    const val ACEX_SIZE_THRESHOLD_MIN_MB = 1
    const val ACEX_SIZE_THRESHOLD_MAX_MB = 512

    /**
     * v1.2.07 CAD 缩放倍速：0.1～5，默认 0.7（比标准慢，精细图纸好对准）。
     * 对 Web 内核、ACEX 极速包、原生内核三种看图页统一生效。
     */
    const val CAD_ZOOM_MIN = 0.1f
    const val CAD_ZOOM_MAX = 5f
    const val CAD_ZOOM_DEFAULT = 0.7f

    fun cadZoomSpeed(context: Context): Float {
        val raw = prefs(context).getFloat(KEY_CAD_ZOOM_SPEED, CAD_ZOOM_DEFAULT)
        if (raw.isNaN()) return CAD_ZOOM_DEFAULT
        return raw.coerceIn(CAD_ZOOM_MIN, CAD_ZOOM_MAX)
    }

    fun setCadZoomSpeed(context: Context, value: Float) {
        if (value.isNaN()) return
        prefs(context).edit()
            .putFloat(KEY_CAD_ZOOM_SPEED, value.coerceIn(CAD_ZOOM_MIN, CAD_ZOOM_MAX))
            .apply()
    }

    /**
     * v1.2.02 方案 B（实验，默认关）：对中小图纸也允许在空闲后生成 ACEX 极速包。
     * 关闭时仍按大小/二次打开/高耗时的智能策略（方案 C）决定是否固化。
     */
    fun acexFullCacheExperimental(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ACEX_FULL_CACHE, false)

    fun setAcexFullCacheExperimental(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ACEX_FULL_CACHE, enabled).apply()
    }

    /**
     * v1.2.13：旧「全量极速缓存实验」一次性迁移。曾开启的用户迁移为手动极速包，
     * 语义与“不限大小都生成极速包”一致；未开启的用户落到默认自动策略。
     * 迁移标记只写一次，之后用户在新设置页的选择不再被旧布尔覆盖。
     */
    private fun migrateAcexFullIfNeeded(context: Context) {
        val p = prefs(context)
        if (p.getBoolean(KEY_ACEX_FULL_MIGRATED, false)) return
        val edit = p.edit().putBoolean(KEY_ACEX_FULL_MIGRATED, true)
        if (p.getBoolean(KEY_ACEX_FULL_CACHE, false)) {
            edit.putString(KEY_CACHE_MODE, CACHE_MODE_MANUAL)
                .putString(KEY_CACHE_MANUAL_KIND, CACHE_KIND_ACEX)
        }
        edit.apply()
    }

    /** 旧全量实验是否在本次升级被迁移为手动极速包（用于查看设置页的一次性说明）。 */
    fun acexFullMigratedToManual(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_ACEX_FULL_MIGRATED, false) &&
            p.getBoolean(KEY_ACEX_FULL_CACHE, false) &&
            cacheMode(context) == CACHE_MODE_MANUAL &&
            manualCacheKind(context) == CACHE_KIND_ACEX
    }

    fun cacheMode(context: Context): String {
        migrateAcexFullIfNeeded(context)
        val value = prefs(context).getString(KEY_CACHE_MODE, CACHE_MODE_AUTO)
        return if (value == CACHE_MODE_MANUAL) CACHE_MODE_MANUAL else CACHE_MODE_AUTO
    }

    fun setCacheMode(context: Context, mode: String) {
        val value = if (mode == CACHE_MODE_MANUAL) CACHE_MODE_MANUAL else CACHE_MODE_AUTO
        prefs(context).edit().putString(KEY_CACHE_MODE, value).apply()
    }

    fun manualCacheKind(context: Context): String {
        val value = prefs(context).getString(KEY_CACHE_MANUAL_KIND, CACHE_KIND_ACEX)
        return when (value) {
            CACHE_KIND_WEB, CACHE_KIND_NATIVE, CACHE_KIND_ACEX -> value
            else -> CACHE_KIND_ACEX
        }
    }

    fun setManualCacheKind(context: Context, kind: String) {
        val value = when (kind) {
            CACHE_KIND_WEB, CACHE_KIND_NATIVE -> kind
            else -> CACHE_KIND_ACEX
        }
        prefs(context).edit().putString(KEY_CACHE_MANUAL_KIND, value).apply()
    }

    /**
     * 打开图纸时是否“完整显示优先”。
     *
     * v1.2.37 起：只要本地已存在 ACEX 闪电包，进入一律优先命中闪电，本开关不再拦截。
     * 它只在尚无闪电包时决定走完整 Web 实时渲染、并抑制后台自动固化（见
     * CadActivity.onDocumentReady 的 suppressAutoAcex）。已生成的极速包不删除，
     * 看图页缓存菜单仍可一次性切到完整 Web 或手动重建。与 [cacheMode] 相互独立。
     */
    fun openFullWebFirst(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OPEN_FULL_WEB_FIRST, false)

    fun setOpenFullWebFirst(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_OPEN_FULL_WEB_FIRST, enabled).apply()
    }

    /**
     * v1.2.34：按源文件（稳定内容键，非随缓存版本变化的派生键）记住“完整显示”。
     * 用户在看图页缓存菜单对某张图显式选「Web 转换缓存」后写入；选回极速包或闪电包
     * 重建成功后移除。v1.2.37 起仅在该图尚无闪电包时影响解析/自动固化，不再阻止已有
     * 闪电包的默认命中；与全局 [openFullWebFirst] 在“无包生成策略”上为“或”关系。
     */
    fun isRememberedFullWeb(context: Context, sourceKey: String): Boolean {
        if (sourceKey.isBlank()) return false
        return prefs(context).getStringSet(KEY_REMEMBER_FULL_WEB_KEYS, emptySet())
            ?.contains(sourceKey) == true
    }

    fun setRememberedFullWeb(context: Context, sourceKey: String, enabled: Boolean) {
        if (sourceKey.isBlank()) return
        val p = prefs(context)
        val set = p.getStringSet(KEY_REMEMBER_FULL_WEB_KEYS, emptySet())
            ?.toMutableSet() ?: mutableSetOf()
        if (enabled) set.add(sourceKey) else set.remove(sourceKey)
        // StringSet 引用可能被 SharedPreferences 复用，必须用新集合写入。
        p.edit().putStringSet(KEY_REMEMBER_FULL_WEB_KEYS, set.toSet()).apply()
    }

    fun rememberedFullWebCount(context: Context): Int =
        prefs(context).getStringSet(KEY_REMEMBER_FULL_WEB_KEYS, emptySet())?.size ?: 0

    fun clearRememberedFullWeb(context: Context) {
        prefs(context).edit().remove(KEY_REMEMBER_FULL_WEB_KEYS).apply()
    }

    fun acexSizeThresholdMb(context: Context): Int {
        val raw = prefs(context).getInt(
            KEY_ACEX_SIZE_THRESHOLD_MB, ACEX_SIZE_THRESHOLD_DEFAULT_MB)
        return raw.coerceIn(ACEX_SIZE_THRESHOLD_MIN_MB, ACEX_SIZE_THRESHOLD_MAX_MB)
    }

    fun setAcexSizeThresholdMb(context: Context, mb: Int) {
        val value = mb.coerceIn(ACEX_SIZE_THRESHOLD_MIN_MB, ACEX_SIZE_THRESHOLD_MAX_MB)
        prefs(context).edit().putInt(KEY_ACEX_SIZE_THRESHOLD_MB, value).apply()
    }

    /** 方案 C：记录同一缓存键（库文件即内容 SHA）的累计打开次数，用于“二次打开固化”。 */
    fun acexOpenCount(context: Context, key: String): Int {
        if (key.isBlank()) return 0
        return prefs(context).getInt(KEY_ACEX_OPENS_PREFIX + key, 0)
    }

    fun bumpAcexOpenCount(context: Context, key: String): Int {
        if (key.isBlank()) return 0
        val p = prefs(context)
        val next = p.getInt(KEY_ACEX_OPENS_PREFIX + key, 0) + 1
        p.edit().putInt(KEY_ACEX_OPENS_PREFIX + key, next).apply()
        return next
    }

    fun dwgEngine(context: Context): String =
        prefs(context).getString(KEY_DWG_ENGINE, ENGINE_WEB) ?: ENGINE_WEB

    fun setDwgEngine(context: Context, engine: String) {
        val value = if (engine == ENGINE_NATIVE) ENGINE_NATIVE else ENGINE_WEB
        prefs(context).edit().putString(KEY_DWG_ENGINE, value).apply()
    }

    /** v1.0.41：Web 渲染 worker 仅作真机实验，默认关闭，避免 WebView 兼容问题影响默认路径。 */
    fun webRenderWorkerExperimental(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WEB_RENDER_WORKER, false)

    fun setWebRenderWorkerExperimental(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WEB_RENDER_WORKER, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
