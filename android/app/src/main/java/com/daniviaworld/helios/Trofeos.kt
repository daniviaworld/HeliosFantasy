package com.daniviaworld.helios

import android.graphics.Picture
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/* ---------- Sala de trofeos (troOpen / troHtml / troZoom de la web, mismo diseño y mismos tiempos) ---------- */

private val TrGold = Color(0xFFFFD23F)
private val TrGoldL = Color(0xFFFFE27A)
private val TrInk = Color(0xFF241900)
private val TrLav = Color(0xFFC9B8FF)

/** Medalla dorada (conseguido) o de acero (bloqueado): radial-gradient(circle at 35% 30%, ...). */
private fun medBrush(on: Boolean, d: Float): Brush = if (on)
    Brush.radialGradient(0f to Color(0xFFFFF4C6), .4f to Color(0xFFF5C02E), .75f to Color(0xFFB97B0B), 1f to Color(0xFFF8D868), center = Offset(d * .35f, d * .30f), radius = d * .9f)
else Brush.radialGradient(0f to Color(0xFF4A5578), .6f to Color(0xFF262D48), 1f to Color(0xFF151A30), center = Offset(d * .35f, d * .30f), radius = d * .9f)

/** Progreso 0..1 de una animación que empieza en [start] ms y dura [dur] ms. */
private fun pr(t: Long, start: Int, dur: Int) = ((t - start).toFloat() / dur).coerceIn(0f, 1f)
/** cubic-bezier(.2,1.4,.4,1) y similares: la entrada con rebote de la web. */
private fun pop(x: Float) = cubicB(x, .2f, 1.4f, .4f, 1f)
private fun pop3(x: Float) = cubicB(x, .2f, 1.3f, .4f, 1f)

/** Reloj de la entrada: ms desde que se abrió la sala (con animaciones apagadas, ya terminada). */
@Composable
private fun introClock(key: Any): State<Long> {
    val t = remember(key) { mutableLongStateOf(if (Fx.on) 0L else 99_999L) }
    if (Fx.on) LaunchedEffect(key) {
        val s = withFrameMillis { it }
        while (t.longValue < 4200) withFrameMillis { t.longValue = it - s }
    }
    return t
}

/** Gris y oscurecido (filter: grayscale(1) brightness(.55)). */
private val DIM = ColorMatrix(floatArrayOf(
    .213f * .55f, .715f * .55f, .072f * .55f, 0f, 0f,
    .213f * .55f, .715f * .55f, .072f * .55f, 0f, 0f,
    .213f * .55f, .715f * .55f, .072f * .55f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f))
private fun Modifier.dim(on: Boolean): Modifier = if (!on) this else this.drawWithContent {
    val p = Paint().apply { colorFilter = ColorFilter.colorMatrix(DIM) }
    drawIntoCanvas { c -> c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), p); drawContent(); c.restore() }
}
/** Halo de luz alrededor de un círculo (box-shadow 0 0 Npx). */
private fun Modifier.glow(c: Color, r: Dp): Modifier = this.drawBehind {
    val rad = size.minDimension / 2; val ext = r.toPx()
    drawCircle(Brush.radialGradient(0f to c, (rad / (rad + ext)) to c, 1f to Color.Transparent, center = center, radius = rad + ext), rad + ext)
}
/** Resplandor suave alrededor de una caja redondeada (box-shadow 0 0 Npx), en capas. */
private fun Modifier.softGlow(c: Color, ext: Dp, rad: Dp): Modifier = this.drawBehind {
    val e = ext.toPx(); val n = 8
    for (k in n downTo 1) {
        val g = e * k / n
        drawRoundRect(c.copy(alpha = c.alpha / n * 1.6f), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(rad.toPx() + g))
    }
}
private val PedShape = GenericShape { s, _ -> moveTo(s.width * .14f, 0f); lineTo(s.width * .86f, 0f); lineTo(s.width, s.height); lineTo(0f, s.height); close() }

