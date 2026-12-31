package com.quickcall.elder.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.quickcall.elder.call.CallState
import com.quickcall.elder.call.CallStep
import com.quickcall.elder.model.Contact
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

class FlowException(message: String) : Exception(message)

/**
 * 纯本地的「代办呼叫」流程：不联网，只在本机读取微信界面上的节点文字并模拟点击。
 *
 * 流程（走通讯录搜索，结果范围只有联系人）：
 *   等微信到前台 → 点底部「通讯录」标签 → 点顶部搜索 → 输入微信号 → 点中联系人 →
 *   A. 进了聊天页：点底部「+」→ 点「视频通话」→ 弹框里点「视频通话」
 *   B. 进了联系人资料页：点「音视频通话」→ 有弹框就选「视频通话」
 *
 * 注意：微信默认把界面树对无障碍隐藏，需要系统里同时开启「随选朗读」才能读到节点。
 */
class WeChatPilotService : AccessibilityService() {

    companion object {
        const val PKG_WECHAT = "com.tencent.mm"

        @Volatile
        var instance: WeChatPilotService? = null
            private set
    }

    private enum class Entry { CHAT, PROFILE }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var flowJob: Job? = null

    /** 本次流程的关键观察记录，失败时写进 dump 的 note= 部分。 */
    private val trace = StringBuilder()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Notifier.ensureChannel(this)
    }

    override fun onDestroy() {
        instance = null
        flowJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    fun startFlow(contact: Contact) {
        flowJob?.cancel()
        trace.setLength(0)
        flowJob = scope.launch {
            try {
                runFlow(contact)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onFlowFailed(contact, t)
            }
        }
    }

    fun cancelFlow() {
        flowJob?.cancel()
        flowJob = null
    }

    /**
     * 调试用：delayMillis 之后把当时最前台的那个界面 dump 下来（不管是不是微信）。
     * 用法：在日志页点「抓取当前界面」，然后在倒计时内切到微信的目标页面。
     */
    fun capture(delayMillis: Long = 5000) {
        scope.launch {
            delay(delayMillis)
            val root = safeRoot()
            withContext(Dispatchers.IO) {
                LogStore.dump(
                    this@WeChatPilotService,
                    root,
                    "capture_${System.currentTimeMillis()}",
                    trace = "capture pkg=${root?.packageName}",
                )
            }
        }
    }

    private suspend fun runFlow(contact: Contact) = coroutineScope {
        postStep(CallStep.OPENING_WECHAT)
        val fg = awaitNode(9000) { true }
        traceLine("wechatForeground=${fg != null}")
        if (fg == null) {
            throw FlowException("微信没有出现在前台（可能未安装、未登录或被弹窗挡住）")
        }
        postStep(CallStep.GO_CONTACTS)
        gotoContactsTab()
        postStep(CallStep.OPEN_SEARCH)
        openSearch()
        postStep(CallStep.INPUT_WXID)
        inputWxid(contact)
        postStep(CallStep.PICK_CONTACT)
        pickContact(contact)
        postStep(CallStep.OPEN_MORE)
        val entry = openVideoEntry()
        traceLine("entry=$entry")
        if (entry == Entry.CHAT) {
            postStep(CallStep.PICK_VIDEO)
            pickVideoCallMenu()
        }
        postStep(CallStep.PICK_VIDEO_CONFIRM)
        confirmVideoCall(required = entry == Entry.CHAT)
        CallState.step(CallStep.IN_CALL)
        Notifier.cancelProgress(this@WeChatPilotService)
    }

    private fun postStep(step: CallStep) {
        CallState.step(step)
        traceLine("step=${step.name}")
        val name = CallState.state.value.contactName
        Notifier.progress(this, "正在呼叫 $name", step.label, openApp = true)
    }

    private fun traceLine(line: String) {
        trace.append(line).append(" t=").append(SystemClock.uptimeMillis()).append('\n')
    }

    // ---------- 各个步骤 ----------

    /**
     * 把微信带到「通讯录」页：底部标签是 微信/通讯录/发现/我 四个可点区域。
     * 若被退到微信外（桌面或我们自己的 App）就重新拉起微信；在微信子页面（如聊天页）最多按 2 次返回。
     */
    private suspend fun gotoContactsTab() {
        repeat(4) { i ->
            coroutineContext.ensureActive()
            val r = safeRoot()
            val pkg = r?.packageName ?: "null"
            traceLine("contactsCheck#$i pkg=$pkg")
            if (pkg != PKG_WECHAT) {
                traceLine("notInWeChat, relaunch")
                relaunchWeChat()
                delay(1500)
                return@repeat
            }
            val tab = findVisible { n ->
                n.text?.toString()?.trim() == "通讯录" || n.contentDescription?.toString()?.trim() == "通讯录"
            }
            if (tab != null && clickOrTap(tab)) {
                delay(900)
                return
            }
            if (i < 2) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                delay(800)
            }
        }
    }

    private fun relaunchWeChat() {
        try {
            val i = packageManager.getLaunchIntentForPackage(PKG_WECHAT) ?: return
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (_: Exception) {
        }
    }

    private suspend fun openSearch() {
        // 通讯录页顶部的搜索入口（可见的 text/desc 等于「搜索」的节点）。
        val entry = awaitNode(4000) { n ->
            n.isVisibleToUser && (n.text?.toString()?.trim() == "搜索" || n.contentDescription?.toString()?.trim() == "搜索")
        } ?: awaitNode(1500) { it.isVisibleToUser && it.labelText().contains("搜索") }
            ?: throw FlowException("通讯录页没找到搜索入口")
        if (!clickOrTap(entry)) throw FlowException("点不开搜索入口")
        awaitNode(4000) { it.isVisibleToUser && it.className?.toString()?.contains("EditText") == true }
            ?: throw FlowException("搜索页没有出现输入框")
        delay(250)
    }

    private suspend fun inputWxid(contact: Contact) {
        val input = awaitNode(2500) {
            it.isVisibleToUser && it.className?.toString()?.contains("EditText") == true
        } ?: throw FlowException("找不到搜索输入框")
        if (!setNodeText(input, contact.wxid)) throw FlowException("无法把微信号写进搜索框")
        delay(1000)
    }

    /**
     * 在搜索结果里只按微信号匹配：结果行上的微信号文字可能是纯 wxid，也可能是「微信号：wxid」。
     * 优先级：text 就是 wxid > 「微信号：wxid」 > 文本中包含 wxid；输入框（EditText）本身排除掉。
     */
    private suspend fun pickContact(contact: Contact) {
        val wxid = contact.wxid.trim()
        val labeled = Regex(
            "^(微信号|微信号码|微信号id)?\\s*[:：]?\\s*" + Regex.escape(wxid) + "$",
            RegexOption.IGNORE_CASE,
        )

        var target: AccessibilityNodeInfo? = null
        val deadline = SystemClock.uptimeMillis() + 6000
        while (SystemClock.uptimeMillis() < deadline && target == null) {
            coroutineContext.ensureActive()
            val r = safeRoot()
            if (r != null && r.packageName == PKG_WECHAT) {
                var bestRank = Int.MAX_VALUE
                var bestNode: AccessibilityNodeInfo? = null
                for (n in r.allNodes()) {
                    if (!n.isVisibleToUser) continue
                    val cls = n.className?.toString() ?: ""
                    if (cls.contains("EditText")) continue
                    val text = n.text?.toString()?.trim() ?: ""
                    if (text.isEmpty() || !text.contains(wxid, ignoreCase = true)) continue
                    val rank = when {
                        text.equals(wxid, ignoreCase = true) -> 0
                        labeled.matches(text) -> 1
                        else -> 2
                    }
                    if (rank < bestRank) {
                        bestRank = rank
                        bestNode = n
                    }
                }
                target = bestNode
            }
            if (target == null) delay(150)
        }
        val hit = target
            ?: throw FlowException("搜索结果里没有出现微信号「$wxid」（确认对方是好友、微信号没填对）")
        traceLine("pickContact matched='${hit.text}'")
        if (!clickOrTap(hit)) throw FlowException("点选联系人失败")
        delay(600)
    }

    /**
     * 点中联系人后会进入两种页面之一：
     *  - 聊天页：底部有「+」按钮（屏幕下半区、文字带「更多/加号」）→ 点开功能面板；
     *  - 联系人资料页：底部有「音视频通话」/「视频通话」按钮 → 直接点它。
     */
    private suspend fun openVideoEntry(): Entry {
        val screenH = resources.displayMetrics.heightPixels

        val plus = awaitNode(3500) { n ->
            n.isVisibleToUser &&
                n.labelText().let { s -> s.contains("加号") || s.contains("更多") } &&
                centerY(n) > screenH / 2
        }
        if (plus != null) {
            if (!clickOrTap(plus)) throw FlowException("点不开聊天页的「+」按钮")
            awaitNode(3000) { it.isVisibleToUser && it.labelText().contains("视频通话") }
                ?: throw FlowException("没有弹出聊天功能面板")
            delay(200)
            return Entry.CHAT
        }

        val btn = awaitNode(1500) { n ->
            n.isVisibleToUser && n.labelText().let { s -> s.contains("音视频通话") || s.trim() == "视频通话" }
        }
        if (btn != null) {
            if (!clickOrTap(btn)) throw FlowException("点不开「音视频通话」按钮")
            delay(900)
            return Entry.PROFILE
        }

        throw FlowException("点中联系人后既没看到聊天页，也没看到联系人资料页")
    }

    private suspend fun pickVideoCallMenu() {
        val item = awaitNode(2500) { it.isVisibleToUser && it.labelText().contains("视频通话") }
            ?: throw FlowException("功能面板里没有「视频通话」")
        if (!clickOrTap(item)) throw FlowException("点不开「视频通话」")
        delay(800)
    }

    /**
     * 在弹框/动作面板里选「视频通话」。
     * 选择框里的「视频通话」往往只是 TextView（真正可点的是它的父容器），所以不要求节点自身 clickable，
     * 点击交给 clickOrTap（向上找可点祖先，再不行用坐标手势）。
     * 判断“确实有选择框”的依据：同级里出现「取消」或「语音通话」。
     * required=false 时没等到选择框就当作已经直接发起，但会留一份 nodialog_*.txt 日志备查。
     */
    private suspend fun confirmVideoCall(required: Boolean) {
        val deadline = SystemClock.uptimeMillis() + 4000
        while (SystemClock.uptimeMillis() < deadline) {
            coroutineContext.ensureActive()
            val r = safeRoot()
            if (r != null && r.packageName == PKG_WECHAT) {
                val nodes = r.allNodes().filter { it.isVisibleToUser }
                val options = nodes.filter { it.labelText().trim() == "视频通话" }
                val looksLikeDialog = nodes.any { it.labelText().contains("取消") } ||
                    nodes.any { it.labelText().trim() == "语音通话" }
                if (options.isNotEmpty() && looksLikeDialog) {
                    val option = options.last()
                    traceLine("confirm option text='${option.text}'")
                    if (!clickOrTap(option)) throw FlowException("点不开确认按钮")
                    delay(500)
                    return
                }
            }
            delay(150)
        }
        val root = safeRoot()
        withContext(Dispatchers.IO) {
            LogStore.dump(
                this@WeChatPilotService,
                root,
                "nodialog_${System.currentTimeMillis()}",
                trace = "confirmVideoCall(required=$required) 没等到选择框\n" + trace,
            )
        }
        if (required) throw FlowException("没有出现视频通话确认框")
        traceLine("no confirm dialog, treat as call started")
    }

    private suspend fun onFlowFailed(contact: Contact, t: Throwable) {
        val root = safeRoot()
        var msg = t.message?.takeIf { it.isNotBlank() } ?: "流程出错"
        // 微信整棵树只有一个空根节点：多半是「随选朗读」被关掉了，或微信更新后再次屏蔽了无障碍
        if (root != null && root.packageName == PKG_WECHAT && root.childCount == 0) {
            msg = "微信界面读不到节点：请确认「随选朗读」还开着（缺它微信不开放界面），或微信版本更新了"
        }
        traceLine("FAILED msg=$msg")
        traceLine("rootPkg=${root?.packageName}")
        val log = withContext(Dispatchers.IO) {
            LogStore.dump(this@WeChatPilotService, root, "fail_${System.currentTimeMillis()}", trace = trace.toString())
        }
        Notifier.cancelProgress(this)
        CallState.failed(msg, log?.absolutePath)
        Notifier.failure(this, contact.name, msg)
    }

    // ---------- 无障碍工具 ----------

    private fun centerY(node: AccessibilityNodeInfo): Int {
        val r = Rect()
        node.getBoundsInScreen(r)
        return (r.top + r.bottom) / 2
    }

    private fun safeRoot(): AccessibilityNodeInfo? = try {
        rootInActiveWindow
    } catch (e: Exception) {
        null
    }

    /** 在当前微信界面里找第一个可见且满足条件的节点。 */
    private fun findVisible(pred: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val r = safeRoot() ?: return null
        if (r.packageName != PKG_WECHAT) return null
        return r.allNodes().firstOrNull { it.isVisibleToUser && pred(it) }
    }

    /** 轮询直到微信界面里出现满足条件的节点；超时返回 null。 */
    private suspend fun awaitNode(
        timeoutMs: Long,
        pred: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            coroutineContext.ensureActive()
            val r = safeRoot()
            if (r != null && r.packageName == PKG_WECHAT) {
                val hit = r.allNodes().firstOrNull(pred)
                if (hit != null) return hit
            }
            delay(120)
        }
        return null
    }

    private fun AccessibilityNodeInfo.allNodes(): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>(64)
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            out.add(n)
            var i = 0
            while (i < n.childCount) {
                walk(n.getChild(i))
                i++
            }
        }
        walk(this)
        return out
    }

    /** 节点自身的文字：text / contentDescription / hintText，拼在一起方便做 contains 匹配。 */
    private fun AccessibilityNodeInfo.labelText(): String {
        val parts = ArrayList<String>(3)
        text?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        hintText?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        return parts.joinToString(" | ")
    }

    /** 先尝试点自己，再逐级向上找可点击的父节点（搜索结果行要上溯 6 层才到 clickable 的整行）。 */
    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        var depth = 0
        while (n != null && depth < 16) {
            if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            n = n.parent
            depth++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** 节点点击的首选方式；ACTION_CLICK 找不到可点祖先或执行失败时，退化为按节点中心坐标做一次手势点击。 */
    private suspend fun clickOrTap(node: AccessibilityNodeInfo): Boolean {
        if (clickNode(node)) return true
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        return tap(rect.exactCenterX(), rect.exactCenterY())
    }

    private suspend fun tap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        // 加超时兜底：万一系统没有回调 GestureResultCallback，流程也不会永远卡在 suspends 里
        val result = withTimeoutOrNull(1500) {
            suspendCancellableCoroutine { cont ->
                val cb = object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                }
                val accepted = try {
                    dispatchGesture(gesture, cb, null)
                } catch (e: Exception) {
                    false
                }
                if (!accepted && cont.isActive) cont.resume(false)
            }
        }
        if (result == null) traceLine("tap timeout")
        return result ?: false
    }

    /** ACTION_SET_TEXT 优先；失败则退回剪贴板粘贴。 */
    private fun setNodeText(node: AccessibilityNodeInfo, value: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("wxid", value))
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
    }
}
