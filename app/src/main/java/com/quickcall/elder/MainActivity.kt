package com.quickcall.elder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.quickcall.elder.call.CallLauncher
import com.quickcall.elder.call.CallState
import com.quickcall.elder.model.Contact
import com.quickcall.elder.model.ContactStore
import com.quickcall.elder.service.Notifier
import com.quickcall.elder.service.WeChatPilotService
import com.quickcall.elder.ui.CallScreen
import com.quickcall.elder.ui.ElderTheme
import com.quickcall.elder.ui.HomeScreen
import com.quickcall.elder.ui.LogsScreen
import com.quickcall.elder.ui.ManageScreen
import com.quickcall.elder.ui.NoticeScreen
import com.quickcall.elder.ui.PermissionsScreen
import com.quickcall.elder.util.NoticeStore
import com.quickcall.elder.util.Perms

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannel(this)
        setContent {
            ElderTheme {
                AppRoot()
            }
        }
    }
}

private enum class Screen { HOME, MANAGE, PERMISSIONS }

@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    val activity = ctx as ComponentActivity
    var screen by remember { mutableStateOf(Screen.HOME) }
    var showLogs by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }
    var noticeAccepted by remember { mutableStateOf(NoticeStore.isAccepted(ctx)) }
    var contacts by remember { mutableStateOf(ContactStore.load(ctx)) }
    val callUi by CallState.state.collectAsState()

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(noticeAccepted) {
        if (!noticeAccepted) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val perms = remember(tick) { Perms.read(ctx) }

    fun callContact(c: Contact) {
        // 两个无障碍服务缺一不可：自己的代办服务 + 系统「随选朗读」（微信开树的前提）
        if (!perms.accessibility || !perms.selectToSpeak) {
            screen = Screen.PERMISSIONS
            Toast.makeText(ctx, "还差开关没开，请按设置页提示把两个无障碍服务都打开", Toast.LENGTH_LONG).show()
            return
        }
        when (val r = CallLauncher.start(activity, c)) {
            is CallLauncher.Result.Failed -> Toast.makeText(ctx, r.reason, Toast.LENGTH_LONG).show()
            CallLauncher.Result.Started -> Unit
        }
    }

    fun cancelCall() {
        WeChatPilotService.instance?.cancelFlow()
        Notifier.cancelProgress(ctx)
        CallState.finish()
    }

    fun finishCall() {
        Notifier.cancelProgress(ctx)
        CallState.finish()
    }

    val openLogs: (() -> Unit)? = if (BuildConfig.DEBUG) {
        { showLogs = true }
    } else {
        null
    }

    when {
        // 首次启动（或须知版本更新）：必须先同意，同意后才申请通知权限并进入首页
        !noticeAccepted -> NoticeScreen(
            firstRun = true,
            onAgree = {
                NoticeStore.accept(ctx)
                noticeAccepted = true
            },
            onDecline = { activity.finishAffinity() },
        )

        showNotice -> NoticeScreen(
            firstRun = false,
            onAgree = { showNotice = false },
            onDecline = {},
        )

        showLogs -> LogsScreen(onBack = { showLogs = false })

        callUi.active -> CallScreen(
            ui = callUi,
            onCancel = { cancelCall() },
            onRetry = {
                val c = contacts.firstOrNull { it.id == callUi.contactId }
                if (c == null) finishCall() else callContact(c)
            },
            onDone = { finishCall() },
            onOpenLogs = openLogs,
        )

        screen == Screen.HOME -> HomeScreen(
            contacts = contacts,
            permsOk = perms.accessibility && perms.selectToSpeak,
            onCall = { callContact(it) },
            onManage = { screen = Screen.MANAGE },
            onSettings = { screen = Screen.PERMISSIONS },
        )

        screen == Screen.MANAGE -> ManageScreen(
            contacts = contacts,
            onBack = {
                contacts = ContactStore.load(ctx)
                screen = Screen.HOME
            },
            onChange = { newList ->
                contacts = newList
                ContactStore.save(ctx, newList)
            },
        )

        else -> PermissionsScreen(
            perms = perms,
            onBack = { screen = Screen.HOME },
            onOpenLogs = openLogs,
            onOpenNotice = { showNotice = true },
        )
    }
}
