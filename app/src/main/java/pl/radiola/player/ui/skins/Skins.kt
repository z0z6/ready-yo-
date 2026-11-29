package pl.radiola.player.ui.skins

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SkinLayout { MODERN, WINDOW, TERMINAL, RADIO }
enum class BtnStyle { PILL, BEVEL, GLOSSY, PIXEL, OUTLINE, NEON, TERMINAL, WOOD }
enum class BgStyle { SOLID, GRADIENT, CRT, SYNTH, STARS, STONE, GRAIN, CAMO, WOOD, CARBON }
enum class VisStyle { BARS, LED, SCOPE, BLOCKS, MIRROR }
enum class TimeStyle { PLAIN, SEGMENT7, TERMINAL }

/** Pełna definicja skórki. Wszystkie ekrany rysują się z tych parametrów. */
data class Skin(
    val id: String,
    val name: String,
    val group: String,
    val description: String,
    val layout: SkinLayout,
    val dark: Boolean,
    val bg: Color,
    val bg2: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val onAccent: Color,
    val ink: Color,
    val onInk: Color,
    val lcdBg: Color,
    val lcdText: Color,
    val outline: Color,
    val font: FontFamily = FontFamily.SansSerif,
    val corner: Dp = 18.dp,
    val btn: BtnStyle = BtnStyle.PILL,
    val bgStyle: BgStyle = BgStyle.SOLID,
    val vis: VisStyle = VisStyle.BARS,
    val time: TimeStyle = TimeStyle.PLAIN,
    val uppercase: Boolean = false,
    val glow: Boolean = false,
    val scanlines: Boolean = false,
    val visColors: List<Color> = listOf(accent),
    val titleBar: Color = ink,
    val titleBarText: Color = onInk,
)

val LocalSkin = staticCompositionLocalOf { Skins.default }

object Skins {
    private val Orange = Color(0xFFFF5B1F)
    private val Ink = Color(0xFF111112)

    val aiOrange = Skin(
        id = "ai_orange", name = "AI Orange", group = "Domyślne",
        description = "Czysty, techniczny styl AI: biel, czarne kotwice, pomarańcz tylko dla akcji.",
        layout = SkinLayout.MODERN, dark = false,
        bg = Color.White, bg2 = Color(0xFFF2F2F4), surface = Color(0xFFF2F2F4), surface2 = Color.White,
        text = Ink, textDim = Color(0xFF8E8E93), accent = Orange, onAccent = Color.White,
        ink = Ink, onInk = Color.White, lcdBg = Ink, lcdText = Color.White, outline = Color(0xFFE5E5E8),
        corner = 18.dp, btn = BtnStyle.PILL, vis = VisStyle.BARS,
        visColors = listOf(Orange, Color(0xFFB8B8BC)),
    )

    val aiOrangeNight = aiOrange.copy(
        id = "ai_orange_night", name = "AI Orange · noc",
        description = "Tryb ciemny motywu Orange: grafit, biała karta-kotwica, ten sam pomarańcz.",
        dark = true, bg = Ink, bg2 = Color(0xFF1C1C1E), surface = Color(0xFF1C1C1E), surface2 = Color(0xFF2A2A2D),
        text = Color.White, textDim = Color(0xFF8E8E93), ink = Color.White, onInk = Ink,
        lcdBg = Color(0xFF1C1C1E), lcdText = Color.White, outline = Color(0xFF2A2A2D),
        visColors = listOf(Orange, Color(0xFF6B6B70)),
    )

