package pl.radiola.player.ui.radio

import kotlin.math.abs

/** Znacznik stacji na skali. */
data class DialMarker(val pos: Float, val label: String, val id: String, val temporary: Boolean = false)

/** Opis skali: zakres, podziałka i znaczniki. */
data class DialSpec(
    val min: Float,
    val max: Float,
    val ticks: List<Pair<Float, String>>,
    val unit: String,
    val markers: List<DialMarker> = emptyList(),
)

/** Klawisz frontu: etykieta na klawiszu, podpis pod nim, stan wciśnięcia. */
data class PianoKey(val label: String, val sub: String, val down: Boolean, val onClick: () -> Unit)

/** Przełącznik/gniazdo (np. antena). */
data class Jack(val label: String, val plugged: Boolean, val sub: String = "antena", val onToggle: () -> Unit)

/** Najbliższy znacznik i odległość do niego (w jednostkach skali). */
fun nearestMarker(markers: List<DialMarker>, pos: Float): Pair<DialMarker?, Float> {
    var best: DialMarker? = null
    var bd = Float.MAX_VALUE
    for (m in markers) {
        val d = abs(m.pos - pos)
        if (d < bd) { bd = d; best = m }
    }
    return best to bd
}
