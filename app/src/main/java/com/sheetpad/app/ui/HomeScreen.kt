package com.sheetpad.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sheetpad.app.BuildConfig
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKinds
import com.sheetpad.app.data.LibraryFile
import com.sheetpad.app.data.label
import kotlinx.coroutines.delay

private val ROW_GAP = 10.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: HomeViewModel, onOpen: (LibraryFile) -> Unit) {

    var tab by remember { mutableStateOf(0) }            // 0 文件 / 1 收藏
    var filter by remember { mutableStateOf(0) }         // 全部 / CAD / PDF / ZIP
    var query by remember { mutableStateOf("") }
    var multi by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDelete by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.import(uris)
    }

    val filtered = remember(vm.files, tab, filter, query) {
        val want = if (filter == 0) null else FileKinds.FILTERS[filter]
        vm.files.filter { file ->
            (tab == 0 || file.favorite) &&
                (want == null || file.kind?.label == want) &&
                (query.isBlank() || file.name.contains(query, true))
        }
    }

    fun enterMulti(sha: String) {
        multi = true
        selected = setOf(sha)
    }

    fun exitMulti() {
        multi = false
        selected = emptySet()
    }

    fun toggle(sha: String) {
        selected = if (sha in selected) selected - sha else selected + sha
    }

    fun selectAllOrNone() {
        selected = if (selected.size >= filtered.size && filtered.isNotEmpty()) {
            emptySet()
        } else {
            filtered.map { it.sha }.toSet()
        }
    }

    BackHandler(enabled = multi) { exitMulti() }

    val filteredState by rememberUpdatedState(filtered)
    val selectedState by rememberUpdatedState(selected)
    // 双指划选要读"最新一次组合"的数据，用 rememberUpdatedState 兜住闭包里的旧值
    val sweep = rememberUpdatedState<(Int, Boolean) -> Unit>({ index, select ->
        val file = filtered.getOrNull(index)
        if (file != null) {
            if (!multi) multi = true
            selected = if (select) selected + file.sha else selected - file.sha
        }
    })

    Box(Modifier.fillMaxSize().background(Palette.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {

            TopBar(
                multi = multi,
                selectedCount = selected.size,
                allSelected = filtered.isNotEmpty() && selected.size >= filtered.size,
                tab = tab,
                deleteEnabled = selected.isNotEmpty(),
                onTabChange = { tab = it; query = "" },
                onSettings = { showSettings = true },
                onSelectAll = { selectAllOrNone() },
                onCancelMulti = { exitMulti() },
                onDelete = { showDelete = true },
                onImport = { picker.launch(FileKinds.PICKER_MIME) }
            )

            if (!multi) {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            // 筛选行固定在列表上方：列表再长，这一行也在顶上待着
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FileKinds.FILTERS.forEachIndexed { index, label ->
                    FilterChip(
                        label = label,
                        selected = filter == index,
                        modifier = Modifier.weight(1f)
                    ) { filter = index }
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(listState, filtered) {
                        // 双指在列表上滑过就连选；单指仍然交给列表自己滚动
                        awaitPointerEventScope {
                            while (true) {
                                val first = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = first.changes.count { it.pressed }
                                if (pressed < 2) continue

                                val startIndex = first.changes
                                    .mapNotNull { hitIndex(listState, it.position.y) }
                                    .firstOrNull()
                                val startFile = startIndex?.let { filteredState.getOrNull(it) }
                                val target = startFile?.let { it.sha !in selectedState } ?: true
                                val applied = HashSet<Int>()

                                var event = first
                                while (true) {
                                    event.changes.forEach { it.consume() }
                                    event.changes.filter { it.pressed }.forEach { change ->
                                        val index = hitIndex(listState, change.position.y) ?: return@forEach
                                        if (applied.add(index)) sweep.value(index, target)
                                    }
                                    if (event.changes.none { it.pressed }) break
                                    event = awaitPointerEvent(PointerEventPass.Initial)
                                }
                            }
                        }
                    }
            ) {
                if (filtered.isEmpty()) {
                    EmptyState(tab = tab, hasFiles = vm.files.isNotEmpty(), query = query.isNotBlank())
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(filtered, key = { _, item -> item.sha }) { _, file ->
                            FileRow(
                                file = file,
                                multi = multi,
                                selected = file.sha in selected,
                                onClick = {
                                    if (multi) toggle(file.sha) else onOpen(file)
                                },
                                onLongClick = {
                                    if (!multi) enterMulti(file.sha) else toggle(file.sha)
                                },
                                onToggleFavorite = { vm.toggleFavorite(file) }
                            )
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }

                if (vm.loading) {
                    CircularProgressIndicator(
                        color = Palette.teal,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        vm.progress?.let { p ->
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xF2151C21))
                        .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = Palette.teal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "正在导入 ${p.done}/${p.total}" + if (p.label.isNotBlank()) "　${p.label}" else "",
                        fontSize = 13.sp,
                        color = Palette.text,
                        maxLines = 1
                    )
                }
            }
        }

        vm.message?.let { text ->
            LaunchedEffect(text) {
                delay(2200)
                vm.consumeMessage()
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
            ) {
                MessagePill(text)
            }
        }

        if (showDelete) {
            DeleteDialog(
                count = selected.size,
                onCancel = { showDelete = false },
                onConfirm = {
                    val shas = selected
                    showDelete = false
                    vm.delete(shas)
                    exitMulti()
                }
            )
        }

        if (showSettings) {
            SettingsSheet(
                onDismiss = { showSettings = false },
                onAbout = { showSettings = false; showAbout = true },
                onLicenses = { showSettings = false; showLicenses = true }
            )
        }

        if (showAbout) {
            InfoDialog(
                title = "关于阅图",
                lines = listOf(
                    "版本 ${BuildConfig.VERSION_NAME}",
                    "离线看图纸：DWG / DXF 走 LibreDWG，PDF 走系统引擎",
                    "github.com/thinker911/Sheetpad"
                ),
                onDismiss = { showAbout = false }
            )
        }

        if (showLicenses) {
            InfoDialog(
                title = "开源许可",
                lines = listOf(
                    "阅图：GPL-3.0",
                    "LibreDWG 0.13.3（GNU GPLv3）",
                    "androidx / Compose（Apache-2.0）"
                ),
                onDismiss = { showLicenses = false }
            )
        }
    }
}

/** 列表坐标 → 第几行；落在行与行之间的空隙就返回 null */
private fun hitIndex(state: androidx.compose.foundation.lazy.LazyListState, y: Float): Int? {
    val info = state.layoutInfo.visibleItemsInfo
    for (item in info) {
        if (y >= item.offset && y <= item.offset + item.size) return item.index
    }
    return null
}

@Composable
private fun TopBar(
    multi: Boolean,
    selectedCount: Int,
    allSelected: Boolean,
    tab: Int,
    deleteEnabled: Boolean,
    onTabChange: (Int) -> Unit,
    onSettings: () -> Unit,
    onSelectAll: () -> Unit,
    onCancelMulti: () -> Unit,
    onDelete: () -> Unit,
    onImport: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp)
    ) {
        // 左：齿轮 / 全选
        if (multi) {
            CircleButton(
                onClick = onSelectAll,
                modifier = Modifier.align(Alignment.CenterStart),
                background = if (allSelected) Palette.teal else Palette.card,
                borderColor = if (allSelected) null else Palette.line
            ) {
                Icon(
                    painter = painterResource(if (allSelected) R.drawable.ic_check_none else R.drawable.ic_check_all),
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = if (allSelected) Color(0xFF062A25) else Palette.teal,
                    modifier = Modifier.size(21.dp)
                )
            }
        } else {
            CircleButton(onClick = onSettings, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    painterResource(R.drawable.ic_gear),
                    contentDescription = "设置",
                    tint = Color(0xFFCBD8DE),
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // 中：页签 / 已选
        if (multi) {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(44.dp))
                if (selectedCount == 0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("未选择", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                        Text(
                            "点选文件，或双指滑动连选",
                            fontSize = 10.sp,
                            color = Palette.sub,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("已选 ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                        Text(
                            "$selectedCount",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Palette.teal
                        )
                        Text(" 项", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                    }
                }
                Box(Modifier.width(10.dp))
                Text(
                    "取消",
                    fontSize = 14.sp,
                    color = Palette.sub,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(onClick = onCancelMulti)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Box(Modifier.width(44.dp))
            }
        } else {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabItem("文件", tab == 0) { onTabChange(0) }
                Spacer(Modifier.width(40.dp))
                TabItem("收藏", tab == 1) { onTabChange(1) }
            }
        }

        // 右：＋ 导入 / 红色垃圾桶
        if (multi) {
            CircleButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.CenterEnd),
                background = if (deleteEnabled) Palette.dangerSoft else Palette.card,
                borderColor = if (deleteEnabled) Palette.dangerLine else Palette.line,
                enabled = deleteEnabled
            ) {
                Icon(
                    painterResource(R.drawable.ic_trash),
                    contentDescription = "删除",
                    tint = if (deleteEnabled) Palette.danger else Color(0xFF5C6A72),
                    modifier = Modifier.size(21.dp)
                )
            }
        } else {
            CircleButton(
                onClick = onImport,
                modifier = Modifier.align(Alignment.CenterEnd),
                background = Palette.teal,
                borderColor = null
            ) {
                Icon(
                    painterResource(R.drawable.ic_plus),
                    contentDescription = "导入文件",
                    tint = Color(0xFF062A25),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun TabItem(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.combinedClickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Palette.text else Palette.sub
        )
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .width(30.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) Palette.teal else Color.Transparent)
        )
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.card)
            .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = Palette.sub,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("搜索文件名、格式或关键字", fontSize = 13.sp, color = Palette.sub)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp, color = Palette.text),
                cursorBrush = SolidColor(Palette.teal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = "清空",
                tint = Palette.sub,
                modifier = Modifier
                    .size(15.dp)
                    .combinedClickable(onClick = { onValueChange("") })
            )
        }
    }
}