    val classic98 = Skin(
        id = "classic98", name = "Klasyk '98", group = "Retro",
        description = "W duchu Winampa 2.x: grafitowe, fazowane panele, zielony wyświetlacz LCD, analizator LED.",
        layout = SkinLayout.WINDOW, dark = true,
        bg = Color(0xFF1B1B24), bg2 = Color(0xFF2B2B3A), surface = Color(0xFF3A3A4E), surface2 = Color(0xFF4A4A60),
        text = Color(0xFFDCDCE6), textDim = Color(0xFF9090A8), accent = Color(0xFF00E000), onAccent = Color.Black,
        ink = Color(0xFF2B2B3A), onInk = Color(0xFFDCDCE6), lcdBg = Color(0xFF000000), lcdText = Color(0xFF00E000),
        outline = Color(0xFF5A5A74), font = FontFamily.Monospace, corner = 2.dp, btn = BtnStyle.BEVEL,
        bgStyle = BgStyle.CARBON, vis = VisStyle.LED, time = TimeStyle.SEGMENT7,
        visColors = listOf(Color(0xFF00C000), Color(0xFFE8E800), Color(0xFFFF2000)),
        titleBar = Color(0xFF14143A), titleBarText = Color(0xFFE8C860),
    )

    val classicAmber = classic98.copy(
        id = "classic_amber", name = "Klasyk Bursztyn", group = "Retro",
        description = "Ta sama klasyka w ciepłej, bursztynowej odsłonie wyświetlacza.",
        accent = Color(0xFFFFB000), lcdText = Color(0xFFFFB000), lcdBg = Color(0xFF120A00),
        bg = Color(0xFF201812), bg2 = Color(0xFF30261C), surface = Color(0xFF443528), surface2 = Color(0xFF574434),
        outline = Color(0xFF6E5842), titleBar = Color(0xFF3A1E06), titleBarText = Color(0xFFFFD27A),
        visColors = listOf(Color(0xFFFF8A00), Color(0xFFFFC400), Color(0xFFFF3D00)),
    )

    val blue2001 = Skin(
        id = "blue2001", name = "Błękit 2001", group = "Retro",
        description = "Klimat odtwarzacza z czasów Windows XP: błękitne gradienty, srebro, połyskliwe okrągłe przyciski.",
        layout = SkinLayout.WINDOW, dark = false,
        bg = Color(0xFF3A6EA5), bg2 = Color(0xFF0A246A), surface = Color(0xFFDCE6F4), surface2 = Color(0xFFF4F7FC),
        text = Color(0xFF0B1E44), textDim = Color(0xFF4A5E84), accent = Color(0xFF2E8B2E), onAccent = Color.White,
        ink = Color(0xFF0A246A), onInk = Color.White, lcdBg = Color(0xFF0B1730), lcdText = Color(0xFF9FD3FF),
        outline = Color(0xFF7A96C8), corner = 10.dp, btn = BtnStyle.GLOSSY, bgStyle = BgStyle.GRADIENT,
        vis = VisStyle.MIRROR, visColors = listOf(Color(0xFF4FA3FF), Color(0xFFB8E0FF)),
        titleBar = Color(0xFF0A3CCB), titleBarText = Color.White,
    )

    val glass2007 = Skin(
        id = "glass2007", name = "Szkło 2007", group = "Retro",
        description = "Czarne szkło z niebieską poświatą — w stylu odtwarzaczy z ery Visty.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF000000), bg2 = Color(0xFF14202C), surface = Color(0xFF111820), surface2 = Color(0xFF1C2632),
        text = Color(0xFFEAF6FF), textDim = Color(0xFF7FA0B8), accent = Color(0xFF3FB6FF), onAccent = Color.Black,
        ink = Color(0xFF0A0F14), onInk = Color(0xFFEAF6FF), lcdBg = Color(0xFF05080C), lcdText = Color(0xFF7FD4FF),
        outline = Color(0xFF2A3E52), corner = 14.dp, btn = BtnStyle.GLOSSY, bgStyle = BgStyle.GRADIENT,
        vis = VisStyle.MIRROR, glow = true, visColors = listOf(Color(0xFF3FB6FF), Color(0xFF9BE8FF)),
    )

