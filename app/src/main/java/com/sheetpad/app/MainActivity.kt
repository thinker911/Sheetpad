package com.sheetpad.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sheetpad.app.ui.HomeScreen
import com.sheetpad.app.ui.HomeViewModel
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.app.viewer.Opener

class MainActivity : ComponentActivity() {

    /** 系统"打开方式 / 分享"送进来的文件，进到界面后由 Compose 侧接手 */
    private var incoming by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incoming = pickUri(intent)
        setContent {
            SheetpadTheme {
                val vm: HomeViewModel = viewModel()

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
