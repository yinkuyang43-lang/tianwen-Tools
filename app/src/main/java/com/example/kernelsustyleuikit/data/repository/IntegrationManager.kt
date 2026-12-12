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

    private fun isShizukuReady(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { false }

    private fun isRootReady(): Boolean {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val out = p.inputStream.bufferedReader().use { it.readText() }
            p.waitFor()
            out.contains("uid=0")
        } catch (e: Exception) {
            false
        }
    }

    private fun runRootCmd(cmd: String): String {
        lastError = null
        if (!isRootReady()) {
            lastError = "未获取 Root 权限"
            return ""
        }
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = p.inputStream.bufferedReader().use { it.readText() }
            val err = p.errorStream.bufferedReader().use { it.readText() }
            if (p.waitFor() == 0) out else {
                lastError = "Root 执行失败: ${err.take(100)}"
                ""
            }
        } catch (e: Throwable) {
            lastError = "Root 异常: ${e.message}"
            ""
        }
    }

    private fun runShizukuCmd(cmd: String): String {
        lastError = null
        if (!isShizukuReady()) {
            lastError = "未获取 Shizuku 权限或服务未启动"
            return ""
        }
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
            
            if (p != null) {
                val out = p.inputStream.bufferedReader().use { it.readText() }
                val err = p.errorStream.bufferedReader().use { it.readText() }
                if (p.waitFor() == 0) out else {
                    lastError = "Shizuku 执行失败: ${err.take(100)}"
                    ""
                }
            } else {
                lastError = "Shizuku 无法创建进程"
                ""
            }
        } catch (e: Throwable) {
            lastError = "Shizuku 异常: ${e.message}"
            ""
        }
    }

    private fun runCmd(cmd: String): String {
        if (isShizukuReady()) {
            val out = runShizukuCmd(cmd)
            if (lastError == null) return out
        }
        if (isRootReady()) {
            val out = runRootCmd(cmd)
            if (lastError == null) return out
        }
        return ""
    }

    // ✅ 修复：完全摒弃 Shell 命令，改用原生 PackageManager，100% 稳定获取全量应用
    suspend fun loadApps(includeSystem: Boolean): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val list = mutableListOf<AppInfo>()
        
        val installedApps = pm.getInstalledApplications(0)
        
        for (appInfo in installedApps) {
            val pkgName = appInfo.packageName
            if (pkgName == context.packageName) continue // 排除自己
            
            val isSystem = (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            
            // 如果 includeSystem 为 false (仅第三方)，且当前是系统应用，则跳过
            if (!includeSystem && isSystem) continue

            list.add(
                AppInfo(
                    packageName = pkgName,
                    appName = pm.getApplicationLabel(appInfo).toString(),
                    isSystem = isSystem,
                    uid = appInfo.uid
                )
            )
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
        runCmd("am set-standby-bucket $packageName $bucket\ncmd appops set $packageName RUN_IN_BACKGROUND allow")
        lastError == null
    }

    suspend fun setAppState(packageName: String, state: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (state) {
            "停用(冻结)" -> "pm disable-user --user 0 $packageName"
            "启用" -> "pm enable --user 0 $packageName"
            "隐藏应用" -> "pm hide $packageName"
            "取消隐藏" -> "pm unhide $packageName"
            else -> return@withContext false
        }
        runCmd(cmd)
        lastError == null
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
        runCmd(cmd)
        lastError == null
    }

    suspend fun setNetworkPolicy(app: AppInfo, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val cmd = if (enabled) {
            "cmd appops set ${app.packageName} INTERNET allow\ncmd netpolicy remove restrict-background-whitelist ${app.uid}"
        } else {
            "cmd appops set ${app.packageName} INTERNET ignore\ncmd netpolicy add restrict-background-whitelist ${app.uid}"
        }
        runCmd(cmd)
        lastError == null
    }

    suspend fun manageProcess(packageName: String, pid: String, action: String): Boolean = withContext(Dispatchers.IO) {
        val cmd: String
        var requireRoot = false

        when (action) {
            "杀掉进程" -> {
                cmd = "am force-stop $packageName"
            }
            "限制内存" -> {
                cmd = "echo 1000 > /proc/$pid/oom_score_adj"
                requireRoot = true
            }
            "提升优先级" -> {
                cmd = "renice -n -15 -p $pid"
                requireRoot = true
            }
            "暂停进程" -> {
                cmd = "kill -STOP $pid"
                requireRoot = true
            }
            "恢复进程" -> {
                cmd = "kill -CONT $pid"
                requireRoot = true
            }
            else -> return@withContext false
        }

        if (requireRoot) {
            if (!isRootReady()) {
                lastError = "该操作需要 Root 权限，Shizuku 无法完成"
                return@withContext false
            }
            runRootCmd(cmd)
        } else {
            if (isShizukuReady()) {
                runShizukuCmd(cmd)
            } else if (isRootReady()) {
                runRootCmd(cmd)
            } else {
                lastError = "需要 Shizuku 或 Root 权限"
                return@withContext false
            }
        }

        return@withContext lastError == null
    }
}