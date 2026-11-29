@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package pl.radiola.player.ui.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import pl.radiola.player.ui.skins.drawWood
import pl.radiola.player.ui.skins.frameTick
import pl.radiola.player.viz.AudioAnalyzer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Front radia w duchu polskich odbiorników sieciowych z lat 70. (szeroka, niska skrzynka,
 * listwowa maskownica po lewej, czteropasmowa skala U/D/Ś/K, suwaki głośności i barwy,
 * klawisze zakresów, duża aluminiowa gałka) — w odświeżonej, "konceptowej" formie:
 * podświetlana bursztynem maskownica pulsująca z muzyką, pierścień LED sygnału wokół gałki,
 * pasek informacyjny w stylu OLED, pomarańczowe akcenty.
 *
 * Projekt rysowany w układzie 1000 × 400 jednostek i skalowany do dostępnego miejsca.
 */

const val FRONT_ASPECT = 2.5f
private const val DW = 1000f

// ---- paleta
private val WalnutDark = Color(0xFF26170C)
private val WalnutMid = Color(0xFF55361F)
private val Panel = Color(0xFF0E0E0F)
private val Glass = Color(0xFF060607)
private val ScaleText = Color(0xFFEDEAE4)
private val ScaleDim = Color(0xFF8E8A84)
private val NeedleRed = Color(0xFFE5332A)
private val Amber = Color(0xFFFFB547)
private val Accent = Color(0xFFFF5B1F)
private val ChromeBrush = listOf(Color(0xFFF3F4F5), Color(0xFF9DA3A9), Color(0xFFE6E8EA), Color(0xFF7E848A), Color(0xFFF3F4F5))

// ---- geometria (jednostki projektu)
private const val GLASS_L = 396f
private const val GLASS_T = 58f
private const val GLASS_R = 836f
private const val GLASS_B = 236f
private const val SX0 = 438f
private const val SX1 = 790f

private data class URect(val x: Float, val y: Float, val w: Float, val h: Float)

private val R_GRILLE = URect(44f, 58f, 328f, 302f)
private val R_POWER = URect(404f, 250f, 40f, 34f)
private val R_ANT = URect(404f, 306f, 40f, 28f)
private val R_VOL = URect(458f, 246f, 158f, 44f)
private val R_TONE = URect(636f, 246f, 158f, 44f)
private val R_LEDS = URect(458f, 310f, 138f, 16f)
private val R_KNOB = URect(843f, 72f, 124f, 124f)
private val R_INFO = URect(432f, 211f, 398f, 22f)
private val BAND_X = listOf(612f, 656f, 700f, 744f)
private const val BAND_Y = 304f
private const val BAND_W = 38f
private const val BAND_H = 30f
private val ROUND_C = Offset(812f, 319f)
private const val ROUND_R = 17f

private fun Modifier.at(unit: Dp, r: URect): Modifier =
    this.offset(unit * r.x, unit * r.y).size(unit * r.w, unit * r.h)

