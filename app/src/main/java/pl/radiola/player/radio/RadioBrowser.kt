package pl.radiola.player.radio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder

/**
 * Klient otwartego katalogu stacji radio-browser.info (~50 000 stacji).
 * Serwery wykrywane przez DNS all.api.radio-browser.info, z listą zapasową.
 */
object RadioBrowser {
    private val fallback = listOf(
        "de1.api.radio-browser.info",
        "de2.api.radio-browser.info",
        "fi1.api.radio-browser.info",
        "nl1.api.radio-browser.info",
        "at1.api.radio-browser.info",
    )
    @Volatile private var servers: List<String>? = null
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun discover(): List<String> {
        servers?.let { return it }
        val found = try {
            InetAddress.getAllByName("all.api.radio-browser.info")
                .mapNotNull { a ->
                    val h = try { a.canonicalHostName } catch (_: Throwable) { null }
                    h?.takeIf { it.endsWith("radio-browser.info") }
                }
                .distinct()
        } catch (_: Throwable) { emptyList() }
        val list = (found.shuffled() + fallback.shuffled()).distinct()
        servers = list
        return list
    }

    private fun get(pathAndQuery: String): String {
        val list = discover()
        var last: Throwable? = null
        for (host in list) {
            try {
                val conn = URL("https://$host$pathAndQuery").openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent", "Radiola/1.0 (Android)")
                conn.setRequestProperty("Accept", "application/json")
                try {
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        // ten serwer działa – niech będzie pierwszy
                        servers = listOf(host) + list.filterNot { it == host }
                        return body
                    } else last = IllegalStateException("HTTP ${conn.responseCode}")
                } finally {
                    conn.disconnect()
                }
            } catch (e: Throwable) { last = e }
        }
        throw last ?: IllegalStateException("Brak serwerów")
    }

    private fun parse(json: String): List<Station> {
        val arr = JSONArray(json)
        val out = ArrayList<Station>(arr.length())
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val s = Station.fromApi(arr.getJSONObject(i))
            if (s.url.isBlank() || s.uuid.isBlank()) continue
            val key = s.name.lowercase() + "|" + s.url.substringBefore('?')
            if (seen.add(key)) out += s
        }
        return out
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun search(
        name: String? = null,
        tag: String? = null,
        countryCode: String? = null,
        limit: Int = 80,
    ): List<Station> = withContext(Dispatchers.IO) {
        val q = StringBuilder("/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=$limit")
        if (!name.isNullOrBlank()) q.append("&name=").append(enc(name.trim()))
        if (!tag.isNullOrBlank()) q.append("&tag=").append(enc(tag.trim()))
        if (!countryCode.isNullOrBlank()) q.append("&countrycode=").append(enc(countryCode.trim()))
        parse(get(q.toString()))
    }

    suspend fun top(limit: Int = 80): List<Station> = withContext(Dispatchers.IO) {
        parse(get("/json/stations/topclick/$limit?hidebroken=true"))
    }

    /** Uprzejme zgłoszenie kliknięcia (statystyka katalogu). */
    fun click(uuid: String) {
        if (uuid.startsWith("seed-")) return
        io.launch { try { get("/json/url/$uuid") } catch (_: Throwable) {} }
    }
}
