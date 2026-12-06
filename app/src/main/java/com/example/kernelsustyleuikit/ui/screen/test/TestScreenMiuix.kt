package com.example.kernelsustyleuikit.ui.screen.test

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.kernelsustyleuikit.R
import com.example.kernelsustyleuikit.ui.theme.LocalEnableBlur
import com.example.kernelsustyleuikit.ui.util.BlurredBar
import com.example.kernelsustyleuikit.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun TestScreenMiuix(
    permissionsGranted: Boolean,
    switchStates: Map<TestActionId, Boolean>,
    loadingActions: Map<TestActionId, Boolean>,
    onToggle: (TestActionId, Boolean) -> Unit,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface

    Scaffold(
        modifier = modifier,
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = stringResource(R.string.test),
                    scrollBehavior = scrollBehavior
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    DefaultTestActions.forEach { action ->
                        val isLoading = loadingActions[action.id] == true
                        
                        val icon: ImageVector = when (action.id) {
    TestActionId.Action1 -> Icons.Rounded.Security
    TestActionId.Action2 -> Icons.Rounded.Speed
    TestActionId.Action3 -> Icons.Rounded.BatterySaver
    TestActionId.Action4 -> Icons.Rounded.Science
    TestActionId.Action5 -> Icons.Rounded.TouchApp
    TestActionId.Action6 -> Icons.Rounded.Memory
    TestActionId.Action7 -> Icons.Rounded.CleaningServices
    TestActionId.Action8 -> Icons.Rounded.Build
    TestActionId.Action9 -> Icons.Rounded.LocalFireDepartment
    TestActionId.Action10 -> Icons.Rounded.Star    // 👈 修改这里
    TestActionId.Action11 -> Icons.Rounded.Warning // 👈 修改这里
}

                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            SwitchPreference(
                                title = stringResource(action.titleRes),
                                summary = if (isLoading) "执行中..." else stringResource(
                                    if (permissionsGranted) action.summaryRes
                                    else R.string.test_button_summary_disabled
                                ),
                                startAction = {
                                    Icon(
                                        imageVector = icon,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(action.titleRes),
                                        tint = colorScheme.onBackground
                                    )
                                },
                                checked = switchStates[action.id] == true,
                                enabled = permissionsGranted && !isLoading,
                                onCheckedChange = { checked -> onToggle(action.id, checked) },
                            )
                        }
                    }
                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }
}