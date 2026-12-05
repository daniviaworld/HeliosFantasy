package com.daniviaworld.helios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Piezas de jugador compartidas: cromo del campo, tarjeta de plantilla, forma, bajas. */

val FcG = Color(0xFF1FAA59); val FcY = Color(0xFFE0B400); val FcR = Color(0xFFD6453D)

@Composable
fun FormChips(id: Int) { UiState.ver;
    val last = roundsDone().takeLast(5); val j = P[id].jp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in last) {
            val v = j[r]
            val (bg, fg) = when { v == null -> Pair(C.surface2, C.muted); v > 0 -> Pair(FcG, Color.White); v < 0 -> Pair(FcR, Color.White); else -> Pair(FcY, Color(0xFF1B1B1B)) }
            Text(v?.toString() ?: "–", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 26.dp).height(22.dp).clip(RoundedCornerShape(4.dp)).background(bg).padding(horizontal = 3.dp, vertical = 3.dp))
        }
    }
}

/** Marca de baja: cruz roja (lesión) y tarjeta roja (sanción). */
@Composable
fun AvailBadge(id: Int, pad: Boolean = true) { UiState.ver;
    val v = availOf(id) ?: return
    Row(Modifier.padding(start = if (pad) 5.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        // Igual que .avx de la web: círculo blanco con aro rojo y cruz roja gruesa.
        if (v.inj != null) androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
            val red = Color(0xFFE5213B); val c = center; val r = 8.5.dp.toPx()
            drawCircle(red, r + 1.5.dp.toPx(), c); drawCircle(Color.White, r, c)
            val arm = 5.dp.toPx(); val t = 2.7.dp.toPx()
            drawRect(red, androidx.compose.ui.geometry.Offset(c.x - arm, c.y - t / 2), androidx.compose.ui.geometry.Size(arm * 2, t))
            drawRect(red, androidx.compose.ui.geometry.Offset(c.x - t / 2, c.y - arm), androidx.compose.ui.geometry.Size(t, arm * 2))
        }
        // Igual que .avr: tarjeta roja con borde blanco fino.
        if (v.sus != null) Box(Modifier.size(13.dp, 17.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .7f)).padding(1.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE5213B)))
    }
}

