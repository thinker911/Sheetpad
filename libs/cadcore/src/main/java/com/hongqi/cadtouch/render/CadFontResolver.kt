package com.hongqi.cadtouch.render

import android.content.Context
import android.graphics.Typeface
import com.hongqi.cadtouch.model.CadTextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves DXF STYLE font references for the native Canvas renderer.
 *
 * SHX is a CAD stroke-font format and cannot be loaded by Android Typeface.
 * WOFF is also not supported by Typeface. Those formats deliberately fall
 * back to the bundled, redistributable Noto CJK font until a native SHX
 * stroke-font renderer is integrated.
 */
class CadFontResolver(context: Context) {
    private val assets = context.applicationContext.assets
    private val cache = ConcurrentHashMap<String, Typeface>()
    private val bundledFallback: Typeface? = runCatching {
        Typeface.createFromAsset(assets, "fonts/NotoSansCJKsc-Regular.subset.ttf")
    }.getOrNull()

    fun resolve(style: CadTextStyle?): Typeface {
        val requested = style?.fontFile.orEmpty().trim()
        if (requested.isEmpty()) return bundledFallback ?: Typeface.DEFAULT

        val key = requested.lowercase(Locale.ROOT)
        return cache.getOrPut(key) {
            val ext = key.substringAfterLast('.', "")
            when (ext) {
                "ttf", "otf" -> {
                    val assetPath = "fonts/${requested.substringAfterLast('/').substringAfterLast('\\\\')}"
                    runCatching { Typeface.createFromAsset(assets, assetPath) }.getOrNull()
                        ?: systemFallback(key)
                }
                "shx", "woff", "woff2" -> systemFallback(key)
                else -> systemFallback(key)
            }
        }
    }

    private fun systemFallback(fontKey: String): Typeface {
        val base = fontKey.substringAfterLast('/').substringAfterLast('\\\\')
            .substringBeforeLast('.').lowercase(Locale.ROOT)
        val family = when {
            base.contains("mono") || base.contains("simplex") || base.contains("txt") -> "monospace"
            base.contains("times") || base.contains("romand") || base.contains("romant") -> "serif"
            base.contains("arial") || base.contains("tahoma") || base.contains("verdana") ||
                base.contains("gothic") || base.contains("hei") || base.contains("yahei") -> "sans-serif"
            else -> null
        }
        return if (family != null) Typeface.create(family, Typeface.NORMAL)
        else bundledFallback ?: Typeface.DEFAULT
    }
}
