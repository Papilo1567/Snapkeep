package com.snapkeep.app

import android.content.Context

object ScreenshotOverlayManager {
    fun showOverlay(context: Context, filePath: String) {
        FloatingScreenshotOverlay.show(context, filePath)
    }

    fun dismissOverlay(context: Context) {
        FloatingScreenshotOverlay.dismiss(context)
    }
}
