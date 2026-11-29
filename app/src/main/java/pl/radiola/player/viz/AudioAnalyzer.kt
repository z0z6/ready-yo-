package pl.radiola.player.viz

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Analiza dźwięku dla wizualizacji:
 *  - prawdziwe FFT i przebieg z android.media.audiofx.Visualizer (wymaga zgody RECORD_AUDIO —
 *    Android tak traktuje dostęp do miksu audio; aplikacja niczego nie nagrywa),
 *  - gdy brak zgody/danych: tryb demonstracyjny, rytmiczna synteza widma.
 *
 * Wyniki: 64 pasma (log), 128 próbek przebiegu, bas/środek/góra, energia i impuls beatu.
 * Tablice czytane bezpośrednio przez wątek GL i Compose (wyścigi są nieszkodliwe).
 */
object AudioAnalyzer {
    const val BANDS = 64
    const val WAVE = 128

    val bands = FloatArray(BANDS)
    val peaks = FloatArray(BANDS)
    val wave = FloatArray(WAVE)

    @Volatile var bass = 0f; private set
    @Volatile var mid = 0f; private set
    @Volatile var treble = 0f; private set
    @Volatile var level = 0f; private set
    @Volatile var beat = 0f; private set
    @Volatile var beatCount = 0; private set
    @Volatile var isReal = false; private set

    private val raw = FloatArray(BANDS)
    private val rawWave = FloatArray(WAVE)
    @Volatile private var lastRealData = 0L
    @Volatile private var lastNonZero = 0L

    private var visualizer: Visualizer? = null
    private var vizSession = -1
    private var appSession = 0
    private lateinit var app: Context
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var avgBass = 0.1f
    private var lastBeat = 0L
    private var synthT = 0.0

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun ensureStarted(ctx: Context, sessionId: Int) {
        app = ctx.applicationContext
        appSession = sessionId
        refreshSource()
        if (job == null) {
            job = scope.launch {
                var last = SystemClock.elapsedRealtime()
                while (isActive) {
                    val now = SystemClock.elapsedRealtime()
                    val dt = ((now - last) / 1000f).coerceIn(0.001f, 0.1f)
                    last = now
                    tick(now, dt)
                    delay(16)
                }
            }
        }
    }

    fun shutdown() {
        job?.cancel()
        job = null
        releaseViz()
    }

    /** Ponownie wybiera źródło (np. po nadaniu zgody lub zmianie ustawień). */
    fun refreshSource() {
        if (!::app.isInitialized) return
        if (!Prefs.realVisualizer.value || !hasPermission(app)) { releaseViz(); return }
        if (visualizer != null) return
        attach(if (appSession > 0) appSession else 0)
    }

