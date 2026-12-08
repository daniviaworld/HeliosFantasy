package com.daniviaworld.helios

import androidx.compose.foundation.layout.wrapContentSize

import androidx.compose.foundation.layout.offset

import androidx.compose.foundation.layout.size

import androidx.compose.ui.draw.drawBehind

import androidx.compose.ui.draw.rotate

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/* Pestaña Clasificación: carnet, podio, lista, jornadas, carrera y vista de un rival. */

fun sheetMgr(n: String) {
    if (REAL && n != "Tú" && S.rv.any { it.n == n }) { S.vm = n; S.vt = "squad"; S.vr = null; S.tab = "liga"; render(); return }
    if (REAL && n == "Tú") { S.vm = null; S.tab = "team"; render(); return }
}

@Composable
fun FndTag() { UiState.ver;
    Row(Modifier.clip(RoundedCornerShape(999.dp)).background(GoldBrush).padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Crown(12.dp, Color(0xFF2A1B00)); Text("Fundador", color = Color(0xFF2A1B00), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
    }
}
@Composable
fun Crown(size: androidx.compose.ui.unit.Dp, color: Color) { UiState.ver;
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        drawPath(Path().apply { moveTo(3 * s, 18 * s); lineTo(2 * s, 7 * s); lineTo(7.5f * s, 11.5f * s); lineTo(12 * s, 4 * s); lineTo(16.5f * s, 11.5f * s); lineTo(22 * s, 7 * s); lineTo(21 * s, 18 * s); close() }, color)
    }
}
@Composable
fun CupTags(uid: String) { UiState.ver;
    if (clOf(uid) != null) Text("⭐ Campeón de Champions", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFBFD4FF), modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF1B2A7A)).padding(horizontal = 7.dp, vertical = 2.dp))
    if (cupOf(uid) != null) Text("🏆 Campeón de Copa", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A1B00), modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(GoldBrush).padding(horizontal = 7.dp, vertical = 2.dp))
}

@Composable
private fun Carnet() { UiState.ver;
    val u = S.user ?: return; if (!REAL) return
    val r = ranking(true); val i = r.indexOfFirst { it.me }; if (i < 0) return; val me = r[i]
    val fc = favCol(S.fav)?.map { cssColor(it) }
    val f1 = KT.f1 ?: fc?.get(0) ?: Color(0xFFFF4D6D); val f2 = KT.f2 ?: fc?.get(1) ?: Color(0xFF4A1E7A)
    val hel = Th.skin == "helios" || (Th.skin == "club" && Th.club == null)
    val sh = RoundedCornerShape(if (hel) 24.dp else KT.rad.dp)
    Box(Modifier.fillMaxWidth().padding(bottom = 14.dp).shadow(if (KT.hard) 0.dp else 16.dp, sh).clip(sh)
        .background(if (hel) Brush.linearGradient(listOf(Color(0xFF101A4E), lerpC(f2, Color(0xFF4A1E7A), 0.55f))) else Brush.linearGradient(listOf(KT.ka, lerpC(f2, KT.kb, 0.45f))))
        .background(Brush.radialGradient(listOf(f1.copy(alpha = 0.45f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(1000f, 0f), radius = 700f))) {
        if (S.fav.isNotEmpty()) Box(Modifier.align(Alignment.CenterEnd).offset(x = 14.dp).graphicsAlpha(0.16f)) { Crest(S.fav, 170.dp) }
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Mav(u.name.ifEmpty { "Tú" }, S.ph, 68.dp, ring = true)
                Column(Modifier.weight(1f)) {
                    Text(u.name.ifEmpty { "Tú" }, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 26.sp, lineHeight = 27.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(S.lg.name + " · " + (if (S.lg.admin) "Administrador" else "Mánager"), color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
                    if (meFounder()) Box(Modifier.padding(top = 6.dp)) { FndTag() }
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { CupTags(u.uid) }
                }
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Big((i + 1).toString() + "º", 36.sp, Color.White); Text("de " + r.size, color = Color.White.copy(alpha = 0.75f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            // .cn-st: 4 columnas; en pantallas de 380 o menos, rejilla 2x2 y cifras a 17 (como la web)
            val jl = if (me.live) CUR else LAST
            val st = listOf(Pair(countUp(me.tot, "cn-tot-" + S.lg.id).toString(), "Puntos"), Pair(me.j.toString(), if (jl != 0) "Pts J$jl" else "Jornada"), Pair(fmt(me.v), "Valor"), Pair(fmt(S.cash), "Saldo"))
            val two = scrW() <= 380
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in if (two) st.chunked(2) else listOf(st)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((v, l) in row)
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0x61050926)).padding(vertical = 9.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = (if (two) kSize(17f, 15f, 12f) else kSize(19f, 15f, 12f)).sp, color = Color.White, maxLines = 1, softWrap = false)
                            Text(l, color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp))
                        }
                }
            }
        }
    }
}
fun lerpC(a: Color, b: Color, t: Float) = Color(a.red * t + b.red * (1 - t), a.green * t + b.green * (1 - t), a.blue * t + b.blue * (1 - t))
fun Modifier.graphicsAlpha(a: Float) = this.then(Modifier.graphicsLayerAlpha(a))
private fun Modifier.graphicsLayerAlpha(a: Float) = this.alpha(a)
/** Apagado como .off en la web: opacidad y escala de grises (filter: grayscale(1)). */
fun Modifier.offGray(off: Boolean, a: Float = .45f): Modifier = if (!off) this else this.alpha(a).drawWithContent {
    val p = androidx.compose.ui.graphics.Paint().apply { colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }) }
    drawIntoCanvas { c -> c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), p); drawContent(); c.restore() }
}