/** Botón de la sala de trofeos en Mi perfil y en el perfil de cada rival (medShelf de la web). */
@Composable
fun TroBtn(uid: String) { UiState.ver;
    val m = medOf(uid); val T = trophies(m); val won = T.count { it.ok }
    val rival = uid != S.user?.uid
    val sh = loopMs(4000)
    Box(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(22.dp))
        .drawBehind { drawRect(cssGrad(115.0, listOf(0f to Color(0xFFFFE27A), .38f to Color(0xFFF6C945), 1f to Color(0xFFFB9140)), size.width, size.height)) }
        .drawWithContent {
            drawContent()
            // brillo que cruza el botón (trbsh: quieto hasta el 55 %, cruza hasta el 85 %)
            val p = sh.value / 4000f
            if (Fx.on && p > .55f && p < .85f) {
                val x = -1.2f + 2.4f * easeInOutF((p - .55f) / .3f)
                translate(left = x * size.width) {
                    drawRect(cssGrad(105.0, listOf(.35f to Color.Transparent, .5f to Color.White.copy(alpha = .65f), .65f to Color.Transparent), size.width, size.height))
                }
            }
        }
        .clickable { Ui.troZ = null; Ui.troU = uid }) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(58.dp).border(3.dp, Color.White.copy(alpha = .55f), CircleShape).padding(1.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF3A2A8A), Color(0xFF121A52)), center = Offset(58f * .35f * 2.75f, 58f * .3f * 2.75f), radius = 58f * 2.75f * .7f)), contentAlignment = Alignment.Center) { Text("🏆", fontSize = 32.sp) }
            Column(Modifier.weight(1f)) {
                Text((if (rival) "Sus logros" else "Tus logros").uppercase(), color = TrInk.copy(alpha = .72f), fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.76.sp)
                Text("SALA DE TROFEOS", color = TrInk, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 27.sp, lineHeight = 27.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 1, softWrap = false)
                Text("$won/${T.size} logros · 🥇${m.g} 🥈${m.s} 🥉${m.b}", color = TrInk.copy(alpha = .85f), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
            }
            Box(Modifier.size(34.dp).clip(CircleShape).background(TrInk.copy(alpha = .14f)), contentAlignment = Alignment.Center) { Text("›", color = TrInk, fontSize = 26.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

private class TroWho(val n: String, val ph: String)
private fun troWho(uid: String): TroWho {
    val u = S.user
    if (u != null && uid == u.uid) return TroWho(u.name.ifEmpty { "Tú" }, S.ph)
    val r = S.rv.firstOrNull { it.uid == uid } ?: return TroWho("Mánager", "")
    return TroWho(r.n, r.ph)
}

@Composable
fun TroHost() {
    val uid = Ui.troU ?: return
    UiState.ver
    BackHandler { if (Ui.troZ != null) Ui.troZ = null else { Ui.troU = null } }
    val m = medOf(uid); val T = trophies(m); val won = T.count { it.ok }; val w = troWho(uid)
    val clock = introClock(uid)
    val loop = loopMs(60_000)
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}.drawBehind {
        drawRect(Brush.radialGradient(0f to Color(0xFF3B2470), .45f to Color(0xFF170F3E), 1f to Color(0xFF070A22), center = Offset(size.width / 2, -size.height * .1f), radius = max(size.width * 1.2f, size.height * .8f)))
    }) {
        // focos que se balancean y polvo dorado que sube
        Canvas(Modifier.fillMaxSize()) { roomFx(clock.value, loop.value) }
        val t = clock.value
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                // cabecera: cerrar y de quién es la sala
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).border(1.dp, Color.White.copy(alpha = .25f), CircleShape).clickable { Ui.troU = null; Ui.troZ = null }, contentAlignment = Alignment.Center) {
                        Text("×", color = Color.White, fontSize = 28.sp, lineHeight = 28.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.border(2.dp, TrGold, CircleShape).padding(2.dp)) { Mav(w.n, w.ph, 34.dp) }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 200.dp)) {
                            Text(w.n, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(S.lg.name, color = Color.White.copy(alpha = .65f), fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                // título dorado y anillo de logros
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val ps = pr(t, 1250, 600)
                        Text("HELIOS FANTASY", color = TrLav, fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.6.sp,
                            modifier = Modifier.graphicsLayer { alpha = ps; translationY = 10.dp.toPx() * (1 - ps) })
                        val pt = pr(t, 1150, 800); val e = pop(pt)
                        GoldTitle("SALA DE\nTROFEOS", 52, loop, Modifier.padding(top = 6.dp).graphicsLayer {
                            alpha = e.coerceIn(0f, 1f); translationY = 24.dp.toPx() * (1 - e); val sc = .85f + .15f * e; scaleX = sc; scaleY = sc
                            transformOrigin = TransformOrigin(0f, .5f)
                        })
                    }
                    Ring(won, T.size, t)
                }
                // podio de medallas
                Row(Modifier.fillMaxWidth().padding(top = 58.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Step("🥈", m.s, "Plata", 122, 1450, Color(0x52DCE4F5), Color(0x247D88A6), Color(0x66DCE4F5), false, t, loop, Modifier.weight(1f))
                    Step("🥇", m.g, "Oro", 150, 1550, Color(0x6BFFD23F), Color(0x2EB97B0B), Color(0x8CFFE27A), true, t, loop, Modifier.weight(1.1f))
                    Step("🥉", m.b, "Bronce", 106, 1650, Color(0x57E3AB80), Color(0x297A4524), Color(0x73E3AB80), false, t, loop, Modifier.weight(1f))
                }
                val tot = m.g + m.s + m.b
                Text(if (tot > 0) buildAnnotatedString { append("Medallas del podio de cada jornada · mejor jornada: "); withStyle(SpanStyle(color = TrGoldL, fontWeight = FontWeight.Bold)) { append(m.best.toString() + " pts") } }
                    else buildAnnotatedString { append("Las medallas se ganan con el podio de cada jornada") },
                    color = Color.White.copy(alpha = .7f), fontSize = 13.sp, lineHeight = 17.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                // vitrina de logros
                Row(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.size(38.dp, 2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, TrGold))))
                    Text("VITRINA DE LOGROS", color = Color(0xFFE9DEFF), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 22.sp, lineHeight = 22.sp, letterSpacing = .88.sp, modifier = Modifier.padding(horizontal = 10.dp))
                    Box(Modifier.size(38.dp, 2.dp).background(Brush.horizontalGradient(listOf(TrGold, Color.Transparent))))
                }
                for ((ri, row) in T.chunked(2).withIndex()) Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((j, tr) in row.withIndex()) Case(tr, ri * 2 + j, t, loop, Modifier.weight(1f).fillMaxHeight())
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Text("Toca un trofeo para verlo de cerca", color = Color.White.copy(alpha = .5f), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
        // entrada: sello dorado, puertas que se abren y destello
        if (t < 1900) Intro(t)
        Ui.troZ?.let { i -> T.getOrNull(i)?.let { Zoom(it, w, loop) } }
    }
}

