package pl.radiola.player

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Proste, reaktywne ustawienia aplikacji. */
object Prefs {
    private lateinit var sp: SharedPreferences

    private val _skinId = MutableStateFlow("ai_orange")
    val skinId: StateFlow<String> = _skinId

    private val _noiseIntensity = MutableStateFlow(0.6f)
    val noiseIntensity: StateFlow<Float> = _noiseIntensity

    private val _tiltEnabled = MutableStateFlow(true)
    val tiltEnabled: StateFlow<Boolean> = _tiltEnabled

    private val _tuningHint = MutableStateFlow(false)
    val tuningHint: StateFlow<Boolean> = _tuningHint

    private val _realVisualizer = MutableStateFlow(true)
    val realVisualizer: StateFlow<Boolean> = _realVisualizer

    private val _volume = MutableStateFlow(80)
    val volume: StateFlow<Int> = _volume

    private val _vizAutoCycle = MutableStateFlow(true)
    val vizAutoCycle: StateFlow<Boolean> = _vizAutoCycle

    private val _vizPreset = MutableStateFlow(0)
    val vizPreset: StateFlow<Int> = _vizPreset

    /** Barwa dźwięku 0..1 (0.5 = neutralnie, mniej = cieplej, więcej = jaśniej). */
    private val _tone = MutableStateFlow(0.5f)
    val tone: StateFlow<Float> = _tone

    /** Usunięcie z listy ostatnich aplikacji (także „Zamknij wszystkie”) kończy aplikację i muzykę w tle. */
    private val _quitOnTaskRemoved = MutableStateFlow(true)
    val quitOnTaskRemoved: StateFlow<Boolean> = _quitOnTaskRemoved

    private val _vizSensitivity = MutableStateFlow(1f)
    val vizSensitivity: StateFlow<Float> = _vizSensitivity

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("radiola", Context.MODE_PRIVATE)
        _skinId.value = sp.getString("skin", "ai_orange") ?: "ai_orange"
        _noiseIntensity.value = sp.getFloat("noise", 0.6f)
        _tiltEnabled.value = sp.getBoolean("tilt", true)
        _tuningHint.value = sp.getBoolean("hint", false)
        _realVisualizer.value = sp.getBoolean("realviz", true)
        _volume.value = sp.getInt("volume", 80)
        _vizAutoCycle.value = sp.getBoolean("vizauto", true)
        _vizPreset.value = sp.getInt("vizpreset", 0)
        _vizSensitivity.value = sp.getFloat("vizsens", 1f)
        _tone.value = sp.getFloat("tone", 0.5f)
        _quitOnTaskRemoved.value = sp.getBoolean("quitrecents", true)
    }

    fun setSkin(id: String) { _skinId.value = id; sp.edit().putString("skin", id).apply() }
    fun setNoiseIntensity(v: Float) { _noiseIntensity.value = v; sp.edit().putFloat("noise", v).apply() }
    fun setTiltEnabled(v: Boolean) { _tiltEnabled.value = v; sp.edit().putBoolean("tilt", v).apply() }
    fun setTuningHint(v: Boolean) { _tuningHint.value = v; sp.edit().putBoolean("hint", v).apply() }
    fun setRealVisualizer(v: Boolean) { _realVisualizer.value = v; sp.edit().putBoolean("realviz", v).apply() }
    fun setVolume(v: Int) { _volume.value = v; sp.edit().putInt("volume", v).apply() }
    fun setVizAutoCycle(v: Boolean) { _vizAutoCycle.value = v; sp.edit().putBoolean("vizauto", v).apply() }
    fun setVizPreset(v: Int) { _vizPreset.value = v; sp.edit().putInt("vizpreset", v).apply() }
    fun setQuitOnTaskRemoved(v: Boolean) { _quitOnTaskRemoved.value = v; sp.edit().putBoolean("quitrecents", v).apply() }
    fun setTone(v: Float) { _tone.value = v; sp.edit().putFloat("tone", v).apply() }
    fun setVizSensitivity(v: Float) { _vizSensitivity.value = v; sp.edit().putFloat("vizsens", v).apply() }
}
