package pl.radiola.player.radio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.player.Track
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Symulacja odbioru "jak w starym radiu".
 *
 * Dla każdej nastrojonej stacji losowane jest "idealne położenie" telefonu względem podłoża
 * (kierunek grawitacji w układzie urządzenia: leżący płasko, pionowo, poziomo w landscape,
 * pochylony…). Im bliżej tego położenia, tym czystszy odbiór; im dalej — tym więcej szumu,
 * trzasków i lekkiego zanikania (fading). Potrząśnięcie daje trzask. Wtyczka anteny poprawia odbiór.
 */
object Reception : SensorEventListener {

    data class Info(
        val active: Boolean = false,
        val quality: Float = 1f,     // 0..1 jakość sygnału
        val tiltDeg: Float = 0f,     // nachylenie od poziomu (0 = płasko, 90 = pionowo)
        val targetTiltDeg: Float = 0f,
        val hintX: Float = 0f,       // podpowiedź kierunku (-1..1) — opcjonalna
        val hintY: Float = 0f,
        val antenna: Boolean = false,
        val sensorAvailable: Boolean = true,
    )

    private val _info = MutableStateFlow(Info())
    val info: StateFlow<Info> = _info

    private lateinit var app: Context
    private var sm: SensorManager? = null
    private var accel: Sensor? = null
    private val g = FloatArray(3)
    private var gInit = false
    private val target = floatArrayOf(0f, 0f, 1f)
    private var drift = 0.0
    private var q = 1f
    private var registered = false
    private var lastEmit = 0L
    private var lastGainPush = 0L
    private var noise: StaticNoise? = null

    @Volatile var antennaPlugged = false
        private set

    /** 0..1 — jak bardzo wskazówka skali jest "między stacjami" (ustawiane przez UI strojenia). */
    @Volatile var detune = 0f
    /** Użytkownik kręci gałką strojenia — słychać szum nawet bez stacji. */
    @Volatile var tuningActive = false

    fun init(ctx: Context) {
        app = ctx.applicationContext
        sm = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        _info.value = _info.value.copy(sensorAvailable = accel != null)
    }

    fun setAntenna(on: Boolean) {
        antennaPlugged = on
        _info.value = _info.value.copy(antenna = on)
    }

    fun onTrackChanged(t: Track?) {
        if (t?.isStream == true) {
            rollTarget(t.stationUuid ?: t.uri)
            start()
        } else {
            stop()
        }
    }

    /** Losuje idealne położenie. Ziarno: stacja + 30-minutowe okno ("warunki propagacji"). */
    fun rollTarget(seed: String) {
        val window = SystemClock.elapsedRealtime() / (30L * 60L * 1000L)
        val rnd = Random(seed.hashCode() * 31 + window.toInt() + Random.nextInt(0, 3))
        // nachylenie od poziomu 0..90°, kierunek (azymut w układzie ekranu) z pominięciem "do góry nogami"
        val theta = Math.toRadians(rnd.nextDouble(0.0, 90.0))
        val phi = Math.toRadians(rnd.nextDouble(-15.0, 195.0))
        target[0] = (sin(theta) * cos(phi)).toFloat()
        target[1] = (sin(theta) * sin(phi)).toFloat()
        target[2] = cos(theta).toFloat()
        drift = rnd.nextDouble(0.0, 2 * PI)
        q = 0.4f
    }

