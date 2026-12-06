package com.example.kernelsustyleuikit.ui.screen.test

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kernelsustyleuikit.data.repository.PrivacyProtectionManager
import com.example.kernelsustyleuikit.permission.PermissionManager
import com.example.kernelsustyleuikit.ui.navigation3.Navigator
import kotlinx.coroutines.launch

@Composable
fun TestPager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissionManager = remember(context) { PermissionManager(context) }
    val permissionState by permissionManager.state.collectAsStateWithLifecycle()
    val privacyManager = remember { PrivacyProtectionManager(context) }

    // 1. 初始化 SharedPreferences，用于持久化保存状态
    val prefs = remember { context.getSharedPreferences("test_action_states", Context.MODE_PRIVATE) }

    val switchStates = remember { mutableStateMapOf<TestActionId, Boolean>() }
    val loadingActions = remember { mutableStateMapOf<TestActionId, Boolean>() }

    // 2. 页面首次加载时，从本地读取保存的状态
    LaunchedEffect(Unit) {
        TestActionId.entries.forEach { id ->
            // 排除一次性操作（如清理垃圾、跳转），它们不需要保存为 true
            if (id != TestActionId.Action7 && id != TestActionId.Action10) {
                switchStates[id] = prefs.getBoolean(id.name, false)
            }
        }
    }

    // 封装一个统一更新状态并写入本地的函数
    fun updateState(id: TestActionId, enabled: Boolean) {
        switchStates[id] = enabled
        // 排除一次性操作，其余状态同步写入本地
        if (id != TestActionId.Action7 && id != TestActionId.Action10) {
            prefs.edit().putBoolean(id.name, enabled).apply()
        }
    }

    fun explainFailure() {
        val base = privacyManager.diagnoseShizuku()
        val detail = privacyManager.lastError
        Toast.makeText(context, if (detail.isNullOrBlank()) base else "$base\n$detail", Toast.LENGTH_LONG).show()
    }

    val onToggle: (TestActionId, Boolean) -> Unit = onToggle@{ id, enabled ->
        if (loadingActions[id] == true) return@onToggle

        scope.launch {
            loadingActions[id] = true
            try {
                var success = false
                var toastMsg = ""

                when (id) {
                    TestActionId.Action1 -> {
                        if (enabled) {
                            privacyManager.optimizePrivacy({}, { ok ->
                                success = ok
                                if (ok) updateState(id, true) else explainFailure()
                            })
                        } else {
                            success = privacyManager.unfreezeCarrierApp()
                            if (success) updateState(id, false) else explainFailure()
                        }
                        toastMsg = if (success) "隐私优化状态已更新" else "操作失败"
                    }
                    TestActionId.Action2 -> {
                        success = privacyManager.setRefreshRate(if (enabled) 120 else 0)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "已尝试解锁 120Hz (部分应用可能依然锁帧)" else "已恢复系统默认刷新率"
                        } else explainFailure()
                    }
                    TestActionId.Action3 -> {
                        success = privacyManager.setTombstone(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "小墓碑已开启 (请注意后台通讯软件)" else "小墓碑已关闭"
                        } else explainFailure()
                    }
                    TestActionId.Action4 -> {
                        success = privacyManager.setEsportsMode(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "电竞引擎已注入" else "已尝试恢复默认"
                        } else explainFailure()
                    }
                    TestActionId.Action5 -> {
                        success = privacyManager.setTouchOptimization(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "触控长按已延长至 450ms" else "触控恢复默认"
                        } else explainFailure()
                    }
                    TestActionId.Action6 -> {
                        success = privacyManager.setBackgroundOptimizer(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "极限后台清理已启动" else "后台清理已停止"
                        } else explainFailure()
                    }
                    TestActionId.Action7 -> {
                        success = privacyManager.cleanTempFiles()
                        if (success) {
                            toastMsg = "临时垃圾清理完成"
                        } else explainFailure()
                        // 一次性操作，开关立即复位为 false
                        updateState(id, false)
                    }
                    TestActionId.Action8 -> {
                        success = privacyManager.setUsapAcceleration(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "USAP 内存加速已开启" else "USAP 恢复默认"
                        } else explainFailure()
                    }
                    TestActionId.Action9 -> {
                        success = privacyManager.setFrameSyncTuning(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "底层帧同步已注入，请体验滑动" else "帧同步已恢复"
                        } else explainFailure()
                    }
                    TestActionId.Action10 -> {
                        success = privacyManager.openNativePerformanceMode()
                        if (!success) {
                            Toast.makeText(context, "无法打开原生性能设置页", Toast.LENGTH_SHORT).show()
                        }
                        // 跳转操作，开关立即复位为 false
                        updateState(id, false)
                    }
                    TestActionId.Action11 -> {
                        success = privacyManager.setXyvThermalTuning(enabled)
                        if (success) {
                            updateState(id, enabled)
                            toastMsg = if (enabled) "游戏温控已开启，发热可能增加" else "已恢复平衡温控"
                        } else explainFailure()
                    }
                }

                if (success && toastMsg.isNotEmpty()) {
                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "发生错误：${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                loadingActions[id] = false
            }
        }
    }

    TestScreen(
        permissionsGranted = permissionState.requiredGranted,
        switchStates = switchStates,
        loadingActions = loadingActions,
        onToggle = onToggle,
        bottomInnerPadding = bottomInnerPadding,
    )
}