package com.daniviaworld.helios

import androidx.compose.ui.draw.drawBehind

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

const val IMGP = "https://media.api-sports.io/football/"
// foto: los jugadores que entraron desde Biwenger (id >= 10.000.000, o <= -10.000.000 si son entrenadores) usan la foto de Biwenger
/** pb: API-Football no tiene foto de ese jugador (sale la silueta) y se usa la de Biwenger. */
fun pimgUrl(p: Pl): String = if (p.b != 0L && (kotlin.math.abs(p.a) >= 10_000_000L || p.pb)) "https://cdn.biwenger.com/i/p/" + p.b + ".png" else IMGP + (if (p.p == "ENT") "coachs/" + (-p.a) else "players/" + p.a) + ".png"

fun hslColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - Math.abs(2f * l - 1f)) * s
    val hp = ((h % 360f) + 360f) % 360f / 60f
    val x = c * (1f - Math.abs(hp % 2f - 1f))
    var r = 0f; var g = 0f; var b = 0f
    when {
        hp < 1f -> { r = c; g = x }; hp < 2f -> { r = x; g = c }; hp < 3f -> { g = c; b = x }
        hp < 4f -> { g = x; b = c }; hp < 5f -> { r = x; b = c }; else -> { r = c; b = x }
    }
    val m = l - c / 2f
    return Color(r + m, g + m, b + m, 1f)
}
/** "#RRGGBB" o "hsl(h s% l%)" → Color. */
fun cssColor(s: String): Color {
    if (s.startsWith("#")) return Color(android.graphics.Color.parseColor(s))
    val n = Regex("[\\d.]+").findAll(s).map { it.value.toFloat() }.toList()
    return if (n.size >= 3) hslColor(n[0], n[1] / 100f, n[2] / 100f) else Color.Gray
}
fun posColor(p: String): Color = when (p) { "POR" -> PPor; "DEF" -> PDef; "MED" -> PMed; "DEL" -> PDel; else -> PEnt }
val tierCol = mapOf("b" to Color(0xFFC98A5B), "s" to Color(0xFFC7D0E6), "g" to Color(0xFFF5C453), "e" to Color(0xFF7EF0FF))

// ---------- texto ----------
@Composable fun H2(t: String, modifier: Modifier = Modifier, size: TextUnit = 31.sp, color: Color = C.fg) =
    Text(kCase(t), modifier = modifier, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = if (Th.skin == "neon" && size == 31.sp) 23.sp else size, lineHeight = if (Th.skin == "neon" && size == 31.sp) 26.sp else size, color = color)
@Composable fun SheetTitle(t: String) = Text(t, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 30.sp, color = C.fg, modifier = Modifier.padding(bottom = 6.dp))
@Composable fun Small(t: String, color: Color = C.muted, modifier: Modifier = Modifier, size: TextUnit = 13.sp, weight: FontWeight = FontWeight.Normal, align: TextAlign? = null) =
    Text(t, color = color, fontSize = size, lineHeight = (size.value * 1.35f).sp, modifier = modifier, fontWeight = weight, textAlign = align)
@Composable fun Big(t: String, size: TextUnit = 22.sp, color: Color = C.fg, modifier: Modifier = Modifier) =
    Text(t, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = size, lineHeight = size, color = color, modifier = modifier, maxLines = 1)

/** h3 de sección con la barrita de color. */
@Composable
fun SecTitle(t: String, right: (@Composable () -> Unit)? = null) { UiState.ver;
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp, 17.dp).clip(RoundedCornerShape(2.dp)).background(SunBrush))
        Spacer(Modifier.width(9.dp))
        Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.fg, modifier = Modifier.weight(1f))
        right?.invoke()
    }
}
@Composable
fun Section(t: String, right: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    Column(Modifier.fillMaxWidth()) { SecTitle(t, right); content() }
}

