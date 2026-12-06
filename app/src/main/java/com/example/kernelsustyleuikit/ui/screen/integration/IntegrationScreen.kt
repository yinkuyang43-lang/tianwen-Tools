package com.example.kernelsustyleuikit.ui.screen.integration

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode

enum class IntegrationFeature(val title: String) {
    APP_MODE("应用模式管理"),
    APP_STATE("应用状态管理"),
    APP_COMPILE("应用编译模式"),
    APP_NETWORK_POLICY("应用网络策略"),
    PROCESS_MANAGER("应用进程管理")
}

@Composable
fun IntegrationScreen(
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
) {
    var currentFeature by remember { mutableStateOf<IntegrationFeature?>(null) }
    val uiMode = LocalUiMode.current

    if (currentFeature == null) {
        when (uiMode) {
            UiMode.Material -> IntegrationMenuMaterial(
                bottomInnerPadding = bottomInnerPadding,
                onFeatureClick = { currentFeature = it }
            )
            UiMode.Miuix -> IntegrationMenuMiuix(
                bottomInnerPadding = bottomInnerPadding,
                onFeatureClick = { currentFeature = it }
            )
        }
    } else {
        if (currentFeature == IntegrationFeature.PROCESS_MANAGER) {
            ProcessManagerScreen(
                bottomInnerPadding = bottomInnerPadding,
                onBack = { currentFeature = null }
            )
        } else {
            AppConfigScreen(
                feature = currentFeature!!,
                bottomInnerPadding = bottomInnerPadding,
                onBack = { currentFeature = null }
            )
        }
    }
}