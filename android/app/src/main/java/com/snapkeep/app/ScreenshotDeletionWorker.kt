package com.snapkeep.app

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ScreenshotDeletionWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val filePath = inputData.getString(KEY_FILE_PATH)
        if (filePath.isNullOrEmpty()) {
            Log.e(TAG, "No file path provided to ScreenshotDeletionWorker")
            return Result.failure()
        }

        Log.d(TAG, "WorkManager timer expired. Executing silent deletion for file: $filePath")
        val success = ScreenshotDeleter.deleteScreenshot(context, filePath)

        return if (success) {
            Log.d(TAG, "Successfully deleted screenshot: $filePath")
            Result.success()
        } else {
            Log.w(TAG, "Deletion failed for $filePath, will retry if possible")
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "ScreenshotDeletionWorker"
        const val KEY_FILE_PATH = "file_path"
    }
}
