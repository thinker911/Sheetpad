package com.sheetpad.app.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sheetpad.app.R
import com.sheetpad.app.ui.CircleButton
import com.sheetpad.app.ui.Palette

data class ViewerAction(
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * 三个查看界面共用的外壳：左上返回、文件名、右侧若干文字操作，下面是画布。
 * 深色底、没有多余的标题栏装饰 —— 看图纸时屏幕边缘越安静越好。
 */
@Composable
fun ViewerScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: List<ViewerAction> = emptyList(),
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.bg)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleButton(onClick = onBack, size = 40.dp) {
                Icon(
                    painterResource(R.drawable.ic_back),
                    contentDescription = "返回",
                    tint = Palette.text,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(subtitle, fontSize = 11.sp, color = Palette.sub, maxLines = 1)
                }
            }
            actions.forEach { action ->
                Text(
                    text = action.label,
                    fontSize = 13.sp,
                    color = if (action.enabled) Palette.teal else Palette.sub,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = action.enabled, onClick = action.onClick)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        if (bottomBar != null) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding()) { bottomBar() }
        }
    }
}

/** 覆盖在画布上的居中提示 */
@Composable
fun Veil(text: String, spinner: Boolean = true) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (spinner) {
            CircularProgressIndicator(color = Palette.teal, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(14.dp))
        }
        Text(text, fontSize = 13.sp, color = Palette.sub, textAlign = TextAlign.Center)
    }
}

@Composable
fun ErrorPane(message: String, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("打不开这个文件", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        Spacer(Modifier.height(12.dp))
        Text(
            message,
            fontSize = 12.5.sp,
            color = Palette.sub,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(BorderStroke(1.dp, Color(0x29FFFFFF)), RoundedCornerShape(12.dp))
                .clickable(onClick = onBack)
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text("返回", fontSize = 13.sp, color = Color(0xFFC7D3D9))
        }
    }
}