@Composable
private fun EmptyState(tab: Int, hasFiles: Boolean, query: Boolean) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        EmptyArt(Modifier.size(160.dp), star = tab == 1)
        Spacer(Modifier.height(18.dp))
        when {
            query -> {
                Text("没有匹配的文件", fontSize = 15.sp, color = Palette.text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text("换个关键字试试", fontSize = 12.sp, color = Palette.sub)
            }

            tab == 1 -> {
                Text("目前没有收藏文件", fontSize = 15.sp, color = Palette.text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text("点文件右侧的星标就收藏到这里", fontSize = 12.sp, color = Palette.sub)
            }

            !hasFiles -> {
                Text("还没有文件", fontSize = 15.sp, color = Palette.text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "点右上角＋导入 DWG / DXF / PDF / ZIP",
                    fontSize = 12.sp,
                    color = Palette.sub,
                    textAlign = TextAlign.Center
                )
            }

            else -> {
                Text("这个筛选下没有文件", fontSize = 15.sp, color = Palette.text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text("换个筛选看看", fontSize = 12.sp, color = Palette.sub)
            }
        }
    }
}

/** 删除确认：屏幕正中，确认按钮红色（用户定稿：不要底部弹窗） */
@Composable
private fun DeleteDialog(count: Int, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161C21))
                .border(BorderStroke(1.dp, Color(0x14FFFFFF)), RoundedCornerShape(18.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Palette.dangerSoft)
                    .border(BorderStroke(1.dp, Palette.dangerLine), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_trash),
                    contentDescription = null,
                    tint = Palette.danger,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("删除 $count 个文件？", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            Spacer(Modifier.height(10.dp))
            Text(
                "这些文件会从阅图中删除，不可恢复；\n手机里的原始文件不受影响。",
                fontSize = 12.5.sp,
                color = Color(0xFF95A2AA),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton(
                    text = "取消",
                    modifier = Modifier.weight(1f),
                    background = Color.Transparent,
                    borderColor = Color(0x29FFFFFF),
                    textColor = Color(0xFFC7D3D9),
                    onClick = onCancel
                )
                DialogButton(
                    text = "删除",
                    modifier = Modifier.weight(1f),
                    background = Palette.danger,
                    borderColor = null,
                    textColor = Color(0xFF2A0708),
                    onClick = onConfirm
                )
            }
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    modifier: Modifier = Modifier,
    background: Color,
    borderColor: Color?,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .then(
                if (borderColor != null) Modifier.border(BorderStroke(1.dp, borderColor), RoundedCornerShape(12.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor)
    }
}

/** 设置：内容待定，先只有"关于 / 许可"，其余留占位 */
@Composable
private fun SettingsSheet(onDismiss: () -> Unit, onAbout: () -> Unit, onLicenses: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xCC04070A))
                .combinedClickable(onClick = onDismiss)
        ) {
            Box(Modifier.weight(1f).fillMaxWidth())
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color(0xFF141B21))
                    .border(
                        BorderStroke(1.dp, Color(0x14FFFFFF)),
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x33FFFFFF))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "设置",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Palette.text,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(6.dp))
                SheetRow("关于阅图", "版本 ${BuildConfig.VERSION_NAME}", onAbout)
                SheetRow("开源许可", "GPL-3.0 / LibreDWG / androidx", onLicenses)
                SheetRow("更多设置项", "待定，等你定条目再加", null)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun InfoDialog(title: String, lines: List<String>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161C21))
                .border(BorderStroke(1.dp, Color(0x14FFFFFF)), RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            Spacer(Modifier.height(12.dp))
            lines.forEach { line ->
                Text(line, fontSize = 12.5.sp, color = Color(0xFF95A2AA), lineHeight = 19.sp)
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(10.dp))
            DialogButton(
                text = "知道了",
                modifier = Modifier.fillMaxWidth(),
                background = Color.Transparent,
                borderColor = Color(0x29FFFFFF),
                textColor = Color(0xFFC7D3D9),
                onClick = onDismiss
            )
        }
    }
}
