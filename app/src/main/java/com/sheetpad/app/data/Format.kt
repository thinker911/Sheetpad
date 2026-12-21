package com.sheetpad.app.data

import java.util.Calendar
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
 * 列表里的时间：今天 / 昨天 / N 天前 / 上周 / M月d日 / yyyy年M月
 * 只用日历日比较，不用 24 小时差 —— 凌晨 1 点看 23:50 的文件应该写"今天"。
 */
fun formatTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val sameYear = target.get(Calendar.YEAR) == today.get(Calendar.YEAR)

    fun dayStart(c: Calendar) = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    val days = ((dayStart(today).timeInMillis - dayStart(target).timeInMillis) / 86_400_000L).toInt()

    return when {
        days <= 0 -> "今天"
        days == 1 -> "昨天"
        days == 2 -> "前天"
        days < 7 -> "$days 天前"
        days < 14 -> "上周"
        sameYear -> "${target.get(Calendar.MONTH) + 1}月${target.get(Calendar.DAY_OF_MONTH)}日"
        else -> "${target.get(Calendar.YEAR)}年${target.get(Calendar.MONTH) + 1}月"
    }
}
