package com.example.kernelsustyleuikit.permission

data class PermissionState(
    val storage: Boolean = false,
    val notification: Boolean = false,
    val shizuku: Boolean = false,
    val batteryWhitelist: Boolean = false,
    val overlay: Boolean = false,
    val root: Boolean = false, // 新增：Root 权限状态
) {
    val requiredGranted: Boolean
        // 注意：这里【没有】包含 root，所以 root 是否授权不影响 requiredGranted
        get() = storage && notification && shizuku && batteryWhitelist
}