/** Número que sube de 0 al valor la primera vez que se ve (countUp de la web). */
private val CU_SEEN = HashMap<String, Int>()
@Composable
fun countUp(to: Int, key: String): Int { UiState.ver;
    val first = remember(key, to) { CU_SEEN[key] != to }
    var go by remember(key, to) { mutableStateOf(!first) }
    LaunchedEffect(key, to) { CU_SEEN[key] = to; go = true }
    val v by animateFloatAsState(if (go) to.toFloat() else 0f, tween(if (first) 800 else 0), label = "cu")
    return if (first) v.toInt() else to
}

@Composable
private fun Trend(pm: List<Rv>?, m: Rv, pos: Int) { UiState.ver;
    if (pm == null) return; val pp = pm.indexOf(m) + 1; if (pp == 0) return; val d = pp - pos
    if (d > 0) Text("▲ $d", color = C.good, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
    else if (d < 0) Text("▼ " + (-d), color = C.bad, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
}
private fun kv(m: Rv, k: String): Double = sortKey(m, k)

@Composable
private fun Podium(r: List<Rv>, k: String, pm: List<Rv>?) { UiState.ver;
    // podio metálico (oro, plata, bronce) con corona flotando y brillo periódico en el primero, como la web
    val crownT = loopMs(2600); val sheenT = loopMs(5000)
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        for (ix in listOf(1, 0, 2)) {
            val m = r[ix]; val pl = ix + 1; val fnd = if (m.me) m.fnd else isFounder(m.uid)
            val mc = when (pl) { 1 -> Color(0xFFFFD23F); 2 -> Color(0xFFC9D3F2); else -> Color(0xFFE49A5B) }
            val metal = when (pl) { 1 -> tierFrame("g")!!; 2 -> tierFrame("s")!!; else -> tierFrame("b")!! }
            Column(Modifier.weight(if (pl == 1) 1.12f else 1f).clip(RoundedCornerShape(16.dp)).clickable { sheetMgr(m.n) }
                .let { if (pl != 1) it else it.drawWithContent {
                    drawContent()
                    // .pd1::before: franja de brillo que cruza cada 5 s
                    val loc = sheenT.value - 500L
                    if (Fx.on && loc >= 0 && loc < 1400) {
                        val q = easeOutF(loc / 1400f); val bw = 60.dp.toPx(); val x0 = -80.dp.toPx() + q * (size.width * 1.3f + 80.dp.toPx())
                        val sk = size.height * Math.tan(Math.toRadians(18.0)).toFloat() / 2
                        val path = Path().apply { moveTo(x0 + sk, 0f); lineTo(x0 + bw + sk, 0f); lineTo(x0 + bw - sk, size.height); lineTo(x0 - sk, size.height); close() }
                        drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .32f), Color.Transparent), x0 - sk, x0 + bw + sk))
                    }
                } }
                .padding(top = if (pl == 1) 24.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(bottom = 6.dp), contentAlignment = Alignment.TopCenter) {
                    val sz = if (pl == 1) 72.dp else 58.dp
                    Box(Modifier.padding(top = if (pl == 1) 10.dp else 0.dp)
                        .let { if (pl == 1 || fnd) it else it.drawBehind { for (i in 1..6) drawCircle(mc.copy(alpha = .09f), size.minDimension / 2 + i * 2.6f) } }
                        .border(3.dp, mc, CircleShape).padding(3.dp)) { Mav(m.n, m.ph, sz - 6.dp) }
                    if (pl == 1) Box(Modifier.graphicsLayer { val f = crownT.value / 2600f; translationY = (-8).dp.toPx() - 3.dp.toPx() * easeInOutF(if (f < .5f) f * 2 else (1 - f) * 2) }) { Crown(26.dp, Color(0xFFFFD23F)) }
                    if (REAL && m.fav.isNotEmpty()) Box(Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp)) { Crest(m.fav, if (pl == 1) 30.dp else 26.dp) }
                }
                Text(m.n, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (m.me) Cyan else C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (REAL) CupTags(if (m.me) S.user!!.uid else m.uid)
                if (fnd) Box(Modifier.padding(top = 3.dp)) { FndTag() }
                val v = kv(m, k).toInt()
                Text(num(countUp(v, "pd-$k-" + m.n)) + " pts", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = C.fg, modifier = Modifier.padding(top = 1.dp))
                Trend(pm, m, pl)
                val h = when (pl) { 1 -> 84.dp; 2 -> 62.dp; else -> 46.dp }
                val bsh = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(h)
                    .drawBehind { // sombra (oro: resplandor anaranjado)
                        val sc = if (pl == 1) Color(0xFFFFB428).copy(alpha = .07f) else Color.Black.copy(alpha = .06f)
                        for (i in 1..6) drawRoundRect(sc, Offset(-i * 1.5f, 6.dp.toPx() + i * 1.2f), androidx.compose.ui.geometry.Size(size.width + i * 3f, size.height), androidx.compose.ui.geometry.CornerRadius(16.dp.toPx() + i))
                    }
                    .clip(bsh)
                    .drawBehind {
                        drawRect(cssGrad(150.0, metal, size.width, size.height))
                        drawRect(Color.White.copy(alpha = if (pl == 1) .7f else .65f), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
                        drawRect(Color.Black.copy(alpha = .2f), Offset(0f, size.height - 3.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
                    }
                    .border(.6.dp, Color.Black.copy(alpha = .45f), bsh), contentAlignment = Alignment.Center) {
                    Text(pl.toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 34.sp, color = Color(0xFF1B1204),
                        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.White.copy(alpha = .55f), Offset(0f, 2f), 0f)))
                }
            }
        }
    }
}

@Composable
private fun RkBar() { UiState.ver;
    val sel = rkSel()
    val items = rkOpts().takeLast(38).reversed().map { r ->
        val v = if (r == CUR && liveOn() && S.rp[r] == null) myLive() else (S.rp[r] ?: 0)
        Triple(r, v.toString(), true)
    }
    JBar(items, sel, { it == CUR && liveOn() }, Modifier.padding(top = 12.dp)) { S.rkR = it; render() }
    if (REAL && roundsDone().contains(sel)) Btn("Portada de la jornada $sel", "ghost", sm = true, modifier = Modifier.padding(top = 0.dp)) { newsOpen(false, sel) }
}

