package com.sheetpad.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.sheetpad.app.BuildConfig
import com.sheetpad.app.R
import com.sheetpad.app.data.FileKinds
import com.sheetpad.app.data.LibraryFile
import com.sheetpad.app.data.ShareActions
import com.sheetpad.app.data.ViewerPrefs
import com.sheetpad.app.data.label
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ROW_GAP = 10.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: HomeViewModel, onOpen: (LibraryFile) -> Unit) {

    var tab by remember { mutableStateOf(0) }            // 0 文件 / 1 收藏
    var filter by remember { mutableStateOf(0) }         // 全部 / CAD / PDF / ZIP
    var query by remember { mutableStateOf("") }
    var multi by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDelete by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // 0 关闭 / 1 右上角下拉（顶栏＋）/ 2 底部面板（空状态导入文件）
    var importMode by remember { mutableStateOf(0) }
    var showAbout by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val context = LocalContext.current

    // v1.1.12：下拉刷新。只重读库索引（不扫手机目录），转够 400ms 再收，避免一闪而过。
    var refreshing by remember { mutableStateOf(false) }
    val pullScope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()

    // v1.0.15：导入改走「本地文件」页自己扫描，系统选择器与 OpenDocumentsFiltered 不再使用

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
                onImport = { importMode = 1 }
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
              // v1.1.13：默认指示器是浮在内容上方的（会压在卡片上），换成自己做：
              // 内容按距离整体下移、裸图标落在让出的空隙正中、一直匀速自转。
              val gapPx = with(LocalDensity.current) { 72.dp.toPx() }
              val pullFraction =
                  if (refreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1f)
              // 下拉时跟手（snap），松手回落走 200ms 缓动，避免瞬移
              val gapAnim = remember { Animatable(0f) }
              LaunchedEffect(pullFraction) {
                  if (pullFraction >= gapAnim.value) {
                      gapAnim.snapTo(pullFraction)
                  } else {
                      gapAnim.animateTo(pullFraction, tween(200, easing = LinearOutSlowInEasing))
                  }
              }
              val pullOffset = (gapPx * gapAnim.value).roundToInt()
              val spin = rememberInfiniteTransition(label = "pull-spin").animateFloat(
                  initialValue = 0f,
                  targetValue = 360f,
                  animationSpec = infiniteRepeatable(
                      animation = tween(900, easing = LinearEasing),
                      repeatMode = RepeatMode.Restart
                  ),
                  label = "pull-spin-angle"
              ).value
              PullToRefreshBox(
                  isRefreshing = refreshing,
                  onRefresh = {
                      if (!refreshing) {
                          refreshing = true
                          pullScope.launch {
                              delay(400)
                              vm.refreshNow()
                              refreshing = false
                          }
                      }
                  },
                  modifier = Modifier.fillMaxSize(),
                  state = pullState,
                  indicator = {}
              ) {
              Box(Modifier.fillMaxSize().offset { IntOffset(0, pullOffset) }) {
                if (filtered.isEmpty()) {
                    EmptyState(
                        tab = tab,
                        hasFiles = vm.files.isNotEmpty(),
                        query = query.isNotBlank(),
                        onImport = { importMode = 2 }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        // v1.0.24：底部不再留 4dp，让最后一行铺到屏幕物理底边，手势条直接压在上面
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 4.dp,
                            end = 16.dp,
                            bottom = if (multi) 96.dp else 0.dp
                        ),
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
                                onToggleFavorite = { vm.toggleFavorite(file) },
                                cacheBadges = vm.cacheBadges[file.sha] ?: 0
                            )
                        }
                        // v1.0.24：尾部占位整条删掉（96dp → 8dp → 0）。
                        // 之前滚到底时最后一行下面总会漏出一条 Palette.bg 纯色（4dp contentPadding +
                        // Column 尾部 8dp Spacer），正好落在手势条区域，看着就是「底部没透明到底」。
                    }
                }

                if (vm.loading) {
                    CircularProgressIndicator(
                        color = Palette.accent,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
              }

              // 裸图标：无胶囊、无底色，停在下拉让出的空隙正中，转速固定 900ms/圈
              // v1.1.14：空隙真的高到能完整放下图标（18dp + 上下各 4dp 余量）才出现，
              // 之前一拉就冒头、还会贴着筛选条错位。
              val iconSizeDp = 18.dp
              val iconPx = with(LocalDensity.current) { iconSizeDp.toPx() }.roundToInt()
              val iconSlackPx = with(LocalDensity.current) { 4.dp.toPx() }.roundToInt()
              if (pullOffset >= iconPx + iconSlackPx * 2) {
                  Image(
                      painter = painterResource(R.drawable.ic_refresh),
                      contentDescription = null,
                      modifier = Modifier
                          .align(Alignment.TopCenter)
                          .offset { IntOffset(0, (pullOffset - iconPx) / 2) }
                          .size(iconSizeDp)
                          .rotate(spin),
                      colorFilter = ColorFilter.tint(Palette.accent)
                  )
              }
            }

            }
            // v1.0.24：这里原来还有 8dp Spacer，是最后一行到屏幕底之间那截底色的另一半，去掉
        }

        if (multi) {
            val shareCount = selected.size
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (shareCount > 0) Palette.accent else Palette.card)
                    .border(
                        BorderStroke(1.dp, Palette.accentLine),
                        RoundedCornerShape(26.dp)
                    )
                    .clickable(enabled = shareCount > 0) {
                        val files = vm.files
                            .filter { it.sha in selected }
                            .map(vm::fileOf)
                        ShareActions.shareFiles(context, files)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (shareCount > 0) "分享选中（$shareCount）" else "分享文件",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (shareCount > 0) Color(0xFF04222E) else Palette.accent
                )
            }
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
                        .background(Color(0xD9121A20))
                        .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = Palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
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
                    // v1.0.19：导入卡在下面时，消息胶囊上移，两块浮层不再叠在一起
                    .padding(bottom = if (vm.progress != null) 92.dp else 28.dp)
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

        // v1.0.15：导入不再弹"选 MIME → 系统选择器"，一律进「本地文件」页自己扫
        if (importMode != 0) {
            LocalFilesScreen(
                onDismiss = { importMode = 0 },
                onImport = { uris ->
                    importMode = 0
                    vm.import(uris)
                }
            )
        }

        if (showSettings) {
            SettingsSheet(
                cacheBytes = vm.cacheBytes,
                cacheCount = vm.cacheCount,
                nativeCacheBytes = vm.nativeCacheBytes,
                nativeCacheCount = vm.nativeCacheCount,
                webCacheBytes = vm.webCacheBytes,
                webCacheCount = vm.webCacheCount,
                tempCacheBytes = vm.tempCacheBytes,
                acexCacheBytes = vm.acexCacheBytes,
                acexCacheCount = vm.acexCacheCount,
                cacheLimitMb = vm.cacheLimitMb,
                onSetLimit = { vm.updateCacheLimit(it) },
                onClearCache = { vm.clearCache() },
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
                    "离线看图纸：DXF 与标准 DWG 走原生内核，复杂 DWG 可走 mlightcad，PDF 走系统引擎",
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
                    "mlightcad / three.js（MIT）",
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
                background = if (allSelected) Palette.accent else Palette.card,
                // v1.0.23：未全选也走主题色描边（55% 天青），深底上不再是看不见的白 7%
                borderColor = if (allSelected) null else Palette.accentLine
            ) {
                Icon(
                    painter = painterResource(if (allSelected) R.drawable.ic_check_none else R.drawable.ic_check_all),
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = if (allSelected) Color(0xFF062A25) else Palette.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
        } else {
            // v1.0.25：齿轮钮跟全选钮一套——天青描边 + 天青图标，不再是被压在深底上的白 7% / 灰白
            CircleButton(
                onClick = onSettings,
                modifier = Modifier.align(Alignment.CenterStart),
                borderColor = Palette.accentLine
            ) {
                Icon(
                    painterResource(R.drawable.ic_gear),
                    contentDescription = "设置",
                    tint = Palette.accent,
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
                            color = Palette.accent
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
                background = Palette.accent,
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
                .background(if (selected) Palette.accent else Color.Transparent)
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
                cursorBrush = SolidColor(Palette.accent),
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
private fun EmptyState(tab: Int, hasFiles: Boolean, query: Boolean, onImport: () -> Unit) {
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
                    "支持 DWG / DXF / PDF / ZIP",
                    fontSize = 12.sp,
                    color = Palette.sub,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Palette.accentSoft)
                        .border(BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(24.dp))
                        .clickable(onClick = onImport)
                        .padding(horizontal = 28.dp, vertical = 12.dp)
                ) {
                    Text("导入文件", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Palette.accent)
                }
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
    enabled: Boolean = true,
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
            .combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor)
    }
}

/**
 * 设置：缓存一组（上限 + 清理）+ 关于一组。
 * 缓存的占用每次打开面板都重算，删过文件 / 清过缓存后数字立刻对得上。
 */
/**
 * v1.0.25：设置面板从「贴底整宽弹层」改成「贴底、左对齐、屏宽一半」的小面板。
 * 右侧空白点一下就关；面板里不留任何解释文字，缓存那一行只有「缓存设置 ›」四个字，
 * 上限、占用、清理按钮全部挪进全屏的缓存设置页（CacheSettingsScreen）。
 */
@Composable
private fun SettingsSheet(
    cacheBytes: Long,
    cacheCount: Int,
    nativeCacheBytes: Long,
    nativeCacheCount: Int,
    webCacheBytes: Long,
    webCacheCount: Int,
    tempCacheBytes: Long,
    acexCacheBytes: Long,
    acexCacheCount: Int,
    cacheLimitMb: Int,
    onSetLimit: (Int) -> Unit,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit,
    onAbout: () -> Unit,
    onLicenses: () -> Unit
) {
    var showCache by remember { mutableStateOf(false) }
    var showViewer by remember { mutableStateOf(false) }
    val cacheText = formatSize(cacheBytes)

    Dialog(
        onDismissRequest = onDismiss,
        // v1.0.26：整页 edge-to-edge——内容铺到状态栏和导航栏底下，背景一路铺满
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            // 窗口自己不留底色、不加系统 dim，遮罩由页面自己画
            window.setDimAmount(0f)
            window.setBackgroundDrawable(null)
        }

        if (showCache) {
            CacheSettingsScreen(
                cacheBytes = cacheBytes,
                cacheText = cacheText,
                cacheCount = cacheCount,
                nativeCacheBytes = nativeCacheBytes,
                nativeCacheCount = nativeCacheCount,
                webCacheBytes = webCacheBytes,
                webCacheCount = webCacheCount,
                tempCacheBytes = tempCacheBytes,
                acexCacheBytes = acexCacheBytes,
                acexCacheCount = acexCacheCount,
                cacheLimitMb = cacheLimitMb,
                onSetLimit = onSetLimit,
                onClearCache = onClearCache,
                onBack = { showCache = false }
            )
        } else if (showViewer) {
            ViewerSettingsScreen(onBack = { showViewer = false })
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xCC04070A))
                    .combinedClickable(onClick = onDismiss)
            ) {
                // v1.0.26：整个左边半屏——宽 50%、从屏幕顶到底满高，不是高度随内容收缩的卡片
                Column(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(0.5f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
                        .background(Color(0xFF141B21))
                        .border(
                            BorderStroke(1.dp, Color(0x14FFFFFF)),
                            RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
                        )
                        .combinedClickable(onClick = {})
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // v1.2.16：上半（标题 + 缓存设置 + 查看设置）照旧可滚动，
                    // 「关于」整块从滚动区取出，钉在面板底部，字号与行距各缩一档。
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                    ) {
                        Text(
                            "设置",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Palette.text,
                            modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
                        )
                        Spacer(Modifier.height(8.dp))

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(onClick = { showCache = true })
                                .padding(start = 12.dp, end = 10.dp, top = 13.dp, bottom = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("缓存设置", fontSize = 15.sp, color = Palette.text)
                            ChevronRight(color = Palette.sub)
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(onClick = { showViewer = true })
                                .padding(start = 12.dp, end = 10.dp, top = 13.dp, bottom = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("查看设置", fontSize = 15.sp, color = Palette.text)
                            ChevronRight(color = Palette.sub)
                        }
                    }

                    // —— 底部「关于」块：不再跟随内容流，始终贴在面板底边 ——
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                    ) {
                        Text(
                            "关于",
                            fontSize = 10.5.sp,
                            color = Palette.sub,
                            modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                        )
                        SheetRow(
                            "关于阅图",
                            "版本 ${BuildConfig.VERSION_NAME}",
                            onAbout,
                            compact = true
                        )
                        SheetRow(
                            "开源许可",
                            "GPL-3.0 / LibreDWG / androidx",
                            onLicenses,
                            compact = true
                        )
                    }
                }
            }
        }
    }
}

