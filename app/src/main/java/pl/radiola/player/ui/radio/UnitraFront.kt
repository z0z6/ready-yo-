@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package pl.radiola.player.ui.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.drawWood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Znacznik stacji na skali. */
data class DialMarker(val pos: Float, val label: String, val id: String, val temporary: Boolean = false)

/** Opis skali: zakres, podziałka i znaczniki. */
data class DialSpec(
    val min: Float,
    val max: Float,
    val ticks: List<Pair<Float, String>>,
    val unit: String,
    val markers: List<DialMarker> = emptyList(),
    val lowerBandNames: List<String> = listOf(
        "Warszawa", "Kraków", "Praga", "Wiedeń", "Budapeszt", "Berlin", "Londyn", "Rzym", "Paryż", "Moskwa", "Kijów", "Oslo",
    ),
)

data class PianoKey(val label: String, val sub: String, val down: Boolean, val onClick: () -> Unit)
data class Jack(val label: String, val plugged: Boolean, val onToggle: () -> Unit)

private val Cream = Color(0xFFEDE3C6)
private val CreamDark = Color(0xFFD6C9A6)
private val Brown = Color(0xFF2A1E12)
private val NeedleRed = Color(0xFFE0402A)
private val WoodDark = Color(0xFF3B2414)
private val WoodLight = Color(0xFF6A4426)

/**
 * Front radia w stylu polskich odbiorników z lat 70.
 * Wszystkie elementy rysowane wektorowo: okleina, skala ze wskazówką, magiczne oko,
 * maskownica głośnika, gałki (obracane przeciąganiem), klawisze i gniazda DIN.
 */
@Composable
fun UnitraFront(
    dial: DialSpec,
    needle: Float,
    powerOn: Boolean,
    eye: () -> Float,
    stereo: Boolean,
    stationName: String,
    infoLine: String,
    volume: Float,
    onVolume: (Float) -> Unit,
    onTune: (delta: Float) -> Unit,
    onTuneStart: () -> Unit,
    onTuneEnd: () -> Unit,
    keys: List<PianoKey>,
    jacks: List<Jack>,
    modifier: Modifier = Modifier,
    nameplate: String = "ELEKTRA  R-412  STEREO",
) {
    val specks = remember { val r = Random(412); List(120) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .drawBehind { drawWood(WoodDark, WoodLight, specks) }
            .border(2.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---------------- skala
        DialWindow(dial, needle, powerOn, Modifier.fillMaxWidth().height(132.dp))

        // ---------------- tabliczka, oko, lampka, pasek informacji
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MagicEye(eye, powerOn, Modifier.size(54.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkinText(
                        nameplate, size = 12.sp, weight = FontWeight.Bold, color = Color(0xFFE8D8B0),
                    )
                    Spacer(Modifier.width(8.dp))
                    StereoLamp(stereo && powerOn)
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.verticalGradient(listOf(Cream, CreamDark)))
                        .border(1.dp, Color.Black.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Column {
                        SkinText(stationName.ifBlank { "— brak stacji —" }, size = 13.sp, weight = FontWeight.Bold, color = Brown, marquee = true)
                        SkinText(infoLine.ifBlank { " " }, size = 11.sp, color = Brown.copy(alpha = 0.75f), marquee = true)
                    }
                }
            }
        }

        // ---------------- głośnik + gałki
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SpeakerGrille(Modifier.weight(1f).height(170.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                VolumeKnob(volume, onVolume, Modifier.size(78.dp))
                SkinText("GŁOŚNOŚĆ", size = 9.sp, color = Color(0xFFE8D8B0), weight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                TuningKnob(onTune, onTuneStart, onTuneEnd, Modifier.size(78.dp))
                SkinText("STROJENIE", size = 9.sp, color = Color(0xFFE8D8B0), weight = FontWeight.Bold)
            }
        }

        // ---------------- klawisze
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1E1A16))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            keys.forEach { k -> PianoKeyView(k, Modifier.weight(1f)) }
        }

        // ---------------- gniazda
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFBFC3C7), Color(0xFF8E9398))))
                .border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            jacks.forEach { j -> JackView(j) }
        }
    }
}

