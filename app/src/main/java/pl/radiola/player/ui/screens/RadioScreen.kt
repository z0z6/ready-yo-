package pl.radiola.player.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.radio.Favorites
import pl.radiola.player.radio.RadioBrowser
import pl.radiola.player.radio.Reception
import pl.radiola.player.radio.Station
import pl.radiola.player.ui.radio.DialMarker
import pl.radiola.player.ui.radio.DialSpec
import pl.radiola.player.ui.radio.Jack
import pl.radiola.player.ui.radio.PianoKey
import pl.radiola.player.ui.radio.UnitraFront
import pl.radiola.player.ui.radio.nearestMarker
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.Skins
import pl.radiola.player.ui.skins.drawWood
import kotlin.math.abs
import kotlin.math.atan2

private enum class RadioList { FAV, SEARCH, POLAND, RECENT }

private val Paper = Color(0xFFEDE3C6)
private val PaperDark = Color(0xFFD6C9A6)
private val Ink = Color(0xFF2A1E12)
private val InkDim = Color(0xFF6A5A44)
private val Red = Color(0xFFB0301E)

private val GENRES = listOf(
    "pop" to "Pop", "rock" to "Rock", "jazz" to "Jazz", "classical" to "Klasyczna", "news" to "Informacje",
    "electronic" to "Elektronika", "80s" to "Lata 80.", "chillout" to "Chillout", "metal" to "Metal",
    "hiphop" to "Hip-hop", "dance" to "Dance", "folk" to "Folk", "ambient" to "Ambient", "blues" to "Blues",
)

