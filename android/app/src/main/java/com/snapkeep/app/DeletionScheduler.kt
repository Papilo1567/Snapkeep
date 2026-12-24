package com.snapkeep.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object DeletionScheduler {
    private const val TAG = "SnapKeepDelete"

    fun scheduleDeletion(context: Context, filePath: String, delaySeconds: Long) {
        val appContext = context.applicationContext
        val triggerAtMillis = System.currentTimeMillis() + (delaySeconds * 1000L)

        Log.d(TAG, "Scheduling deletion for file: $filePath in $delaySeconds seconds ($triggerAtMillis ms)")

        // 1. Save to SharedPreferences queue
        val queuePrefs = appContext.getSharedPreferences("snapkeep_queue_prefs", Context.MODE_PRIVATE)
        queuePrefs.edit().putLong("delete_at_$filePath", triggerAtMillis).apply()

        // 2. Schedule via WorkManager
        try {
            val workRequest = OneTimeWorkRequestBuilder<ScreenshotDeletionWorker>()
                .setInputData(workDataOf(ScreenshotDeletionWorker.KEY_FILE_PATH to filePath))
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(appContext).enqueue(workRequest)
            Log.d(TAG, "WorkManager deletion enqueued for $filePath")
        } catch (e: Exception) {
            Log.e(TAG, "Error enqueueing WorkManager task: ${e.message}", e)
        }

        // 3. Schedule via AlarmManager backup (vital for TECNO HiOS / aggressive battery managers)
        try {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(appContext, ExactDeleteReceiver::class.java).apply {
                action = ExactDeleteReceiver.ACTION_EXACT_DELETE
                putExtra(ExactDeleteReceiver.EXTRA_FILE_PATH, filePath)
            }

            val requestCode = (filePath.hashCode() and 0x7FFF)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    Log.d(TAG, "AlarmManager setExactAndAllowWhileIdle set for $filePath")
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    Log.d(TAG, "AlarmManager setAndAllowWhileIdle (fallback) set for $filePath")
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                Log.d(TAG, "AlarmManager setExactAndAllowWhileIdle set for $filePath")
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                Log.d(TAG, "AlarmManager setExact set for $filePath")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error setting AlarmManager exact alarm: ${e.message}", e)
        }
    }
}