@Composable
fun BeskidFront(
    dial: DialSpec,
    needle: Float,
    powerOn: Boolean,
    signal: () -> Float,
    stereo: Boolean,
    stationName: String,
    infoLine: String,
    volume: Float,
    onVolume: (Float) -> Unit,
    tone: Float,
    onTone: (Float) -> Unit,
    onTune: (delta: Float) -> Unit,
    onTuneStart: () -> Unit,
    onTuneEnd: () -> Unit,
    onDialTap: (Float) -> Unit,
    power: PianoKey,
    bands: List<PianoKey>,
    round: PianoKey,
    antenna: Jack?,
    modifier: Modifier = Modifier,
    nameplate: String = "radiola",
    badge: String = "STEREO · CONCEPT",
    bandLetters: List<String> = listOf("U", "D", "Ś", "K"),
) {
    val tm = rememberTextMeasurer()
    BoxWithConstraints(modifier.aspectRatio(FRONT_ASPECT)) {
        val unit: Dp = maxWidth / DW
        val fontScale = LocalDensity.current.fontScale
        fun usp(u: Float): TextUnit = (unit.value * u / fontScale).sp

        // ------------------------------------------------ rysunek statyczny
        Canvas(Modifier.fillMaxSize()) {
            drawCabinet()
            val k = size.width / DW
            scale(k, k, pivot = Offset.Zero) {
                drawPanel()
                drawScaleWindow(tm, dial, needle, powerOn, bandLetters)
                drawLabels(tm, power, bands, antenna, round, nameplate, badge, stereo && powerOn)
            }
        }

        // ------------------------------------------------ maskownica (żywa)
        Grille(Modifier.at(unit, R_GRILLE), powerOn)

        // ------------------------------------------------ skala: przeciąganie = strojenie, dotyk = skok
        val tuneCb by rememberUpdatedState(onTune)
        val startCb by rememberUpdatedState(onTuneStart)
        val endCb by rememberUpdatedState(onTuneEnd)
        val tapCb by rememberUpdatedState(onDialTap)
        Box(
            Modifier
                .at(unit, URect(GLASS_L, GLASS_T, GLASS_R - GLASS_L, 150f))
                .pointerInput(Unit) {
                    detectTapGestures { o ->
                        val x = o.x / size.width * (GLASS_R - GLASS_L) + GLASS_L
                        tapCb(((x - SX0) / (SX1 - SX0)).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { startCb() },
                        onDragEnd = { endCb() },
                        onDragCancel = { endCb() },
                    ) { change, drag ->
                        change.consume()
                        val unitsPerPx = (GLASS_R - GLASS_L) / size.width
                        tuneCb(drag.x * unitsPerPx / (SX1 - SX0))
                    }
                }
        )

        // ------------------------------------------------ pasek informacyjny (OLED)
        InfoStrip(Modifier.at(unit, R_INFO), stationName, infoLine, powerOn, unit, ::usp)

        // ------------------------------------------------ gałka strojenia z pierścieniem sygnału
        BigKnob(Modifier.at(unit, R_KNOB), signal, powerOn, onTune, onTuneStart, onTuneEnd)

        // ------------------------------------------------ suwaki
        FrontSlider(Modifier.at(unit, R_VOL), volume, onVolume)
        FrontSlider(Modifier.at(unit, R_TONE), tone, onTone, centerMark = true)

        // ------------------------------------------------ diody sygnału
        SignalLeds(Modifier.at(unit, R_LEDS), signal, powerOn)

        // ------------------------------------------------ klawisze
        SquareKey(Modifier.at(unit, R_POWER), power.label, power.down, Accent, ::usp, power.onClick)
        if (antenna != null) {
            SquareKey(Modifier.at(unit, R_ANT), antenna.label, antenna.plugged, Amber, ::usp, antenna.onToggle)
        }
        bands.take(4).forEachIndexed { i, b ->
            SquareKey(Modifier.at(unit, URect(BAND_X[i], BAND_Y, BAND_W, BAND_H)), b.label, b.down, Accent, ::usp, b.onClick)
        }
        RoundKey(
            Modifier.at(unit, URect(ROUND_C.x - ROUND_R, ROUND_C.y - ROUND_R, ROUND_R * 2, ROUND_R * 2)),
            round.label, round.down, ::usp, round.onClick,
        )
    }
}

// =====================================================================================
// rysowanie

private fun DrawScope.usp(u: Float): TextUnit = (u / density / fontScale).sp

private fun DrawScope.textAt(
    tm: TextMeasurer, text: String, x: Float, y: Float, size: Float, color: Color,
    weight: FontWeight = FontWeight.Normal, center: Boolean = false, italic: Boolean = false,
    family: FontFamily = FontFamily.SansSerif, spacing: Float = 0f,
) {
    val res = tm.measure(
        text,
        TextStyle(
            color = color, fontSize = usp(size), fontWeight = weight, fontFamily = family,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = usp(spacing),
        ),
    )
    drawText(res, topLeft = Offset(if (center) x - res.size.width / 2f else x, y))
}

/** Skrzynka: orzech + aluminiowa ramka (w pikselach, przed skalowaniem). */
private fun DrawScope.drawCabinet() {
    val r = size.height * 0.055f
    // cień pod radiem
    drawOval(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), center = Offset(size.width / 2, size.height), radius = size.width * 0.5f),
        topLeft = Offset(size.width * 0.02f, size.height * 0.9f), size = Size(size.width * 0.96f, size.height * 0.12f),
    )
    val body = Path().apply {
        addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height * 0.975f), r, r))
    }
    clipPath(body) {
        val specks = List(90) { i -> val rnd = Random(i * 7919); Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()) }
        drawWood(WalnutDark, WalnutMid, specks)
        // górna płaszczyzna — jaśniejsza, perspektywa
        drawRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), endY = size.height * 0.11f),
            size = Size(size.width, size.height * 0.11f),
        )
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = size.height * 0.8f))
    }
}

