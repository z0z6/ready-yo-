package pl.radiola.player.ui.skins

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.radiola.player.viz.AudioAnalyzer
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

// ------------------------------------------------------------------ kształty

fun Skin.buttonShape(): Shape = when (btn) {
    BtnStyle.PILL, BtnStyle.GLOSSY -> RoundedCornerShape(50)
    BtnStyle.NEON -> CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)
    BtnStyle.PIXEL, BtnStyle.TERMINAL -> RectangleShape
    BtnStyle.BEVEL -> RoundedCornerShape(2.dp)
    BtnStyle.OUTLINE -> RoundedCornerShape(corner)
    BtnStyle.WOOD -> RoundedCornerShape(4.dp)
}

fun Skin.panelShape(): Shape = when (btn) {
    BtnStyle.NEON -> CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp)
    else -> RoundedCornerShape(corner)
}

fun Skin.label(s: String) = if (uppercase) s.uppercase() else s

// ------------------------------------------------------------------ tekst

@Composable
fun SkinText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    weight: FontWeight = FontWeight.Medium,
    color: Color? = null,
    maxLines: Int = 1,
    marquee: Boolean = false,
    mono: Boolean = false,
) {
    val skin = LocalSkin.current
    val c = color ?: skin.text
    val style = TextStyle(
        fontFamily = if (mono) androidx.compose.ui.text.font.FontFamily.Monospace else skin.font,
        fontSize = size,
        fontWeight = weight,
        color = c,
        letterSpacing = if (skin.uppercase) 0.06.sp else 0.sp,
        shadow = if (skin.glow && skin.dark) androidx.compose.ui.graphics.Shadow(c.copy(alpha = 0.7f), Offset.Zero, 12f) else null,
    )
    Text(
        text = skin.label(text),
        modifier = if (marquee) modifier.marq() else modifier,
        style = style,
        maxLines = maxLines,
        overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
        softWrap = maxLines > 1,
    )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.marq(): Modifier = this.basicMarquee(iterations = Int.MAX_VALUE)

// ------------------------------------------------------------------ tło skórki

@Composable
fun SkinBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val skin = LocalSkin.current
    val seed = remember(skin.id) { Random(skin.id.hashCode()) }
    val specks = remember(skin.id) { List(140) { Triple(seed.nextFloat(), seed.nextFloat(), seed.nextFloat()) } }
    Box(
        modifier
            .drawBehind { drawSkinBackground(skin, specks) }
            .drawWithContent {
                drawContent()
                if (skin.scanlines || skin.bgStyle == BgStyle.CRT) drawScanlines(skin)
            },
        content = content,
    )
}