    val wastelandGreen = Skin(
        id = "wasteland", name = "Pustkowia", group = "Gry",
        description = "Monochromatyczny terminal CRT z postapokaliptycznych RPG: zielony fosfor, linie skanowania.",
        layout = SkinLayout.TERMINAL, dark = true,
        bg = Color(0xFF041204), bg2 = Color(0xFF0A220A), surface = Color(0xFF0A1E0A), surface2 = Color(0xFF103010),
        text = Color(0xFF3DFF6E), textDim = Color(0xFF1E9E40), accent = Color(0xFF3DFF6E), onAccent = Color(0xFF041204),
        ink = Color(0xFF0A220A), onInk = Color(0xFF3DFF6E), lcdBg = Color(0xFF020A02), lcdText = Color(0xFF3DFF6E),
        outline = Color(0xFF1E9E40), font = FontFamily.Monospace, corner = 0.dp, btn = BtnStyle.TERMINAL,
        bgStyle = BgStyle.CRT, vis = VisStyle.BLOCKS, time = TimeStyle.TERMINAL, uppercase = true, glow = true,
        scanlines = true, visColors = listOf(Color(0xFF3DFF6E)),
    )

    val wastelandAmber = wastelandGreen.copy(
        id = "wasteland_amber", name = "Pustkowia · bursztyn",
        description = "Bursztynowy fosfor pustynnego terminala.",
        bg = Color(0xFF140C00), bg2 = Color(0xFF241600), surface = Color(0xFF1E1300), surface2 = Color(0xFF2E1E00),
        text = Color(0xFFFFB641), textDim = Color(0xFFA8701A), accent = Color(0xFFFFB641), onAccent = Color(0xFF140C00),
        ink = Color(0xFF241600), onInk = Color(0xFFFFB641), lcdBg = Color(0xFF0A0600), lcdText = Color(0xFFFFB641),
        outline = Color(0xFFA8701A), visColors = listOf(Color(0xFFFFB641)),
    )

    val neonCity = Skin(
        id = "neon_city", name = "Neon City", group = "Gry",
        description = "Cyberpunkowy interfejs: żółć ostrzegawcza, cyjan, ścięte narożniki, glitch.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF0B0B10), bg2 = Color(0xFF16121F), surface = Color(0xFF15141C), surface2 = Color(0xFF201E2A),
        text = Color(0xFFF2F2F2), textDim = Color(0xFF8A8A9A), accent = Color(0xFFFCEE0A), onAccent = Color.Black,
        ink = Color(0xFFFCEE0A), onInk = Color.Black, lcdBg = Color(0xFF0B0B10), lcdText = Color(0xFF00F0FF),
        outline = Color(0xFF00F0FF), font = FontFamily.Monospace, corner = 12.dp, btn = BtnStyle.NEON,
        bgStyle = BgStyle.CARBON, vis = VisStyle.BARS, uppercase = true, glow = true,
        visColors = listOf(Color(0xFF00F0FF), Color(0xFFFF2A6D)),
    )

    val synthwave = Skin(
        id = "synthwave", name = "Vice Sunset", group = "Gry",
        description = "Neonowy zachód słońca z gier lat 80.: róż, cyjan, siatka po horyzont.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF1A0530), bg2 = Color(0xFF3A0A4E), surface = Color(0x552A0A44), surface2 = Color(0x663F1260),
        text = Color(0xFFFFE9FF), textDim = Color(0xFFC890D8), accent = Color(0xFFFF3EA5), onAccent = Color.White,
        ink = Color(0xFF2A0A44), onInk = Color(0xFFFFE9FF), lcdBg = Color(0xFF12021F), lcdText = Color(0xFF2DE2FF),
        outline = Color(0xFF2DE2FF), corner = 22.dp, btn = BtnStyle.NEON, bgStyle = BgStyle.SYNTH,
        vis = VisStyle.MIRROR, glow = true, visColors = listOf(Color(0xFFFF3EA5), Color(0xFF2DE2FF)),
    )

