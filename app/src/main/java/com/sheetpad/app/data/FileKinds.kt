package com.sheetpad.app.data

/** 三类可收纳的文件。其余格式在导入时就被 MIME 白名单挡掉，不会进库。 */
enum class FileKind { CAD, PDF, ZIP }

object FileKinds {

    val CAD_EXT = setOf("dwg", "dxf")
    val PDF_EXT = setOf("pdf")
    val ZIP_EXT = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")

    fun of(ext: String): FileKind? = when (ext.lowercase(java.util.Locale.ROOT)) {
        in CAD_EXT -> FileKind.CAD
        in PDF_EXT -> FileKind.PDF
        in ZIP_EXT -> FileKind.ZIP
        else -> null
    }

    /**
     * 系统文件选择器用的 MIME 白名单。
     *
     * 严格白名单：宁可选不到，也不放通配 MIME 让用户误点一堆图片进来。
     * 已知风险：部分 ROM 把 dwg / rar / 7z 标成 application/octet-stream，
     * 这种情况下文件会变灰 —— 这是有意的取舍，不是 bug。
     */
    val PICKER_MIME = arrayOf(
        "image/vnd.dwg",
        "application/acad",
        "application/x-acad",
        "application/dwg",
        "image/x-dwg",
        "application/dxf",
        "image/vnd.dxf",
        "application/x-dxf",
        "application/pdf",
        "application/zip",
        "application/x-zip-compressed",
        "application/vnd.rar",
        "application/x-rar-compressed",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-bzip2",
        "application/x-xz"
    )

    /** 顶栏搜索框里的四个筛选胶囊 */
    val FILTERS = listOf("全部", "CAD", "PDF", "ZIP")
}

/**
 * 导入面板的每一条只带一个具体 MIME：小米 / HyperOS 的 SAF 选择器只认 intent.type，
 * 不认 EXTRA_MIME_TYPES，多 MIME 时它把全部文件列出来（v1.0.09 现场就是这个现象）。
 * 所以定向入口一律单 MIME —— PDF Craft 用的就是这一招。
 */

/** 兜底入口的说明文案 */
const val PICK_ALL_HINT = "选不到图纸时用"

val FileKind.label: String
    get() = when (this) {
        FileKind.CAD -> "CAD"
        FileKind.PDF -> "PDF"
        FileKind.ZIP -> "ZIP"
    }
