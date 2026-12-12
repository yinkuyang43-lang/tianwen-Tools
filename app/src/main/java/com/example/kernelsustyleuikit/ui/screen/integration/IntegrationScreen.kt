package com.example.kernelsustyleuikit.ui.screen.integration

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode

enum class IntegrationFeature(val title: String) {
    APP_MODE("应用模式管理"),
    APP_STATE("应用状态管理"),
    APP_COMPILE("应用编译模式"),
    APP_NETWORK_POLICY("应用网络策略"),
    PROCESS_MANAGER("应用进程管理")
    // 👈 KERNEL_SCHEDULER 移出列表，单独作为卡片
}

@Composable
fun IntegrationScreen(
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sp = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    
    var currentFeature by remember { mutableStateOf<IntegrationFeature?>(null) }
    var showKernelScheduler by remember { mutableStateOf(false) }
    var showDisclaimer by remember { mutableStateOf(false) }
    
    val uiMode = LocalUiMode.current

    if (showKernelScheduler) {
        KernelSchedulerScreen(
            bottomInnerPadding = bottomInnerPadding,
            onBack = { showKernelScheduler = false }
        )
    } else if (currentFeature == null) {
        
        val onFeatureClick: (IntegrationFeature) -> Unit = { feature ->
            currentFeature = feature
        }

        // 处理进入内核调度的逻辑
        val onKernelClick: () -> Unit = {
            val hasAccepted = sp.getBoolean("kernel_disclaimer_accepted", false)
            if (hasAccepted) {
                showKernelScheduler = true
            } else {
                showDisclaimer = true
            }
        }

        when (uiMode) {
            UiMode.Material -> IntegrationMenuMaterial(
                bottomInnerPadding = bottomInnerPadding,
                onFeatureClick = onFeatureClick,
                onKernelClick = onKernelClick // 👈 传入卡片点击事件
            )
            UiMode.Miuix -> IntegrationMenuMiuix(
                bottomInnerPadding = bottomInnerPadding,
                onFeatureClick = onFeatureClick,
                onKernelClick = onKernelClick // 👈 传入卡片点击事件
            )
        }
    } else {
        if (currentFeature == IntegrationFeature.PROCESS_MANAGER) {
            ProcessManagerScreen(bottomInnerPadding = bottomInnerPadding, onBack = { currentFeature = null })
        } else {
            AppConfigScreen(feature = currentFeature!!, bottomInnerPadding = bottomInnerPadding, onBack = { currentFeature = null })
        }
    }

    // 渲染免责声明
    if (showDisclaimer) {
        KernelDisclaimerDialog(
            onConfirm = {
                sp.edit().putBoolean("kernel_disclaimer_accepted", true).apply()
                showDisclaimer = false
                showKernelScheduler = true
            },
            onDismiss = { showDisclaimer = false }
        )
    }
}