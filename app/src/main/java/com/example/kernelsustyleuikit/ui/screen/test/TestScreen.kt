package com.example.kernelsustyleuikit.ui.screen.test

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode

@Composable
fun TestScreen(
    permissionsGranted: Boolean,
    switchStates: Map<TestActionId, Boolean>,
    loadingActions: Map<TestActionId, Boolean>,
    onToggle: (TestActionId, Boolean) -> Unit,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
) {
    when (LocalUiMode.current) {
        UiMode.Material -> TestScreenMaterial(permissionsGranted, switchStates, loadingActions, onToggle, bottomInnerPadding, modifier)
        UiMode.Miuix -> TestScreenMiuix(permissionsGranted, switchStates, loadingActions, onToggle, bottomInnerPadding, modifier)
    }
}