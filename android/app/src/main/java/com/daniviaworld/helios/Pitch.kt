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
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.runtime.key
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Campo (.pitch de la web, data-pitch): cada tema trae su campo y el perfil deja elegir otro.
 * "clasico" es el césped de siempre de Helios (sin cambios).
 */
@Composable
fun Pitch(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    val pk = pitchKey()
    val rad = when (pk) { "tiza" -> 14.dp; "plano" -> 22.dp; "pixel" -> 8.dp; "punk" -> 10.dp; else -> 30.dp }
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
        if (pk in ANIM) key(pk) { PitchMotion(pk, Modifier.matchParentSize()) }
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 30.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(22.dp), content = content)
    }
}

/** Capas con movimiento (neón: luz que barre y línea central que parpadea; invierno: nieve). Quietas si las animaciones están apagadas. */
@Composable
private fun PitchMotion(pk: String, modifier: Modifier) {
    val dur = when (pk) { "neon" -> 4000; "lluvia" -> 550; "galaxia" -> 60000; "gala" -> 6000; "playa" -> 4000; "cuantico" -> 5000; else -> 9000 }
    val tr = if (Fx.on) rememberInfiniteTransition(label = "pitch") else null
    val st = tr?.animateFloat(0f, 1f, infiniteRepeatable(tween(dur, easing = LinearEasing), RepeatMode.Restart), label = "pk")
    val sw = tr?.animateFloat(0f, 1f, infiniteRepeatable(tween(if (pk == "roja") 2600 else 3200, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "tw")
    Canvas(modifier) {
        val t = st?.value ?: 0f; val tw = sw?.value ?: 1f
        val f = if (pk == "neon" && st != null) flick(t) else 1f
        val W = size.width; val H = size.height; val m = 13.dp.toPx()
        clipRect(m, m, W - m, H - m) {
            if (pk in NEWMO) newMotion(pk, t, tw, m) else if (pk == "neon") {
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
private val ANIM = setOf("neon", "invierno", "lluvia", "galaxia", "gala", "playa", "roja", "cuantico")
private val NEWMO = setOf("lluvia", "galaxia", "gala", "playa", "roja", "cuantico")
private fun pp(d: String): Path = PathParser().parsePathString(d).toPath()
private val WAVE_T by lazy { pp("M0 0h80v12c-10 0-10 8-20 8s-10-8-20-8-10 8-20 8S10 12 0 12z") }
private val WAVE_TL by lazy { pp("M0 12c10 0 10 8 20 8s10-8 20-8 10 8 20 8 10-8 20-8") }
private val WAVE_B by lazy { pp("M0 26h80V14c-10 0-10-8-20-8s-10 8-20 8-10-8-20-8S10 14 0 14z") }
private val WAVE_BL by lazy { pp("M0 14c10 0 10-8 20-8s10 8 20 8 10-8 20-8 10 8 20 8") }
private val MARBLE by lazy { listOf(
    Triple("M-10 60C60 40 90 110 150 90S250 20 320 50", Color(0x1AF0E6D2), 1.4f), Triple("M-10 70C70 55 95 120 160 100", Color(0x38E9C66B), .8f),
    Triple("M-20 230C40 200 80 260 140 250S230 180 320 210", Color(0x17F0E6D2), 2f), Triple("M60 240C100 300 180 280 220 330S300 380 330 360", Color(0x2EE9C66B), .9f),
    Triple("M-10 400C50 370 110 430 170 400S260 350 320 380", Color(0x14F0E6D2), 1.6f), Triple("M120 -10C130 40 100 70 130 120", Color(0x24E9C66B), .7f),
    Triple("M200 300C220 340 190 380 230 470", Color(0x12F0E6D2), 1.2f)).map { Triple(pp(it.first), it.second, it.third) } }
private val SPLAT_F by lazy { listOf(pp("M40 80c20-30 60-20 55 10s30 25 10 40-50 10-55-15-30-10-10-35z") to Color(0xFFFF2BD6), pp("M230 300c25-20 55 0 45 25s20 30-5 40-45-5-45-25-15-25 5-40z") to Color(0xFFB6FF00), pp("M210 60l18 40-10 2 14 34-30-38 11-2-15-34z") to Color(0xFFFFE600)) }
private val SPLAT_S by lazy { listOf(Triple(pp("M60 360l10 22 24 2-18 15 6 24-22-13-21 13 6-24-18-15 24-2z"), Color.White, 3f), Triple(pp("M150 200q20-10 40 0t40 0"), Color(0xFFB6FF00), 4f), Triple(pp("M20 250l40 30M60 250l-40 30"), Color(0xFFFF2BD6), 5f)) }
private fun starPath(cx: Float, cy: Float, r: Float, ins: Float = .45f): Path { val pth = Path(); for (i in 0 until 10) { val rr = if (i % 2 == 0) r else r * ins; val a = Math.toRadians((-90 + i * 36).toDouble()); val x = cx + (rr * Math.cos(a)).toFloat(); val y = cy + (rr * Math.sin(a)).toFloat(); if (i == 0) pth.moveTo(x, y) else pth.lineTo(x, y) }; pth.close(); return pth }
private fun hue(c: Color, deg: Float): Color { val hsv = FloatArray(3); android.graphics.Color.colorToHSV(android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()), hsv); hsv[0] = (hsv[0] + deg) % 360f; return Color(android.graphics.Color.HSVToColor(hsv)).copy(alpha = c.alpha) }

/** Capas con movimiento de los campos nuevos (pdeco de la web). t: bucle; tw: ida y vuelta. Con t=0 y tw=1 quedan quietas. */
private fun DrawScope.newMotion(pk: String, t: Float, tw: Float, m: Float) {
    val W = size.width; val H = size.height; val d = 1.dp.toPx()
    when (pk) {
        "lluvia" -> {
            val streaks = listOf(floatArrayOf(10f, 2f, -4f, 16f), floatArrayOf(33f, 26f, -4f, 16f), floatArrayOf(52f, 8f, -4f, 16f), floatArrayOf(20f, 50f, -4f, 16f), floatArrayOf(46f, 56f, -4f, 16f), floatArrayOf(4f, 70f, -3f, 10f))
            val c = Color(0x6ECDE4FF)
            for ((sc, ox0, oy0, dx, dy) in listOf(floatArrayOf(1f, 0f, 0f, -16f, 80f), floatArrayOf(.75f, 22f, 30f, 10f, 60f))) {
                val tw0 = 60f * sc * d; val th0 = 80f * sc * d
                val ox = ((ox0 * d + t * dx * d) % tw0 + tw0) % tw0 - tw0; val oy = ((oy0 * d + t * dy * d) % th0 + th0) % th0 - th0
                var ty = oy; while (ty < H) { var tx = ox; while (tx < W) {
                    for (q in streaks) drawLine(c, Offset(tx + q[0] * sc * d, ty + q[1] * sc * d), Offset(tx + (q[0] + q[2]) * sc * d, ty + (q[1] + q[3]) * sc * d), 1.3f * d, StrokeCap.Round)
                    tx += tw0 }; ty += th0 }
            }
        }
        "galaxia" -> {
            val a = .55f + .45f * tw
            val dots = listOf(floatArrayOf(12f, 18f, 1.3f, 1f), floatArrayOf(48f, 70f, .9f, .7f), floatArrayOf(90f, 24f, 1.6f, 1f), floatArrayOf(130f, 60f, 1f, .8f), floatArrayOf(70f, 118f, 1.4f, 1f), floatArrayOf(20f, 100f, .8f, .6f), floatArrayOf(112f, 132f, 1.1f, .8f), floatArrayOf(140f, 8f, .8f, .6f))
            fun spark(x: Float, y: Float, r: Float, al: Float) { val p = Path().apply { moveTo(x, y - r); lineTo(x + r * .35f, y - r * .35f); lineTo(x + r, y); lineTo(x + r * .35f, y + r * .35f); lineTo(x, y + r); lineTo(x - r * .35f, y + r * .35f); lineTo(x - r, y); lineTo(x - r * .35f, y - r * .35f); close() }; drawPath(p, Color.White.copy(alpha = al)) }
            for ((sc, ox0, oy0, dx, dy) in listOf(floatArrayOf(1f, 0f, 0f, 150f, 300f), floatArrayOf(.6f, 70f, 40f, -20f, 220f))) {
                val tl = 150f * sc * d
                val ox = ((ox0 * d + t * dx * d) % tl + tl) % tl - tl; val oy = ((oy0 * d + t * dy * d) % tl + tl) % tl - tl
                var ty = oy; while (ty < H) { var tx = ox; while (tx < W) {
                    for (q in dots) drawCircle(Color.White.copy(alpha = q[3] * a * .9f), q[2] * sc * d, Offset(tx + q[0] * sc * d, ty + q[1] * sc * d))
                    spark(tx + 100f * sc * d, ty + 96.6f * sc * d, 4.6f * sc * d, .95f * a); spark(tx + 34f * sc * d, ty + 43.5f * sc * d, 3.5f * sc * d, .85f * a)
                    tx += tl }; ty += tl }
            }
        }
        "gala" -> {
            val pos = when { t < .35f -> 1f; t > .75f -> 0f; else -> 1f - androidx.compose.animation.core.FastOutSlowInEasing.transform((t - .35f) / .4f) }
            val iw = W - 2 * m; val cx = m + 1.5f * iw - 2f * iw * pos; val hw = .27f * iw
            rotate(25f, Offset(cx, H / 2)) { drawRect(Brush.horizontalGradient(0f to Color.Transparent, .5f to Color(0x29FFE8AA), 1f to Color.Transparent, startX = cx - hw, endX = cx + hw), Offset(cx - hw, -H), Size(2 * hw, H * 3)) }
        }
        "playa" -> {
            val tl = 80f * d; val th = 26f * d; val sc = d
            for (top in listOf(true, false)) {
                val y = if (top) m else H - m - th
                var x = ((if (top) t else -t) * tl) % tl - tl
                while (x < W) { translate(x, y) { scale(sc, sc, Offset.Zero) {
                    drawPath(if (top) WAVE_T else WAVE_B, Color(0xD924AAC8)); drawPath(if (top) WAVE_TL else WAVE_BL, Color(0xE6FFFFFF), style = Stroke(2.4f)) } }
                    x += tl }
            }
        }
        "roja" -> {
            val iw = W - 2 * m; val ih = H - 2 * m; val bw = 120f * d; val bh = 45f * d
            val left = m + (iw - bw) * .16f; val top = m + ih - bh - 30f * d
            val k = 1.5f * d
            for (sx in listOf(-14f, 14f)) {
                val c = Offset(left + (40f + sx) * k, top + 15f * k); val r = 12f * k
                for (i in 1..4) drawPath(starPath(c.x, c.y, r + (2f + 7f * tw) * d * i / 4f, .49f), Color(0xFFFFD23F).copy(alpha = (.1f + .14f * tw) / i))
                val sp = starPath(c.x, c.y, r, .49f)
                drawPath(sp, Color(0xFFFFD23F)); drawPath(sp, Color(0xFFB8860B), style = Stroke(.8f * k))
            }
        }
        "cuantico" -> {
            val iw = W - 2 * m
            val x0 = m + .6f * iw * (-1f + 3.5f * t); val bw = .4f * iw
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x2E7DFFF0), Color.Transparent), startX = x0, endX = x0 + bw), Offset(x0, m), Size(bw, H - 2 * m))
            val h = 360f * t; val c = Offset(W / 2, H / 2); val k = 1.25f * d
            val orb = hue(Color(0x8C78FFF0), h); val cy = hue(Color(0xFF7DFFF0), h); val mg = hue(Color(0xFFFF4FD8), h)
            for (a in listOf(0f, 60f, 120f)) rotate(a, c) { drawOval(orb, Offset(c.x - 52f * k, c.y - 16f * k), Size(104f * k, 32f * k), style = Stroke(1.1f * k)) }
            drawCircle(cy, 5f * k, c); drawCircle(mg, 2.6f * k, Offset(c.x + 52f * k, c.y)); drawCircle(mg, 2.6f * k, Offset(c.x - 26f * k, c.y - 45f * k)); drawCircle(cy, 2.6f * k, Offset(c.x - 26f * k, c.y + 45f * k))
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
/** repeating-linear-gradient en ángulo (grados CSS): franjas de "on" cada "every". */
private fun DrawScope.stripes(deg: Float, col: Color, on: Float, every: Float) {
    val W = size.width; val H = size.height; val D = sqrt(W * W + H * H)
    rotate(deg, Offset(W / 2, H / 2)) { var y = H / 2 - D; while (y < H / 2 + D) { drawRect(col, Offset(W / 2 - D, y), Size(2 * D, on)); y += every } }
}
/** Tramo p1..p2 (0..1) de un linear-gradient en ángulo (grados CSS). */
private fun DrawScope.band(deg: Float, col: Color, p1: Float, p2: Float) {
    val W = size.width; val H = size.height; val D = sqrt(W * W + H * H); val a = Math.toRadians(deg.toDouble())
    val lg = (abs(W * sin(a)) + abs(H * cos(a))).toFloat()
    rotate(deg, Offset(W / 2, H / 2)) { drawRect(col, Offset(W / 2 - D, H / 2 + lg / 2 - p2 * lg), Size(2 * D, (p2 - p1) * lg)) }
}
private fun DrawScope.svgScaled(block: DrawScope.() -> Unit) = scale(size.width / 300f, size.height / 460f, Offset.Zero) { block() }
private fun DrawScope.inset(w: Float, col: Color, rad: Float, at: Float = 0f) {
    drawRoundRect(col, Offset(at + w / 2, at + w / 2), Size(size.width - 2 * at - w, size.height - 2 * at - w), CornerRadius(max(0f, rad - at - w / 2)), style = Stroke(w))
}

private fun DrawScope.outerGlow(pk: String, rad: Float, pr: Color) {
    fun ring(w: Float, col: Color, at: Float = 0f) = drawRoundRect(col, Offset(-at - w / 2, -at - w / 2), Size(size.width + 2 * at + w, size.height + 2 * at + w), CornerRadius(rad + at + w / 2), style = Stroke(w))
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
        "rombos" -> for (i in 1..8) drawRoundRect(Color(0xFF03542A).copy(alpha = .055f), Offset(-i * 2f, 10.dp.toPx() + i * 1.5f), Size(size.width + i * 4f, size.height), CornerRadius(rad + i * 2))
        "atardecer" -> { glow(Color(0x735A1E50), 18.dp.toPx(), dy = 12.dp.toPx()); glow(Color(0x66FF6E3C), 30.dp.toPx()); ring(2.dp.toPx(), Color(0x8CFF8C50)) }
        "lluvia" -> { glow(Color(0x99000A19), 18.dp.toPx(), dy = 10.dp.toPx()); ring(3.dp.toPx(), Color(0xFF1B2838)) }
        "galaxia" -> { glow(Color(0x332878FF), 40.dp.toPx()); glow(Color(0x737846FF), 22.dp.toPx()); ring(2.dp.toPx(), Color(0x808C5AFF)) }
        "gala" -> { glow(Color(0x8C000000), 18.dp.toPx(), dy = 12.dp.toPx()); glow(Color(0x4DE9C66B), 20.dp.toPx()); ring(2.dp.toPx(), Color(0xFF8C6A22)) }
        "playa" -> { glow(Color(0x591E78A0), 16.dp.toPx(), dy = 9.dp.toPx()); ring(3.dp.toPx(), Color(0xFF2BA9C9)) }
        "pixel" -> { val g = 12.dp.toPx(); val o = 8.dp.toPx(); drawRect(Color(0x59000000), Offset(-g + o, -g + o), Size(size.width + 2 * g, size.height + 2 * g))
            val w = 4.dp.toPx(); for ((i, c) in listOf(Color(0xFF1B4D2A), Color(0xFFF8F9FA), Color(0xFF212529)).withIndex()) drawRect(c, Offset(-w * (i + 1) + w / 2, -w * (i + 1) + w / 2), Size(size.width + 2 * w * (i + 1) - w, size.height + 2 * w * (i + 1) - w), style = Stroke(w)) }
        "roja" -> { glow(Color(0x66000000), 18.dp.toPx(), dy = 12.dp.toPx()); glow(Color(0x73C60B1E), 30.dp.toPx()); ring(2.dp.toPx(), Color(0xFFFFC400)) }
        "punk" -> { val s = 6.dp.toPx(); drawRoundRect(Color(0x99B6FF00), Offset(0f, 0f), Size(size.width + 2 * s, size.height + 2 * s), CornerRadius(rad + s))
            ring(3.dp.toPx(), Color(0xFF111111)); ring(3.dp.toPx(), Color(0xFFFF2BD6), 3.dp.toPx()) }
        "cuantico" -> { glow(Color(0x33DC00C8), 60.dp.toPx(), steps = 10); glow(Color(0x5900E6D2), 30.dp.toPx()); ring(2.dp.toPx(), Color(0x73FF4FD8)) }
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
        "rombos" -> {
            drawRect(Color(0xFF11904B))
            stripes(-45f, Color(0x29002812), 30.dp.toPx(), 60.dp.toPx())
            stripes(45f, Color(0x13FFFFFF), 30.dp.toPx(), 60.dp.toPx())
            vignette(.5f, Color(0x99001E0E))
            ell(W * .08f, -H * .03f, W * .55f, H * .2f, Color(0x66FFFFEC), .72f)
            ell(W * .92f, -H * .03f, W * .55f, H * .2f, Color(0x66FFFFEC), .72f)
            inset(7.dp.toPx(), Color(0x66003418), rad)
            inset(2.dp.toPx(), Color(0x38FFFFFF), rad)
        }
        "atardecer" -> {
            bands(Color(0xFF2E7B3A), Color(0xFF37884A), 52.dp.toPx())
            vignette(.5f, Color(0x8C280A1E))
            stripes(118f, Color(0x24280A28), 70.dp.toPx(), 150.dp.toPx())
            drawRect(Brush.verticalGradient(0f to Color(0x52FF6E3C), .35f to Color(0x1FFFA05A), .55f to Color.Transparent, .82f to Color(0x2E6E288C), 1f to Color(0x6B46146E)))
            ell(W / 2, -H * .06f, W * .7f, H * .26f, Color(0xB3FFB060), .8f)
            inset(2.dp.toPx(), Color(0x73FFC88C), rad)
        }
        "lluvia" -> {
            bands(Color(0xFF0A5530), Color(0xFF0D6439), 52.dp.toPx())
            vignette(.45f, Color(0xB3020C16))
            drawRect(Brush.verticalGradient(0f to Color(0x3382AAE6), .35f to Color.Transparent, 1f to Color(0x4D0A192D)))
            ell(W * .58f, H * .84f, W * .26f, H * .08f, Color(0x24AACDFF), 1f)
            ell(W * .72f, H * .4f, W * .18f, H * .06f, Color(0x24AACDFF), 1f)
            ell(W * .3f, H * .64f, W * .22f, H * .07f, Color(0x29AACDFF), 1f)
            ell(W * .82f, H * .3f, W * .07f, H * .45f, Color(0x38D7E8FF), 1f)
            ell(W * .18f, H * .3f, W * .07f, H * .45f, Color(0x38D7E8FF), 1f)
            inset(2.dp.toPx(), Color(0x4DBED7FF), rad)
        }
        "galaxia" -> {
            drawRect(Brush.linearGradient(listOf(Color(0xFF130A3A), Color(0xFF080520), Color(0xFF0B0E33)), start = Offset(W * .3f, 0f), end = Offset(W * .7f, H)))
            vignette(.45f, Color(0xBF02000C))
            ell(W * .22f, H * .8f, W * .28f, H * .14f, Color(0x2E50E6FF), .75f)
            ell(W * .62f, H * .42f, W * .3f, H * .16f, Color(0x47FF50BE), .75f)
            ell(W * .76f, H * .72f, W * .48f, H * .26f, Color(0x732882FF), .72f)
            ell(W * .28f, H * .28f, W * .45f, H * .26f, Color(0x809646FF), .72f)
            inset(1.5.dp.toPx(), Color(0x8CC8AAFF), rad)
        }
        "gala" -> {
            bands(Color(0xFF121214), Color(0xFF17171A), 52.dp.toPx())
            svgScaled { for ((p, c, w) in MARBLE) drawPath(p, c, style = Stroke(w, cap = StrokeCap.Round)) }
            vignette(.45f, Color(0xB3000000))
            ell(W / 2, -H * .04f, W * .6f, H * .22f, Color(0x38FFDC8C), .72f)
            inset(2.dp.toPx(), Color(0xFFC9A24A), rad); inset(4.dp.toPx(), Color(0xFF0A0A0B), rad, 2.dp.toPx()); inset(1.dp.toPx(), Color(0x8CE9C66B), rad, 6.dp.toPx())
        }
        "playa" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF1D9A2), Color(0xFFE6C483))))
            val rnd = java.util.Random(11); repeat(1400) { drawCircle(Color(0xFF734D1A).copy(alpha = .06f + rnd.nextFloat() * .14f), .5.dp.toPx() + rnd.nextFloat() * .7.dp.toPx(), Offset(rnd.nextFloat() * W, rnd.nextFloat() * H)) }
            val rc = Offset(W * .3f, H * .6f); scale(1f, H / W, rc) { var r = 3.dp.toPx(); while (r < W * 1.6f) { drawCircle(Color(0x12A06E28), r, rc, style = Stroke(6.dp.toPx())); r += 18.dp.toPx() } }
            vignette(.55f, Color(0x59965F1E))
            ell(W * .8f, H * .3f, W * .4f, H * .16f, Color(0x73FFFFF0), .75f)
            inset(3.dp.toPx(), Color(0xB3FFFFFF), rad)
        }
        "pixel" -> {
            val q = 4.dp.toPx(); val tl = 4 * q
            val dots = listOf(0 to 0, 2 to 1, 1 to 2, 3 to 3, 3 to 0, 0 to 3); val cs = listOf(Color(0xFF37B24D), Color(0xFF2B8A3E), Color(0xFF40C057), Color(0xFF2B8A3E), Color(0xFF37B24D), Color(0xFF37B24D))
            drawRect(Color(0xFF2F9E44))
            var ty = 0f; while (ty < H) { var tx = 0f; while (tx < W) { for ((i, d) in dots.withIndex()) drawRect(cs[i], Offset(tx + d.first * q, ty + d.second * q), Size(q, q)); tx += tl }; ty += tl }
            bands(Color(0x17000000), Color.Transparent, 48.dp.toPx())
        }
        "roja" -> {
            bands(Color(0xFF0F7F42), Color(0xFF14904B), 52.dp.toPx())
            vignette(.5f, Color(0x8C280006))
            band(118f, Color(0x47C60B1E), .3f, .4f); band(118f, Color(0x42FFC400), .4f, .6f); band(118f, Color(0x47C60B1E), .6f, .7f)
            ell(W / 2, H / 2, W * .4f, H * .18f, Color(0x40FFD23F), .75f)
            inset(3.dp.toPx(), Color(0xFFC60B1E), rad); inset(4.dp.toPx(), Color(0xFFFFC400), rad, 3.dp.toPx()); inset(3.dp.toPx(), Color(0xFFC60B1E), rad, 7.dp.toPx())
        }
        "punk" -> {
            bands(Color(0xFF17151C), Color(0xFF1D1A23), 52.dp.toPx())
            vignette(.45f, Color(0xB3000000))
            var x = 0f; while (x < W) { drawRect(Color(0x06FFFFFF), Offset(x, 0f), Size(2.dp.toPx(), H)); x += 7.dp.toPx() }
            svgScaled {
                for ((p, c) in SPLAT_F) drawPath(p, c.copy(alpha = .55f))
                for ((cx, cy, r, c) in listOf(listOf(110f, 70f, 5f, 0), listOf(30f, 140f, 3f, 0), listOf(200f, 290f, 4f, 1), listOf(285f, 380f, 6f, 1))) drawCircle((if (c == 0) Color(0xFFFF2BD6) else Color(0xFFB6FF00)).copy(alpha = .55f), r as Float, Offset(cx as Float, cy as Float))
                for ((p, c, w) in SPLAT_S) drawPath(p, c.copy(alpha = .55f), style = Stroke(w, cap = StrokeCap.Round))
            }
            inset(3.dp.toPx(), Color(0xFF111111), rad); inset(2.dp.toPx(), Color(0xFFB6FF00), rad, 3.dp.toPx())
        }
        "cuantico" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF03141A), Color(0xFF061E26), Color(0xFF03141A))))
            vignette(.45f, Color(0xCC00040A))
            ell(W * .7f, H * .65f, W * .4f, H * .22f, Color(0x38DC00C8), .75f)
            ell(W * .3f, H * .35f, W * .4f, H * .22f, Color(0x4000DCC8), .75f)
            val D = sqrt(W * W + H * H); val st = 14.dp.toPx()
            for ((c, col) in listOf(Offset(W * .7f, H * .65f) to Color(0x14FF4FD8), Offset(W * .3f, H * .35f) to Color(0x177DFFF0))) { var r = .5.dp.toPx(); while (r < D) { drawCircle(col, r, c, style = Stroke(1.dp.toPx())); r += st } }
            inset(1.5.dp.toPx(), Color(0x997DFFF0), rad)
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
        "atardecer" -> clipRect(m, m, W - m, H - m) {
            val c = Offset(W / 2, m - 4.dp.toPx()); val r = 70.dp.toPx(); val f = 1f / 70f
            drawCircle(Brush.radialGradient(0f to Color(0xFFFFF1C4), 20 * f to Color(0xFFFFF1C4), 21 * f to Color(0xD9FFC86E), 26 * f to Color(0xD9FFC86E), 27 * f to Color(0x59FF9650), 46 * f to Color(0x59FF9650), 1f to Color.Transparent, center = c, radius = r), r, c)
            val iw = W - 2 * m; val pw = 2.dp.toPx()
            for (fx in listOf(.12f, .88f)) drawRect(Color(0x803C1432), Offset(m + (iw - pw) * fx, m), Size(pw, 34.dp.toPx()))
        }
        "gala" -> drawCircle(Color(0x29E9C66B), 42.dp.toPx(), Offset(W / 2, H / 2))
        "pixel" -> { val s = 6.dp.toPx(); val o = 8.dp.toPx(); drawRect(Color(0xFFFFD43B), Offset(m + o, m + o), Size(s, s)); drawRect(Color(0xFFFFD43B), Offset(W - m - o - s, H - m - o - s), Size(s, s)) }
        "punk" -> { val step = 22.dp.toPx(); for (y in listOf(m + 8.dp.toPx(), H - m - 8.dp.toPx())) { var x = m + 11.dp.toPx(); while (x < W - m) { drawCircle(Color(0xFF6C757D), 3.3.dp.toPx(), Offset(x, y)); drawCircle(Color(0xFFE9ECEF), 2.5.dp.toPx(), Offset(x, y)); x += step } } }
    }
}