@Composable
fun RadioScreen(onOpenLibrary: () -> Unit) {
    val s by PlayerEngine.state.collectAsStateWithLifecycle()
    val favs by Favorites.favorites.collectAsStateWithLifecycle()
    val recent by Favorites.recent.collectAsStateWithLifecycle()
    val rec by Reception.info.collectAsStateWithLifecycle()
    val hint by Prefs.tuningHint.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var list by rememberSaveable { mutableStateOf(RadioList.FAV) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Station>>(emptyList()) }
    var poland by remember { mutableStateOf<List<Station>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var jackMsg by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { Favorites.seedIfNeeded() }

    val cur = s.current
    val playingStation: Station? = if (cur?.isStream == true) {
        Favorites.find(cur.stationUuid)
            ?: results.firstOrNull { it.uuid == cur.stationUuid }
            ?: poland.firstOrNull { it.uuid == cur.stationUuid }
            ?: Station(cur.stationUuid ?: cur.uri, cur.title, cur.uri)
    } else null

    val markers = buildList {
        favs.forEach { add(DialMarker(it.dialFreq, it.name, it.uuid)) }
        if (playingStation != null && favs.none { it.uuid == playingStation.uuid }) {
            add(DialMarker(Favorites.freqFor(playingStation), playingStation.name, playingStation.uuid, temporary = true))
        }
    }

    val needle = remember { Animatable(99.0f) }
    // gdy zmienia się stacja (np. wybrana z listy) — wskazówka płynnie jedzie na jej pozycję
    LaunchedEffect(playingStation?.uuid) {
        val ps = playingStation ?: return@LaunchedEffect
        if (!dragging) needle.animateTo(Favorites.freqFor(ps), tween(900))
    }

    val (nearest, nearestDist) = nearestMarker(markers, needle.value)
    val playingFreq = playingStation?.let { Favorites.freqFor(it) }
    val detune = if (playingFreq != null) ((abs(needle.value - playingFreq) - 0.1f) / 0.5f).coerceIn(0f, 1f)
    else ((nearestDist - 0.1f) / 0.5f).coerceIn(0f, 1f)
    Reception.detune = if (playingFreq != null) detune else 0f
    if (dragging) Reception.setTuning(true, detune)

    // dostrojenie do innej stacji przez gałkę: zatrzymaj wskazówkę na chwilę przy znaczniku
    val lockId = if (dragging && nearest != null && nearestDist < 0.15f && nearest.id != playingStation?.uuid) nearest.id else null
    LaunchedEffect(lockId) {
        val id = lockId ?: return@LaunchedEffect
        delay(350)
        val st = Favorites.find(id) ?: return@LaunchedEffect
        playStation(st, favs)
    }

    fun playList(stations: List<Station>, i: Int) {
        PlayerEngine.playQueue(stations.map { it.toTrack() }, i)
        Favorites.addRecent(stations[i])
    }

    fun search(name: String? = null, tag: String? = null) {
        list = RadioList.SEARCH
        loading = true; error = null
        scope.launch {
            try {
                results = if (name.isNullOrBlank() && tag.isNullOrBlank()) RadioBrowser.top(100)
                else RadioBrowser.search(name = name, tag = tag, limit = 100)
                if (results.isEmpty()) error = "Brak wyników"
            } catch (e: Throwable) {
                error = "Brak połączenia z katalogiem stacji"
            }
            loading = false
        }
    }

    val specks = remember { val r = kotlin.random.Random(7); List(150) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }

    CompositionLocalProvider(LocalSkin provides Skins.radioPrl) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF2A190D))
        ) {
            Canvas(Modifier.fillMaxSize()) { drawWood(Color(0xFF2A190D), Color(0xFF4A2E18), specks) }
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    UnitraFront(
                        dial = DialSpec(
                            min = Favorites.BAND_MIN, max = Favorites.BAND_MAX,
                            ticks = listOf(88f, 90f, 92f, 94f, 96f, 98f, 100f, 102f, 104f, 106f, 108f).map { it to it.toInt().toString() },
                            unit = "UKF MHz", markers = markers,
                        ),
                        needle = (needle.value - Favorites.BAND_MIN) / (Favorites.BAND_MAX - Favorites.BAND_MIN),
                        powerOn = s.playing || s.buffering || dragging,
                        eye = { if (s.playing) rec.quality * (1f - detune * 0.9f) else 0.05f },
                        stereo = s.playing && rec.quality > 0.6f && detune < 0.2f,
                        stationName = when {
                            dragging && nearest != null && nearestDist < 0.3f -> nearest.label
                            dragging -> "%.1f MHz".format(needle.value)
                            playingStation != null -> playingStation.name
                            else -> "Wybierz stację"
                        },
                        infoLine = when {
                            jackMsg.isNotBlank() -> jackMsg
                            s.buffering -> "Łączenie…"
                            s.isRadio && s.nowPlaying.isNotBlank() -> s.nowPlaying
                            s.isRadio -> playingStation?.subtitle ?: ""
                            else -> "Kręć gałką strojenia albo wybierz stację z listy"
                        },
                        volume = s.volume / 100f,
                        onVolume = { PlayerEngine.setVolume((it * 100).toInt()) },
                        onTune = { d ->
                            scope.launch {
                                needle.snapTo((needle.value + d * (Favorites.BAND_MAX - Favorites.BAND_MIN)).coerceIn(Favorites.BAND_MIN, Favorites.BAND_MAX))
                            }
                        },
                        onTuneStart = { dragging = true; Reception.setTuning(true, detune) },
                        onTuneEnd = { dragging = false; Reception.setTuning(false, detune) },
                        keys = listOf(
                            PianoKey("SIEĆ", if (s.playing) "wyłącz" else "włącz", s.playing || s.buffering) {
                                if (s.playing || s.buffering) PlayerEngine.stop()
                                else if (cur?.isStream == true) PlayerEngine.play()
                                else {
                                    val (m, d) = nearestMarker(markers, needle.value)
                                    val st = m?.let { Favorites.find(it.id) }
                                    if (st != null && d < 1.5f) playStation(st, favs) else if (favs.isNotEmpty()) playStation(favs.first(), favs)
                                }
                            },
                            PianoKey("UKF", "ulubione", list == RadioList.FAV) { list = RadioList.FAV },
                            PianoKey("KF", "szukaj", list == RadioList.SEARCH) {
                                list = RadioList.SEARCH
                                if (results.isEmpty() && !loading) search()
                            },
                            PianoKey("ŚR", "Polska", list == RadioList.POLAND) {
                                list = RadioList.POLAND
                                if (poland.isEmpty()) scope.launch {
                                    loading = true; error = null
                                    try { poland = RadioBrowser.search(countryCode = "PL", limit = 150) } catch (_: Throwable) { error = "Brak połączenia" }
                                    loading = false
                                }
                            },
                            PianoKey("DŁ", "ostatnie", list == RadioList.RECENT) { list = RadioList.RECENT },
                            PianoKey("ARCz", "dostrój", false) {
                                val (m, _) = nearestMarker(markers, needle.value)
                                val st = m?.let { Favorites.find(it.id) }
                                if (st != null) {
                                    scope.launch { needle.animateTo(st.dialFreq, tween(500)) }
                                    if (st.uuid != playingStation?.uuid) playStation(st, favs)
                                    Reception.detune = 0f
                                }
                            },
                        ),
                        jacks = listOf(
                            Jack("ANT.", rec.antenna) {
                                Reception.setAntenna(!rec.antenna)
                                jackMsg = if (!rec.antenna) "Antena zewnętrzna podłączona — lepszy odbiór" else "Antena odłączona"
                                scope.launch { delay(2500); jackMsg = "" }
                            },
                            Jack("GRAM.", false) { onOpenLibrary() },
                            Jack("MAGN.", false) {
                                jackMsg = "Magnetofon: nagrywanie strumieni nie jest wspierane"
                                scope.launch { delay(2500); jackMsg = "" }
                            },
                            Jack("SŁUCH.", false) {
                                jackMsg = "Podłącz prawdziwe słuchawki — radio gra dalej"
                                scope.launch { delay(2500); jackMsg = "" }
                            },
                        ),
                    )
                }

                item {
                    SignalStrip(
                        active = s.isRadio && s.playing,
                        quality = rec.quality,
                        tilt = rec.tiltDeg,
                        targetTilt = rec.targetTiltDeg,
                        hintX = rec.hintX, hintY = rec.hintY,
                        showHint = hint,
                        sensor = rec.sensorAvailable,
                        tiltOn = Prefs.tiltEnabled.collectAsStateWithLifecycle().value,
                    )
                }

                item {
                    PaperCard {
                        when (list) {
                            RadioList.FAV -> SkinText("Ulubione stacje (${favs.size})", size = 15.sp, weight = FontWeight.Bold, color = Ink)
                            RadioList.RECENT -> SkinText("Ostatnio słuchane", size = 15.sp, weight = FontWeight.Bold, color = Ink)
                            RadioList.POLAND -> SkinText("Polskie stacje", size = 15.sp, weight = FontWeight.Bold, color = Ink)
                            RadioList.SEARCH -> {
                                SearchField(query, { query = it }) { search(name = query) }
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item { GenreChip("Top świat") { query = ""; search() } }
                                    items(GENRES) { (tag, label) -> GenreChip(label) { query = ""; search(tag = tag) } }
                                }
                            }
                        }
                        if (loading) {
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = Red, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                SkinText("Przeszukiwanie eteru…", size = 13.sp, color = InkDim)
                            }
                        }
                        error?.let {
                            Spacer(Modifier.height(8.dp))
                            SkinText(it, size = 13.sp, color = Red)
                        }
                        if (list == RadioList.FAV && favs.isEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            SkinText("Dodaj stacje sercem w wyszukiwarce (klawisz KF). Każda ulubiona dostaje miejsce na skali UKF.", size = 12.sp, color = InkDim, maxLines = 3)
                        }
                    }
                }

                val shown = when (list) {
                    RadioList.FAV -> favs
                    RadioList.SEARCH -> results
                    RadioList.POLAND -> poland
                    RadioList.RECENT -> recent
                }
                itemsIndexed(shown, key = { i, st -> "${list.name}:$i:${st.uuid}" }) { i, st ->
                    StationRow(
                        st,
                        playing = st.uuid == playingStation?.uuid,
                        favorite = favs.any { it.uuid == st.uuid },
                        onPlay = { playList(shown, i) },
                        onFav = { Favorites.toggle(st) },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

private fun playStation(st: Station, favs: List<Station>) {
    val idx = favs.indexOfFirst { it.uuid == st.uuid }
    if (idx >= 0) PlayerEngine.playQueue(favs.map { it.toTrack() }, idx) else PlayerEngine.playTrack(st.toTrack())
    Favorites.addRecent(st)
}

@Composable
private fun PaperCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
            .border(1.dp, Color.Black.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) { content() }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFF8F2E2))
            .border(1.dp, InkDim.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = InkDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) SkinText("Nazwa stacji, np. Trójka, Jazz, BBC…", size = 14.sp, color = InkDim)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Ink, fontSize = 14.sp, fontFamily = FontFamily.Serif),
                cursorBrush = SolidColor(Red),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SkinText("SZUKAJ", size = 12.sp, weight = FontWeight.Bold, color = Red, modifier = Modifier.clickable { onSearch() })
    }
}