fun DrawScope.drawSkinBackground(skin: Skin, specks: List<Triple<Float, Float, Float>>) {
    when (skin.bgStyle) {
        BgStyle.SOLID -> drawRect(skin.bg)
        BgStyle.GRADIENT -> drawRect(Brush.verticalGradient(listOf(skin.bg2, skin.bg, skin.bg2)))
        BgStyle.CRT -> {
            drawRect(Brush.radialGradient(listOf(skin.bg2, skin.bg, Color.Black), center = center, radius = size.maxDimension * 0.75f))
        }
        BgStyle.SYNTH -> {
            drawRect(Brush.verticalGradient(0f to Color(0xFF12021F), 0.55f to skin.bg2, 0.62f to Color(0xFFFF3EA5).copy(alpha = 0.35f), 1f to Color(0xFF12021F)))
            val horizon = size.height * 0.62f
            drawCircle(
                Brush.verticalGradient(listOf(Color(0xFFFFD23E), Color(0xFFFF3EA5)), startY = horizon - size.width * 0.3f, endY = horizon),
                radius = size.width * 0.28f, center = Offset(size.width / 2f, horizon), alpha = 0.35f,
            )
            val grid = Color(0xFF2DE2FF).copy(alpha = 0.35f)
            for (i in 0..14) {
                val t = i / 14f
                val y = horizon + (size.height - horizon) * t * t
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.5f)
            }
            for (i in -10..10) {
                val x0 = size.width / 2f + i * size.width * 0.04f
                val x1 = size.width / 2f + i * size.width * 0.35f
                drawLine(grid, Offset(x0, horizon), Offset(x1, size.height), 1.5f)
            }
        }
        BgStyle.STARS -> {
            drawRect(Brush.verticalGradient(listOf(skin.bg, skin.bg2)))
            specks.forEach { (x, y, s) ->
                drawCircle(Color.White.copy(alpha = 0.25f + s * 0.6f), radius = 0.8f + s * 1.8f, center = Offset(x * size.width, y * size.height))
            }
        }
        BgStyle.STONE -> {
            drawRect(Brush.radialGradient(listOf(skin.bg2, skin.bg), center = Offset(size.width * 0.5f, size.height * 0.3f), radius = size.maxDimension))
            specks.forEach { (x, y, s) ->
                drawCircle(Color.Black.copy(alpha = 0.18f), radius = 6f + s * 30f, center = Offset(x * size.width, y * size.height))
            }
            val gold = skin.accent.copy(alpha = 0.35f)
            drawRect(gold, topLeft = Offset(14f, 14f), size = Size(size.width - 28f, size.height - 28f), style = Stroke(2f))
            drawRect(gold.copy(alpha = 0.18f), topLeft = Offset(24f, 24f), size = Size(size.width - 48f, size.height - 48f), style = Stroke(1f))
        }
        BgStyle.GRAIN -> {
            drawRect(Brush.radialGradient(listOf(skin.bg2, skin.bg, Color.Black), center = center, radius = size.maxDimension * 0.7f))
            specks.forEach { (x, y, s) ->
                drawCircle(Color.White.copy(alpha = 0.03f + s * 0.05f), radius = 0.6f + s, center = Offset(x * size.width, y * size.height))
                drawCircle(Color(0xFF5A1612).copy(alpha = 0.10f), radius = 20f + s * 60f, center = Offset(y * size.width, x * size.height))
            }
        }
        BgStyle.CAMO -> {
            drawRect(skin.bg)
            val cols = listOf(skin.bg2, skin.surface2, Color(0xFF23271C))
            specks.take(70).forEachIndexed { i, (x, y, s) ->
                drawOval(cols[i % 3].copy(alpha = 0.7f), topLeft = Offset(x * size.width - 60f, y * size.height - 30f), size = Size(80f + s * 140f, 40f + s * 70f))
            }
        }
        BgStyle.WOOD -> drawWood(skin.bg, skin.bg2, specks)
        BgStyle.CARBON -> {
            drawRect(skin.bg)
            val step = 8f
            var y = 0f
            var row = 0
            while (y < size.height) {
                var x = if (row % 2 == 0) 0f else step
                while (x < size.width) {
                    drawRect(skin.bg2.copy(alpha = 0.55f), Offset(x, y), Size(step, step))
                    x += step * 2
                }
                y += step; row++
            }
        }
    }
}

fun DrawScope.drawWood(dark: Color, light: Color, specks: List<Triple<Float, Float, Float>>) {
    drawRect(Brush.horizontalGradient(listOf(dark, light, dark, light.copy(alpha = 0.9f), dark)))
    // słoje
    specks.forEachIndexed { i, (a, b, c) ->
        val y = a * size.height
        val path = Path()
        path.moveTo(0f, y)
        var x = 0f
        while (x <= size.width) {
            path.lineTo(x, y + sin((x / size.width) * 6.28f * (1f + b * 2f) + c * 6f) * (6f + c * 14f))
            x += 24f
        }
        drawPath(path, Color.Black.copy(alpha = 0.06f + 0.08f * c), style = Stroke(width = 1f + b * 2.5f))
        if (i % 9 == 0) drawOval(Color.Black.copy(alpha = 0.10f), Offset(b * size.width, y - 8f), Size(40f + c * 50f, 14f + c * 10f))
    }
}

fun DrawScope.drawScanlines(skin: Skin) {
    val line = Color.Black.copy(alpha = 0.22f)
    var y = 0f
    while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y), 1.2f)
        y += 3.5f
    }
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), center = center, radius = size.maxDimension * 0.75f))
}

// ------------------------------------------------------------------ panel