/** Marcas del campo (geometría de Helios) con el color y el brillo de cada campo. */
private fun DrawScope.lines(pk: String) {
    val W = size.width; val H = size.height
    val ln = when (pk) {
        "sol" -> Color(0xC7FFF6E1); "estadio" -> Color(0xBFFFFFFF); "tiza" -> Color(0xBFF0F4EC); "neon" -> Color(0xFF4DF6FF); "copa" -> Color(0xFFF1D27A)
        "club" -> Color(0xBFFFFFFF); "plano" -> Color(0x59111827); "holo" -> Color(0xD978D2FF); "invierno" -> Color(0xD9D62839)
        "rombos" -> Color(0xB8FFFFFF); "atardecer" -> Color(0xD1FFECD6); "lluvia" -> Color(0xC7EBF4FF); "galaxia" -> Color(0xE0E8DEFF); "gala" -> Color(0xFFE9C66B)
        "playa" -> Color(0xD91460BE); "pixel" -> Color(0xFFF8F9FA); "roja" -> Color(0xD9FFF8E1); "punk" -> Color(0xFFFF2BD6); "cuantico" -> Color(0xD97DFFF0); else -> Color.White.copy(alpha = .58f)
    }
    val glow: Color? = when (pk) { "neon" -> Color(0xFF00F0FF); "copa" -> Color(0xFFF1D27A); "holo" -> Color(0xFF78C8FF); "atardecer" -> Color(0xFFFFAA64); "galaxia" -> Color(0xFF9660FF); "gala" -> Color(0xFFE9C66B); "punk" -> Color(0xFFFF2BD6); "cuantico" -> Color(0xFF00E6D2); else -> null }
    val cln = when (pk) { "punk" -> Color(0xFFB6FF00); "cuantico" -> Color(0xFFFF4FD8); else -> ln }
    val cglow: Color? = when (pk) { "punk" -> Color(0xFFB6FF00); "cuantico" -> Color(0xFFFF4FD8); "roja" -> Color(0xFFFFD23F); else -> glow }
    val m = 13.dp.toPx(); val L = m; val T = m; val R = W - m; val B = H - m; val iw = R - L; val lw = 2.dp.toPx()
    val a68 = 68.dp.toPx(); val a28 = 28.dp.toPx(); val rr = 34.dp.toPx(); val th0 = Math.toDegrees(asin(20.0 / 34.0)).toFloat()
    val box = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(L + 1.25.dp.toPx(), T + 1.25.dp.toPx(), R - 1.25.dp.toPx(), B - 1.25.dp.toPx(), CornerRadius(if (pk == "pixel") 0f else 10.dp.toPx()))) }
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
    }
    if (cglow != null && !neon) for ((a, w) in listOf(.18f to 7.dp.toPx(), .4f to 3.dp.toPx())) drawPath(ctr, cglow.copy(alpha = a), style = Stroke(lw + w))
    if (pk == "sol") for ((a, w) in listOf(.25f to 8.dp.toPx(), .5f to 3.dp.toPx())) drawPath(ctr, Color(0xFFFFB446).copy(alpha = a), style = Stroke(lw + w))
    drawPath(box, ln, style = Stroke(2.5.dp.toPx()))
    drawPath(mk, ln, style = Stroke(lw))
    if (!neon) { drawPath(ctr, cln, style = Stroke(lw)); drawCircle(cln, 3.5.dp.toPx(), Offset(W / 2, H / 2)) }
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
            "rombos" -> { drawRect(Color(0xFF11904B)); stripes(-45f, Color(0x33002812), 7.dp.toPx(), 14.dp.toPx()); stripes(45f, Color(0x1FFFFFFF), 7.dp.toPx(), 14.dp.toPx()) }
            "atardecer" -> { drawRect(Color(0xFF2E7B3A)); drawRect(Brush.verticalGradient(0f to Color(0x80FF6E3C), .6f to Color.Transparent, 1f to Color(0x805A1E82)))
                drawCircle(Brush.radialGradient(0f to Color(0xFFFFE3A0), .2f to Color(0xFFFFE3A0), .22f to Color(0xB3FF9650), .45f to Color(0xB3FF9650), 1f to Color.Transparent, center = Offset(W / 2, 0f), radius = 40.dp.toPx()), 40.dp.toPx(), Offset(W / 2, 0f)); pl = Color(0xD9FFECD6) }
            "lluvia" -> { drawRect(Color(0xFF0A5530)); var x = -H; while (x < W) { drawLine(Color(0x73CDE4FF), Offset(x + H * .27f, 0f), Offset(x, H), 1.dp.toPx()); x += 7.dp.toPx() } }
            "galaxia" -> { drawRect(Color(0xFF0A0623)); drawCircle(Brush.radialGradient(listOf(Color(0xCC9646FF), Color.Transparent), Offset(W * .3f, H * .3f), W * .5f), W * .5f, Offset(W * .3f, H * .3f)); drawCircle(Brush.radialGradient(listOf(Color(0xB32882FF), Color.Transparent), Offset(W * .75f, H * .75f), W * .5f), W * .5f, Offset(W * .75f, H * .75f)); pl = Color(0xE6E8DEFF) }
            "gala" -> { drawRect(Color(0xFF141416)); rotate(25f, Offset(W / 2, H / 2)) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x40FFE8AA), Color.Transparent), W * .3f, W * .7f), Offset(W * .3f, -H), Size(W * .4f, H * 3)) }; pl = Color(0xFFE9C66B) }
            "playa" -> { drawRect(Color(0xFFEBCB8C)); drawRect(Color(0xE624AAC8), Offset.Zero, Size(W, 5.dp.toPx())); drawRect(Color.White, Offset(0f, 5.dp.toPx()), Size(W, 2.dp.toPx())); pl = Color(0xD91460BE) }
            "pixel" -> { val q = 4.dp.toPx(); var y = 0f; var j = 0; while (y < H) { var x = 0f; var i = 0; while (x < W) { drawRect(if ((i + j) % 2 == 0) Color(0xFF2F9E44) else Color(0xFF37B24D), Offset(x, y), Size(q, q)); x += q; i++ }; y += q; j++ }; pl = Color(0xFFF8F9FA) }
            "roja" -> { drawRect(Color(0xFF0F7F42)); band(118f, Color(0x99C60B1E), .25f, .4f); band(118f, Color(0x99FFC400), .4f, .6f); band(118f, Color(0x99C60B1E), .6f, .75f); drawPath(starPath(W / 2, H * .35f, 4.dp.toPx(), .49f), Color(0xFFFFD23F)); pl = Color(0xE6FFF8E1) }
            "punk" -> { drawRect(Color(0xFF17151C)); drawCircle(Color(0xFFFF2BD6), 8.dp.toPx(), Offset(W * .3f, H * .4f)); drawCircle(Color(0xFFB6FF00), 7.dp.toPx(), Offset(W * .75f, H * .7f)); pl = Color(0xFFFF2BD6) }
            "cuantico" -> { drawRect(Color(0xFF03141A)); drawCircle(Brush.radialGradient(listOf(Color(0x80FF4FD8), Color.Transparent), Offset(W * .7f, H * .6f), W * .5f), W * .5f, Offset(W * .7f, H * .6f)); var r = .5.dp.toPx(); while (r < W) { drawCircle(Color(0x597DFFF0), r, Offset(W * .3f, H * .4f), style = Stroke(1.dp.toPx())); r += 6.dp.toPx() }; pl = Color(0xE67DFFF0) }
        }
        val m = 5.dp.toPx(); val w = 1.5.dp.toPx()
        drawRoundRect(pl, Offset(m, m), Size(W - 2 * m, H - 2 * m), CornerRadius(4.dp.toPx()), style = Stroke(w))
        drawLine(pl, Offset(m, H / 2), Offset(W - m, H / 2), w)
        drawCircle(pl, 7.75.dp.toPx(), Offset(W / 2, H / 2), style = Stroke(w))
    }
}