@Composable
fun Coin(v: Double) { UiState.ver;
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(C.gold), contentAlignment = Alignment.Center) { Text("€", color = Color(0xFF1B1400), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
        Text(eur(v), color = C.accentText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
@Composable
fun LockRow(t: String, locked: Boolean) { UiState.ver;
    val col = if (locked) C.hot else C.good
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(13.dp)) {
                val s = size.width / 24f; val st = Stroke(2.4f * s, cap = StrokeCap.Round)
                drawRoundRect(Color.White, topLeft = Offset(5 * s, 11 * s), size = androidx.compose.ui.geometry.Size(14 * s, 9 * s), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * s), style = st)
                val p = Path().apply { moveTo(8 * s, 11 * s); lineTo(8 * s, 8 * s); cubicTo(8 * s, 3 * s, 15 * s, 3 * s, if (locked) 16 * s else 15.5f * s, if (locked) 8 * s else 6 * s); if (locked) lineTo(16 * s, 11 * s) }
                drawPath(p, Color.White, style = st)
            }
        }
        Text(t, color = col, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

// triángulo de puntos: esquina superior izquierda redondeada como la carta (.ptc de la web: border-radius 15px + clip-path)
private val TriShape = GenericShape { s, _ -> val r = s.width * 15f / 46f
    moveTo(0f, r); arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false); lineTo(s.width, 0f); lineTo(0f, s.height); close() }

/** Marco metálico de la carta según categoría (.slot::before de la web). */
private val FrameGold = listOf(0f to Color(0xFFFFF4C6), .28f to Color(0xFFF5C02E), .56f to Color(0xFFB97B0B), .78f to Color(0xFFF8D868), 1f to Color(0xFFC98B12))
private val FrameTier = mapOf(
    "b" to listOf(0f to Color(0xFFF6D9BD), .28f to Color(0xFFCF9061), .56f to Color(0xFF7A4524), .78f to Color(0xFFE3AB80), 1f to Color(0xFFA8693A)),
    "s" to listOf(0f to Color(0xFFFFFFFF), .28f to Color(0xFFCBD4EA), .56f to Color(0xFF7D88A6), .78f to Color(0xFFEAF0FA), 1f to Color(0xFF9AA6C4)),
    "e" to listOf(0f to Color(0xFF7EF0FF), .26f to Color(0xFFB58CFF), .5f to Color(0xFFFF8AD8), .74f to Color(0xFFFFE27A), 1f to Color(0xFF7EF0FF)))
private val FrameIdeal = listOf(0f to Color(0xFFFFFBD9), .4f to Color(0xFFFFD23F), .7f to Color(0xFFF29F05), 1f to Color(0xFFFFE27A))
/** Datos de la categoría (bronce, plata, oro, élite) para marcos y etiquetas, como --tf/--tk/--tc en la web. */
fun tierFrame(tr: String): List<Pair<Float, Color>>? = if (tierCol[tr] == null) null else FrameTier[tr] ?: FrameGold
fun tierInk(tr: String) = when (tr) { "b" -> Color(0xFF2B1505); "s" -> Color(0xFF1A2033); "e" -> Color(0xFF1E0F45); else -> Color(0xFF2A1A00) }
fun tierName(tr: String) = when (tr) { "b" -> "BRONCE"; "s" -> "PLATA"; "e" -> "ÉLITE"; else -> "ORO" }
/** Etiqueta de categoría con fondo metálico. */
@Composable
fun TierPill(tr: String, big: Boolean = false, modifier: Modifier = Modifier) {
    val f = tierFrame(tr) ?: return
    Text(tierName(tr), color = tierInk(tr), fontSize = if (big) 10.sp else 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = if (big) 1.2.sp else 1.1.sp, lineHeight = if (big) 10.sp else 9.sp, maxLines = 1,
        modifier = modifier.shadow(if (big) 4.dp else 2.dp, RoundedCornerShape(if (big) 9.dp else 8.dp)).clip(RoundedCornerShape(if (big) 9.dp else 8.dp)).background(Brush.linearGradient(*f.toTypedArray())).padding(horizontal = if (big) 9.dp else 7.dp, vertical = 3.dp))
}
/** Marco metálico detrás de un elemento (inset negativo), como ::before con background:var(--tf). */
fun Modifier.tierFrameBehind(tr: String, out: Dp, radius: Dp, glowA: Float = .28f): Modifier {
    val f = tierFrame(tr) ?: return this; val tc = tierCol[tr]!!
    return this.drawBehind {
        val e = out.toPx(); val rr = radius.toPx()
        for (i in 1..6) drawRoundRect(tc.copy(alpha = glowA / 6f), Offset(-e - i * 2f, -e - i * 2f + 3f), androidx.compose.ui.geometry.Size(size.width + 2 * e + i * 4f, size.height + 2 * e + i * 4f), androidx.compose.ui.geometry.CornerRadius(rr + i * 2f))
        val ang = Math.toRadians(if (tr == "e") 45.0 else 60.0); val d = Math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat() / 2
        val c = center; val dx = (Math.cos(ang) * d).toFloat(); val dy = (Math.sin(ang) * d).toFloat()
        drawRoundRect(Brush.linearGradient(*f.toTypedArray(), start = Offset(c.x - dx, c.y - dy), end = Offset(c.x + dx, c.y + dy)), Offset(-e, -e), androidx.compose.ui.geometry.Size(size.width + 2 * e, size.height + 2 * e), androidx.compose.ui.geometry.CornerRadius(rr))
        drawRoundRect(Color.Black.copy(alpha = .45f), Offset(-e, -e), androidx.compose.ui.geometry.Size(size.width + 2 * e, size.height + 2 * e), androidx.compose.ui.geometry.CornerRadius(rr), style = Stroke(.6.dp.toPx()))
    }
}
private val SnTop = mapOf("b" to Color(0xFFCF9061), "s" to Color(0xFFCBD4EA), "e" to Color(0xFF7EF0FF))

/** Cromo del campo (slot de la web). pt != null: muestra puntos (vista de jornada). */
@Composable
fun Slot(pos: String, id: Int?, pt: Int? = null, capX: Boolean? = null, dim: Boolean = false, hl: Boolean = false, showRival: Boolean = true, lp: Pair<Int, Long>? = null, onClick: (() -> Unit)? = null) { UiState.ver;
    val show = pt != null
    val w = 68.dp
    val tr = if (id != null) tierOf(id) else ""
    val frame = if (id == null) null else if (hl) FrameIdeal else FrameTier[tr] ?: FrameGold
    Column(Modifier.width(w)
        .let { m -> if (frame == null) m else m.drawBehind {
            // sombra (drop-shadow 0 10px 8px) y marco (inset -2.5px -2.5px -2px, radio 18px, 150°)
            val l = 2.5.dp.toPx(); val bt = 2.dp.toPx(); val r = 18.dp.toPx()
            for (i in 1..6) drawRoundRect(Color(0xFF001A0C).copy(alpha = .09f), Offset(-l - i * .7f, 6.dp.toPx() + i * .7f), androidx.compose.ui.geometry.Size(size.width + 2 * l + i * 1.4f, size.height + bt + l), androidx.compose.ui.geometry.CornerRadius(r + i))
            val ang = Math.toRadians(150.0 - 90.0); val dx = (Math.cos(ang) * size.height).toFloat(); val dy = (Math.sin(ang) * size.height).toFloat()
            val cx = size.width / 2; val cy = size.height / 2
            drawRoundRect(Brush.linearGradient(*frame.toTypedArray(), start = Offset(cx - dx / 2, cy - dy / 2), end = Offset(cx + dx / 2, cy + dy / 2)),
                Offset(-l, -l), androidx.compose.ui.geometry.Size(size.width + 2 * l, size.height + l + bt), androidx.compose.ui.geometry.CornerRadius(r))
            drawRoundRect(Color(0xA6583200), Offset(-l, -l), androidx.compose.ui.geometry.Size(size.width + 2 * l, size.height + l + bt), androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(.6.dp.toPx()))
            if (tr == "e" && !hl) for (i in 1..5) drawRoundRect(Color(0xFF7EF0FF).copy(alpha = .09f), Offset(-l - i * 2.5f, -l - i * 2.5f), androidx.compose.ui.geometry.Size(size.width + 2 * l + i * 5f, size.height + l + bt + i * 5f), androidx.compose.ui.geometry.CornerRadius(r + i * 2.5f), style = Stroke(2.5f))
        } }
        .let { if (onClick != null) it.clickable { onClick() } else it }, horizontalAlignment = Alignment.CenterHorizontally) {
        if (id == null) {
            val sh = RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
            Box(Modifier.size(68.dp, 80.dp).clip(sh).background(Color.White.copy(alpha = 0.1f)).border(2.dp, Color.White.copy(alpha = 0.6f), sh), contentAlignment = Alignment.Center) {
                if (!show) Text("+", color = Color.White, fontSize = 28.sp)
            }
        } else {
            val p = P[id]
            val lpf = if (lp != null) pulseF(lp.second) else 1f
            val lpc = if (lp != null && lp.first > 0) Color(0xFF19E38A) else Color(0xFFFF5470)
            Box(Modifier.size(68.dp, 80.dp).let { m -> if (lp == null || lpf >= 1f) m else m.graphicsLayer { val k = lpScale(lpf); scaleX = k; scaleY = k }.drawBehind {
                val g = lpGlow(lpf); val r = 15.dp.toPx()
                for (i in 1..7) drawRoundRect(lpc.copy(alpha = g * .13f), Offset(-i * 1.7f, -i * 1.7f), androidx.compose.ui.geometry.Size(size.width + i * 3.4f, size.height + i * 3.4f), androidx.compose.ui.geometry.CornerRadius(r + i * 1.7f))
            } }) {
                Ph(id, "lg", Modifier.let { if (dim) it.background(Color.Transparent) else it })
                // .tile::after (oscurece la parte baja) y .slot .tile::before (reflejo de la carta)
                Canvas(Modifier.matchParentSize().clip(RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp))) {
                    val hh = 34.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99080C2C)), size.height - hh, size.height), Offset(0f, size.height - hh))
                    val a = Math.toRadians(112.0 - 90.0); val dx = (Math.cos(a) * size.width).toFloat(); val dy = (Math.sin(a) * size.width).toFloat()
                    val ln = Math.abs(size.width * Math.sin(Math.toRadians(112.0))) + Math.abs(size.height * Math.cos(Math.toRadians(112.0)))
                    val ux = (Math.sin(Math.toRadians(112.0)) * ln / 2).toFloat(); val uy = (-Math.cos(Math.toRadians(112.0)) * ln / 2).toFloat()
                    val c = center
                    drawRect(Brush.linearGradient(0f to Color.Transparent, .36f to Color.Transparent, .47f to Color(0x5CFFFFFF), .55f to Color(0x0DFFFFFF), .62f to Color.Transparent, 1f to Color.Transparent, start = Offset(c.x - ux, c.y - uy), end = Offset(c.x + ux, c.y + uy)))
                    drawRect(Brush.radialGradient(listOf(Color(0x3DFFFFFF), Color.Transparent), center = Offset(size.width / 2, 0f), radius = size.width * .9f * .72f))
                }
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { Crest(p.t, 18.dp) }
                if (show) {
                    val bg = if (pt!! > 0) FcG else if (pt < 0) FcR else FcY
                    Box(Modifier.size(46.dp).clip(TriShape).background(bg)) { Text(pt.toString(), color = if (pt == 0) Color(0xFF1B1B1B) else Color.White, fontFamily = Display, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 16.sp, modifier = Modifier.padding(start = 7.dp, top = 5.dp)) }
                }
                if (pos != p.p) Text((if (POS.indexOf(pos) > POS.indexOf(p.p)) "↑ " else "↓ ") + lab(pos), color = C.hotInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(C.hot).padding(horizontal = 4.dp, vertical = 2.dp))
                Box(Modifier.align(if (show) Alignment.BottomEnd else Alignment.TopStart).padding(3.dp)) {
                    val pc = posColor(p.p)
                    Text(lab(p.p), color = if (p.p == "POR") Color(0xFF2A1B00) else Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.shadow(3.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(pc).border(1.dp, Color.White.copy(alpha = .4f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 2.dp))
                }
                // capitán: moneda dorada con aro blanco
                if (capX ?: isCap(id)) Box(Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 4.dp).size(19.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White).padding(1.5.dp).clip(CircleShape).background(Brush.radialGradient(0f to Color(0xFFFFEC93), .58f to Color(0xFFF2AA1A), 1f to Color(0xFFB87608), center = Offset(16f * .34f * 2.6f, 16f * .28f * 2.6f), radius = 40f)), contentAlignment = Alignment.Center) { Text("C", color = Color(0xFF2A1700), fontSize = 11.sp, fontWeight = FontWeight.Black) }
                if (!show) Box(Modifier.align(Alignment.TopStart).padding(top = 24.5.dp, start = 1.5.dp)) { AvailBadge(id, false) }
                if (!show && showRival) { val r = rivalOf(p.t); if (r.isNotEmpty()) Text(r, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .6.sp, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0x80070E2C), Color(0xEB070E2C)))).drawBehind { drawRect(Color(0x8CFFD23F), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }) }
            }
        }
        val sh = RoundedCornerShape(bottomStart = 15.dp, bottomEnd = 15.dp)
        Column(Modifier.width(w).clip(sh).background(Brush.verticalGradient(0f to Color(0xFF22338C), .52f to Color(0xFF0C1244), 1f to Color(0xFF060A2A)))) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(SnTop[tr] ?: Color(0xFFFFD23F)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .28f)))
            Text(if (id == null) lab(pos) else shortN(P[id].n), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xB3000000), Offset(0f, 2f), 2f)),
                modifier = Modifier.fillMaxWidth().padding(start = 1.dp, end = 1.dp, top = 3.dp, bottom = 6.dp))
        }
    }
}