/** Texto dorado con el reflejo que se desplaza (trgold): degradado de 2,5 veces el ancho, background-position de 100 % a -150 % en 5 s. */
@Composable
private fun GoldTitle(s: String, size: Int, loop: State<Long>, modifier: Modifier) {
    var W by remember { mutableStateOf(0f) }
    val p = if (Fx.on) (loop.value % 5000) / 5000f else 0f // solo se recompone este texto
    val bw = W * 2.5f; val start = -1.5f * W + 3.75f * W * p
    val st = arrayOf(0f to Color(0xFFB97B0B), .2f to Color(0xFFFFE27A), .3f to Color(0xFFFFF8DA), .42f to Color(0xFFF5C02E), .6f to Color(0xFFB97B0B), .8f to Color(0xFFFFE27A), 1f to Color(0xFFC98B12))
    val br = if (W > 0f) Brush.linearGradient(*st, start = Offset(start, 0f), end = Offset(start + bw, 40f), tileMode = androidx.compose.ui.graphics.TileMode.Clamp) else Brush.linearGradient(st.map { it.second })
    Text(s, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = size.sp, lineHeight = (size * .92f).sp, letterSpacing = (size * .01f).sp,
        style = androidx.compose.ui.text.TextStyle(brush = br, shadow = androidx.compose.ui.graphics.Shadow(Color(0x59FFAA28), Offset(0f, 8f), 28f)),
        modifier = modifier.onSizeChanged { W = it.width.toFloat() })
}

