package com.sheetpad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sheetpad.app.ui.HomeScreen
import com.sheetpad.app.ui.HomeViewModel
import com.sheetpad.app.ui.SheetpadTheme
import com.sheetpad.app.viewer.Opener

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SheetpadTheme {
                val vm: HomeViewModel = viewModel()
                HomeScreen(vm) { file ->
                    Opener.open(this, vm.fileOf(file), file.name)
                }
            }
        }
    }
}
