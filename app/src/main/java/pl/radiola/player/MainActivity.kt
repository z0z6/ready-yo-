package pl.radiola.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import pl.radiola.player.library.MediaLibrary
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.ui.AppRoot
import pl.radiola.player.ui.Tab

class MainActivity : ComponentActivity() {

    private var requestedTab by mutableStateOf<Tab?>(null)

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppExit.activity = java.lang.ref.WeakReference(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            AppRoot(requestedTab = requestedTab, onTabConsumed = { requestedTab = null })
        }
    }

    override fun onDestroy() {
        // okno zamykane przez system przy usuwaniu z listy ostatnich (np. „Zamknij wszystkie”)
        val removedByUser = isFinishing && !isChangingConfigurations
        if (AppExit.activity?.get() === this) AppExit.activity = null
        super.onDestroy()
        if (removedByUser && Prefs.quitOnTaskRemoved.value) AppExit.quit(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (uri != null) {
            val track = MediaLibrary.trackFromUri(this, uri, intent.type)
            PlayerEngine.playTrack(track)
            requestedTab = Tab.PLAYER
        }
    }
}
