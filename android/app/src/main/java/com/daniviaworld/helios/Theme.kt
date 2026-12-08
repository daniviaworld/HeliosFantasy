package com.daniviaworld.helios

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Paleta de la web (variables CSS del tema oscuro y claro de index.html). */
class Pal(
    val bg: Color, val surface: Color, val surface2: Color, val fg: Color, val muted: Color, val line: Color,
    val accent: Color, val accentText: Color, val hot: Color, val hotInk: Color, val gold: Color,
    val good: Color, val bad: Color, val glass: Color, val glassLine: Color, val sheetTop: Color, val scrim: Color, val dark: Boolean
)
val DARK = Pal(
    Color(0xFF060A1C), Color(0xFF0F1733), Color(0xFF182457), Color(0xFFEEF2FF), Color(0xFF8E9CC8), Color(0xFF243066),
    Color(0xFFFFB224), Color(0xFFFFB224), Color(0xFFFF5470), Color(0xFF26060B), Color(0xFFFFD23F),
    Color(0xFF19E38A), Color(0xFFFF6B7F), Color(0xDB0E1534), Color(0x478296E6), Color(0xFF16215A), Color(0xB8020410), true
)
val LIGHT = Pal(
    Color(0xFFEEF2FF), Color(0xFFFFFFFF), Color(0xFFE4EAFB), Color(0xFF0B1236), Color(0xFF566694), Color(0xFFD0D9F2),
    Color(0xFFF2A20F), Color(0xFFB36A00), Color(0xFFE8334F), Color(0xFFFFFFFF), Color(0xFFFFD23F),
    Color(0xFF0E9F5E), Color(0xFFD6293F), Color(0xE0FFFFFF), Color(0x1F0B1236), Color(0xFFFFFFFF), Color(0x99060A20), false
)
/** Temas (SKINS de la web). Cada uno fija su paleta; "helios" usa el modo claro u oscuro. */
class Skin(val n: String, val d: String, val pal: Pal?, val sun: List<Color>, val head: Color, val headFg: Color, val headMuted: Color, val cyan: Color, val prev: List<Color>)
private fun pal(bg: Long, s1: Long, s2: Long, fg: Long, mu: Long, li: Long, ac: Long, at: Long, hot: Long, hi: Long, gold: Long, good: Long, bad: Long, gl: Long, gll: Long, st: Long, sc: Long, dark: Boolean) =
    Pal(Color(bg), Color(s1), Color(s2), Color(fg), Color(mu), Color(li), Color(ac), Color(at), Color(hot), Color(hi), Color(gold), Color(good), Color(bad), Color(gl), Color(gll), Color(st), Color(sc), dark)