private fun DrawScope.drawPanel() {
    // aluminiowa ramka frontu
    drawRoundRect(Brush.linearGradient(ChromeBrush, start = Offset(0f, 30f), end = Offset(DW, 380f)), Offset(18f, 34f), Size(964f, 344f), CornerRadius(16f))
    // czarny panel
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1A1A1C), Panel, Color(0xFF09090A)), startY = 40f, endY = 372f), Offset(25f, 41f), Size(950f, 330f), CornerRadius(11f))
    // delikatna linia podziału panelu
    drawLine(Color.White.copy(alpha = 0.05f), Offset(384f, 52f), Offset(384f, 362f), 1.5f)
    drawLine(Color.White.copy(alpha = 0.05f), Offset(842f, 52f), Offset(842f, 362f), 1.5f)
    // rama maskownicy
    drawRoundRect(Color.Black, Offset(R_GRILLE.x - 5f, R_GRILLE.y - 5f), Size(R_GRILLE.w + 10f, R_GRILLE.h + 10f), CornerRadius(9f))
    drawRoundRect(Brush.linearGradient(ChromeBrush, start = Offset(40f, 50f), end = Offset(380f, 370f)), Offset(R_GRILLE.x - 5f, R_GRILLE.y - 5f), Size(R_GRILLE.w + 10f, R_GRILLE.h + 10f), CornerRadius(9f), style = Stroke(2f))
}

private val LW_LABELS = listOf(0.05f to "150", 0.22f to "175", 0.4f to "200", 0.58f to "225", 0.76f to "250", 0.95f to "285")
private val MW_LABELS = listOf(0.04f to "520", 0.16f to "600", 0.3f to "700", 0.43f to "800", 0.6f to "1000", 0.78f to "1200", 0.96f to "1600")
private val MW_CITIES = listOf("Warszawa", "Kraków", "Praga", "Wiedeń", "Budapeszt", "Berlin", "Londyn", "Rzym", "Paryż", "Oslo")
private val SW_LABELS = listOf(0.12f to "49 m", 0.38f to "41 m", 0.64f to "31 m", 0.88f to "25 m")