// ---------- carrera ----------
class RaceM(val n: String, val uid: String, val me: Boolean, val rp: Map<Int, Int>, val ph: String)
class RaceD(val ms: List<RaceM>, val rounds: List<Int>)
fun raceData(): RaceD? {
    val u = S.user ?: return null; if (!REAL) return null
    val ms = listOf(RaceM("Tú", u.uid, true, S.rp, S.ph)) + S.rv.map { RaceM(it.n, it.uid, false, it.rp, it.ph) }
    val done = roundsDone(); val rs = HashSet<Int>()
    for (m in ms) for (r in m.rp.keys) if (done.contains(r)) rs.add(r)
    val rounds = rs.sorted()
    if (rounds.size < 2 || ms.size < 2) return null
    return RaceD(ms, rounds)
}
object Race { var timerOn by mutableStateOf(false) }

@Composable
fun RaceBox() { UiState.ver;
    val D = raceData() ?: return
    if (!(S.raceR != null && D.rounds.contains(S.raceR!!))) S.raceR = D.rounds.last()
    var rr by remember { mutableStateOf(S.raceR!!) }
    LaunchedEffect(Race.timerOn) {
        if (!Race.timerOn) return@LaunchedEffect
        rr = D.rounds[0]; S.raceR = rr
        while (Race.timerOn) {
            delay(1300)
            val i = D.rounds.indexOf(rr)
            if (i < 0 || i >= D.rounds.size - 1) { Race.timerOn = false; S.racePlay = false; break }
            rr = D.rounds[i + 1]; S.raceR = rr
        }
    }
    val r = rr
    fun tot(m: RaceM, x: Int): Int { var t = 0; for (q in D.rounds) if (q <= x) t += m.rp[q] ?: 0; return t }
    val i0 = D.rounds.indexOf(r); val pr = if (i0 > 0) D.rounds[i0 - 1] else null
    fun srt(x: Int) = D.ms.map { Pair(it, tot(it, x)) }.sortedByDescending { it.second }
    val cur = srt(r); val prev = if (pr != null) srt(pr) else cur; val mx = maxOf(1, cur[0].second)
    val meI = cur.indexOfFirst { it.first.me }; val meD = if (meI >= 0) prev.indexOfFirst { it.first.me } - meI else 0
    val msg = if (meI >= 0) (if (meI == 0) "Eres el líder de la liga" else "Vas " + (meI + 1) + "º, a " + (cur[0].second - cur[meI].second) + " puntos del líder") + (if (meD > 0) " · subes $meD" else if (meD < 0) " · bajas " + (-meD) else "") else ""
    Small("Jornada $r · $msg", modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 12.dp))
    val H = 60
    Box(Modifier.fillMaxWidth().height((D.ms.size * H).dp)) {
        for (m in D.ms) {
            val pos = cur.indexOfFirst { it.first === m }; val t = cur[pos].second
            val d = prev.indexOfFirst { it.first === m } - pos
            val top by animateDpAsState((pos * H).dp, tween(900), label = "rt")
            val w by animateFloatAsState(maxOf(5, Math.round(t.toFloat() / mx * 100)) / 100f, tween(900), label = "rw")
            Row(Modifier.offset(y = top).fillMaxWidth().height(H.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val rc = when (pos) { 0 -> Color(0xFFFFD23F); 1 -> Color(0xFFC9D3F2); 2 -> Color(0xFFE49A5B); else -> C.muted }
                Text((pos + 1).toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = rc, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Mav(m.n, m.ph)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.n, fontWeight = FontWeight.Bold, color = if (m.me) Cyan else C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                        if (d > 0) Text(" ▲$d", color = C.good, fontSize = 11.sp, fontWeight = FontWeight.Bold) else if (d < 0) Text(" ▼" + (-d), color = C.bad, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.surface2)) {
                        Box(Modifier.fillMaxWidth(w).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(if (m.me) Brush.horizontalGradient(listOf(Cyan, Cyan)) else SunBrush))
                    }
                }
                Text("$t pts", fontWeight = FontWeight.Bold, color = C.fg, fontSize = 14.sp)
            }
        }
    }
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(SunBrush).clickable {
            if (Race.timerOn) { Race.timerOn = false; S.racePlay = false } else { S.racePlay = true; Race.timerOn = true }
        }, contentAlignment = Alignment.Center) { Text(if (Race.timerOn) "❚❚" else "▶", color = SunInk, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (x in D.rounds) {
                val on = x == r
                Text(x.toString(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) SunInk else C.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(if (on) SunBrush else Brush.linearGradient(listOf(C.surface2, C.surface2))).clickable { Race.timerOn = false; S.racePlay = false; rr = x; S.raceR = x }.wrapContentHeight())
            }
        }
    }
}

// ---------- Copa, Champions y Liga de ligas: tres fichas compactas en una fila (.cmprow de la web) ----------
@Composable
fun CopaCards() { UiState.ver;
    if (!REAL) return
    val tiles = ArrayList<@Composable RowScope.() -> Unit>()
    for (k in listOf("copa", "cl")) {
        withCmp(k) { copaCfg() } ?: continue
        val txt = withCmp(k) {
            val br = copaBracket()
            if (br == null) "Pendiente de sorteo"
            else if (br.champ != null) "Campeón: " + copaName(br.champ)
            else { val m = copaMine(br); when { m == null -> "Mira el cuadro"; m.st == "grp" -> "Grupo " + m.g!!.name + " · vas " + m.pos + "º"; m.st == "outg" -> "Eliminado en la fase de grupos"; m.st == "out" -> "Eliminado en " + m.R!!.stage.lowercase(); m.st == "champ" -> "¡Eres el campeón!"; k == "cl" && m.st != "next" -> "Sigue el cuadro"; else -> m.R!!.stage + " · " + copaJ(m.R) } }
        }
        tiles.add(if (k == "cl") ({ ClTile(txt) }) else ({ CopaTile(txt) }))
    }
    if (S.lg.id != null) tiles.add { LlTile() }
    if (tiles.isEmpty()) return
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (t in tiles) t() }
}

