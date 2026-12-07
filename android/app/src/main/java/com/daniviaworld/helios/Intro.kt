package com.daniviaworld.helios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/* Animaciones de la web: pantalla de carga (#splash) y entrada a Copa / Champions (clIntroGo). */

object Intro {
    /** La web la enseña una vez por sesión (sessionStorage); aquí, una vez cada vez que se abre la app. */
    var splash by mutableStateOf(true)
    /** Dónde está el logo de la cabecera (para que el de la pantalla de carga vuele hasta él). */
    var logoAt: androidx.compose.ui.geometry.Rect? = null
    /** "copa" o "cl" mientras se ve la entrada; el número cambia en cada apertura para reiniciarla. */
    var cl by mutableStateOf<String?>(null)
    var clN by mutableStateOf(0)
}

/** clIntroGo(k) de la web ("copa", "cl" o "ll" para la Liga de ligas). */
fun clIntroGo(k: String) { Intro.cl = k; Intro.clN++ }

// ---------- utilidades de tiempo (keyframes CSS) ----------
private fun prog(t: Long, delay: Long, dur: Long): Float = ((t - delay).toFloat() / dur).coerceIn(0f, 1f)
private fun bez(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    // cubic-bezier de CSS: busca s tal que X(s)=x y devuelve Y(s)
    if (x <= 0f) return 0f; if (x >= 1f) return 1f
    var lo = 0f; var hi = 1f; var s = x
    repeat(22) {
        s = (lo + hi) / 2
        val xs = 3 * (1 - s) * (1 - s) * s * x1 + 3 * (1 - s) * s * s * x2 + s * s * s
        if (xs < x) lo = s else hi = s
    }
    return 3 * (1 - s) * (1 - s) * s * y1 + 3 * (1 - s) * s * s * y2 + s * s * s
}
private fun ease(x: Float) = bez(x, .25f, .1f, .25f, 1f)
private fun easeOut(x: Float) = bez(x, 0f, 0f, .58f, 1f)
private fun easeInOut(x: Float) = bez(x, .42f, 0f, .58f, 1f)
private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
/** Interpola una lista de keyframes (posición 0..1, valor). */
private fun kf(p: Float, vararg k: Pair<Float, Float>): Float {
    if (p <= k.first().first) return k.first().second
    for (i in 1 until k.size) if (p <= k[i].first) { val a = k[i - 1]; val b = k[i]; return lerp(a.second, b.second, (p - a.first) / (b.first - a.first)) }
    return k.last().second
}

/** Reloj como estado: quien lo lee en el dibujo (Canvas, graphicsLayer) se repinta sin recomponer toda la pantalla. */
@Composable
private fun rememberClockState(key: Any, total: Long): androidx.compose.runtime.State<Long> {
    val t = remember(key) { mutableLongStateOf(0L) }
    LaunchedEffect(key) {
        val s = withFrameMillis { it }
        while (t.longValue < total) withFrameMillis { t.longValue = it - s }
    }
    return t
}

@Composable
private fun rememberClock(key: Any, total: Long): Long {
    var t by remember(key) { mutableLongStateOf(0L) }
    LaunchedEffect(key) {
        val s = withFrameMillis { it }
        while (t < total) withFrameMillis { t = it - s }
    }
    return t
}

/** Rayos de sol (repeating-conic-gradient) con máscara radial: cuñas que se apagan hacia fuera. */
private fun DrawScope.rays(center: Offset, radius: Float, on: Float, period: Float, col: Color, alpha: Float, rot: Float, fadeTo: Float) {
    if (alpha <= 0f) return
    val n = (360f / period).toInt()
    // todas las cuñas en un solo trazo con un solo degradado (antes, una por cuña y por fotograma)
    val p = Path()
    for (i in 0 until n) {
        val a0 = Math.toRadians((i * period - 90).toDouble()); val a1 = Math.toRadians((i * period + on - 90).toDouble())
        p.moveTo(center.x, center.y)
        p.lineTo(center.x + radius * cos(a0).toFloat(), center.y + radius * sin(a0).toFloat())
        p.lineTo(center.x + radius * cos(a1).toFloat(), center.y + radius * sin(a1).toFloat())
        p.close()
    }
    rotate(rot, center) {
        drawPath(p, Brush.radialGradient(0f to col.copy(alpha = col.alpha * alpha), fadeTo to Color.Transparent, center = center, radius = radius))
    }
}

// ---------- pantalla de carga «Amanecer Helios» (#splash de la web) ----------
/** Campo en perspectiva real (105 × 68 m) igual que el SVG de la web: x desde el centro y y desde la línea de fondo, en px CSS (= dp). */
private object HfPitch {
    private const val F = 480f; private const val HC = 17.5f; private const val ZG = 82.5f; private const val K = F * HC
    fun p(x: Float, d: Float): Offset { val z = ZG - d; return Offset(F * x / z, K / z - K / ZG) }
    private fun arc(cx: Float, cd: Float, r: Float, a0: Float, a1: Float, n: Int) = (0..n).map {
        val a = Math.toRadians((a0 + (a1 - a0) * it / n).toDouble()); p(cx + r * cos(a).toFloat(), cd + r * sin(a).toFloat())
    }
    const val D = 70f
    val lines: List<List<Offset>> = listOf(
        listOf(p(-34f, 0f), p(-34f, D)), listOf(p(34f, 0f), p(34f, D)),
        listOf(p(-34f, 52.5f), p(34f, 52.5f)),
        listOf(p(-20.16f, 0f), p(-20.16f, 16.5f), p(20.16f, 16.5f), p(20.16f, 0f)),
        listOf(p(-9.16f, 0f), p(-9.16f, 5.5f), p(9.16f, 5.5f), p(9.16f, 0f)),
        arc(0f, 11f, 9.15f, 53.13f, 126.87f, 24), arc(0f, 52.5f, 9.15f, -90f, 270f, 96),
        arc(-34f, 0f, 1f, 0f, 90f, 8), arc(34f, 0f, 1f, 90f, 180f, 8))
    val turf = listOf(p(-40f, -3f), p(40f, -3f), p(40f, D), p(-40f, D))
    val stripes: List<List<Offset>> = buildList { var d = 0f; var i = 0; while (d < D) { if (i % 2 == 0) { val e = min(d + 5.5f, D); add(listOf(p(-40f, d), p(40f, d), p(40f, e), p(-40f, e))) }; d += 5.5f; i++ } }
    val spot = p(0f, 11f); val centre = p(0f, 52.5f)
    val goalHalf = F * 3.66f / ZG; val goalH = F * 2.44f / ZG
    val backHalf = F * 3.66f / (ZG + 2f); val backY = p(0f, -2f).y; val backH = F * 2.44f / (ZG + 2f) * .75f
}

