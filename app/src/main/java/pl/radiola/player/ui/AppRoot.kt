package pl.radiola.player.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.radiola.player.AppExit
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.ui.screens.LibraryScreen
import pl.radiola.player.ui.screens.PlayerActions
import pl.radiola.player.ui.screens.PlayerScreen
import pl.radiola.player.ui.screens.RadioScreen
import pl.radiola.player.ui.screens.SkinsScreen
import pl.radiola.player.ui.screens.VideoSurface
import pl.radiola.player.ui.screens.VisualizerScreen
import pl.radiola.player.ui.skins.BtnStyle
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.Skin
import pl.radiola.player.ui.skins.SkinBackground
import pl.radiola.player.ui.skins.SkinLayout
import pl.radiola.player.ui.skins.SkinSlider
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.Skins
import pl.radiola.player.ui.skins.bevel
import pl.radiola.player.ui.skins.drawWood
import pl.radiola.player.ui.skins.formatTime
import androidx.compose.ui.draw.drawBehind

enum class Tab(val label: String, val icon: ImageVector) {
    PLAYER("Odtwarzacz", Icons.Rounded.GraphicEq),
    LIBRARY("Biblioteka", Icons.Rounded.LibraryMusic),
    RADIO("Radio", Icons.Rounded.Radio),
    SKINS("Skórki", Icons.Rounded.Palette),
}

fun Skin.colorScheme() = if (dark) darkColorScheme(
    primary = accent, onPrimary = onAccent, secondary = ink, onSecondary = onInk,
    background = bg, onBackground = text, surface = surface2, onSurface = text,
    surfaceVariant = surface, onSurfaceVariant = textDim, outline = outline,
) else lightColorScheme(
    primary = accent, onPrimary = onAccent, secondary = ink, onSecondary = onInk,
    background = bg, onBackground = text, surface = surface2, onSurface = text,
    surfaceVariant = surface, onSurfaceVariant = textDim, outline = outline,
)

@Composable
fun AppRoot(initialTab: Tab = Tab.PLAYER, requestedTab: Tab? = null, onTabConsumed: () -> Unit = {}) {
    val skinId by Prefs.skinId.collectAsStateWithLifecycle()
    val skin = Skins.byId(skinId)
    var tab by rememberSaveable { mutableStateOf(if (skin.layout == SkinLayout.RADIO) Tab.RADIO else initialTab) }
    var showViz by rememberSaveable { mutableStateOf(false) }
    var videoFull by remember { mutableStateOf(false) }

    // Wstecz dwa razy w ciągu 2 s = zakończenie aplikacji
    // (wizualizacje, pełny ekran wideo i kartoteka radia mają własne, ważniejsze obsługi Wstecz)
    var lastBack by remember { mutableStateOf(0L) }
    val ctxBack = LocalContext.current
    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000) {
            AppExit.quit(ctxBack)
        } else {
            lastBack = now
            android.widget.Toast.makeText(ctxBack, "Naciśnij Wstecz jeszcze raz, aby zakończyć Radiolę", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) { tab = requestedTab; onTabConsumed() }
    }

    val view = LocalView.current
    val ctx = LocalContext.current
    // Moduł radia (zakładka Radio oraz odtwarzacz w skórce Radio PRL) — zawsze w poziomie
    val landscapeRadio = tab == Tab.RADIO || (tab == Tab.PLAYER && skin.layout == SkinLayout.RADIO)
    DisposableEffect(landscapeRadio) {
        val act = ctx as? Activity
        val ctl = act?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (landscapeRadio) {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (landscapeRadio) {
                act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ctl?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    val lightBars = !skin.dark && !landscapeRadio
    SideEffect {
        val w = (ctx as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = lightBars && !showViz && !videoFull
            isAppearanceLightNavigationBars = lightBars && !showViz && !videoFull
        }
    }

    CompositionLocalProvider(LocalSkin provides skin) {
        MaterialTheme(
            colorScheme = skin.colorScheme(),
            typography = Typography(bodyLarge = TextStyle(fontFamily = skin.font)),
        ) {
          Box(Modifier.fillMaxSize()) {
            if (landscapeRadio) {
                // poziomy układ radia: drewniana szyna nawigacji + front na całą resztę ekranu
                Row(Modifier.fillMaxSize().background(Color(0xFF110F0D)).displayCutoutPadding()) {
                    WoodRail(tab) { tab = it }
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        if (tab == Tab.RADIO) RadioScreen(onOpenLibrary = { tab = Tab.LIBRARY })
                        else PlayerScreen(
                            PlayerActions(
                                openViz = { showViz = true },
                                openLibrary = { tab = Tab.LIBRARY },
                                openRadio = { tab = Tab.RADIO },
                                fullscreenVideo = { videoFull = true },
                                videoAllowed = !videoFull && !showViz,
                            )
                        )
                    }
                }
            } else
            SkinBackground(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(if (tab == Tab.RADIO) Modifier else Modifier.statusBarsPadding())
                    ) {
                        when (tab) {
                            Tab.PLAYER -> PlayerScreen(
                                PlayerActions(
                                    openViz = { showViz = true },
                                    openLibrary = { tab = Tab.LIBRARY },
                                    openRadio = { tab = Tab.RADIO },
                                    fullscreenVideo = { videoFull = true },
                                    videoAllowed = !videoFull && !showViz,
                                )
                            )
                            Tab.LIBRARY -> LibraryScreen(onPlayed = { tab = Tab.PLAYER })
                            Tab.RADIO -> Box(Modifier.fillMaxSize()) {
                                RadioScreen(onOpenLibrary = { tab = Tab.LIBRARY })
                            }
                            Tab.SKINS -> SkinsScreen()
                        }
                    }
                    if (tab != Tab.PLAYER) MiniPlayer(onOpen = { tab = Tab.PLAYER })
                    NavBar(tab) { tab = it }
                }
            }

            AnimatedVisibility(showViz, enter = fadeIn(), exit = fadeOut()) {
                VisualizerScreen(onClose = { showViz = false })
            }
            if (videoFull) FullscreenVideo(onClose = { videoFull = false })
          }
        }
    }
}