/** 20dp 的右向 chevron：用几何中线画，跟左侧文字在垂直中点上对齐（不是字形的基线） */
@Composable
private fun ChevronRight(color: Color, size: Dp = 20.dp) {
    Box(
        Modifier
            .size(size)
            .drawBehind {
                val w = this.size.width
                val h = this.size.height
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.38f, h * 0.28f)
                    lineTo(w * 0.64f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.72f)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = w * 0.095f,
                        cap = StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
    )
}

/**
 * v1.0.25：全屏缓存设置页。设置面板里那行「缓存设置」点进来就是这里，
 * 上限、占用、清理按钮和「超出后按最后打开时间清理」这句说明全在这页。
 */
@Composable
private fun CacheSettingsScreen(
    cacheBytes: Long,
    cacheText: String,
    cacheCount: Int,
    nativeCacheBytes: Long,
    nativeCacheCount: Int,
    webCacheBytes: Long,
    webCacheCount: Int,
    tempCacheBytes: Long,
    acexCacheBytes: Long,
    acexCacheCount: Int,
    cacheLimitMb: Int,
    onSetLimit: (Int) -> Unit,
    onClearCache: () -> Unit,
    onBack: () -> Unit
) {
    var editLimit by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val hasCache = cacheBytes > 0L || cacheCount > 0
    val nativeText = formatSize(nativeCacheBytes)
    val webText = formatSize(webCacheBytes)
    val tempText = formatSize(tempCacheBytes)
    val acexText = formatSize(acexCacheBytes)

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.bg)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "返回",
                    tint = Palette.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text("缓存设置", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        }

        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Spacer(Modifier.height(6.dp))
            CacheModeCard()
            Spacer(Modifier.height(10.dp))
            OpenPreferenceCard()
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.card)
                    .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(12.dp))
                    .combinedClickable { editLimit = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("原生模型上限", fontSize = 15.sp, color = Palette.text)
                    Spacer(Modifier.height(3.dp))
                    Text("超出后按最后打开时间清理；Web 转换缓存单独保留最近 20 份", fontSize = 12.sp, color = Palette.sub)
                }
                Text("$cacheLimitMb M", fontSize = 14.sp, color = Palette.accent)
            }

            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.card)
                    .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("清理缓存", fontSize = 15.sp, color = Palette.text)
                    Spacer(Modifier.height(4.dp))
                    Text("总占用 $cacheText · $cacheCount 份解析/转换缓存", fontSize = 12.sp, color = Palette.sub)
                    Spacer(Modifier.height(2.dp))
                    Text("原生模型 $nativeText · $nativeCacheCount 张", fontSize = 11.sp, color = Palette.sub)
                    Text("Web 转换 $webText · $webCacheCount 张", fontSize = 11.sp, color = Palette.sub)
                    Text("极速包 $acexText · $acexCacheCount 个", fontSize = 11.sp, color = Palette.sub)
                    if (tempCacheBytes > 0L) {
                        Text("临时打开文件 $tempText", fontSize = 11.sp, color = Palette.sub)
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Palette.accentSoft)
                        .combinedClickable(enabled = hasCache) { confirmClear = true }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        "清理",
                        fontSize = 12.5.sp,
                        color = if (hasCache) Palette.accent else Palette.sub
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (editLimit) {
        CacheLimitDialog(
            current = cacheLimitMb,
            onCancel = { editLimit = false },
            onConfirm = { editLimit = false; onSetLimit(it) }
        )
    }
    if (confirmClear) {
        val detail = buildString {
            append("将删除总占用 $cacheText 的缓存：原生模型 $nativeText、Web 转换 $webText、极速包 $acexText")
            if (tempCacheBytes > 0L) append("、临时文件 $tempText")
            append("。下次打开需要重新解析、转换或生成极速包，图纸本身不会被删除。")
        }
        CacheClearDialog(
            text = detail,
            onCancel = { confirmClear = false },
            onConfirm = { confirmClear = false; onClearCache() }
        )
    }
}