private fun poly(pts: List<Offset>, o: Offset, s: Float) = Path().apply { pts.forEachIndexed { i, q -> val x = o.x + q.x * s; val y = o.y + q.y * s; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }

/** Dibuja la fracción f de una polilínea (stroke-dashoffset de la web). */
private fun DrawScope.polyPart(pts: List<Offset>, f: Float, o: Offset, s: Float, col: Brush, w: Float) {
    if (f <= 0f) return
    val segs = pts.zipWithNext(); val tot = segs.sumOf { (a, b) -> (b - a).getDistance().toDouble() }.toFloat()
    var left = tot * f
    val path = Path().apply { moveTo(o.x + pts[0].x * s, o.y + pts[0].y * s) }
    for ((a, b) in segs) {
        if (left <= 0f) break
        val l = (b - a).getDistance(); val k = if (l <= left) 1f else left / l
        path.lineTo(o.x + (a.x + (b.x - a.x) * k) * s, o.y + (a.y + (b.y - a.y) * k) * s); left -= l
    }
    drawPath(path, col, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private val HfCond = FontFamily(Font(R.font.cond_700, FontWeight.Bold))
private val HfBody = FontFamily(Font(R.font.body_500, FontWeight.Medium), Font(R.font.body_600, FontWeight.SemiBold))

@Composable
fun SplashHost() {
    if (!Intro.splash) return
    // el tiempo solo se lee al dibujar: cada fotograma se repinta, pero no se recompone toda la pantalla (iba a tirones)
    val clock = rememberClockState("splash", 60000)
    val t by clock
    var outAt by remember { mutableLongStateOf(3000L) }
    LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { clock.value >= outAt + 800 }.first { it }; Intro.splash = false }
    val dn = LocalDensity.current; val dp = dn.density
    fun out() = prog(t, outAt, 450)                       // lo que se apaga al salir
    fun bgOut() = ease(prog(t, outAt + 200, 500))         // el fondo
    fun fly() = bez(prog(t, outAt, 650), .6f, 0f, .2f, 1f) // el logo vuela a la cabecera
    var logoBox by remember { mutableStateOf<Rect?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { if (t < outAt) outAt = t }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val sy = h * .48f; val cx = w / 2
        // fondo y escena
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - bgOut() }) {
            drawRect(Color(0xFF050A18))
            val skyA = ease(prog(t, 0, 800)) * (1f - out())
            if (skyA > 0f) withTransform({ scale(1f, (.55f * h) / (.9f * w), Offset(cx, sy)) }) {
                drawRect(Brush.radialGradient(0f to Color(0xFF18264B), .5f to Color(0xFF0B1530), 1f to Color(0xFF050A18), center = Offset(cx, sy), radius = .9f * w),
                    topLeft = Offset(0f, sy - h * 4), size = Size(w, h * 8), alpha = skyA)
            }
        }
        // campo: se apaga hacia abajo (la máscara de la web va metida en los degradados)
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - out() }) {
            val pe = bez(prog(t, 200, 1100), .2f, .7f, .2f, 1f)
            val o = Offset(cx, sy); val top = sy - 24 * dp; val mh = 464 * dp
            fun m(f: Float) = kf(f, 0f to 1f, .45f to .75f, .85f to 0f)          // máscara vertical (0..1 de top a top+464)
            val turfTop = sy + HfPitch.turf[0].y * dp; val turfBot = sy + HfPitch.turf[2].y * dp
            fun turfCol(y: Float): Color { val f = ((y - turfTop) / (turfBot - turfTop)).coerceIn(0f, 1f)
                val a = Color(0xFF1A4A34); val b = Color(0xFF113526); val c = Color(0xFF0A2019)
                return if (f < .45f) androidx.compose.ui.graphics.lerp(a, b, f / .45f) else androidx.compose.ui.graphics.lerp(b, c, (f - .45f) / .55f) }
            val n = 14
            fun stops(col: (Float) -> Color) = Array(n + 1) { i -> val f = i / n.toFloat(); f to col(top + f * mh).let { c -> c.copy(alpha = c.alpha * m(f) * pe) } }
            val turfBr = Brush.verticalGradient(*stops { turfCol(it) }, startY = top, endY = top + mh)
            val strBr = Brush.verticalGradient(*stops { Color.White.copy(alpha = .028f) }, startY = top, endY = top + mh)
            val lineBr = Brush.verticalGradient(*stops { Color(0xFFF0F6FF).copy(alpha = .5f) }, startY = top, endY = top + mh)
            withTransform({ scale(1f, lerp(.92f, 1f, pe), Offset(cx, top)) }) {
                drawPath(poly(HfPitch.turf, o, dp), turfBr)
                for (st in HfPitch.stripes) drawPath(poly(st, o, dp), strBr)
                val la = ease(prog(t, 700, 1000)) * pe
                if (la > 0f) withTransform({ scale(1f, 70f / 300f, o) }) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC566).copy(alpha = .42f), Color(0x00FFC566)), center = o, radius = 300 * dp), 300 * dp, o, alpha = la)
                }
                val lp = bez(prog(t, 400, 1200), .55f, 0f, .25f, 1f)
                for (l in HfPitch.lines) polyPart(l, lp, o, dp, lineBr, 1.2f * dp)
                val dA = ease(prog(t, 1250, 500))
                drawCircle(Color(0xFFF0F6FF).copy(alpha = .7f * dA), 1.6f * dp, o + HfPitch.spot * dp)
                drawCircle(Color(0xFFF0F6FF).copy(alpha = .7f * dA * m((HfPitch.centre.y * dp + 24 * dp) / mh)), 2.4f * dp, o + HfPitch.centre * dp)
                // portería del fondo
                val gA = ease(prog(t, 1250, 500))
                if (gA > 0f) {
                    val gy = sy; val bh = HfPitch.backH * dp; val by = sy + HfPitch.backY * dp
                    val back = Path().apply { moveTo(cx - HfPitch.backHalf * dp, by); lineTo(cx - HfPitch.backHalf * dp, by - bh); lineTo(cx + HfPitch.backHalf * dp, by - bh); lineTo(cx + HfPitch.backHalf * dp, by) }
                    drawPath(back, Color.White.copy(alpha = .06f * gA))
                    drawPath(back, Color.White.copy(alpha = .25f * gA), style = Stroke(.6f * dp))
                    val gh = HfPitch.goalH * dp; val gw = HfPitch.goalHalf * dp
                    drawPath(Path().apply { moveTo(cx - gw, gy); lineTo(cx - gw, gy - gh); lineTo(cx + gw, gy - gh); lineTo(cx + gw, gy) }, Color(0xFFF4F7FF).copy(alpha = gA), style = Stroke(1.4f * dp, join = StrokeJoin.Round))
                }
            }
        }
        // sol y rayos (solo por encima de la línea de fondo)
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - out() }) {
            clipRect(bottom = sy) {
                val ra = ease(prog(t, 750, 1200))
                rays(Offset(cx, sy), 340 * dp, 2.2f, 11f, Color(255, 200, 110, 28), ra, ((t - 750).coerceAtLeast(0) % 40000) / 40000f * 360f, 1f)
                val ge = bez(prog(t, 350, 1200), .2f, .8f, .2f, 1f)
                if (ge > 0f) {
                    val c = Offset(cx, sy + 60 * dp * (1 - ge)); val r = 220 * dp * lerp(.6f, 1f, ge)
                    drawCircle(Brush.radialGradient(0f to Color(255, 200, 95, 128), .32f to Color(245, 150, 40, 51), .64f to Color(245, 120, 36, 0), center = c, radius = r), r, c, alpha = ge)
                }
            }
            // línea de fondo dorada que hace de carga
            val le = bez(prog(t, 100, 700), .6f, 0f, .2f, 1f)
            if (le > 0f) {
                val hw = 165 * dp * le
                val br = Brush.horizontalGradient(0f to Color.Transparent, .1f to Color(0xFFF5A524), .5f to Color(0xFFFFD58A), .9f to Color(0xFFF5A524), 1f to Color.Transparent, startX = cx - hw, endX = cx + hw)
                drawRect(br, Offset(cx - hw, sy - 5 * dp), Size(2 * hw, 10 * dp), alpha = .22f)
                drawRect(br, Offset(cx - hw, sy - 1 * dp), Size(2 * hw, 2 * dp))
                for (k in 0 until 2) {
                    val rp = prog(t, 1200L + k * 1400L, 1400); if (rp <= 0f || rp >= 1f) continue
                    val x = cx - 165 * dp + easeInOut(rp) * 274 * dp
                    val a = kf(rp, 0f to 0f, .15f to 1f, .85f to 1f, 1f to 0f)
                    drawOval(Brush.horizontalGradient(listOf(Color.Transparent, Color.White, Color.Transparent), startX = x, endX = x + 56 * dp), Offset(x, sy - 2 * dp), Size(56 * dp, 4 * dp), alpha = a)
                }
            }
        }
        // logo: sale por detrás de la portería y vuela a la cabecera al terminar
        val flying by remember { androidx.compose.runtime.derivedStateOf { clock.value >= outAt } }
        Box(Modifier.offset(y = with(dn) { (sy / dp - 240).dp }).fillMaxWidth().height(240.dp).then(if (flying) Modifier else Modifier.clipToBounds()), contentAlignment = Alignment.BottomCenter) {
            fun re() = bez(prog(t, 600, 1050), .16f, .9f, .3f, 1.1f)
            fun shine() = ease(prog(t, 1550, 900))
            Image(painterResource(R.drawable.logo), null, Modifier.padding(bottom = 22.dp).size(132.dp)
                .onGloballyPositioned { if (!flying) logoBox = it.boundsInRoot() }
                .graphicsLayer {
                    val lb = logoBox; val hb = Intro.logoAt; val fly = fly()
                    translationY = (1 - re()) * 170 * dp
                    if (flying && lb != null && hb != null && hb.width > 0f) {
                        translationX = (hb.center.x - lb.center.x) * fly; translationY += (hb.center.y - lb.center.y) * fly
                        val sc = lerp(1f, hb.width / lb.width, fly); scaleX = sc; scaleY = sc
                    } else if (flying) { scaleX = lerp(1f, .6f, fly); scaleY = scaleX; alpha = 1f - fly }
                }
                .drawBehind { val fly = fly(); if (!flying || fly < 1f) drawCircle(Brush.radialGradient(listOf(Color(0xFFF5A524).copy(alpha = .42f * (1 - fly)), Color.Transparent), radius = size.width * .95f), size.width * .95f) }
                .clip(RoundedCornerShape(28.dp))
                .drawWithContent {
                    drawContent()
                    val shine = shine()
                    if (shine in 0.001f..0.999f && !flying) {
                        val x0 = lerp(-.7f, 1.3f, shine) * size.width; val bw = .4f * size.width
                        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent), Offset(x0, size.height * .15f), Offset(x0 + bw, 0f)))
                    }
                })
        }
        // HELIOS FANTASY letra a letra y DWT
        Column(Modifier.fillMaxWidth().offset(y = with(dn) { (sy / dp + 41).dp }).graphicsLayer { alpha = 1f - out() }, horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                val word = "HELIOS FANTASY"
                word.forEachIndexed { i, ch ->
                    fun e() = bez(prog(t, 1150L + i * 40L, 600), .2f, .8f, .2f, 1f)
                    Text(if (ch == ' ') " " else ch.toString(), color = Color(0xFFE9EFFB), fontFamily = HfCond, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = 5.sp,
                        style = TextStyle(shadow = Shadow(Color(0xBF000000), Offset(0f, 2 * dp), 14 * dp)),
                        modifier = Modifier.graphicsLayer {
                            val e = e(); alpha = e; translationX = (1 - e) * (i - (word.length - 1) / 2f) * 6 * dp
                            // mismo desenfoque que antes (Modifier.blur), pero calculado al dibujar
                            renderEffect = if (e < 1f && android.os.Build.VERSION.SDK_INT >= 31) androidx.compose.ui.graphics.BlurEffect(5 * (1 - e) * dp, 5 * (1 - e) * dp, androidx.compose.ui.graphics.TileMode.Clamp) else null
                            clip = e < 1f })
                }
            }
            SplashDwt(clock, dp)
        }
        Text("DANIVIA WORLD TECHNOLOGIES", color = Color(0xFF93A1C0), fontFamily = HfBody, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp).graphicsLayer { alpha = .8f * ease(prog(t, 2000, 800)) * (1f - out()) })
    }
}