val SKINS: LinkedHashMap<String, Skin> = linkedMapOf(
    "helios" to Skin("Helios", "El de siempre: noche azul y fuego.", null, listOf(Color(0xFFFF4D6D), Color(0xFFFF9A1F), Color(0xFFFFD23F)), Color(0xFF0A1030), Color(0xFFF3F6FF), Color(0xFF97A6D6), Color(0xFF22D3EE),
        listOf(Color(0xFF0F1733), Color(0xFFFF4D6D), Color(0xFFFFB224), Color(0xFFEEF2FF))),
    "estadio" to Skin("Noche de estadio", "Focos sobre el césped.", pal(0xFF04110B, 0xFF0B2016, 0xFF143626, 0xFFEAF5EC, 0xFF8FB19B, 0xFF21503A, 0xFFF6C945, 0xFFF6C945, 0xFFFF6B4A, 0xFF2A0A04, 0xFFF6C945, 0xFF42F08C, 0xFFFF7A66, 0xE6071A10, 0x4778E6A0, 0xFF0F2B1C, 0xBF010804, true),
        listOf(Color(0xFF8CF59C), Color(0xFFF6E04D)), Color(0xFF071A10), Color(0xFFF1FAF3), Color(0xFF8FB19B), Color(0xFF7CF29A), listOf(Color(0xFF0B2016), Color(0xFF8CF59C), Color(0xFFF6E04D), Color(0xFFEAF5EC))),
    "retro" to Skin("Retro 90", "Papel de periódico y tinta.", pal(0xFFE4E0D2, 0xFFF2EFE5, 0xFFDAD5C3, 0xFF16223E, 0xFF59627A, 0xFFB8B29C, 0xFFC8322D, 0xFFA8231F, 0xFFC8322D, 0xFFFFFFFF, 0xFFD9A21B, 0xFF1F7A4D, 0xFFB3261E, 0xF2F2EFE5, 0xFF16223E, 0xFFF2EFE5, 0x8C16223E, false),
        listOf(Color(0xFFD6392F), Color(0xFFB52A22)), Color(0xFF16223E), Color(0xFFF2EFE5), Color(0xFFB7BED0), Color(0xFF2B6CB0), listOf(Color(0xFFF2EFE5), Color(0xFFD6392F), Color(0xFF16223E), Color(0xFF16223E))),
    "neon" to Skin("Neón arcade", "Luces de sala recreativa.", pal(0xFF06020F, 0xFF110726, 0xFF1B0F3A, 0xFFF5EDFF, 0xFFA38FCB, 0xFF3B2178, 0xFF00F0FF, 0xFF00F0FF, 0xFFFF2E93, 0xFFFFFFFF, 0xFFFFE600, 0xFF2BFF88, 0xFFFF4D8D, 0xE60C051E, 0x5900F0FF, 0xFF1B0F3A, 0xC703000A, true),
        listOf(Color(0xFFFF2E93), Color(0xFF8A5CFF), Color(0xFF00F0FF)), Color(0xFF09031A), Color(0xFFF5EDFF), Color(0xFFA38FCB), Color(0xFF00F0FF), listOf(Color(0xFF110726), Color(0xFFFF2E93), Color(0xFF00F0FF), Color(0xFFF5EDFF))),
    "copa" to Skin("Copa", "Granate y oro de final.", pal(0xFF170509, 0xFF260A11, 0xFF37111B, 0xFFF8EEDC, 0xFFC4A78C, 0xFF5B2432, 0xFFE2B84D, 0xFFE2B84D, 0xFFE4564F, 0xFFFFFFFF, 0xFFE2B84D, 0xFF79D6A0, 0xFFF2756D, 0xEB22080F, 0x52E2B84D, 0xFF321019, 0xC70E0206, true),
        listOf(Color(0xFFB98A2A), Color(0xFFF4DC8C), Color(0xFFC79A35)), Color(0xFF210711), Color(0xFFF8EEDC), Color(0xFFC4A78C), Color(0xFFE2B84D), listOf(Color(0xFF260A11), Color(0xFFB98A2A), Color(0xFFF4DC8C), Color(0xFFF8EEDC))),
    "club" to Skin("Mi equipo", "Los colores y detalles de tu club.", null, emptyList(), Color(0xFF10131C), Color(0xFFF2F5FB), Color(0xFFB0B8C8), Color(0xFF22D3EE), emptyList()),
    "minimal" to Skin("Minimal", "Blanco, limpio y sin ruido.", pal(0xFFF6F7F9, 0xFFFFFFFF, 0xFFEEF0F4, 0xFF111827, 0xFF6B7280, 0xFFE3E6EC, 0xFF111827, 0xFF111827, 0xFFE11D48, 0xFFFFFFFF, 0xFFF59E0B, 0xFF059669, 0xFFDC2626, 0xF5FFFFFF, 0xFFE3E6EC, 0xFFFFFFFF, 0x73111827, false),
        listOf(Color(0xFF111827), Color(0xFF111827)), Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF6B7280), Color(0xFF2563EB), listOf(Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF111827), Color(0xFF111827))),
    "holo" to Skin("Holograma", "Pantalla táctica en azul.", pal(0xFF040B1C, 0xFF0A1730, 0xFF102244, 0xFFE6F3FF, 0xFF7F9CC4, 0xFF1B3560, 0xFF5CD3FF, 0xFF7CDBFF, 0xFF3D8BFF, 0xFFFFFFFF, 0xFFFFD35C, 0xFF3CF0A0, 0xFFFF6B7F, 0xE608142C, 0x525CD3FF, 0xFF0E1F3E, 0xC701050E, true),
        listOf(Color(0xFF3D8BFF), Color(0xFF5CD3FF)), Color(0xFF050E22), Color(0xFFE6F3FF), Color(0xFF7F9CC4), Color(0xFF5CD3FF), listOf(Color(0xFF0A1730), Color(0xFF3D8BFF), Color(0xFF5CD3FF), Color(0xFFE6F3FF))),
    "invierno" to Skin("Invierno", "Nieve, hielo y rojo navideño.", pal(0xFF07111F, 0xFF0E1C30, 0xFF162A45, 0xFFF1F7FF, 0xFF94A9C4, 0xFF24405F, 0xFF9ED8FF, 0xFF9ED8FF, 0xFFE23A4E, 0xFFFFFFFF, 0xFFFFD36B, 0xFF4BE39A, 0xFFFF7A86, 0xE60C1A2E, 0x4D9ED8FF, 0xFF12233B, 0xC7030810, true),
        listOf(Color(0xFFE23A4E), Color(0xFFFF8A8A), Color(0xFF9ED8FF)), Color(0xFF0A1626), Color(0xFFF1F7FF), Color(0xFF94A9C4), Color(0xFF9ED8FF), listOf(Color(0xFF0E1C30), Color(0xFFE23A4E), Color(0xFF9ED8FF), Color(0xFFF1F7FF)))
)
/** Campos (data-pitch de la web): "auto" = el del tema; Helios lleva el clásico de siempre. */
val PITCHES: LinkedHashMap<String, String> = linkedMapOf("auto" to "Según el tema", "clasico" to "Clásico", "sol" to "Sol de Helios", "estadio" to "Noche de estadio", "tiza" to "Pizarra", "neon" to "Neón",
    "copa" to "Copa dorada", "club" to "Mi equipo", "plano" to "Plano", "holo" to "Holograma", "invierno" to "Invierno",
    "rombos" to "Corte en rombos", "atardecer" to "Atardecer", "lluvia" to "Bajo la lluvia", "galaxia" to "Galaxia", "gala" to "Gala negro y oro", "playa" to "Fútbol playa", "pixel" to "Píxel retro",
    "roja" to "La Roja ★★", "punk" to "Punk", "cuantico" to "Cuántico")
