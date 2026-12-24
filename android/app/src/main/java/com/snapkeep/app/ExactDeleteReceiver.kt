package com.snapkeep.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class ExactDeleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_EXACT_DELETE) return

        val filePath = intent.getStringExtra(EXTRA_FILE_PATH)
        if (filePath.isNullOrEmpty()) {
            Log.e(TAG, "ExactDeleteReceiver received empty filePath")
            return
        }

        Log.d(TAG, "ExactDeleteReceiver fired for file: $filePath")
        val deleted = ScreenshotDeleter.deleteScreenshot(context, filePath)

        // Remove from SharedPreferences pending queue
        try {
            val queuePrefs = context.getSharedPreferences("snapkeep_queue_prefs", Context.MODE_PRIVATE)
            queuePrefs.edit().remove("delete_at_$filePath").apply()
        } catch (e: Exception) {
            Log.w(TAG, "Error updating pending queue prefs: ${e.message}")
        }

        Log.d(TAG, "ExactDeleteReceiver execution result for $filePath: $deleted")
    }

    companion object {
        private const val TAG = "SnapKeepDelete"
        const val ACTION_EXACT_DELETE = "com.snapkeep.app.ACTION_EXACT_DELETE"
        const val EXTRA_FILE_PATH = "extra_file_path"
    }
}