/** «DWT»: su espaciado cambia en cada fotograma, así que solo se recompone este texto. */
@Composable
private fun SplashDwt(clock: androidx.compose.runtime.State<Long>, dp: Float) {
    val de = ease(prog(clock.value, 1800, 800))
    Text("DWT", color = Color(0xFFF5A524), fontFamily = HfBody, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = lerp(14.3f, 7.15f, de).sp,
        style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 1 * dp), 10 * dp)),
        modifier = Modifier.padding(top = 4.dp).graphicsLayer { alpha = de })
}

// ---------- entrada a Copa / Champions ----------
@Composable
fun ClIntroHost() {
    val k = Intro.cl ?: return
    val n = Intro.clN
    val t = rememberClock("cli$n", 3800)
    if (t >= 3800) { if (Intro.clN == n) Intro.cl = null; return }
    val gold = k == "copa"
    val fade = 1f - easeOut(prog(t, 3200, 600))
    if (k == "ll") { LlIntro(t, fade); return }
    val dens = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = fade }
        .background(if (gold) Brush.radialGradient(0f to Color(0xFF6B4A08), .48f to Color(0xFF2A1B03), 1f to Color(0xFF0C0701), radius = 1500f)
            else Brush.radialGradient(0f to Color(0xFF2A52D0), .45f to Color(0xFF0A1A78), 1f to Color(0xFF020628), radius = 1500f))
        .clickable(remember { MutableInteractionSource() }, null) { Intro.cl = null }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat(); val vmax = maxOf(w, h) / 100f
        val c = Offset(w / 2, h * 0.46f)
        Canvas(Modifier.fillMaxSize()) {
            if (gold) {
                // focos (cli-beam)
                val bp = easeInOut(prog(t, 100, 3400))
                val ba = kf(bp, 0f to 0f, .25f to .9f, 1f to .55f)
                for ((left, s, e) in listOf(Triple(true, -14f, 10f), Triple(false, 14f, -10f))) {
                    val bw = w * .44f; val bx = if (left) -w * .12f else w - (-w * .12f) - bw; val by = -h * .1f; val bh = h * 1.3f
                    rotate(lerp(s, e, bp), Offset(bx + bw / 2, by)) {
                        val p = Path().apply { moveTo(bx + bw * .42f, by); lineTo(bx + bw * .58f, by); lineTo(bx + bw, by + bh); lineTo(bx, by + bh); close() }
                        drawPath(p, Brush.verticalGradient(0f to Color(0x8CFFE18C).copy(alpha = .55f * ba), .8f to Color.Transparent, startY = by, endY = by + bh))
                    }
                }
            } else {
                // rayos (cli-rays) y estela de velocidad (cli-wp)
                val rp = prog(t, 300, 3600); val re = easeOut(rp)
                val ra = kf(rp, 0f to 0f, .25f to 1f, 1f to .8f)
                withTransform({ scale(lerp(.5f, 1f, re), lerp(.5f, 1f, re), c) }) {
                    val R = 115 * vmax * 1.414f
                    rays(c, R, 5f, 15f, Color(150, 190, 255, 56), ra, 38f * re, .42f)
                }
                for (i in 0 until 44) {
                    val a = i * 360f / 44 + (i % 3) * 3; val d = ((i * 29) % 9) / 20f * 1000; val lh = (50 + (i * 17) % 70) * dens
                    val p = prog(t, d.toLong(), 1050); if (p <= 0f || p >= 1f) continue
                    val e = bez(p, .5f, 0f, 1f, .6f)
                    val al = kf(e, 0f to 0f, .2f to .95f, 1f to 0f)
                    val ty = lerp(10 * dens, 80 * vmax, e); val sy = lerp(.2f, 2.6f, e)
                    val ang = Math.toRadians((a + 90).toDouble())
                    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
                    val s0 = Offset(c.x + dx * ty, c.y + dy * ty); val s1 = Offset(c.x + dx * (ty + lh * sy), c.y + dy * (ty + lh * sy))
                    drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = al)), s0, s1), s0, s1, 2 * dens)
                }
            }
            // estrellas (clStars)
            val ns = if (gold) 40 else 50
            for (i in 0 until ns) {
                val x = ((i * 37 + 11) % 100) / 100f * w; val y = ((i * 53 + 7) % 100) / 100f * h; val z = (1 + i % 3) * dens
                val d = (i * 0.37f) % 4f * 1000
                val ph = (((t - d) % 3600 + 3600) % 3600) / 3600f
                val tw = if (t < d) 0f else (1 - cos(ph * 2 * PI).toFloat()) / 2
                drawCircle(if (gold) Color(0xFFFFD34A) else Color.White, z / 2 * lerp(1f, 1.7f, tw), Offset(x + z / 2, y + z / 2), alpha = lerp(.12f, .95f, tw))
            }
            if (gold) {
                // confeti (cli-cf)
                val cs = listOf(Color(0xFFFFD34A), Color(0xFFFFF3B0), Color(0xFFFFB020), Color.White, Color(0xFFE8541C))
                for (i in 0 until 46) {
                    val d = ((((i * 37) % 18) / 10f) + .35f) * 1000; val dur = (2.1f + (i % 4) * .35f) * 1000
                    val p = prog(t, d.toLong(), dur.toLong()); if (t < d) continue
                    val cw = (6 + i % 5 * 2) * dens; val ch = cw * 1.7f; val r0 = ((i * 47) % 360).toFloat()
                    val x = ((i * 23 + 7) % 100) / 100f * w; val y = -24 * dens + p * h * 1.12f
                    val sx = abs(cos(p * 720f * PI.toFloat() / 180f)).coerceAtLeast(.08f)
                    rotate(r0 + 540f * p, Offset(x + cw / 2, y + ch / 2)) {
                        drawRect(cs[i % 5], Offset(x, y + ch / 2 * (1 - sx)), Size(cw, ch * sx))
                    }
                }
            }
            // ondas (cli-sh) y destello (cli-fl)
            for ((dl, bw) in if (gold) listOf(850L to 2f, 1100L to 1f) else listOf(750L to 2f, 1050L to 1f)) {
                val p = prog(t, dl, 1500); if (t < dl || p >= 1f) continue
                val e = easeOut(p)
                drawCircle(if (gold) Color(0xF2FFD76E) else Color(0xE6C8E1FF), 45 * dens * lerp(.2f, 9f, e), c, alpha = lerp(.9f, 0f, e), style = Stroke(bw * dens))
            }
            val fl = prog(t, if (gold) 800 else 700, 900)
            if (fl > 0f && fl < 1f) {
                val a = kf(easeOut(fl), 0f to 0f, .18f to 1f, 1f to 0f)
                val R = maxOf(w, h) * .65f
                drawRect(Brush.radialGradient(0f to (if (gold) Color(0xFFFFF7CF) else Color.White).copy(alpha = a), .25f / .65f to (if (gold) Color(0xD9FFCD50) else Color(0xD9BED7FF)).copy(alpha = .85f * a), 1f to Color.Transparent, center = c, radius = R))
            }
        }
        // copa + textos (cli-c)
        Column(Modifier.fillMaxWidth().offset(y = with(LocalDensity.current) { (c.y).toDp() } - 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ringMod = if (gold) {
                val p = prog(t, 350, 1200); val e = bez(p, .3f, 0f, .4f, 1f)
                val ty = kf(e, 0f to -.7f * h, .55f to 0f, .7f to -26 * dens, .85f to 0f, .93f to -8 * dens, 1f to 0f)
                val sc = kf(e, 0f to .7f, .55f to 1.05f, .7f to 1f, 1f to 1f)
                Modifier.graphicsLayer { translationY = ty; scaleX = sc; scaleY = sc; rotationZ = kf(e, 0f to -8f, .55f to 0f, 1f to 0f); alpha = kf(e, 0f to 0f, .55f to 1f, 1f to 1f) }
            } else {
                val p = prog(t, 700, 1300); val e = bez(p, .2f, 1.5f, .4f, 1f)
                Modifier.graphicsLayer { translationY = lerp(120 * dens, 0f, e); scaleX = lerp(.2f, 1f, e); scaleY = scaleX; rotationZ = lerp(-12f, 0f, e); alpha = kf(p, 0f to 0f, .55f to 1f, 1f to 1f) }
            }
            val glowP = if (t > 1900) (1 - cos(((t - 1900) % 3600) / (if (gold) 1600f else 1800f) * PI.toFloat())) / 2 else 0f
            val gc = if (gold) Color(0xFFFFC846) else Color(0xFFBED7FF)
            Box(ringMod.size(150.dp).drawBehind {
                drawCircle(Brush.radialGradient(listOf((if (gold) Color(0xFFFFBE32) else Color(0xFF8CBEFF)).copy(alpha = .85f), Color.Transparent), radius = size.width * .8f), radius = size.width * .8f)
                drawCircle(if (gold) Color(0xB3FFDC78) else Color(0x99C8DCFF), radius = size.width / 2, style = Stroke(2.dp.toPx()))
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(92.dp).drawBehind { drawCircle(Brush.radialGradient(listOf(gc.copy(alpha = lerp(.35f, .7f, glowP)), Color.Transparent), radius = size.width * lerp(.55f, .8f, glowP)), radius = size.width * lerp(.55f, .8f, glowP)) }) {
                    Trophy(92, if (gold) listOf(Color(0xFFFFF3B0), Color(0xFFFFD34A), Color(0xFFB8780A)) else listOf(Color.White, Color(0xFFC7D9FF), Color(0xFF6F8FD8)))
                }
            }
            val tp = bez(prog(t, 1350, 1200), .2f, .8f, .2f, 1f)
            val ls = if (gold) .16f else .3f
            val fs = if (gold) 34f else 38f
            Box(Modifier.padding(top = 26.dp).graphicsLayer { alpha = tp; clip = false }) {
                Text(if (gold) "COPA HELIOS" else "CHAMPIONS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = fs.sp, letterSpacing = (fs * lerp(.8f, ls, tp)).sp, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(start = (fs * ls).dp),
                    style = TextStyle(brush = Brush.verticalGradient(if (gold) listOf(Color(0xFFFFF3B0), Color(0xFFE0A418)) else listOf(Color.White, Color(0xFF9FBCFF)))))
                // brillo que cruza el título (u)
                val sp = easeInOut(prog(t, 2100, 1100))
                if (t > 2100 && sp < 1f) Box(Modifier.matchParentSize().drawBehind {
                    val x = lerp(-.4f, 1.3f, sp) * size.width; val bw = size.width * .35f
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .95f), Color.Transparent), startX = x, endX = x + bw), Offset(x, 0f), Size(bw, size.height), alpha = .55f)
                })
            }
            val sp2 = ease(prog(t, 1800, 1200))
            Text("HELIOS FANTASY DWT", color = if (gold) Color(0xFFE8C777) else Color(0xFFA9C4FF), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = (12 * lerp(.8f, .34f, sp2)).sp, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(top = 10.dp).graphicsLayer { alpha = sp2 })
        }
    }
}