private fun DrawScope.drawScaleWindow(tm: TextMeasurer, dial: DialSpec, needle: Float, powerOn: Boolean, letters: List<String>) {
    // szkło
    drawRoundRect(Color.Black, Offset(GLASS_L - 4f, GLASS_T - 4f), Size(GLASS_R - GLASS_L + 8f, GLASS_B - GLASS_T + 8f), CornerRadius(7f))
    drawRoundRect(Glass, Offset(GLASS_L, GLASS_T), Size(GLASS_R - GLASS_L, GLASS_B - GLASS_T), CornerRadius(5f))
    if (powerOn) {
        drawRect(
            Brush.radialGradient(listOf(Color(0x40FFB060), Color.Transparent), center = Offset((GLASS_L + GLASS_R) / 2, 120f), radius = 260f),
            Offset(GLASS_L, GLASS_T), Size(GLASS_R - GLASS_L, GLASS_B - GLASS_T),
        )
    }
    val txt = if (powerOn) ScaleText else ScaleDim
    val dim = if (powerOn) ScaleDim else ScaleDim.copy(alpha = 0.6f)
    fun xOf(f: Float) = SX0 + (SX1 - SX0) * f.coerceIn(0f, 1f)
    fun xVal(v: Float) = xOf((v - dial.min) / (dial.max - dial.min))

    // ---- wiersz U (aktywny): czerwony pasek nad skalą, jak w oryginale, tu jako akcent
    drawRect(NeedleRed.copy(alpha = if (powerOn) 0.9f else 0.5f), Offset(GLASS_L, GLASS_T), Size(GLASS_R - GLASS_L, 3.5f))
    drawRect(Color(0xFF140807), Offset(GLASS_L, 62f), Size(GLASS_R - GLASS_L, 54f))
    bandLabel(tm, letters.getOrElse(0) { "U" }, 64f, 116f, active = true)
    // podziałka
    val steps = 41
    for (i in 0 until steps) {
        val x = SX0 + (SX1 - SX0) * i / (steps - 1)
        val long = i % 4 == 0
        drawLine(txt.copy(alpha = if (long) 0.95f else 0.55f), Offset(x, if (long) 92f else 96f), Offset(x, 102f), if (long) 1.6f else 1f)
    }
    dial.ticks.forEach { (v, label) -> textAt(tm, label, xVal(v), 102f, 12f, txt, FontWeight.Bold, center = true) }
    textAt(tm, dial.unit, 797f, 92f, 9f, NeedleRed, FontWeight.Bold)
    // znaczniki stacji (dwa rzędy, by nazwy się nie nakładały)
    dial.markers.sortedBy { it.pos }.forEachIndexed { i, m ->
        val x = xVal(m.pos)
        val row = i % 2
        val col = if (m.temporary) Color(0xFF8FD3FF) else Amber
        drawLine(col.copy(alpha = 0.8f), Offset(x, 86f - row * 12f + 10f), Offset(x, 92f), 1.4f)
        val res = tm.measure(
            m.label.take(13),
            TextStyle(color = col, fontSize = usp(9.5f), fontFamily = FontFamily.SansSerif, fontStyle = FontStyle.Italic),
        )
        val tx = (x - res.size.width / 2f).coerceIn(SX0 - 6f, SX1 + 6f - res.size.width)
        drawText(res, topLeft = Offset(tx, 66f + row * 12f))
    }

    // ---- wiersz D
    bandLabel(tm, letters.getOrElse(1) { "D" }, 120f, 146f)
    drawLine(dim, Offset(SX0, 128f), Offset(SX1, 128f), 1f)
    LW_LABELS.forEach { (f, l) ->
        drawLine(dim, Offset(xOf(f), 124f), Offset(xOf(f), 128f), 1f)
        textAt(tm, l, xOf(f), 131f, 10f, dim, center = true)
    }
    textAt(tm, "kHz", 797f, 128f, 9f, dim)

    // ---- wiersz Ś (z nazwami miast)
    bandLabel(tm, letters.getOrElse(2) { "Ś" }, 150f, 180f)
    MW_CITIES.forEachIndexed { i, c ->
        val x = SX0 + (SX1 - SX0) * (i + 0.5f) / MW_CITIES.size
        textAt(tm, c.uppercase(), x, 150.5f + (i % 2) * 7f, 6.5f, dim, center = true)
    }
    MW_LABELS.forEach { (f, l) -> textAt(tm, l, xOf(f), 167.5f, 10f, dim, center = true) }
    textAt(tm, "kHz", 797f, 167.5f, 9f, dim)

    // ---- wiersz K
    bandLabel(tm, letters.getOrElse(3) { "K" }, 184f, 206f)
    SW_LABELS.forEach { (f, l) ->
        drawRect(dim.copy(alpha = 0.5f), Offset(xOf(f) - 30f, 196f), Size(60f, 1.5f))
        textAt(tm, l, xOf(f), 186f, 9.5f, dim, center = true)
    }
    textAt(tm, "m", 797f, 188f, 9f, dim)

    // ---- pasek informacji (tło)
    drawRect(Color(0xFF120A03), Offset(GLASS_L + 2f, 209f), Size(GLASS_R - GLASS_L - 4f, 25f))
    drawLine(Amber.copy(alpha = 0.25f), Offset(GLASS_L + 2f, 209f), Offset(GLASS_R - 2f, 209f), 1f)

    // ---- wskazówka
    val nx = xOf(needle)
    drawLine(NeedleRed.copy(alpha = 0.28f), Offset(nx, 62f), Offset(nx, 206f), 8f)
    drawLine(NeedleRed, Offset(nx, 62f), Offset(nx, 206f), 2.6f, StrokeCap.Round)
    drawCircle(NeedleRed, 3.5f, Offset(nx, 62f))

    // ---- odblask szkła
    drawRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent), start = Offset(GLASS_L, GLASS_T), end = Offset(GLASS_L + 160f, GLASS_B)),
        Offset(GLASS_L, GLASS_T), Size(GLASS_R - GLASS_L, GLASS_B - GLASS_T),
    )
}