    val arcade8 = Skin(
        id = "arcade8", name = "8-bit Arcade", group = "Gry",
        description = "Piksele, twarde cienie i paleta konsol 8-bitowych.",
        layout = SkinLayout.WINDOW, dark = true,
        bg = Color(0xFF000000), bg2 = Color(0xFF0D0D2B), surface = Color(0xFF0058F8), surface2 = Color(0xFF3CBCFC),
        text = Color(0xFFFCFCFC), textDim = Color(0xFFBCBCBC), accent = Color(0xFFF83800), onAccent = Color.White,
        ink = Color(0xFF0058F8), onInk = Color.White, lcdBg = Color(0xFF000000), lcdText = Color(0xFFFCE0A8),
        outline = Color(0xFFFCFCFC), font = FontFamily.Monospace, corner = 0.dp, btn = BtnStyle.PIXEL,
        bgStyle = BgStyle.STARS, vis = VisStyle.BLOCKS, time = TimeStyle.SEGMENT7, uppercase = true,
        visColors = listOf(Color(0xFF00A800), Color(0xFFF8B800), Color(0xFFF83800)),
        titleBar = Color(0xFFF83800), titleBarText = Color.White,
    )

    val pocket4 = Skin(
        id = "pocket4", name = "Pocket 4 kolory", group = "Gry",
        description = "Cztery odcienie zieleni z kieszonkowych konsol z 1989 roku.",
        layout = SkinLayout.WINDOW, dark = false,
        bg = Color(0xFF9BBC0F), bg2 = Color(0xFF8BAC0F), surface = Color(0xFF8BAC0F), surface2 = Color(0xFF9BBC0F),
        text = Color(0xFF0F380F), textDim = Color(0xFF306230), accent = Color(0xFF0F380F), onAccent = Color(0xFF9BBC0F),
        ink = Color(0xFF306230), onInk = Color(0xFF9BBC0F), lcdBg = Color(0xFF8BAC0F), lcdText = Color(0xFF0F380F),
        outline = Color(0xFF0F380F), font = FontFamily.Monospace, corner = 0.dp, btn = BtnStyle.PIXEL,
        bgStyle = BgStyle.SOLID, vis = VisStyle.BLOCKS, time = TimeStyle.SEGMENT7, uppercase = true,
        visColors = listOf(Color(0xFF0F380F), Color(0xFF306230)),
        titleBar = Color(0xFF0F380F), titleBarText = Color(0xFF9BBC0F),
    )

    val dragonTome = Skin(
        id = "dragon_tome", name = "Smocze Księgi", group = "Gry",
        description = "Fantasy RPG: ciemny kamień, złote zdobienia, szeryfowe litery, runiczna ramka.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF15130F), bg2 = Color(0xFF26221B), surface = Color(0xFF221E18), surface2 = Color(0xFF2E2920),
        text = Color(0xFFEDE0C4), textDim = Color(0xFFA8977A), accent = Color(0xFFC9A45C), onAccent = Color(0xFF15130F),
        ink = Color(0xFF0C0B09), onInk = Color(0xFFEDE0C4), lcdBg = Color(0xFF0E0C09), lcdText = Color(0xFFE8C77A),
        outline = Color(0xFF7D6538), font = FontFamily.Serif, corner = 6.dp, btn = BtnStyle.OUTLINE,
        bgStyle = BgStyle.STONE, vis = VisStyle.MIRROR, glow = true,
        visColors = listOf(Color(0xFFC9A45C), Color(0xFF8A2A1A)),
    )

    val orbitHud = Skin(
        id = "orbit_hud", name = "Orbita HUD", group = "Gry",
        description = "Holograficzny HUD statku kosmicznego: cyjan na granacie, cienkie linie, gwiazdy.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF030A14), bg2 = Color(0xFF0A1A2E), surface = Color(0x3318A8E0), surface2 = Color(0x2218A8E0),
        text = Color(0xFFCFF4FF), textDim = Color(0xFF5FA8C8), accent = Color(0xFF3FD0FF), onAccent = Color(0xFF030A14),
        ink = Color(0xFF071526), onInk = Color(0xFFCFF4FF), lcdBg = Color(0xFF020812), lcdText = Color(0xFF3FD0FF),
        outline = Color(0xFF3FD0FF), font = FontFamily.Monospace, corner = 4.dp, btn = BtnStyle.OUTLINE,
        bgStyle = BgStyle.STARS, vis = VisStyle.SCOPE, uppercase = true, glow = true,
        visColors = listOf(Color(0xFF3FD0FF), Color(0xFFFFA63F)),
    )

