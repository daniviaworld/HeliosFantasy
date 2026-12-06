package com.daniviaworld.helios

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.asin
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Campo (.pitch de la web, data-pitch): cada tema trae su campo y el perfil deja elegir otro.
 * "clasico" es el césped de siempre de Helios (sin cambios).
 */
@Composable
fun Pitch(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    val pk = pitchKey()
    val rad = when (pk) { "tiza" -> 14.dp; "plano" -> 22.dp; else -> 30.dp }
    val r = RoundedCornerShape(rad)
    val club = Th.club
    val pr = club?.sun?.getOrNull(0) ?: Color(0xFFC8102E); val se = club?.sun?.getOrNull(1) ?: Color.White
    val logo = if (pk == "sol") ImageBitmap.imageResource(R.drawable.logo) else null
    Box(modifier.fillMaxWidth().drawBehind { outerGlow(pk, rad.toPx(), pr) }.clip(r)) {
        Canvas(Modifier.matchParentSize()) {
            turf(pk, rad.toPx(), pr, se)
            decoUnder(pk, logo)
            lines(pk)
        }
        if (pk == "club") { val lg = TLOGO[S.fav] ?: 0L
            if (lg > 0L) AsyncImage(model = IMGP + "teams/" + lg + ".png", contentDescription = null, modifier = Modifier.align(Alignment.Center).size(58.dp).alpha(.55f))
        }
        if (pk == "neon" || pk == "invierno") PitchMotion(pk, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 30.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(22.dp), content = content)
    }
}

/** Capas con movimiento (neón: luz que barre y línea central que parpadea; invierno: nieve). Quietas si las animaciones están apagadas. */
@Composable
private fun PitchMotion(pk: String, modifier: Modifier) {
    val st = if (Fx.on) rememberInfiniteTransition(label = "pitch").animateFloat(0f, 1f, infiniteRepeatable(tween(if (pk == "neon") 4000 else 9000, easing = LinearEasing), RepeatMode.Restart), label = "pk") else null
    Canvas(modifier) {
        val t = st?.value ?: 0f
        val f = if (pk == "neon" && st != null) flick(t) else 1f
        val W = size.width; val H = size.height; val m = 13.dp.toPx()
        clipRect(m, m, W - m, H - m) {
            if (pk == "neon") {
                // banda de luz que baja por el campo
                val y = -160.dp.toPx() + t * (H + 320.dp.toPx())
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x4000F0FF), Color.Transparent), startY = y + 70.dp.toPx(), endY = y + 90.dp.toPx()), Offset(0f, y + 70.dp.toPx()), Size(W, 20.dp.toPx()))
                // línea y círculo central rosa (parpadeo)
                val lw = 2.dp.toPx(); val L = m; val R = W - m; val c = Color(0xFFFF5FB0).copy(alpha = f)
                centre(L, R, H, lw, Color(0xFFFF2E93).copy(alpha = .22f * f), lw + 7.dp.toPx())
                centre(L, R, H, lw, Color(0xFFFF2E93).copy(alpha = .45f * f), lw + 3.dp.toPx())
                centre(L, R, H, lw, c, lw)
                drawCircle(c, 3.5.dp.toPx(), Offset(W / 2, H / 2))
            } else {
                val tile = 120.dp.toPx(); val ox = t * 30.dp.toPx(); val oy = t * tile
                val fl = listOf(Triple(10f, 14f, 2.2f), Triple(60f, 40f, 1.6f), Triple(96f, 8f, 2.6f), Triple(30f, 70f, 1.8f), Triple(84f, 64f, 2.2f), Triple(110f, 100f, 1.5f), Triple(50f, 104f, 2.4f), Triple(16f, 112f, 1.4f))
                var ty = -tile; while (ty < H + tile) { var tx = -tile; while (tx < W + tile) {
                    for ((x, y, rr) in fl) drawCircle(Color.White.copy(alpha = .85f), rr.dp.toPx(), Offset(tx + ox + x.dp.toPx(), ty + oy + y.dp.toPx()))
                    tx += tile }; ty += tile }
            }
        }
    }
}
private fun flick(t: Float): Float { val p = (t * 4000f) % 5000f / 5000f; return when { p < .96f -> 1f; p < .97f -> .5f; p < .98f -> 1f; p < .99f -> .7f; else -> 1f } }