@Composable
fun SkinPanel(
    modifier: Modifier = Modifier,
    hero: Boolean = false,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val skin = LocalSkin.current
    val shape = skin.panelShape()
    val bg = if (hero) skin.ink else skin.surface
    var m = modifier.clip(shape)
    m = when (skin.btn) {
        BtnStyle.BEVEL -> m.background(bg).drawBehind { bevel(skin, pressed = true, thick = 2f) }
        BtnStyle.GLOSSY -> m.background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.95f), lerp(bg, Color.Black, 0.15f)))).border(1.dp, skin.outline, shape)
        BtnStyle.NEON, BtnStyle.OUTLINE -> m.background(bg).border(1.dp, skin.outline.copy(alpha = 0.8f), shape)
        BtnStyle.PIXEL -> m.background(bg).border(3.dp, skin.outline, shape)
        BtnStyle.TERMINAL -> m.background(bg.copy(alpha = 0.5f)).border(1.dp, skin.outline, shape)
        BtnStyle.WOOD -> m.background(bg).border(2.dp, Color.Black.copy(alpha = 0.35f), shape)
        BtnStyle.PILL -> m.background(bg)
    }
    Column(m.padding(padding), content = content)
}

fun DrawScope.bevel(skin: Skin, pressed: Boolean, thick: Float = 3f) {
    val hi = lerp(skin.surface, Color.White, 0.45f)
    val lo = lerp(skin.surface, Color.Black, 0.55f)
    val a = if (pressed) lo else hi
    val b = if (pressed) hi else lo
    drawLine(a, Offset(0f, thick / 2), Offset(size.width, thick / 2), thick)
    drawLine(a, Offset(thick / 2, 0f), Offset(thick / 2, size.height), thick)
    drawLine(b, Offset(0f, size.height - thick / 2), Offset(size.width, size.height - thick / 2), thick)
    drawLine(b, Offset(size.width - thick / 2, 0f), Offset(size.width - thick / 2, size.height), thick)
}

// ------------------------------------------------------------------ przyciski

