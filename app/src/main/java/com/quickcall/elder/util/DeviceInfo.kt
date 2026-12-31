package com.quickcall.elder.util

import android.os.Build

/**
 * 根据系统属性（Build.MANUFACTURER / BRAND）判断厂商，给设置页展示对应的开启路径文案。
 * 纯本地判断，不需要联网，也不依赖具体系统版本号。
 */
object DeviceInfo {

    private val maker: String = Build.MANUFACTURER.orEmpty().lowercase()
    private val brand: String = Build.BRAND.orEmpty().lowercase()

    private fun isXiaomi() = maker == "xiaomi" || brand == "xiaomi" || brand == "redmi" || brand == "poco"
    private fun isHuawei() = maker == "huawei" || brand == "huawei"
    private fun isHonor() = maker == "honor" || brand == "honor"
    private fun isOppo() = maker in setOf("oppo", "realme", "oneplus") || brand in setOf("oppo", "realme", "oneplus")
    private fun isVivo() = maker in setOf("vivo", "iqoo") || brand in setOf("vivo", "iqoo")

    fun brandName(): String = when {
        isXiaomi() -> "小米 / Redmi"
        isHuawei() -> "华为"
        isHonor() -> "荣耀"
        isOppo() -> "OPPO / 一加 / realme"
        isVivo() -> "vivo / iQOO"
        else -> Build.MANUFACTURER.ifBlank { "Android" }
    }

    fun systemLine(): String = "${brandName()} · Android ${Build.VERSION.RELEASE}"

    /** 该机型「自启动 / 后台弹出界面」的大致路径（各系统版本文案略有出入，按关键词找即可）。 */
    fun autoStartHint(): String = when {
        isXiaomi() ->
            "手机管家 → 应用管理 → 权限 → 自启动（勾上「一键视频」）；同一页的「其他权限」里再允许「后台弹出界面」和「显示悬浮窗」"
        isHuawei() || isHonor() ->
            "设置 → 应用 → 应用启动管理 → 找到「一键视频」→ 关闭自动管理，打开「允许自启动 / 允许关联启动 / 允许后台活动」"
        isOppo() ->
            "设置 → 电池 → 应用耗电管理（或「应用 → 自启动管理」）→ 找到「一键视频」→ 允许自启动、允许后台运行"
        isVivo() ->
            "i管家 → 应用管理 → 权限管理 → 自启动 → 允许「一键视频」；再到 设置 → 电池 → 后台高耗电 里放行"
        else ->
            "设置 → 应用 → 找到「一键视频」→ 在权限/电池里允许自启动和后台运行"
    }
}
