package com.example.kernelsustyleuikit.ui.screen.integration

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.kernelsustyleuikit.data.repository.IntegrationManager
import com.example.kernelsustyleuikit.data.repository.ProcessInfo
import com.example.kernelsustyleuikit.ui.LocalUiMode
import com.example.kernelsustyleuikit.ui.UiMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessManagerScreen(
    bottomInnerPadding: Dp,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val manager = remember { IntegrationManager(context) }
    val isMiuix = LocalUiMode.current == UiMode.Miuix

    var processes by remember { mutableStateOf<List<ProcessInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedProcess by remember { mutableStateOf<ProcessInfo?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // 动态主题颜色
    val bgColor = if (isMiuix) MiuixTheme.colorScheme.background else MaterialTheme.colorScheme.background
    val surfaceColor = if (isMiuix) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
    val textColor = if (isMiuix) MiuixTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = if (isMiuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary

    LaunchedEffect(Unit) {
        while (true) {
            processes = manager.loadProcesses()
            isLoading = false
            delay(3000)
        }
    }

    val filteredProcesses = remember(processes, searchQuery) {
        if (searchQuery.isBlank()) processes
        else processes.filter { 
            it.appName.contains(searchQuery, ignoreCase = true) || 
            it.packageName.contains(searchQuery, ignoreCase = true) ||
            it.pid.contains(searchQuery)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("应用进程管理", color = textColor, fontWeight = FontWeight.Bold) },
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
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(bgColor)
        ) {
            // 搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜索进程名、包名或 PID...", color = subTextColor) },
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
                    items(filteredProcesses, key = { it.pid }) { proc ->
                        ProcessCardItem(
                            proc = proc,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            primaryColor = primaryColor,
                            surfaceColor = surfaceColor,
                            onClick = { selectedProcess = proc }
                        )
                    }
                }
            }
        }
    }

    // 弹窗处理
    if (selectedProcess != null) {
        val options = listOf("杀掉进程", "限制内存", "提升优先级", "暂停进程", "恢复进程")
        ActionDialog(
            title = selectedProcess!!.appName,
            options = options,
            isProcessing = isProcessing,
            onAction = { action ->
                isProcessing = true
                scope.launch {
                    val success = manager.manageProcess(selectedProcess!!.packageName, selectedProcess!!.pid, action)
                    isProcessing = false
                    if (success) {
                        Toast.makeText(context, "操作成功", Toast.LENGTH_SHORT).show()
                        selectedProcess = null
                        processes = manager.loadProcesses()
                    } else {
                        Toast.makeText(context, "失败: ${manager.lastError}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { selectedProcess = null }
        )
    }
}

@Composable
fun ProcessCardItem(
    proc: ProcessInfo,
    textColor: Color,
    subTextColor: Color,
    primaryColor: Color,
    surfaceColor: Color,
    onClick: () -> Unit
) {
    val memMb = (proc.rss.toLongOrNull() ?: 0L) / 1024
    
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
            if (proc.icon != null) {
                Image(
                    bitmap = proc.icon.toBitmap(96, 96).asImageBitmap(), 
                    contentDescription = null, 
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Box(
                    modifier = Modifier.size(48.dp).background(subTextColor.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, tint = subTextColor)
                }
            }
            
            Spacer(Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = proc.appName, 
                    fontWeight = FontWeight.Bold, 
                    fontSize = 16.sp,
                    maxLines = 1, 
                    overflow = TextOverflow.Ellipsis, 
                    color = textColor
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "PID: ${proc.pid}", 
                        style = MaterialTheme.typography.bodySmall, 
                        color = subTextColor
                    )
                    Spacer(Modifier.width(12.dp))
                    // 内存使用高亮显示
                    Surface(
                        color = if (memMb > 300) MaterialTheme.colorScheme.errorContainer else primaryColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "内存: ${memMb} MB",
                            fontSize = 10.sp,
                            color = if (memMb > 300) MaterialTheme.colorScheme.error else primaryColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}