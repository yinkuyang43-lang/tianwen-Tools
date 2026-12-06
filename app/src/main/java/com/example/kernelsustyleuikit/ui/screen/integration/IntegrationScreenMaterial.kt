package com.example.kernelsustyleuikit.ui.screen.integration

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.kernelsustyleuikit.R
import com.example.kernelsustyleuikit.ui.component.material.SegmentedColumn
import com.example.kernelsustyleuikit.ui.component.material.SegmentedListItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationMenuMaterial(
    bottomInnerPadding: Dp,
    onFeatureClick: (IntegrationFeature) -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.integration)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            
            val items: List<@Composable () -> Unit> = IntegrationFeature.entries.map { feature ->
                @Composable {
                    val icon = when(feature) {
                        IntegrationFeature.APP_MODE -> Icons.Filled.Tune
                        IntegrationFeature.APP_STATE -> Icons.Filled.Block
                        IntegrationFeature.APP_COMPILE -> Icons.Filled.Build
                        IntegrationFeature.APP_NETWORK_POLICY -> Icons.Filled.Wifi
                        IntegrationFeature.PROCESS_MANAGER -> Icons.Filled.Memory
                        // 假如未来加新功能，这里可以给个默认图标
                    }
                    SegmentedListItem(
                        onClick = { onFeatureClick(feature) },
                        headlineContent = { Text(feature.title) },
                        supportingContent = { Text("点击进入 ${feature.title}") },
                        leadingContent = { Icon(icon, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
                    )
                }
            }
            SegmentedColumn(content = items)
            Spacer(modifier = Modifier.height(bottomInnerPadding))
        }
    }
}