@Composable
private fun DialWindow(dial: DialSpec, needle: Float, powerOn: Boolean, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .border(3.dp, Color(0xFF15100B), RoundedCornerShape(8.dp))
    ) {
        val w = size.width
        val h = size.height
        // szkło skali + podświetlenie żarówką
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1A140E), Color(0xFF2A2017))))
        if (powerOn) {
            drawRect(Brush.radialGradient(listOf(Color(0x66FFC060), Color.Transparent), center = Offset(w * 0.15f, h * 0.5f), radius = w * 0.45f))
            drawRect(Brush.radialGradient(listOf(Color(0x55FFC060), Color.Transparent), center = Offset(w * 0.85f, h * 0.5f), radius = w * 0.45f))
        }
        val padX = 18f
        val usable = w - padX * 2
        fun xOf(v: Float) = padX + usable * ((v - dial.min) / (dial.max - dial.min)).coerceIn(0f, 1f)
        val scaleColor = if (powerOn) Color(0xFFF2E4C0) else Color(0xFF9C8E70)

        // pas UKF: podziałka
        val yBase = h * 0.62f
        drawLine(scaleColor, Offset(padX, yBase), Offset(w - padX, yBase), 2f)
        val steps = 40
        for (i in 0..steps) {
            val v = dial.min + (dial.max - dial.min) * i / steps
            val x = xOf(v)
            val long = i % 4 == 0
            drawLine(scaleColor, Offset(x, yBase), Offset(x, yBase - if (long) 12f else 6f), if (long) 2f else 1f)
        }
        dial.ticks.forEach { (v, label) ->
            val x = xOf(v)
            val res = tm.measure(label, TextStyle(color = scaleColor, fontSize = 10.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold))
            drawText(res, topLeft = Offset(x - res.size.width / 2f, yBase + 4f))
        }
        val unitRes = tm.measure(dial.unit, TextStyle(color = NeedleRed, fontSize = 10.sp, fontWeight = FontWeight.Bold))
        drawText(unitRes, topLeft = Offset(4f, h - unitRes.size.height - 4f))

        // znaczniki stacji (nazwy naprzemiennie w dwóch rzędach)
        dial.markers.sortedBy { it.pos }.forEachIndexed { i, m ->
            val x = xOf(m.pos)
            val row = i % 2
            val col = if (m.temporary) Color(0xFF9FD8FF) else Color(0xFFFFD27A)
            drawLine(col, Offset(x, yBase - 14f), Offset(x, yBase - 22f - row * 18f), 1.5f)
            val res = tm.measure(
                m.label.take(14),
                TextStyle(color = col, fontSize = 9.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic),
            )
            val tx = (x - res.size.width / 2f).coerceIn(2f, w - res.size.width - 2f)
            drawText(res, topLeft = Offset(tx, yBase - 36f - row * 18f))
        }

        // dolny pas: "KF/ŚR" z nazwami miast — dla klimatu
        val y2 = h * 0.88f
        drawLine(scaleColor.copy(alpha = 0.5f), Offset(padX, y2), Offset(w - padX, y2), 1f)
        val names = dial.lowerBandNames
        names.forEachIndexed { i, n ->
            val x = padX + usable * (i + 0.5f) / names.size
            val res = tm.measure(n, TextStyle(color = scaleColor.copy(alpha = 0.55f), fontSize = 7.sp))
            drawText(res, topLeft = Offset(x - res.size.width / 2f, y2 - res.size.height - 1f))
        }

        // wskazówka
        val nx = padX + usable * needle.coerceIn(0f, 1f)
        drawLine(NeedleRed.copy(alpha = 0.35f), Offset(nx, 6f), Offset(nx, h - 6f), 7f)
        drawLine(NeedleRed, Offset(nx, 6f), Offset(nx, h - 6f), 2.5f)
        // odblask szkła
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), endY = h * 0.4f))
    }
}

@Composable
private fun MagicEye(levelOf: () -> Float, powerOn: Boolean, modifier: Modifier) {
    val tick = pl.radiola.player.ui.skins.frameTick()
    Canvas(modifier) {
        val level = if (tick >= 0L && powerOn) levelOf() else 0f
        val r = size.minDimension / 2
        drawCircle(Color(0xFF0A0A08), r)
        drawCircle(Color(0xFF3A3A30), r, style = Stroke(3f))
        if (powerOn) {
            val inner = r * 0.82f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFB8FFB0), Color(0xFF2EE06A), Color(0xFF0B5A26)), center = center, radius = inner), inner)
            // ciemny klin zwęża się przy dobrym sygnale (jak lampa EM84)
            val sweep = 8f + 110f * (1f - level.coerceIn(0f, 1f))
            drawArc(Color(0xFF0A0A08), -90f - sweep / 2, sweep, true, topLeft = Offset(center.x - inner, center.y - inner), size = Size(inner * 2, inner * 2))
            drawCircle(Color(0xFF2EE06A).copy(alpha = 0.25f), r * 1.0f, style = Stroke(5f))
        }
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3A3A30), Color(0xFF0A0A08)), center = center, radius = r * 0.3f), r * 0.3f)
    }
}