// ---------- entrada a la Liga de ligas (#clIntro.ll): dos espadas que chocan ----------
private fun DrawScope.sword(k: Float) {
    // llSword() de la web: viewBox 24x100, k = px por unidad
    val blade = Path().apply { moveTo(12 * k, 0f); lineTo(15.4f * k, 8 * k); lineTo(15.4f * k, 66 * k); lineTo(8.6f * k, 66 * k); lineTo(8.6f * k, 8 * k); close() }
    drawPath(blade, Brush.horizontalGradient(0f to Color(0xFF9FB4BF), .5f to Color.White, 1f to Color(0xFF7F97A3), startX = 8.6f * k, endX = 15.4f * k))
    drawLine(Color.White.copy(alpha = .8f), Offset(12 * k, 6 * k), Offset(12 * k, 64 * k), 1 * k)
    val gold = Brush.verticalGradient(listOf(Color(0xFFFFF3B0), Color(0xFFC8900F)), startY = 65 * k, endY = 98.6f * k)
    drawRoundRect(gold, Offset(1 * k, 65 * k), Size(22 * k, 5.5f * k), androidx.compose.ui.geometry.CornerRadius(2.5f * k))
    drawRoundRect(Color(0xFF1D5A49), Offset(9.6f * k, 70.5f * k), Size(4.8f * k, 19 * k), androidx.compose.ui.geometry.CornerRadius(1.5f * k))
    drawCircle(gold, 4.6f * k, Offset(12 * k, 94 * k))
}