val PK_SKIN = mapOf("helios" to "clasico", "estadio" to "estadio", "retro" to "tiza", "neon" to "neon", "copa" to "copa", "club" to "club", "minimal" to "plano", "holo" to "holo", "invierno" to "invierno")
fun pitchKey(): String {
    val ek = if (Th.skin == "club" && Th.club == null) "helios" else Th.skin
    var k = if (Th.pitch == "auto") PK_SKIN[ek] ?: "clasico" else Th.pitch
    if (k == "club" && Th.club == null) k = "clasico"
    return k
}
object Th {
    var mode by mutableStateOf("dark")
    var skin by mutableStateOf("helios")
    var club by mutableStateOf<Skin?>(null)
    var pitch by mutableStateOf("auto")
}
/** Tema activo: "club" solo si hay equipo favorito (clubSync de la web). */
val SK: Skin get() = if (Th.skin == "club") (Th.club ?: SKINS["helios"]!!) else SKINS[Th.skin] ?: SKINS["helios"]!!
val C: Pal get() = SK.pal ?: (if (Th.mode == "light") LIGHT else DARK)

private fun mixC(a: Color, b: Color, t: Float) = Color(a.red * t + b.red * (1 - t), a.green * t + b.green * (1 - t), a.blue * t + b.blue * (1 - t))
private fun lumF(v: Float): Float = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
private fun lumC(c: Color): Float = 0.2126f * lumF(c.red) + 0.7152f * lumF(c.green) + 0.0722f * lumF(c.blue)
/** clubPal + clubCss de la web: paleta a partir de los colores del equipo favorito. */
fun clubSkin(c1: Color, c2: Color, name: String): Skin {
    var pr = c1; var se = c2
    if (lumC(c1) > 0.6f && lumC(c2) <= 0.6f) { pr = c2; se = c1 }
    fun up(c: Color) = if (lumC(c) < 0.14f) mixC(Color.White, c, 0.38f) else c
    pr = up(pr); se = up(se)
    if (Math.abs(pr.red - se.red) + Math.abs(pr.green - se.green) + Math.abs(pr.blue - se.blue) < 60f / 255f) se = mixC(Color.White, pr, 0.7f)
    val D = Color(4, 6, 12); val ai = if (lumC(pr) > 0.38f) Color(0xFF10131C) else Color.White
    val p = Pal(mixC(pr, D, 0.1f), mixC(pr, D, 0.17f), mixC(pr, D, 0.27f), Color(0xFFF2F5FB), mixC(pr, Color(170, 180, 200), 0.16f), mixC(pr, D, 0.42f),
        pr, mixC(pr, Color.White, 0.72f), pr, ai, se, Color(0xFF42F08C), Color(0xFFFF7A66), mixC(pr, D, 0.14f).copy(alpha = 0.92f), pr.copy(alpha = 0.35f), mixC(pr, D, 0.3f), Color(0xC702040A), true)
    val head = mixC(pr, D, 0.2f)
    return Skin("Mi equipo", name, p, listOf(pr, se), head, Color(0xFFF2F5FB), mixC(pr, Color(200, 208, 225), 0.2f), pr, listOf(mixC(pr, D, 0.22f), pr, se, Color(0xFFF2F5FB)))
}

