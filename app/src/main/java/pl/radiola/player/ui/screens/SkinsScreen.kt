package pl.radiola.player.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.radiola.player.Prefs
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.SegmentDisplay
import pl.radiola.player.ui.skins.Skin
import pl.radiola.player.ui.skins.SkinBackground
import pl.radiola.player.ui.skins.SkinLayout
import pl.radiola.player.ui.skins.SkinPanel
import pl.radiola.player.ui.skins.SkinSlider
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.Skins
import pl.radiola.player.ui.skins.TimeStyle
import pl.radiola.player.ui.skins.segmentWidth
import pl.radiola.player.viz.AudioAnalyzer

@Composable
fun SkinsScreen() {
    val skin = LocalSkin.current
    val ctx = LocalContext.current
    val currentId by Prefs.skinId.collectAsStateWithLifecycle()
    val noise by Prefs.noiseIntensity.collectAsStateWithLifecycle()
    val tilt by Prefs.tiltEnabled.collectAsStateWithLifecycle()
    val hint by Prefs.tuningHint.collectAsStateWithLifecycle()
    val realViz by Prefs.realVisualizer.collectAsStateWithLifecycle()
    val sens by Prefs.vizSensitivity.collectAsStateWithLifecycle()
    val auto by Prefs.vizAutoCycle.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Prefs.setRealVisualizer(ok)
        AudioAnalyzer.ensureStarted(ctx, PlayerEngine.audioSessionId)
        AudioAnalyzer.refreshSource()
    }

    val groups = Skins.all.groupBy { it.group }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                SkinText("Skórki", size = 22.sp, weight = FontWeight.Bold)
                SkinText("${Skins.all.size} wyglądów — dotknij, aby zmienić", size = 12.sp, color = skin.textDim)
            }
        }
        groups.forEach { (group, list) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                SkinText(group, size = 15.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            items(list, key = { it.id }) { sk ->
                SkinCard(sk, selected = sk.id == currentId) { Prefs.setSkin(sk.id) }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            SkinPanel(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                SkinText("Radio — odbiór", size = 15.sp, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ToggleRow("Symulacja odbioru (akcelerometr)", "Położenie telefonu wpływa na jakość sygnału", tilt) { Prefs.setTiltEnabled(it) }
                ToggleRow("Podpowiedź strojenia", "Pokazuje kierunek i docelowe nachylenie", hint) { Prefs.setTuningHint(it) }
                Spacer(Modifier.height(6.dp))
                SkinText("Natężenie szumu: ${(noise * 100).toInt()}%", size = 13.sp)
                SkinSlider(noise, { Prefs.setNoiseIntensity(it) }, height = 26.dp)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SkinPanel(Modifier.fillMaxWidth()) {
                SkinText("Wizualizacje", size = 15.sp, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    "Reaguj na muzykę",
                    "Analiza widma wymaga zgody „Mikrofon” — Android tak oznacza dostęp do miksu audio. Nic nie jest nagrywane.",
                    realViz && AudioAnalyzer.hasPermission(ctx),
                ) { on ->
                    if (on && !AudioAnalyzer.hasPermission(ctx)) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else { Prefs.setRealVisualizer(on); AudioAnalyzer.refreshSource() }
                }
                ToggleRow("Automatyczna zmiana presetów", "Co ~30 s, w rytm muzyki", auto) { Prefs.setVizAutoCycle(it) }
                Spacer(Modifier.height(6.dp))
                SkinText("Czułość: ${(sens * 100).toInt()}%", size = 13.sp)
                SkinSlider(((sens - 0.4f) / 1.6f).coerceIn(0f, 1f), { Prefs.setVizSensitivity(0.4f + it * 1.6f) }, height = 26.dp)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            val quitRecents by Prefs.quitOnTaskRemoved.collectAsStateWithLifecycle()
            SkinPanel(Modifier.fillMaxWidth()) {
                SkinText("Aplikacja", size = 15.sp, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    "„Zamknij wszystkie” kończy Radiolę",
                    "Usunięcie z listy ostatnich aplikacji (także przyciskiem „Zamknij wszystkie”) całkowicie zamyka aplikację i zatrzymuje muzykę oraz radio w tle.",
                    quitRecents,
                ) { Prefs.setQuitOnTaskRemoved(it) }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(vertical = 12.dp)) {
                SkinText("Radiola · silnik VLC · katalog stacji radio-browser.info", size = 11.sp, color = skin.textDim)
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val skin = LocalSkin.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SkinText(title, size = 13.sp, weight = FontWeight.SemiBold)
            SkinText(sub, size = 11.sp, color = skin.textDim, maxLines = 3)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = skin.accent, checkedThumbColor = skin.onAccent,
                uncheckedTrackColor = skin.surface2, uncheckedThumbColor = skin.textDim,
                uncheckedBorderColor = skin.outline,
            ),
        )
    }
}

@Composable
private fun SkinCard(sk: Skin, selected: Boolean, onClick: () -> Unit) {
    val outer = LocalSkin.current
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) outer.accent else outer.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        CompositionLocalProvider(LocalSkin provides sk) {
            SkinBackground(Modifier.fillMaxWidth().height(112.dp)) {
                SkinPreview(sk)
            }
        }
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkinText(sk.name, size = 13.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (selected) SkinText("✓", size = 14.sp, color = outer.accent, weight = FontWeight.Bold)
            }
            SkinText(sk.description, size = 10.sp, color = outer.textDim, maxLines = 3)
        }
    }
}

