package com.daniviaworld.helios

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ctx = applicationContext
        enableEdgeToEdge()
        setContent { App() }
    }
    override fun onResume() { super.onResume(); Cloud.onResume() }
    override fun onPause() { super.onPause(); Cloud.saveNow() }
}