@Composable
private fun LlIntro(t: Long, fade: Float) {
    val dens = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = fade }
        .background(Brush.radialGradient(0f to Color(0xFF17A37C), .45f to Color(0xFF07463F), 1f to Color(0xFF021614), radius = 1500f))
        .clickable(remember { MutableInteractionSource() }, null) { Intro.cl = null }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat(); val vmax = maxOf(w, h) / 100f
        val c = Offset(w / 2, h * 0.46f - 45 * dens) // centro del emblema (donde chocan las espadas)
        // temblor del impacto (lliShake)
        val shP = prog(t, 750, 500); val shake = if (t < 750) 0f else kf(easeOut(shP), 0f to 0f, .15f to -8f, .3f to 7f, .45f to -5f, .6f to 3f, .8f to -1f, 1f to 0f) * dens
        Canvas(Modifier.fillMaxSize()) {
            val rp = prog(t, 300, 3600); val re = easeOut(rp)
            withTransform({ scale(lerp(.5f, 1f, re), lerp(.5f, 1f, re), c) }) { rays(c, 115 * vmax * 1.414f, 5f, 15f, Color(120, 255, 200, 51), kf(rp, 0f to 0f, .25f to 1f, 1f to .8f), 38f * re, .42f) }
            for (i in 0 until 46) { // estrellas
                val x = ((i * 37 + 11) % 100) / 100f * w; val y = ((i * 53 + 7) % 100) / 100f * h; val z = (1 + i % 3) * dens
                val d = (i * 0.37f) % 4f * 1000; val ph = (((t - d) % 3600 + 3600) % 3600) / 3600f
                val tw = if (t < d) 0f else (1 - cos(ph * 2 * PI).toFloat()) / 2
                drawCircle(Color(0xFF9FFFD8), z / 2 * lerp(1f, 1.7f, tw), Offset(x + z / 2, y + z / 2), alpha = lerp(.12f, .95f, tw))
            }
            for ((dl, bw) in listOf(750L to 2f, 1050L to 1f)) { // ondas
                val p = prog(t, dl, 1500); if (t < dl || p >= 1f) continue
                val e = easeOut(p); drawCircle(Color(0xE6AAFFDC), 45 * dens * lerp(.2f, 9f, e), c, alpha = lerp(.9f, 0f, e), style = Stroke(bw * dens))
            }
            val fl = prog(t, 700, 900) // destello
            if (fl > 0f && fl < 1f) {
                val a = kf(easeOut(fl), 0f to 0f, .18f to 1f, 1f to 0f); val R = maxOf(w, h) * .65f
                drawRect(Brush.radialGradient(0f to Color.White.copy(alpha = a), .25f / .65f to Color(0xD98CFFD2).copy(alpha = .85f * a), 1f to Color.Transparent, center = c, radius = R))
            }
            for (i in 0 until 26) { // chispas del choque
                val a = i * 360f / 26 + (i % 4) * 5; val d = 740L + ((i * 13) % 5) * 10L
                val p = prog(t, d, 700); if (t < d || p >= 1f) continue
                val e = bez(p, .1f, .7f, .3f, 1f); val al = kf(e, 0f to 0f, .1f to 1f, 1f to 0f)
                val ty = (70 + (i * 29) % 110) * dens * e; val lh = (14 + (i * 11) % 22) * dens * lerp(.3f, 1f, e)
                val ang = Math.toRadians((a + 90).toDouble()); val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
                val s0 = Offset(c.x + dx * ty, c.y + dy * ty); val s1 = Offset(s0.x + dx * lh, s0.y + dy * lh)
                drawLine(Brush.linearGradient(0f to Color.White.copy(alpha = al), .6f to Color(0xFF7DFFC8).copy(alpha = al), 1f to Color.Transparent, start = s0, end = s1), s0, s1, 3 * dens)
            }
            // halo y aro del emblema (aparecen con el choque)
            val ra = ease(prog(t, 750, 300))
            if (ra > 0f) {
                val glowP = if (t > 1900) (1 - cos(((t - 1900) % 3600) / 1800f * PI.toFloat())) / 2 else 0f
                val cc = Offset(c.x + shake, c.y); val R = 75 * dens
                drawCircle(Brush.radialGradient(listOf(Color(0xFF3CE6AA).copy(alpha = .85f * ra), Color.Transparent), center = cc, radius = R * 1.6f), R * 1.6f, cc)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFBEFFE6).copy(alpha = lerp(.15f, .45f, glowP) * ra), Color.Transparent), center = cc, radius = R * lerp(.7f, 1f, glowP)), R * lerp(.7f, 1f, glowP), cc)
                drawCircle(Color(0xB3AAFFDC), R, cc, alpha = ra, style = Stroke(2 * dens))
            }
            // las dos espadas: entran desde abajo a los lados y se cruzan en el centro
            val sp = prog(t, 200, 550); val se = bez(sp, .5f, 0f, .9f, .5f); val sa = kf(sp, 0f to 0f, .2f to 1f, 1f to 1f)
            if (sa > 0f) for (left in listOf(true, false)) {
                val sx = (if (left) -70f else 70f) * w / 100f * (1 - se) + shake; val sy = 40f * h / 100f * (1 - se)
                val kk = 44 * dens / 24f
                withTransform({ translate(c.x + sx, c.y + sy); rotate(if (left) 45f else -45f, Offset.Zero); translate(-12 * kk, -35 * kk) }) {
                    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(-20 * kk, -20 * kk, 44 * kk, 120 * kk), androidx.compose.ui.graphics.Paint().apply { alpha = sa })
                    sword(kk)
                    drawContext.canvas.restore()
                }
            }
        }
        // textos (cli-c b / span)
        Column(Modifier.fillMaxWidth().offset(y = with(LocalDensity.current) { c.y.toDp() } + 75.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val tp = bez(prog(t, 1350, 1200), .2f, .8f, .2f, 1f); val fs = 32f; val ls = .12f
            Box(Modifier.padding(top = 26.dp).graphicsLayer { alpha = tp; clip = false }) {
                Text("LIGA DE LIGAS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = fs.sp, letterSpacing = (fs * lerp(.8f, ls, tp)).sp, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(start = (fs * ls).dp), style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFF8DFFD2)))))
                val shn = easeInOut(prog(t, 2100, 1100))
                if (t > 2100 && shn < 1f) Box(Modifier.matchParentSize().drawBehind {
                    val x = lerp(-.4f, 1.3f, shn) * size.width; val bw = size.width * .35f
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .95f), Color.Transparent), startX = x, endX = x + bw), Offset(x, 0f), Size(bw, size.height), alpha = .55f)
                })
            }
            val sp2 = ease(prog(t, 1800, 1200))
            Text("HELIOS FANTASY DWT", color = Color(0xFF9EE8CC), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = (12 * lerp(.8f, .34f, sp2)).sp, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(top = 10.dp).graphicsLayer { alpha = sp2 })
        }
    }
}

