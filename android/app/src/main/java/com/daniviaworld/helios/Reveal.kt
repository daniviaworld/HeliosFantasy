package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Presentación del equipo (showReveal de la web): solo la primera vez que un mánager recibe su plantilla
 * al crear o unirse a una liga (en este dispositivo). El campo se llena carta a carta, del portero a los delanteros,
 * después el banquillo, el entrenador y el botón «¡A jugar!».
 */
object Reveal {
    var on by mutableStateOf(false)
    var n by mutableIntStateOf(0)
    var all by mutableStateOf(false)
    private fun key(lid: String) = "helios.reveal." + (S.user?.uid ?: "") + "." + lid
    fun mark(lid: String) = Prefs.set(key(lid), "1")
    fun maybe(lid: String) {
        val k = key(lid)
        if (Prefs.get(k) != "1" || S.lg.id != lid || S.squad.size < 11) return
        Prefs.remove(k); show()
    }
    fun show() { all = !Fx.on; n++; on = true }
}

private const val R_START = 500L
private const val R_STEP = 380L
private const val R_DUR = 620L

@Composable
fun RevealHost() {
    if (!Reveal.on) return
    UiState.ver
    val n = Reveal.n
    var t by remember(n) { mutableLongStateOf(0L) }
    LaunchedEffect(n) {
        val s = withFrameMillis { it }
        while (Reveal.on && !Reveal.all && t < 20000) withFrameMillis { t = it - s }
    }
    val tt = if (Reveal.all) Long.MAX_VALUE / 4 else t
    // orden de aparición: portero, defensas, centrocampistas, delanteros
    val delay = HashMap<Int, Long>(); var k = 0
    for (pos in listOf("POR", "DEF", "MED", "DEL")) for (id in S.lineup[pos]!!) if (id != null) delay[id] = R_START + (k++) * R_STEP
    var late = R_START + k * R_STEP + 200
    val bench = benchList(); val co = S.coach?.takeIf { it < P.size }
    val benchAt = late; late += 300 + bench.size * 120L
    val coachAt = late; late += 500
    val endAt = late
    val sc = rememberScrollState()
    Box(Modifier.fillMaxSize()
        .background(Color(0xFF030618)).background(Brush.radialGradient(0f to Color(0xFF28399E), .6f to Color(0xFF030618), 1f to Color(0xFF030618), radius = 1600f))
        .clickable(remember { MutableInteractionSource() }, null) { }) {
        Column(Modifier.fillMaxSize().verticalScroll(sc).statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(S.lg.name.ifEmpty { "Tu liga" }.uppercase(), color = Color(0xFFFFD23F), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.5.sp, modifier = Modifier.padding(top = 4.dp))
            Text("ESTE ES TU EQUIPO", color = Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Black, fontSize = 32.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color(0x59FFD23F), blurRadius = 18f)), modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            Pitch(Modifier.fillMaxWidth()) {
                for (pos in listOf("DEL", "MED", "DEF", "POR")) PitchRow {
                    for (id in S.lineup[pos]!!) if (id != null) RvlCard(pos, id, tt, delay[id] ?: 0L)
                }
            }
            if (bench.isNotEmpty()) {
                RvlH("BANQUILLO", tt, benchAt)
                FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    bench.forEachIndexed { i, id -> RvlCard(P[id].p, id, tt, benchAt + 150 + i * 120L) }
                }
            }
            if (co != null) {
                RvlH("ENTRENADOR", tt, coachAt)
                Box(Modifier.padding(top = 10.dp)) { RvlCard("ENT", co, tt, coachAt + 150) }
            }
            val total = S.squad.sumOf { VAL.getOrElse(it) { 0.0 } }
            val fa = rvlUp(tt, endAt)
            Text(S.squad.size.toString() + " jugadores · valor del equipo " + fmt(total), color = Color.White.copy(alpha = .85f), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp).graphicsLayer { alpha = fa; translationY = (1 - fa) * 14.dp.toPx() })
            val fb = rvlUp(tt, endAt + 150)
            Box(Modifier.padding(top = 16.dp).graphicsLayer { alpha = fb; translationY = (1 - fb) * 14.dp.toPx() }) {
                Btn("¡A jugar!", "primary") { Reveal.on = false }
            }
            Spacer(Modifier.height(24.dp))
        }
        if (!Reveal.all && t < endAt + 700) Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) { Btn("Ver todo", "ghost", sm = true) { Reveal.all = true } }
    }
}

private fun rvlUp(t: Long, at: Long): Float { val x = ((t - at).toFloat() / 500f).coerceIn(0f, 1f); return 1f - (1f - x) * (1f - x) }

@Composable
private fun RvlH(s: String, t: Long, at: Long) {
    val f = rvlUp(t, at)
    Text(s, color = Color.White.copy(alpha = .75f), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 16.dp).graphicsLayer { alpha = f; translationY = (1 - f) * 14.dp.toPx() })
}

/** Carta que entra girando y creciendo (rvlIn de la web: cubic-bezier(.2,.9,.3,1.25), 0,62 s). */
@Composable
private fun RvlCard(pos: String, id: Int, t: Long, at: Long) {
    val x = ((t - at).toFloat() / R_DUR).coerceIn(0f, 1f)
    // curva con un pequeño rebote al final
    val e = if (x >= 1f) 1f else { val u = 1f - x; 1f - u * u * u + 0.25f * kotlin.math.sin(x * Math.PI.toFloat()) * u }
    val a = (x / .55f).coerceIn(0f, 1f)
    Box(Modifier.graphicsLayer {
        alpha = a
        translationY = (1f - e) * 46.dp.toPx()
        val s = .35f + .65f * e; scaleX = s; scaleY = s
        rotationY = (1f - e) * 110f
        cameraDistance = 12f * density
    }) { Slot(pos, id, showRival = false) }
}
