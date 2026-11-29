package pl.radiola.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.Close
import pl.radiola.player.ui.radio.BeskidFront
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
import pl.radiola.player.ui.radio.nearestMarker
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.Skins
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
    val tone by Prefs.tone.collectAsStateWithLifecycle()
    val tiltOn by Prefs.tiltEnabled.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var list by rememberSaveable { mutableStateOf(RadioList.FAV) }
    var drawer by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Station>>(emptyList()) }
    var poland by remember { mutableStateOf<List<Station>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { Favorites.seedIfNeeded() }
    androidx.activity.compose.BackHandler(enabled = drawer) { drawer = false }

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
    // zmiana stacji (np. z kartoteki) — wskazówka płynnie jedzie na jej miejsce
    LaunchedEffect(playingStation?.uuid) {
        val ps = playingStation ?: return@LaunchedEffect
        if (!dragging) needle.animateTo(Favorites.freqFor(ps), tween(1100))
    }

    val (nearest, nearestDist) = nearestMarker(markers, needle.value)
    val playingFreq = playingStation?.let { Favorites.freqFor(it) }
    val detune = if (playingFreq != null) ((abs(needle.value - playingFreq) - 0.1f) / 0.5f).coerceIn(0f, 1f)
    else ((nearestDist - 0.1f) / 0.5f).coerceIn(0f, 1f)
    Reception.detune = if (playingFreq != null) detune else 0f
    if (dragging) Reception.setTuning(true, detune)

    // strojenie gałką/skalą: zatrzymanie wskazówki przy znaczniku włącza stację
    val lockId = if (dragging && nearest != null && nearestDist < 0.15f && nearest.id != playingStation?.uuid) nearest.id else null
    LaunchedEffect(lockId) {
        val id = lockId ?: return@LaunchedEffect
        delay(350)
        val st = Favorites.find(id) ?: return@LaunchedEffect
        playStation(st, favs)
    }

    fun note(msg: String) {
        flash = msg
        scope.launch { delay(2500); if (flash == msg) flash = "" }
    }

    fun search(name: String? = null, tag: String? = null) {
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

    fun selectList(l: RadioList) {
        if (drawer && list == l) { drawer = false; return }
        list = l
        drawer = true
        when (l) {
            RadioList.SEARCH -> { if (results.isEmpty() && !loading) search() }
            RadioList.POLAND -> {
                if (poland.isEmpty()) scope.launch {
                    loading = true; error = null
                    try { poland = RadioBrowser.search(countryCode = "PL", limit = 150) } catch (_: Throwable) { error = "Brak połączenia" }
                    loading = false
                }
            }
            else -> Unit
        }
    }

    val range = Favorites.BAND_MAX - Favorites.BAND_MIN
    val ticks = listOf(88f, 90f, 92f, 94f, 96f, 98f, 100f, 102f, 104f, 106f, 108f).map { it to it.toInt().toString() }

    CompositionLocalProvider(LocalSkin provides Skins.radioPrl) {
        Box(Modifier.fillMaxSize()) {
            StudioBackdrop()

            // ---------------- front radia, zawsze w poziomie
            Box(
                Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BeskidFront(
                    dial = DialSpec(Favorites.BAND_MIN, Favorites.BAND_MAX, ticks, "MHz", markers),
                    needle = (needle.value - Favorites.BAND_MIN) / range,
                    powerOn = s.playing || s.buffering || dragging,
                    signal = { if (s.playing) rec.quality * (1f - detune * 0.9f) else 0f },
                    stereo = s.playing && rec.quality > 0.6f && detune < 0.2f,
                    stationName = when {
                        dragging && nearest != null && nearestDist < 0.3f -> nearest.label
                        dragging -> "%.1f MHz".format(needle.value)
                        playingStation != null -> playingStation.name
                        else -> "Radiola"
                    },
                    infoLine = when {
                        flash.isNotBlank() -> flash
                        s.buffering -> "łączenie…"
                        s.isRadio && s.nowPlaying.isNotBlank() -> s.nowPlaying
                        s.isRadio -> playingStation?.subtitle ?: ""
                        else -> "kręć gałką albo przeciągnij skalę · klawisze U D Ś K otwierają kartotekę stacji"
                    },
                    volume = s.volume / 100f,
                    onVolume = { PlayerEngine.setVolume((it * 100).toInt()) },
                    tone = tone,
                    onTone = { PlayerEngine.setTone(it) },
                    onTune = { d ->
                        scope.launch {
                            needle.snapTo((needle.value + d * range).coerceIn(Favorites.BAND_MIN, Favorites.BAND_MAX))
                        }
                    },
                    onTuneStart = { dragging = true; Reception.setTuning(true, detune) },
                    onTuneEnd = { dragging = false; Reception.setTuning(false, detune) },
                    onDialTap = { f ->
                        val target = Favorites.BAND_MIN + f * range
                        val (m, d) = nearestMarker(markers, target)
                        val st = m?.let { Favorites.find(it.id) }
                        if (st != null && d < 0.8f) {
                            scope.launch { needle.animateTo(st.dialFreq, tween(700)) }
                            if (st.uuid != playingStation?.uuid) playStation(st, favs)
                        } else {
                            scope.launch { needle.animateTo(target, tween(500)) }
                        }
                    },
                    power = PianoKey("⏻", "sieć", s.playing || s.buffering) {
                        if (s.playing || s.buffering) PlayerEngine.stop()
                        else if (cur?.isStream == true) PlayerEngine.play()
                        else {
                            val (m, d) = nearestMarker(markers, needle.value)
                            val st = m?.let { Favorites.find(it.id) }
                            if (st != null && d < 1.5f) playStation(st, favs)
                            else if (favs.isNotEmpty()) playStation(favs.first(), favs)
                            else selectList(RadioList.SEARCH)
                        }
                    },
                    bands = listOf(
                        PianoKey("U", "ulubione", drawer && list == RadioList.FAV) { selectList(RadioList.FAV) },
                        PianoKey("D", "ostatnie", drawer && list == RadioList.RECENT) { selectList(RadioList.RECENT) },
                        PianoKey("Ś", "Polska", drawer && list == RadioList.POLAND) { selectList(RadioList.POLAND) },
                        PianoKey("K", "świat", drawer && list == RadioList.SEARCH) { selectList(RadioList.SEARCH) },
                    ),
                    round = PianoKey("ARCz", "dostrój", false) {
                        val (m, _) = nearestMarker(markers, needle.value)
                        val st = m?.let { Favorites.find(it.id) }
                        if (st != null) {
                            scope.launch { needle.animateTo(st.dialFreq, tween(500)) }
                            if (st.uuid != playingStation?.uuid) playStation(st, favs)
                            Reception.detune = 0f
                        }
                    },
                    antenna = Jack("ANT", rec.antenna) {
                        Reception.setAntenna(!rec.antenna)
                        note(if (!rec.antenna) "antena zewnętrzna podłączona — lepszy odbiór" else "antena odłączona")
                    },
                )
            }

            // ---------------- uchwyt kartoteki
            if (!drawer) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .background(Paper.copy(alpha = 0.92f))
                        .clickable { selectList(list) }
                        .padding(horizontal = 6.dp, vertical = 14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Radio, null, tint = Ink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(4.dp))
                        "STACJE".forEach { ch -> SkinText(ch.toString(), size = 10.sp, weight = FontWeight.Bold, color = Ink) }
                    }
                }
            }

            // ---------------- kartoteka stacji (wysuwana)
            AnimatedVisibility(
                drawer,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.46f),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                        .background(Brush.horizontalGradient(listOf(PaperDark, Paper)))
                        .border(1.dp, Color.Black.copy(alpha = 0.3f), RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkinText(
                            when (list) {
                                RadioList.FAV -> "Ulubione (${favs.size})"
                                RadioList.RECENT -> "Ostatnio słuchane"
                                RadioList.POLAND -> "Polskie stacje"
                                RadioList.SEARCH -> "Stacje świata"
                            },
                            size = 16.sp, weight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f),
                        )
                        SkinText("Pliki ›", size = 12.sp, color = Red, weight = FontWeight.Bold, modifier = Modifier.clickable { onOpenLibrary() }.padding(6.dp))
                        Icon(Icons.Rounded.Close, "Zamknij", tint = Ink, modifier = Modifier.size(28.dp).clickable { drawer = false }.padding(4.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    SignalStrip(
                        active = s.isRadio && s.playing, quality = rec.quality, tilt = rec.tiltDeg, targetTilt = rec.targetTiltDeg,
                        hintX = rec.hintX, hintY = rec.hintY, showHint = hint, sensor = rec.sensorAvailable, tiltOn = tiltOn,
                    )
                    if (list == RadioList.SEARCH) {
                        Spacer(Modifier.height(8.dp))
                        SearchField(query, { query = it }) { search(name = query) }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { GenreChip("Top świat") { query = ""; search() } }
                            items(GENRES) { (tag, label) -> GenreChip(label) { query = ""; search(tag = tag) } }
                        }
                    }
                    if (loading) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Red, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            SkinText("Przeszukiwanie eteru…", size = 12.sp, color = InkDim)
                        }
                    }
                    error?.let { Spacer(Modifier.height(6.dp)); SkinText(it, size = 12.sp, color = Red) }
                    if (list == RadioList.FAV && favs.isEmpty()) {
                        SkinText("Dodaj stacje sercem w kartotece K (świat) lub Ś (Polska) — dostaną miejsce na skali.", size = 12.sp, color = InkDim, maxLines = 3)
                    }
                    Spacer(Modifier.height(8.dp))
                    val shown = when (list) {
                        RadioList.FAV -> favs
                        RadioList.SEARCH -> results
                        RadioList.POLAND -> poland
                        RadioList.RECENT -> recent
                    }
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(shown, key = { i, st -> "${list.name}:$i:${st.uuid}" }) { i, st ->
                            StationRow(
                                st,
                                playing = st.uuid == playingStation?.uuid,
                                favorite = favs.any { it.uuid == st.uuid },
                                onPlay = {
                                    PlayerEngine.playQueue(shown.map { it.toTrack() }, i)
                                    Favorites.addRecent(shown[i])
                                    drawer = false
                                },
                                onFav = { Favorites.toggle(st) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tło "studio": grafitowa ściana, ciepłe światło punktowe i blat. */
@Composable
private fun StudioBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1D1916), Color(0xFF110F0D))))
        drawRect(
            Brush.radialGradient(
                listOf(Color(0x33FFC27A), Color.Transparent),
                center = Offset(size.width * 0.45f, size.height * 0.05f), radius = size.width * 0.6f,
            )
        )
        val floor = size.height * 0.86f
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF2B221B), Color(0xFF17120E)), startY = floor, endY = size.height),
            topLeft = Offset(0f, floor), size = androidx.compose.ui.geometry.Size(size.width, size.height - floor),
        )
        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, floor), Offset(size.width, floor), 1.5f)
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