// ---------- superficies ----------
@Composable
fun Panel(modifier: Modifier = Modifier, pad: Boolean = false, radius: Dp = 20.dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    val rr = if (Th.skin == "helios") radius else minOf(radius, KT.rad.dp)
    val sh = RoundedCornerShape(rr)
    var m = modifier.fillMaxWidth()
    if (KT.hard) m = m.drawBehind { drawRoundRect(Color(0xD916223E), Offset(3.dp.toPx(), 3.dp.toPx()), size, androidx.compose.ui.geometry.CornerRadius(rr.toPx())) }
    m = m.clip(sh).background(C.surface)
    if (C.dark) m = m.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.045f), Color.Transparent)))
    m = m.border(if (KT.hard) 1.5.dp else 1.dp, KT.edge ?: C.line, sh)
    if (onClick != null) m = m.clickable { onClick() }
    Column(m.padding(if (pad) PaddingValues(16.dp) else PaddingValues(horizontal = 16.dp, vertical = 4.dp)), content = content)
}

@Composable
fun Tag(t: String, kind: String = "") { UiState.ver;
    val (bg, fg) = when (kind) {
        "ok" -> Pair(C.good.copy(alpha = 0.18f), C.good)
        "warn" -> Pair(C.accent.copy(alpha = 0.2f), C.accentText)
        "lock" -> Pair(C.hot.copy(alpha = 0.16f), C.hot)
        "live" -> Pair(C.hot, Color.White)
        else -> Pair(C.surface2, C.muted)
    }
    Text(t.uppercase(), color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp,
        modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(bg).padding(horizontal = 8.dp, vertical = 5.dp), maxLines = 1)
}

@Composable
fun PosChip(p: String, size: TextUnit = 10.sp) { UiState.ver;
    Text(lab(p), color = if (p == "POR") Color(0xFF2A1B00) else Color.White, fontSize = size, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(posColor(p)).padding(horizontal = 6.dp, vertical = 3.dp), maxLines = 1)
}