/** Una ficha: icono redondo, nombre y una línea de estado (máx. 2 líneas). */
@Composable
fun RowScope.CmpTile(sh: Shape, bg: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit, title: @Composable () -> Unit, txt: String, txtColor: Color, badge: Int = 0, badgeRing: Color = Color.Transparent, deco: @Composable BoxScope.() -> Unit = {}) {
    Box(Modifier.weight(1f).fillMaxHeight().then(bg).clickable { onClick() }) {
        deco()
        Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) { icon() }
            Box(Modifier.padding(top = 5.dp)) { title() }
            FitText(txt, 13f, 2) { f, ok -> Text(txt, color = txtColor, fontSize = f.sp, lineHeight = (f * 1.25f).sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Clip, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp), onTextLayout = ok) }
        }
        if (badge > 0) Text(badge.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).border(2.dp, badgeRing, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFF4D6D)).widthIn(min = 20.dp).padding(horizontal = 6.dp, vertical = 1.dp))
    }
}
@Composable fun TileTitle(t: String, color: Color? = null, brush: Brush? = null, ls: Float = .05f) =
    FitText(t, 15f, 1) { f, ok -> Text(t.uppercase(), color = color ?: Color.Unspecified, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = f.sp, lineHeight = (f * 1.1f).sp, letterSpacing = (f * ls).sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
        style = if (brush != null) androidx.compose.ui.text.TextStyle(brush = brush) else androidx.compose.ui.text.TextStyle.Default, onTextLayout = ok) }

/** Texto que empieza a [start] sp y se reduce (hasta 10) si no cabe en [lines] líneas o tendría que partir una palabra (cmpFit de la web). */
@Composable
fun FitText(key: String, start: Float, lines: Int, content: @Composable (Float, (androidx.compose.ui.text.TextLayoutResult) -> Unit) -> Unit) {
    var f by remember(key, start) { mutableFloatStateOf(start) }
    content(f) { r ->
        var bad = r.hasVisualOverflow || r.lineCount > lines
        if (!bad) for (i in 0 until r.lineCount - 1) { val e = r.getLineEnd(i); val t = r.layoutInput.text.text
            if (e in 1 until t.length && t[e - 1].isLetterOrDigit() && t[e].isLetterOrDigit()) { bad = true; break } }
        if (bad && f > 10f) f -= 0.5f
    }
}

/** .copacard de la web, en ficha: dorada con copa de fondo. */
@Composable
private fun RowScope.CopaTile(txt: String) { UiState.ver;
    val sh = RoundedCornerShape(16.dp); val hel = Th.skin == "helios"
    val gold = if (hel) Color(0xFFF6C945) else C.gold
    val hot = if (hel) Color(0xFFFB9140) else lerpC(C.gold, C.hot, .5f)
    val ink = if (hel || (0.2126f * gold.red + 0.7152f * gold.green + 0.0722f * gold.blue) > .45f) Color(0xFF241900) else Color.White
    CmpTile(sh, Modifier.shadow(8.dp, sh, ambientColor = gold, spotColor = gold).clip(sh).background(Brush.linearGradient(listOf(gold, hot), start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(400f, 420f))),
        { copaOpen("copa") },
        { Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.38f)).border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) { Text("🏆", fontSize = 20.sp) } },
        { TileTitle("Copa", color = ink) }, txt, ink.copy(alpha = .85f),
        deco = { Text("🏆", fontSize = 48.sp, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 14.dp).rotate(-14f).graphicsAlpha(0.16f)) })
}

/** .clcard de la web, en ficha: azul noche con el trofeo plateado. */
@Composable
private fun RowScope.ClTile(txt: String) { UiState.ver;
    val sh = RoundedCornerShape(16.dp)
    CmpTile(sh, Modifier.shadow(8.dp, sh).clip(sh).background(Color(0xFF050C3A))
        .drawBehind { drawRect(Brush.radialGradient(0f to Color(0xFF2A52D0), 0.45f to Color(0xFF0C1F78), 1f to Color(0xFF050C3A), center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, 0f), radius = size.width * 1.2f)) }
        .border(1.dp, Color(0xFF5F86E6), sh),
        { copaOpen("cl") },
        { Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).border(1.dp, Color(0x80BED7FF), CircleShape), contentAlignment = Alignment.Center) { Trophy(25, listOf(Color.White, Color(0xFFC7D9FF), Color(0xFF6F8FD8))) } },
        { TileTitle("Champions", brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFAAC4FF)))) }, txt, Color(0xFFC9DBFF))
}

