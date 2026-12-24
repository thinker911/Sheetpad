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
    private const val KEY_ACEX_OPENS_PREFIX = "acex_opens_v1_"
    private const val KEY_CAD_ZOOM_SPEED = "cad_zoom_speed"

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
