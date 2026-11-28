package pl.radiola.player.radio

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import kotlin.math.abs

/** Zapisane stacje (ulubione) i ostatnio słuchane. */
object Favorites {
    private lateinit var sp: SharedPreferences

    private val _favorites = MutableStateFlow<List<Station>>(emptyList())
    val favorites: StateFlow<List<Station>> = _favorites

    private val _recent = MutableStateFlow<List<Station>>(emptyList())
    val recent: StateFlow<List<Station>> = _recent

    const val BAND_MIN = 87.5f
    const val BAND_MAX = 108.0f

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("radio", Context.MODE_PRIVATE)
        _favorites.value = read("fav")
        _recent.value = read("recent")
    }

    /**
     * Przy pierwszym uruchomieniu wypełnia skalę kilkoma stacjami pobranymi z katalogu
     * (aktualne adresy strumieni zamiast zaszytych na sztywno).
     */
    suspend fun seedIfNeeded() {
        if (!::sp.isInitialized || sp.getBoolean("seeded", false) || _favorites.value.isNotEmpty()) return
        val names = listOf("Radio 357", "Nowy Świat", "RMF Classic", "Trójka", "FIP", "Groove Salad")
        var acc = emptyList<Station>()
        for (n in names) {
            val s = try { RadioBrowser.search(name = n, limit = 3).firstOrNull() } catch (_: Throwable) { null } ?: continue
            if (acc.none { it.uuid == s.uuid }) acc = acc + s.copy(freq = freeFreq(s.hashFreq, acc))
        }
        if (acc.isNotEmpty()) {
            _favorites.value = acc + _favorites.value
            write("fav", _favorites.value)
            sp.edit().putBoolean("seeded", true).apply()
        }
    }

    fun isFavorite(uuid: String?): Boolean = uuid != null && _favorites.value.any { it.uuid == uuid }

    fun toggle(s: Station) {
        val cur = _favorites.value
        val next = if (cur.any { it.uuid == s.uuid }) cur.filterNot { it.uuid == s.uuid }
        else cur + s.copy(freq = freeFreq(s.hashFreq, cur))
        _favorites.value = next
        write("fav", next)
    }

    fun rename(uuid: String, newName: String) {
        val next = _favorites.value.map { if (it.uuid == uuid) it.copy(name = newName) else it }
        _favorites.value = next
        write("fav", next)
    }

    fun addRecent(s: Station) {
        val next = (listOf(s) + _recent.value.filterNot { it.uuid == s.uuid }).take(25)
        _recent.value = next
        write("recent", next)
    }

    fun find(uuid: String?): Station? =
        _favorites.value.firstOrNull { it.uuid == uuid } ?: _recent.value.firstOrNull { it.uuid == uuid }

    fun freqFor(s: Station): Float = _favorites.value.firstOrNull { it.uuid == s.uuid }?.freq ?: s.hashFreq

    /** Znajduje wolne miejsce na skali, by znaczniki stacji się nie nakładały. */
    private fun freeFreq(start: Float, taken: List<Station>): Float {
        var f = start
        var guard = 0
        while (taken.any { abs(it.dialFreq - f) < 0.8f } && guard < 60) {
            f += 0.9f
            if (f > BAND_MAX - 0.3f) f = BAND_MIN + 0.3f + (f - BAND_MAX)
            guard++
        }
        return (Math.round(f * 10f) / 10f)
    }

    private fun read(key: String): List<Station> = try {
        val arr = JSONArray(sp.getString(key, "[]"))
        (0 until arr.length()).map { Station.fromJson(arr.getJSONObject(it)) }
    } catch (_: Throwable) { emptyList() }

    private fun write(key: String, list: List<Station>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString(key, arr.toString()).apply()
    }
}
