package com.quickcall.elder.util

import android.content.Context
import android.os.PowerManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat

/**
 * 权限/开关状态。
 * 两个无障碍服务都是必须的：
 *  - accessibility：我们自己的「一键视频 · 代办呼叫」，负责模拟点击；
 *  - selectToSpeak：「随选朗读 / Select to Speak」，微信只有在它开启时才会把界面树开放给无障碍服务。
 */
data class PermStatus(
    val accessibility: Boolean = false,
    val selectToSpeak: Boolean = false,
    val notifications: Boolean = false,
    val battery: Boolean = false,
    val enabledServices: List<String> = emptyList(),
)

object Perms {
    fun read(ctx: Context): PermStatus {
        val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val labels = ArrayList<String>()
        var ours = false
        var sst = false
        for (info in enabled) {
            val id = info.id ?: ""
            val label = try {
                info.resolveInfo?.loadLabel(ctx.packageManager)?.toString()?.trim() ?: ""
            } catch (e: Exception) {
                ""
            }
            if (label.isNotBlank()) labels.add(label)
            if (id.contains(ctx.packageName) && id.contains("WeChatPilotService")) ours = true
            if (id.contains("selecttospeak", ignoreCase = true) ||
                label.contains("随选朗读") || label.contains("朗读屏幕") ||
                label.contains("Select to Speak", ignoreCase = true)
            ) {
                sst = true
            }
        }
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        return PermStatus(
            accessibility = ours,
            selectToSpeak = sst,
            notifications = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            battery = pm.isIgnoringBatteryOptimizations(ctx.packageName),
            enabledServices = labels.distinct(),
        )
    }
}
