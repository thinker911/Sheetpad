package com.sheetpad.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sheetpad.app.data.Importer
import com.sheetpad.app.data.LibraryFile
import com.sheetpad.app.data.LibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val store = LibraryStore(app)
    private val importer = Importer(app, store)

    data class Progress(val done: Int, val total: Int, val label: String)

    var files by mutableStateOf<List<LibraryFile>>(emptyList())
        private set

    var loading by mutableStateOf(true)
        private set

    var progress by mutableStateOf<Progress?>(null)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { store.list() }
            files = loaded
            loading = false
        }
    }

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            progress = Progress(0, uris.size, "")
            val outcome = importer.import(uris) { done, total, label ->
                progress = Progress(done, total, label)
            }
            progress = null
            files = withContext(Dispatchers.IO) { store.list() }
            message = buildMessage(outcome)
        }
    }

    fun toggleFavorite(file: LibraryFile) {
        val target = !file.favorite
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.setFavorite(file.sha, target) }
            files = files.map { if (it.sha == file.sha) it.copy(favorite = target) else it }
            message = if (target) "已收藏「${file.name}」" else "已取消收藏"
        }
    }

    fun delete(shas: Collection<String>) {
        if (shas.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.delete(shas) }
            files = withContext(Dispatchers.IO) { store.list() }
            message = "已删除 ${shas.size} 个文件"
        }
    }

    fun consumeMessage() {
        message = null
    }

    fun fileOf(file: LibraryFile) = store.fileOf(file)

    private fun buildMessage(outcome: Importer.Outcome): String {
        val parts = mutableListOf<String>()
        if (outcome.added > 0) parts += "已导入 ${outcome.added} 个文件"
        if (outcome.duplicates > 0) parts += "跳过 ${outcome.duplicates} 个重复"
        if (outcome.failures.isNotEmpty()) parts += "${outcome.failures.size} 个失败"
        if (parts.isEmpty()) return "没有可导入的文件"
        return parts.joinToString("，")
    }
}
