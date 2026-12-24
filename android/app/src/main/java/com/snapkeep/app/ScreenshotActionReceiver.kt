package com.snapkeep.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast

class ScreenshotActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val filePath = intent.getStringExtra(EXTRA_FILE_PATH) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 2001)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (action) {
            ACTION_AUTO_DELETE -> {
                val prefs = context.getSharedPreferences("snapkeep_service_prefs", Context.MODE_PRIVATE)
                val defaultMinutes = prefs.getLong("defaultMinutes", 1440L)
                val delaySeconds = defaultMinutes * 60L

                DeletionScheduler.scheduleDeletion(context, filePath, delaySeconds)

                val label = when (defaultMinutes) {
                    15L -> "15 mins"
                    60L -> "1 hour"
                    1440L -> "24 hours"
                    10080L -> "7 days"
                    else -> "$defaultMinutes mins"
                }

                Toast.makeText(context, "Scheduled auto-deletion in $label", Toast.LENGTH_SHORT).show()
                Log.d("SnapKeepDelete", "Notification action AUTO_DELETE executed for $filePath in $defaultMinutes mins")
                notificationManager.cancel(notificationId)
            }

            ACTION_KEEP_FOREVER -> {
                Toast.makeText(context, "Screenshot kept", Toast.LENGTH_SHORT).show()
                Log.d("SnapKeepDelete", "Notification action KEEP_FOREVER executed for $filePath")
                notificationManager.cancel(notificationId)
            }
        }
    }

    companion object {
        const val ACTION_AUTO_DELETE = "com.snapkeep.app.ACTION_AUTO_DELETE"
        const val ACTION_KEEP_FOREVER = "com.snapkeep.app.ACTION_KEEP_FOREVER"
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
