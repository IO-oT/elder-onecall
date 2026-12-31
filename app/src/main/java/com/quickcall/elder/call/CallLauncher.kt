package com.quickcall.elder.call

import android.app.Activity
import android.content.Intent
import com.quickcall.elder.model.Contact
import com.quickcall.elder.service.WeChatPilotService

/** 点卡片后要做的事：拉起微信，并把后续流程交给无障碍服务。 */
object CallLauncher {
    const val PKG_WECHAT = "com.tencent.mm"

    sealed interface Result {
        data object Started : Result
        data class Failed(val reason: String) : Result
    }

    fun start(activity: Activity, contact: Contact): Result {
        if (contact.wxid.isBlank()) return Result.Failed("这个联系人还没有填写微信号")
        val service = WeChatPilotService.instance
            ?: return Result.Failed("无障碍服务还没开启，请先到「设置」里开启")
        val intent = activity.packageManager.getLaunchIntentForPackage(PKG_WECHAT)
            ?: return Result.Failed("这台手机上没有找到微信")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        CallState.start(contact.id, contact.name, contact.avatarPath)
        try {
            activity.startActivity(intent)
        } catch (e: Exception) {
            CallState.finish()
            return Result.Failed("打不开微信：${e.message}")
        }
        service.startFlow(contact)
        return Result.Started
    }
}
