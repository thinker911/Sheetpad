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
