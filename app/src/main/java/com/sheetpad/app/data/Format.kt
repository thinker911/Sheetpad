package com.sheetpad.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

/** 4.2 MB / 860 KB —— 和文件管理器一样，1024 进制但用 KB/MB 的说法 */
fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.roundToLong()} KB"
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.1f GB", mb / 1024.0)
}

/**
 * 列表里的时间：统一显示绝对日期 `yyyy-MM-dd`（如 2027-01-02）。
 *
 * 之前的“今天 / 昨天 / 上周”相对口径在跨年后无法直接定位文件日期，
 * v1.2.32 起按用户要求固定为年月日。[now] 仅为兼容旧调用/测试签名保留，不再参与计算。
 */
private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

fun formatTime(millis: Long, @Suppress("UNUSED_PARAMETER") now: Long = System.currentTimeMillis()): String =
    dateFormat.format(Date(millis))
