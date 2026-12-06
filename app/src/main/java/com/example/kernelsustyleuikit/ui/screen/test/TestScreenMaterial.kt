package com.example.kernelsustyleuikit.ui.screen.test

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.kernelsustyleuikit.R
import com.example.kernelsustyleuikit.ui.component.material.SegmentedColumn
import com.example.kernelsustyleuikit.ui.component.material.SegmentedSwitchItem

@Composable
fun TestScreenMaterial(
    permissionsGranted: Boolean,
    switchStates: Map<TestActionId, Boolean>,
    loadingActions: Map<TestActionId, Boolean>,
    onToggle: (TestActionId, Boolean) -> Unit,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = modifier,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.test)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            SegmentedColumn(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                content = DefaultTestActions.map { action ->
                    {
                        val isLoading = loadingActions[action.id] == true
                        
                        val icon: ImageVector = when (action.id) {
    TestActionId.Action1 -> Icons.Outlined.Security
    TestActionId.Action2 -> Icons.Outlined.Speed
    TestActionId.Action3 -> Icons.Outlined.BatterySaver
    TestActionId.Action4 -> Icons.Outlined.Science
    TestActionId.Action5 -> Icons.Outlined.TouchApp
    TestActionId.Action6 -> Icons.Outlined.Memory
    TestActionId.Action7 -> Icons.Outlined.CleaningServices
    TestActionId.Action8 -> Icons.Outlined.Build
    TestActionId.Action9 -> Icons.Outlined.LocalFireDepartment
    TestActionId.Action10 -> Icons.Outlined.Star  // 👈 修改这里，避开 Settings 报错
    TestActionId.Action11 -> Icons.Outlined.Warning // 👈 修改这里，避开 Thermostat 报错
}

                        SegmentedSwitchItem(
                            icon = icon,
                            title = stringResource(action.titleRes),
                            summary = if (isLoading) "执行中..." else stringResource(
                                if (permissionsGranted) action.summaryRes
                                else R.string.test_button_summary_disabled
                            ),
                            checked = switchStates[action.id] == true,
                            enabled = permissionsGranted && !isLoading,
                            onCheckedChange = { checked -> onToggle(action.id, checked) },
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Spacer(modifier = Modifier.height(bottomInnerPadding))
        }
    }
}