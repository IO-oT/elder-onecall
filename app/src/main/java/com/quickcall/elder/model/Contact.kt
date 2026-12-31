package com.quickcall.elder.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 一个联系人：头像 + 微信号 + 微信里显示的名字。
 * 所有数据只存在本机 filesDir/contacts.json，不上传。
 */
data class Contact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val wxid: String,
    /** 微信里显示的名字（备注或昵称）。搜索结果是按这个文字显示的，选填，留空则用 name。 */
    val matchName: String = "",
    val avatarPath: String = "",
)

object ContactStore {
    private const val FILE_NAME = "contacts.json"

    @Synchronized
    fun load(ctx: Context): List<Contact> {
        val f = File(ctx.filesDir, FILE_NAME)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Contact(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    wxid = o.optString("wxid"),
                    matchName = o.optString("matchName"),
                    avatarPath = o.optString("avatarPath"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(ctx: Context, list: List<Contact>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("wxid", c.wxid)
                put("matchName", c.matchName)
                put("avatarPath", c.avatarPath)
            })
        }
        File(ctx.filesDir, FILE_NAME).writeText(arr.toString())
    }
}