@Composable
fun ViewLiga() { UiState.ver;
    if (S.sort == "cash") S.sort = "tot"
    val k = S.sort; val r = ranking()
    val raceOn = S.race && REAL && S.rv.isNotEmpty()
    if ((!raceOn || !Rx.show) && Race.timerOn) Race.timerOn = false
    Carnet()
    H2("Clasificación")
    Small(S.lg.name + " · " + (S.rv.size + 1) + (if (S.rv.isNotEmpty()) " mánagers" else " mánager") + " · jornada " + (if (CUR != 0) CUR else 8) + " de 38", modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
    CopaCards()
    val segs = mutableListOf("tot" to "Puntos", "j" to ("Jornada " + (if (rkSel() == CUR && liveOn()) "$CUR ●" else (if (rkSel() != 0) rkSel().toString() else "–"))), "val" to "Valor")
    if (REAL && S.rv.isNotEmpty()) segs.add("race" to "Récords")
    Seg(segs, if (raceOn) "race" else k, fit = "n4") { x -> if (x == "race") { S.race = true; S.raceR = null; Race.timerOn = false } else { S.sort = x; S.race = false; Race.timerOn = false }; render() }
    if (raceOn) { RecBox() }
    else {
        if (REAL && k == "j" && rkOpts().isNotEmpty()) RkBar()
        val pod = r.size >= 3 && (k == "tot" || k == "j")
        val pm = if (REAL && CUR != 0 && k == "tot") r.sortedByDescending { it.tot - it.j } else null
        if (pod) Podium(r, k, pm)
        val rows = r.withIndex().drop(if (pod) 3 else 0)
        if (rows.isNotEmpty()) Panel(Modifier.padding(top = if (pod) 0.dp else 12.dp)) {
            for ((idx, item) in rows.withIndex()) {
                val (i, m) = item
                val main = if (k == "tot" || k == "j") num(kv(m, k).toInt()) + " pts" else fmt(kv(m, k))
                val sub = if (k == "tot") "Jornada " + (if (m.live) "$CUR en directo" else (if (LAST != 0) LAST.toString() else "–")) + ": " + m.j + " pts" else "Valor " + fmt(m.v) + " · " + m.pl + " jug."
                val fnd = if (m.me) m.fnd else isFounder(m.uid)
                val adminUid = Cloud.LD[S.lg.id]?.get("adminUid")
                val mk = if (m.me) S.lg.admin else (adminUid != null && m.uid == adminUid)
                val fc = favCol(m.fav)?.map { cssColor(it) }
                val rsh = RoundedCornerShape(16.dp)
                val shine = if (fnd) loopMs(4800) else if (m.me) loopMs(5600) else null
                Box(Modifier.fillMaxWidth().let { if (fnd) it.fndFrame(fc, shine!!, ring = m.me) else if (m.me) it.fndFrame(fc, shine!!, me = true) else if (fc != null) it.layout { me, c -> val e = 8.dp.roundToPx(); val pl = me.measure(c.copy(minWidth = c.maxWidth + 2 * e, maxWidth = c.maxWidth + 2 * e)); layout(c.maxWidth, pl.height) { pl.place(-e, 0) } }.padding(vertical = 2.dp).clip(rsh).background(Brush.horizontalGradient(0f to fc[0].copy(alpha = 0.30f), 0.62f to fc.getOrElse(1) { fc[0] }.copy(alpha = 0.15f), 1f to Color.Transparent)).padding(horizontal = 8.dp) else it }
                    ) {
                    if (fc != null) Box(Modifier.matchParentSize()) { Box(Modifier.align(Alignment.CenterEnd).wrapContentSize(unbounded = true).offset(x = 14.dp).rotate(-8f).graphicsAlpha(0.13f)) { Crest(m.fav, 92.dp) } }
                    Prow({ sheetMgr(m.n) }, {
                        val meC = m.me && !fnd
                        Box(Modifier.size(32.dp).let { if (meC) it.shadow(6.dp, CircleShape, ambientColor = Cyan, spotColor = Cyan) else it }.clip(CircleShape).background(if (meC) Brush.linearGradient(listOf(Color(0xFFA5F3FC), Color(0xFF22D3EE), Color(0xFF0891B2))) else androidx.compose.ui.graphics.SolidColor(C.surface2)), contentAlignment = Alignment.Center) { Text((i + 1).toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 17.sp, color = if (meC) Color(0xFF04202A) else C.muted) }
                        Spacer(Modifier.width(12.dp))
                        if (fnd) FndAv(m.n, m.ph) else if (meC) MeAv(m.n, m.ph) else Mav(m.n, m.ph)
                    }, {
                        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PName(m.n, Modifier)
                            if (REAL) { val mt = medTag(if (m.me) S.user!!.uid else m.uid); if (mt.isNotEmpty()) Text(mt, fontSize = 13.sp) }
                            if (fnd) FndTag()
                            if (mk && !fnd) Text("Creador", color = C.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.border(1.dp, C.line, RoundedCornerShape(999.dp)).padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }, { Text(sub, color = C.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }, { Text(main, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = if (main.length > 11) 20.sp else 23.sp, color = C.fg, maxLines = 1, softWrap = false); Trend(pm, m, i + 1) }, last = idx == rows.size - 1 || fc != null)
                }
            }
        }
    }
    if (S.rv.isEmpty()) Panel(Modifier.padding(top = 12.dp), pad = true) {
        Text("Invita a tus amigos", fontWeight = FontWeight.Bold, color = C.fg)
        Small("Comparte el código " + S.lg.code + " para que se unan a la liga.", modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        Btn("Copiar invitación", sm = true) { Ui.copy(inviteText(), "Invitación copiada") }
    }
}

/** Fila del fundador (.prow.fnd de la web): marco de oro, brillo suave y un destello que la recorre cada pocos segundos. */
private val FndMetal = listOf(0f to Color(0xFFFFF6C2), .22f to Color(0xFFE9B91F), .44f to Color(0xFF8F5F08), .62f to Color(0xFFFFE98A), .82f to Color(0xFFC98D12), 1f to Color(0xFFFFF1A8))
/** «Tú» (.prow.me de la web): el mismo marco en metal cian. */
private val MeMetal = listOf(0f to Color(0xFFE6FCFF), .22f to Color(0xFF22D3EE), .44f to Color(0xFF0B5E7A), .62f to Color(0xFFA5F3FC), .82f to Color(0xFF0891B2), 1f to Color(0xFFCFFAFE))
/** me = marco cian de tu fila; ring = aro cian alrededor del marco de oro (tu fila si eres el fundador). */
fun Modifier.fndFrame(fc: List<Color>?, shine: androidx.compose.runtime.State<Long>, me: Boolean = false, ring: Boolean = false): Modifier {
    val outer = RoundedCornerShape(17.dp); val inner = RoundedCornerShape(14.dp)
    val glow = if (me) Color(0xFF22D3EE) else Color(0xFFFFBE32); val per = if (me) 5600f else 4800f
    return this.layout { me, c -> val e = 10.dp.roundToPx(); val pl = me.measure(c.copy(minWidth = c.maxWidth + 2 * e, maxWidth = c.maxWidth + 2 * e)); layout(c.maxWidth, pl.height) { pl.place(-e, 0) } }
        .padding(vertical = 4.dp)
        .let { if (ring) it.shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE)).border(2.dp, Color(0xF222D3EE), RoundedCornerShape(22.dp)).padding(5.dp) else it }
        .shadow(12.dp, outer, ambientColor = glow, spotColor = glow)
        .clip(outer).drawBehind { drawRect(Brush.linearGradient(*(if (me) MeMetal else FndMetal).toTypedArray(), start = Offset.Zero, end = Offset(size.width, size.width))) }
        .padding(3.dp).clip(inner).background(C.surface)
        .background(if (fc != null) Brush.horizontalGradient(0f to fc[0].copy(alpha = 0.30f), 0.62f to fc.getOrElse(1) { fc[0] }.copy(alpha = 0.15f), 1f to Color.Transparent)
            else if (me) Brush.horizontalGradient(0f to Color(0x3322D3EE), .8f to Color.Transparent) else Brush.horizontalGradient(0f to Color(0x29FFD23F), .8f to Color.Transparent))
        .drawWithContent {
            drawContent()
            val p = shine.value / per; if (p >= .4f) return@drawWithContent
            val e = easeInOutF(p / .4f); val w = size.width; val cx = -0.3f * w + e * 1.6f * w; val bw = .21f * w
            drawRect(Brush.linearGradient(0f to Color.Transparent, .5f to (if (me) Color(0x42C8FAFF) else Color(0x57FFECAA)), 1f to Color.Transparent, start = Offset(cx - bw, 0f), end = Offset(cx + bw, size.height * .27f)))
        }
        .padding(horizontal = 8.dp)
}
@Composable
fun MeAv(n: String, ph: String) { UiState.ver;
    Box(Modifier.drawBehind {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(Color(0x9922D3EE), Color.Transparent), radius = r + 14.dp.toPx()), r + 14.dp.toPx())
        drawCircle(Color(0xFF22D3EE), r + 2.5f.dp.toPx())
    }) { Mav(n, ph) }
}
@Composable
fun FndAv(n: String, ph: String) { UiState.ver;
    Box {
        Box(Modifier.drawBehind {
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFC83C), Color.Transparent), radius = r + 14.dp.toPx()), r + 14.dp.toPx())
            drawCircle(Color(0xFFFFD23F), r + 2.5f.dp.toPx())
        }) { Mav(n, ph) }
        Box(Modifier.offset(x = (-7).dp, y = (-12).dp).rotate(-24f)) { Crown(22.dp, Color(0xFFFFD23F)) }
    }
}

