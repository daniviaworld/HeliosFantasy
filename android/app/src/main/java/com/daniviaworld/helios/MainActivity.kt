package com.daniviaworld.helios

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    private var permCb: ((Boolean) -> Unit)? = null
    private val permAsk = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> permCb?.invoke(ok); permCb = null }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33) Push.askPerm = { cb -> permCb = cb; permAsk.launch(Manifest.permission.POST_NOTIFICATIONS) }
        takeTag(intent)
        enableEdgeToEdge()
        setContent { App() }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); takeTag(intent); Push.openTag() }
    private fun takeTag(i: Intent?) { i?.getStringExtra("tag")?.let { Push.pendingTag = it } }
    override fun onDestroy() { if (Push.askPerm != null) Push.askPerm = null; super.onDestroy() }
    override fun onResume() { super.onResume(); Ui.fg = true; Cloud.onResume(); try { Ui.signCheck() } catch (e: Exception) {}; if (Push.on && !Push.allowed()) { Push.on = false; render() } }
    override fun onPause() { super.onPause(); Ui.fg = false; Cloud.saveNow() }
}