private fun DrawScope.centre(L: Float, R: Float, H: Float, lw: Float, c: Color, w: Float) {
    drawLine(c, Offset(L, H / 2), Offset(R, H / 2), w)
    drawCircle(c, 42.dp.toPx(), Offset(size.width / 2, H / 2), style = Stroke(w))
}

private fun DrawScope.ell(cx: Float, cy: Float, rx: Float, ry: Float, col: Color, stop: Float, from: Float = 0f) {
    scale(1f, ry / rx, Offset(cx, cy)) { drawCircle(Brush.radialGradient(0f to (if (from > 0f) Color.Transparent else col), from to col, stop to Color.Transparent, center = Offset(cx, cy), radius = rx), rx, Offset(cx, cy)) }
}
private fun DrawScope.vignette(inner: Float, col: Color, ry: Float = .62f, rx: Float = 1.25f) {
    val W = size.width; val H = size.height
    scale(1f, (H * ry) / (W * rx), Offset(W / 2, H / 2)) { drawCircle(Brush.radialGradient(0f to Color.Transparent, inner to Color.Transparent, 1f to col, center = Offset(W / 2, H / 2), radius = W * rx), W * rx * 1.5f, Offset(W / 2, H / 2)) }
}
private fun DrawScope.bands(a: Color, b: Color, band: Float, vertical: Boolean = false) {
    val W = size.width; val H = size.height; var p = 0f; var i = 0
    while (p < (if (vertical) W else H)) { if (vertical) drawRect(if (i % 2 == 0) a else b, Offset(p, 0f), Size(band, H)) else drawRect(if (i % 2 == 0) a else b, Offset(0f, p), Size(W, band)); p += band; i++ }
}
/** Abanico de rayos (repeating-conic-gradient): cuñas de "on" grados cada "every" grados. */
private fun DrawScope.rays(c: Offset, col: Color, on: Float, every: Float, from: Float = 0f, to: Float = 360f) {
    val R = sqrt(size.width * size.width + size.height * size.height)
    var a = from; while (a < to) { drawArc(col, a - 90f, on, true, Offset(c.x - R, c.y - R), Size(R * 2, R * 2)); a += every }
}
private fun DrawScope.inset(w: Float, col: Color, rad: Float, at: Float = 0f) {
    drawRoundRect(col, Offset(at + w / 2, at + w / 2), Size(size.width - 2 * at - w, size.height - 2 * at - w), CornerRadius(max(0f, rad - at - w / 2)), style = Stroke(w))
}

private fun DrawScope.outerGlow(pk: String, rad: Float, pr: Color) {
    fun ring(w: Float, col: Color) = drawRoundRect(col, Offset(-w / 2, -w / 2), Size(size.width + w, size.height + w), CornerRadius(rad + w / 2), style = Stroke(w))
    fun glow(col: Color, spread: Float, steps: Int = 8, dy: Float = 0f) { for (i in 1..steps) { val g = spread * i / steps; drawRoundRect(col.copy(alpha = col.alpha / steps), Offset(-g, -g + dy), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(rad + g)) } }
    when (pk) {
        "clasico" -> for (i in 1..8) drawRoundRect(Color(0xFF03542A).copy(alpha = .05f), Offset(-i * 2f, 10.dp.toPx() + i * 1.5f), Size(size.width + i * 4f, size.height), CornerRadius(rad + i * 2))
        "sol" -> { glow(Color(0x73FF8C28), 22.dp.toPx()); ring(2.dp.toPx(), Color(0xB3FFAA3C)) }
        "estadio" -> { glow(Color(0x99000000), 18.dp.toPx(), dy = 12.dp.toPx()); ring(5.dp.toPx(), Color(0x99F6C945)); ring(3.dp.toPx(), Color(0xFF0A1F14)) }
        "tiza" -> drawRoundRect(Color(0xD916223E), Offset(4.dp.toPx(), 4.dp.toPx()), size, CornerRadius(rad))
        "neon" -> { glow(Color(0x4DFF2E93), 34.dp.toPx()); glow(Color(0x8000F0FF), 14.dp.toPx()); ring(1.5.dp.toPx(), Color(0xCC00F0FF)) }
        "copa" -> { glow(Color(0x59E2B84D), 18.dp.toPx()); ring(2.dp.toPx(), Color(0xFFB98A2A)) }
        "club" -> { glow(Color(0x59000000), 16.dp.toPx(), dy = 10.dp.toPx()); ring(2.dp.toPx(), pr) }
        "plano" -> { glow(Color(0x14111827), 12.dp.toPx(), dy = 6.dp.toPx()); ring(1.dp.toPx(), Color(0xFFE3E6EC)) }
        "holo" -> glow(Color(0x4D3C8CFF), 22.dp.toPx())
        "invierno" -> { glow(Color(0x593C78B4), 16.dp.toPx(), dy = 8.dp.toPx()); ring(3.dp.toPx(), Color(0xFFB9DDF5)) }
    }
}

