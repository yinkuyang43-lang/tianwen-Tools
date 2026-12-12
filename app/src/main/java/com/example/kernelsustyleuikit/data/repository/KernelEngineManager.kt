package com.example.kernelsustyleuikit.data.repository

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class KernelEngineManager(private val context: Context) {
    private val socketPath = "/data/local/tmp/kernel_engine.sock"
    private val enginePath = File(context.filesDir, "kernel_engine").absolutePath

    @Volatile
    var lastError: String? = null
        private set

    suspend fun startEngine(): Boolean = withContext(Dispatchers.IO) {
        try {
            val destFile = File(enginePath)
            if (!destFile.exists()) {
                context.assets.open("kernel_engine").use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
            }

            val cmd = "chmod 755 $enginePath && $enginePath -d"
            val process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val finished = process.waitFor(3, TimeUnit.SECONDS)
            
            if (finished && process.exitValue() == 0) {
                lastError = null
                true
            } else {
                val errorMsg = process.inputStream.bufferedReader().readText()
                lastError = "引擎启动报错: ${errorMsg.ifBlank { "超时" }.take(80)}"
                false
            }
        } catch (e: Exception) {
            lastError = "异常: ${e.message}"
            false
        }
    }

    suspend fun sendCommand(command: String): String? = withContext(Dispatchers.IO) {
        try {
            // 使用 root 权限通过 nc 发送指令
            val cmd = "echo -n '$command' | timeout 2 nc -U $socketPath"
            val process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            if (process.waitFor(3, TimeUnit.SECONDS)) {
                process.inputStream.bufferedReader().readText()
            } else {
                process.destroy()
                lastError = "通信超时"
                null
            }
        } catch (e: Exception) {
            lastError = "通信异常: ${e.message}"
            null
        }
    }

    suspend fun applyScheduler(packageName: String, cpuMask: Int, nice: Int): Boolean {
        val resp = sendCommand("bind|$packageName|$cpuMask|$nice")
        return resp?.startsWith("OK") == true
    }

    suspend fun stopEngine(): Boolean = withContext(Dispatchers.IO) {
        try {
            // 先发送 exit，再强杀以防万一
            ProcessBuilder("su", "-c", "echo -n 'exit' | nc -U $socketPath").start().waitFor(2, TimeUnit.SECONDS)
            ProcessBuilder("su", "-c", "pkill -f kernel_engine").start().waitFor()
            true
        } catch (e: Exception) {
            false
        }
    }

    // 获取当前引擎的 CPU 占用率
    suspend fun getCpuUsage(): String = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("su", "-c", "top -b -n 1 | grep kernel_engine | head -n 1 | awk '{print \$9}'").start()
            val out = process.inputStream.bufferedReader().readText().trim()
            if (out.isEmpty()) "0%" else "$out%"
        } catch (e: Exception) {
            "0%"
        }
    }

    // 解析 C++ status 返回值，获取所有被调度应用的总迁核次数
    suspend fun getMigrationData(): List<Float> = withContext(Dispatchers.IO) {
        val resp = sendCommand("status")
        var totalMigrations = 0f
        
        if (resp != null && resp.startsWith("STATUS")) {
            // 格式: STATUS|包名1:PID1:迁核数1|包名2:PID2:迁核数2
            val parts = resp.split("|")
            for (i in 1 until parts.size) {
                val info = parts[i].split(":")
                if (info.size >= 3) {
                    val migrations = info[2].toFloatOrNull() ?: 0f
                    totalMigrations += migrations // 把所有被调度应用的迁核数加起来
                }
            }
        }
        
        // 返回单次数据，由 UI 层维护历史列表
        listOf(totalMigrations)
    }
}