// cabecera y colores ligados al tema
val Head: Color get() = SK.head
val HeadFg: Color get() = SK.headFg
val HeadMuted: Color get() = SK.headMuted
val Cyan: Color get() = SK.cyan
val PitchA: Color get() = KT.g1
val PitchB: Color get() = KT.g2
val PPor = Color(0xFFFBBF24)
val PDef = Color(0xFF2563EB)
val PMed = Color(0xFF047857)
val PDel = Color(0xFFE11D48)
val PEnt = Color(0xFF5B6475)
val SunBrush: Brush get() = if (Th.skin == "helios") Brush.linearGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFF9A1F), Color(0xFFFFD23F))) else Brush.linearGradient(SK.sun.ifEmpty { listOf(C.hot, C.accent) })
val PrimaryBrush: Brush get() = if (Th.skin == "helios") Brush.horizontalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFF8A1F))) else Brush.horizontalGradient(SK.sun.ifEmpty { listOf(C.hot, C.accent) })
val GoldBrush = Brush.horizontalGradient(listOf(Color(0xFFFFB224), Color(0xFFFFD23F)))
val TopBrush: Brush get() = if (Th.skin == "helios" || (Th.skin == "club" && Th.club == null)) Brush.linearGradient(listOf(Color(0xFF091033), Color(0xFF141C5C), Color(0xFF2B1259))) else KT.head ?: Brush.verticalGradient(listOf(SK.head, SK.head))
val HeroBrush = Brush.linearGradient(listOf(Color(0xFF101A4E), Color(0xFF4A1E7A)))
val BalBrush: Brush get() = KT.bal
/** Texto sobre el degradado --sun (botones pulsados): --k-ink del tema. */
val SunInk: Color get() = KT.ink

// compatibilidad con código antiguo
val Bg get() = C.bg
val Surface1 get() = C.surface
val Surface2 get() = C.surface2
val Line get() = C.line
val Muted get() = C.muted
val Fg get() = C.fg
val Accent get() = C.accent
val Hot get() = C.hot
val Bad get() = C.bad
val Gold = Color(0xFFFFD23F)
val GreenOk get() = C.good

