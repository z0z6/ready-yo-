package pl.radiola.player.ui.screens

import android.Manifest
import android.app.Activity
import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.viz.AudioAnalyzer
import pl.radiola.player.viz.VizPresets
import pl.radiola.player.viz.VizRenderer

/**
 * Pełnoekranowe, immersyjne wizualizacje GPU.
 * Dotknięcie: pokaż/ukryj sterowanie · przesunięcie w bok: zmiana presetu · podwójne dotknięcie: pauza.
 */
@Composable
fun VisualizerScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val s by PlayerEngine.state.collectAsStateWithLifecycle()
    val auto by Prefs.vizAutoCycle.collectAsStateWithLifecycle()
    val realPref by Prefs.realVisualizer.collectAsStateWithLifecycle()
    var preset by remember { mutableIntStateOf(Prefs.vizPreset.value.coerceIn(0, VizPresets.all.lastIndex)) }
    var controls by remember { mutableStateOf(true) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var presetToast by remember { mutableStateOf(VizPresets.all[preset].name) }
    var hasMic by remember { mutableStateOf(AudioAnalyzer.hasPermission(ctx)) }

    val renderer = remember { VizRenderer(ctx.applicationContext) }
    renderer.autoCycle = auto
    renderer.onPresetChanged = { i ->
        view.post {
            preset = i
            presetToast = VizPresets.all[i].name
            Prefs.setVizPreset(i)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasMic = ok
        if (ok) { Prefs.setRealVisualizer(true); AudioAnalyzer.refreshSource() }
    }

    LaunchedEffect(Unit) {
        AudioAnalyzer.ensureStarted(ctx, PlayerEngine.audioSessionId)
        renderer.requestedPreset = preset
    }

    // tryb immersyjny + ekran nie gaśnie
    DisposableEffect(Unit) {
        val window = (ctx as? Activity)?.window
        val ctl = window?.let { WindowCompat.getInsetsController(it, view) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            ctl?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
    }

    // automatyczne chowanie sterowania
    LaunchedEffect(lastTouch, controls) {
        if (controls) { delay(3500); controls = false }
    }
    LaunchedEffect(presetToast) { delay(2200); presetToast = "" }

    BackHandler { onClose() }

    fun go(delta: Int) {
        val n = VizPresets.all.size
        val next = ((preset + delta) % n + n) % n
        renderer.requestedPreset = next
        lastTouch = System.currentTimeMillis()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                GLSurfaceView(c).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.onPause() },
        )
        // warstwa gestów
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controls = !controls; lastTouch = System.currentTimeMillis() },
                        onDoubleTap = { PlayerEngine.togglePlay() },
                    )
                }
                .pointerInput(Unit) {
                    var acc = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { acc = 0f },
                        onDragEnd = { if (acc < -80f) go(1) else if (acc > 80f) go(-1) },
                    ) { _, d -> acc += d }
                }
        )

        // nazwa presetu
        AnimatedVisibility(presetToast.isNotBlank(), enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
            Text(
                presetToast, color = Color.White.copy(alpha = 0.85f), fontSize = 22.sp, fontWeight = FontWeight.Light,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth().align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                    GlassIcon(Icons.Rounded.Close, "Zamknij") { onClose() }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val t = s.current
                        Text(
                            (if (s.isRadio && s.nowPlaying.isNotBlank()) s.nowPlaying else t?.title) ?: "Nic nie gra",
                            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        )
                        Text(
                            (if (s.isRadio) t?.title else t?.artist)?.ifBlank { null } ?: "Radiola",
                            color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1,
                        )
                    }
                    GlassIcon(Icons.Rounded.AutoAwesome, if (auto) "Auto: wł." else "Auto: wył.", active = auto) {
                        Prefs.setVizAutoCycle(!auto); lastTouch = System.currentTimeMillis()
                    }
                }

                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!hasMic || !realPref) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable {
                                    if (!hasMic) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    else { Prefs.setRealVisualizer(true); AudioAnalyzer.refreshSource() }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text("Tryb demo — wizualizacja nie słyszy muzyki", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Dotknij, by pozwolić na analizę dźwięku (zgoda „Mikrofon” — wymóg Androida dla analizy miksu audio; nic nie jest nagrywane).",
                                    color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon(Icons.Rounded.ChevronLeft, "Poprzedni preset") { go(-1) }
                        GlassIcon(Icons.Rounded.SkipPrevious, "Poprzedni") { PlayerEngine.prev() }
                        GlassIcon(if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Graj", big = true) { PlayerEngine.togglePlay() }
                        GlassIcon(Icons.Rounded.SkipNext, "Następny") { PlayerEngine.next() }
                        GlassIcon(Icons.Rounded.ChevronRight, "Następny preset") { go(1) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${preset + 1}/${VizPresets.all.size} · ${VizPresets.all[preset].name}" + if (AudioAnalyzer.isReal) " · na żywo" else "",
                        color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassIcon(icon: ImageVector, desc: String, big: Boolean = false, active: Boolean = false, onClick: () -> Unit) {
    val sz = if (big) 64.dp else 46.dp
    Box(
        Modifier
            .size(sz)
            .clip(CircleShape)
            .background(if (active) Color(0xFFFF5B1F).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(sz * 0.5f)) }
}