private fun DrawScope.turf(pk: String, rad: Float, pr: Color, se: Color) {
    val W = size.width; val H = size.height
    when (pk) {
        "clasico" -> {
            bands(Color(0xFF0E8244), Color(0xFF13984F), 52.dp.toPx())
            var x = 0f; while (x < W + H * .14f) { drawLine(Color.White.copy(alpha = .045f), Offset(x, 0f), Offset(x - H * .14f, H), 2.dp.toPx()); x += 8.dp.toPx() }
            ell(W * .1f, -H * .03f, W * .58f, H * .22f, Color(0x61FFFFEC), .72f)
            ell(W * .9f, -H * .03f, W * .58f, H * .22f, Color(0x61FFFFEC), .72f)
            vignette(.52f, Color(0x8C00220F))
            inset(7.dp.toPx(), Color(0x66003418), rad)
            inset(2.dp.toPx(), Color.White.copy(alpha = .2f), rad)
        }
        "sol" -> {
            bands(Color(0xFF0E8244), Color(0xFF139A50), 48.dp.toPx())
            bands(Color(0x14000000), Color.Transparent, 44.dp.toPx(), vertical = true)
            vignette(.45f, Color(0xB3001E0E))
            rays(Offset(W / 2, H / 2), Color(0x29FFD278), 4f, 15f)
            ell(W / 2, H / 2, W * .3f, H * .16f, Color(0x80FFBE50), .75f)
            inset(2.dp.toPx(), Color(0x80FFD78C), rad)
        }
        "estadio" -> {
            bands(Color(0xFF0B6B37), Color(0xFF118A47), 46.dp.toPx())
            bands(Color(0x21000000), Color.Transparent, 46.dp.toPx(), vertical = true)
            vignette(.4f, Color(0xBF000C05), .6f, 1.2f)
            for ((cx, cy, a) in listOf(Triple(0f, 0f, .55f), Triple(W, 0f, .55f), Triple(0f, H, .4f), Triple(W, H, .4f))) ell(cx, cy, W * .45f, H * .26f, Color(0xEBF5FF).copy(alpha = a), .7f)
            inset(2.dp.toPx(), Color.White.copy(alpha = .25f), rad)
        }
        "tiza" -> {
            drawRect(Color(0xFF203B31))
            val rnd = java.util.Random(7); repeat(900) { drawCircle(Color.White.copy(alpha = .03f + rnd.nextFloat() * .05f), .6.dp.toPx() + rnd.nextFloat() * .8.dp.toPx(), Offset(rnd.nextFloat() * W, rnd.nextFloat() * H)) }
            ell(W * .3f, H * .3f, W * .4f, H * .18f, Color(0x12FFFFFF), .7f)
            ell(W * .7f, H * .72f, W * .35f, H * .16f, Color(0x0FFFFFFF), .7f)
            vignette(.5f, Color(0x80000000))
            inset(9.dp.toPx(), Color(0xFF6B4426), rad)
            inset(2.dp.toPx(), Color(0xFF3E2614), rad, 9.dp.toPx())
        }
        "neon" -> {
            bands(Color(0xFF0A1330), Color(0xFF0D1A3C), 52.dp.toPx())
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color(0x1F8A5CFF)))
            var y = 0f; while (y < H) { drawRect(Color.White.copy(alpha = .03f), Offset(0f, y), Size(W, 1.dp.toPx())); y += 3.dp.toPx() }
            ell(W / 2, H / 2, W * .6f, H * .3f, Color(0x33FF2E93), .7f)
            vignette(.6f, Color(0x2EFF2E93))
        }
        "copa" -> {
            bands(Color(0xFF17663B), Color(0xFF1C7445), 52.dp.toPx())
            rays(Offset(W / 2, H / 2), Color(0x0DFFF0C8), 10f, 20f)
            vignette(.48f, Color(0xBF3C0612))
            ell(W / 2, -H * .04f, W * .5f, H * .22f, Color(0x66FFE6A0), .72f)
            inset(7.dp.toPx(), Color(0xCC4A1020), rad)
            inset(2.dp.toPx(), Color(0xB3E2B84D), rad)
        }
        "club" -> {
            bands(Color(0xFF0E7840), Color(0xFF12894A), 52.dp.toPx())
            bands(pr.copy(alpha = .22f), se.copy(alpha = .08f), 34.dp.toPx(), vertical = true)
            vignette(.5f, Color(0x73000000))
            inset(7.dp.toPx(), se, rad)
            inset(4.dp.toPx(), pr, rad)
        }
        "plano" -> {
            drawRect(Color(0xFFE6ECE7))
            drawCircle(Color(0x333F8F5A), 56.dp.toPx(), Offset(W / 2, H / 2))
        }
        "holo" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF071735), Color(0xFF0A2048), Color(0xFF071735))))
            val g = 22.dp.toPx(); val gc = Color(0x1478C8FF)
            var x = 0f; while (x < W) { drawRect(gc, Offset(x, 0f), Size(1.dp.toPx(), H)); x += g }
            var y = 0f; while (y < H) { drawRect(gc, Offset(0f, y), Size(W, 1.dp.toPx())); y += g }
            ell(W / 2, H / 2, W * .7f, H * .4f, Color(0x383C8CFF), .7f)
            val c = Offset(W / 2, H / 2)
            drawArc(Brush.sweepGradient(0f to Color(0x4778DCFF), .153f to Color.Transparent, 1f to Color.Transparent, center = c), -70f, 55f, true, Offset(c.x - W, c.y - W), Size(W * 2, W * 2))
            drawCircle(Color(0x4078DCFF), 61.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            drawCircle(Color(0x2678DCFF), 91.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            inset(1.dp.toPx(), Color(0x7378C8FF), rad)
        }
        "invierno" -> {
            bands(Color(0xFF2E7D54), Color(0xFF358C5E), 52.dp.toPx())
            drawRect(Color(0x40DCF0FF))
            ell(W / 2, 0f, W * .6f, H * .09f, Color(0xF2FFFFFF), 1f, 0f)
            ell(W / 2, H, W * .6f, H * .09f, Color(0xF2FFFFFF), 1f, 0f)
            ell(0f, H / 2, W * .14f, H * .3f, Color(0xE6FFFFFF), 1f)
            ell(W, H / 2, W * .14f, H * .3f, Color(0xE6FFFFFF), 1f)
            inset(3.dp.toPx(), Color(0xE6FFFFFF), rad)
        }
    }
}