/** Botón de la web: "" normal, "primary", "gold", "ghost"; sm = pequeño; full = ancho completo con margen arriba. */
@Composable
fun Btn(t: String, kind: String = "", sm: Boolean = false, full: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) { UiState.ver;
    val r = RoundedCornerShape(if (Th.skin == "helios") (if (sm) 12.dp else 14.dp) else KT.btn.dp)
    var m = modifier
    if (full) m = m.padding(top = 12.dp).fillMaxWidth()
    // .btn[disabled]{opacity:.55}: atenúa el botón entero (fondo incluido), no solo el texto
    m = m.alpha(if (enabled) 1f else 0.55f).heightIn(min = if (sm) 38.dp else 46.dp).clip(r)
    m = when (kind) {
        "primary" -> m.background(PrimaryBrush)
        "gold" -> m.background(GoldBrush)
        "ghost" -> m.background(Color.White.copy(alpha = 0.07f)).border(1.dp, Color.White.copy(alpha = 0.3f), r)
        "danger" -> if (Th.skin == "helios") segOff(m, r) else m.background(C.surface).border(1.dp, C.bad.copy(alpha = 0.6f), r)
        else -> segOff(m, r)
    }
    m = m.clickable(enabled = enabled) { onClick() }.padding(horizontal = if (sm) 12.dp else 16.dp)
    val col = when (kind) { "primary" -> SunInk; "gold" -> Color(0xFF1B1400); "ghost" -> HeadFg; "danger" -> C.bad; else -> segFg() }
    Box(m, contentAlignment = Alignment.Center) { Text(t, color = col, fontWeight = FontWeight.Bold, fontSize = if (sm) 14.sp else 15.sp, textAlign = TextAlign.Center) }
}
@Composable
fun LinkBtn(t: String, color: Color = C.muted, onClick: () -> Unit) { UiState.ver;
    Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable { onClick() }, contentAlignment = Alignment.Center) { Text(t, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

/** Segmento de pestañas (.seg). fit: "" se desplaza; "fit" reparte el ancho (.seg.fit); "n4" columnas iguales (.seg.fit.n4); "grid4" rejilla de 4 (Formación). */
@Composable
fun Seg(items: List<Pair<String, String>>, sel: String, badge: Map<String, Int> = emptyMap(), fit: String = "", onSel: (String) -> Unit) { UiState.ver;
    // Pestañas subrayadas (dic 2026, igual que .seg de la web): texto en letra deportiva, raya de color bajo la elegida.
    // Si caben, ocupan todo el ancho con la letra algo más grande (hasta 19); si no caben ni a 14, se deslizan y la elegida se
    // centra (igual que segFit de la web). El parámetro fit se mantiene por compatibilidad, ya no cambia el dibujo.
    val sc = rememberScrollState()
    val pos = remember { HashMap<String, Pair<Int, Int>>() }
    var vw by remember { mutableIntStateOf(0) }
    val base = kSize(17f, 17f, 13f)
    val tm = rememberTextMeasurer()
    val dn = LocalDensity.current
    val n = items.size
    val gap = if (n > 4) 10 else 14
    // tamaño que cabe (0 = no cabe: se desliza)
    val fs = remember(items, badge, base, vw, Th.skin) {
        if (vw <= 0 || n == 0) 0f else {
            val st = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = base.sp)
            var w = 0f; var fixed = 0f
            for ((k, l) in items) { w += tm.measure(l, st, maxLines = 1, softWrap = false).size.width; if ((badge[k] ?: 0) > 0) fixed += with(dn) { 25.dp.toPx() } }
            val avail = vw - with(dn) { (4 + gap * (n - 1) + 4).dp.toPx() } - fixed
            val f = minOf(base * 19f / 17f, kotlin.math.floor(base * avail / w * 2f) / 2f)
            if (w > 0f && f >= base * 14f / 17f) f else 0f
        }
    }
    LaunchedEffect(sel, vw, sc.maxValue) {
        val p = pos[sel] ?: return@LaunchedEffect
        if (sc.maxValue > 0 && vw > 0) sc.scrollTo((p.first - (vw - p.second) / 2).coerceIn(0, sc.maxValue))
    }
    Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)) {
        val fitOn = fs > 0f
        Row(Modifier.fillMaxWidth().onGloballyPositioned { vw = it.size.width }.let { if (fitOn) it else it.horizontalScroll(sc) }.padding(horizontal = 2.dp),
            horizontalArrangement = if (fitOn && n > 1) Arrangement.SpaceBetween else Arrangement.spacedBy(20.dp)) {
            for ((k, l) in items) {
                val on = k == sel
                Column(Modifier.width(IntrinsicSize.Max).onGloballyPositioned { pos[k] = Pair(it.positionInParent().x.toInt(), it.size.width) }.clickable { onSel(k) }) {
                    Row(Modifier.heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(l, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = (if (fitOn) fs else base).sp, color = if (on) C.fg else C.muted, maxLines = 1, softWrap = false)
                        val b = badge[k] ?: 0
                        if (b > 0) { Spacer(Modifier.width(5.dp)); Text(b.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(Color(0xFFFF4D6A)).padding(horizontal = 5.dp, vertical = 1.dp)) }
                    }
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (on) SunBrush else SolidColor(Color.Transparent)))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}
/** Botón sin pulsar de la piel Helios: azul con relieve (.btn / .seg button). */
fun segOff(m: Modifier, r: androidx.compose.ui.graphics.Shape): Modifier =
    if (Th.skin != "helios") m.background(C.surface).border(1.dp, C.line, r)
    else if (C.dark) m.background(Brush.linearGradient(listOf(Color(0xFF2B4799), Color(0xFF16275F)))).border(1.dp, Color(0x7396B9FF), r)
    else m.background(Brush.linearGradient(listOf(Color(0xFFF1F5FF), Color(0xFFD6E2FF)))).border(1.dp, Color(0xFF9DB6F2), r)
fun segFg(): Color = if (Th.skin != "helios") C.muted else if (C.dark) Color(0xFFEAF1FF) else Color(0xFF17316F)
/** Pestañas grandes subrayadas (.utabs). */
@Composable
fun UTabs(items: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) { UiState.ver;
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        for ((k, l) in items) {
            val on = k == sel
            Column(Modifier.weight(1f).clickable { onSel(k) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(kCase(l), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = kSize(18f, 18f, 14f).sp, color = if (on) C.fg else C.muted, modifier = Modifier.padding(vertical = 10.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).background(if (on) SunBrush else SolidColor(Color.Transparent)))
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
}

@Composable
fun Inp(v: String, onV: (String) -> Unit, modifier: Modifier = Modifier, ph: String = "", kb: KeyboardType = KeyboardType.Text, pass: Boolean = false, max: Int = 200, big: Boolean = false) { UiState.ver;
    val r = RoundedCornerShape(14.dp)
    BasicTextField(v, { if (it.length <= max) onV(it) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = kb),
        visualTransformation = if (pass) PasswordVisualTransformation() else VisualTransformation.None,
        textStyle = TextStyle(color = C.fg, fontSize = if (big) 22.sp else 17.sp, fontFamily = Body, fontWeight = if (big) FontWeight.Bold else FontWeight.Normal),
        cursorBrush = SolidColor(Cyan),
        modifier = modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 48.dp).clip(r).background(if (C.dark) Color.White.copy(alpha = 0.05f) else Color(0xFFF7F9FF)).border(1.dp, C.line, r).padding(horizontal = 12.dp, vertical = 12.dp),
        decorationBox = { inner -> Box { if (v.isEmpty() && ph.isNotEmpty()) Text(ph, color = C.muted, fontSize = 17.sp); inner() } })
}
@Composable fun FieldLabel(t: String) = Text(t, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
@Composable fun ErrTxt(t: String) { UiState.ver; if (t.isNotEmpty()) Text(t, color = C.bad, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp)) }

/** Interruptor (.sw). */
@Composable
fun Sw(on: Boolean, onChange: (Boolean) -> Unit) { UiState.ver;
    val r = RoundedCornerShape(16.dp)
    Box(Modifier.size(52.dp, 30.dp).clip(r).background(if (on) Brush.horizontalGradient(listOf(Color(0xFFFF9A1F), Color(0xFFFFD23F))) else SolidColor(C.surface2)).clickable { onChange(!on) }, contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.padding(3.dp).size(24.dp).clip(CircleShape).background(Color.White))
    }
}

/** Fila genérica (.prow): icono a la izquierda, nombre/sub y parte derecha. */
@Composable
fun Prow(onClick: (() -> Unit)?, left: (@Composable () -> Unit)?, name: @Composable () -> Unit, sub: (@Composable () -> Unit)? = null, right: (@Composable () -> Unit)? = null, last: Boolean = false) { UiState.ver;
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).let { if (onClick != null) it.clickable { onClick() } else it }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            if (left != null) { left(); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { name(); sub?.invoke() }
            if (right != null) { Spacer(Modifier.width(8.dp)); Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) { right() } }
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}
@Composable fun PName(t: String, color: Color = C.fg) = Text(t, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
@Composable fun Kv(k: String, v: String, vColor: Color = C.fg) { UiState.ver;
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { Text(k, color = C.muted, modifier = Modifier.weight(1f), fontSize = 14.sp); Text(v, color = vColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.End) }
}

// ---------- escudos y caras ----------
@Composable
fun Crest(code: String, size: Dp = 20.dp) { UiState.ver;
    val logo = TLOGO[code] ?: 0L
    var ok by remember(code) { mutableStateOf(false) }
    Box(Modifier.size(size, size * 1.08f), contentAlignment = Alignment.Center) {
        if (!ok) {
            val fill = hslColor(hue(code).toFloat(), 0.58f, 0.38f)
            Canvas(Modifier.fillMaxSize()) {
                val w = this.size.width; val h = this.size.height
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.04f); lineTo(w * 0.92f, h * 0.17f); lineTo(w * 0.92f, h * 0.5f)
                    cubicTo(w * 0.92f, h * 0.78f, w * 0.7f, h * 0.9f, w * 0.5f, h * 0.97f)
                    cubicTo(w * 0.3f, h * 0.9f, w * 0.08f, h * 0.78f, w * 0.08f, h * 0.5f); lineTo(w * 0.08f, h * 0.17f); close()
                }
                drawPath(path, fill); drawPath(path, Color.White, style = Stroke(width = w * 0.06f))
            }
            Text(code, color = Color.White, fontSize = (size.value * 0.3f).sp, fontFamily = Display, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, maxLines = 1)
        }
        if (logo > 0L) AsyncImage(model = IMGP + "teams/" + logo + ".png", contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit, onSuccess = { ok = true })
    }
}

