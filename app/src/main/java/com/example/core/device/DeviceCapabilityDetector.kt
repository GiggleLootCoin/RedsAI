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
        val hasCamera = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val cameraPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED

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
                name = "Microphone (Live Voice Chat)",
                hardwareAvailable = hasMic,
                permissionOrReady = hasMic && micPerm,
                detail = when {
                    !hasMic -> "No hardware mic · Adaptive text/TTS voice mode active"
                    micPerm -> "Hardware present · Live Voice Chat ready"
                    else -> "Hardware present · Tap Live Chat to enable hands-free voice"
                },
            ),
            DeviceCapability(
                id = "camera",
                name = "Camera (Phase 2 Vision)",
                hardwareAvailable = hasCamera,
                permissionOrReady = hasCamera && cameraPerm,
                detail = when {
                    !hasCamera -> "No camera hardware detected"
                    cameraPerm -> "Hardware present · Permission granted"
                    else -> "Hardware present · Permission deferred until Phase 2"
                },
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