@Composable
private fun Ring(won: Int, n: Int, t: Long) {
    val pp = pop(pr(t, 1350, 600))
    val prog = cubicB(pr(t, 1500, 1300), .3f, .9f, .3f, 1f)
    val step = max(70, 900 / max(1, won))
    val shown = if (!Fx.on || won == 0) won else ((t - 1500) / step).toInt().coerceIn(0, won)
    Box(Modifier.size(104.dp).graphicsLayer { alpha = pp.coerceIn(0f, 1f); val s = .5f + .5f * pp; scaleX = s; scaleY = s }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 80f; val r = 34f * k; val sw = 7f * k
            val tl = Offset(center.x - r, center.y - r); val sz = Size(r * 2, r * 2)
            drawCircle(Color.White.copy(alpha = .12f), r, style = Stroke(sw))
            val sweep = 360f * won / n * prog
            if (sweep > 0f) {
                val br = Brush.linearGradient(0f to Color(0xFFFFF0A8), .5f to TrGold, 1f to Color(0xFFFF8A3D), start = Offset(0f, 0f), end = Offset(size.width, size.height))
                drawArc(Color(0x55FFC83C), -90f, sweep, false, tl, sz, style = Stroke(sw * 2.2f, cap = StrokeCap.Round))
                drawArc(br, -90f, sweep, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        Text(shown.toString(), color = TrGoldL, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 38.sp, lineHeight = 38.sp, modifier = Modifier.offset(y = (-6).dp))
        Text("de $n", color = Color.White.copy(alpha = .7f), fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}

@Composable
private fun Step(e: String, n: Int, l: String, h: Int, at: Int, c1: Color, c2: Color, bd: Color, gold: Boolean, t: Long, loop: State<Long>, modifier: Modifier) {
    val p = pop3(pr(t, at, 700))
    Box(modifier.height(h.dp + (if (gold) 36.dp else 30.dp)), contentAlignment = Alignment.BottomCenter) {
        val sh = RoundedCornerShape(16.dp, 16.dp, 6.dp, 6.dp)
        Box(Modifier.fillMaxWidth().height(h.dp).graphicsLayer { alpha = p.coerceIn(0f, 1f); scaleY = .2f + .8f * p; transformOrigin = TransformOrigin(.5f, 1f) }
            .let { if (gold) it.softGlow(Color(0x40FFC83C), 22.dp, 16.dp) else it }
            .clip(sh).background(Brush.verticalGradient(listOf(c1, c2))).border(1.dp, bd, sh), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.padding(top = 34.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(n.toString(), color = Color.White.copy(alpha = if (n > 0) 1f else .5f), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 34.sp, lineHeight = 34.sp)
                Text(l.uppercase(), color = Color.White.copy(alpha = .75f), fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.54.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        val cs = if (gold) 70.dp else 60.dp
        Box(Modifier.align(Alignment.TopCenter).offset(y = 0.dp).graphicsLayer {
            alpha = p.coerceIn(0f, 1f) * (if (n > 0) 1f else .55f)
            translationY = (if (gold) 36.dp else 30.dp).toPx() * 0f + (h.dp.toPx()) * (1f - p) * .8f + bob(loop.value, 3000, 0) * 5.dp.toPx()
        }.let { if (gold) it.glow(Color(0x99FFD23F), 13.dp) else it }.size(cs).clip(CircleShape).background(Color(0xD90A0E2C))
            .border(2.dp, if (gold) TrGold else Color.White.copy(alpha = .18f), CircleShape).dim(n == 0), contentAlignment = Alignment.Center) {
            Text(e, fontSize = if (gold) 40.sp else 34.sp)
        }
    }
}

/** Balanceo arriba/abajo (trbob): devuelve -1..0 (multiplicar por la altura). */
private fun bob(ms: Long, period: Int, shift: Int): Float {
    if (!Fx.on) return 0f
    val p = (((ms + shift) % period + period) % period) / period.toFloat()
    return -(.5f - .5f * cos(2 * PI * p).toFloat())
}

@Composable
private fun Case(tr: Tro, i: Int, t: Long, loop: State<Long>, modifier: Modifier) {
    val p = pop3(pr(t, 1750 + i * 70, 550))
    val sh = RoundedCornerShape(20.dp)
    Column(modifier.graphicsLayer { alpha = p.coerceIn(0f, 1f); translationY = 26.dp.toPx() * (1 - p); val s = .85f + .15f * p; scaleX = s; scaleY = s }
        .clip(sh).drawBehind {
            drawRect(if (tr.ok) Color(0xFF141443) else Color(0xFF0E1238))
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (tr.ok) .08f else .07f), Color.White.copy(alpha = .02f))))
            if (tr.ok) drawRect(Brush.radialGradient(listOf(Color(0x47FFD23F), Color.Transparent), center = Offset(size.width / 2, 0f), radius = size.width * .8f))
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .8f to Color.Transparent, 1f to Color(0x59000000)))
        }
        .drawWithContent {
            drawContent()
            // reflejo del cristal que cruza las vitrinas con trofeo (trglass)
            if (tr.ok && Fx.on && t > 2600 + i * 400) {
                val ph = (((loop.value - 2600 - i * 400) % 5000 + 5000) % 5000) / 5000f
                if (ph > .6f && ph < .85f) translate(left = (-1.3f + 2.6f * easeInOutF((ph - .6f) / .25f)) * size.width) {
                    drawRect(cssGrad(115.0, listOf(.3f to Color.Transparent, .45f to Color.White.copy(alpha = .16f), .55f to Color.Transparent), size.width, size.height))
                }
            }
        }
        .border(1.dp, if (tr.ok) Color(0x8CFFD23F) else Color.White.copy(alpha = .12f), sh)
        .clickable { Ui.troZ = i }.padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Medal(tr, 76.dp, 38, Modifier.graphicsLayer { if (tr.ok) translationY = bob(loop.value, 3200, i * 300) * 5.dp.toPx() })
        Box(Modifier.padding(top = 6.dp).size(74.dp, 14.dp).clip(PedShape).background(if (tr.ok) Brush.verticalGradient(listOf(TrGoldL, Color(0xFF8A5A08))) else Brush.verticalGradient(listOf(Color(0xFF3A4262), Color(0xFF1A1F3E)))))
        Text(tr.n.uppercase(), color = Color.White.copy(alpha = if (tr.ok) 1f else .6f), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 19.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        if (tr.ok) Text(if (tr.at != null) "Jornada " + tr.at else "¡Campeón!", color = TrInk, fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .66.sp,
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(999.dp)).background(Brush.horizontalGradient(listOf(TrGoldL, Color(0xFFFFB224)))).padding(horizontal = 10.dp, vertical = 4.dp))
        else {
            Bar(tr, Modifier.padding(top = 9.dp).fillMaxWidth(.84f).height(6.dp))
            Text(tr.lab, color = Color.White.copy(alpha = .6f), fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun Bar(tr: Tro, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = .12f))) {
        val f = (tr.cur.toFloat() / tr.max).coerceIn(0f, 1f)
        if (f > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF7A8BFF), Color(0xFFB58CFF)))))
    }
}