/** Cara del jugador (.ph): camiseta del color del club, dorsal y foto real encima. size: "", "lg", "xl", "mk". */
@Composable
fun Ph(id: Int?, size: String = "", modifier: Modifier = Modifier, pc: Boolean = false) { UiState.ver;
    val p = if (id != null && id < P.size) P[id] else null
    val (w, h, rad) = when (size) { "lg" -> Triple(68.dp, 80.dp, 15.dp); "xl" -> Triple(78.dp, 94.dp, 12.dp); "mk" -> Triple(104.dp, 124.dp, 18.dp); "sg" -> Triple(96.dp, 96.dp, 8.dp); "mc" -> Triple(84.dp, 100.dp, 12.dp); "du" -> Triple(28.dp, 34.dp, 7.dp); else -> Triple(40.dp, 48.dp, 8.dp) }
    val sh = if (size == "lg") RoundedCornerShape(topStart = rad, topEnd = rad) else RoundedCornerShape(rad)
    val hh = hue(p?.t ?: "X").toFloat()
    val tr = if (id != null) tierOf(id) else ""
    val big = size == "lg" || size == "xl" || pc
    val glow = tierCol[tr]?.takeIf { size == "" || size == "sg" }
    // fotos pequeñas: brillo del color de la categoría (0 2px 8px)
    var m = modifier.let { if (glow == null) it else it.drawBehind { for (i in 1..4) drawRoundRect(glow.copy(alpha = .07f), Offset(-i * 1.5f, -i * 1.5f + 2.dp.toPx()), androidx.compose.ui.geometry.Size(this.size.width + i * 3f, this.size.height + i * 3f), androidx.compose.ui.geometry.CornerRadius(rad.toPx() + i * 1.5f)) } }
        .size(w, h).clip(sh).background(Brush.linearGradient(listOf(hslColor(hh, 0.55f, 0.34f), hslColor(hh, 0.62f, 0.16f))))
    // web: .ph[class*=" t-"] aro interior de 2px; en .lg/.xl (y la foto de la ficha) en su lugar sombra interior y brillo inferior del color de la categoría
    if (tr.isNotEmpty() && !big) m = m.border(2.dp, tierCol[tr]!!, sh)
    Box(m, contentAlignment = Alignment.BottomCenter) {
        val shirt = hslColor(hh, 0.68f, 0.5f)
        if (big) Canvas(Modifier.fillMaxSize()) {
            val e = 8.dp.toPx(); val k = Color.Black.copy(alpha = .28f)
            drawRect(Brush.verticalGradient(listOf(k, Color.Transparent), 0f, e))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, k), this.size.height - e, this.size.height))
            drawRect(Brush.horizontalGradient(listOf(k, Color.Transparent), 0f, e))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, k), this.size.width - e, this.size.width))
            tierCol[tr]?.let { tc -> drawRect(Brush.verticalGradient(listOf(Color.Transparent, tc.copy(alpha = .55f)), this.size.height - 14.dp.toPx(), this.size.height)) }
        }
        Canvas(Modifier.fillMaxSize()) {
            val sx = this.size.width / 40f; val sy = this.size.height / 48f; val s = maxOf(sx, sy); val ox = (this.size.width - 40 * s) / 2; val oy = this.size.height - 48 * s
            fun o(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
            drawCircle(Color.White.copy(alpha = 0.88f), radius = 8 * s, center = o(20f, 16f))
            val sp = Path().apply { moveTo(o(2f, 48f).x, o(2f, 48f).y); cubicTo(o(2f, 37f).x, o(2f, 37f).y, o(10f, 31f).x, o(10f, 31f).y, o(20f, 31f).x, o(20f, 31f).y); cubicTo(o(30f, 31f).x, o(30f, 31f).y, o(38f, 37f).x, o(38f, 37f).y, o(38f, 48f).x, o(38f, 48f).y); close() }
            drawPath(sp, shirt)
            val v = Path().apply { moveTo(o(14f, 32f).x, o(14f, 32f).y); lineTo(o(20f, 38f).x, o(20f, 38f).y); lineTo(o(26f, 32f).x, o(26f, 32f).y) }
            drawPath(v, Color.White.copy(alpha = 0.75f), style = Stroke(width = 1.6f * s, cap = StrokeCap.Round))
        }
        if (p != null && p.num > 0) Text(p.num.toString(), color = Color.White, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = (h.value / 6f).sp, modifier = Modifier.padding(bottom = 1.dp))
        if (p != null && p.a != 0L && (p.a > -1_000_000L || p.a <= -10_000_000L)) {
            AsyncImage(model = pimgUrl(p), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        }
        // brillos de la categoría por encima de la foto (.ph.t-g.lg::before, .ph.t-e::before)
        if (tr == "g" && big) Canvas(Modifier.fillMaxSize()) { drawRect(Brush.linearGradient(0f to Color(0x47FFE182), .45f to Color.Transparent, start = Offset.Zero, end = Offset(this.size.width, this.size.height))) }
        if (tr == "e") Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.sweepGradient(listOf(Color(0x477EF0FF), Color(0x3DFF78DC), Color(0x47FFE678), Color(0x477EF0FF))), blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
        }
        // destello que cruza las cartas élite grandes cada 4 s (.ph.t-e.lg::after / .xl::after, animación tiersh)
        if (tr == "e" && (size == "lg" || size == "xl")) {
            val lt = loopMs(4000)
            Canvas(Modifier.fillMaxSize()) {
                val f = lt.value / 4000f; val q = if (f < .55f) 0f else easeInOutF((f - .55f) / .45f)
                val W = this.size.width; val H = this.size.height; val ew = W * 1.8f; val eh = H * 1.8f
                val tx = (-0.7f + 1.4f * q) * ew
                if (q > 0f) translate(-0.4f * W + tx, -0.4f * H) {
                    drawRect(cssGrad(115.0, listOf(.42f to Color.Transparent, .5f to Color.White.copy(alpha = .7f), .58f to Color.Transparent), ew, eh), size = androidx.compose.ui.geometry.Size(ew, eh), blendMode = androidx.compose.ui.graphics.BlendMode.Overlay)
                }
            }
        }
    }
}

