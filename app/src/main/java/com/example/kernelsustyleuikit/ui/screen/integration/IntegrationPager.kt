package com.example.kernelsustyleuikit.ui.screen.integration

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.example.kernelsustyleuikit.ui.navigation3.Navigator

@Composable
fun IntegrationPager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    IntegrationScreen(bottomInnerPadding = bottomInnerPadding)
}