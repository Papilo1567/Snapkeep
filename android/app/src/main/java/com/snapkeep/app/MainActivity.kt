package com.snapkeep.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import com.getcapacitor.BridgeActivity

class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(ScreenshotManagerPlugin::class.java)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
    }
}
