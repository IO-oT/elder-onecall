package com.quickcall.elder.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickcall.elder.util.DeviceInfo
import com.quickcall.elder.util.PermStatus

@Composable
fun PermissionsScreen(
    perms: PermStatus,
    onBack: () -> Unit,
    onOpenLogs: (() -> Unit)? = null,
    onOpenNotice: () -> Unit,
) {
    val ctx = LocalContext.current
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
            TextButton(onClick = onBack) { Text("返回", fontSize = 16.sp) }
            Text(
                text = "设置",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Text(
                    text = "本机：${DeviceInfo.systemLine()}。下面几项只需设置一次，装好后由家人帮忙打开。",
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                PermRow(
                    title = "无障碍 ① 一键视频 · 代办呼叫",
                    desc = "必开。App 靠它替老人点击微信。\n" +
                        "开启路径：系统设置 → 无障碍 → 已下载的服务（有的系统叫「已安装的服务」）→ 一键视频 · 代办呼叫 → 打开。\n" +
                        "如果提示「受限制的设置」：先到 应用信息 → 一键视频 → 右上角 ⋮ → 允许受限制的设置，再回来打开。",
                    ok = perms.accessibility,
                    action = "去开启",
                    onClick = { openAccessibilitySettings(ctx) },
                )
            }

            item {
                PermRow(
                    title = "无障碍 ② 随选朗读 / Select to Speak",
                    desc = "必开，缺它不行。微信默认把界面藏起来不给无障碍服务看，只有同时开着「随选朗读」时微信才会把界面放出来，否则呼叫会卡在「正在打开通讯录…」。\n" +
                        "开启路径：就是上一步的同一个「无障碍」页面 → 已下载的服务 → 随选朗读（Google 的叫 Select to Speak）→ 打开。\n" +
                        "如果找不到这一项，说明这台手机没有自带，需要装 Google TalkBack 或换一台带该功能的机型。",
                    ok = perms.selectToSpeak,
                    action = "去开启",
                    onClick = { openAccessibilitySettings(ctx) },
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "当前已开启的无障碍服务",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = perms.enabledServices.joinToString("、").ifBlank { "（未检测到任何无障碍服务）" },
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                PermRow(
                    title = "通知",
                    desc = "用来显示呼叫进度和失败提醒。",
                    ok = perms.notifications,
                    action = "去开启",
                    onClick = {
                        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            ctx.startActivity(i)
                        } catch (e: Exception) {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                )
            }

            item {
                PermRow(
                    title = "电池优化白名单",
                    desc = "建议开。避免呼叫过程中被系统省电策略打断。",
                    ok = perms.battery,
                    action = "去开启",
                    onClick = { openBatterySettings(ctx) },
                )
            }

            item {
                PermRow(
                    title = "自启动 / 后台弹出界面",
                    desc = "建议开。让 App 能稳定拉起微信、失败时能弹回来提示。\n" +
                        "本机（${DeviceInfo.brandName()}）路径：${DeviceInfo.autoStartHint()}。\n" +
                        "点下面按钮会尝试直接跳到对应页面；跳不到时会打开本 App 的「应用信息」页，可从这里进权限设置。",
                    ok = null,
                    action = "去设置",
                    onClick = { openAutoStartSettings(ctx) },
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
                            text = "使用须知与免责声明",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "了解使用风险、授权协议（PolyForm Noncommercial 1.0.0，禁止商用）与源码地址。",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onOpenNotice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("查看使用须知", fontSize = 16.sp)
                        }
                    }
                }
            }

            if (onOpenLogs != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "调试日志（开发用）",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "查看呼叫失败时记录的界面结构，可分享单个文件或复制目录路径。",
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = onOpenLogs,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("打开日志目录", fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermRow(
    title: String,
    desc: String,
    ok: Boolean?,
    action: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (ok != null) {
                    Text(
                        text = if (ok) "已开启" else "未开启",
                        fontSize = 14.sp,
                        color = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = desc,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(action, fontSize = 16.sp)
            }
        }
    }
}

private fun openAccessibilitySettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        ctx.startActivity(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openBatterySettings(ctx: Context) {
    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${ctx.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(i)
    } catch (e: Exception) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

private fun openAutoStartSettings(ctx: Context) {
    // 各厂商的「自启动管理」页面没有标准 Intent，只能按已知组件名逐个尝试，能跳就跳
    val candidates = listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
        "com.meizu.safe" to "com.meizu.safe.security.SHOW_APPSEC",
    )
    for ((pkg, cls) in candidates) {
        try {
            ctx.startActivity(
                Intent().setClassName(pkg, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        } catch (_: Exception) {
        }
    }
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