/**
 * v1.0.35：DWG 查看引擎选择。
 * Web 内核用于天正代理对象/复杂块参照图纸；原生内核保留给标准 DWG 与全部 DXF。
 */
@Composable
private fun ViewerSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var engine by remember { mutableStateOf(ViewerPrefs.dwgEngine(context)) }
    var renderWorker by remember { mutableStateOf(ViewerPrefs.webRenderWorkerExperimental(context)) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.bg)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "返回",
                    tint = Palette.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text("查看设置", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        }

        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            ViewerEngineCard(
                title = "Web 内核",
                desc = "复杂天正图纸、布局切换与测量",
                iconRes = R.drawable.ic_sp_layers_doc,
                iconTint = Color(0xFFE7B36A),
                iconBg = Color(0x21E7B36A),
                selected = engine == ViewerPrefs.ENGINE_WEB,
                onClick = {
                    ViewerPrefs.setDwgEngine(context, ViewerPrefs.ENGINE_WEB)
                    engine = ViewerPrefs.ENGINE_WEB
                }
            )
            Spacer(Modifier.height(10.dp))
            ViewerEngineCard(
                title = "原生内核",
                desc = "标准 DWG 打开更快，DXF 始终使用该内核",
                iconRes = R.drawable.ic_sp_chip,
                iconTint = Color(0xFF5FD39A),
                iconBg = Color(0x215FD39A),
                selected = engine == ViewerPrefs.ENGINE_NATIVE,
                onClick = {
                    ViewerPrefs.setDwgEngine(context, ViewerPrefs.ENGINE_NATIVE)
                    engine = ViewerPrefs.ENGINE_NATIVE
                }
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.card)
                    .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("渲染加速实验", fontSize = 15.sp, color = Palette.text)
                    Spacer(Modifier.height(3.dp))
                    Text("缩放卡顿时可尝试后台绘制，异常时关闭即可", fontSize = 12.sp, color = Palette.sub)
                }
                Switch(
                    checked = renderWorker,
                    onCheckedChange = { enabled ->
                        renderWorker = enabled
                        ViewerPrefs.setWebRenderWorkerExperimental(context, enabled)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            // v1.2.13：「全量极速缓存实验」开关移除，职能并入缓存设置的
            // 自动/手动默认缓存模式；仅对从旧开关迁移过来的用户显示一次去向说明。
            if (ViewerPrefs.acexFullMigratedToManual(context)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x175FD39A))
                        .border(
                            BorderStroke(1.dp, Color(0x4D5FD39A)),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        "「全量极速缓存实验」已移至 缓存设置 → 默认缓存模式：当前为手动极速包，对所有大小生效。",
                        fontSize = 12.sp,
                        color = Color(0xFFA9D8C2),
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            // v1.2.07：CAD 缩放倍速，三种看图页（Web / 极速包 / 原生）统一读这一项。
            CadZoomSpeedRow(
                value = ViewerPrefs.cadZoomSpeed(context),
                onCommit = { ViewerPrefs.setCadZoomSpeed(context, it) }
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "切换后重新打开图纸生效。",
                fontSize = 12.sp,
                color = Palette.sub,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 数字格式化：0.7 -> "0.7"，1.0 -> "1"，0.25 -> "0.25" */
private fun formatZoom(v: Float): String =
    if (v % 1f == 0f) v.toInt().toString() else v.toString().trimEnd('0').trimEnd('.')

/**
 * v1.2.07 「CAD 缩放设置」：可填 0.1～5，默认 0.7。
 * 输入过程中的中间态（"0."、""）不写盘；失焦或确认时按范围收起并回写显示。
 */
@Composable
private fun CadZoomSpeedRow(value: Float, onCommit: (Float) -> Unit) {
    var text by remember { mutableStateOf(formatZoom(value)) }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    fun commit(raw: String) {
        val v = raw.toFloatOrNull()
        val fixed = if (v == null || v.isNaN()) {
            ViewerPrefs.CAD_ZOOM_DEFAULT
        } else {
            v.coerceIn(ViewerPrefs.CAD_ZOOM_MIN, ViewerPrefs.CAD_ZOOM_MAX)
        }
        onCommit(fixed)
        text = formatZoom(fixed)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.card)
            .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("CAD 缩放设置", fontSize = 15.sp, color = Palette.text)
            Spacer(Modifier.height(3.dp))
            Text(
                "双指缩放倍速，可填 0.1～5，默认 0.7；所有图纸查看页都生效",
                fontSize = 12.sp,
                color = Palette.sub
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier
                .width(76.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Palette.bg)
                .border(
                    BorderStroke(1.dp, if (focused) Palette.accentLine else Palette.line),
                    RoundedCornerShape(9.dp)
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }.take(5)
                    text = filtered
                    filtered.toFloatOrNull()?.let { v ->
                        if (v >= ViewerPrefs.CAD_ZOOM_MIN && v <= ViewerPrefs.CAD_ZOOM_MAX) {
                            onCommit(v)
                        }
                    }
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = Palette.accent,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(Palette.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commit(text)
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { state ->
                        focused = state.isFocused
                        if (!state.isFocused) commit(text)
                    }
            )
            Text("×", fontSize = 11.sp, color = Palette.sub)
        }
    }
}

@Composable
private fun ViewerEngineCard(
    title: String,
    desc: String,
    iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.card)
            .border(
                BorderStroke(1.dp, if (selected) Palette.accent else Palette.line),
                RoundedCornerShape(12.dp)
            )
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = Palette.text)
            Spacer(Modifier.height(3.dp))
            Text(desc, fontSize = 12.sp, color = Palette.sub)
        }
        if (selected) {
            Text("当前", fontSize = 12.5.sp, color = Palette.accent)
        }
    }
}