@Composable
private fun GenreChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF8F2E2))
            .border(1.dp, InkDim.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { SkinText(label, size = 12.sp, color = Ink) }
}

@Composable
private fun StationRow(st: Station, playing: Boolean, favorite: Boolean, onPlay: () -> Unit, onFav: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (playing) Color(0xFFF8E7C4) else Paper)
            .border(if (playing) 2.dp else 1.dp, if (playing) Red else Color.Black.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)).background(PaperDark),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Radio, null, tint = InkDim)
            if (st.favicon.isNotBlank()) {
                AsyncImage(st.favicon, null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            SkinText(st.name, size = 15.sp, weight = FontWeight.Bold, color = Ink)
            SkinText(st.subtitle.ifBlank { st.url }, size = 11.sp, color = InkDim)
        }
        if (favorite) SkinText("%.1f".format(st.dialFreq), size = 11.sp, color = Red, weight = FontWeight.Bold)
        Icon(
            if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (favorite) "Usuń z ulubionych" else "Dodaj do ulubionych",
            tint = if (favorite) Red else InkDim,
            modifier = Modifier.padding(start = 8.dp).size(26.dp).clickable(onClick = onFav),
        )
    }
}

@Composable
private fun SignalStrip(
    active: Boolean, quality: Float, tilt: Float, targetTilt: Float,
    hintX: Float, hintY: Float, showHint: Boolean, sensor: Boolean, tiltOn: Boolean,
) {
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SkinText(
                    if (!active) "Odbiornik w spoczynku" else "Sygnał ${(quality * 100).toInt()}%",
                    size = 15.sp, weight = FontWeight.Bold, color = Ink,
                )
                SkinText(
                    when {
                        !sensor -> "Brak akcelerometru — odbiór zawsze czysty"
                        !tiltOn -> "Symulacja odbioru wyłączona w ustawieniach"
                        !active -> "Włącz stację, potem ustawiaj telefon, by złapać najlepszy odbiór"
                        quality > 0.85f -> "Czysty odbiór — nie ruszaj radia!"
                        quality > 0.5f -> "Lekki szum — spróbuj innego nachylenia"
                        else -> "Słaby sygnał — obróć/przechyl telefon albo podłącz antenę (ANT.)"
                    },
                    size = 12.sp, color = InkDim, maxLines = 2,
                )
                if (showHint && active) {
                    SkinText(
                        "Nachylenie: ${tilt.toInt()}° · cel ≈ ${targetTilt.toInt()}° od poziomu",
                        size = 11.sp, color = Red,
                    )
                }
            }
            if (showHint && active) {
                val ang = Math.toDegrees(atan2(-hintY.toDouble(), hintX.toDouble())).toFloat()
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward, "Kierunek",
                    tint = Red, modifier = Modifier.size(28.dp).rotate(-ang),
                )
            }
            Spacer(Modifier.width(8.dp))
            // mini "S-metr"
            Canvas(Modifier.size(width = 70.dp, height = 30.dp)) {
                val n = 10
                val bw = size.width / n
                for (i in 0 until n) {
                    val on = active && (i + 1) / n.toFloat() <= quality + 0.05f
                    val h = size.height * (0.3f + 0.7f * (i + 1) / n)
                    drawRect(
                        if (on) (if (i < 3) Red else if (i < 7) Color(0xFFB07A1E) else Color(0xFF2E7D32)) else InkDim.copy(alpha = 0.2f),
                        topLeft = Offset(i * bw + 1f, size.height - h),
                        size = androidx.compose.ui.geometry.Size(bw - 2f, h),
                    )
                }
            }
        }
    }
}