private fun DrawScope.bandLabel(tm: TextMeasurer, letter: String, top: Float, bottom: Float, active: Boolean = false) {
    val h = bottom - top
    drawRoundRect(
        if (active) NeedleRed else Color(0xFF2A2A2C),
        Offset(GLASS_L + 5f, top + 4f), Size(24f, h - 8f), CornerRadius(3f),
    )
    textAt(tm, letter, GLASS_L + 17f, top + h / 2f - 8f, 12f, Color.White, FontWeight.Bold, center = true)
}

private fun DrawScope.drawLabels(
    tm: TextMeasurer, power: PianoKey, bands: List<PianoKey>, antenna: Jack?, round: PianoKey,
    nameplate: String, badge: String, stereoOn: Boolean,
) {
    val lab = Color(0xFFBDB8B0)
    textAt(tm, power.sub.uppercase(), R_POWER.x + R_POWER.w / 2, R_POWER.y + R_POWER.h + 3f, 7.5f, lab, center = true, spacing = 0.6f)
    if (antenna != null) textAt(tm, antenna.sub.uppercase(), R_ANT.x + R_ANT.w / 2, R_ANT.y + R_ANT.h + 3f, 7.5f, lab, center = true, spacing = 0.6f)
    textAt(tm, "GŁOŚNOŚĆ", R_VOL.x, R_VOL.y + R_VOL.h + 1f, 7.5f, lab, spacing = 0.8f)
    textAt(tm, "BARWA", R_TONE.x, R_TONE.y + R_TONE.h + 1f, 7.5f, lab, spacing = 0.8f)
    textAt(tm, "SYGNAŁ", R_LEDS.x, R_LEDS.y + R_LEDS.h + 4f, 7.5f, lab, spacing = 0.8f)
    bands.take(4).forEachIndexed { i, b ->
        textAt(tm, b.sub.uppercase(), BAND_X[i] + BAND_W / 2, BAND_Y + BAND_H + 4f, 6.5f, lab, center = true)
    }
    // linia łącząca klawisze zakresów (jak "U–D–Ś" na oryginale)
    drawLine(lab.copy(alpha = 0.35f), Offset(BAND_X[0] + BAND_W, BAND_Y - 2.5f), Offset(BAND_X[3], BAND_Y - 2.5f), 1f)
    textAt(tm, round.sub.uppercase(), ROUND_C.x, ROUND_C.y + ROUND_R + 4f, 6.5f, lab, center = true)

    // gałka — podpis
    textAt(tm, "STROJENIE", 905f, 202f, 7.5f, lab, center = true, spacing = 1f)

    // tabliczka znamionowa
    textAt(tm, nameplate, 852f, 232f, 30f, Color(0xFFF4F1EA), FontWeight.Medium, spacing = -0.5f)
    drawRoundRect(NeedleRed, Offset(853f, 278f), Size(104f, 16f), CornerRadius(2f))
    textAt(tm, badge, 905f, 280f, 7.5f, Color.White, FontWeight.Bold, center = true, spacing = 0.6f)
    // lampka stereo
    drawCircle(if (stereoOn) Color(0xFFFF4A2A) else Color(0xFF3A1510), 4.5f, Offset(858f, 318f))
    if (stereoOn) drawCircle(Color(0xFFFF4A2A).copy(alpha = 0.3f), 10f, Offset(858f, 318f))
    textAt(tm, "STEREO", 868f, 312f, 8.5f, if (stereoOn) Color(0xFFFFB3A3) else lab.copy(alpha = 0.6f), FontWeight.Bold, spacing = 0.8f)
    textAt(tm, "UKF · D · Ś · K", 852f, 334f, 7f, lab.copy(alpha = 0.55f), spacing = 0.5f)
}