/**
 * v1.2.13：缓存设置顶部「默认缓存模式」卡。
 *
 * 自动：一个 Web 转换 / 极速包大小分界（默认 8MB），原生模型按格式与引擎路由、不参与大小分段；
 * 手动：极速包 / Web / 原生三选一作为首选固化轨道。这里只决定“主动固化策略”，
 * 不删除已有缓存命中，也不关闭 DXF/天正/生成失败的解析兜底。
 */
@Composable
private fun CacheModeCard() {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(ViewerPrefs.cacheMode(context)) }
    var manualKind by remember { mutableStateOf(ViewerPrefs.manualCacheKind(context)) }
    var threshold by remember { mutableStateOf(ViewerPrefs.acexSizeThresholdMb(context)) }
    var editThreshold by remember { mutableStateOf(false) }
    val auto = mode == ViewerPrefs.CACHE_MODE_AUTO

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.card)
            .border(BorderStroke(1.dp, Palette.accentLine.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text("默认缓存模式", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            if (auto) "自动按文件大小与打开情况选择首选缓存；已有缓存仍直接命中，失败自动兜底。"
            else "手动时所有 CAD 文件优先使用指定缓存；格式不支持或生成失败仍按原链路兜底。",
            fontSize = 12.sp,
            color = Palette.sub,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(12.dp))

        // 自动 / 手动 分段。
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(Palette.bg)
                .border(BorderStroke(1.dp, Palette.line), RoundedCornerShape(11.dp))
                .padding(3.dp)
        ) {
            CacheSegment("自动", auto, Modifier.weight(1f)) {
                ViewerPrefs.setCacheMode(context, ViewerPrefs.CACHE_MODE_AUTO)
                mode = ViewerPrefs.CACHE_MODE_AUTO
            }
            CacheSegment("手动", !auto, Modifier.weight(1f)) {
                ViewerPrefs.setCacheMode(context, ViewerPrefs.CACHE_MODE_MANUAL)
                mode = ViewerPrefs.CACHE_MODE_MANUAL
            }
        }

        if (auto) {
            CacheSectionLabel("按大小首选", "点数值改分界")
            CacheIconKindRow(
                R.drawable.ic_sp_layers_doc, Color(0xFFE7B36A),
                "Web 转换缓存", "复杂天正 / 首次 DWG 转换结果"
            ) {
                CacheRangeTag("0–$threshold MB")
            }
            CacheIconKindRow(
                R.drawable.ic_sp_bolt, Color(0xFF1FA8E4),
                "极速包 ACEX", "预渲染画面，二次打开最快"
            ) {
                CacheRangeTag("≥$threshold MB", editing = true, onClick = { editThreshold = true })
            }

            CacheSectionLabel("按格式 / 引擎固定", "不参与大小分段")
            CacheIconKindRow(
                R.drawable.ic_sp_chip, Color(0xFF5FD39A),
                "原生模型缓存", "DXF 始终走原生；DWG 按查看引擎与天正路由"
            ) {
                CacheFixedTag("格式路由")
            }

            CacheSectionLabel("手动默认模式", "自动时不可选")
            Column(Modifier.alpha(0.35f)) {
                CacheRadioRow("极速包 ACEX", null, manualKind == ViewerPrefs.CACHE_KIND_ACEX)
                CacheRadioRow("Web 转换缓存", null, manualKind == ViewerPrefs.CACHE_KIND_WEB)
                CacheRadioRow("原生模型缓存", null, manualKind == ViewerPrefs.CACHE_KIND_NATIVE)
            }
        } else {
            CacheSectionLabel("大小分界", "手动时不可设")
            Column(Modifier.alpha(0.35f)) {
                CacheIconKindRow(
                    R.drawable.ic_sp_layers_doc, Color(0xFFE7B36A),
                    "Web 转换缓存", null
                ) { CacheRangeTag("0–$threshold MB") }
                CacheIconKindRow(
                    R.drawable.ic_sp_bolt, Color(0xFF1FA8E4),
                    "极速包 ACEX", null
                ) { CacheRangeTag("≥$threshold MB") }
                CacheIconKindRow(
                    R.drawable.ic_sp_chip, Color(0xFF5FD39A),
                    "原生模型缓存", null
                ) { CacheFixedTag("格式路由") }
            }

            CacheSectionLabel("默认缓存模式", "所有 CAD 首选")
            CacheRadioRow(
                "极速包 ACEX", "空闲后预渲染，二次打开最快，占用最大",
                manualKind == ViewerPrefs.CACHE_KIND_ACEX
            ) {
                ViewerPrefs.setManualCacheKind(context, ViewerPrefs.CACHE_KIND_ACEX)
                manualKind = ViewerPrefs.CACHE_KIND_ACEX
            }
            CacheRadioRow(
                "Web 转换缓存", "保留 DWG→DXF 转换结果，适合复杂天正图",
                manualKind == ViewerPrefs.CACHE_KIND_WEB
            ) {
                ViewerPrefs.setManualCacheKind(context, ViewerPrefs.CACHE_KIND_WEB)
                manualKind = ViewerPrefs.CACHE_KIND_WEB
            }
            CacheRadioRow(
                "原生模型缓存", "解析二进制，体积小；DXF 始终走该内核",
                manualKind == ViewerPrefs.CACHE_KIND_NATIVE
            ) {
                ViewerPrefs.setManualCacheKind(context, ViewerPrefs.CACHE_KIND_NATIVE)
                manualKind = ViewerPrefs.CACHE_KIND_NATIVE
            }

            Text(
                "已有其它缓存仍可在看图页切换命中；DXF、天正代理对象、极速包生成失败等按现有链路兜底。",
                fontSize = 11.sp,
                color = Palette.sub,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (editThreshold) {
        CacheThresholdDialog(
            current = threshold,
            onCancel = { editThreshold = false },
            onConfirm = {
                ViewerPrefs.setAcexSizeThresholdMb(context, it)
                threshold = it
                editThreshold = false
            }
        )
    }
}

/**
 * v1.2.33：打开图纸时的首选生成/渲染策略。
 *
 * v1.2.37 起：只要本地已存在极速包，从列表进入一律默认命中闪电快照，本开关不再拦截。
 * 它只在“还没有极速包”时决定是先走完整 Web 实时渲染，还是解析后自动后台固化闪电包；
 * 看图页缓存菜单仍可一次性切到完整 Web 或手动重建，已生成的包不会被删除。
 */
@Composable
private fun OpenPreferenceCard() {
    val context = LocalContext.current
    var fullWebFirst by remember { mutableStateOf(ViewerPrefs.openFullWebFirst(context)) }
    var rememberedCount by remember {
        mutableStateOf(ViewerPrefs.rememberedFullWebCount(context))
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.card)
            .border(BorderStroke(1.dp, Palette.accentLine.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text("打开图纸时", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            "已有闪电缓存的图纸进入时一律秒开；下面只影响还没生成闪电包的新图。看图页菜单可临时切换或重建。",
            fontSize = 12.sp,
            color = Palette.sub,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        CacheRadioRow(
            "闪电缓存优先",
            "有极速包直接秒开、滑动流畅；新图解析后在后台自动生成缓存",
            !fullWebFirst
        ) {
            ViewerPrefs.setOpenFullWebFirst(context, false)
            fullWebFirst = false
        }
        CacheRadioRow(
            "完整显示优先",
            "仅对尚无极速包的图纸生效：先用 Web 完整渲染且不自动生成闪电包；已有极速包仍默认秒开",
            fullWebFirst
        ) {
            ViewerPrefs.setOpenFullWebFirst(context, true)
            fullWebFirst = true
        }

        if (rememberedCount > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "已对 $rememberedCount 张图纸记住完整渲染（仅无闪电包时生效）· 点此清除",
                fontSize = 11.sp,
                color = Palette.accent,
                lineHeight = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        ViewerPrefs.clearRememberedFullWeb(context)
                        rememberedCount = 0
                    }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun CacheSegment(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .then(
                if (selected) Modifier
                    .background(Palette.accentSoft)
                    .border(BorderStroke(1.dp, Palette.accentLine), RoundedCornerShape(9.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Palette.accentText else Palette.sub
        )
    }
}

@Composable
private fun CacheSectionLabel(text: String, hint: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB7C2C8))
        if (hint != null) Text(hint, fontSize = 10.5.sp, color = Color(0xFF5F6D75))
    }
}

@Composable
private fun CacheIconKindRow(
    iconRes: Int,
    tint: Color,
    name: String,
    desc: String?,
    trailing: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            if (desc != null) {
                Text(desc, fontSize = 10.5.sp, color = Palette.sub, lineHeight = 14.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun CacheRangeTag(text: String, editing: Boolean = false, onClick: (() -> Unit)? = null) {
    val mod = Modifier
        .clip(RoundedCornerShape(9.dp))
        .background(Palette.bg)
        .border(
            BorderStroke(1.dp, if (editing) Palette.accent else Color(0x1AFFFFFF)),
            RoundedCornerShape(9.dp)
        )
        .padding(horizontal = 9.dp, vertical = 7.dp)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Box(mod) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.accentText)
    }
}

@Composable
private fun CacheFixedTag(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0x0DFFFFFF))
            .border(BorderStroke(1.dp, Color(0x17FFFFFF)), RoundedCornerShape(9.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9AA7AF))
    }
}

@Composable
private fun CacheRadioRow(
    name: String,
    desc: String?,
    selected: Boolean,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(19.dp)
                .border(
                    BorderStroke(1.8.dp, if (selected) Palette.accent else Color(0xFF5F6D75)),
                    RoundedCornerShape(50)
                )
                .then(
                    if (selected) Modifier.background(Palette.accent, RoundedCornerShape(50))
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Palette.accentText else Palette.text
            )
            if (desc != null) {
                Text(desc, fontSize = 10.5.sp, color = Palette.sub, lineHeight = 14.sp)
            }
        }
    }
}

