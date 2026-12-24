package com.snapkeep.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.File

class ScreenshotWatcherService : Service() {

    private var serviceStartTimeSeconds: Long = 0L
    private val processedPaths = mutableSetOf<String>()
    private var contentObserver: ContentObserver? = null
    private val fileObservers = mutableListOf<FileObserver>()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences

    private val checkRunnable = Runnable {
        checkForNewScreenshot()
    }

    override fun onCreate() {
        super.onCreate()
        serviceStartTimeSeconds = System.currentTimeMillis() / 1000L
        Log.d("SnapKeep", "ScreenshotWatcherService onCreate initialized at timestamp $serviceStartTimeSeconds.")
        isRunning = true

        prefs = getSharedPreferences("snapkeep_service_prefs", Context.MODE_PRIVATE)
        val savedPaths = prefs.getStringSet("processed_paths_set", emptySet()) ?: emptySet()
        processedPaths.addAll(savedPaths)

        startForegroundServiceWithNotification()
        registerScreenshotObserver()
        startFileObservers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("SnapKeep", "ScreenshotWatcherService onStartCommand called.")
        isRunning = true
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("SnapKeep", "ScreenshotWatcherService onDestroy called.")
        isRunning = false
        handler.removeCallbacks(checkRunnable)
        unregisterScreenshotObserver()
        stopFileObservers()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundServiceWithNotification() {
        val channelId = "screenshot_watcher_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Screenshot Watcher Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps SnapKeep active to detect new screenshots"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("SnapKeep Active")
            .setContentText("Monitoring for new screenshots...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startFileObservers() {
        stopFileObservers()

        val pathsToWatch = mutableListOf<File>()

        // Standard OEM screenshot directories
        pathsToWatch.add(File("/storage/emulated/0/Pictures/Screenshots"))
        pathsToWatch.add(File("/storage/emulated/0/DCIM/Screenshots"))

        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        if (picturesDir != null) {
            pathsToWatch.add(File(picturesDir, "Screenshots"))
            pathsToWatch.add(File(picturesDir, "ScreenCapture"))
        }

        val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        if (dcimDir != null) {
            pathsToWatch.add(File(dcimDir, "Screenshots"))
            pathsToWatch.add(File(dcimDir, "ScreenCapture"))
        }

        val distinctDirs = pathsToWatch.distinctBy { it.absolutePath }

        for (dir in distinctDirs) {
            try {
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                if (dir.exists()) {
                    val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO
                    val observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        object : FileObserver(dir, mask) {
                            override fun onEvent(event: Int, path: String?) {
                                handleFileObserverEvent(dir, event, path)
                            }
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        object : FileObserver(dir.absolutePath, mask) {
                            override fun onEvent(event: Int, path: String?) {
                                handleFileObserverEvent(dir, event, path)
                            }
                        }
                    }
                    observer.startWatching()
                    fileObservers.add(observer)
                    Log.d("SnapKeep", "FileObserver attached to: ${dir.absolutePath}")
                }
            } catch (e: Exception) {
                Log.e("SnapKeep", "Failed to start FileObserver for ${dir.absolutePath}: ${e.message}")
            }
        }
    }

    private fun stopFileObservers() {
        fileObservers.forEach { observer ->
            try {
                observer.stopWatching()
            } catch (e: Exception) {
                Log.e("SnapKeep", "Error stopping FileObserver: ${e.message}")
            }
        }
        fileObservers.clear()
    }

    private fun handleFileObserverEvent(parentDir: File, event: Int, fileName: String?) {
        if (fileName.isNullOrEmpty()) return
        if (fileName.startsWith(".")) return

        val lower = fileName.lowercase()
        val isImage = lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
        if (!isImage) return

        val file = File(parentDir, fileName)
        Log.d("SnapKeep", "FileObserver event ($event) detected for file: ${file.absolutePath}")

        handler.postDelayed({
            processDetectedScreenshotFile(file.absolutePath, -1L)
        }, 300)
    }

    private fun registerScreenshotObserver() {
        contentObserver = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                Log.d("SnapKeep", "ContentObserver onChange triggered for URI: $uri")
                handler.removeCallbacks(checkRunnable)
                handler.postDelayed(checkRunnable, 500)
            }
        }

        contentObserver?.let { observer ->
            try {
                contentResolver.registerContentObserver(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    true,
                    observer
                )
                contentResolver.registerContentObserver(
                    MediaStore.Images.Media.INTERNAL_CONTENT_URI,
                    true,
                    observer
                )
                Log.d("SnapKeep", "ContentObserver registered on MediaStore URIs with notifyForDescendants = true")
            } catch (e: Exception) {
                Log.e("SnapKeep", "Error registering ContentObserver: ${e.message}")
            }
        }
    }