// ---------- tarjeta de «NUEVO FICHAJE» (#fxsign de la web) ----------
private class Cf(val x: Float, val col: Color, val dur: Long, val delay: Long)

@Composable
fun SignFx(id: Int, onClose: () -> Unit) {
    val t = rememberClock(id, 5000)
    val cf = remember(id) { val cs = listOf(Color(0xFFF5C453), Color(0xFFFF5A4F), Color(0xFF5ED0E8), Color(0xFF8BE9BD), Color(0xFFB58CFF)); List(28) { k -> Cf(Math.random().toFloat(), cs[k % 5], (2000 + Math.random() * 2000).toLong() / 100 * 100, (Math.random() * 800).toLong() / 100 * 100) } }
    val tr = tierOf(id); val col = mapOf("b" to Color(0xFFCD7F32), "s" to Color(0xFFC7D0E6), "g" to Color(0xFFF5C453), "e" to Color(0xFFB58CFF))[tr] ?: Color(0xFFF5C453)
    val nm = mapOf("b" to "Bronce", "s" to "Plata", "g" to "Oro", "e" to "Élite")[tr] ?: ""
    val p = P[id]; val muted = Color(0xFF93A1C0)
    val fade = ease(prog(t, 0, 300))
    val pop = bez(prog(t, 0, 700), .2f, 1.3f, .4f, 1f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade }.background(Color(0xD1050916)).clickable(remember { MutableInteractionSource() }, null) { onClose() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 8.dp.toPx(); val h = 14.dp.toPx(); val top = -10.dp.toPx()
            for (c in cf) {
                val q = prog(t, c.delay, c.dur); if (t < c.delay) continue
                val y = top + q * size.height * 1.1f; val x = c.x * size.width
                rotate(q * 540f, Offset(x + w / 2, y + h / 2)) { drawRoundRect(c.col, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())) }
            }
        }
        val sh = RoundedCornerShape(20.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier
            .graphicsLayer { val s = .3f + .7f * pop; scaleX = s; scaleY = s; rotationY = 180f * (1f - pop); alpha = prog(t, 0, 700); cameraDistance = 12f * density }
            .width(210.dp)
            .drawBehind { // halo (box-shadow 0 0 40px)
                for (i in 1..10) drawRoundRect(col.copy(alpha = .05f), Offset(-i * 2.dp.toPx(), -i * 2.dp.toPx()), Size(size.width + i * 4.dp.toPx(), size.height + i * 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius((20 + i * 2).dp.toPx()))
            }
            .clip(sh).background(Brush.verticalGradient(listOf(Color(0xFF16275A), Color(0xFF0B1530)))).border(2.dp, col, sh)
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 18.dp)) {
            Text("NUEVO FICHAJE", color = muted, fontSize = 12.sp, letterSpacing = .5.sp)
            Ph(id, "sg"); Box(Modifier.height(8.dp))
            Text(p.n, color = Color(0xFFE9EFFB), fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
            Text((POSN[p.p] ?: "") + (TEAMN[p.t]?.let { " · $it" } ?: ""), color = muted, fontSize = 12.sp, letterSpacing = .5.sp, textAlign = TextAlign.Center)
            Text(nm + " · " + fmt(VAL[id]), color = col, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp, textAlign = TextAlign.Center)
            Text("Toca para seguir", color = muted, fontSize = 12.sp, letterSpacing = .5.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

// ---------- animaciones decorativas en bucle (podio, etc.) ----------
/** on = false en las pruebas y si el móvil tiene las animaciones desactivadas (como prefers-reduced-motion en la web). */
object Fx { var on = true }

/** Milisegundos transcurridos dentro de un ciclo de [period] ms; leer .value solo al dibujar para no recomponer en cada fotograma. */
@Composable
fun loopMs(period: Long): androidx.compose.runtime.State<Long> {
    val t = remember { mutableLongStateOf(0L) }
    if (Fx.on) LaunchedEffect(period) {
        val s = withFrameMillis { it }
        while (true) withFrameMillis { t.longValue = (it - s) % period }
    }
    return t
}
fun easeInOutF(x: Float) = easeInOut(x)
/** cubic-bezier de CSS (x1, y1, x2, y2) evaluada en x. */
fun cubicB(x: Float, x1: Float, y1: Float, x2: Float, y2: Float) = bez(x, x1, y1, x2, y2)
fun easeOutF(x: Float) = bez(x, 0f, 0f, .58f, 1f)

/** Degradado lineal con ángulo CSS (deg) para una caja de ancho w y alto h. */
fun cssGrad(deg: Double, stops: List<Pair<Float, Color>>, w: Float, h: Float): Brush {
    val a = Math.toRadians(deg); val sx = Math.sin(a).toFloat(); val sy = -Math.cos(a).toFloat()
    val len = Math.abs(w * sx) + Math.abs(h * sy); val cx = w / 2; val cy = h / 2
    return Brush.linearGradient(*stops.toTypedArray(), start = Offset(cx - sx * len / 2, cy - sy * len / 2), end = Offset(cx + sx * len / 2, cy + sy * len / 2))
}

/** Saldo animado (como balFx en la web): al cambiar dentro de la misma liga cuenta hasta el valor nuevo en 0,9 s.
 *  Devuelve el valor a mostrar y la dirección (1 sube, -1 baja, 0 quieto). */
private class BalSt { var v: Double? = null; var lg: String? = null; var from = 0.0; var to = 0.0; var t0 = 0L; var up = true; var on = false }
private val balSt = BalSt()
@Composable
fun rememberBal(cash: Double, lg: String?): Pair<Double, Int> {
    val st = balSt
    val tick = remember { mutableLongStateOf(0L) }
    @Suppress("UNUSED_VARIABLE") val tk = tick.longValue
    fun cur(nowMs: Long): Double { val p = ((nowMs - st.t0) / 900f).coerceIn(0f, 1f); val q = 1 - (1 - p) * (1 - p) * (1 - p); return st.from + (st.to - st.from) * q }
    val nowMs = System.currentTimeMillis()
    if (st.v != null && lg != null && lg == st.lg && Math.abs(cash - st.v!!) >= 0.005 && Fx.on) {
        val c = if (st.on) cur(nowMs) else st.v!!
        st.from = c; st.to = cash; st.t0 = nowMs; st.up = cash > c; st.on = true
    }
    st.v = cash; st.lg = lg
    if (st.on && Fx.on) LaunchedEffect(st.t0) {
        while (true) { withFrameMillis { tick.longValue = it }; if (System.currentTimeMillis() - st.t0 >= 900) break }
        st.on = false; tick.longValue = -1
    }
    return if (st.on) Pair(cur(System.currentTimeMillis()), if (st.up) 1 else -1) else Pair(cash, 0)
}