    private fun attach(session: Int) {
        releaseViz()
        try {
            val v = Visualizer(session)
            v.setEnabled(false)
            val range = Visualizer.getCaptureSizeRange()
            v.setCaptureSize(range[1].coerceAtMost(1024))
            try { v.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED) } catch (_: Throwable) {}
            v.setDataCaptureListener(listener, Visualizer.getMaxCaptureRate(), true, true)
            v.setEnabled(true)
            visualizer = v
            vizSession = session
            lastNonZero = SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            visualizer = null
            vizSession = -1
            if (session != 0) attach(0)
        }
    }

    private fun releaseViz() {
        try { visualizer?.setEnabled(false) } catch (_: Throwable) {}
        try { visualizer?.release() } catch (_: Throwable) {}
        visualizer = null
        vizSession = -1
    }

    private val listener = object : Visualizer.OnDataCaptureListener {
        override fun onWaveFormDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
            val d = data ?: return
            val step = max(1, d.size / WAVE)
            for (i in 0 until WAVE) {
                val idx = (i * step).coerceAtMost(d.size - 1)
                rawWave[i] = ((d[idx].toInt() and 0xFF) - 128) / 128f
            }
        }

        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
            val f = fft ?: return
            val n = f.size / 2
            if (n < 8) return
            var any = false
            for (b in 0 until BANDS) {
                // pasma logarytmiczne od binu 1 do n-1
                val lo = (n - 1.0).pow(b.toDouble() / BANDS).toInt().coerceAtLeast(1)
                val hi = (n - 1.0).pow((b + 1.0) / BANDS).toInt().coerceAtLeast(lo + 1).coerceAtMost(n - 1)
                var m = 0f
                var k = lo
                while (k <= hi) {
                    val re = f[2 * k].toFloat()
                    val im = f[2 * k + 1].toFloat()
                    val mag = hypot(re, im)
                    if (mag > m) m = mag
                    k++
                }
                val db = 20f * log10(m + 1f)            // 0..~45 dB
                var vNorm = ((db - 6f) / 36f).coerceIn(0f, 1f)
                vNorm *= 0.75f + 0.55f * (b.toFloat() / BANDS)  // kompensacja nachylenia widma
                raw[b] = vNorm.coerceIn(0f, 1f)
                if (m > 1.5f) any = true
            }
            val now = SystemClock.elapsedRealtime()
            lastRealData = now
            if (any) lastNonZero = now
        }
    }

    private fun tick(now: Long, dt: Float) {
        val playing = PlayerEngine.state.value.playing
        val sens = Prefs.vizSensitivity.value
        val realFresh = visualizer != null && now - lastRealData < 400 && now - lastNonZero < 2500

        // sesja aplikacji milczy → spróbuj globalnego miksu (sesja 0)
        if (visualizer != null && playing && vizSession != 0 && now - lastNonZero > 2500) {
            attach(0)
        }
        isReal = realFresh

        val src: FloatArray
        if (realFresh) {
            src = raw
        } else if (playing) {
            synth(dt)
            src = raw
        } else {
            for (i in 0 until BANDS) raw[i] = 0f
            for (i in 0 until WAVE) rawWave[i] = 0f
            src = raw
        }

        // wygładzanie: szybki atak, wolniejsze opadanie
        for (i in 0 until BANDS) {
            val target = (src[i] * sens).coerceIn(0f, 1.2f)
            val cur = bands[i]
            bands[i] = if (target > cur) cur + (target - cur) * 0.65f else cur + (target - cur) * 0.16f
            peaks[i] = if (bands[i] > peaks[i]) bands[i] else (peaks[i] - dt * 0.45f).coerceAtLeast(0f)
        }
        for (i in 0 until WAVE) wave[i] = wave[i] + (rawWave[i] * sens - wave[i]) * 0.5f

        var b = 0f; for (i in 0 until 6) b += bands[i]; b /= 6f
        var m = 0f; for (i in 6 until 28) m += bands[i]; m /= 22f
        var t = 0f; for (i in 28 until BANDS) t += bands[i]; t /= (BANDS - 28).toFloat()
        bass = bass + (b - bass) * 0.5f
        mid = mid + (m - mid) * 0.4f
        treble = treble + (t - treble) * 0.4f
        level = (bass * 0.5f + mid * 0.3f + treble * 0.2f)

        // detekcja beatu na basie
        avgBass += (bass - avgBass) * 0.02f
        if (bass > avgBass * 1.28f + 0.04f && now - lastBeat > 260) {
            lastBeat = now
            beat = 1f
            beatCount++
        } else {
            beat = (beat - dt * 3.2f).coerceAtLeast(0f)
        }
    }

    /** Tryb demonstracyjny: rytmiczne "widmo" ~124 BPM, gdy nie ma prawdziwych danych. */
    private fun synth(dt: Float) {
        synthT += dt
        val t = synthT
        val bpm = 124.0
        val beatPos = (t * bpm / 60.0) % 1.0
        val bar = ((t * bpm / 60.0) % 4.0).toInt()
        val kick = exp(-beatPos * 7.0).toFloat()
        val hat = exp(-(((t * bpm / 30.0) + 0.5) % 1.0) * 16.0).toFloat()
        val snare = if (bar == 1 || bar == 3) exp(-beatPos * 9.0).toFloat() else 0f
        for (i in 0 until BANDS) {
            val f = i.toFloat() / BANDS
            val wob = (0.5 + 0.5 * sin(t * (0.7 + i * 0.13) + i * 1.7)).toFloat()
            val melody = (0.5 + 0.5 * sin(t * 2.1 + f * 9.0)).toFloat()
            var v = (0.42f - f * 0.25f) * (0.55f + 0.45f * wob)
            v += kick * max(0f, 1f - f * 6f) * 0.85f
            v += snare * (if (f in 0.15f..0.55f) 0.45f else 0.1f)
            v += hat * (if (f > 0.6f) (f - 0.6f) * 1.6f else 0f)
            v += melody * (if (f in 0.2f..0.5f) 0.18f else 0f)
            raw[i] = v.coerceIn(0f, 1f)
        }
        for (i in 0 until WAVE) {
            val x = i.toDouble() / WAVE
            rawWave[i] = (sin(x * 2 * PI * 3 + t * 6) * (0.3 + kick * 0.5) +
                sin(x * 2 * PI * 11 + t * 3) * 0.15 * hat).toFloat()
        }
    }
}
