package pl.radiola.player.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.radio.Reception
import pl.radiola.player.ui.radio.DialSpec
import pl.radiola.player.ui.radio.Jack
import pl.radiola.player.ui.radio.PianoKey
import pl.radiola.player.ui.radio.BeskidFront
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.MiniVisualizer
import pl.radiola.player.ui.skins.SegmentDisplay
import pl.radiola.player.ui.skins.SkinButton
import pl.radiola.player.ui.skins.SkinIconButton
import pl.radiola.player.ui.skins.SkinLayout
import pl.radiola.player.ui.skins.SkinPanel
import pl.radiola.player.ui.skins.SkinSlider
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.TimeStyle
import pl.radiola.player.ui.skins.formatTime
import pl.radiola.player.ui.skins.segmentWidth
import pl.radiola.player.ui.skins.skinButtonContent
import pl.radiola.player.viz.AudioAnalyzer

data class PlayerActions(
    val openViz: () -> Unit,
    val openLibrary: () -> Unit,
    val openRadio: () -> Unit,
    val fullscreenVideo: () -> Unit,
    val videoAllowed: Boolean,
)

@Composable
fun PlayerScreen(actions: PlayerActions) {
    val skin = LocalSkin.current
    val s by PlayerEngine.state.collectAsStateWithLifecycle()
    when (skin.layout) {
        SkinLayout.MODERN -> ModernPlayer(s, actions)
        SkinLayout.WINDOW -> WindowPlayer(s, actions)
        SkinLayout.TERMINAL -> TerminalPlayer(s, actions)
        SkinLayout.RADIO -> RadioPlayer(s, actions)
    }
}

// ============================================================== MODERN