    fun start() {
        if (!::app.isInitialized) return
        if (!registered && accel != null) {
            registered = sm?.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME) == true
        }
        if (noise == null) noise = StaticNoise().also { it.start() }
        _info.value = _info.value.copy(active = true)
    }

    fun stop() {
        if (registered) { sm?.unregisterListener(this); registered = false }
        if (!tuningActive) {
            noise?.stop(); noise = null
        }
        PlayerEngine.setReceptionGain(1f)
        _info.value = _info.value.copy(active = false)
    }

    /** Wyłącza czujnik i generator szumu bez względu na stan strojenia. */
    fun shutdown() {
        tuningActive = false
        detune = 0f
        if (registered) { sm?.unregisterListener(this); registered = false }
        noise?.stop(); noise = null
        _info.value = _info.value.copy(active = false)
    }

    /** Wywoływane z UI, gdy użytkownik kręci gałką strojenia bez aktywnej stacji. */
    fun setTuning(active: Boolean, detuneAmount: Float) {
        tuningActive = active
        detune = detuneAmount.coerceIn(0f, 1f)
        if (active && noise == null) noise = StaticNoise().also { it.start() }
        if (!active && !_info.value.active) { noise?.stop(); noise = null }
        if (!_info.value.active) {
            noise?.level = if (active) (0.05f + 0.22f * detune) * Prefs.noiseIntensity.value.coerceAtLeast(0.35f) * volFactor() else 0f
            noise?.crackle = if (active) 0.5f * detune else 0f
            noise?.whistle = if (active) 0.6f * detune else 0f
        }
    }

    private fun volFactor(): Float = (PlayerEngine.state.value.volume / 100f).coerceIn(0f, 1f)

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val ax = e.values[0]; val ay = e.values[1]; val az = e.values[2]
        if (!gInit) { g[0] = ax; g[1] = ay; g[2] = az; gInit = true }
        val a = 0.12f
        g[0] += (ax - g[0]) * a; g[1] += (ay - g[1]) * a; g[2] += (az - g[2]) * a
        // potrząśnięcie = różnica między surowym odczytem a grawitacją
        val dx = ax - g[0]; val dy = ay - g[1]; val dz = az - g[2]
        val shake = sqrt(dx * dx + dy * dy + dz * dz)
        update(shake)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun update(shake: Float) {
        val len = sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]).coerceAtLeast(0.001f)
        val nx = g[0] / len; val ny = g[1] / len; val nz = g[2] / len

        // powolny dryf idealnego położenia (zmienne warunki propagacji)
        drift += 0.0006
        val tx = target[0] + 0.08f * sin(drift).toFloat()
        val ty = target[1] + 0.08f * cos(drift * 0.7).toFloat()
        val tz = target[2]
        val tl = sqrt(tx * tx + ty * ty + tz * tz)
        val dot = ((nx * tx + ny * ty + nz * tz) / tl).coerceIn(-1f, 1f)
        val angle = Math.toDegrees(acos(dot).toDouble()).toFloat()

        val tiltEnabled = Prefs.tiltEnabled.value && accel != null
        var raw = if (tiltEnabled) {
            val x = ((angle - 8f) / (80f - 8f)).coerceIn(0f, 1f)
            val smooth = x * x * (3f - 2f * x)
            0.12f + 0.88f * (1f - smooth)
        } else 1f
        if (antennaPlugged) raw = (raw + 0.3f).coerceAtMost(1f)
        q += (raw - q) * 0.08f

        val intensity = Prefs.noiseIntensity.value
        val bad = (1f - q)
        val tSec = SystemClock.elapsedRealtime() / 1000.0
        // fading przy słabym sygnale
        val fadeDepth = if (q < 0.55f) (0.55f - q) * 0.6f * intensity else 0f
        val fade = 1f - fadeDepth * (0.5f + 0.5f * sin(tSec * 0.9 + sin(tSec * 0.37) * 2.0)).toFloat()
        val det = detune
        val gain = ((1f - intensity * 0.40f * bad.pow(1.2f)) * fade * (1f - 0.85f * det)).coerceIn(0f, 1f)

        val playing = PlayerEngine.state.value.playing
        val n = noise
        if (n != null) {
            val base = if (playing) intensity * (0.012f + 0.26f * bad.pow(1.3f)) else 0f
            val tuneNoise = if (tuningActive || det > 0.02f) (0.05f + 0.22f * det) * intensity.coerceAtLeast(0.35f) else 0f
            n.level = (base + tuneNoise) * volFactor()
            n.crackle = (bad * intensity + det * 0.5f).coerceIn(0f, 1f)
            n.whistle = if (q < 0.3f) (0.3f - q) * 2f * intensity else det * 0.5f
            if (shake > 3.5f && playing) n.burst = ((shake - 3.5f) / 6f).coerceIn(0f, 1f)
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastGainPush > 50) {
            lastGainPush = now
            PlayerEngine.setReceptionGain(if (playing) gain else 1f)
        }
        if (now - lastEmit > 66) {
            lastEmit = now
            val tilt = Math.toDegrees(acos(abs(nz).toDouble().coerceIn(0.0, 1.0))).toFloat()
            val tTilt = Math.toDegrees(acos(abs(tz / tl).toDouble().coerceIn(0.0, 1.0))).toFloat()
            _info.value = _info.value.copy(
                quality = q,
                tiltDeg = tilt,
                targetTiltDeg = tTilt,
                hintX = (tx / tl - nx).coerceIn(-1f, 1f),
                hintY = (ty / tl - ny).coerceIn(-1f, 1f),
            )
        }
    }
}