/** 自动模式 Web / 极速包分界 MB 输入：1～512，非法回退由确定按钮拦截。 */
@Composable
private fun CacheThresholdDialog(current: Int, onCancel: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    val min = ViewerPrefs.ACEX_SIZE_THRESHOLD_MIN_MB
    val max = ViewerPrefs.ACEX_SIZE_THRESHOLD_MAX_MB
    val value = text.toIntOrNull()
    val valid = value != null && value in min..max

    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161B22))
                .border(BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Web / 极速包分界", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            Spacer(Modifier.height(8.dp))
            Text(
                "小于该值首选 Web 转换缓存，大于等于该值首选极速包。\n可填 $min～$max MB；二次打开、慢首帧等智能固化仍生效。",
                fontSize = 12.5.sp,
                color = Color(0xFF8A97A3),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.bg)
                    .border(
                        BorderStroke(1.dp, if (text.isEmpty() || valid) Palette.accentLine else Palette.danger),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 22.sp, color = Palette.text),
                    cursorBrush = SolidColor(Palette.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text("MB", fontSize = 13.sp, color = Palette.sub)
            }
            if (!valid && text.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "请填 $min～$max 之间的数字",
                    fontSize = 11.5.sp,
                    color = Palette.danger,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(
                    text = "取消",
                    modifier = Modifier.weight(1f),
                    background = Color.Transparent,
                    borderColor = Color(0x29FFFFFF),
                    textColor = Color(0xFFC7D3D9),
                    onClick = onCancel
                )
                DialogButton(
                    text = "确定",
                    modifier = Modifier.weight(1f),
                    background = if (valid) Palette.accent else Color(0x241FA8E4),
                    borderColor = Color.Transparent,
                    textColor = if (valid) Color(0xFF062A25) else Palette.sub,
                    enabled = valid,
                    onClick = { value?.let(onConfirm) }
                )
            }
        }
    }
}