@Composable
fun SkinButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    active: Boolean = false,
    height: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val skin = LocalSkin.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val shape = skin.buttonShape()
    val fill = when {
        primary -> skin.accent
        active -> skin.ink
        else -> skin.surface2
    }
    var m = modifier.height(height)
    m = when (skin.btn) {
        BtnStyle.PILL -> m.clip(shape).background(if (pressed) lerp(fill, Color.Black, 0.12f) else fill)
            .then(if (!primary && !active) Modifier.border(1.5.dp, skin.outline, shape) else Modifier)
        BtnStyle.BEVEL -> m.clip(shape).background(if (primary) lerp(skin.surface, skin.accent, 0.25f) else skin.surface)
            .drawBehind { bevel(skin, pressed || active) }
        BtnStyle.GLOSSY -> m.clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(fill, Color.White, 0.55f), fill, lerp(fill, Color.Black, if (pressed) 0.35f else 0.15f))))
            .border(1.dp, lerp(fill, Color.Black, 0.4f), shape)
        BtnStyle.PIXEL -> m.drawBehind {
            val o = if (pressed) 0f else 4.dp.toPx()
            drawRect(Color.Black, Offset(o, o), size)
            drawRect(fill, Offset(if (pressed) 4.dp.toPx() else 0f, if (pressed) 4.dp.toPx() else 0f), Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()))
        }
        BtnStyle.NEON -> m.clip(shape)
            .background(if (primary) skin.accent else if (pressed || active) skin.outline.copy(alpha = 0.25f) else skin.surface)
            .border(1.5.dp, if (primary) skin.accent else skin.outline, shape)
        BtnStyle.OUTLINE -> m.clip(shape)
            .background(if (primary) skin.accent.copy(alpha = if (pressed) 0.5f else 0.85f) else if (pressed || active) skin.accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, skin.accent.copy(alpha = 0.9f), shape)
        BtnStyle.TERMINAL -> m.background(if (pressed || primary || active) skin.text else Color.Transparent)
        BtnStyle.WOOD -> m.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFF6EEDC), Color(0xFFD8CBAE), Color(0xFFB9A986))))
            .border(1.dp, Color.Black.copy(alpha = 0.4f), shape)
    }
    Row(
        m.clickable(interactionSource = src, indication = null, onClick = onClick).padding(horizontal = 14.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Kolor treści na przycisku danego typu. */
@Composable
fun skinButtonContent(primary: Boolean, active: Boolean = false): Color {
    val skin = LocalSkin.current
    return when (skin.btn) {
        BtnStyle.TERMINAL -> if (primary || active) skin.bg else skin.text
        BtnStyle.BEVEL -> if (active) skin.accent else skin.text
        BtnStyle.WOOD -> Color(0xFF2A1E12)
        BtnStyle.OUTLINE -> if (primary) skin.onAccent else skin.accent
        else -> when {
            primary -> skin.onAccent
            active -> skin.onInk
            else -> skin.text
        }
    }
}

@Composable
fun SkinIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primary: Boolean = false,
    active: Boolean = false,
    terminalLabel: String? = null,
) {
    val skin = LocalSkin.current
    if (skin.btn == BtnStyle.TERMINAL) {
        SkinButton(onClick, modifier, primary = primary, active = active, height = 36.dp) {
            SkinText("[" + (terminalLabel ?: contentDescription) + "]", size = 13.sp, color = skinButtonContent(primary, active), weight = FontWeight.Bold)
        }
        return
    }
    val sq = modifier.size(size)
    SkinButton(onClick, sq, primary = primary, active = active, height = size) {
        Icon(icon, contentDescription, tint = skinButtonContent(primary, active), modifier = Modifier.size(size * 0.5f))
    }
}

// ------------------------------------------------------------------ suwak / pasek postępu

@Composable
fun SkinSlider(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onChangeFinished: ((Float) -> Unit)? = null,
    height: Dp = 28.dp,
    barcode: Boolean = false,
) {
    val skin = LocalSkin.current
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(value) }
    val shown = if (dragging) dragValue else value
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val v = (o.x / size.width).coerceIn(0f, 1f)
                    onChange(v); onChangeFinished?.invoke(v)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> dragging = true; dragValue = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragging = false; onChange(dragValue); onChangeFinished?.invoke(dragValue) },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    dragValue = (change.position.x / size.width).coerceIn(0f, 1f)
                    if (onChangeFinished == null) onChange(dragValue)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val x = w * shown
        when {
            barcode -> {
                // "barcode meter" z motywu Orange
                val step = 4.dp.toPx()
                var px = 0f
                while (px < w) {
                    drawLine(if (px <= x) skin.accent else skin.outline, Offset(px + 1f, h * 0.2f), Offset(px + 1f, h * 0.8f), 2.dp.toPx())
                    px += step
                }
            }
            skin.btn == BtnStyle.TERMINAL -> {
                val cells = 30
                val cw = w / cells
                for (i in 0 until cells) {
                    val filled = (i + 0.5f) / cells <= shown
                    drawRect(if (filled) skin.text else skin.textDim.copy(alpha = 0.25f), Offset(i * cw + 1f, h * 0.25f), Size(cw - 2f, h * 0.5f))
                }
            }
            skin.btn == BtnStyle.BEVEL || skin.btn == BtnStyle.PIXEL -> {
                val th = h * 0.35f
                drawRect(skin.lcdBg, Offset(0f, (h - th) / 2), Size(w, th))
                drawRect(skin.accent.copy(alpha = 0.6f), Offset(0f, (h - th) / 2), Size(x, th))
                val kw = 26.dp.toPx().coerceAtMost(w * 0.12f)
                val kx = (x - kw / 2).coerceIn(0f, w - kw)
                drawRect(skin.surface2, Offset(kx, h * 0.15f), Size(kw, h * 0.7f))
                drawLine(Color.White.copy(alpha = 0.5f), Offset(kx, h * 0.15f), Offset(kx + kw, h * 0.15f), 2f)
                drawLine(Color.Black.copy(alpha = 0.6f), Offset(kx, h * 0.85f), Offset(kx + kw, h * 0.85f), 2f)
            }
            else -> {
                val th = 4.dp.toPx()
                drawRoundRect(skin.outline.copy(alpha = 0.6f), Offset(0f, (h - th) / 2), Size(w, th), CornerRadius(th))
                drawRoundRect(
                    if (skin.visColors.size > 1 && skin.glow) Brush.horizontalGradient(skin.visColors) else Brush.linearGradient(listOf(skin.accent, skin.accent)),
                    Offset(0f, (h - th) / 2), Size(x, th), CornerRadius(th),
                )
                if (skin.glow) drawCircle(skin.accent.copy(alpha = 0.3f), 14.dp.toPx(), Offset(x, h / 2))
                drawCircle(if (skin.dark) skin.text else skin.ink, 7.dp.toPx(), Offset(x, h / 2))
            }
        }
    }
}

