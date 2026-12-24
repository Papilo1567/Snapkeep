package com.snapkeep.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.io.File
import java.util.concurrent.TimeUnit

class ScreenshotOverlayActivity : AppCompatActivity() {

    private var selectedMinutes: Long = 1440L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filePath = intent.getStringExtra(EXTRA_FILE_PATH) ?: run {
            finish()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 32, 40, 32)

            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 40f
                setStroke(2, Color.parseColor("#334155"))
            }
            background = bg
        }

        val titleView = TextView(this).apply {
            text = "📸 New Screenshot Detected"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }
        container.addView(titleView)

        val file = File(filePath)
        if (file.exists()) {
            val imageView = ImageView(this).apply {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(filePath, bounds)
                val sampleSize = Math.max(1, Math.min(bounds.outWidth / 300, bounds.outHeight / 300))
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                setImageBitmap(BitmapFactory.decodeFile(filePath, opts))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    260
                ).apply { bottomMargin = 20 }
                scaleType = ImageView.ScaleType.FIT_CENTER
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = 20f }
            }
            container.addView(imageView)
        }

        // Timer options row
        val pillsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 24)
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
            val btn = Button(this).apply {
                text = opt.first
                textSize = 12f
                isAllCaps = false
                setLayoutParams(LinearLayout.LayoutParams(0, 90, 1f).apply {
                    if (idx < options.size - 1) rightMargin = 8
                })
                setOnClickListener {
                    selectedMinutes = opt.second
                    updatePillStyles()
                }
            }
            pillButtons.add(btn)
            pillsRow.addView(btn)
        }
        updatePillStyles()
        container.addView(pillsRow)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun createBtn(txt: String, bgColor: Int): Button {
            return Button(this).apply {
                text = txt
                setTextColor(Color.WHITE)
                isAllCaps = false
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = GradientDrawable().apply {
                    setColor(bgColor)
                    cornerRadius = 20f
                }
            }
        }

        val btnKeep = createBtn("Keep", Color.parseColor("#334155")).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 12 }
            setOnClickListener { finish() }
        }

        val btnAutoDelete = createBtn("Auto-Delete", Color.parseColor("#0EA5E9")).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 12 }
            setOnClickListener {
                val delaySeconds = selectedMinutes * 60L
                val workRequest = OneTimeWorkRequestBuilder<ScreenshotDeletionWorker>()
                    .setInputData(workDataOf(ScreenshotDeletionWorker.KEY_FILE_PATH to filePath))
                    .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(applicationContext).enqueue(workRequest)
                finish()
            }
        }

        val btnDeleteNow = createBtn("Delete Now", Color.parseColor("#DC2626")).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                ScreenshotDeleter.deleteScreenshot(this@ScreenshotOverlayActivity, filePath)
                finish()
            }
        }

        buttonRow.addView(btnKeep)
        buttonRow.addView(btnAutoDelete)
        buttonRow.addView(btnDeleteNow)
        container.addView(buttonRow)

        setContentView(container)
    }

    companion object {
        private const val EXTRA_FILE_PATH = "extra_file_path"

        fun launch(context: Context, filePath: String) {
            val intent = Intent(context, ScreenshotOverlayActivity::class.java).apply {
                putExtra(EXTRA_FILE_PATH, filePath)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        }
    }
}
