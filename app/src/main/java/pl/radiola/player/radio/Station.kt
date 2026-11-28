package pl.radiola.player.radio

import org.json.JSONObject
import pl.radiola.player.player.Track

data class Station(
    val uuid: String,
    val name: String,
    val url: String,
    val favicon: String = "",
    val tags: String = "",
    val country: String = "",
    val countryCode: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val homepage: String = "",
    /** Pozycja na skali UKF (MHz) — przypisywana przy dodaniu do ulubionych. */
    val freq: Float = 0f,
) {
    val hashFreq: Float
        get() = 87.6f + ((uuid.hashCode().toLong() and 0x7fffffffL) % 200L) / 10f

    val dialFreq: Float get() = if (freq > 0f) freq else hashFreq

    val subtitle: String
        get() = listOfNotNull(
            country.ifBlank { null },
            tags.split(',').firstOrNull()?.trim()?.ifBlank { null },
            if (codec.isNotBlank()) codec + (if (bitrate > 0) " $bitrate kbps" else "") else null,
        ).joinToString(" · ")

    fun toTrack() = Track(
        uri = url,
        title = name,
        artist = subtitle,
        isStream = true,
        artUri = favicon.ifBlank { null },
        stationUuid = uuid,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("uuid", uuid); put("name", name); put("url", url); put("favicon", favicon)
        put("tags", tags); put("country", country); put("cc", countryCode); put("codec", codec)
        put("bitrate", bitrate); put("homepage", homepage); put("freq", freq.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject) = Station(
            uuid = o.optString("uuid"),
            name = o.optString("name"),
            url = o.optString("url"),
            favicon = o.optString("favicon"),
            tags = o.optString("tags"),
            country = o.optString("country"),
            countryCode = o.optString("cc"),
            codec = o.optString("codec"),
            bitrate = o.optInt("bitrate"),
            homepage = o.optString("homepage"),
            freq = o.optDouble("freq", 0.0).toFloat(),
        )

        /** Format odpowiedzi API radio-browser.info */
        fun fromApi(o: JSONObject): Station = Station(
            uuid = o.optString("stationuuid"),
            name = o.optString("name").trim(),
            url = o.optString("url_resolved").ifBlank { o.optString("url") },
            favicon = o.optString("favicon"),
            tags = o.optString("tags"),
            country = o.optString("country"),
            countryCode = o.optString("countrycode"),
            codec = o.optString("codec"),
            bitrate = o.optInt("bitrate"),
            homepage = o.optString("homepage"),
        )
    }
}
