package com.code7.kidsstories

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.code7.kidsstories.pack.receiveOpenedPack
import com.code7.kidsstories.platform.AppContext
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContext.app = applicationContext
        enableEdgeToEdge()
        setContent { App() }
        if (savedInstanceState == null) holdOpenedPack(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        holdOpenedPack(intent)
    }

    /** A file opened with this app is copied into the private inbox and held; settings asks a grown-up before use. */
    private fun holdOpenedPack(intent: Intent?) {
        val uri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        thread(name = "hold-opened-pack") { receiveOpenedPack(applicationContext, uri) }
    }
}
