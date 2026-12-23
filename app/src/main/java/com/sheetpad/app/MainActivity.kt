package com.sheetpad.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sheetpad.app.ui.HomeScreen
import com.sheetpad.app.ui.HomeViewModel
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.app.viewer.Opener

class MainActivity : ComponentActivity() {

    /** 系统"打开方式 / 分享"送进来的文件，进到界面后由 Compose 侧接手 */
    private var incoming by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // v1.0.20：targetSdk 36 起系统强制 edge-to-edge，主题里的 statusBarColor /
        // navigationBarColor 一律被忽略，系统还会自己压一层约 50% 黑 scrim——顶部与底部
        // 各出现一条 #07090A 的暗带，与页面底色 #0E1418 割裂。这里显式声明「两个系统栏都透明、
        // 由页面自己铺底」，并关掉系统对比度强制，整屏才是同一种底色。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        incoming = pickUri(intent)
        setContent {
            SheetpadTheme {
                val vm: HomeViewModel = viewModel()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            // v1.1.12：回到首页也重读一次库索引。以前只刷缓存数字，
                            // 别处（文件管理打开 / 分享 / 另一个任务实例）导入的文件要冷启动才出现。
                            vm.refreshCache()
                            vm.refresh()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // 外部打开/分享：导入（按内容去重）后直接打开。launchMode 是 singleTop，
                // 从别的 App 再发一次会走 onNewIntent，同一个 state 复用这条链路。
                LaunchedEffect(incoming) {
                    val uri = incoming ?: return@LaunchedEffect
                    incoming = null
                    vm.importAndOpen(uri) { file ->
                        vm.markViewed(file.sha)
                        Opener.open(this@MainActivity, vm.fileOf(file), file.name)
                    }
                }

                HomeScreen(vm) { file ->
                    // 最近查看置顶：先记时间，再开界面，回到首页顺序就是新的。
                    vm.markViewed(file.sha)
                    Opener.open(this, vm.fileOf(file), file.name)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incoming = pickUri(intent)
    }

    private fun pickUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
    }
}