// ---------- latido de puntos en directo (lpWrap en la web) ----------
private class LpSt(var v: Int, var d: Int, var t: Long)
private val LPT = HashMap<String, LpSt>()
/** Si los puntos en directo de un jugador cambian, devuelve (dirección, instante del cambio) durante 1,6 s. */
fun lpOf(id: Int, v: Int): Pair<Int, Long>? {
    val k = "${S.lg.id}|$CUR|$id"; val now = System.currentTimeMillis()
    val o = LPT[k] ?: run { LPT[k] = LpSt(v, 0, 0L); return null }
    if (o.v != v) { o.d = if (v > o.v) 1 else -1; o.v = v; o.t = now }
    return if (now - o.t < 1600) o.d to o.t else null
}
@Composable
private fun pulseF(t0: Long): Float {
    val tick = androidx.compose.runtime.remember(t0) { androidx.compose.runtime.mutableLongStateOf(0L) }
    @Suppress("UNUSED_VARIABLE") val tk = tick.longValue
    if (Fx.on) androidx.compose.runtime.LaunchedEffect(t0) {
        while (System.currentTimeMillis() - t0 < 1600) androidx.compose.runtime.withFrameMillis { tick.longValue = it }
        tick.longValue = -1L
    }
    return if (!Fx.on) 1f else ((System.currentTimeMillis() - t0) / 1600f).coerceIn(0f, 1f)
}
private fun lpScale(f: Float) = when { f < .15f -> 1f + .08f * easeOutF(f / .15f); f < .4f -> 1.08f - .08f * easeOutF((f - .15f) / .25f); else -> 1f }
private fun lpGlow(f: Float) = when { f < .15f -> .95f * easeOutF(f / .15f); f < .6f -> .95f - .25f * easeOutF((f - .15f) / .45f); else -> .7f * (1f - easeOutF((f - .6f) / .4f)) }

