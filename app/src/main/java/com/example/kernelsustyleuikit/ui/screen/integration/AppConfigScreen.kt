package com.example.kernelsustyleuikit.ui.screen.integration

import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.kernelsustyleuikit.data.repository.AppInfo
import com.example.kernelsustyleuikit.data.repository.IntegrationManager
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppConfigScreen(
    feature: IntegrationFeature,
    bottomInnerPadding: Dp,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val manager = remember { IntegrationManager(context) }
    val isMiuix = LocalUiMode.current == UiMode.Miuix

    var showSystemApps by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    
    val iconCache = remember { mutableStateMapOf<String, Drawable>() }

    // 动态主题颜色
    val bgColor = if (isMiuix) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.background
    val surfaceColor = if (isMiuix) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
    val textColor = if (isMiuix) MiuixTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = if (isMiuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary

    fun loadList() {
        isLoading = true
        scope.launch {
            val result = manager.loadApps(showSystemApps)
            withContext(Dispatchers.IO) {
                result.forEach {
                    if (!iconCache.containsKey(it.packageName)) {
                        try {
                            context.packageManager.getApplicationIcon(it.packageName).let { i -> iconCache[it.packageName] = i }
                        } catch (e: Exception) {}
                    }
                }
            }
            apps = result
            isLoading = false
        }
    }

    LaunchedEffect(showSystemApps) { loadList() }

    // 搜索过滤
    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter { 
            it.appName.contains(searchQuery, ignoreCase = true) || 
            it.packageName.contains(searchQuery, ignoreCase = true) 
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(feature.title, color = textColor, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    // 右上角三个点菜单
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = textColor)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = surfaceColor
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (showSystemApps) "仅显示第三方应用" else "显示系统应用", color = textColor) },
                                onClick = {
                                    showSystemApps = !showSystemApps
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(bgColor)
        ) {
            // 精美的搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜索应用名称或包名...", color = subTextColor) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = subTextColor) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = subTextColor)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = surfaceColor,
                    unfocusedContainerColor = surfaceColor,
                    focusedBorderColor = primaryColor.copy(alpha = 0.5f),
                    unfocusedBorderColor = subTextColor.copy(alpha = 0.2f)
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() })
            )

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = primaryColor)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInnerPadding + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        AppCardItem(
                            app = app, 
                            icon = iconCache[app.packageName], 
                            textColor = textColor, 
                            subTextColor = subTextColor,
                            primaryColor = primaryColor,
                            surfaceColor = surfaceColor,
                            onClick = { selectedApp = app }
                        )
                    }
                }
            }
        }
    }

    // 弹窗处理逻辑（保持不变）
    if (selectedApp != null) {
        val options = when (feature) {
            IntegrationFeature.APP_MODE -> listOf("激进模式", "平衡模式", "省电模式")
            IntegrationFeature.APP_STATE -> listOf("停用(冻结)", "启用", "隐藏应用", "取消隐藏")
            IntegrationFeature.APP_COMPILE -> listOf("Speed", "Speed-Profile", "Verify", "Quicken", "重置编译")
            IntegrationFeature.APP_NETWORK_POLICY -> listOf("允许联网", "禁止联网")
            else -> emptyList()
        }

        ActionDialog(
            title = selectedApp!!.appName,
            options = options,
            isProcessing = isProcessing,
            onAction = { action ->
                isProcessing = true
                scope.launch {
                    val success = when (feature) {
                        IntegrationFeature.APP_MODE -> manager.setAppMode(selectedApp!!.packageName, action.replace("模式", ""))
                        IntegrationFeature.APP_STATE -> manager.setAppState(selectedApp!!.packageName, action)
                        IntegrationFeature.APP_COMPILE -> manager.compileApp(selectedApp!!.packageName, action)
                        IntegrationFeature.APP_NETWORK_POLICY -> manager.setNetworkPolicy(selectedApp!!, action == "允许联网")
                        else -> false
                    }
                    isProcessing = false
                    if (success) {
                        Toast.makeText(context, "操作成功", Toast.LENGTH_SHORT).show()
                        selectedApp = null
                    } else {
                        Toast.makeText(context, "失败: ${manager.lastError}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { selectedApp = null }
        )
    }
}

@Composable
fun AppCardItem(
    app: AppInfo, 
    icon: Drawable?, 
    textColor: androidx.compose.ui.graphics.Color,
    subTextColor: androidx.compose.ui.graphics.Color,
    primaryColor: androidx.compose.ui.graphics.Color,
    surfaceColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon.toBitmap(96, 96).asImageBitmap(), 
                    contentDescription = null, 
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Box(modifier = Modifier.size(48.dp).background(subTextColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp)))
            }
            
            Spacer(Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.appName, 
                        fontWeight = FontWeight.Bold, 
                        fontSize = 16.sp,
                        maxLines = 1, 
                        overflow = TextOverflow.Ellipsis, 
                        color = textColor
                    )
                    if (app.isSystem) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = primaryColor.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "系统", 
                                fontSize = 10.sp, 
                                color = primaryColor, 
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = app.packageName, 
                    style = MaterialTheme.typography.bodySmall, 
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = subTextColor
                )
            }
        }
    }
}