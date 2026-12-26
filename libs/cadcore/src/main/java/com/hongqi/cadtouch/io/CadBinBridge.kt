package com.hongqi.cadtouch.io

/**
 * DWG → CadBinary 的原生直写通道。
 *
 * 和 [DwgBridge] 的区别：DwgBridge 走的是"LibreDWG 先翻成 113MB 的 DXF 文本、写盘、
 * 再由 Kotlin 读回来解析"；这里让原生库在内存里解出图形，直接按 CadBinary 的二进制
 * 格式落盘，中间那份大文本不存在。
 *
 * 能加载就用，加载不了（架构不支持、so 缺失）就返回 false，调用方继续走老的 DXF 通道。
 */
object CadBinBridge {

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

    /**
     * 直接把 DWG 写成 CadBinary 快照。
     * @return 0 成功；100+ LibreDWG 读文件失败；200 没有图元；203 含未支持图元（应回退 DXF）；
     *         204 达到图元上限而截断（应回退 DXF）；其它为写盘失败。
     */
    external fun nativeDwgToCadBinary(dwgPath: String, binPath: String): Int

    external fun nativeVersion(): String

    fun version(): String = try {
        if (isAvailable) nativeVersion() else "未加载"
    } catch (t: Throwable) {
        "未知"
    }
}
