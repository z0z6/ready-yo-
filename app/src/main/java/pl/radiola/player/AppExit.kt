package pl.radiola.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.core.app.NotificationManagerCompat
import pl.radiola.player.player.PlaybackService
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.radio.Reception
import pl.radiola.player.viz.AudioAnalyzer
import java.lang.ref.WeakReference
import kotlin.system.exitProcess

/**
 * Definitywne zakończenie aplikacji: zatrzymuje i zwalnia odtwarzacz VLC, szum radia,
 * akcelerometr i analizę dźwięku, usuwa powiadomienie i serwis, zamyka okno (także z listy
 * ostatnich aplikacji) i kończy proces.
 */
object AppExit {
    @Volatile var activity: WeakReference<Activity>? = null

    @Volatile private var quitting = false

    fun quit(ctx: Context) {
        if (quitting) return
        quitting = true
        val app = ctx.applicationContext
        try { Reception.shutdown() } catch (_: Throwable) {}
        try { AudioAnalyzer.shutdown() } catch (_: Throwable) {}
        try { PlayerEngine.shutdown() } catch (_: Throwable) {}
        try { PlaybackService.stopService() } catch (_: Throwable) {}
        try { app.stopService(Intent(app, PlaybackService::class.java)) } catch (_: Throwable) {}
        try { NotificationManagerCompat.from(app).cancelAll() } catch (_: Throwable) {}
        try { activity?.get()?.finishAndRemoveTask() } catch (_: Throwable) {}
        Handler(Looper.getMainLooper()).postDelayed({
            Process.killProcess(Process.myPid())
            exitProcess(0)
        }, 400)
    }
}