// ---------- vista de un rival ----------
@Composable
fun ViewRival() { UiState.ver;
    val m = S.rv.firstOrNull { it.n == S.vm }
    if (m == null) { S.vm = null; ViewLiga(); return }
    val ids = m.sq.mapNotNull { fromA(it) }.filter { it < P.size }
    val listed = S.listings.filter { it.seller == m.n }.map { it.id }.toSet()
    Row(verticalAlignment = Alignment.CenterVertically) { Btn("‹ Clasificación", "ghost", sm = true) { S.vm = null; render() } }
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Mav(m.n, m.ph, 60.dp)
        Column(Modifier.weight(1f)) { H2(m.n, size = 28.sp); Small(ids.size.toString() + " jugadores") }
        Column(horizontalAlignment = Alignment.End) {
            Big((m.tot + (if (REAL && liveCounts(m.rp, m.r0)) liveFor(m.lu, m.co, m.cp, m.uid) else 0)).toString(), 30.sp)
            Small("PUNTOS", size = 10.5.sp, weight = FontWeight.Bold)
        }
    }
    UTabs(listOf("squad" to "Plantilla", "pts" to "Puntos") + (if (REAL && m.uid.isNotEmpty()) listOf("vs" to "Cara a cara") else emptyList()), S.vt) { S.vt = it; render() }
    if (REAL && S.vt != "vs") MedShelf(m.uid)
    Column(Modifier.padding(top = 14.dp)) {
        if (S.vt == "vs" && REAL && m.uid.isNotEmpty()) VsView(m)
        else if (S.vt == "pts") {
            val done = roundsDone().toMutableList(); if (liveOn() && !done.contains(CUR)) done.add(CUR)
            if (done.isEmpty()) EmptyPanel("Todavía no hay jornadas terminadas.", top = 0)
            else {
                val r0 = m.r0 ?: CUR; val cnt = done.filter { it >= r0 }
                val sel = if (S.vr != null && done.contains(S.vr!!)) S.vr!! else (if (cnt.isNotEmpty()) cnt.last() else done.last())
                fun isLive(r: Int) = r == CUR && liveOn() && m.rp[r] == null
                val mlive = liveFor(m.lu, m.co, m.cp, m.uid)
                JBar(done.takeLast(12).map { r -> Triple(r, if (r < r0) "–" else (m.rp[r]?.toString() ?: (if (isLive(r)) mlive.toString() else "0")), r >= r0) }, sel, { isLive(it) }) { S.vr = it; render() }
                val PL = ptsLineup(sel, m.uid, LU(m.lu ?: emptyMap(), m.co, m.cp)); val L = PL.lu; val cap = PL.cp?.let { fromA(it) }; val capOn = rb("cap")
                val has = POS.any { pos -> (L[pos] ?: emptyList()).any { a -> fromA(a)?.let { it < P.size } == true } }
                if (sel < r0) Panel(pad = true) { Text("Jornada $sel: antes de entrar a la liga.", fontWeight = FontWeight.Bold, color = C.fg); Small("Esta jornada no cuenta para este mánager.", modifier = Modifier.padding(top = 6.dp)) }
                else if (has) {
                    Panel { Kv(if (isLive(sel)) "Jornada $sel · EN DIRECTO (provisional)" else "Jornada $sel", m.rp[sel]?.let { "$it pts" } ?: (if (isLive(sel)) "$mlive pts" else "–")) }
                    Pitch(Modifier.padding(top = 12.dp)) {
                        for (pos in listOf("DEL", "MED", "DEF", "POR")) PitchRow {
                            for (a in L[pos] ?: emptyList()) { val id = fromA(a) ?: continue; if (id >= P.size) continue
                                val c = capOn && cap == id
                                Slot(pos, id, roundPts(id, sel) * (if (c) 2 else 1), c) { sheetPlayer(id) } }
                        }
                    }
                } else Panel(pad = true) { Text("Este mánager aún no ha guardado alineación.", fontWeight = FontWeight.Bold, color = C.fg) }
            }
        } else {
            var any = false
            for (pos in POS + "ENT") {
                val g = ids.filter { P[it].p == pos }.sortedByDescending { P[it].pts }
                if (g.isEmpty()) continue; any = true
                H3(POSN[pos] + (if (pos == "ENT") "es" else "s") + " (" + g.size + ")", bottomPad = 0, pos = pos)
                for (id in g) SquadCard(id, listed.contains(id), m)
            }
            if (!any) Panel(pad = true) { Text("Todavía no tiene jugadores.", fontWeight = FontWeight.Bold, color = C.fg) }
        }
    }
}