/** Campo (.pitch de la web): acabado de estadio en Helios; franjas del tema en el resto. */
@Composable
fun Pitch(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    val helios = Th.skin == "helios" || (Th.skin == "club" && Th.club == null)
    val rad = if (helios) 30.dp else 28.dp
    val r = RoundedCornerShape(rad)
    Box(modifier.fillMaxWidth().drawBehind {
        // sombra verde exterior (0 24px 52px)
        for (i in 1..8) drawRoundRect(Color(if (helios) 0xFF03542A else 0xFF045A2C).copy(alpha = .05f), Offset(-i * 2f, 10.dp.toPx() + i * 1.5f), androidx.compose.ui.geometry.Size(size.width + i * 4f, size.height), androidx.compose.ui.geometry.CornerRadius(rad.toPx() + i * 2))
    }.clip(r)) {
        Canvas(Modifier.matchParentSize()) {
            val W = size.width; val H = size.height
            val band = 52.dp.toPx(); var y = 0f; var i = 0
            val ga = if (helios) Color(0xFF0E8244) else PitchA; val gb = if (helios) Color(0xFF13984F) else PitchB
            while (y < H) { drawRect(if (i % 2 == 0) ga else gb, topLeft = Offset(0f, y), size = androidx.compose.ui.geometry.Size(W, band)); y += band; i++ }
            fun ell(cx: Float, cy: Float, rx: Float, ry: Float, col: Color, stop: Float) {
                scale(1f, ry / rx, Offset(cx, cy)) { drawCircle(Brush.radialGradient(0f to col, stop to Color.Transparent, center = Offset(cx, cy), radius = rx), rx, Offset(cx, cy)) }
            }
            if (helios) {
                // césped segado (rayas finas a 98°)
                var x = 0f; while (x < W + H * .14f) { drawLine(Color.White.copy(alpha = .045f), Offset(x, 0f), Offset(x - H * .14f, H), 2.dp.toPx()); x += 8.dp.toPx() }
                ell(W * .1f, -H * .03f, W * .58f, H * .22f, Color(0x61FFFFEC), .72f)
                ell(W * .9f, -H * .03f, W * .58f, H * .22f, Color(0x61FFFFEC), .72f)
                // viñeta
                scale(1f, (H * .62f) / (W * 1.25f), Offset(W / 2, H / 2)) { drawCircle(Brush.radialGradient(0f to Color.Transparent, .52f to Color.Transparent, 1f to Color(0x8C00220F), center = Offset(W / 2, H / 2), radius = W * 1.25f), W * 1.25f * 1.5f, Offset(W / 2, H / 2)) }
                val k = 7.dp.toPx(); val dk = Color(0x66003418)
                drawRoundRect(dk, Offset(k / 2, k / 2), androidx.compose.ui.geometry.Size(W - k, H - k), androidx.compose.ui.geometry.CornerRadius(rad.toPx() - k / 2), style = Stroke(k))
                drawRoundRect(Color.White.copy(alpha = .2f), Offset(1.dp.toPx(), 1.dp.toPx()), androidx.compose.ui.geometry.Size(W - 2.dp.toPx(), H - 2.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(rad.toPx() - 1.dp.toPx()), style = Stroke(2.dp.toPx()))
                // líneas del campo
                val ln = Color.White.copy(alpha = .58f); val m = 13.dp.toPx(); val L = m; val T = m; val R = W - m; val B = H - m; val iw = R - L; val lw = 2.dp.toPx()
                drawRoundRect(ln, Offset(L + 1.25.dp.toPx(), T + 1.25.dp.toPx()), androidx.compose.ui.geometry.Size(iw - 2.5.dp.toPx(), B - T - 2.5.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()), style = Stroke(2.5.dp.toPx()))
                fun vl(fx: Float, top: Boolean, len: Float) { val x0 = L + (iw - lw) * fx; drawRect(ln, Offset(x0, if (top) T else B - len), androidx.compose.ui.geometry.Size(lw, len)) }
                fun hl(wf: Float, yy: Float) { val ww = iw * wf; drawRect(ln, Offset(L + (iw - ww) / 2, yy), androidx.compose.ui.geometry.Size(ww, lw)) }
                val a68 = 68.dp.toPx(); val a28 = 28.dp.toPx()
                for (top in listOf(true, false)) {
                    vl(.24f, top, a68); vl(.76f, top, a68); vl(.38f, top, a28); vl(.62f, top, a28)
                    hl(.52f, if (top) T + a68 else B - a68 - lw); hl(.24f, if (top) T + a28 else B - a28 - lw)
                    drawCircle(ln, 2.9.dp.toPx(), Offset(W / 2, if (top) T + 48.dp.toPx() else B - 48.dp.toPx()))
                    // media luna del área
                    val cy = if (top) T + 48.dp.toPx() else B - 48.dp.toPx(); val rr = 34.dp.toPx()
                    clipRect(L, if (top) T + a68 else B - a68 - 18.dp.toPx(), R, if (top) T + a68 + 18.dp.toPx() else B - a68) { drawCircle(ln, rr, Offset(W / 2, cy), style = Stroke(lw)) }
                    // portería
                    val gy = if (top) T - 3.dp.toPx() else B - 1.dp.toPx()
                    drawRect(Color.White.copy(alpha = .95f), Offset(W / 2 - 20.dp.toPx(), gy), androidx.compose.ui.geometry.Size(40.dp.toPx(), 4.dp.toPx()))
                    val ny = if (top) T + 1.dp.toPx() else B - 10.dp.toPx()
                    clipRect(W / 2 - 20.dp.toPx(), ny, W / 2 + 20.dp.toPx(), ny + 9.dp.toPx()) { var q = -20.dp.toPx(); while (q < 40.dp.toPx()) { drawLine(Color.White.copy(alpha = .38f), Offset(W / 2 - 20.dp.toPx() + q, ny + 9.dp.toPx()), Offset(W / 2 - 20.dp.toPx() + q + 9.dp.toPx(), ny), 1.dp.toPx()); q += 4.dp.toPx() * 1.414f } }
                }
                // córners
                for ((cx, cy) in listOf(L to T, R to T, L to B, R to B)) clipRect(L, T, R, B) { drawCircle(ln, 12.dp.toPx(), Offset(cx, cy), style = Stroke(lw)) }
                // línea y círculo central
                drawRect(ln, Offset(L, H / 2 - lw / 2), androidx.compose.ui.geometry.Size(iw, lw))
                drawCircle(ln, 3.5.dp.toPx(), Offset(W / 2, H / 2))
                drawCircle(ln, 42.dp.toPx(), Offset(W / 2, H / 2), style = Stroke(lw))
            } else {
                ell(W / 2, -H * .04f, W * 1.2f, H * .55f, Color(0x33FFFFFF), .62f)
                drawRoundRect(Color.White.copy(alpha = .16f), Offset(.5.dp.toPx(), .5.dp.toPx()), androidx.compose.ui.geometry.Size(W - 1.dp.toPx(), H - 1.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(rad.toPx()), style = Stroke(1.dp.toPx()))
                val ln = Color.White.copy(alpha = .3f); val m = 10.dp.toPx(); val L = m; val T = m; val R = W - m; val B = H - m; val iw = R - L; val lw = 2.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = .46f), Offset(L + 1.dp.toPx(), T + 1.dp.toPx()), androidx.compose.ui.geometry.Size(iw - lw, B - T - lw), androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()), style = Stroke(lw))
                val a58 = 58.dp.toPx()
                for (top in listOf(true, false)) {
                    for (fx in listOf(.26f, .74f)) drawRect(ln, Offset(L + (iw - lw) * fx, if (top) T else B - a58), androidx.compose.ui.geometry.Size(lw, a58))
                    val ww = iw * .48f; drawRect(ln, Offset(L + (iw - ww) / 2, if (top) T + a58 else B - a58 - lw), androidx.compose.ui.geometry.Size(ww, lw))
                }
                drawRect(ln, Offset(L, H / 2 - lw / 2), androidx.compose.ui.geometry.Size(iw, lw))
                drawCircle(ln, 34.dp.toPx(), Offset(W / 2, H / 2), style = Stroke(lw))
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = if (helios) 30.dp else 26.dp, bottom = if (helios) 28.dp else 22.dp), verticalArrangement = Arrangement.spacedBy(22.dp), content = content)
    }
}
@Composable
fun PitchRow(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, content = content)