// =====================================================================================
// elementy interaktywne / animowane

@Composable
private fun Grille(modifier: Modifier, powerOn: Boolean) {
    val tick = frameTick()
    Canvas(modifier) {
        if (tick < 0L) return@Canvas
        val w = size.width
        val h = size.height
        drawRoundRect(Color(0xFF070504), size = size, cornerRadius = CornerRadius(w * 0.02f))
        // bursztynowe podświetlenie zza listew, pulsujące z muzyką (element "concept")
        val lvl = if (powerOn) (AudioAnalyzer.level * 1.3f + AudioAnalyzer.beat * 0.35f).coerceIn(0f, 1f) else 0f
        if (powerOn) {
            drawRect(
                Brush.radialGradient(
                    listOf(Amber.copy(alpha = 0.12f + 0.5f * lvl), Accent.copy(alpha = 0.06f + 0.2f * lvl), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.55f), radius = w * (0.55f + 0.2f * lvl),
                )
            )
        }
        val n = 26
        val pitch = w / n
        val slat = pitch * 0.68f
        for (i in 0 until n) {
            val x = i * pitch + (pitch - slat) / 2
            val tone = if (i % 2 == 0) 0f else 0.06f
            drawRoundRect(
                Brush.horizontalGradient(
                    listOf(lerp(Color(0xFF8A5A34), Color.Black, tone), Color(0xFF6A4226), lerp(Color(0xFF3E2614), Color.Black, tone)),
                    startX = x, endX = x + slat,
                ),
                topLeft = Offset(x, h * 0.015f), size = Size(slat, h * 0.97f), cornerRadius = CornerRadius(slat * 0.25f),
            )
            drawLine(Color.White.copy(alpha = 0.10f), Offset(x + slat * 0.2f, h * 0.02f), Offset(x + slat * 0.2f, h * 0.98f), slat * 0.08f)
        }
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.35f))))
    }
}