@Composable
private fun Medal(tr: Tro, d: Dp, emoji: Int, modifier: Modifier) {
    Box(modifier.size(d + 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.let { if (tr.ok) it.glow(Color(0x8CFFC83C), (d.value / 3).dp) else it }.size(d + 6.dp).clip(CircleShape).background(if (tr.ok) TrGoldL else Color(0xFF3A4262)).padding(3.dp).clip(CircleShape)
            .drawBehind { drawRect(medBrush(tr.ok, size.width)); drawCircle(Color.White.copy(alpha = if (tr.ok) .45f else .12f), size.width / 2, style = Stroke(1.5.dp.toPx())) }, contentAlignment = Alignment.Center) {
            Text(tr.e, fontSize = emoji.sp, lineHeight = (emoji * 1.1f).sp, modifier = Modifier.dim(!tr.ok))
        }
        if (!tr.ok) {
            val ls = if (d > 100.dp) 38.dp else 26.dp
            Box(Modifier.align(Alignment.BottomEnd).size(ls).clip(CircleShape).background(Color(0xFF1B2150)).border(2.dp, Color(0xFF3A4262), CircleShape), contentAlignment = Alignment.Center) {
                Text("🔒", fontSize = if (d > 100.dp) 19.sp else 13.sp)
            }
        }
    }
}