/** Burbujas de jornada (.jbar/.jb). */
@Composable
fun JBar(items: List<Triple<Int, String, Boolean>>, sel: Int, live: (Int) -> Boolean = { false }, modifier: Modifier = Modifier, onSel: (Int) -> Unit) { UiState.ver;
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((r, v, on) in items) {
            val isSel = r == sel
            Column(Modifier.size(60.dp).clip(CircleShape).background(if (isSel) Brush.linearGradient(listOf(Color(0xFF19E38A), Color(0xFF0CA865))) else Brush.linearGradient(listOf(C.surface2, C.surface2)))
                .border(1.dp, if (isSel) Color.Transparent else C.line, CircleShape).clickable { onSel(r) }.let { if (!on) it.background(Color.Transparent) else it },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val fg = if (isSel) Color(0xFF04281B) else C.fg.copy(alpha = if (on) 1f else 0.55f)
                Text("J$r" + (if (live(r)) " ●" else ""), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (live(r) && !isSel) Color(0xFFE5484D) else fg)
                Text(v, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = fg)
            }
        }
    }
}

/** Fila de jugador (prow de la web). */
@Composable
fun PlayerRow(id: Int, right: @Composable () -> Unit, extra: (@Composable () -> Unit)? = null, last: Boolean = false, onClick: () -> Unit = { sheetPlayer(id) }) { UiState.ver;
    val p = P[id]
    Prow(onClick, { Ph(id) }, { Row(verticalAlignment = Alignment.CenterVertically) { PName(p.n, Modifier); AvailBadge(id) } },
        { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Crest(p.t, 14.dp); Small(p.t, size = 12.5.sp); PosChip(p.p); extra?.invoke() } }, right, last)
}
@Composable fun PName(t: String, m: Modifier) = Text(t, fontWeight = FontWeight.SemiBold, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, modifier = m.widthIn(max = 200.dp))
@Composable
fun ValRight(id: Int) { UiState.ver;
    val c = dayChg(id)
    Text(fmt(VAL[id]), fontWeight = FontWeight.SemiBold, color = C.fg, fontSize = 15.sp)
    Text(pct(c), fontSize = 12.sp, color = if (c >= 0) C.good else C.bad, fontWeight = FontWeight.SemiBold)
}