@Composable
private fun StereoLamp(on: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp)) {
            drawCircle(if (on) Color(0xFFFF4A2A) else Color(0xFF4A1A12))
            if (on) drawCircle(Color(0xFFFF4A2A).copy(alpha = 0.35f), size.minDimension, style = Stroke(6f))
        }
        Spacer(Modifier.width(4.dp))
        SkinText("STEREO", size = 9.sp, color = if (on) Color(0xFFFFB0A0) else Color(0xFF9C8E70), weight = FontWeight.Bold)
    }
}

@Composable
private fun SpeakerGrille(modifier: Modifier) {
    Canvas(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .border(2.dp, Color(0xFF15100B), RoundedCornerShape(6.dp))
    ) {
        drawRect(Color(0xFF2B231C))
        // tkanina — splot
        val step = 5f
        var y = 0f
        while (y < size.height) {
            drawLine(Color(0xFF4A3D30), Offset(0f, y), Offset(size.width, y), 1.6f)
            y += step
        }
        var x = 0f
        while (x < size.width) {
            drawLine(Color(0xFF3A2F25), Offset(x, 0f), Offset(x, size.height), 1.2f)
            x += step
        }
        // listwy aluminiowe
        val bars = 7
        for (i in 1 until bars) {
            val yy = size.height * i / bars
            drawLine(Color(0xFFB9BEC4).copy(alpha = 0.55f), Offset(6f, yy), Offset(size.width - 6f, yy), 2.5f)
        }
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), center = center, radius = size.maxDimension * 0.7f))
    }
}

private fun angleOf(c: Offset, p: Offset): Float = atan2(p.y - c.y, p.x - c.x)

@Composable
private fun VolumeKnob(value: Float, onChange: (Float) -> Unit, modifier: Modifier) {
    val cur by rememberUpdatedState(value)
    val cb by rememberUpdatedState(onChange)
    var acc by remember { mutableFloatStateOf(0f) }
    Canvas(
        modifier.pointerInput(Unit) {
            detectDragGestures(onDragStart = { acc = cur }) { change, _ ->
                val c = Offset(size.width / 2f, size.height / 2f)
                val a0 = angleOf(c, change.previousPosition)
                val a1 = angleOf(c, change.position)
                var d = a1 - a0
                if (d > PI) d -= (2 * PI).toFloat()
                if (d < -PI) d += (2 * PI).toFloat()
                acc = (acc + d / (1.5f * PI.toFloat())).coerceIn(0f, 1f)
                cb(acc)
            }
        }
    ) {
        drawKnob(-135f + 270f * value.coerceIn(0f, 1f))
        // skala wokół
        for (i in 0..10) {
            val a = Math.toRadians((-135.0 + 27.0 * i) - 90.0)
            val r1 = size.minDimension / 2 * 0.98f
            val r2 = r1 - 5f
            drawLine(
                Color(0xFFE8D8B0).copy(alpha = 0.7f),
                Offset(center.x + (cos(a) * r1).toFloat(), center.y + (sin(a) * r1).toFloat()),
                Offset(center.x + (cos(a) * r2).toFloat(), center.y + (sin(a) * r2).toFloat()),
                1.5f,
            )
        }
    }
}

@Composable
private fun TuningKnob(onTune: (Float) -> Unit, onStart: () -> Unit, onEnd: () -> Unit, modifier: Modifier) {
    var angle by remember { mutableFloatStateOf(0f) }
    val tune by rememberUpdatedState(onTune)
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    Canvas(
        modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { start() },
                onDragEnd = { end() },
                onDragCancel = { end() },
            ) { change, _ ->
                val c = Offset(size.width / 2f, size.height / 2f)
                var d = angleOf(c, change.position) - angleOf(c, change.previousPosition)
                if (d > PI) d -= (2 * PI).toFloat()
                if (d < -PI) d += (2 * PI).toFloat()
                angle += Math.toDegrees(d.toDouble()).toFloat()
                tune(d / (2f * PI.toFloat() * 3f)) // 3 pełne obroty = cała skala
            }
        }
    ) { drawKnob(angle, big = true) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawKnob(angleDeg: Float, big: Boolean = false) {
    val r = size.minDimension / 2 * 0.86f
    drawCircle(Color.Black.copy(alpha = 0.45f), r * 1.04f, center + Offset(3f, 5f))
    // radełkowany pierścień
    drawCircle(Color(0xFF1C1814), r)
    val teeth = if (big) 48 else 36
    rotate(angleDeg) {
        for (i in 0 until teeth) {
            val a = 2 * PI * i / teeth
            drawLine(
                Color(0xFF3A332C),
                Offset(center.x + (cos(a) * r * 0.86f).toFloat(), center.y + (sin(a) * r * 0.86f).toFloat()),
                Offset(center.x + (cos(a) * r).toFloat(), center.y + (sin(a) * r).toFloat()),
                2f,
            )
        }
        // metalowa nakładka
        drawCircle(
            Brush.sweepGradient(listOf(Color(0xFFE6E8EA), Color(0xFF8C9196), Color(0xFFF4F5F6), Color(0xFF7D8287), Color(0xFFE6E8EA)), center),
            r * 0.72f,
        )
        drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.72f, style = Stroke(1.5f))
        // wskaźnik
        drawLine(NeedleRed, Offset(center.x, center.y - r * 0.68f), Offset(center.x, center.y - r * 0.32f), 4f, StrokeCap.Round)
    }
    drawCircle(Color.White.copy(alpha = 0.18f), r * 0.5f, center + Offset(-r * 0.18f, -r * 0.22f))
}

