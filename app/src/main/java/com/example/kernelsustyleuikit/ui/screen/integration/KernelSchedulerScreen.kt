package com.example.kernelsustyleuikit.ui.screen.integration

import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import com.example.kernelsustyleuikit.data.repository.AppInfo
import com.example.kernelsustyleuikit.data.repository.IntegrationManager
import com.example.kernelsustyleuikit.data.repository.KernelEngineManager
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class AppFilter { ALL, SYSTEM, THIRD_PARTY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KernelSchedulerScreen(
    bottomInnerPadding: Dp,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val appManager = remember { IntegrationManager(context) }
    val engineManager = remember { KernelEngineManager(context) }
    val isMiuix = LocalUiMode.current == UiMode.Miuix

    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    var isEngineReady by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }

    var cpuUsage by remember { mutableStateOf("0%") }
    var migrationHistory by remember { mutableStateOf<List<Float>>(emptyList()) }

    var searchQuery by remember { mutableStateOf("") }
    var currentFilter by remember { mutableStateOf(AppFilter.ALL) }
    var menuExpanded by remember { mutableStateOf(false) }

    val iconCache = remember { mutableStateMapOf<String, Drawable>() }

    val bgColor = if (isMiuix) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.background
    val surfaceColor = if (isMiuix) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
    val textColor = if (isMiuix) MiuixTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = if (isMiuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary

    LaunchedEffect(Unit) {
        isEngineReady = engineManager.startEngine()
        if (isEngineReady) {
            // 👈 传入 true，现在代表加载全量应用（包含系统+第三方）
            apps = appManager.loadApps(true) 
            apps.forEach {
                if (!iconCache.containsKey(it.packageName)) {
                    try {
                        context.packageManager.getApplicationIcon(it.packageName).let { i -> iconCache[it.packageName] = i }
                    } catch (e: Exception) {}
                }
            }
        } else {
            Toast.makeText(context, "引擎启动失败", Toast.LENGTH_LONG).show()
        }
    }

    // 状态轮询
    LaunchedEffect(isEngineReady) {
        if (isEngineReady) {
            while (true) {
                cpuUsage = engineManager.getCpuUsage()
                
                val newData = engineManager.getMigrationData()
                if (newData.isNotEmpty()) {
                    val newList = migrationHistory.toMutableList()
                    newList.add(newData[0])
                    if (newList.size > 20) newList.removeAt(0)
                    migrationHistory = newList
                }
                
                delay(2000)
            }
        }
    }

    val filteredApps = apps.filter { app ->
        val matchesSearch = app.appName.contains(searchQuery, true) || app.packageName.contains(searchQuery, true)
        val matchesFilter = when (currentFilter) {
            AppFilter.ALL -> true
            AppFilter.SYSTEM -> app.isSystem
            AppFilter.THIRD_PARTY -> !app.isSystem
        }
        matchesSearch && matchesFilter
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("内核调度引擎", color = textColor, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).background(bgColor)
        ) {
            // 状态栏
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = primaryColor)
                    Spacer(Modifier.width(8.dp))
                    Text("守护进程运行中 (CPU: $cpuUsage)", color = primaryColor, fontWeight = FontWeight.Bold)
                }
                if (isEngineReady) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                engineManager.stopEngine()
                                isEngineReady = false
                                onBack()
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF64B5F6))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" 退出")
                    }
                }
            }

            // 迁核图表 (折线图)
            if (isEngineReady) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("实时总迁核次数趋势", fontSize = 12.sp, color = subTextColor)
                        Spacer(Modifier.height(8.dp))
                        MigrationChart(
                            data = migrationHistory, 
                            color = primaryColor, 
                            modifier = Modifier.fillMaxWidth().height(60.dp)
                        )
                    }
                }
            }

            // 搜索栏和筛选
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("搜索应用...", color = subTextColor) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = subTextColor) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = surfaceColor, unfocusedContainerColor = surfaceColor,
                        focusedBorderColor = primaryColor, unfocusedBorderColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() })
                )
                Spacer(Modifier.width(8.dp))
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = primaryColor)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = surfaceColor
                    ) {
                        DropdownMenuItem(text = { Text("全部应用") }, onClick = { currentFilter = AppFilter.ALL; menuExpanded = false })
                        DropdownMenuItem(text = { Text("仅系统应用") }, onClick = { currentFilter = AppFilter.SYSTEM; menuExpanded = false })
                        DropdownMenuItem(text = { Text("仅第三方应用") }, onClick = { currentFilter = AppFilter.THIRD_PARTY; menuExpanded = false })
                    }
                }
            }

            // 应用列表
            if (isEngineReady) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomInnerPadding + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Card(
                            onClick = { selectedApp = app },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = surfaceColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = iconCache[app.packageName]
                                if (icon != null) {
                                    Image(
                                        bitmap = icon.toBitmap(96, 96).asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Speed, contentDescription = null, tint = primaryColor, modifier = Modifier.size(40.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, color = textColor, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, color = subTextColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedApp != null) {
        SchedulerConfigDialog(
            app = selectedApp!!,
            isProcessing = isProcessing,
            onApply = { mask, nice ->
                isProcessing = true
                scope.launch {
                    val success = engineManager.applyScheduler(selectedApp!!.packageName, mask, nice)
                    isProcessing = false
                    if (success) {
                        Toast.makeText(context, "调度策略已下发", Toast.LENGTH_SHORT).show()
                        selectedApp = null
                    } else {
                        Toast.makeText(context, "失败: ${engineManager.lastError}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { selectedApp = null }
        )
    }
}

// 优化后的迁核折线图组件（加上了底线，减少突兀感）
@Composable
fun MigrationChart(data: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        // 画一条极淡的底线
        drawLine(
            color = color.copy(alpha = 0.1f),
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx()
        )
        
        if (data.isEmpty()) return@Canvas
        val maxVal = data.maxOrNull()?.coerceAtLeast(10f) ?: 10f 
        val stepX = size.width / 19f
        val path = Path()
        
        data.forEachIndexed { index, value ->
            val startIndex = 20 - data.size
            val x = (startIndex + index) * stepX
            val y = size.height - (value / maxVal * size.height)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 3.dp.toPx())
        )
        
        if (data.isNotEmpty()) {
            val lastVal = data.last()
            val lastY = size.height - (lastVal / maxVal * size.height)
            drawCircle(color = color, radius = 4.dp.toPx(), center = Offset(size.width, lastY))
        }
    }
}

@Composable
fun SchedulerConfigDialog(
    app: AppInfo,
    isProcessing: Boolean,
    onApply: (mask: Int, nice: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var mask by remember { mutableIntStateOf(240) }
    var nice by remember { mutableFloatStateOf(-10f) }
    
    val isMiuix = LocalUiMode.current == UiMode.Miuix
    val surfaceColor = if (isMiuix) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
    val textColor = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = if (isMiuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary

    Dialog(onDismissRequest = { if (!isProcessing) onDismiss() }) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = surfaceColor),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("调度配置: ${app.appName}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CPU 核心掩码", fontWeight = FontWeight.Medium, color = textColor)
                    Text("$mask (0x${Integer.toHexString(mask).uppercase()})", color = primaryColor, fontWeight = FontWeight.Bold)
                }
                
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mask == 15, 
                        onClick = { mask = 15 }, 
                        label = { Text("小核", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mask == 240, 
                        onClick = { mask = 240 }, 
                        label = { Text("大核", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mask == 255, 
                        onClick = { mask = 255 }, 
                        label = { Text("全部", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Slider(value = mask.toFloat(), onValueChange = { mask = it.toInt() }, valueRange = 1f..255f, colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor))
                
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Nice 优先级", fontWeight = FontWeight.Medium, color = textColor)
                    Text("${nice.toInt()}", color = primaryColor, fontWeight = FontWeight.Bold)
                }
                Text("越小优先级越高，-20 最高", fontSize = 12.sp, color = subTextColor)
                Slider(value = nice, onValueChange = { nice = it }, valueRange = -20f..19f, colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor))

                Spacer(Modifier.height(24.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !isProcessing) { Text("取消", color = textColor.copy(alpha = 0.7f)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(mask, nice.toInt()) },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                    ) {
                        if (isProcessing) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = surfaceColor, strokeWidth = 2.dp)
                        else Text("下发指令")
                    }
                }
            }
        }
    }
}