// ------------------------------------------------------------------ wyświetlacz 7-segmentowy

private val SEGMENTS = mapOf(
    '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc", '5' to "afgcd",
    '6' to "afgecd", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg", '-' to "g", ' ' to "",
)

@Composable
fun SegmentDisplay(text: String, color: Color, modifier: Modifier = Modifier, digitHeight: Dp = 34.dp) {
    Canvas(modifier.height(digitHeight)) {
        val h = size.height
        val dw = h * 0.55f
        val gap = h * 0.18f
        val t = h * 0.11f
        var x = 0f
        for (ch in text) {
            if (ch == ':') {
                drawCircle(color, t * 0.6f, Offset(x + t, h * 0.3f))
                drawCircle(color, t * 0.6f, Offset(x + t, h * 0.7f))
                x += t * 2.5f
                continue
            }
            val on = SEGMENTS[ch] ?: ""
            fun seg(id: Char, a: Offset, b: Offset) {
                val c = if (on.contains(id)) color else color.copy(alpha = 0.08f)
                drawLine(c, a, b, t, StrokeCap.Round)
            }
            val l = x + t / 2; val r = x + dw - t / 2
            val top = t / 2; val mid = h / 2; val bot = h - t / 2
            seg('a', Offset(l + t * 0.6f, top), Offset(r - t * 0.6f, top))
            seg('b', Offset(r, top + t * 0.6f), Offset(r, mid - t * 0.6f))
            seg('c', Offset(r, mid + t * 0.6f), Offset(r, bot - t * 0.6f))
            seg('d', Offset(l + t * 0.6f, bot), Offset(r - t * 0.6f, bot))
            seg('e', Offset(l, mid + t * 0.6f), Offset(l, bot - t * 0.6f))
            seg('f', Offset(l, top + t * 0.6f), Offset(l, mid - t * 0.6f))
            seg('g', Offset(l + t * 0.6f, mid), Offset(r - t * 0.6f, mid))
            x += dw + gap
        }
    }
}

fun segmentWidth(text: String, digitHeight: Dp): Dp {
    var w = 0f
    val h = digitHeight.value
    for (ch in text) w += if (ch == ':') h * 0.11f * 2.5f else h * 0.55f + h * 0.18f
    return w.dp
}

// ------------------------------------------------------------------ mini-wizualizer

/** Zegar klatek — wymusza przerysowanie co klatkę (tylko w komponencie, który go czyta). */
@Composable
fun frameTick(): Long {
    val v by produceState(0L) {
        while (true) withFrameNanos { value = it }
    }
    return v
}

@Composable
fun MiniVisualizer(modifier: Modifier = Modifier, style: VisStyle? = null, colors: List<Color>? = null, bars: Int = 32) {
    val skin = LocalSkin.current
    val st = style ?: skin.vis
    val cols = colors ?: skin.visColors
    val tick = frameTick()
    Canvas(modifier) {
        if (tick < 0L) return@Canvas
        drawVisualizer(st, cols, bars, skin)
    }
}

