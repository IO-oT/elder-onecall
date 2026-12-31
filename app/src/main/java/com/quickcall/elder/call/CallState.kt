package com.quickcall.elder.call

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 一次呼叫所处的阶段，label 直接显示给用户（包括老人）。 */
enum class CallStep(val label: String) {
    IDLE(""),
    OPENING_WECHAT("正在打开微信…"),
    BACK_TO_HOME("正在回到微信首页…"),
    GO_CONTACTS("正在打开通讯录…"),
    OPEN_SEARCH("正在打开搜索…"),
    INPUT_WXID("正在搜索微信号…"),
    PICK_CONTACT("正在找到联系人…"),
    OPEN_MORE("正在打开聊天菜单…"),
    PICK_VIDEO("正在选择视频通话…"),
    PICK_VIDEO_CONFIRM("正在发起视频通话…"),
    IN_CALL("已发出视频通话"),
    FAILED("没有拨出去"),
}

data class CallUiState(
    val active: Boolean = false,
    val contactId: String = "",
    val contactName: String = "",
    val avatarPath: String = "",
    val step: CallStep = CallStep.IDLE,
    val error: String? = null,
    val logPath: String? = null,
)

/** 进程内共享状态：无障碍服务写，界面读。纯内存，不落盘。 */
object CallState {
    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state.asStateFlow()

    fun start(contactId: String, name: String, avatarPath: String) {
        _state.value = CallUiState(
            active = true,
            contactId = contactId,
            contactName = name,
            avatarPath = avatarPath,
            step = CallStep.OPENING_WECHAT,
        )
    }

    fun step(step: CallStep) = _state.update { it.copy(step = step, error = null) }

    fun failed(message: String, logPath: String?) =
        _state.update { it.copy(step = CallStep.FAILED, error = message, logPath = logPath) }

    fun finish() {
        _state.value = CallUiState()
    }
}