private fun DrawScope.decoUnder(pk: String, logo: ImageBitmap?) {
    val W = size.width; val H = size.height; val m = 13.dp.toPx()
    when (pk) {
        "sol" -> {
            drawCircle(Brush.radialGradient(0f to Color(0xBFFFC85A), .31f to Color(0xBFFFC85A), .32f to Color(0x40FF9632), .64f to Color(0x40FF9632), 1f to Color.Transparent, center = Offset(W / 2, m), radius = 110.dp.toPx()), 110.dp.toPx(), Offset(W / 2, m))
            drawCircle(Brush.radialGradient(0f to Color(0x73FFC85A), .32f to Color(0x73FFC85A), 1f to Color.Transparent, center = Offset(W / 2, H - m), radius = 80.dp.toPx()), 80.dp.toPx(), Offset(W / 2, H - m))
            if (logo != null) { val s = 64.dp.toPx().toInt(); drawImage(logo, IntOffset.Zero, IntSize(logo.width, logo.height), IntOffset((W / 2 - s / 2).toInt(), (H / 2 - s / 2).toInt()), IntSize(s, s), alpha = .9f) }
        }
        "estadio" -> clipRect(m, m, W - m, H - m) {
            for ((c, from) in listOf(Offset(m - W * .02f, m - H * .02f) to 132f, Offset(W - m + W * .02f, m - H * .02f) to 222f)) {
                val R = W * 2; drawArc(Color(0x24FFFFF0), from - 90f, 14f, true, Offset(c.x - R, c.y - R), Size(R * 2, R * 2))
            }
            for (x in listOf(m + 6.dp.toPx(), W - m - 6.dp.toPx())) { drawCircle(Brush.radialGradient(0f to Color.White, .33f to Color.White, .45f to Color(0x99FFFFFF), 1f to Color.Transparent, center = Offset(x, m + 6.dp.toPx()), radius = 9.dp.toPx()), 9.dp.toPx(), Offset(x, m + 6.dp.toPx())) }
        }
        "tiza" -> {
            val L = 18.dp.toPx(); val T = 18.dp.toPx(); val sx = (W - 2 * L) / 340f; val sy = (H - 2 * T) / 520f
            fun p(x: Float, y: Float) = Offset(L + x * sx, T + y * sy)
            val ch = Color(0x8CF5F5EB); val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))
            val st = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
            fun curve(a: Offset, b: Offset, c: Offset, d: Offset) = Path().apply { moveTo(a.x, a.y); cubicTo(b.x, b.y, c.x, c.y, d.x, d.y) }
            drawPath(curve(p(60f, 300f), p(40f, 230f), p(60f, 170f), p(90f, 120f)), ch, style = st)
            drawPath(curve(p(280f, 300f), p(300f, 220f), p(270f, 160f), p(250f, 110f)), ch, style = st)
            drawPath(Path().apply { moveTo(p(170f, 250f).x, p(170f, 250f).y); lineTo(p(170f, 150f).x, p(170f, 150f).y) }, ch, style = st)
            val sh = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round); val dp1 = 1.dp.toPx()
            fun head(x: Float, y: Float, pts: List<Pair<Float, Float>>) { val o = p(x, y); drawPath(Path().apply { moveTo(o.x + pts[0].first * dp1, o.y + pts[0].second * dp1); for (q in pts.drop(1)) lineTo(o.x + q.first * dp1, o.y + q.second * dp1) }, Color(0x99F5F5EB), style = sh) }
            head(82f, 128f, listOf(0f to 0f, 8f to -10f, 12f to 3f)); head(243f, 120f, listOf(0f to 0f, 7f to -11f, 13f to 1f)); head(162f, 158f, listOf(0f to 0f, 8f to -10f, 16f to 0f))
            val red = Color(0xA6FF786E); val xs = 14.dp.toPx()
            for ((x, y) in listOf(120f to 60f, 210f to 60f, 30f to 210f, 300f to 210f)) { val o = p(x, y); drawLine(red, o, Offset(o.x + xs, o.y + xs), 2.5.dp.toPx()); drawLine(red, Offset(o.x + xs, o.y), Offset(o.x, o.y + xs), 2.5.dp.toPx()) }
        }
        "neon" -> clipRect(m, m, W - m, H - m) {
            val top = H - m - (H - 2 * m) * .3f; val pc = Color(0x4D8A5CFF)
            var x = W / 2 - 14.dp.toPx(); while (x > m) x -= 28.dp.toPx()
            while (x < W - m) { drawRect(pc, Offset(x, top), Size(1.dp.toPx(), H - m - top)); x += 28.dp.toPx() }
            var y = H - m - 1.dp.toPx(); while (y > H - m - (H - 2 * m)) { drawRect(pc, Offset(m, y), Size(W - 2 * m, 1.dp.toPx())); y -= 16.dp.toPx() }
        }
        "copa" -> {
            val tw = 70.dp.toPx(); val th = 84.dp.toPx(); val ox = W / 2 - tw / 2; val oy = H / 2 - th / 2; val k = tw / 100f
            fun P(x: Float, y: Float) = Offset(ox + x * k, oy + y * (th / 120f))
            val g = Color(0x8CF1D27A)
            val cup = Path().apply { val a = P(28f, 10f); moveTo(a.x, a.y); P(72f, 10f).let { lineTo(it.x, it.y) }; P(72f, 28f).let { lineTo(it.x, it.y) }
                val c1 = P(72f, 48f); val c2 = P(62f, 60f); val e = P(50f, 62f); cubicTo(c1.x, c1.y, c2.x, c2.y, e.x, e.y)
                val d1 = P(38f, 60f); val d2 = P(28f, 48f); val e2 = P(28f, 28f); cubicTo(d1.x, d1.y, d2.x, d2.y, e2.x, e2.y); close() }
            drawPath(cup, g)
            drawArc(g, 90f, 180f, false, Offset(P(14f, 16f).x, P(14f, 16f).y), Size(20f * k, 24f * (th / 120f)), style = Stroke(5f * k))
            drawArc(g, -90f, 180f, false, Offset(P(66f, 16f).x, P(66f, 16f).y), Size(20f * k, 24f * (th / 120f)), style = Stroke(5f * k))
            drawRect(g, P(45f, 62f), Size(10f * k, 20f * (th / 120f)))
            drawRoundRect(g, P(32f, 82f), Size(36f * k, 8f * (th / 120f)), CornerRadius(2f * k))
            drawRoundRect(g, P(26f, 92f), Size(48f * k, 12f * (th / 120f)), CornerRadius(3f * k))
            val sc = Color(0xCCF1D27A)
            fun star(cx: Float, cy: Float, r: Float) { val pth = Path(); for (i in 0 until 10) { val rr = if (i % 2 == 0) r else r * .45f; val a = Math.toRadians((-90 + i * 36).toDouble()); val pt = Offset(cx + (rr * Math.cos(a)).toFloat(), cy + (rr * Math.sin(a)).toFloat()); if (i == 0) pth.moveTo(pt.x, pt.y) else pth.lineTo(pt.x, pt.y) }; pth.close(); drawPath(pth, sc) }
            val iw = W - 2 * m; val ih = H - 2 * m
            for ((fx, fy, s) in listOf(Triple(.08f, .03f, 7f), Triple(.92f, .03f, 7f), Triple(.3f, .01f, 5f), Triple(.7f, .01f, 5f), Triple(.08f, .97f, 7f), Triple(.92f, .97f, 7f))) star(m + iw * fx, m + ih * fy + (if (fy > .5f) -4.dp.toPx() else 6.dp.toPx()), s.dp.toPx())
        }
        "plano" -> { val iw = W - 2 * m; val ww = iw * .52f; val hh = 68.dp.toPx(); val c = Color(0x243F8F5A)
            drawRect(c, Offset(m + (iw - ww) / 2, m), Size(ww, hh)); drawRect(c, Offset(m + (iw - ww) / 2, H - m - hh), Size(ww, hh)) }
        "holo" -> { val c = Color(0xFF7CD8FF); val a = 6.dp.toPx(); val l = 18.dp.toPx(); val t = 2.dp.toPx()
            for ((x, y, sx, sy) in listOf(listOf(m + a, m + a, 1f, 1f), listOf(W - m - a, m + a, -1f, 1f), listOf(m + a, H - m - a, 1f, -1f), listOf(W - m - a, H - m - a, -1f, -1f))) {
                drawRect(c, Offset(if (sx > 0) x else x - l, if (sy > 0) y else y - t), Size(l, t)); drawRect(c, Offset(if (sx > 0) x else x - t, if (sy > 0) y else y - l), Size(t, l)) } }
    }
}