/** Fondo de la sala: tres focos que se balancean (trspot) y polvo dorado que sube (trdust). */
private fun DrawScope.roomFx(t: Long, ms: Long) {
    val a0 = pr(t, 1200, 1000)
    if (a0 > 0f) {
        val w = 260.dp.toPx(); val top = -40.dp.toPx(); val h = size.height * 1.2f
        for ((cx, a, per) in listOf(Triple(-60.dp.toPx() + w / 2, -14f, 7000), Triple(size.width / 2, 4f, 9000), Triple(size.width + 60.dp.toPx() - w / 2, 14f, 8000))) {
            val ph = if (Fx.on) ((ms % (per * 2)).toFloat() / per) else .5f
            val k = easeInOutF(if (ph <= 1f) ph else 2f - ph)
            val deg = a - 7f + 14f * k
            rotate(deg, Offset(cx, top)) {
                val p = Path().apply { moveTo(cx - w * .06f, top); lineTo(cx + w * .06f, top); lineTo(cx + w / 2, top + h); lineTo(cx - w / 2, top + h); close() }
                drawPath(p, Brush.verticalGradient(0f to Color(0x38FFD678), .55f to Color(0x0DFFBE5A), .8f to Color.Transparent, startY = top, endY = top + h), alpha = a0)
            }
        }
    }
    if (!Fx.on) return
    for (i in 0 until 14) {
        val x = size.width * ((i * 37 + 11) % 100) / 100f
        val dur = (5 + (i * 7) % 6) * 1000f; val delay = (i * 13) % 9 * -700f; val s = (2 + i % 3).dp.toPx()
        val p = (((ms - delay) % dur) + dur) % dur / dur
        val al = if (p < .15f) .8f * p / .15f else .8f * (1f - (p - .15f) / .85f)
        val c = Offset(x + 20.dp.toPx() * p, size.height + 10.dp.toPx() - s / 2 - p * size.height * 1.05f)
        drawCircle(Color(0xFFFFD23F).copy(alpha = al * .35f), s * 2.2f, c)
        drawCircle(Color(0xFFFFE27A).copy(alpha = al), s / 2, c)
    }
}

