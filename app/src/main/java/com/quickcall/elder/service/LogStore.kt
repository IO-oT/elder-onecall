package com.quickcall.elder.service

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File

/**
 * 调试日志仓库：只存在本机。
 * 优先放 App 专属外部目录（Android/data/<包名>/files/logs），文件管理器/数据线能直接看到；
 * 取不到外部目录时退回内部 filesDir/logs（调试构建可用 run-as 取）。
 */
object LogStore {
    fun dir(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        return File(base, "logs").apply { mkdirs() }
    }

    /**
     * 把当前界面的节点树写成文本，真机上调微信选择器全靠它。
     * @param trace 流程走到这一步之前的关键观察记录，写在节点树前面（以 note= 开头）。
     */
    fun dump(ctx: Context, root: AccessibilityNodeInfo?, tag: String, trace: String? = null): File? {
        return try {
            val f = File(dir(ctx), "$tag.txt")
            val sb = StringBuilder()
            sb.append("package=").append(root?.packageName ?: "null").append('\n')
            if (!trace.isNullOrBlank()) {
                sb.append("note=").append(trace.trimEnd().replace("\n", "\n     ")).append('\n')
            }
            sb.append("---\n")

            fun walk(n: AccessibilityNodeInfo?, depth: Int) {
                if (n == null) return
                val rect = android.graphics.Rect()
                n.getBoundsInScreen(rect)
                sb.append("  ".repeat(depth))
                    .append(n.className ?: "?")
                    .append(" click=").append(n.isClickable)
                    .append(" vis=").append(n.isVisibleToUser)
                    .append(" b=").append(rect.left).append(',').append(rect.top).append(',')
                    .append(rect.right).append(',').append(rect.bottom)
                    .append(" text=").append(n.text ?: "")
                    .append(" desc=").append(n.contentDescription ?: "")
                    .append(" id=").append(n.viewIdResourceName ?: "")
                    .append('\n')
                var i = 0
                while (i < n.childCount) {
                    walk(n.getChild(i), depth + 1)
                    i++
                }
            }
            walk(root, 0)
            f.writeText(sb.toString())
            f
        } catch (e: Exception) {
            null
        }
    }

    /** 按时间倒序：最新的日志排最前面。 */
    fun list(ctx: Context): List<File> =
        dir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun clear(ctx: Context) {
        list(ctx).forEach { it.delete() }
    }
}