private val phCache = HashMap<String, androidx.compose.ui.graphics.ImageBitmap?>()
fun dataUrlBitmap(s: String): androidx.compose.ui.graphics.ImageBitmap? {
    if (!s.startsWith("data:")) return null
    return phCache.getOrPut(s) {
        try { val b = Base64.decode(s.substringAfter(","), Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() } catch (e: Exception) { null }
    }
}
/** Avatar de mánager (.av): foto o inicial sobre su color. */
@Composable
fun Mav(n: String, ph: String, size: Dp = 40.dp, ring: Boolean = false) { UiState.ver;
    val bmp = remember(ph) { dataUrlBitmap(ph) }
    var m = Modifier.size(size).clip(CircleShape).background(hslColor(hue(n).toFloat(), 0.42f, 0.36f))
    if (ring) m = m.border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
    Box(m, contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text((n.firstOrNull() ?: '?').toString(), color = Color.White, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
    }
}

/** Gráfico de valor de los últimos 15 días (spark). */
@Composable
fun Spark(arr: DoubleArray) { UiState.ver;
    if (arr.size < 2) return
    val mn = arr.min(); val mx = arr.max(); val rg = if (mx - mn == 0.0) 1.0 else mx - mn
    val ln = C.hot; val ar = C.hot.copy(alpha = 0.18f); val gr = C.line
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        val W = size.width; val H = size.height; val pl = 8f; val pt = 10f
        fun x(i: Int) = pl + i * (W - 2 * pl) / (arr.size - 1)
        fun y(v: Double) = (pt + (1 - (v - mn) / rg) * (H - 2 * pt)).toFloat()
        drawLine(gr, Offset(pl, y(mx)), Offset(W - pl, y(mx))); drawLine(gr, Offset(pl, y(mn)), Offset(W - pl, y(mn)))
        val a = Path().apply { moveTo(x(0), H - pt); arr.forEachIndexed { i, v -> lineTo(x(i), y(v)) }; lineTo(x(arr.size - 1), H - pt); close() }
        drawPath(a, ar)
        val l = Path().apply { arr.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }
        drawPath(l, ln, style = Stroke(width = 5f, cap = StrokeCap.Round))
        drawCircle(ln, 12f, Offset(x(arr.size - 1), y(arr.last())))
    }
    Row(Modifier.fillMaxWidth()) { Small("mín. " + fmt(mn), modifier = Modifier.weight(1f)); Small("máx. " + fmt(mx)) }
}

/** Icono de la barra inferior (trazo, como en la web). */
@Composable
fun NavIcon(kind: Int, color: Color) { UiState.ver;
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        val st = Stroke(width = 1.8f * s, cap = StrokeCap.Round)
        fun pt(x: Float, y: Float) = Offset(x * s, y * s)
        fun ln(a: Float, b: Float, c: Float, d: Float) = drawLine(color, pt(a, b), pt(c, d), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
        when (kind) {
            0 -> { val p = Path().apply { moveTo(7 * s, 4 * s); lineTo(17 * s, 4 * s); lineTo(17 * s, 9 * s); cubicTo(17 * s, 12 * s, 15 * s, 14 * s, 12 * s, 14 * s); cubicTo(9 * s, 14 * s, 7 * s, 12 * s, 7 * s, 9 * s); close() }
                drawPath(p, color, style = st); ln(7f, 6f, 4f, 6f); ln(4f, 6f, 4f, 7f); ln(17f, 6f, 20f, 6f); ln(20f, 6f, 20f, 7f); ln(12f, 14f, 12f, 18f); ln(8f, 21f, 16f, 21f) }
            1 -> { ln(5f, 20f, 5f, 10f); ln(12f, 20f, 12f, 4f); ln(19f, 20f, 19f, 12f) }
            2 -> { drawRoundRect(color, topLeft = pt(3f, 5f), size = androidx.compose.ui.geometry.Size(18 * s, 14 * s), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * s, 2 * s), style = st)
                ln(12f, 5f, 12f, 19f); ln(3f, 12f, 6f, 12f); ln(18f, 12f, 21f, 12f); drawCircle(color, radius = 2.5f * s, center = pt(12f, 12f), style = st) }
            3 -> { ln(4f, 8f, 18f, 8f); ln(18f, 8f, 15f, 5f); ln(20f, 16f, 6f, 16f); ln(6f, 16f, 9f, 19f) }
            else -> { drawRoundRect(color, topLeft = pt(6f, 4f), size = androidx.compose.ui.geometry.Size(12 * s, 17 * s), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * s, 2 * s), style = st)
                drawRect(color, topLeft = pt(9f, 4f), size = androidx.compose.ui.geometry.Size(6 * s, 3 * s), style = st); ln(9f, 12f, 15f, 12f); ln(9f, 16f, 15f, 16f) }
        }
    }
}

