package com.example.kernelsustyleuikit.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class PrivacyProtectionManager(private val context: Context) {

    companion object {
        private const val TAG = "PrivacyProtection"
    }

    private val whiteList = listOf("com.tencent.mm", "com.tencent.mobileqq")
    private val carrierApp = "com.mobiletools.systemhelper"

    @Volatile
    var lastError: String? = null
        private set

    fun diagnoseShizuku(): String {
        val alive = try { Shizuku.pingBinder() } catch (e: Throwable) { false }
        if (!alive) return "Shizuku 服务未运行，请打开 Shizuku 并启动服务"
        val granted = try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (e: Throwable) { false }
        if (!granted) return "Shizuku 未授权，请在 Shizuku 里允许本应用"
        return "Shizuku 已就绪"
    }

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
                    lastError = "Shizuku 失败：${err.take(100)}"
                } catch (e: Throwable) { lastError = "读取失败：${e.message}" }
            }
        }
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = p.inputStream.bufferedReader().use { it.readText() }
            val err = p.errorStream.bufferedReader().use { it.readText() }
            if (p.waitFor() == 0) out else {
                lastError = "Root 失败：${err.take(100)}"
                ""
            }
        } catch (e: Throwable) {
            lastError = "Root 异常：${e.message}"
            ""
        }
    }

    private fun runCmdOk(cmd: String): Boolean {
        lastError = null
        runCmd(cmd)
        return lastError == null
    }

    // ================= 1. 隐私优化 =================
    suspend fun freezeCarrierApp(): Boolean = withContext(Dispatchers.IO) {
        val check = runCmd("pm list packages | grep \"$carrierApp\"")
        if (check.isBlank()) return@withContext true
        runCmdOk("pm disable-user --user 0 $carrierApp")
    }

    suspend fun unfreezeCarrierApp(): Boolean = withContext(Dispatchers.IO) {
        runCmdOk("pm enable --user 0 $carrierApp")
    }

    suspend fun denyMotionAndAutoStart(): Boolean = withContext(Dispatchers.IO) {
        val whiteCase = whiteList.joinToString("|") { "\"$it\"" }
        val script = """
            for pkg in ${'$'}(pm list packages -3 | sed 's/^package://'); do
              case "${'$'}pkg" in
                com.android.*|com.miui.*|com.mi.*|com.oppo.*|com.coloros.*|com.samsung.*|com.huawei.*|com.honor.*|com.vivo.*|com.oneplus.*|com.google.*|com.android.shell) continue ;;
              esac
              cmd appops set "${'$'}pkg" android:body_sensors ignore
              case "${'$'}pkg" in
                $whiteCase)
                  cmd appops set "${'$'}pkg" AUTO_START allow; cmd appops set "${'$'}pkg" 10007 allow ;;
                *)
                  cmd appops set "${'$'}pkg" AUTO_START ignore; cmd appops set "${'$'}pkg" 10007 ignore ;;
              esac
            done
        """.trimIndent()
        runCmd(script); true
    }

    suspend fun optimizePrivacy(onProgress: (String) -> Unit, onComplete: (Boolean) -> Unit) = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) { onProgress("处理运营商与自启动…") }
        val a = freezeCarrierApp()
        val b = denyMotionAndAutoStart()
        withContext(Dispatchers.Main) { onComplete(a && b) }
    }

    // ================= 2. 高刷控制 =================
    suspend fun setRefreshRate(rate: Int): Boolean = withContext(Dispatchers.IO) {
        if (rate == 0) {
            runCmd("settings delete system peak_refresh_rate; settings put system min_refresh_rate 0.0")
        } else {
            runCmd("settings put system peak_refresh_rate $rate.0; settings put system min_refresh_rate $rate.0")
        }
        lastError == null
    }

    // ================= 3. 小墓碑 =================
    suspend fun setTombstone(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val state = if (enabled) "enabled" else "disabled"
        runCmd("settings put global cached_apps_freezer $state")
        lastError == null
    }

    // ================= 4. 电竞引擎 =================
    suspend fun setEsportsMode(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (enabled) {
            val script = """
                settings put global game_mode_tem 0
                settings put global background_process_limit 6
                settings put global debug.hwui.skip_frames 0
                settings put global persist.sys.ui.hw 1
                settings put global game_driver_mode 1
                settings put global debug.sf.latch_unsignaled 1
                settings put global debug.gralloc.enable_fb_ubwc 1
                settings put global debug.sf.enable_gl_backpressure 1
                settings put global debug.sf.disable_backpressure 0
                settings put global debug.gralloc.ubwc_override 1
                settings put global activity_manager.strict_up_to_date 0
                setprop debug.sf.latch_unsignaled 1 2>/dev/null
                setprop debug.sf.enable_gl_backpressure 1 2>/dev/null
            """.trimIndent()
            runCmd(script)
        } else {
            val script = """
                settings delete global game_mode_tem
                settings delete global background_process_limit
                settings put global debug.hwui.skip_frames 1
                settings put global persist.sys.ui.hw 0
                settings put global game_driver_mode 0
                settings put global debug.sf.latch_unsignaled 0
                settings put global debug.sf.enable_gl_backpressure 0
                setprop debug.sf.latch_unsignaled 0 2>/dev/null
                setprop debug.sf.enable_gl_backpressure 0 2>/dev/null
            """.trimIndent()
            runCmd(script)
        }
        lastError == null
    }

    // ================= 5. 触控优化 =================
    suspend fun setTouchOptimization(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (enabled) {
            runCmd("settings put secure long_press_timeout 450")
        } else {
            runCmd("settings put secure long_press_timeout 400")
        }
        lastError == null
    }

    // ================= 6. 极限后台回收 =================
    suspend fun setBackgroundOptimizer(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val scriptPath = "/data/adb/service.d/swap_opt.sh"
        if (enabled) {
            val script = """
                #!/system/bin/sh
                exec>/dev/null 2>&1
                iorenice ${'$'}${'$'} 7 idle
                renice -n 19 -p ${'$'}${'$'}
                while :; do
                  mem_total=${'$'}(awk '/MemTotal/ {print ${'$'}2}' /proc/meminfo)  
                  mem_avail=${'$'}(awk '/MemAvailable/ {print ${'$'}2}' /proc/meminfo)  
                  mem_pct=${'$'}(( (mem_total - mem_avail) * 100 / mem_total ))  
                  sleep_time=60    
                  if [ "${'$'}mem_pct" -gt 65 ] && [ "${'$'}mem_pct" -le 72 ]; then  
                      compact_done=0  
                      for pid in ${'$'}(ps -o pid,user,pcy | awk '/u0_.*bg/ {print ${'$'}1}'); do  
                          cmd activity compact full "${'$'}pid" && compact_done=1  
                          cmd activity compact native full "${'$'}pid" && compact_done=1  
                      done  
                      cmd activity compact system && compact_done=1  
                      [ "${'$'}compact_done" -eq 1 ] && sleep_time=90  
                  elif [ "${'$'}mem_pct" -gt 72 ]; then  
                      force_done=0  
                      cmd package list packages --user 0 -3 | cut -d: -f2 > /tmp/user_pkgs.txt  
                      ps -o pid,user,pcy | awk '/u0_.*bg/ {print ${'$'}1}' | xargs -r -n1 -P4 sh -c '
                          pid="${'$'}1"  
                          [ -r "/proc/${'$'}pid/cmdline" ] || exit 0  
                          pkg=${'$'}(tr "\0" "\n" < /proc/${'$'}pid/cmdline | head -n1)  
                          grep -qx "${'$'}pkg" /tmp/user_pkgs.txt || exit 0  
                          cmd activity force-stop "${'$'}pkg" && echo 1 >> /tmp/force_flag  
                      ' _  
                      [ -f /tmp/force_flag ] && force_done=1 && rm -f /tmp/force_flag  
                      [ "${'$'}force_done" -eq 1 ] && sleep_time=120  
                  fi  
                  sleep "${'$'}sleep_time"  
                done
            """.trimIndent()
            runCmd("echo '$script' > $scriptPath; chmod 755 $scriptPath; nohup $scriptPath >/dev/null 2>&1 &")
        } else {
            runCmd("rm -f $scriptPath; pkill -f swap_opt.sh")
        }
        lastError == null
    }

    // ================= 7. 临时垃圾深度清理 =================
    suspend fun cleanTempFiles(): Boolean = withContext(Dispatchers.IO) {
        val script = """
            rm -rf /data/local/tmp/*.log
            rm -rf /data/local/tmp/*tmp*
            rm -rf /data/log/*.old
            rm -rf /data/local/tmp/usap_backup*
        """.trimIndent()
        runCmd(script)
        lastError == null
    }

    // ================= 8. USAP 内存加速 =================
    suspend fun setUsapAcceleration(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (enabled) {
            // 读取物理内存计算档位
            val memtotalKb = runCmd("awk '/MemTotal/{print \$2}' /proc/meminfo").trim().toLongOrNull() ?: 0L
            val memGb = if (memtotalKb > 0) ((memtotalKb + 524288) / 1048576).toInt() else 8
            
            val (minPool, maxPool, delay, bgLimit) = when {
                memGb >= 24 -> listOf("128", "2048", "0", "64")
                memGb >= 20 -> listOf("112", "1792", "0", "56")
                memGb >= 16 -> listOf("96", "1536", "0", "48")
                memGb >= 12 -> listOf("64", "1024", "0", "32")
                memGb >= 8  -> listOf("48", "768", "500", "24")
                memGb >= 6  -> listOf("32", "512", "1000", "16")
                else        -> listOf("24", "384", "2000", "12")
            }
            
            val script = """
                cmd device_config put runtime_native usap_pool_enabled true
                cmd device_config put runtime_native usap_pool_size_min $minPool
                cmd device_config put runtime_native usap_pool_size_max $maxPool
                cmd device_config put runtime_native usap_pool_refill_delay_ms $delay
                settings put global background_process_limit $bgLimit
            """.trimIndent()
            runCmd(script)
        } else {
            val script = """
                cmd device_config delete runtime_native usap_pool_enabled
                cmd device_config delete runtime_native usap_pool_size_min
                cmd device_config delete runtime_native usap_pool_size_max
                cmd device_config delete runtime_native usap_pool_refill_delay_ms
                settings delete global background_process_limit
            """.trimIndent()
            runCmd(script)
        }
        lastError == null
    }

    // ================= 9. 底层帧同步调优 =================
    suspend fun setFrameSyncTuning(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (enabled) {
            val fpsStr = runCmd("dumpsys display | grep -oE 'fps=[0-9]+' | cut -d= -f2 | sort -n | tail -n 1").trim()
            val fps = fpsStr.toIntOrNull()?.takeIf { it > 0 } ?: 120
            val frameNs = 1000000000L / fps
            val appDuration = (frameNs * 95 / 100).toString()
            val sfDuration = (frameNs * 85 / 100).toString()
            val appPhase = (-frameNs * 95 / 100).toString()
            val sfPhase = (-frameNs * 85 / 100).toString()
            
            val script = """
                setprop debug.sf.early.app.duration $appDuration
                setprop debug.sf.earlyGl.app.duration $appDuration
                setprop debug.sf.high_fps.early.app.duration $appDuration
                setprop debug.sf.high_fps.earlyGl.app.duration $appDuration
                setprop debug.sf.high_fps.late.app.duration $appDuration
                setprop debug.sf.late.app.duration $appDuration
                setprop debug.sf.early.sf.duration $sfDuration
                setprop debug.sf.earlyGl.sf.duration $sfDuration
                setprop debug.sf.high_fps.early.sf.duration $sfDuration
                setprop debug.sf.high_fps.earlyGl.sf.duration $sfDuration
                setprop debug.sf.high_fps.late.sf.duration $sfDuration
                setprop debug.sf.late.sf.duration $sfDuration
                setprop debug.sf.earlyGl_app_phase_offset_ns $appPhase
                setprop debug.sf.early_app_phase_offset_ns $appPhase
                setprop debug.sf.high_fps_earlyGl_app_phase_offset_ns $appPhase
                setprop debug.sf.high_fps_early_app_phase_offset_ns $appPhase
                setprop debug.sf.high_fps_late_app_phase_offset_ns $appPhase
                setprop debug.sf.late_app_phase_offset_ns $appPhase
                setprop debug.sf.earlyGl_phase_offset_ns $sfPhase
                setprop debug.sf.early_phase_offset_ns $sfPhase
                setprop debug.sf.high_fps_earlyGl_phase_offset_ns $sfPhase
                setprop debug.sf.high_fps_early_phase_offset_ns $sfPhase
                setprop debug.sf.high_fps_late_phase_offset_ns $sfPhase
                setprop debug.sf.late_phase_offset_ns $sfPhase
            """.trimIndent()
            runCmd(script)
        } else {
            val script = """
                setprop debug.sf.early.app.duration ""
                setprop debug.sf.earlyGl.app.duration ""
                setprop debug.sf.high_fps.early.app.duration ""
                setprop debug.sf.high_fps.earlyGl.app.duration ""
                setprop debug.sf.high_fps.late.app.duration ""
                setprop debug.sf.late.app.duration ""
                setprop debug.sf.early.sf.duration ""
                setprop debug.sf.earlyGl.sf.duration ""
                setprop debug.sf.high_fps.early.sf.duration ""
                setprop debug.sf.high_fps.earlyGl.sf.duration ""
                setprop debug.sf.high_fps.late.sf.duration ""
                setprop debug.sf.late.sf.duration ""
                setprop debug.sf.earlyGl_app_phase_offset_ns ""
                setprop debug.sf.early_app_phase_offset_ns ""
                setprop debug.sf.high_fps_earlyGl_app_phase_offset_ns ""
                setprop debug.sf.high_fps_early_app_phase_offset_ns ""
                setprop debug.sf.high_fps_late_app_phase_offset_ns ""
                setprop debug.sf.late_app_phase_offset_ns ""
                setprop debug.sf.earlyGl_phase_offset_ns ""
                setprop debug.sf.early_phase_offset_ns ""
                setprop debug.sf.high_fps_earlyGl_phase_offset_ns ""
                setprop debug.sf.high_fps_early_phase_offset_ns ""
                setprop debug.sf.high_fps_late_phase_offset_ns ""
                setprop debug.sf.late_phase_offset_ns ""
            """.trimIndent()
            runCmd(script)
        }
        lastError == null
    }

    // ================= 10. 原生性能模式 =================
    fun openNativePerformanceMode(): Boolean {
        return try {
            val intent = Intent().apply {
                component = android.content.ComponentName(
                    "com.android.settings",
                    "com.android.settings.fuelgauge.PowerModeSettings"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    // ================= 11. Xyv 游戏温控调优 =================
    suspend fun setXyvThermalTuning(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (enabled) {
            // 开启时：解除后台限制，强制高性能/游戏模式，写入调优参数
            val script = """
                settings put global game_mode_tem 1
                settings put global background_process_limit 16
                settings put global persist.sys.ui.hw 1
                settings put global debug.sf.latch_unsignaled 1
                cmd device_config put runtime_native usap_pool_enabled true
            """.trimIndent()
            runCmd(script)
        } else {
            // 关闭时：恢复平衡状态
            val script = """
                settings delete global game_mode_tem
                settings delete global background_process_limit
                settings put global persist.sys.ui.hw 0
                settings put global debug.sf.latch_unsignaled 0
            """.trimIndent()
            runCmd(script)
        }
        lastError == null
    }
}