fun DrawScope.drawVisualizer(st: VisStyle, cols: List<Color>, bars: Int, skin: Skin) {
    val w = size.width
    val h = size.height
    val n = bars.coerceAtLeast(4)
    fun band(i: Int): Float {
        val idx = (i.toFloat() / n * AudioAnalyzer.BANDS).toInt().coerceIn(0, AudioAnalyzer.BANDS - 1)
        return AudioAnalyzer.bands[idx].coerceIn(0f, 1f)
    }
    fun peak(i: Int): Float {
        val idx = (i.toFloat() / n * AudioAnalyzer.BANDS).toInt().coerceIn(0, AudioAnalyzer.BANDS - 1)
        return AudioAnalyzer.peaks[idx].coerceIn(0f, 1f)
    }
    val bw = w / n
    when (st) {
        VisStyle.BARS -> {
            for (i in 0 until n) {
                val v = band(i)
                val bh = (h * v).coerceAtLeast(2f)
                val col = if (cols.size > 1 && skin.id.startsWith("ai_orange")) {
                    if (v > 0.15f) cols[0] else cols[1]
                } else if (cols.size > 1) lerp(cols[0], cols[1], i / n.toFloat()) else cols[0]
                drawRoundRect(col, Offset(i * bw + bw * 0.2f, h - bh), Size(bw * 0.6f, bh), CornerRadius(bw * 0.3f))
            }
        }
        VisStyle.LED -> {
            val rows = 16
            val rh = h / rows
            for (i in 0 until n) {
                val v = band(i)
                val lit = (v * rows).toInt()
                for (r in 0 until rows) {
                    val f = r / rows.toFloat()
                    val c = when {
                        cols.size >= 3 && f > 0.8f -> cols[2]
                        cols.size >= 2 && f > 0.55f -> cols[1]
                        else -> cols[0]
                    }
                    val on = r < lit
                    drawRect(if (on) c else c.copy(alpha = 0.07f), Offset(i * bw + 1f, h - (r + 1) * rh + 1f), Size(bw - 2f, rh - 2f))
                }
                val pr = (peak(i) * rows).toInt().coerceIn(0, rows - 1)
                drawRect(Color.White.copy(alpha = 0.8f), Offset(i * bw + 1f, h - (pr + 1) * rh + 1f), Size(bw - 2f, 2f))
            }
        }
        VisStyle.BLOCKS -> {
            val rows = 10
            val rh = h / rows
            for (i in 0 until n) {
                val lit = (band(i) * rows).toInt()
                for (r in 0 until lit) {
                    val c = if (cols.size > 1 && r > rows * 0.6f) cols[1] else cols[0]
                    drawRect(c, Offset(i * bw + bw * 0.12f, h - (r + 1) * rh + rh * 0.12f), Size(bw * 0.76f, rh * 0.76f))
                }
            }
        }
        VisStyle.MIRROR -> {
            val mid = h / 2
            for (i in 0 until n) {
                val v = band(i)
                val bh = (mid * v).coerceAtLeast(1.5f)
                val c = if (cols.size > 1) lerp(cols[0], cols[1], abs(i - n / 2f) / (n / 2f)) else cols[0]
                drawRoundRect(c, Offset(i * bw + bw * 0.22f, mid - bh), Size(bw * 0.56f, bh * 2f), CornerRadius(bw * 0.28f))
            }
        }
        VisStyle.SCOPE -> {
            val path = Path()
            val wn = AudioAnalyzer.WAVE
            for (i in 0 until wn) {
                val x = w * i / (wn - 1)
                val y = h / 2 + AudioAnalyzer.wave[i] * h * 0.45f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawLine(cols[0].copy(alpha = 0.2f), Offset(0f, h / 2), Offset(w, h / 2), 1f)
            drawPath(path, cols[0].copy(alpha = 0.3f), style = Stroke(6f))
            drawPath(path, cols[0], style = Stroke(2f))
        }
    }
}

// ------------------------------------------------------------------ różne

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

@Composable
fun SkinDivider(modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    Box(modifier.fillMaxWidth().height(1.dp).background(skin.outline.copy(alpha = 0.6f)))
}

/** Obrys okrągłego przycisku z nagłówka (motyw Orange). */
@Composable
fun CircleIcon(icon: ImageVector, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    Box(
        modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (skin.dark) skin.surface else Color.White)
            .border(1.dp, skin.outline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = skin.text, modifier = Modifier.size(18.dp)) }
}