/** 缓存上限：直接填数字，单位 M 固定在右侧 */
@Composable
private fun CacheLimitDialog(current: Int, onCancel: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    val min = 64
    val max = 8192
    val value = text.toIntOrNull()
    val valid = value != null && value in min..max

    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161B22))
                .border(BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("缓存上限", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            Spacer(Modifier.height(8.dp))
            Text(
                "按 M 填写，超出后自动清理最久没打开的图纸缓存。\n可填 $min～$max",
                fontSize = 12.5.sp,
                color = Color(0xFF8A97A3),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.bg)
                    .border(
                        BorderStroke(1.dp, if (text.isEmpty() || valid) Palette.accentLine else Palette.danger),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(5) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 22.sp, color = Palette.text),
                    cursorBrush = SolidColor(Palette.accent),
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.weight(1f)
                )
                Text("M", fontSize = 13.sp, color = Palette.sub)
            }
            if (!valid && text.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "请填 $min～$max 之间的数字",
                    fontSize = 11.5.sp,
                    color = Palette.danger,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(
                    text = "取消",
                    modifier = Modifier.weight(1f),
                    background = Color.Transparent,
                    borderColor = Color(0x29FFFFFF),
                    textColor = Color(0xFFC7D3D9),
                    onClick = onCancel
                )
                DialogButton(
                    text = "确定",
                    modifier = Modifier.weight(1f),
                    background = if (valid) Palette.accent else Color(0x241FA8E4),
                    borderColor = Color.Transparent,
                    textColor = if (valid) Color(0xFF062A25) else Palette.sub,
                    enabled = valid,
                    onClick = { value?.let(onConfirm) }
                )
            }
        }
    }
}

/** 清缓存二次确认：确认按钮红色 */
@Composable
private fun CacheClearDialog(text: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161B22))
                .border(BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("清理缓存", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            Spacer(Modifier.height(10.dp))
            Text(
                text,
                fontSize = 12.5.sp,
                color = Color(0xFF8A97A3),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(
                    text = "取消",
                    modifier = Modifier.weight(1f),
                    background = Color.Transparent,
                    borderColor = Color(0x29FFFFFF),
                    textColor = Color(0xFFC7D3D9),
                    onClick = onCancel
                )
                DialogButton(
                    text = "确定",
                    modifier = Modifier.weight(1f),
                    background = Palette.danger,
                    borderColor = Color.Transparent,
                    textColor = Color.White,
                    onClick = onConfirm
                )
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    return if (mb < 100) String.format("%.1f MB", mb) else String.format("%.0f MB", mb)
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
