package pl.radiola.player.player

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pl.radiola.player.AppExit
import pl.radiola.player.MainActivity
import pl.radiola.player.Prefs
import pl.radiola.player.R

/** Serwis pierwszoplanowy: odtwarzanie w tle, powiadomienie, przyciski słuchawek, ekran blokady. */
class PlaybackService : Service() {

    companion object {
        private const val CHANNEL = "playback"
        private const val NID = 4242
        const val A_TOGGLE = "pl.radiola.player.TOGGLE"
        const val A_NEXT = "pl.radiola.player.NEXT"
        const val A_PREV = "pl.radiola.player.PREV"
        const val A_STOP = "pl.radiola.player.STOP"
        const val A_QUIT = "pl.radiola.player.QUIT"

        @Volatile private var instance: PlaybackService? = null

        fun start(ctx: Context) {
            if (AppExit.quitting) return
            val inst = instance
            if (inst != null) { inst.refreshNow(); return }
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java))
            } catch (_: Throwable) { /* np. start z tła zablokowany przez system */ }
        }

        fun refresh() { instance?.refreshNow() }

        fun stopService() { instance?.shutdown() }
    }

    private lateinit var session: MediaSessionCompat
    private val scope = MainScope()
    private var receiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) PlayerEngine.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createChannel()
        session = MediaSessionCompat(this, "Radiola").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = PlayerEngine.play()
                override fun onPause() = PlayerEngine.pause()
                override fun onSkipToNext() = PlayerEngine.next()
                override fun onSkipToPrevious() = PlayerEngine.prev()
                override fun onStop() = PlayerEngine.stop()
                override fun onSeekTo(pos: Long) = PlayerEngine.seekTo(pos)
            })
            setSessionActivity(contentIntent())
            isActive = true
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NID, buildNotification(PlayerEngine.state.value), type)

        ContextCompat.registerReceiver(
            this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true

        scope.launch {
            PlayerEngine.state
                .map { Triple(it.current, it.playing, it.nowPlaying) }
                .distinctUntilChanged()
                .collect { refreshNow() }
        }
        watchRecents()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            A_TOGGLE -> PlayerEngine.togglePlay()
            A_NEXT -> PlayerEngine.next()
            A_PREV -> PlayerEngine.prev()
            A_STOP -> PlayerEngine.stop()
            A_QUIT -> AppExit.quit(this)
        }
        if (AppExit.quitting) shutdown()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // przesunięcie z listy ostatnich albo „Zamknij wszystkie” = całkowite zamknięcie (z muzyką)
        super.onTaskRemoved(rootIntent)
        if (Prefs.quitOnTaskRemoved.value) AppExit.quit(this)
        else if (!PlayerEngine.state.value.playing) shutdown()
    }

    /**
     * Zapasowy strażnik dla nakładek producentów (ColorOS/realme UI, MIUI/HyperOS, One UI),
     * które po „Zamknij wszystkie” nie zawsze wywołują onTaskRemoved dla usług pierwszoplanowych:
     * jeśli zadanie aplikacji zniknęło z listy ostatnich, kończymy wszystko.
     * Działa poza wątkiem głównym, więc zadziała nawet gdy ten jest zablokowany (np. przez VLC).
     */
    private fun watchRecents() {
        val am = getSystemService(ActivityManager::class.java) ?: return
        scope.launch(Dispatchers.Default) {
            delay(2000)
            while (isActive && !AppExit.quitting) {
                if (Prefs.quitOnTaskRemoved.value && tasksGone(am)) {
                    AppExit.quit(this@PlaybackService)
                    break
                }
                delay(1000)
            }
        }
    }

    /** Brak zadań albo same „martwe” wpisy (zadanie usunięte, a obiekt jeszcze wisi). */
    private fun tasksGone(am: ActivityManager): Boolean {
        val tasks = try { am.appTasks } catch (_: Throwable) { return false }
        if (tasks.isEmpty()) return true
        return tasks.all { t ->
            try { t.taskInfo; false } catch (_: IllegalArgumentException) { true } catch (_: Throwable) { false }
        }
    }

    override fun onDestroy() {
        instance = null
        scope.cancel()
        if (receiverRegistered) try { unregisterReceiver(noisyReceiver) } catch (_: Throwable) {}
        session.isActive = false
        session.release()
        super.onDestroy()
    }

    fun shutdown() {
        if (AppExit.quitting) try { session.isActive = false } catch (_: Throwable) {}
        try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (_: Throwable) {}
        try { NotificationManagerCompat.from(this).cancel(NID) } catch (_: Throwable) {}
        stopSelf()
    }

    fun refreshNow() {
        // podczas zamykania NIE wystawiamy ponownie powiadomienia — zostałoby „osierocone”
        if (AppExit.quitting) return
        val s = PlayerEngine.state.value
        updateSession(s)
        try {
            NotificationManagerCompat.from(this).notify(NID, buildNotification(s))
        } catch (_: SecurityException) { /* brak zgody na powiadomienia */ }
    }

    private fun updateSession(s: PlayerEngine.State) {
        val t = s.current
        val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP or
            (if (t?.isStream == true) 0L else PlaybackStateCompat.ACTION_SEEK_TO)
        val st = when {
            s.buffering -> PlaybackStateCompat.STATE_BUFFERING
            s.playing -> PlaybackStateCompat.STATE_PLAYING
            s.stopped -> PlaybackStateCompat.STATE_STOPPED
            else -> PlaybackStateCompat.STATE_PAUSED
        }
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(st, s.positionMs, if (s.playing) 1f else 0f)
                .build()
        )
        if (t != null) {
            session.setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, if (t.isStream && s.nowPlaying.isNotBlank()) s.nowPlaying else t.title)
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, if (t.isStream) t.title else t.artist)
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, t.album)
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, if (t.isStream) -1L else s.durationMs)
                    .build()
            )
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, getString(R.string.channel_playback), NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun action(act: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, PlaybackService::class.java).setAction(act),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun buildNotification(s: PlayerEngine.State): android.app.Notification {
        val t = s.current
        val title = when {
            t == null -> "Radiola"
            t.isStream && s.nowPlaying.isNotBlank() -> s.nowPlaying
            else -> t.title
        }
        val text = when {
            t == null -> "Gotowe do odtwarzania"
            t.isStream -> "📻 " + t.title
            else -> t.artist.ifBlank { t.formatLabel }
        }
        val style = androidx.media.app.NotificationCompat.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_radiola)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent())
            .setDeleteIntent(action(A_STOP, 4))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(s.playing)
            .setColor(0xFFFF5B1F.toInt())
            .addAction(R.drawable.ic_prev, "Poprzedni", action(A_PREV, 1))
            .addAction(
                if (s.playing) R.drawable.ic_pause else R.drawable.ic_play,
                if (s.playing) "Pauza" else "Graj", action(A_TOGGLE, 2)
            )
            .addAction(R.drawable.ic_next, "Następny", action(A_NEXT, 3))
            .addAction(R.drawable.ic_close, "Zakończ", action(A_QUIT, 5))
            .setStyle(style)
            .build()
    }
}
