package pl.radiola.player

import android.app.Activity
import android.app.ActivityManager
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
 * Definitywne zakończenie aplikacji — bezwarunkowo, na wszystkich poziomach.
 *
 * Zasady:
 *  - od chwili wywołania [quitting] = true: nic nie może już wznowić odtwarzania,
 *    utworzyć nowego VLC, uruchomić serwisu ani ponownie wystawić powiadomienia;
 *  - najpierw rzeczy szybkie (serwis, powiadomienie, lista ostatnich), dopiero potem VLC,
 *    i to na osobnym wątku — zwalnianie VLC potrafi się zawiesić (zwłaszcza przy strumieniach);
 *  - proces zabija niezależny wątek-strażnik po stałym czasie, bez względu na to,
 *    czy wątek główny albo VLC odpowiadają. Śmierć procesu = cisza, gwarantowana przez system.
 *
 * Można wołać z dowolnego wątku.
 */
object AppExit {
    @Volatile var activity: WeakReference<Activity>? = null

    @Volatile var quitting = false
        private set

    /** Twardy limit: po tym czasie proces ginie, nawet jeśli coś wisi. */
    private const val HARD_KILL_MS = 800L

    fun quit(ctx: Context) {
        synchronized(this) {
            if (quitting) return
            quitting = true
        }
        val app = ctx.applicationContext

        // 1. Strażnik — niezależny od wątku głównego i od VLC.
        Thread({
            try { Thread.sleep(HARD_KILL_MS) } catch (_: Throwable) {}
            killNow(app)
        }, "radiola-exit-watchdog").start()

        // 2. Szybkie, nieblokujące kroki: serwis, powiadomienie, okno / lista ostatnich.
        try { PlaybackService.stopService() } catch (_: Throwable) {}
        try { app.stopService(Intent(app, PlaybackService::class.java)) } catch (_: Throwable) {}
        cancelNotifications(app)
        removeTasks(app)
        try { Reception.shutdown() } catch (_: Throwable) {}
        try { AudioAnalyzer.shutdown() } catch (_: Throwable) {}

        // 3. VLC na osobnym wątku; jeśli zwolni się szybko — kończymy od razu,
        //    jeśli zawiśnie — i tak zabije nas strażnik.
        Thread({
            try { PlayerEngine.shutdown() } catch (_: Throwable) {}
            try { Thread.sleep(150) } catch (_: Throwable) {}
            killNow(app)
        }, "radiola-exit-vlc").start()
    }

    private fun removeTasks(app: Context) {
        val act = activity?.get()
        if (act != null) {
            val finish = Runnable { try { act.finishAndRemoveTask() } catch (_: Throwable) {} }
            if (Looper.myLooper() == Looper.getMainLooper()) finish.run()
            else Handler(Looper.getMainLooper()).post(finish)
        }
        // także zadania, których okno już nie istnieje (zniszczone przez system w tle)
        try {
            app.getSystemService(ActivityManager::class.java)?.appTasks?.forEach {
                try { it.finishAndRemoveTask() } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    private fun cancelNotifications(app: Context) {
        try { NotificationManagerCompat.from(app).cancelAll() } catch (_: Throwable) {}
    }

    @Synchronized
    private fun killNow(app: Context) {
        // ostatnie sprzątanie powiadomień tuż przed śmiercią procesu — gdyby coś
        // zdążyło je wystawić ponownie, zostałoby po nas na pasku
        cancelNotifications(app)
        Process.killProcess(Process.myPid())
        exitProcess(0)
    }
}
