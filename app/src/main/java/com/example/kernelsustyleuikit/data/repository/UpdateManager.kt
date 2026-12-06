package com.example.kernelsustyleuikit.data.repository

import com.example.kernelsustyleuikit.ui.util.LatestVersionInfo
import t3sdk.T3Verify

object UpdateManager {
    private var t3Verify: T3Verify? = null

    private fun initT3() {
        if (t3Verify != null) return
        try {
            val verify = T3Verify()
            verify.init(
                "none",
                "42B54517CA8C3067",
                "E0993DD0069B79B2",
                "none",
                "8a200ca1ea8976773794f4bf2355870b",
                "CxXuHo1kBypM5Qdi2Sm6YbZgNEcLOUT7R/s3qVDrtj4PFh9nafew0AJGlzv+I8KW"
            )
            verify.setCheckUpdateCode("2CEC85AA69C0F8D4")
            t3Verify = verify
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun checkUpdate(localVersionCode: Long): LatestVersionInfo {
        initT3()
        val verify = t3Verify ?: return LatestVersionInfo()

        return try {
            val result = verify.checkUpdate(localVersionCode.toString())
            if (result.success && result.hasUpdate) {
                val newVersionCode = result.version?.toIntOrNull() ?: 0
                
                LatestVersionInfo(
                    versionCode = newVersionCode,
                    downloadUrl = result.upurl ?: "",
                    changelog = result.uplog ?: "暂无更新说明"
                )
            } else {
                LatestVersionInfo()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            LatestVersionInfo()
        }
    }
}