/** Sala de trofeos. */
@Composable
fun MedShelf(uid: String) { UiState.ver; TroBtn(uid) }

/** Gráfica de tu puesto en la general al acabar cada jornada (posChart de la web, mismo dibujo en una caja de 320×132). */
@Composable
fun PosChart(uid: String) { UiState.ver;
    val q = medOf(uid).pos; if (q.size < 2) return
    val N = q.maxOf { it.third }; val last = q.last(); val best = q.minOf { it.second }
    Section("Tu posición jornada a jornada") {
        Panel(pad = true) {
            val lineC = C.line; val mutedC = C.muted; val surf = C.surface
            val tm = androidx.compose.ui.text.rememberTextMeasurer()
            val st = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = mutedC)
            Canvas(Modifier.fillMaxWidth().aspectRatio(320f / 132f)) {
                val k = size.width / 320f; val W = 320f; val H = 132f; val L = 30f; val R = 14f; val Tp = 12f; val B = 24f
                fun X(i: Int) = (L + (W - L - R) * (i.toFloat() / (q.size - 1))) * k
                fun Y(p: Int) = (Tp + (H - Tp - B) * (if (N <= 1) 0f else (p - 1f) / (N - 1f))) * k
                for (r in 1..N) { if (N > 10 && r != 1 && r != N && r % 2 == 1) continue; drawLine(lineC, Offset(L * k, Y(r)), Offset((W - R) * k, Y(r)), 1f * k) }
                fun label(t: String, x: Float, y: Float, align: Int) { val lay = tm.measure(t, st.copy(fontSize = (10f * k / density).sp)); val ox = when (align) { 0 -> x - lay.size.width / 2f; 1 -> x - lay.size.width; else -> x }; drawText(lay, topLeft = Offset(ox, y - lay.size.height * .78f)) }
                label("1.º", (L - 8) * k, Y(1) + 4 * k, 1); if (N > 1) label("$N.º", (L - 8) * k, Y(N) + 4 * k, 1)
                val path = androidx.compose.ui.graphics.Path(); q.forEachIndexed { i, x -> if (i == 0) path.moveTo(X(i), Y(x.second)) else path.lineTo(X(i), Y(x.second)) }
                drawPath(path, Brush.horizontalGradient(listOf(Color(0xFFFFD23F), Color(0xFFFF8A3D)), X(0), X(q.size - 1)), style = androidx.compose.ui.graphics.drawscope.Stroke(3f * k, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                q.forEachIndexed { i, x -> val lst = i == q.size - 1; val rr = (if (lst) 5.5f else 3.5f) * k; val c = Offset(X(i), Y(x.second))
                    drawCircle(if (x.second == 1) Color(0xFFFFE27A) else Color(0xFFFFB224), rr, c)
                    drawCircle(if (lst) Color.White else surf, rr, c, style = androidx.compose.ui.graphics.drawscope.Stroke((if (lst) 2.5f else 2f) * k)) }
                listOf(0, (q.size - 1) / 2, q.size - 1).distinct().forEach { i -> label("J" + q[i].first, X(i), (H - 6) * k, 0) }
            }
            val bold = androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = C.fg)
            Text(androidx.compose.ui.text.buildAnnotatedString {
                append("Ahora vas "); pushStyle(bold); append("${last.second}.º"); pop(); append(" de ${last.third}. Tu mejor puesto: "); pushStyle(bold); append("$best.º"); pop(); append(".")
            }, color = C.muted, fontSize = 13.sp, lineHeight = 17.5.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ---------- cara a cara: tú contra otro mánager (vsHtml en la web, solo lectura) ----------
@Composable
private fun VsBar(lab: @Composable () -> Unit, a: Double, b: Double, f: (Double) -> String, first: Boolean) {
    val x = Math.max(0.0, a); val y = Math.max(0.0, b); val t = x + y; val pa = if (t > 0) Math.round(x / t * 100).toFloat() / 100f else .5f
    Column(Modifier.fillMaxWidth().let { if (first) it else it.drawBehind { drawRect(C.line, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) } }.padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(f(a), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (a > b) Color(0xFFFFD23F) else C.fg, modifier = Modifier.widthIn(min = 60.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { lab() }
            Text(f(b), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (b > a) Color(0xFFFFD23F) else C.fg, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 60.dp))
        }
        Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF3D6BFF))) {
            if (pa > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(pa).background(Brush.horizontalGradient(listOf(Color(0xFFFF8A3D), Color(0xFFFFD23F)))))
        }
    }
}
@Composable private fun VsLab(t: String) = Text(t, color = C.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
fun seasonPts(id: Int): Int = if (id < P.size) P[id].jp.values.sum() else 0
private class VsCup(val c: String, val e: String, val lab: String, val pm: Int, val pt: Int, val res: Int?)
private fun vsCup(u: String): List<VsCup> {
    val me = S.user?.uid ?: return emptyList(); val out = ArrayList<VsCup>()
    for ((k, c, e) in listOf(Triple("copa", "Copa", "🏆"), Triple("cl", "Champions", "⭐"))) {
        val br = try { withCmp(k) { copaBracket() } } catch (x: Exception) { null } ?: continue
        fun add(t: Tie, lab: String) {
            if (t.bye || t.pa == null || t.pb == null) return
            val ma = t.a == me; val mb = t.b == me; val ua = t.a == u; val ub = t.b == u
            if (!((ma && ub) || (mb && ua))) return
            val pm = if (ma) t.pa else t.pb; val pt = if (ma) t.pb else t.pa
            out.add(VsCup(c, e, lab, pm, pt, if (t.w == me) 1 else if (t.w == u) -1 else if (t.w == TBD && pm == pt) 0 else null))
        }
        br.groups?.groups?.forEach { g -> g.days.forEach { d -> d.ties.forEach { add(it, "Grupo " + g.name + " · jornada " + d.r) } } }
        br.rounds.forEach { rd -> rd.ties.forEach { add(it, rd.stage) } }
    }
    return out
}
@Composable
private fun VsView(m: Rv) { UiState.ver;
    val u = S.user ?: return
    val R = ranking(true); val me = R.firstOrNull { it.me } ?: meRow(); val his = R.firstOrNull { it.uid == m.uid } ?: m
    val a = medOf(u.uid); val b = medOf(m.uid); val ta = trophies(a).count { it.ok }; val tb = trophies(b).count { it.ok }
    Panel(pad = true) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
            for ((n, ph, lab) in listOf(Triple(u.name.ifEmpty { "Tú" }, S.ph, "Tú"), Triple(m.n, m.ph, m.n))) {
                if (lab != "Tú") Text("VS", fontFamily = Display, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 26.sp,
                    style = androidx.compose.ui.text.TextStyle(brush = SunBrush))
                Column(Modifier.widthIn(max = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Mav(n, ph, 60.dp, ring = true)
                    Text(lab.uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    val n0 = { v: Double -> num(v.toInt()) }
    Panel(Modifier.padding(top = 12.dp), pad = true) {
        VsBar({ VsLab("Puntos totales") }, me.tot.toDouble(), his.tot.toDouble(), n0, true)
        if (LAST != 0) VsBar({ VsLab("Jornada $LAST") }, (S.rp[LAST] ?: 0).toDouble(), (m.rp[LAST] ?: 0).toDouble(), n0, false)
        VsBar({ VsLab("Mejor jornada") }, a.best.toDouble(), b.best.toDouble(), n0, false)
        VsBar({ VsLab("Medallas de jornada") }, (a.g + a.s + a.b).toDouble(), (b.g + b.s + b.b).toDouble(), n0, false)
        VsBar({ VsLab("Logros") }, ta.toDouble(), tb.toDouble(), n0, false)
        VsBar({ VsLab("Valor del equipo") }, me.v, his.v, { fmt(it) }, false)
    }
    // jornada a jornada: quién sacó más puntos en cada jornada que jugasteis los dos
    var W = 0; var D = 0; var Lo = 0; val chips = ArrayList<Triple<Int, Int, Int>>()
    for (r in roundsDone()) { val x = S.rp[r] ?: continue; val y = m.rp[r] ?: continue; if (x > y) W++ else if (x < y) Lo++ else D++; chips.add(Triple(r, x, y)) }
    if (chips.isNotEmpty()) Section("Jornada a jornada") {
        Panel(pad = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((v, l, c) in listOf(Triple(W, "Ganas", Color(0xFF19E38A)), Triple(D, "Empates", C.fg), Triple(Lo, "Pierdes", Color(0xFFFF5470))))
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.surface2).padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v.toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 24.sp, lineHeight = 24.sp, color = c)
                        Small(l, size = 12.sp)
                    }
            }
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((r, x, y) in chips.takeLast(8)) {
                    val bg = if (x > y) Color(0x2919E38A) else if (x < y) Color(0x29FF5470) else C.surface2
                    Text(androidx.compose.ui.text.buildAnnotatedString { pushStyle(androidx.compose.ui.text.SpanStyle(color = C.muted)); append("J$r "); pop(); append("$x–$y") },
                        color = C.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
        }
    }
    // por líneas: puntos de esta temporada de los jugadores que tiene ahora cada uno
    val mine = S.squad.toList(); val theirs = m.sq.mapNotNull { fromA(it) }.filter { it < P.size }
    fun line(arr: List<Int>, pos: String) = arr.filter { it < P.size && P[it].p == pos }.sumOf { seasonPts(it) }
    Section("Plantillas por líneas") {
        Panel(pad = true) {
            listOf("POR", "DEF", "MED", "DEL").forEachIndexed { i, pos ->
                VsBar({ Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { PosChip(pos); VsLab(POSN[pos] + "s") } },
                    line(mine, pos).toDouble(), line(theirs, pos).toDouble(), { num(it.toInt()) + " pts" }, i == 0)
            }
            Small("Puntos de la temporada de los jugadores que tiene ahora cada uno.", modifier = Modifier.padding(top = 8.dp))
        }
    }
    val cps = vsCup(m.uid)
    if (cps.isNotEmpty()) Section("Copa y Champions") {
        Panel {
            cps.forEachIndexed { i, c ->
                if (i > 0) Hr()
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(c.e, fontSize = 22.sp)
                    Column(Modifier.weight(1f)) { Text(c.c, fontWeight = FontWeight.Bold, color = C.fg, fontSize = 15.sp); Small(c.lab, size = 12.sp) }
                    val col = if (c.res == 1) Color(0xFF19E38A) else if (c.res == -1) Color(0xFFFF5470) else C.fg
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${c.pm} – ${c.pt}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = col)
                        Small(when (c.res) { 1 -> "Ganaste"; -1 -> "Perdiste"; 0 -> "Empate"; else -> "En juego" }, size = 12.sp)
                    }
                }
            }
        }
    }
}
