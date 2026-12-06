package com.example.kernelsustyleuikit.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppInfo(
    val packageName: String,
    val appName: String,
    val isSystem: Boolean,
    val uid: Int
)

data class ProcessInfo(
    val pid: String,
    val packageName: String,
    val appName: String,
    val rss: String,
    val icon: Drawable?
)

class IntegrationManager(private val context: Context) {

    @Volatile
    var lastError: String? = null
        private set

    private fun shizukuReady(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { false }

    private fun shizukuProcess(cmd: String): Process? = try {
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
    } catch (e: Throwable) { null }

    private fun runCmd(cmd: String): String {
        lastError = null
        if (shizukuReady()) {
            val p = shizukuProcess(cmd)
            if (p != null) {
                try {
                    val out = p.inputStream.bufferedReader().use { it.readText() }
                    val err = p.errorStream.bufferedReader().use { it.readText() }
                    if (p.waitFor() == 0) return out
                    lastError = "Shizuku: ${err.take(100)}"
                } catch (e: Throwable) { lastError = e.message }
            }
        }
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = p.inputStream.bufferedReader().use { it.readText() }
            val err = p.errorStream.bufferedReader().use { it.readText() }
            if (p.waitFor() == 0) out else {
                lastError = "Root: ${err.take(100)}"
                ""
            }
        } catch (e: Throwable) {
            lastError = e.message
            ""
        }
    }

    private fun runCmdOk(cmd: String): Boolean {
        lastError = null
        runCmd(cmd)
        return lastError == null
    }

    // ======== 核心修复：使用 Shell 命令绕过包可见性限制 ========
    suspend fun loadApps(includeSystem: Boolean): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val list = mutableListOf<AppInfo>()
        
        // -3 代表只获取第三方应用，-s 代表只获取系统应用
        val cmd = if (includeSystem) "pm list packages -s" else "pm list packages -3"
        val output = runCmd(cmd)
        
        val packageNames = output.lines()
            .map { it.removePrefix("package:") }
            .filter { it.isNotBlank() }

        for (pkgName in packageNames) {
            if (pkgName == context.packageName) continue
            try {
                // 拿到包名后，再通过 PackageManager 获取具体信息
                val appInfo = pm.getApplicationInfo(pkgName, 0)
                val isSystem = (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                
                // 如果是获取第三方(includeSystem=false)，跳过被误判的系统应用
                if (!includeSystem && isSystem) continue

                list.add(
                    AppInfo(
                        packageName = pkgName,
                        appName = pm.getApplicationLabel(appInfo).toString(),
                        isSystem = isSystem,
                        uid = appInfo.uid
                    )
                )
            } catch (e: Exception) {
                // 极少数系统底层组件无法获取 Label，忽略
            }
        }
        list.distinctBy { it.packageName }.sortedBy { it.appName }
    }

    suspend fun loadProcesses(): List<ProcessInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val processList = mutableListOf<ProcessInfo>()
        
        val psOutput = runCmd("ps -A -o pid,rss,args")
        val lines = psOutput.lines().drop(1)

        for (line in lines) {
            val parts = line.trim().split("\\s+".toRegex())
            if (parts.size >= 3) {
                val pid = parts[0]
                val rss = parts[1]
                val processName = parts[2]
                
                if (processName.contains(".") && !processName.startsWith("/")) {
                    val pkgName = processName.substringBefore(":")
                    try {
                        val appInfo = pm.getApplicationInfo(pkgName, 0)
                        val appName = pm.getApplicationLabel(appInfo).toString()
                        val icon = try { pm.getApplicationIcon(pkgName) } catch (e: Exception) { null }
                        processList.add(ProcessInfo(pid, pkgName, "$appName ($processName)", rss, icon))
                    } catch (e: Exception) {
                        processList.add(ProcessInfo(pid, pkgName, processName, rss, null))
                    }
                }
            }
        }
        processList.distinctBy { it.pid }.sortedByDescending { it.rss.toLongOrNull() ?: 0L }
    }

    suspend fun setAppMode(packageName: String, mode: String): Boolean = withContext(Dispatchers.IO) {
        val bucket = when (mode) {
            "激进" -> "active"
            "平衡" -> "working_set"
            "省电" -> "restricted"
            else -> "working_set"
        }
        runCmdOk("am set-standby-bucket $packageName $bucket\ncmd appops set $packageName RUN_IN_BACKGROUND allow")
    }

    suspend fun setAppState(packageName: String, state: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (state) {
            "停用(冻结)" -> "pm disable-user --user 0 $packageName"
            "启用" -> "pm enable --user 0 $packageName"
            "隐藏应用" -> "pm hide $packageName"
            "取消隐藏" -> "pm unhide $packageName"
            else -> return@withContext false
        }
        runCmdOk(cmd)
    }

    suspend fun compileApp(packageName: String, mode: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (mode) {
            "Speed" -> "cmd package compile -m speed -f $packageName"
            "Speed-Profile" -> "cmd package compile -m speed-profile -f $packageName"
            "Verify" -> "cmd package compile -m verify -f $packageName"
            "Quicken" -> "cmd package compile -m quicken -f $packageName"
            "重置编译" -> "cmd package compile --reset $packageName"
            else -> return@withContext false
        }
        runCmdOk(cmd)
    }

    suspend fun setNetworkPolicy(app: AppInfo, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val cmd = if (enabled) {
            "cmd appops set ${app.packageName} INTERNET allow\ncmd netpolicy remove restrict-background-whitelist ${app.uid}"
        } else {
            "cmd appops set ${app.packageName} INTERNET ignore\ncmd netpolicy add restrict-background-whitelist ${app.uid}"
        }
        runCmdOk(cmd)
    }

    suspend fun manageProcess(pid: String, action: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (action) {
            "杀掉进程" -> "kill -9 $pid"
            "限制内存" -> "echo 1000 > /proc/$pid/oom_score_adj"
            "提升优先级" -> "renice -n -15 -p $pid"
            "暂停进程" -> "kill -STOP $pid"
            "恢复进程" -> "kill -CONT $pid"
            else -> return@withContext false
        }
        runCmdOk(cmd)
    }
}