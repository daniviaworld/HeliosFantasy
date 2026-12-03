package com.daniviaworld.helios

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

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
object Th { var mode by mutableStateOf("dark") }
val C: Pal get() = if (Th.mode == "light") LIGHT else DARK

// constantes que no cambian con el tema
val Head = Color(0xFF0A1030)
val HeadFg = Color(0xFFF3F6FF)
val HeadMuted = Color(0xFF97A6D6)
val Cyan = Color(0xFF22D3EE)
val PitchA = Color(0xFF16874A)
val PitchB = Color(0xFF1A9654)
val PPor = Color(0xFFFBBF24)
val PDef = Color(0xFF2563EB)
val PMed = Color(0xFF047857)
val PDel = Color(0xFFE11D48)
val PEnt = Color(0xFF5B6475)
val SunBrush = Brush.linearGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFF9A1F), Color(0xFFFFD23F)))
val PrimaryBrush = Brush.horizontalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFF8A1F)))
val GoldBrush = Brush.horizontalGradient(listOf(Color(0xFFFFB224), Color(0xFFFFD23F)))
val TopBrush = Brush.linearGradient(listOf(Color(0xFF091033), Color(0xFF141C5C), Color(0xFF2B1259)))
val HeroBrush = Brush.linearGradient(listOf(Color(0xFF101A4E), Color(0xFF4A1E7A)))
val BalBrush = Brush.verticalGradient(listOf(Color(0xFFFFF0A8), Color(0xFFFFB224)))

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

val Display = FontFamily(
    Font(R.font.cond_700_italic, FontWeight.Bold, FontStyle.Italic),
    Font(R.font.cond_800_italic, FontWeight.ExtraBold, FontStyle.Italic),
    Font(R.font.cond_700_italic, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.cond_800_italic, FontWeight.SemiBold, FontStyle.Normal)
)
val Body = FontFamily(
    Font(R.font.body_400, FontWeight.Normal),
    Font(R.font.body_500, FontWeight.Medium),
    Font(R.font.body_600, FontWeight.SemiBold),
    Font(R.font.body_700, FontWeight.Bold)
)

@Composable
fun HeliosTheme(content: @Composable () -> Unit) {
    val p = C
    MaterialTheme(
        colorScheme = if (p.dark) darkColorScheme(primary = p.hot, onPrimary = p.hotInk, background = p.bg, onBackground = p.fg, surface = p.surface, onSurface = p.fg, secondary = p.accent)
        else lightColorScheme(primary = p.hot, onPrimary = p.hotInk, background = p.bg, onBackground = p.fg, surface = p.surface, onSurface = p.fg, secondary = p.accent)
    ) {
        ProvideTextStyle(TextStyle(fontFamily = Body, color = p.fg)) { content() }
    }
}
