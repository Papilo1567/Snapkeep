package com.snapkeep.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

@CapacitorPlugin(name = "ScreenshotManager")
class ScreenshotManagerPlugin : Plugin() {

    override fun load() {
        super.load()
        instance = this
    }

    @PluginMethod
    override fun checkPermissions(call: PluginCall) {
        val context = context
        val hasOverlay = Settings.canDrawOverlays(context)
        val hasStorage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager() ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val hasNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val result = JSObject().apply {
            put("hasStoragePermission", hasStorage)
            put("hasOverlayPermission", hasOverlay)
            put("hasNotificationPermission", hasNotification)
            put("isServiceRunning", ScreenshotWatcherService.isRunning)
        }
        call.resolve(result)
    }

    @PluginMethod
    fun requestNotificationPermission(call: PluginCall) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
            }
        }
        val ret = JSObject().apply {
            put("requested", true)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun requestStoragePermission(call: PluginCall) {
        val context = context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:" + context.packageName)
                }
                activity.startActivity(intent)
            } catch (e: Exception) {
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                activity.startActivity(intent)
            }
        } else {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:" + context.packageName)
            }
            activity.startActivity(intent)
        }

        val ret = JSObject().apply {
            put("requested", true)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun requestOverlayPermission(call: PluginCall) {
        val context = context
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.packageName)
            )
            activity.startActivity(intent)
        } catch (e: Exception) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            activity.startActivity(intent)
        }

        val ret = JSObject().apply {
            put("requested", true)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun startService(call: PluginCall) {
        val context = context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
            }
        }

        val intent = Intent(context, ScreenshotWatcherService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }

        val ret = JSObject().apply {
            put("success", true)
            put("running", true)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun stopService(call: PluginCall) {
        val context = context
        val intent = Intent(context, ScreenshotWatcherService::class.java)
        context.stopService(intent)

        val ret = JSObject().apply {
            put("success", true)
            put("running", false)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun isServiceRunning(call: PluginCall) {
        val ret = JSObject().apply {
            put("running", ScreenshotWatcherService.isRunning)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun deleteFile(call: PluginCall) {
        val filePath = call.getString("filePath") ?: call.getString("path")
        if (filePath.isNullOrEmpty()) {
            call.reject("filePath parameter is required")
            return
        }

        val deleted = ScreenshotDeleter.deleteScreenshot(context, filePath)
        val ret = JSObject().apply {
            put("success", deleted)
            put("filePath", filePath)
        }
        call.resolve(ret)
    }

    @PluginMethod
    fun scheduleDeletion(call: PluginCall) {
        val filePath = call.getString("filePath") ?: call.getString("path")
        val delaySeconds = call.getLong("delaySeconds") ?: 30L

        if (filePath.isNullOrEmpty()) {
            call.reject("filePath parameter is required")
            return
        }

        DeletionScheduler.scheduleDeletion(context, filePath, delaySeconds)

        val ret = JSObject().apply {
            put("success", true)
            put("scheduled", true)
            put("filePath", filePath)
            put("delaySeconds", delaySeconds)
        }
        call.resolve(ret)
    }

    companion object {
        private var instance: ScreenshotManagerPlugin? = null

        fun notifyScreenshotDetected(filePath: String) {
            instance?.let { plugin ->
                val data = JSObject().apply {
                    put("filePath", filePath)
                    put("timestamp", System.currentTimeMillis())
                }
                plugin.notifyListeners("onScreenshotDetected", data)
            }
        }
    }
}
