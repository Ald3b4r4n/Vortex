package app.vortex.android

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import app.vortex.ui.AppState
import app.vortex.ui.VortexApp
import app.vortex.ui.VortexTheme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

class MainActivity : ComponentActivity() {
    private val uiScope = MainScope()
    private lateinit var state: AppState
    private lateinit var platform: AndroidPlatform

    private val quitReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finishAndRemoveTask()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val app = application as VortexApplication
        platform = AndroidPlatform(this)
        state = AppState(app.engine, app.settings, platform, uiScope)

        TorrentService.createChannels(this)
        TorrentService.start(this)
        ContextCompat.registerReceiver(
            this, quitReceiver, IntentFilter(TorrentService.ACTION_QUIT), ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            platform.notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            BackHandler(enabled = state.canGoBack) { state.goBack() }
            VortexTheme(state.themeMode) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
                    VortexApp(state)
                }
            }
        }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        state.downloadDir = state.resolveDownloadDir().absolutePath
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val data: Uri = intent.data ?: return
                if (data.scheme.equals("magnet", ignoreCase = true)) {
                    state.addMagnet(data.toString())
                } else {
                    platform.readUri(data)?.let { state.addTorrentBytes(it) }
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return
                val magnet = Regex("magnet:\\?[^\\s]+", RegexOption.IGNORE_CASE).find(text)?.value
                if (magnet != null) state.addMagnet(magnet) else state.message("Nenhum link magnet encontrado")
            }
        }
        setIntent(Intent())
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(quitReceiver) }
        uiScope.cancel()
        super.onDestroy()
    }
}