/** Entrada: sello dorado (trseal), puertas que se abren (trdoorL/R) y destello (trflash). */
@Composable
private fun Intro(t: Long) {
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}) {
        Canvas(Modifier.fillMaxSize()) {
            val d = cubicB(pr(t, 750, 900), .7f, 0f, .2f, 1f)
            val dw = size.width * .505f
            for (left in listOf(true, false)) {
                val x0 = if (left) -dw * 1.02f * d else size.width - dw + dw * 1.02f * d
                translate(left = x0) {
                    val g = listOf(Color(0xFF120B33), Color(0xFF2A1660), Color(0xFF3A2380))
                    drawRect(if (left) Brush.horizontalGradient(0f to g[0], .85f to g[1], 1f to g[2], endX = dw) else Brush.horizontalGradient(0f to g[2], .15f to g[1], 1f to g[0], endX = dw), size = Size(dw, size.height))
                    val ew = 18.dp.toPx(); val ex = if (left) dw - ew else 0f
                    drawRect(Brush.horizontalGradient(if (left) listOf(Color.Transparent, Color(0x40FFD23F)) else listOf(Color(0x40FFD23F), Color.Transparent), startX = ex, endX = ex + ew), Offset(ex, 0f), Size(ew, size.height))
                    drawRect(TrGold, Offset(if (left) dw - 3.dp.toPx() else 0f, 0f), Size(3.dp.toPx(), size.height))
                    drawRoundRect(Color(0x47FFD23F), Offset(dw * .14f, size.height * .12f), Size(dw * .72f, size.height * .76f), CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
            }
            // destello radial
            val fp = pr(t, 800, 900); val fa = if (fp <= 0f) 0f else if (fp < .25f) fp / .25f else 1f - (fp - .25f) / .75f
            if (fa > 0f) drawRect(Brush.radialGradient(0f to Color(0xF2FFF0B4), .3f to Color(0x66FFC83C), .65f to Color.Transparent, center = center, radius = size.minDimension * .9f), alpha = fa)
        }
        // sello: aparece girando, late y estalla hacia fuera
        val sp = pr(t, 0, 1250)
        val keys = floatArrayOf(0f, .35f, .55f, .72f, 1f); val sc = floatArrayOf(0f, 1.08f, 1f, 1.15f, 2.6f); val rot = floatArrayOf(-120f, 0f, 0f, 0f, 0f); val al = floatArrayOf(0f, 1f, 1f, 1f, 0f)
        var k = 0; while (k < 3 && sp > keys[k + 1]) k++
        val f = cubicB(((sp - keys[k]) / (keys[k + 1] - keys[k])).coerceIn(0f, 1f), .3f, 1.4f, .5f, 1f)
        fun lp(a: FloatArray) = a[k] + (a[k + 1] - a[k]) * f
        if (sp < 1f) Box(Modifier.align(Alignment.Center).graphicsLayer { val s = lp(sc); scaleX = s; scaleY = s; rotationZ = lp(rot); alpha = lp(al).coerceIn(0f, 1f) }
            .glow(Color(0xCCFFC83C), 30.dp).size(132.dp).clip(CircleShape).background(TrGoldL).padding(5.dp).clip(CircleShape).drawBehind { drawRect(medBrush(true, size.width)) }, contentAlignment = Alignment.Center) {
            Text("🏆", fontSize = 70.sp, lineHeight = 76.sp)
        }
    }
}

/** Trofeo de cerca (troZoom): rayos que giran, medalla que gira en 3D y compartir como imagen. */
@Composable
private fun Zoom(tr: Tro, w: TroWho, loop: State<Long>) {
    val clock = introClock(tr.n + tr.ok)
    var shot by remember(tr.n) { mutableStateOf(false) }
    val picture = remember(tr.n) { Picture() }
    var pw by remember { mutableStateOf(0) }; var ph by remember { mutableStateOf(0) }
    LaunchedEffect(shot) {
        if (!shot) return@LaunchedEffect
        delay(350)
        try { sharePic(picture, pw, ph, "trofeo-helios.png", "Compartir trofeo") } catch (e: Exception) { toast("No se pudo crear la imagen") }
        shot = false
    }
    val a = pr(clock.value, 0, 200)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = a }.background(Color(0xC7040618)).clickable(remember { MutableInteractionSource() }, null) { Ui.troZ = null }.padding(20.dp), contentAlignment = Alignment.Center) {
        val p = if (shot) 1f else pop(pr(clock.value, 0, 450))
        val sh = RoundedCornerShape(28.dp)
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().graphicsLayer { alpha = p.coerceIn(0f, 1f); val s = .7f + .3f * p; scaleX = s; scaleY = s; translationY = 30.dp.toPx() * (1 - p) }
            .let { if (tr.ok) it.softGlow(Color(0x59FFC83C), 34.dp, 28.dp) else it }
            .shot(shot, picture) { x, y -> pw = x; ph = y }
            .clip(sh).drawBehind {
                drawRect(Color(0xFF0B1240))
                drawRect(Brush.radialGradient(listOf(Color(0xFF3B2470), Color(0xFF120D3A)), center = Offset(size.width / 2, 0f), radius = size.width * 1.1f))
                // rayos (repeating-conic-gradient) con máscara radial, girando en 16 s
                val c = Offset(size.width / 2, 96.dp.toPx()); val R = 260.dp.toPx()
                val rot = if (Fx.on && !shot) (loop.value % 16000) / 16000f * 360f else 0f
                rotate(rot, c) {
                    for (k in 0 until 15) {
                        val st = k * 24f - 90f
                        drawArc(Brush.radialGradient(0f to Color(0x29FFE27A), .2f to Color(0x29FFE27A), .62f to Color.Transparent, center = c, radius = R), st, 9f, true, Offset(c.x - R, c.y - R), Size(R * 2, R * 2), alpha = if (tr.ok) 1f else .25f)
                    }
                }
            }
            .border(if (tr.ok) 2.dp else 1.dp, if (tr.ok) TrGold else Color.White.copy(alpha = .18f), sh)
            .clickable(remember { MutableInteractionSource() }, null) {}
            .padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Medal(tr, 126.dp, 70, Modifier.graphicsLayer {
                if (Fx.on && !shot) {
                    val q = (loop.value % 5000) / 5000f; val e = easeInOutF(if (q < .5f) q * 2 else 2 - q * 2)
                    rotationY = -22f + 44f * e; translationY = -6.dp.toPx() * e; cameraDistance = 500.dp.toPx() / 2
                }
            })
            Text((if (tr.ok) "Logro conseguido" else "Logro bloqueado").uppercase(), color = if (tr.ok) TrGold else TrLav, fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.64.sp, modifier = Modifier.padding(top = 20.dp))
            Text(tr.n.uppercase(), color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 38.sp, lineHeight = 37.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Text(tr.d, color = Color.White.copy(alpha = .78f), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            if (tr.ok) Text(if (tr.at != null) "Conseguido en la jornada " + tr.at else "¡Campeón de la temporada!", color = TrInk, fontSize = 14.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 14.dp).clip(RoundedCornerShape(999.dp)).background(Brush.horizontalGradient(listOf(TrGoldL, Color(0xFFFFB224)))).padding(horizontal = 16.dp, vertical = 8.dp))
            else Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Bar(tr, Modifier.fillMaxWidth().height(9.dp))
                Text(tr.lab, color = Color.White.copy(alpha = .75f), fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
            }
            Text(w.n + " · " + S.lg.name + " · Helios Fantasy", color = Color.White.copy(alpha = .5f), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = .66.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            if (!shot) Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tr.ok) Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF25D366), Color(0xFF1EB457)))).clickable { toast("Preparando la imagen…"); shot = true }, contentAlignment = Alignment.Center) {
                    Text("Compartir", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFF9A1F), Color(0xFFFFD23F)))).clickable { Ui.troZ = null }, contentAlignment = Alignment.Center) {
                    Text("Cerrar", color = Color(0xFF26060B), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}