@Composable
private fun SkinPreview(sk: Skin) {
    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(sk.corner.coerceAtMost(10.dp)))
                .then(
                    if (sk.layout == SkinLayout.MODERN) Modifier.border(0.dp, sk.ink) else Modifier
                )
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(if (sk.layout == SkinLayout.MODERN) sk.ink else sk.lcdBg)
                val n = 14
                val bw = size.width * 0.55f / n
                val pattern = floatArrayOf(0.5f, 0.8f, 0.65f, 0.9f, 0.7f, 0.45f, 0.6f, 0.75f, 0.5f, 0.35f, 0.55f, 0.4f, 0.3f, 0.25f)
                for (i in 0 until n) {
                    val h = size.height * 0.75f * pattern[i]
                    val c = if (sk.visColors.size > 1) androidx.compose.ui.graphics.lerp(sk.visColors[0], sk.visColors[1], i / n.toFloat()) else sk.visColors[0]
                    drawRoundRect(c, Offset(size.width * 0.42f + i * bw + bw * 0.15f, size.height - 4f - h), Size(bw * 0.7f, h), CornerRadius(2f))
                }
            }
            Box(Modifier.padding(6.dp).align(Alignment.CenterStart)) {
                if (sk.time == TimeStyle.SEGMENT7) SegmentDisplay("1:23", sk.lcdText, Modifier.width(segmentWidth("1:23", 20.dp)), 20.dp)
                else SkinText("1:23", size = 18.sp, weight = FontWeight.Bold, color = if (sk.layout == SkinLayout.MODERN) sk.onInk else sk.lcdText)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(sk.corner.coerceAtMost(11.dp))).border(1.dp, sk.outline, RoundedCornerShape(sk.corner.coerceAtMost(11.dp))))
            Box(
                Modifier
                    .height(26.dp)
                    .width(56.dp)
                    .clip(RoundedCornerShape(sk.corner.coerceAtMost(13.dp)))
                    .then(Modifier.border(1.dp, sk.accent, RoundedCornerShape(sk.corner.coerceAtMost(13.dp))))
            ) {
                Canvas(Modifier.fillMaxSize()) { drawRect(sk.accent) }
            }
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(sk.corner.coerceAtMost(11.dp))).border(1.dp, sk.outline, RoundedCornerShape(sk.corner.coerceAtMost(11.dp))))
        }
    }
}
