package com.hongqi.cadtouch.io

/**
 * LibreDWG 的 JNI 桥接。
 *
 * 设计成"能加载就用，不能加载就降级"：
 * 没有用 -PenableNative 编译、或 .so 缺失时，isAvailable=false，
 * App 仍然可以正常打开/编辑/保存 DXF，只是不能直读 DWG。
 *
 * 返回值约定：
 *   0   成功
 *   -1  入参非法
 *   -2  当前 LibreDWG 版本不支持该方向（例如 DXF → DWG）
 *   其他 为 LibreDWG 的错误码
 */
object DwgBridge {

    val isAvailable: Boolean
    val loadError: String?

    init {
        var ok = false
        var err: String? = null
        try {
            System.loadLibrary("redwg_jni")
            ok = true
        } catch (t: Throwable) {
            err = t.message ?: t.javaClass.simpleName
        }
        isAvailable = ok
        loadError = err
    }

    /** DWG → DXF，成功返回 0 */
    external fun dwgToDxf(dwgPath: String, dxfPath: String): Int

    /** DXF → DWG（依赖 LibreDWG 的 DXF 读入能力，多数版本不支持，返回 -2） */
    external fun dxfToDwg(dxfPath: String, dwgPath: String): Int

    /** LibreDWG 版本字符串，用于"关于"页面显示 */
    external fun libVersion(): String

    fun version(): String = try {
        if (isAvailable) libVersion() else "未编译（仅 DXF 模式）"
    } catch (t: Throwable) {
        "未知"
    }
}