    private fun unregisterScreenshotObserver() {
        contentObserver?.let { observer ->
            try {
                contentResolver.unregisterContentObserver(observer)
            } catch (e: Exception) {
                Log.e("SnapKeep", "Error unregistering ContentObserver: ${e.message}")
            }
            contentObserver = null
        }
    }

    private fun checkForNewScreenshot() {
        val projectionList = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Images.Media.RELATIVE_PATH)
            projectionList.add(MediaStore.Images.Media.IS_PENDING)
        }

        val projection = projectionList.toTypedArray()
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"

        try {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                val dataIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val dateAddedIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH) else -1
                val pendingIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Images.Media.IS_PENDING) else -1

                var count = 0
                while (cursor.moveToNext() && count < 5) {
                    count++
                    val id = if (idIdx != -1) cursor.getLong(idIdx) else -1L
                    val filePath = if (dataIdx != -1) cursor.getString(dataIdx) else null
                    val fileName = if (nameIdx != -1) cursor.getString(nameIdx) else null
                    val relPath = if (relPathIdx != -1) cursor.getString(relPathIdx) else null
                    val dateAddedSec = if (dateAddedIdx != -1) cursor.getLong(dateAddedIdx) else 0L
                    val isPending = if (pendingIdx != -1) cursor.getInt(pendingIdx) else 0

                    if (isPending != 0) {
                        Log.d("SnapKeep", "Image $id is still pending writing (IS_PENDING = 1), skipping")
                        continue
                    }

                    val isMatch = isScreenshotPath(filePath) || isScreenshotPath(fileName) || isScreenshotPath(relPath)

                    if (isMatch && filePath != null) {
                        processDetectedScreenshotFile(filePath, dateAddedSec)
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SnapKeep", "Error querying MediaStore for screenshots: ${e.message}", e)
        }
    }

    private fun processDetectedScreenshotFile(filePath: String, dateAddedSeconds: Long) {
        if (processedPaths.contains(filePath)) {
            Log.d("SnapKeep", "Skipping already processed screenshot: $filePath")
            return
        }

        val file = File(filePath)
        if (!file.exists() || file.length() == 0L) {
            Log.d("SnapKeep", "Detected file does not exist or is empty: $filePath")
            return
        }

        // Filter out old screenshots taken before the service was started
        val fileModifiedSeconds = file.lastModified() / 1000L
        val minAllowedTime = serviceStartTimeSeconds - 2L // 2 sec grace margin

        val isDateAddedOld = dateAddedSeconds > 0L && dateAddedSeconds < minAllowedTime
        val isLastModifiedOld = fileModifiedSeconds > 0L && fileModifiedSeconds < minAllowedTime

        if (isDateAddedOld || isLastModifiedOld) {
            Log.d("SnapKeep", "Skipping old screenshot created before service started: $filePath (File modified: $fileModifiedSeconds, MediaStore date: $dateAddedSeconds, Service start: $serviceStartTimeSeconds)")
            return
        }

        Log.d("SnapKeep", "New screenshot detected! Path: $filePath")
        processedPaths.add(filePath)

        // Persist processed set to SharedPreferences
        try {
            prefs.edit().putStringSet("processed_paths_set", HashSet(processedPaths)).apply()
        } catch (e: Exception) {
            Log.w("SnapKeep", "Error saving processed paths: ${e.message}")
        }

        // 1. Attempt true native WindowManager overlay on top of any app
        FloatingScreenshotOverlay.show(this, filePath)

        // 2. Always fire High-Priority Heads-Up Banner Notification with direct action buttons
        showHeadsUpNotification(filePath)

        // 3. Notify active web plugin if connected
        ScreenshotManagerPlugin.notifyScreenshotDetected(filePath)
    }

    private fun showHeadsUpNotification(filePath: String) {
        try {
            val channelId = "snapkeep_alerts"
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Screenshot Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High priority alerts for newly captured screenshots"
                    enableVibration(true)
                    enableLights(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val notificationId = 2000 + (filePath.hashCode() and 0x7FFF)

            // Content Intent: Open MainActivity
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("filePath", filePath)
            }
            val contentPendingIntent = PendingIntent.getActivity(
                this,
                notificationId,
                mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Auto Delete Action
            val autoDeleteIntent = Intent(this, ScreenshotActionReceiver::class.java).apply {
                action = ScreenshotActionReceiver.ACTION_AUTO_DELETE
                putExtra(ScreenshotActionReceiver.EXTRA_FILE_PATH, filePath)
                putExtra(ScreenshotActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val autoDeletePendingIntent = PendingIntent.getBroadcast(
                this,
                notificationId + 1,
                autoDeleteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Keep Forever Action
            val keepIntent = Intent(this, ScreenshotActionReceiver::class.java).apply {
                action = ScreenshotActionReceiver.ACTION_KEEP_FOREVER
                putExtra(ScreenshotActionReceiver.EXTRA_FILE_PATH, filePath)
                putExtra(ScreenshotActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val keepPendingIntent = PendingIntent.getBroadcast(
                this,
                notificationId + 2,
                keepIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Decode image thumbnail
            val file = File(filePath)
            var thumbnail: Bitmap? = null
            if (file.exists()) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(filePath, bounds)
                val sampleSize = Math.max(1, Math.min(bounds.outWidth / 400, bounds.outHeight / 400))
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                thumbnail = BitmapFactory.decodeFile(filePath, opts)
            }

            val builder = NotificationCompat.Builder(this, channelId)
                .setContentTitle("📸 New Screenshot Captured")
                .setContentText("Tap to set timer or select an action below")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setDefaults(Notification.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .addAction(
                    android.R.drawable.ic_menu_delete,
                    "Auto-Delete (Default Timer)",
                    autoDeletePendingIntent
                )
                .addAction(
                    android.R.drawable.ic_menu_save,
                    "Keep Forever",
                    keepPendingIntent
                )

            if (thumbnail != null) {
                builder.setLargeIcon(thumbnail)
                builder.setStyle(NotificationCompat.BigPictureStyle().bigPicture(thumbnail).bigLargeIcon(null as Bitmap?))
            }

            notificationManager.notify(notificationId, builder.build())
            Log.d("SnapKeep", "Heads-up alert notification posted for $filePath (NotificationId: $notificationId)")
        } catch (e: Exception) {
            Log.e("SnapKeep", "Error showing heads-up notification: ${e.message}", e)
        }
    }

    private fun isScreenshotPath(path: String?): Boolean {
        if (path.isNullOrEmpty()) return false
        val lower = path.lowercase()
        return lower.contains("screenshot") ||
                lower.contains("screen_shot") ||
                lower.contains("screenshots") ||
                lower.contains("screencapture")
    }

    companion object {
        private const val NOTIFICATION_ID = 1001

        var isRunning: Boolean = false
            private set
    }
}