    val hazardZone = Skin(
        id = "hazard", name = "Strefa Skażenia", group = "Gry",
        description = "Survival horror: rdza, ziarno filmu, przygaszona czerwień i migotanie.",
        layout = SkinLayout.MODERN, dark = true,
        bg = Color(0xFF0E0909), bg2 = Color(0xFF1E1110), surface = Color(0xFF1A1110), surface2 = Color(0xFF261816),
        text = Color(0xFFE6D6D0), textDim = Color(0xFF8E726C), accent = Color(0xFFB3221B), onAccent = Color.White,
        ink = Color(0xFF060404), onInk = Color(0xFFE6D6D0), lcdBg = Color(0xFF080505), lcdText = Color(0xFFD94A3A),
        outline = Color(0xFF4E2A24), font = FontFamily.Serif, corner = 3.dp, btn = BtnStyle.OUTLINE,
        bgStyle = BgStyle.GRAIN, vis = VisStyle.BARS, scanlines = false,
        visColors = listOf(Color(0xFFB3221B), Color(0xFF5A1612)),
    )

    val tactical = Skin(
        id = "tactical", name = "Taktyczny", group = "Gry",
        description = "Wojskowy interfejs strzelanek: oliwka, piasek, kamuflaż, szablonowe litery.",
        layout = SkinLayout.WINDOW, dark = true,
        bg = Color(0xFF2A2E22), bg2 = Color(0xFF3B4031), surface = Color(0xFF3B4031), surface2 = Color(0xFF4D533F),
        text = Color(0xFFE4DAB8), textDim = Color(0xFFA9A07E), accent = Color(0xFFD9C27A), onAccent = Color(0xFF1C1F16),
        ink = Color(0xFF1C1F16), onInk = Color(0xFFE4DAB8), lcdBg = Color(0xFF12140E), lcdText = Color(0xFFB8E07A),
        outline = Color(0xFF6E7558), font = FontFamily.Monospace, corner = 2.dp, btn = BtnStyle.BEVEL,
        bgStyle = BgStyle.CAMO, vis = VisStyle.LED, time = TimeStyle.SEGMENT7, uppercase = true,
        visColors = listOf(Color(0xFF8FBF4F), Color(0xFFD9C27A), Color(0xFFE0703A)),
        titleBar = Color(0xFF1C1F16), titleBarText = Color(0xFFD9C27A),
    )

    val radioPrl = Skin(
        id = "radio_prl", name = "Radio PRL", group = "Specjalne",
        description = "Koncept frontu polskiego radia sieciowego z lat 70.: orzech, listwowa maskownica, skala U/D/Ś/K, suwaki, duża gałka. Zawsze w poziomie.",
        layout = SkinLayout.RADIO, dark = true,
        bg = Color(0xFF3B2414), bg2 = Color(0xFF5A3820), surface = Color(0xFFE9DFC8), surface2 = Color(0xFFD8CBAE),
        text = Color(0xFFF1E6CC), textDim = Color(0xFFBFA987), accent = Color(0xFFE0402A), onAccent = Color.White,
        ink = Color(0xFF1E1A16), onInk = Color(0xFFF1E6CC), lcdBg = Color(0xFFEDE3C6), lcdText = Color(0xFF2A1E12),
        outline = Color(0xFF8A6A48), font = FontFamily.Serif, corner = 8.dp, btn = BtnStyle.WOOD,
        bgStyle = BgStyle.WOOD, vis = VisStyle.BARS,
        visColors = listOf(Color(0xFF7CFF7C), Color(0xFF2E8B57)),
    )

    val all: List<Skin> = listOf(
        aiOrange, aiOrangeNight, classic98, classicAmber, blue2001, glass2007,
        wastelandGreen, wastelandAmber, neonCity, synthwave, arcade8, pocket4,
        dragonTome, orbitHud, hazardZone, tactical, radioPrl,
    )

    val default: Skin get() = aiOrange

    fun byId(id: String): Skin = all.firstOrNull { it.id == id } ?: aiOrange
}
