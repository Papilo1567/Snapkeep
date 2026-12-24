package com.snapkeep.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

object FloatingScreenshotOverlay {
    private const val TAG = "SnapKeepDelete"
    private var currentOverlayView: View? = null

    fun show(context: Context, filePath: String) {
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW permission not granted. Launching activity fallback.")
            ScreenshotOverlayActivity.launch(context, filePath)
            return
        }

        Handler(Looper.getMainLooper()).post {
            try {
                dismiss(context)

                val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val prefs = context.getSharedPreferences("snapkeep_service_prefs", Context.MODE_PRIVATE)
                var selectedMinutes = prefs.getLong("defaultMinutes", 1440L)

                val params = WindowManager.LayoutParams().apply {
                    type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    }
                    flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    format = PixelFormat.TRANSLUCENT
                    width = (context.resources.displayMetrics.widthPixels * 0.94).toInt()
                    height = WindowManager.LayoutParams.WRAP_CONTENT
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = 60
                }

                val container = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(36, 28, 36, 28)

                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#0F172A"))
                        cornerRadius = 40f
                        setStroke(2, Color.parseColor("#334155"))
                    }
                    elevation = 20f
                }

                // Header
                val header = TextView(context).apply {
                    text = "📸 New Screenshot Detected"
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(0, 0, 0, 4)
                }
                container.addView(header)

                val file = File(filePath)
                val subheader = TextView(context).apply {
                    text = file.name
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    setPadding(0, 0, 0, 20)
                }
                container.addView(subheader)

                // Row: Image Thumbnail + Timer Options
                val bodyRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, 0, 24)
                }

                val imageView = ImageView(context).apply {
                    if (file.exists()) {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(filePath, bounds)
                        val sampleSize = Math.max(1, Math.min(bounds.outWidth / 160, bounds.outHeight / 120))
                        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                        val bitmap = BitmapFactory.decodeFile(filePath, opts)
                        setImageBitmap(bitmap)
                    }
                    setLayoutParams(LinearLayout.LayoutParams(160, 120).apply {
                        rightMargin = 20
                    })
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    background = GradientDrawable().apply { cornerRadius = 20f }
                }
                bodyRow.addView(imageView)

                val pillsColumn = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setLayoutParams(LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                }

                val pillsLabel = TextView(context).apply {
                    text = "Auto-Delete Timer:"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 12f
                    setPadding(0, 0, 0, 8)
                }
                pillsColumn.addView(pillsLabel)

                val pillsRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                }

                val options = listOf(
                    Triple("15m", 15L, "15 mins"),
                    Triple("1h", 60L, "1 hour"),
                    Triple("24h", 1440L, "24 hours"),
                    Triple("7d", 10080L, "7 days")
                )

                val pillButtons = mutableListOf<Button>()

                fun updatePillStyles() {
                    pillButtons.forEachIndexed { idx, btn ->
                        val opt = options[idx]
                        val isSelected = opt.second == selectedMinutes
                        btn.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#94A3B8"))
                        btn.background = GradientDrawable().apply {
                            setColor(if (isSelected) Color.parseColor("#0EA5E9") else Color.parseColor("#1E293B"))
                            cornerRadius = 16f
                            if (!isSelected) setStroke(1, Color.parseColor("#334155"))
                        }
                    }
                }

                options.forEachIndexed { idx, opt ->
                    val btn = Button(context).apply {
                        text = opt.first
                        textSize = 11f
                        isAllCaps = false
                        setLayoutParams(LinearLayout.LayoutParams(0, 80, 1f).apply {
                            if (idx < options.size - 1) rightMargin = 6
                        })
                        setPadding(0, 0, 0, 0)
                        setOnClickListener {
                            selectedMinutes = opt.second
                            updatePillStyles()
                        }
                    }
                    pillButtons.add(btn)
                    pillsRow.addView(btn)
                }
                updatePillStyles()

                pillsColumn.addView(pillsRow)
                bodyRow.addView(pillsColumn)
                container.addView(bodyRow)

                // Action Buttons Row
                val actionRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 3f
                }

                fun createActionBtn(label: String, bgColor: Int, textColor: Int): Button {
                    return Button(context).apply {
                        text = label
                        textSize = 12f
                        setTextColor(textColor)
                        isAllCaps = false
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        background = GradientDrawable().apply {
                            setColor(bgColor)
                            cornerRadius = 20f
                        }
                        setPadding(4, 0, 4, 0)
                    }
                }

                val btnKeep = createActionBtn("Keep Forever", Color.parseColor("#334155"), Color.WHITE).apply {
                    setLayoutParams(LinearLayout.LayoutParams(0, 108, 1f).apply { rightMargin = 8 })
                    setOnClickListener {
                        Log.d(TAG, "User clicked Keep Forever for $filePath")
                        dismiss(context)
                    }
                }

                val btnAutoDelete = createActionBtn("Auto-Delete", Color.parseColor("#0EA5E9"), Color.WHITE).apply {
                    setLayoutParams(LinearLayout.LayoutParams(0, 108, 1f).apply { rightMargin = 8 })
                    setOnClickListener {
                        val label = options.find { it.second == selectedMinutes }?.third ?: "$selectedMinutes mins"
                        scheduleAutoDelete(context, filePath, selectedMinutes)
                        Toast.makeText(context, "Scheduled to delete in $label", Toast.LENGTH_SHORT).show()
                        dismiss(context)
                    }
                }

                val btnDeleteNow = createActionBtn("Delete Now", Color.parseColor("#DC2626"), Color.WHITE).apply {
                    setLayoutParams(LinearLayout.LayoutParams(0, 108, 1f))
                    setOnClickListener {
                        ScreenshotDeleter.deleteScreenshot(context, filePath)
                        Toast.makeText(context, "Screenshot deleted", Toast.LENGTH_SHORT).show()
                        dismiss(context)
                    }
                }

                actionRow.addView(btnKeep)
                actionRow.addView(btnAutoDelete)
                actionRow.addView(btnDeleteNow)
                container.addView(actionRow)

                try {
                    windowManager.addView(container, params)
                    currentOverlayView = container
                    Log.d(TAG, "True native WindowManager overlay successfully added to screen.")
                } catch (e: Exception) {
                    Log.e(TAG, "Error adding overlay view to WindowManager: ${e.message}", e)
                    // Fallback to overlay activity
                    ScreenshotOverlayActivity.launch(context, filePath)
                    return@post
                }

                // Auto-dismiss after 15 seconds
                Handler(Looper.getMainLooper()).postDelayed({
                    if (currentOverlayView == container) {
                        dismiss(context)
                    }
                }, 15000)

            } catch (e: Exception) {
                Log.e(TAG, "Error showing FloatingScreenshotOverlay: ${e.message}", e)
            }
        }
    }

    private fun scheduleAutoDelete(context: Context, filePath: String, delayMinutes: Long) {
        val delaySeconds = delayMinutes * 60L
        DeletionScheduler.scheduleDeletion(context, filePath, delaySeconds)
        Log.d(TAG, "Scheduled auto-deletion via DeletionScheduler for $filePath in $delayMinutes mins")
    }

    fun dismiss(context: Context) {
        currentOverlayView?.let { view ->
            try {
                val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                windowManager.removeView(view)
                Log.d(TAG, "FloatingScreenshotOverlay dismissed.")
            } catch (e: Exception) {
                Log.w(TAG, "Error removing FloatingScreenshotOverlay view: ${e.message}")
            } finally {
                currentOverlayView = null
            }
        }
    }
}