/** Marcas del campo (geometría de Helios) con el color y el brillo de cada campo. */
private fun DrawScope.lines(pk: String) {
    val W = size.width; val H = size.height
    val ln = when (pk) {
        "sol" -> Color(0xC7FFF6E1); "estadio" -> Color(0xBFFFFFFF); "tiza" -> Color(0xBFF0F4EC); "neon" -> Color(0xFF4DF6FF); "copa" -> Color(0xFFF1D27A)
        "club" -> Color(0xBFFFFFFF); "plano" -> Color(0x59111827); "holo" -> Color(0xD978D2FF); "invierno" -> Color(0xD9D62839); else -> Color.White.copy(alpha = .58f)
    }
    val glow: Color? = when (pk) { "neon" -> Color(0xFF00F0FF); "copa" -> Color(0xFFF1D27A); "holo" -> Color(0xFF78C8FF); else -> null }
    val m = 13.dp.toPx(); val L = m; val T = m; val R = W - m; val B = H - m; val iw = R - L; val lw = 2.dp.toPx()
    val a68 = 68.dp.toPx(); val a28 = 28.dp.toPx(); val rr = 34.dp.toPx(); val th0 = Math.toDegrees(asin(20.0 / 34.0)).toFloat()
    val box = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(L + 1.25.dp.toPx(), T + 1.25.dp.toPx(), R - 1.25.dp.toPx(), B - 1.25.dp.toPx(), CornerRadius(10.dp.toPx()))) }
    val mk = Path()
    fun seg(x0: Float, y0: Float, x1: Float, y1: Float) { mk.moveTo(x0, y0); mk.lineTo(x1, y1) }
    for (top in listOf(true, false)) {
        for ((fx, len) in listOf(.24f to a68, .76f to a68, .38f to a28, .62f to a28)) { val x = L + (iw - lw) * fx + lw / 2; if (top) seg(x, T, x, T + len) else seg(x, B, x, B - len) }
        for ((wf, d) in listOf(.52f to a68, .24f to a28)) { val ww = iw * wf; val y = if (top) T + d + lw / 2 else B - d - lw / 2; seg(L + (iw - ww) / 2, y, L + (iw - ww) / 2 + ww, y) }
        val cy = if (top) T + 48.dp.toPx() else B - 48.dp.toPx()
        mk.arcTo(Rect(Offset(W / 2, cy), rr), if (top) th0 else 180f + th0, 180f - 2 * th0, true)
    }
    for ((c, st) in listOf(Offset(L, T) to 0f, Offset(R, T) to 90f, Offset(L, B) to 270f, Offset(R, B) to 180f)) mk.arcTo(Rect(c, 12.dp.toPx()), st, 90f, true)
    val ctr = Path().apply { moveTo(L, H / 2); lineTo(R, H / 2); addOval(Rect(Offset(W / 2, H / 2), 42.dp.toPx())) }
    val neon = pk == "neon"
    if (glow != null) for ((a, w) in listOf(.18f to 7.dp.toPx(), .4f to 3.dp.toPx())) {
        drawPath(box, glow.copy(alpha = a), style = Stroke(2.5.dp.toPx() + w)); drawPath(mk, glow.copy(alpha = a), style = Stroke(lw + w))
        if (!neon) drawPath(ctr, glow.copy(alpha = a), style = Stroke(lw + w))
    }
    if (pk == "sol") for ((a, w) in listOf(.25f to 8.dp.toPx(), .5f to 3.dp.toPx())) drawPath(ctr, Color(0xFFFFB446).copy(alpha = a), style = Stroke(lw + w))
    drawPath(box, ln, style = Stroke(2.5.dp.toPx()))
    drawPath(mk, ln, style = Stroke(lw))
    if (!neon) { drawPath(ctr, ln, style = Stroke(lw)); drawCircle(ln, 3.5.dp.toPx(), Offset(W / 2, H / 2)) }
    for (top in listOf(true, false)) {
        drawCircle(ln, 2.9.dp.toPx(), Offset(W / 2, if (top) T + 48.dp.toPx() else B - 48.dp.toPx()))
        // portería y red
        val gy = if (top) T - 3.dp.toPx() else B - 1.dp.toPx()
        drawRect(Color.White.copy(alpha = .95f), Offset(W / 2 - 20.dp.toPx(), gy), Size(40.dp.toPx(), 4.dp.toPx()))
        val ny = if (top) T + 1.dp.toPx() else B - 10.dp.toPx()
        clipRect(W / 2 - 20.dp.toPx(), ny, W / 2 + 20.dp.toPx(), ny + 9.dp.toPx()) { var q = -20.dp.toPx(); while (q < 40.dp.toPx()) { drawLine(Color.White.copy(alpha = .38f), Offset(W / 2 - 20.dp.toPx() + q, ny + 9.dp.toPx()), Offset(W / 2 - 20.dp.toPx() + q + 9.dp.toPx(), ny), 1.dp.toPx()); q += 4.dp.toPx() * 1.414f } }
    }
    // neón sin animación (tests o animaciones apagadas): la línea central se dibuja en PitchMotion siempre
}