@Composable fun Gap(h: Int) = Spacer(Modifier.height(h.dp))
@Composable fun Hr() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))

// ---------- estados vacíos: solecito Helios encima del mensaje (igual que .panel.emp en la web) ----------
@Composable fun EmptySun() {
    Canvas(Modifier.padding(top = 2.dp, bottom = 10.dp).size(56.dp)) {
        val r = size.minDimension / 2; val c = center
        val ray = Color(0x99FFB224)
        for (k in 0 until 12) {
            // cuñas de 10° cada 30°, empezando en -5° desde arriba (repeating-conic-gradient from -5deg)
            val a0 = -5f + k * 30f - 90f
            drawArc(ray, a0, 10f, true, topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2))
        }
        drawCircle(Color(0x40FFB224), r * 0.5f, c)
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFF3B0), 0.714f to Color(0xFFFFD23F), 1f to Color(0xFFFFB224), center = c, radius = r * 0.42f), r * 0.42f, c)
    }
}
@Composable fun EmptyPanel(title: String, body: String? = null, top: Int = 14) {
    Panel(Modifier.padding(top = top.dp), pad = true) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptySun()
            Text(title, fontWeight = FontWeight.Bold, color = C.fg, textAlign = TextAlign.Center)
            if (body != null) Small(body, modifier = Modifier.padding(top = 6.dp), align = TextAlign.Center)
        }
    }
}
