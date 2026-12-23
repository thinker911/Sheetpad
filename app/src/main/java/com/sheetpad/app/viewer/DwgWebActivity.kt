package com.sheetpad.app.viewer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import java.io.File
import java.io.FileInputStream
import java.util.Locale

/**
 * DWG 专用 Web 查看页（mlightcad + LibreDWG-WASM + three.js）。
 *
 * 文件不通过 evaluateJavascript 传字符串：CAD 可能几十 MB，base64 会撑爆 WebView。
 * 原生侧只把私有目录里的文件通过 /dwg/current 字节流喂给页面，静态资源走 assets。
 */
class DwgWebActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var target: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val path = intent.getStringExtra(EXTRA_PATH)
        val name = intent.getStringExtra(EXTRA_NAME) ?: "drawing.dwg"
        val file = path?.let(::File)
        if (file == null || !file.isFile || file.length() == 0L) {
            Toast.makeText(this, "图纸文件不存在", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        target = file

        web = WebView(this).apply {
            setLayerType(WebView.LAYER_TYPE_HARDWARE, null)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = false
                useWideViewPort = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                    Log.i(TAG, "${message.message()} @${message.sourceId()}:${message.lineNumber()}")
                    return true
                }
            }
        }

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler(DWG_PATH) {
                val current = target
                if (current == null || !current.isFile) {
                    return@addPathHandler WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        404,
                        "Not Found",
                        mapOf("Cache-Control" to "no-store"),
                        null
                    )
                }
                runCatching {
                    WebResourceResponse(
                        "application/octet-stream",
                        null,
                        200,
                        "OK",
                        mapOf("Cache-Control" to "no-store"),
                        FileInputStream(current)
                    )
                }.getOrElse {
                    Log.e(TAG, "serve dwg failed", it)
                    WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        500,
                        "Error",
                        mapOf("Cache-Control" to "no-store"),
                        null
                    )
                }
            }
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = loader.shouldInterceptRequest(request.url)
        }

        val root = FrameLayout(this).apply {
            addView(
                web,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (this@DwgWebActivity::web.isInitialized && web.canGoBack()) {
                    web.goBack()
                } else {
                    finish()
                }
            }
        })

        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        web.loadUrl("$HOME_URL?embed=1&name=$encodedName")
    }

    override fun onDestroy() {
        if (this::web.isInitialized) {
            (web.parent as? FrameLayout)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "DwgWebViewer"
        private const val EXTRA_PATH = "path"
        private const val EXTRA_NAME = "name"
        private const val DWG_PATH = "/dwg/"
        private const val HOME_URL = "https://appassets.androidplatform.net/index.html"

        fun intent(context: Context, file: File, name: String): Intent =
            Intent(context, DwgWebActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_NAME, name.ifBlank { file.name.ifBlank { "drawing.dwg" } })
    }
}