@Composable
private fun PianoKeyView(k: PianoKey, modifier: Modifier) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val down = k.down || pressed
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .offset(y = if (down) 3.dp else 0.dp)
                .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topStart = 2.dp, topEnd = 2.dp))
                .background(
                    Brush.verticalGradient(
                        if (down) listOf(Color(0xFFCFC2A2), Color(0xFFB9AA85), Color(0xFF9E8F6C))
                        else listOf(Color(0xFFFBF5E6), Color(0xFFE6DBC0), Color(0xFFC9BB98))
                    )
                )
                .drawBehind {
                    if (!down) drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height - 6f), Size(size.width, 6f))
                    if (k.down) drawRoundRect(NeedleRed, Offset(size.width * 0.3f, 6f), Size(size.width * 0.4f, 4f), CornerRadius(2f))
                }
                .clickable(interactionSource = src, indication = null, onClick = k.onClick),
            contentAlignment = Alignment.Center,
        ) {
            SkinText(k.label, size = 12.sp, weight = FontWeight.Black, color = Brown)
        }
        Spacer(Modifier.height(4.dp))
        SkinText(k.sub, size = 8.sp, color = Color(0xFFBFA987))
    }
}

@Composable
private fun JackView(j: Jack) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = j.onToggle).padding(4.dp),
    ) {
        Canvas(Modifier.size(width = 46.dp, height = 40.dp)) {
            val c = Offset(size.width / 2f, size.height * 0.42f)
            val r = size.height * 0.36f
            drawCircle(Color(0xFF2A2A2A), r + 3f, c)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF4A4A4A), Color(0xFF111111)), center = c, radius = r), r, c)
            // 5 pinów DIN
            for (i in 0 until 5) {
                val a = Math.toRadians(180.0 + 45.0 * i)
                drawCircle(Color(0xFFD8C27A), 2.2f, Offset(c.x + (cos(a) * r * 0.55f).toFloat(), c.y + (sin(a) * r * 0.55f).toFloat()))
            }
            drawRect(Color(0xFF111111), Offset(c.x - 2f, c.y + r * 0.55f), Size(4f, r * 0.4f))
            if (j.plugged) {
                // wtyk + kabel
                drawCircle(Color.Black.copy(alpha = 0.4f), r * 0.95f, c + Offset(2f, 3f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFF6A6F75), Color(0xFF2B2E31)), center = c, radius = r), r * 0.92f, c)
                drawCircle(Color(0xFFB9BEC4), r * 0.4f, c)
                val p = Path()
                p.moveTo(c.x, c.y + r * 0.9f)
                p.cubicTo(c.x, size.height, c.x + size.width * 0.4f, size.height * 0.9f, size.width, size.height)
                drawPath(p, Color(0xFF1A1A1A), style = Stroke(6f, cap = StrokeCap.Round))
            }
        }
        SkinText(j.label, size = 9.sp, weight = FontWeight.Bold, color = Color(0xFF26221E))
    }
}

/** Pomocnicze: odległość na skali (w jednostkach skali) do najbliższego znacznika. */
fun nearestMarker(markers: List<DialMarker>, pos: Float): Pair<DialMarker?, Float> {
    var best: DialMarker? = null
    var bd = Float.MAX_VALUE
    for (m in markers) {
        val d = abs(m.pos - pos)
        if (d < bd) { bd = d; best = m }
    }
    return best to bd
}