private val DisplayHelios = FontFamily(
    Font(R.font.cond_700_italic, FontWeight.Bold, FontStyle.Italic),
    Font(R.font.cond_800_italic, FontWeight.ExtraBold, FontStyle.Italic),
    Font(R.font.cond_700_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.cond_700_italic, FontWeight.SemiBold, FontStyle.Italic),
    Font(R.font.cond_600, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.cond_700, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.cond_700, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.cond_800, FontWeight.ExtraBold, FontStyle.Normal)
)
private val DisplayPlayfair = FontFamily(
    Font(R.font.serif_700, FontWeight.Normal), Font(R.font.serif_700, FontWeight.SemiBold), Font(R.font.serif_700, FontWeight.Bold), Font(R.font.serif_900, FontWeight.ExtraBold), Font(R.font.serif_900, FontWeight.Black),
    Font(R.font.serif_700, FontWeight.Normal, FontStyle.Italic), Font(R.font.serif_700, FontWeight.SemiBold, FontStyle.Italic), Font(R.font.serif_700, FontWeight.Bold, FontStyle.Italic), Font(R.font.serif_900, FontWeight.ExtraBold, FontStyle.Italic))
private val DisplayPlayfairIt = FontFamily(
    Font(R.font.serif_700, FontWeight.Normal), Font(R.font.serif_700, FontWeight.SemiBold), Font(R.font.serif_700, FontWeight.Bold), Font(R.font.serif_900, FontWeight.ExtraBold), Font(R.font.serif_900, FontWeight.Black),
    Font(R.font.serif_700_italic, FontWeight.Normal, FontStyle.Italic), Font(R.font.serif_700_italic, FontWeight.SemiBold, FontStyle.Italic), Font(R.font.serif_700_italic, FontWeight.Bold, FontStyle.Italic), Font(R.font.serif_700_italic, FontWeight.ExtraBold, FontStyle.Italic))
private val DisplayOrbitron = FontFamily(
    Font(R.font.orb_700, FontWeight.Normal), Font(R.font.orb_700, FontWeight.SemiBold), Font(R.font.orb_700, FontWeight.Bold), Font(R.font.orb_900, FontWeight.ExtraBold),
    Font(R.font.orb_700, FontWeight.Normal, FontStyle.Italic), Font(R.font.orb_700, FontWeight.SemiBold, FontStyle.Italic), Font(R.font.orb_700, FontWeight.Bold, FontStyle.Italic), Font(R.font.orb_900, FontWeight.ExtraBold, FontStyle.Italic))
private val DisplayBarlow = FontFamily(
    Font(R.font.body_600, FontWeight.Normal), Font(R.font.body_600, FontWeight.SemiBold), Font(R.font.body_700, FontWeight.Bold), Font(R.font.body_800, FontWeight.ExtraBold),
    Font(R.font.body_600, FontWeight.Normal, FontStyle.Italic), Font(R.font.body_600, FontWeight.SemiBold, FontStyle.Italic), Font(R.font.body_700, FontWeight.Bold, FontStyle.Italic), Font(R.font.body_800, FontWeight.ExtraBold, FontStyle.Italic))
/** --font-display del tema activo (en Retro/Neón/Minimal la cursiva se queda recta, como --k-ital:normal). */
/** Barlow Condensed recta (Holograma: --k-ital normal). */
private val DisplayCondUp = FontFamily(
    Font(R.font.cond_600, FontWeight.SemiBold), Font(R.font.cond_700, FontWeight.Bold), Font(R.font.cond_700, FontWeight.Normal), Font(R.font.cond_800, FontWeight.ExtraBold),
    Font(R.font.cond_600, FontWeight.SemiBold, FontStyle.Italic), Font(R.font.cond_700, FontWeight.Bold, FontStyle.Italic), Font(R.font.cond_700, FontWeight.Normal, FontStyle.Italic), Font(R.font.cond_800, FontWeight.ExtraBold, FontStyle.Italic))