@Composable
private fun InfoStrip(modifier: Modifier, station: String, info: String, powerOn: Boolean, unit: Dp, usp: (Float) -> TextUnit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(unit * 4f))
        Text(
            if (powerOn) "▶ " + station.ifBlank { "—" } else "○ " + station.ifBlank { "czuwanie" },
            color = if (powerOn) Amber else Amber.copy(alpha = 0.45f),
            fontSize = usp(12f), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.42f, fill = false),
        )
        Spacer(Modifier.width(unit * 10f))
        MarqueeText(
            info, if (powerOn) Amber.copy(alpha = 0.85f) else Amber.copy(alpha = 0.35f), usp(11f),
            Modifier.weight(0.58f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MarqueeText(text: String, color: Color, size: TextUnit, modifier: Modifier) {
    Text(
        text.ifBlank { " " }, color = color, fontSize = size, fontFamily = FontFamily.Monospace,
        maxLines = 1, softWrap = false, modifier = modifier.basicMarquee(iterations = Int.MAX_VALUE),
    )
}

private fun angleOf(c: Offset, p: Offset): Float = atan2(p.y - c.y, p.x - c.x)

@Composable
private fun BigKnob(
    modifier: Modifier, signal: () -> Float, powerOn: Boolean,
    onTune: (Float) -> Unit, onStart: () -> Unit, onEnd: () -> Unit,
) {
    var angle by remember { mutableFloatStateOf(0f) }
    val tune by rememberUpdatedState(onTune)
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    val tick = frameTick()
    Canvas(
        modifier.pointerInput(Unit) {
            detectDragGestures(onDragStart = { start() }, onDragEnd = { end() }, onDragCancel = { end() }) { change, _ ->
                change.consume()
                val c = Offset(size.width / 2f, size.height / 2f)
                var d = angleOf(c, change.position) - angleOf(c, change.previousPosition)
                if (d > PI) d -= (2 * PI).toFloat()
                if (d < -PI) d += (2 * PI).toFloat()
                angle += Math.toDegrees(d.toDouble()).toFloat()
                tune(d / (2f * PI.toFloat() * 3f)) // 3 pełne obroty = cała skala
            }
        }
    ) {
        if (tick < 0L) return@Canvas
        val r = size.minDimension / 2f
        val c = center
        // pierścień LED sygnału ("magiczne oko" w nowej odsłonie)
        val q = if (powerOn) signal().coerceIn(0f, 1f) else 0f
        val segs = 36
        for (i in 0 until segs) {
            val a = Math.toRadians(135.0 + 270.0 * i / (segs - 1))
            val on = powerOn && i <= (q * (segs - 1))
            val col = if (on) lerp(Accent, Amber, i / segs.toFloat()) else Color(0xFF2A2420)
            val r1 = r * 0.93f
            val r2 = r * 0.99f
            drawLine(
                col,
                Offset(c.x + (cos(a) * r1).toFloat(), c.y + (sin(a) * r1).toFloat()),
                Offset(c.x + (cos(a) * r2).toFloat(), c.y + (sin(a) * r2).toFloat()),
                r * 0.035f, StrokeCap.Round,
            )
        }
        val kr = r * 0.8f
        drawCircle(Color.Black.copy(alpha = 0.6f), kr * 1.03f, c + Offset(kr * 0.05f, kr * 0.1f))
        // radełko
        drawCircle(Color(0xFF2B2D30), kr)
        rotate(angle, c) {
            val teeth = 60
            for (i in 0 until teeth) {
                val a = 2 * PI * i / teeth
                drawLine(
                    Color(0xFF8E949A),
                    Offset(c.x + (cos(a) * kr * 0.9f).toFloat(), c.y + (sin(a) * kr * 0.9f).toFloat()),
                    Offset(c.x + (cos(a) * kr).toFloat(), c.y + (sin(a) * kr).toFloat()),
                    kr * 0.03f,
                )
            }
            // szczotkowane aluminium
            drawCircle(Brush.sweepGradient(ChromeBrush + ChromeBrush.first(), c), kr * 0.84f)
            for (ring in 1..6) drawCircle(Color.Black.copy(alpha = 0.05f), kr * 0.84f * ring / 6f, c, style = Stroke(1f))
            // znacznik
            drawCircle(Accent, kr * 0.07f, Offset(c.x, c.y - kr * 0.64f))
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), center = c + Offset(-kr * 0.3f, -kr * 0.35f), radius = kr * 0.6f), kr * 0.84f, c)
        drawCircle(Color.Black.copy(alpha = 0.25f), kr * 0.84f, c, style = Stroke(1.5f))
    }
}

@Composable
private fun FrontSlider(modifier: Modifier, value: Float, onChange: (Float) -> Unit, centerMark: Boolean = false) {
    val cb by rememberUpdatedState(onChange)
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { o -> cb(((o.x - size.width * 0.06f) / (size.width * 0.88f)).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    cb(((change.position.x - size.width * 0.06f) / (size.width * 0.88f)).coerceIn(0f, 1f))
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val x0 = w * 0.06f
        val x1 = w * 0.94f
        val v = value.coerceIn(0f, 1f)
        // podziałka (jak drobna linijka na oryginale)
        val ticks = 24
        for (i in 0..ticks) {
            val x = x0 + (x1 - x0) * i / ticks
            val major = i % 4 == 0 || (centerMark && i == ticks / 2)
            drawLine(Color(0xFFBDB8B0).copy(alpha = if (major) 0.8f else 0.4f), Offset(x, h * 0.08f), Offset(x, h * if (major) 0.32f else 0.24f), h * 0.03f)
        }
        // rowek
        val gy = h * 0.62f
        drawRoundRect(Color.Black, Offset(x0 - h * 0.06f, gy - h * 0.08f), Size(x1 - x0 + h * 0.12f, h * 0.16f), CornerRadius(h * 0.08f))
        if (centerMark) {
            val cx = x0 + (x1 - x0) * 0.5f
            val tx = x0 + (x1 - x0) * v
            drawLine(Accent, Offset(minOf(cx, tx), gy), Offset(maxOf(cx, tx), gy), h * 0.07f, StrokeCap.Round)
        } else {
            drawLine(Accent, Offset(x0, gy), Offset(x0 + (x1 - x0) * v, gy), h * 0.07f, StrokeCap.Round)
        }
        // suwak — aluminiowy kapturek
        val tx = x0 + (x1 - x0) * v
        val tw = h * 0.34f
        val th = h * 0.62f
        drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(tx - tw / 2 + 1.5f, gy - th / 2 + 2f), Size(tw, th), CornerRadius(tw * 0.2f))
        drawRoundRect(Brush.horizontalGradient(ChromeBrush, startX = tx - tw / 2, endX = tx + tw / 2), Offset(tx - tw / 2, gy - th / 2), Size(tw, th), CornerRadius(tw * 0.2f))
        drawLine(Color.Black.copy(alpha = 0.6f), Offset(tx, gy - th * 0.32f), Offset(tx, gy + th * 0.32f), tw * 0.1f)
    }
}

