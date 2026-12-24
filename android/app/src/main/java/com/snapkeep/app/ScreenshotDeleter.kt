package com.snapkeep.app

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import java.io.File

object ScreenshotDeleter {
    private const val TAG = "SnapKeepDelete"

    /**
     * Deletes a screenshot file permanently from filesystem and MediaStore,
     * cleans up queue preferences, and notifies MediaScannerConnection so the gallery refreshes instantly.
     */
    fun deleteScreenshot(context: Context, filePath: String): Boolean {
        var deleted = false
        val file = File(filePath)

        Log.d(TAG, "Starting bulletproof deletion for file: $filePath")

        // 1. Direct filesystem deletion
        try {
            if (file.exists()) {
                deleted = file.delete()
                Log.d(TAG, "File.delete() result for $filePath: $deleted")
            } else {
                Log.d(TAG, "File does not exist on filesystem: $filePath")
                deleted = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in File.delete() for $filePath: ${e.message}")
        }

        // 2. MediaStore DB deletion
        try {
            val resolver: ContentResolver = context.contentResolver
            val contentUri: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

            val selection = "${MediaStore.Images.Media.DATA} = ?"
            val selectionArgs = arrayOf(filePath)
            val rowsDeleted = resolver.delete(contentUri, selection, selectionArgs)

            if (rowsDeleted > 0) {
                deleted = true
                Log.d(TAG, "MediaStore entry deleted by DATA path for $filePath ($rowsDeleted rows)")
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Search by display name if DATA match returned 0
                val name = file.name
                val relSelection = "${MediaStore.Images.Media.DISPLAY_NAME} = ?"
                val cursor = resolver.query(
                    contentUri,
                    arrayOf(MediaStore.Images.Media._ID),
                    relSelection,
                    arrayOf(name),
                    null
                )
                cursor?.use { c ->
                    if (c.moveToFirst()) {
                        val idIndex = c.getColumnIndex(MediaStore.Images.Media._ID)
                        if (idIndex != -1) {
                            val id = c.getLong(idIndex)
                            val itemUri = ContentUris.withAppendedId(contentUri, id)
                            val count = resolver.delete(itemUri, null, null)
                            if (count > 0) {
                                deleted = true
                                Log.d(TAG, "Deleted MediaStore itemUri by DISPLAY_NAME: $itemUri")
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore deletion attempt for $filePath failed: ${e.message}")
        }

        // 3. Clean up queue preferences
        try {
            val queuePrefs = context.getSharedPreferences("snapkeep_queue_prefs", Context.MODE_PRIVATE)
            queuePrefs.edit().remove("delete_at_$filePath").apply()
        } catch (e: Exception) {
            Log.w(TAG, "Error removing $filePath from queue prefs: ${e.message}")
        }

        // 4. Trigger MediaScannerConnection so Gallery reflects deletion immediately
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(filePath),
                null
            ) { path, uri ->
                Log.d(TAG, "MediaScanner scan completed for $path (URI: $uri)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error running MediaScannerConnection for $filePath: ${e.message}")
        }

        Log.d(TAG, "Final deletion status for $filePath: $deleted")
        return deleted
    }
}
