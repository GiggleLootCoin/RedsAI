package com.example.core.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.network.ConnectivityMonitor
import com.example.domain.model.DeviceCapability

class DeviceCapabilityDetector(
    private val context: Context,
    private val connectivityMonitor: ConnectivityMonitor,
) {
    fun detectAll(): List<DeviceCapability> {
        val pm = context.packageManager
        val hasMic = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        val micPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            notificationsEnabled
        }

        val freeStorageMb = try {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBytes / (1024L * 1024L))
        } catch (_: Exception) {
            -1L
        }

        val online = connectivityMonitor.isOnline.value
        val networkLabel = connectivityMonitor.currentNetworkLabel()

        return listOf(
            DeviceCapability(
                id = "local_storage",
                name = "Local-First SQLite Storage",
                hardwareAvailable = true,
                permissionOrReady = freeStorageMb != 0L,
                detail = if (freeStorageMb >= 0) "${freeStorageMb} MB available on device" else "Ready",
            ),
            DeviceCapability(
                id = "network",
                name = "Network Connectivity",
                hardwareAvailable = true,
                permissionOrReady = online,
                detail = networkLabel,
            ),
            DeviceCapability(
                id = "microphone",
                name = "Smart Multi-Mic Auto-Detection",
                hardwareAvailable = hasMic,
                permissionOrReady = hasMic && micPerm,
                detail = when {
                    !hasMic -> "No hardware mic · Adaptive text/TTS voice mode active"
                    micPerm -> "Auto-scans all device mics & routes to a working mic"
                    else -> "Permission needed to auto-detect & switch to a working mic"
                },
            ),
            DeviceCapability(
                id = "camera",
                name = "Photo & Vision Analysis",
                hardwareAvailable = true,
                permissionOrReady = true,
                detail = "Ready via zero-permission Photo Picker (Chat & Memory Vault)",
            ),
            DeviceCapability(
                id = "notifications",
                name = "Notifications",
                hardwareAvailable = true,
                permissionOrReady = notifPerm && notificationsEnabled,
                detail = if (notifPerm && notificationsEnabled) "Enabled" else "Optional · Disabled",
            ),
        )
    }
}