@Composable
private fun SignalLeds(modifier: Modifier, signal: () -> Float, powerOn: Boolean) {
    val tick = frameTick()
    Canvas(modifier) {
        if (tick < 0L) return@Canvas
        val q = if (powerOn) signal().coerceIn(0f, 1f) else 0f
        val n = 12
        val pitch = size.width / n
        for (i in 0 until n) {
            val on = powerOn && (i + 0.5f) / n <= q + 0.02f
            val col = when {
                i < 3 -> NeedleRed
                i < 8 -> Amber
                else -> Color(0xFF7CFF8A)
            }
            drawRoundRect(
                if (on) col else col.copy(alpha = 0.12f),
                Offset(i * pitch + pitch * 0.15f, size.height * 0.15f), Size(pitch * 0.7f, size.height * 0.7f), CornerRadius(pitch * 0.15f),
            )
            if (on) drawRoundRect(col.copy(alpha = 0.25f), Offset(i * pitch, 0f), Size(pitch, size.height), CornerRadius(pitch * 0.3f))
        }
    }
}

@Composable
private fun SquareKey(modifier: Modifier, label: String, down: Boolean, led: Color, usp: (Float) -> TextUnit, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val d = down || pressed
    Box(modifier.clickable(interactionSource = src, indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = CornerRadius(size.minDimension * 0.14f)
            drawRoundRect(Color.Black, size = size, cornerRadius = r)
            val inset = if (d) size.height * 0.08f else 0f
            drawRoundRect(
                Brush.verticalGradient(
                    if (d) listOf(Color(0xFF151517), Color(0xFF222225))
                    else listOf(Color(0xFF3A3A3E), Color(0xFF1E1E21), Color(0xFF141416)),
                ),
                topLeft = Offset(size.width * 0.06f, size.height * 0.06f + inset),
                size = Size(size.width * 0.88f, size.height * 0.84f - inset),
                cornerRadius = r,
            )
            if (!d) drawLine(Color.White.copy(alpha = 0.18f), Offset(size.width * 0.15f, size.height * 0.1f), Offset(size.width * 0.85f, size.height * 0.1f), 1.2f)
            // dioda aktywności
            drawCircle(if (down) led else Color(0xFF2E2622), size.height * 0.06f, Offset(size.width * 0.82f, size.height * 0.24f + inset))
            if (down) drawCircle(led.copy(alpha = 0.3f), size.height * 0.16f, Offset(size.width * 0.82f, size.height * 0.24f + inset))
        }
        Text(label, color = Color(0xFFEDEAE4), fontSize = usp(11f), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoundKey(modifier: Modifier, label: String, down: Boolean, usp: (Float) -> TextUnit, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val d = down || pressed
    Box(modifier.clickable(interactionSource = src, indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Color.Black, r)
            drawCircle(
                Brush.radialGradient(
                    if (d) listOf(Color(0xFFCFCBC3), Color(0xFF9E9A92)) else listOf(Color(0xFFFFFFFF), Color(0xFFE2DED6), Color(0xFFB8B4AC)),
                    center = center + Offset(-r * 0.25f, -r * 0.3f), radius = r * 1.2f,
                ),
                r * 0.86f,
            )
            if (down) drawCircle(Accent, r * 0.9f, style = Stroke(r * 0.08f))
        }
        Text(label, color = Color(0xFF26221E), fontSize = usp(9f), fontWeight = FontWeight.Black, maxLines = 1)
    }
}
