package pl.radiola.player.player

/** Jedna pozycja kolejki: plik lokalny, adres URL lub stacja radiowa. */
data class Track(
    val uri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val isVideo: Boolean = false,
    val isStream: Boolean = false,
    val artUri: String? = null,
    val stationUuid: String? = null,
    val mime: String? = null,
) {
    val formatLabel: String
        get() {
            if (isStream) return "STREAM"
            val ext = uri.substringAfterLast('.', "").substringBefore('?').lowercase()
            if (ext.isNotEmpty() && ext.length <= 5 && ext.all { it.isLetterOrDigit() }) return ext.uppercase()
            val m = mime ?: return if (isVideo) "VIDEO" else "AUDIO"
            return m.substringAfter('/').substringAfter("x-").uppercase().take(6)
        }
}
