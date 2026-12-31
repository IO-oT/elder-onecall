package com.quickcall.elder.util

import android.content.Context

/** 使用须知的同意状态。修改 res/raw/disclaimer.txt 的要点时把 CURRENT_VERSION +1，让老用户再看一次。 */
object NoticeStore {
    const val CURRENT_VERSION = 1
    private const val PREFS = "notice"
    private const val KEY_VERSION = "accepted_version"

    fun isAccepted(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_VERSION, 0) >= CURRENT_VERSION

    fun accept(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_VERSION, CURRENT_VERSION)
            .apply()
    }
}