/** Tarjeta de plantilla (squadCard). rvm != null: jugador de un rival (con botones de oferta). */
@Composable
fun SquadCard(id: Int, listed: Boolean, rvm: Rv?) { UiState.ver;
    val p = P[id]; val j = p.jp; val n = j.size; val avg = if (n > 0) p.pts.toDouble() / n else 0.0
    val pm = rvm?.pm ?: S.pm; val pu = protIn(pm, id); val locked = pu > now(); val clOn = rb("clause")
    val r = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    // carta con el marco de su categoría (igual que .sqw:has(.ph.t-*) en la web)
    val tr = tierOf(id); val tc = tierCol[tr]
    val frame = if (tc == null) null else FrameTier[tr] ?: FrameGold
    val tint = if (tc == null) null else Brush.linearGradient(0f to tc.copy(alpha = .20f), .58f to Color.Transparent, start = Offset.Zero, end = Offset(900f, 380f))
    val edge = if (frame != null) Color.Transparent else C.line
    Column(Modifier.padding(top = 10.dp).let { m -> if (frame == null) m else m.drawBehind {
        val e = 2.dp.toPx(); val rr = 22.dp.toPx()
        for (i in 1..6) drawRoundRect(tc!!.copy(alpha = .045f), Offset(-e - i * 2f, -e - i * 2f + 3f), androidx.compose.ui.geometry.Size(size.width + 2 * e + i * 4f, size.height + 2 * e + i * 4f), androidx.compose.ui.geometry.CornerRadius(rr + i * 2f))
        val ang = Math.toRadians(if (tr == "e") 45.0 else 60.0); val d = Math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat() / 2
        val c = center; val dx = (Math.cos(ang) * d).toFloat(); val dy = (Math.sin(ang) * d * size.height / size.width).toFloat()
        drawRoundRect(Brush.linearGradient(*frame.toTypedArray(), start = Offset(c.x - dx, c.y - dy), end = Offset(c.x + dx, c.y + dy)), Offset(-e, -e), androidx.compose.ui.geometry.Size(size.width + 2 * e, size.height + 2 * e), androidx.compose.ui.geometry.CornerRadius(rr))
    } }) {
        Box(Modifier.fillMaxWidth().clip(r).background(C.surface).let { if (tint != null) it.background(tint) else it }.border(1.dp, edge, r)) {
        // escudo del equipo de fondo, como en las tarjetas del mercado (.sqc .fwm de la web)
        if (favCol(p.t) != null) Box(Modifier.align(Alignment.CenterEnd).offset(x = 10.dp).rotate(-8f).alpha(0.1f)) { Crest(p.t, 110.dp) }
        Row(Modifier.fillMaxWidth().clickable { sheetPlayer(id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Ph(id, "xl", if (tc == null) Modifier else Modifier.drawBehind { val e = 2.dp.toPx(); drawRoundRect(tc, Offset(-e, -e), androidx.compose.ui.geometry.Size(size.width + 2 * e, size.height + 2 * e), androidx.compose.ui.geometry.CornerRadius(14.dp.toPx())) })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.n, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); AvailBadge(id) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Crest(p.t, 16.dp); PosChip(p.p)
                    if (rvm == null && S.role[id] != null && S.role[id] != p.p) Tag("Juega de " + lab(S.role[id]!!), "warn")
                    if (rvm == null) loanIn(id)?.let { Tag("Cedido · vuelve " + fmtD(numL(it["u"]) ?: 0L), "warn") }
                    if (listed) Tag("En venta", "warn")
                    if (rvm == null && isCap(id)) Tag("Capitán", "ok")
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Coin(VAL[id])
                    if (clOn) {
                        if (locked) { LockRow(leftTxt(pu), true); if (rvm == null) LockRow(eur(clauseIn(pm, id)), false) }
                        else LockRow(eur(clauseIn(pm, id)), false)
                    }
                }
                FormChips(id)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (frame != null) TierPill(tr, modifier = Modifier.padding(bottom = 4.dp))
                Small("PUNTOS", size = 10.sp, weight = FontWeight.Bold); Big(p.pts.toString(), 26.sp)
                Small("MEDIA", size = 10.sp, weight = FontWeight.Bold); Text(if (n > 0) num(avg, 2) else "–", color = C.fg, fontSize = 14.sp)
            }
        }
        }
        val rb = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
        // .sqact: botones a todo el ancho, en rejilla de dos columnas como en la web
        Column(Modifier.fillMaxWidth().clip(rb).background(C.surface).border(1.dp, edge, rb).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rvm != null) {
                val bs = ArrayList<@Composable RowScope.() -> Unit>()
                bs.add { Btn("Hacer oferta", sm = true, modifier = Modifier.weight(1f)) { sheetOffer(id) } }
                bs.add { Btn("Intercambio", sm = true, modifier = Modifier.weight(1f)) { sheetSwap(id) } }
                bs.add { Btn("Cesión", sm = true, modifier = Modifier.weight(1f)) { sheetLoan(id) } }
                if (clOn) bs.add { Btn(if (locked) "Protegido · " + leftTxt(pu) else "Pagar cláusula", "primary", sm = true, enabled = !locked, modifier = Modifier.weight(1f)) { sheetClause(id) } }
                for (row in bs.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (b in row) b() }
            } else {
                val li = loanIn(id)
                if (li != null) Small("Cedido por " + admName(li["f"]?.toString()) + " hasta el " + fmtD(numL(li["u"]) ?: 0L), modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp))
                else Btn("Acciones", sm = true, modifier = Modifier.fillMaxWidth()) { sheetOwnAct(id) }
            }
        }
    }
}
fun admName(uid: String?): String = if (uid == S.user?.uid) (S.user?.name ?: "Tú") else S.rv.firstOrNull { it.uid == uid }?.n ?: "Mánager"