/** Pionowa szyna nawigacji w orzechowej okleinie — dla poziomego modułu radia. */
@Composable
private fun WoodRail(tab: Tab, onSelect: (Tab) -> Unit) {
    val specks = remember { val r = kotlin.random.Random(3); List(40) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Column(
        Modifier
            .fillMaxHeight()
            .width(64.dp)
            .drawBehind { drawWood(Color(0xFF26170C), Color(0xFF4A2E18), specks) }
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Tab.entries.forEach { t ->
            val active = t == tab
            Column(
                Modifier
                    .width(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) Color(0xFFEDE3C6) else Color.Black.copy(alpha = 0.25f))
                    .clickable { onSelect(t) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(t.icon, t.label, tint = if (active) Color(0xFF2A1E12) else Color(0xFFD8C8A8), modifier = Modifier.size(20.dp))
                SkinText(t.label, size = 8.sp, color = if (active) Color(0xFF2A1E12) else Color(0xFFD8C8A8), weight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        val ctx = LocalContext.current
        Column(
            Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF7A1E14))
                .clickable { AppExit.quit(ctx) }
                .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, "Zakończ", tint = Color(0xFFFFE2D8), modifier = Modifier.size(20.dp))
            SkinText("Zakończ", size = 8.sp, color = Color(0xFFFFE2D8), weight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit) {
    val skin = LocalSkin.current
    val s by PlayerEngine.state.collectAsStateWithLifecycle()
    val t = s.current ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(skin.corner.coerceAtMost(18.dp)))
            .background(if (skin.layout == SkinLayout.RADIO) Color(0xFF2A190D) else skin.surface)
            .border(1.dp, skin.outline.copy(alpha = 0.7f), RoundedCornerShape(skin.corner.coerceAtMost(18.dp)))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SkinText(if (s.isRadio && s.nowPlaying.isNotBlank()) s.nowPlaying else t.title, size = 13.sp, weight = FontWeight.SemiBold, marquee = true)
            SkinText(
                if (s.isRadio) "📻 " + t.title else formatTime(s.positionMs) + " / " + formatTime(s.durationMs),
                size = 11.sp, color = skin.textDim,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(skin.accent).clickable { PlayerEngine.togglePlay() },
            contentAlignment = Alignment.Center,
        ) { Icon(if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Graj/Pauza", tint = skin.onAccent) }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable { PlayerEngine.next() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.SkipNext, "Następny", tint = skin.text) }
    }
}

@Composable
private fun NavBar(tab: Tab, onSelect: (Tab) -> Unit) {
    val skin = LocalSkin.current
    val floating = skin.btn == BtnStyle.PILL || skin.btn == BtnStyle.GLOSSY || skin.btn == BtnStyle.NEON || skin.btn == BtnStyle.OUTLINE
    if (floating) {
        // pływająca pigułka (motyw Orange: czarna, aktywna pozycja biała)
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(skin.ink)
                .border(if (skin.btn == BtnStyle.PILL) 0.dp else 1.dp, skin.outline.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Tab.entries.forEach { t ->
                val active = t == tab
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) skin.onInk else Color.Transparent)
                        .clickable { onSelect(t) }
                        .padding(horizontal = if (active) 14.dp else 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon, t.label, tint = if (active) skin.ink else skin.onInk.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                    if (active) {
                        Spacer(Modifier.width(6.dp))
                        SkinText(t.label, size = 12.sp, weight = FontWeight.SemiBold, color = skin.ink)
                    }
                }
            }
            val ctx = LocalContext.current
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { AppExit.quit(ctx) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PowerSettingsNew, "Zakończ aplikację", tint = skin.onInk.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
            }
        }
    } else {
        // pasek klasyczny / terminalowy / drewniany
        val bar = when (skin.layout) {
            SkinLayout.RADIO -> Color(0xFF1E1A16)
            else -> skin.bg2
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(bar)
                .then(if (skin.btn == BtnStyle.BEVEL) Modifier.drawBehind { bevel(skin, false, 2f) } else Modifier)
                .navigationBarsPadding()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Tab.entries.forEach { t ->
                val active = t == tab
                val fg = when {
                    skin.btn == BtnStyle.TERMINAL && active -> skin.bg
                    skin.layout == SkinLayout.RADIO -> if (active) Color(0xFF2A1E12) else Color(0xFFBFA987)
                    active -> skin.accent
                    else -> skin.textDim
                }
                val bg = when {
                    skin.btn == BtnStyle.TERMINAL && active -> skin.text
                    skin.layout == SkinLayout.RADIO && active -> Color(0xFFEDE3C6)
                    skin.btn == BtnStyle.PIXEL && active -> skin.surface
                    active -> skin.surface
                    else -> Color.Transparent
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(skin.corner.coerceAtMost(8.dp)))
                        .background(bg)
                        .clickable { onSelect(t) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (skin.btn != BtnStyle.TERMINAL) Icon(t.icon, t.label, tint = fg, modifier = Modifier.size(20.dp))
                    SkinText(if (skin.btn == BtnStyle.TERMINAL) "[${t.label}]" else t.label, size = 10.sp, color = fg, weight = FontWeight.SemiBold)
                }
            }
            val ctx = LocalContext.current
            Column(
                Modifier
                    .weight(0.8f)
                    .clip(RoundedCornerShape(skin.corner.coerceAtMost(8.dp)))
                    .clickable { AppExit.quit(ctx) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (skin.btn != BtnStyle.TERMINAL) Icon(Icons.Rounded.PowerSettingsNew, "Zakończ", tint = skin.textDim, modifier = Modifier.size(20.dp))
                SkinText(if (skin.btn == BtnStyle.TERMINAL) "[WYJŚCIE]" else "Zakończ", size = 10.sp, color = skin.textDim, weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FullscreenVideo(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val s by PlayerEngine.state.collectAsStateWithLifecycle()
    var controls by remember { mutableStateOf(true) }
    BackHandler { onClose() }
    DisposableEffect(Unit) {
        val act = ctx as? Activity
        val prev = act?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val ctl = act?.window?.let { WindowCompat.getInsetsController(it, view) }
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            act?.requestedOrientation = prev
            ctl?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { controls = !controls }) {
        VideoSurface(Modifier.fillMaxSize())
        if (controls) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Graj",
                        tint = Color.White, modifier = Modifier.size(36.dp).clickable { PlayerEngine.togglePlay() },
                    )
                    Spacer(Modifier.width(12.dp))
                    SkinText(s.current?.title ?: "", size = 14.sp, color = Color.White, modifier = Modifier.weight(1f))
                    SkinText(formatTime(s.positionMs) + " / " + formatTime(s.durationMs), size = 12.sp, color = Color.White, mono = true)
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Rounded.Close, "Zamknij", tint = Color.White, modifier = Modifier.size(30.dp).clickable { onClose() })
                }
                Spacer(Modifier.height(6.dp))
                SkinSlider(s.progress, { }, onChangeFinished = { PlayerEngine.seekFraction(it) }, height = 24.dp)
            }
        }
    }
}