/** Muestra pequeña de cada campo para el selector del perfil (.pk-pv de la web). */
@Composable
fun PitchSwatch(k: String, modifier: Modifier) {
    val pr = Th.club?.sun?.getOrNull(0) ?: Color(0xFFC8102E)
    Canvas(modifier) {
        val W = size.width; val H = size.height
        var pl = Color.White.copy(alpha = .6f)
        when (k) {
            "auto" -> { drawRect(Color(0xFF0E8244)); drawPath(Path().apply { moveTo(W, 0f); lineTo(W, H); lineTo(0f, H); close() }, Color(0xFF0A1330)); pl = Color.White.copy(alpha = .7f) }
            "clasico" -> { var y = 0f; var i = 0; while (y < H) { drawRect(if (i % 2 == 0) Color(0xFF0E8244) else Color(0xFF13984F), Offset(0f, y), Size(W, 9.dp.toPx())); y += 9.dp.toPx(); i++ } }
            "sol" -> { drawRect(Color(0xFF0E8244)); drawCircle(Brush.radialGradient(listOf(Color(0xB3FFBE50), Color.Transparent), Offset(W / 2, H / 2), W * .35f), W * .35f, Offset(W / 2, H / 2)); pl = Color(0xD9FFE6B4) }
            "estadio" -> { drawRect(Color(0xFF0B6B37)); for (x in listOf(0f, W)) drawCircle(Brush.radialGradient(listOf(Color(0x99EBF5FF), Color.Transparent), Offset(x, 0f), W * .45f), W * .45f, Offset(x, 0f)) }
            "tiza" -> { drawRect(Color(0xFF203B31)); pl = Color(0xB3F0F4EC) }
            "neon" -> { drawRect(Color(0xFF0A1330)); pl = Color(0xFF4DF6FF) }
            "copa" -> { var y = 0f; var i = 0; while (y < H) { drawRect(if (i % 2 == 0) Color(0xFF17663B) else Color(0xFF1C7445), Offset(0f, y), Size(W, 9.dp.toPx())); y += 9.dp.toPx(); i++ }; pl = Color(0xFFF1D27A) }
            "club" -> { drawRect(Color(0xFF0E7840)); var x = 0f; while (x < W) { drawRect(pr.copy(alpha = .4f), Offset(x, 0f), Size(8.dp.toPx(), H)); x += 16.dp.toPx() } }
            "plano" -> { drawRect(Color(0xFFE6ECE7)); pl = Color(0x66111827) }
            "holo" -> { drawRect(Color(0xFF0A2048)); pl = Color(0xE678D2FF) }
            "invierno" -> { drawRect(Color(0xFF2E7D54)); drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), Offset(W / 2, 0f), W * .4f), W * .4f, Offset(W / 2, 0f)); pl = Color(0xE6D62839) }
        }
        val m = 5.dp.toPx(); val w = 1.5.dp.toPx()
        drawRoundRect(pl, Offset(m, m), Size(W - 2 * m, H - 2 * m), CornerRadius(4.dp.toPx()), style = Stroke(w))
        drawLine(pl, Offset(m, H / 2), Offset(W - m, H / 2), w)
        drawCircle(pl, 7.75.dp.toPx(), Offset(W / 2, H / 2), style = Stroke(w))
    }
}