val Display: FontFamily get() = when (if (Th.skin == "club" && Th.club == null) "helios" else Th.skin) { "retro" -> DisplayPlayfair; "copa" -> DisplayPlayfairIt; "neon" -> DisplayOrbitron; "minimal" -> DisplayBarlow; "holo" -> DisplayCondUp; else -> DisplayHelios }
/** --k-case: mayúsculas en títulos (none en Retro, Copa y Minimal). */
val KUpper: Boolean get() = Th.skin !in listOf("retro", "copa", "minimal")
fun kCase(t: String): String = if (KUpper) t.uppercase() else t
/** Tamaños que la web reduce en los temas de letra ancha (neón) o seriada (retro, copa, minimal). */
fun kSize(base: Float, serif: Float, neon: Float): Float = when (Th.skin) { "neon" -> neon; "retro", "copa", "minimal" -> serif; else -> base }

/** Variables --k-* de cada tema de la web (cabecera, fondo, saldo, tinta, radios, carnet y césped). */
class Kit(val head: Brush?, val glows: List<Triple<Offset, Float, Color>>, val bal: Brush, val ink: Color, val rad: Float, val btn: Float, val navr: Float, val f1: Color?, val f2: Color?, val g1: Color, val g2: Color, val edge: Color? = null, val hard: Boolean = false, val stripes: List<Color>? = null, val ka: Color = Color(0xFF101A4E), val kb: Color = Color(0xFF4A1E7A))
private fun vg(vararg c: Long) = Brush.verticalGradient(c.map { Color(it) })
private val KITS = mapOf(
    "estadio" to Kit(vg(0xFF0B2A19, 0xFF06150D), listOf(Triple(Offset(.12f, -.08f), 1f, Color(0x2BFFFFDC)), Triple(Offset(.92f, -.08f), 1f, Color(0x1FFFFFDC))), vg(0xFFF6F0A8, 0xFFF6C945), Color(0xFF04230F), 16f, 12f, 22f, Color(0xFF3DF08A), Color(0xFF0E5A33), Color(0xFF14803F), Color(0xFF1A9A4D), ka = Color(0xFF0E3A22), kb = Color(0xFF06150D)),
    "retro" to Kit(vg(0xFF16223E, 0xFF16223E), emptyList(), vg(0xFFF5D56A, 0xFFE9B83A), Color.White, 6f, 6f, 8f, Color(0xFFD6392F), Color(0xFF2A3A66), Color(0xFF3D7A4A), Color(0xFF468553), Color(0xFF16223E), true, ka = Color(0xFF16223E), kb = Color(0xFF2A3A66)),
    "neon" to Kit(Brush.linearGradient(listOf(Color(0xFF09031A), Color(0xFF1A0838), Color(0xFF12063A))), listOf(Triple(Offset(1f, -.06f), 1f, Color(0x38FF2E93)), Triple(Offset(-.1f, .04f), 1f, Color(0x2B00F0FF))), vg(0xFF9DFBFF, 0xFF00F0FF), Color(0xFF0A0014), 14f, 10f, 22f, Color(0xFFFF2E93), Color(0xFF0B8FD6), Color(0xFF0C4F57), Color(0xFF0F626B), Color(0x6100F0FF), ka = Color(0xFF1B0838), kb = Color(0xFF3A0F5E)),
    "copa" to Kit(vg(0xFF2E0A16, 0xFF1B0610), listOf(Triple(Offset(.5f, -.1f), 1.1f, Color(0x33E2B84D))), vg(0xFFFBEBB2, 0xFFE2B84D), Color(0xFF241900), 14f, 10f, 18f, Color(0xFFE2B84D), Color(0xFF8A1633), Color(0xFF1D6A3E), Color(0xFF24794A), Color(0x61E2B84D), ka = Color(0xFF4A1020), kb = Color(0xFF210711)),
    "minimal" to Kit(vg(0xFFFFFFFF, 0xFFFFFFFF), emptyList(), vg(0xFF111827, 0xFF111827), Color.White, 12f, 10f, 18f, Color(0xFF6B7280), Color(0xFF111827), Color(0xFF3F8F5A), Color(0xFF479A62), Color(0xFFE3E6EC), ka = Color(0xFF111827), kb = Color(0xFF1F2937)),
    "holo" to Kit(vg(0xFF071634, 0xFF040B1C), listOf(Triple(Offset(.5f, -.1f), 1f, Color(0x403D8BFF))), vg(0xFFBDEFFF, 0xFF5CD3FF), Color(0xFF001522), 10f, 8f, 18f, Color(0xFF5CD3FF), Color(0xFF3D3BFF), Color(0xFF0A2048), Color(0xFF0C2654), Color(0x665CD3FF), ka = Color(0xFF0C2A55), kb = Color(0xFF071634)),
    "invierno" to Kit(vg(0xFF12233B, 0xFF0A1626), listOf(Triple(Offset(.15f, -.08f), 1f, Color(0x2E9ED8FF)), Triple(Offset(1f, .06f), .9f, Color(0x1FE23A4E))), vg(0xFFFFFFFF, 0xFFBFE6FF), Color(0xFF04121F), 16f, 12f, 22f, Color(0xFFE23A4E), Color(0xFF9ED8FF), Color(0xFF2E7D54), Color(0xFF358C5E), Color(0x599ED8FF), ka = Color(0xFF183252), kb = Color(0xFF0A1626))
)
private val KIT_HELIOS = Kit(null, emptyList(), Brush.verticalGradient(listOf(Color(0xFFFFF0A8), Color(0xFFFFB224))), Color(0xFF26060B), 20f, 14f, 26f, null, null, Color(0xFF16874A), Color(0xFF1A9654))
val KT: Kit get() {
    val k = if (Th.skin == "club" && Th.club == null) "helios" else Th.skin
    if (k == "club") {
        val pr = SK.sun[0]; val se = SK.sun[1]; val D = Color(4, 6, 12)
        val ink = if (lumC(mixC(pr, se, .5f)) > .38f) Color(0xFF10131C) else Color.White
        return Kit(null, listOf(Triple(Offset(.12f, -.08f), 1f, pr.copy(alpha = .24f)), Triple(Offset(1f, .08f), .9f, se.copy(alpha = .12f))),
            Brush.verticalGradient(listOf(Color.White, mixC(se, Color.White, .75f))), ink, 14f, 12f, 24f, pr, se, Color(0xFF1D7A43), Color(0xFF23904F), mixC(pr, D, .5f), stripes = listOf(pr, se), ka = mixC(pr, D, .3f), kb = mixC(pr, D, .12f))
    }
    return KITS[k] ?: KIT_HELIOS
}
val Body = FontFamily(
    Font(R.font.body_400, FontWeight.Normal),
    Font(R.font.body_500, FontWeight.Medium),
    Font(R.font.body_600, FontWeight.SemiBold),
    Font(R.font.body_700, FontWeight.Bold),
    Font(R.font.body_800, FontWeight.ExtraBold)
)

@Composable
fun HeliosTheme(content: @Composable () -> Unit) { UiState.ver;
    val p = C
    MaterialTheme(
        colorScheme = if (p.dark) darkColorScheme(primary = p.hot, onPrimary = p.hotInk, background = p.bg, onBackground = p.fg, surface = p.surface, onSurface = p.fg, secondary = p.accent)
        else lightColorScheme(primary = p.hot, onPrimary = p.hotInk, background = p.bg, onBackground = p.fg, surface = p.surface, onSurface = p.fg, secondary = p.accent)
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides TextStyle(fontFamily = Body, color = p.fg, fontSize = 16.sp, letterSpacing = 0.sp, lineHeight = 1.3.em)) { content() }
    }
}

/** Ancho de pantalla en dp (= ancho CSS de la web en el móvil), para replicar sus @media (max-width). */
@androidx.compose.runtime.Composable
fun scrW(): Int = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