@Composable
private fun ModernPlayer(s: PlayerEngine.State, a: PlayerActions) {
    val skin = LocalSkin.current
    var showQueue by remember { mutableStateOf(false) }
    val t = s.current
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        // nagłówek
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            pl.radiola.player.ui.skins.CircleIcon(Icons.Rounded.QueueMusic, "Kolejka", { showQueue = !showQueue })
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinText(if (s.isRadio) "Radio internetowe" else "Teraz gra", size = 15.sp, weight = FontWeight.SemiBold)
                SkinText("${s.queue.size} w kolejce", size = 11.sp, color = skin.textDim)
            }
            pl.radiola.player.ui.skins.CircleIcon(Icons.Rounded.AutoAwesome, "Wizualizacje", a.openViz)
        }
        Spacer(Modifier.height(12.dp))

        if (showQueue) {
            SkinPanel(Modifier.fillMaxWidth().weight(1f), padding = 4.dp) { QueueList(s, Modifier.fillMaxSize()) }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (t == null) EmptyPlayerHint()
                else ArtOrVideo(
                    s,
                    Modifier.aspectRatio(if (t.isVideo || s.hasVideo) 16f / 9f else 1f, matchHeightConstraintsFirst = true),
                    a.videoAllowed, a.fullscreenVideo, skin.corner,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        // karta hero
        SkinPanel(Modifier.fillMaxWidth(), hero = true, padding = 16.dp) {
            val onInk = skin.onInk
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkinText(
                    listOfNotNull(t?.formatLabel, if (s.isRadio) "na żywo" else null, if (s.buffering) "buforowanie…" else null).joinToString(" · "),
                    size = 11.sp, color = onInk.copy(alpha = 0.55f), modifier = Modifier.weight(1f),
                )
                if (s.isRadio) {
                    val r by Reception.info.collectAsStateWithLifecycle()
                    SkinText("sygnał ${(r.quality * 100).toInt()}%", size = 11.sp, color = skin.accent, weight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(4.dp))
            SkinText(
                (if (s.isRadio && s.nowPlaying.isNotBlank()) s.nowPlaying else t?.title) ?: "Radiola",
                size = 20.sp, weight = FontWeight.Bold, color = onInk, marquee = true,
            )
            SkinText(
                (if (s.isRadio) t?.title else t?.artist)?.ifBlank { null } ?: "—",
                size = 13.sp, color = onInk.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                SkinText(formatTime(s.positionMs), size = 30.sp, weight = FontWeight.Bold, color = onInk, mono = skin.uppercase)
                Spacer(Modifier.width(6.dp))
                SkinText(if (s.isRadio) "LIVE" else "/ " + formatTime(s.durationMs), size = 12.sp, color = onInk.copy(alpha = 0.55f), modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.width(12.dp))
                MiniVisualizer(Modifier.weight(1f).height(40.dp), bars = 24)
            }
            if (!s.isRadio) {
                SkinSlider(s.progress, { }, onChangeFinished = { PlayerEngine.seekFraction(it) }, barcode = skin.id.startsWith("ai_orange"))
            }
        }
        Spacer(Modifier.height(14.dp))

        // transport
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SkinIconButton(Icons.Rounded.Shuffle, "Losowo", PlayerEngine::toggleShuffle, active = s.shuffle, size = 42.dp)
            SkinIconButton(Icons.Rounded.SkipPrevious, "Poprzedni", PlayerEngine::prev, size = 50.dp)
            SkinButton({ PlayerEngine.togglePlay() }, Modifier.widthIn(min = 110.dp), primary = true, height = 60.dp) {
                Icon(if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Graj/Pauza", tint = skinButtonContent(true), modifier = Modifier.size(32.dp))
            }
            SkinIconButton(Icons.Rounded.SkipNext, "Następny", { PlayerEngine.next() }, size = 50.dp)
            SkinIconButton(
                if (s.repeat == PlayerEngine.Repeat.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Powtarzaj",
                PlayerEngine::cycleRepeat, active = s.repeat != PlayerEngine.Repeat.OFF, size = 42.dp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VolumeUp, null, tint = skin.textDim, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            SkinSlider(s.volume / 100f, { PlayerEngine.setVolume((it * 100).toInt()) }, Modifier.weight(1f), height = 24.dp)
        }
    }
}


// ============================================================== WINDOW (klasyczne okna)

@Composable
private fun WindowFrame(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val skin = LocalSkin.current
    Column(modifier) {
        // pasek tytułu z "prążkami"
        Row(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(skin.titleBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stripes(Modifier.weight(1f).height(8.dp))
            Spacer(Modifier.width(6.dp))
            SkinText(title, size = 11.sp, weight = FontWeight.Bold, color = skin.titleBarText)
            Spacer(Modifier.width(6.dp))
            Stripes(Modifier.weight(1f).height(8.dp))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(10.dp).border(1.dp, skin.titleBarText.copy(alpha = 0.7f)))
        }
        SkinPanel(Modifier.fillMaxWidth(), padding = 8.dp) { content() }
    }
}

@Composable
private fun Stripes(modifier: Modifier) {
    val skin = LocalSkin.current
    Canvas(modifier) {
        var y = 0f
        while (y < size.height) {
            drawLine(skin.titleBarText.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.2f)
            y += 3f
        }
    }
}

@Composable
private fun LcdBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val skin = LocalSkin.current
    Box(
        modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(skin.corner.coerceAtMost(6.dp)))
            .background(skin.lcdBg)
            .border(1.dp, skin.outline.copy(alpha = 0.7f))
            .padding(6.dp)
    ) { content() }
}

@Composable
private fun WindowPlayer(s: PlayerEngine.State, a: PlayerActions) {
    val skin = LocalSkin.current
    val t = s.current
    Column(
        Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WindowFrame("RADIOLA") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LcdBox(Modifier.width(132.dp).height(84.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SkinText(if (s.playing) "▶" else if (s.stopped) "■" else "❚❚", size = 11.sp, color = skin.lcdText, mono = true)
                            Spacer(Modifier.width(6.dp))
                            val time = formatTime(s.positionMs).padStart(5, ' ')
                            if (skin.time == TimeStyle.SEGMENT7) SegmentDisplay(time, skin.lcdText, Modifier.width(segmentWidth(time, 26.dp)), 26.dp)
                            else SkinText(time, size = 22.sp, color = skin.lcdText, mono = true)
                        }
                        Spacer(Modifier.height(4.dp))
                        MiniVisualizer(Modifier.fillMaxWidth().height(34.dp), bars = 19)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LcdBox(Modifier.fillMaxWidth()) {
                        val title = when {
                            t == null -> "*** RADIOLA *** Wybierz utwór z biblioteki ***"
                            s.isRadio && s.nowPlaying.isNotBlank() -> "${t.title} — ${s.nowPlaying}"
                            t.artist.isNotBlank() -> "${t.artist} - ${t.title}"
                            else -> t.title
                        }
                        SkinText("$title  ***  ", size = 12.sp, color = skin.lcdText, marquee = true, mono = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        InfoChip(t?.formatLabel ?: "---")
                        InfoChip(if (s.isRadio) "LIVE" else formatTime(s.durationMs))
                        InfoChip(if (s.buffering) "BUF" else if (s.playing) "STEREO" else "IDLE")
                    }
                    SkinSlider(s.volume / 100f, { PlayerEngine.setVolume((it * 100).toInt()) }, height = 20.dp)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (!s.isRadio) SkinSlider(s.progress, { }, onChangeFinished = { PlayerEngine.seekFraction(it) }, height = 22.dp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                SkinIconButton(Icons.Rounded.SkipPrevious, "Poprzedni", PlayerEngine::prev, size = 38.dp)
                SkinIconButton(Icons.Rounded.PlayArrow, "Graj", PlayerEngine::play, size = 38.dp, active = s.playing)
                SkinIconButton(Icons.Rounded.Pause, "Pauza", PlayerEngine::pause, size = 38.dp, active = !s.playing && !s.stopped)
                SkinIconButton(Icons.Rounded.Stop, "Stop", PlayerEngine::stop, size = 38.dp)
                SkinIconButton(Icons.Rounded.SkipNext, "Następny", { PlayerEngine.next() }, size = 38.dp)
                SkinIconButton(Icons.Rounded.Eject, "Otwórz", a.openLibrary, size = 38.dp)
                Spacer(Modifier.weight(1f))
                SkinIconButton(Icons.Rounded.Shuffle, "Losowo", PlayerEngine::toggleShuffle, size = 34.dp, active = s.shuffle)
                SkinIconButton(
                    if (s.repeat == PlayerEngine.Repeat.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Powtarzaj",
                    PlayerEngine::cycleRepeat, size = 34.dp, active = s.repeat != PlayerEngine.Repeat.OFF,
                )
            }
        }

        if (t != null && (t.isVideo || s.hasVideo) && a.videoAllowed) {
            WindowFrame("WIDEO") {
                ArtOrVideo(s, Modifier.fillMaxWidth().aspectRatio(16f / 9f), true, a.fullscreenVideo, 0.dp)
            }
        } else {
            WindowFrame("WIZUALIZACJA") {
                Box {
                    LcdBox(Modifier.fillMaxWidth().height(120.dp)) {
                        MiniVisualizer(Modifier.fillMaxSize(), bars = 28)
                    }
                    Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
                        SkinButton(a.openViz, height = 30.dp) {
                            SkinText("✦ Pełny ekran", size = 11.sp, color = skinButtonContent(false))
                        }
                    }
                }
            }
        }

        WindowFrame("PLAYLISTA", Modifier.weight(1f)) {
            LcdBox(Modifier.fillMaxSize()) { QueueList(s, Modifier.fillMaxSize(), lcd = true) }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    val skin = LocalSkin.current
    Box(Modifier.background(skin.lcdBg).border(1.dp, skin.outline.copy(alpha = 0.6f)).padding(horizontal = 5.dp, vertical = 2.dp)) {
        SkinText(text, size = 10.sp, color = skin.lcdText, mono = true)
    }
}

// ============================================================== TERMINAL

@Composable
private fun TerminalPlayer(s: PlayerEngine.State, a: PlayerActions) {
    val skin = LocalSkin.current
    val t = s.current
    val blink by rememberInfiniteTransition(label = "cursor").animateFloat(
        0f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "blink",
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        SkinText("RADIOLA OS v1.0 — TERMINAL MEDIÓW", size = 14.sp, weight = FontWeight.Bold)
        SkinText("=".repeat(40), size = 12.sp, color = skin.textDim, mono = true)
        Spacer(Modifier.height(6.dp))
        val status = when {
            t == null -> "BRAK DANYCH"
            s.buffering -> "ŁĄCZENIE..."
            s.playing -> "ODTWARZANIE"
            s.stopped -> "ZATRZYMANO"
            else -> "WSTRZYMANO"
        }
        TermLine("STATUS", status + if (blink > 0.5f) " █" else "")
        TermLine(if (s.isRadio) "STACJA" else "UTWÓR", t?.title ?: "---", marquee = true)
        TermLine(if (s.isRadio) "NA ANTENIE" else "WYKONAWCA", (if (s.isRadio) s.nowPlaying else t?.artist)?.ifBlank { null } ?: "---", marquee = true)
        TermLine("FORMAT", t?.formatLabel ?: "---")
        if (s.isRadio) {
            val r by Reception.info.collectAsStateWithLifecycle()
            val bars = (r.quality * 10).toInt()
            TermLine("SYGNAŁ", "[" + "#".repeat(bars) + ".".repeat(10 - bars) + "] ${(r.quality * 100).toInt()}%")
        }
        Spacer(Modifier.height(8.dp))
        SkinText(
            "[ " + formatTime(s.positionMs) + " / " + (if (s.isRadio) "NA ŻYWO" else formatTime(s.durationMs)) + " ]",
            size = 24.sp, weight = FontWeight.Bold,
        )
        if (!s.isRadio) SkinSlider(s.progress, { }, onChangeFinished = { PlayerEngine.seekFraction(it) }, height = 22.dp)
        Spacer(Modifier.height(6.dp))
        MiniVisualizer(Modifier.fillMaxWidth().height(70.dp), bars = 32)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TermBtn("<<") { PlayerEngine.prev() }
            TermBtn(if (s.playing) "PAUZA" else "GRAJ", primary = true, modifier = Modifier.weight(1f)) { PlayerEngine.togglePlay() }
            TermBtn(">>") { PlayerEngine.next() }
            TermBtn("STOP") { PlayerEngine.stop() }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TermBtn("LOS:" + if (s.shuffle) "TAK" else "NIE", active = s.shuffle) { PlayerEngine.toggleShuffle() }
            TermBtn("POWT:" + when (s.repeat) { PlayerEngine.Repeat.OFF -> "NIE"; PlayerEngine.Repeat.ALL -> "WSZ"; PlayerEngine.Repeat.ONE -> "1" }) { PlayerEngine.cycleRepeat() }
            TermBtn("WIZUAL.", modifier = Modifier.weight(1f)) { a.openViz() }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkinText("GŁOŚN.", size = 12.sp)
            Spacer(Modifier.width(8.dp))
            SkinSlider(s.volume / 100f, { PlayerEngine.setVolume((it * 100).toInt()) }, Modifier.weight(1f), height = 20.dp)
        }
        Spacer(Modifier.height(8.dp))
        SkinText("> KOLEJKA:", size = 12.sp, color = skin.textDim)
        if (t != null && (t.isVideo || s.hasVideo) && a.videoAllowed) {
            ArtOrVideo(s, Modifier.fillMaxWidth().aspectRatio(16f / 9f), true, a.fullscreenVideo, 0.dp)
        } else {
            QueueList(s, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TermLine(k: String, v: String, marquee: Boolean = false) {
    val skin = LocalSkin.current
    Row {
        SkinText("> $k:", size = 13.sp, color = skin.textDim)
        Spacer(Modifier.width(6.dp))
        SkinText(v, size = 13.sp, weight = FontWeight.Bold, marquee = marquee, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TermBtn(label: String, modifier: Modifier = Modifier, primary: Boolean = false, active: Boolean = false, onClick: () -> Unit) {
    SkinButton(onClick, modifier, primary = primary, active = active, height = 38.dp) {
        SkinText("[ $label ]", size = 13.sp, weight = FontWeight.Bold, color = skinButtonContent(primary, active))
    }
}

// ============================================================== RADIO (skórka PRL) — zawsze poziomo

@Composable
private fun RadioPlayer(s: PlayerEngine.State, a: PlayerActions) {
    val t = s.current
    val tone by pl.radiola.player.Prefs.tone.collectAsStateWithLifecycle()
    var queueOpen by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = queueOpen) { queueOpen = false }
    val dur = s.durationMs.coerceAtLeast(1L)
    val minutes = (dur / 60000L).toInt().coerceAtLeast(1)
    val stepMin = when { minutes <= 6 -> 1; minutes <= 15 -> 2; minutes <= 40 -> 5; else -> 10 }
    val ticks = (0..minutes step stepMin).map { (it * 60000f / dur).coerceAtMost(1f) to "$it′" }
    var seekAcc by remember { mutableStateOf(-1f) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1D1916), Color(0xFF110F0D))))) {
        Box(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            BeskidFront(
                dial = DialSpec(0f, 1f, if (s.isRadio || t == null) emptyList() else ticks, if (s.isRadio) "LIVE" else "min"),
                needle = if (seekAcc >= 0f) seekAcc else if (s.isRadio) 0.5f else s.progress,
                powerOn = s.playing || s.buffering,
                signal = { (AudioAnalyzer.level * 1.6f).coerceIn(0f, 1f) },
                stereo = s.playing,
                stationName = t?.title ?: "Gramofon",
                infoLine = if (s.isRadio) s.nowPlaying else listOfNotNull(
                    t?.artist?.ifBlank { null },
                    if (t != null) formatTime(s.positionMs) + " / " + formatTime(s.durationMs) else null,
                ).joinToString(" · "),
                volume = s.volume / 100f,
                onVolume = { PlayerEngine.setVolume((it * 100).toInt()) },
                tone = tone,
                onTone = { PlayerEngine.setTone(it) },
                onTune = { d -> if (!s.isRadio) seekAcc = ((if (seekAcc < 0f) s.progress else seekAcc) + d).coerceIn(0f, 1f) },
                onTuneStart = { seekAcc = s.progress },
                onTuneEnd = { if (seekAcc >= 0f) PlayerEngine.seekFraction(seekAcc); seekAcc = -1f },
                onDialTap = { f -> if (!s.isRadio) PlayerEngine.seekFraction(f) },
                power = PianoKey(if (s.playing) "❚❚" else "▶", if (s.playing) "pauza" else "graj", s.playing) { PlayerEngine.togglePlay() },
                bands = listOf(
                    PianoKey("◀◀", "poprz.", false) { PlayerEngine.prev() },
                    PianoKey("▶▶", "nast.", false) { PlayerEngine.next() },
                    PianoKey("LOS", "losowo", s.shuffle) { PlayerEngine.toggleShuffle() },
                    PianoKey("≡", "kolejka", queueOpen) { queueOpen = !queueOpen },
                ),
                round = PianoKey("✦", "wizual.", false) { a.openViz() },
                antenna = Jack("■", s.stopped, "stop") { PlayerEngine.stop() },
                nameplate = "radiola",
                badge = "GRAMOFON · CONCEPT",
                bandLetters = listOf("G", "M", "T", "A"),
            )
        }
        if (t != null && (t.isVideo || s.hasVideo) && a.videoAllowed && !queueOpen) {
            ArtOrVideo(
                s, Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth(0.3f).aspectRatio(16f / 9f),
                true, a.fullscreenVideo, 8.dp,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            queueOpen,
            enter = androidx.compose.animation.slideInHorizontally { it },
            exit = androidx.compose.animation.slideOutHorizontally { it },
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.42f),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFD6C9A6), Color(0xFFEDE3C6))))
                    .padding(8.dp)
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalSkin provides LocalSkin.current.copy(text = Color(0xFF2A1E12), textDim = Color(0xFF6A5A44), accent = Color(0xFFB0301E))
                ) { QueueList(s, Modifier.fillMaxSize()) }
            }
        }
    }
}
