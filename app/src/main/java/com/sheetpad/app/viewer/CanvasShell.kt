package com.sheetpad.app.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sheetpad.app.R
import com.sheetpad.app.ui.CircleButton
import com.sheetpad.app.ui.Palette

/** 画布浮钮/工具条的底与描边：深色半透明 + 1px 白 10%，三处共用 */
val SHELL_CHIP_BG = Color(0xEB0F1618)
val SHELL_CHIP_LINE = Color(0x1AFFFFFF)

data class ViewerAction(
    val label: String,
    val enabled: Boolean = true,
    val iconRes: Int? = null,
    val onClick: () -> Unit
)

/**
 * 画布壳：整屏只放内容，顶上两个浮动圆钮（左返回 / 右「⋯」），底下一条 2dp 进度。
 *
 * 为什么不再用标题栏：图纸查看要的是"满屏都是图"，文件名和图形数属于看之前看一眼就够的
 * 信息，塞进「⋯」里就好，屏幕边缘越安静越不抢视线。
 */
@Composable
fun CanvasShell(
    onBack: () -> Unit,
    actions: List<ViewerAction> = emptyList(),
    onSwitchEngine: (() -> Unit)? = null,
    progress: Float? = null,
    progressLabel: String? = null,
    // v1.2.06：返回按钮右侧的附加控件槽位（缓存方式入口）；为空时布局与旧版完全一致。
    leftLeading: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B1013))) {
        content()

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // v1.0.11：浮钮换成与底部工具条同一套深色胶囊底 + 天青图标
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircleButton(
                    onClick = onBack,
                    size = 42.dp,
                    background = SHELL_CHIP_BG,
                    borderColor = SHELL_CHIP_LINE
                ) {
                    Icon(
                        painterResource(R.drawable.ic_back),
                        contentDescription = "返回",
                        tint = Palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                leftLeading?.invoke()
            }

            if (onSwitchEngine != null || actions.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onSwitchEngine != null) {
                        CircleButton(
                            onClick = onSwitchEngine,
                            size = 42.dp,
                            background = SHELL_CHIP_BG,
                            borderColor = SHELL_CHIP_LINE
                        ) {
                            // v1.2.02：当前是原生内核，按钮显示芯片（绿）；点击切到 Web。
                            Icon(
                                painterResource(R.drawable.ic_sp_chip),
                                contentDescription = "切换到 Web 内核",
                                tint = Color(0xFF5FD39A),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (actions.isNotEmpty()) {
                        Box {
                            CircleButton(
                                onClick = { menuOpen = true },
                                size = 42.dp,
                                background = if (menuOpen) Color(0xF21B3A48) else SHELL_CHIP_BG,
                                borderColor = if (menuOpen) Palette.accentLine else SHELL_CHIP_LINE
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_more),
                                    contentDescription = "更多",
                                    tint = Palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                modifier = Modifier
                                    .width(168.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFA10161B))
                                    .border(BorderStroke(1.dp, Color(0x1AFFFFFF)), RoundedCornerShape(12.dp))
                            ) {
                                actions.forEach { action ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                action.label,
                                                fontSize = 13.5.sp,
                                                color = if (action.enabled) Palette.text else Palette.sub
                                            )
                                        },
                                        leadingIcon = action.iconRes?.let { res ->
                                            {
                                                Icon(
                                                    painterResource(res),
                                                    contentDescription = null,
                                                    tint = if (action.enabled) Palette.accent else Palette.sub,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        enabled = action.enabled,
                                        onClick = {
                                            menuOpen = false
                                            action.onClick()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (bottomBar != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                bottomBar()
            }
        }

        if (progress != null && progress < 1f) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                if (progressLabel != null) {
                    Text(
                        progressLabel,
                        fontSize = 11.sp,
                        color = Palette.sub,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 8.dp)
                    )
                }
                val barModifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                if (progress < 0f) {
                    // -1f = 不确定进度（DWG 转换阶段拿不到百分比，让它自己动，别让人以为卡死）
                    LinearProgressIndicator(
                        modifier = barModifier,
                        color = Palette.accent,
                        trackColor = Color(0x14FFFFFF)
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = barModifier,
                        color = Palette.accent,
                        trackColor = Color(0x14FFFFFF)
                    )
                }
                Spacer(Modifier.height(0.dp))
            }
        }
    }
}
