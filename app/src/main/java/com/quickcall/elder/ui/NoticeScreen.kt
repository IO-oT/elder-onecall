package com.quickcall.elder.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickcall.elder.R

private const val SUMMARY =
    "· 个人作品，与腾讯 / 微信官方无关\n" +
        "· 通过无障碍模拟点击微信，微信号存在被限制功能或封禁的风险\n" +
        "· 仅限本人或已授权的家人使用，禁止任何商业用途\n" +
        "· 纯本地运行：不联网、不上传联系人，数据只保存在本机\n" +
        "· 软件按「现状」提供，不保证可用，使用风险由使用者自行承担"

private const val NOTICE_CLIP =
    "一键视频（elder-onecall）\n" +
        "授权协议：PolyForm Noncommercial License 1.0.0（禁止商业使用）\n" +
        "Copyright (c) 2026 IO-oT\n" +
        "源码地址：https://github.com/IO-oT/elder-onecall"

/**
 * 使用须知与免责声明。
 * [firstRun] 为 true 时为首次启动的同意页：必须同意才能进入，拒绝则退出 App；
 * 为 false 时作为设置页里的阅读页，点「返回」关闭。
 */
@Composable
fun NoticeScreen(
    firstRun: Boolean,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val fullText = remember {
        runCatching {
            ctx.resources.openRawResource(R.raw.disclaimer).bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!firstRun) {
                TextButton(onClick = onAgree) { Text("返回", fontSize = 16.sp) }
            }
            Text(
                text = "使用须知与免责声明",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item {
                Text(
                    text = if (firstRun) {
                        "使用前请先阅读以下要点，由帮老人安装设置的家人确认。点「我已阅读并同意」即表示你已理解并接受全部条款。"
                    } else {
                        "以下是使用本软件前需要了解的风险与条款。"
                    },
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "要点",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = SUMMARY,
                            fontSize = 14.sp,
                            lineHeight = 23.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "完整免责声明",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = fullText,
                                fontSize = 13.sp,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                        } else {
                            Spacer(Modifier.height(4.dp))
                        }
                        FilledTonalButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(if (expanded) "收起完整免责声明" else "展开完整免责声明", fontSize = 15.sp)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "授权协议与源码",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "授权协议：PolyForm Noncommercial License 1.0.0（禁止商业使用）\n" +
                                "Copyright (c) 2026 IO-oT\n" +
                                "源码地址：https://github.com/IO-oT/elder-onecall",
                            fontSize = 13.sp,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("一键视频 协议与源码", NOTICE_CLIP))
                                Toast.makeText(ctx, "已复制协议与源码地址", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("复制协议与源码地址", fontSize = 15.sp)
                        }
                    }
                }
            }
        }

        if (firstRun) {
            Button(
                onClick = onAgree,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("我已阅读并同意", fontSize = 17.sp)
            }
            TextButton(
                onClick = onDecline,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
            ) {
                Text("不同意并退出", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Button(
                onClick = onAgree,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(bottom = 0.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("返回设置", fontSize = 17.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
