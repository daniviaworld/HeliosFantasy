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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
        Crown(12.dp, Color(0xFF2A1B00)); Text("Fundador", color = Color(0xFF2A1B00), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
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
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val jl = if (me.live) CUR else LAST
                for ((v, l) in listOf(Pair(countUp(me.tot, "cn-tot-" + S.lg.id).toString(), "Puntos"), Pair(me.j.toString(), if (jl != 0) "Pts J$jl" else "Jornada"), Pair(fmt(me.v), "Valor"), Pair(fmt(S.cash), "Saldo")))
                    Column(Modifier.weight(2.5f + maxOf(v.length, (l.length * 0.8f).toInt())).clip(RoundedCornerShape(14.dp)).background(Color(0x61050926)).padding(vertical = 9.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = kSize(17f, 15f, 12f).sp, color = Color.White, maxLines = 1)
                        Text(l, color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp))
                    }
            }
        }
    }
}
fun lerpC(a: Color, b: Color, t: Float) = Color(a.red * t + b.red * (1 - t), a.green * t + b.green * (1 - t), a.blue * t + b.blue * (1 - t))
fun Modifier.graphicsAlpha(a: Float) = this.then(Modifier.graphicsLayerAlpha(a))
private fun Modifier.graphicsLayerAlpha(a: Float) = this.alpha(a)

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
private class RaceM(val n: String, val uid: String, val me: Boolean, val rp: Map<Int, Int>, val ph: String)
private class RaceD(val ms: List<RaceM>, val rounds: List<Int>)
private fun raceData(): RaceD? {
    val u = S.user ?: return null; if (!REAL) return null
    val ms = listOf(RaceM("Tú", u.uid, true, S.rp, S.ph)) + S.rv.map { RaceM(it.n, it.uid, false, it.rp, it.ph) }
    val done = roundsDone(); val rs = HashSet<Int>()
    for (m in ms) for (r in m.rp.keys) if (done.contains(r)) rs.add(r)
    val rounds = rs.sorted()
    if (rounds.size < 2 || ms.size < 2) return null
    return RaceD(ms, rounds)
}
private object Race { var timerOn by mutableStateOf(false) }

@Composable
private fun RaceBox() { UiState.ver;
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

// ---------- tarjetas de Copa y Champions ----------
@Composable
fun CopaCards() { UiState.ver;
    if (!REAL) return
    for ((k, title, go) in listOf(Triple("copa", "Copa de la liga", "Ver cuadro"), Triple("cl", "Champions", "Entrar"))) {
        val c = withCmp(k) { copaCfg() } ?: continue
        val txt = withCmp(k) {
            val br = copaBracket()
            if (br == null) "Pendiente de sorteo"
            else if (br.champ != null) "Campeón: " + copaName(br.champ)
            else { val m = copaMine(br); when { m == null -> "Mira el cuadro"; m.st == "grp" -> "Grupo " + m.g!!.name + " · vas " + m.pos + "º"; m.st == "outg" -> "Eliminado en la fase de grupos"; m.st == "out" -> "Eliminado en " + m.R!!.stage.lowercase(); m.st == "champ" -> "¡Eres el campeón!"; k == "cl" && m.st != "next" -> "Sigue el cuadro"; else -> m.R!!.stage + " · " + copaJ(m.R) } }
        }
        if (k == "cl") ClCard(title, txt, go) else CopaCard(title, txt, go)
    }
}

/** .copacard de la web: tarjeta dorada con copa de fondo. */
@Composable
private fun CopaCard(title: String, txt: String, go: String) { UiState.ver;
    val sh = RoundedCornerShape(20.dp); val hel = Th.skin == "helios"
    val gold = if (hel) Color(0xFFF6C945) else C.gold
    val hot = if (hel) Color(0xFFFB9140) else lerpC(C.gold, C.hot, .5f)
    val ink = if (hel || (0.2126f * gold.red + 0.7152f * gold.green + 0.0722f * gold.blue) > .45f) Color(0xFF241900) else Color.White
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).shadow(14.dp, sh, ambientColor = gold, spotColor = gold).clip(sh)
        .background(Brush.linearGradient(listOf(gold, hot), start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(900f, 420f)))
        .clickable { copaOpen("copa") }) {
        Text("🏆", fontSize = 78.sp, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 26.dp).rotate(-14f).graphicsAlpha(0.16f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.38f)).border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) { Text("🏆", fontSize = 28.sp) }
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), color = ink, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(txt, color = ink.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(go, color = gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(ink).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

/** .clcard de la web: tarjeta azul noche con el trofeo plateado. */
@Composable
private fun ClCard(title: String, txt: String, go: String) { UiState.ver;
    val sh = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).shadow(12.dp, sh, ambientColor = Color(0xFF143CC8), spotColor = Color(0xFF143CC8)).clip(sh)
        .background(Color(0xFF050C3A))
        .drawBehind { drawRect(Brush.radialGradient(0f to Color(0xFF2A52D0), 0.45f to Color(0xFF0C1F78), 1f to Color(0xFF050C3A), center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, 0f), radius = size.width * 1.0f)) }
        .border(1.dp, Color(0xFF5F86E6), sh).clickable { copaOpen("cl") }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).border(1.dp, Color(0x80BED7FF), CircleShape), contentAlignment = Alignment.Center) {
                Trophy(34, listOf(Color.White, Color(0xFFC7D9FF), Color(0xFF6F8FD8)))
            }
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 22.sp, letterSpacing = 2.9.sp, maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFAAC4FF)))))
                Text(txt, color = Color(0xFFC9DBFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(go, color = Color(0xFF0A1A66), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

@Composable
fun ViewLiga() { UiState.ver;
    if (S.sort == "cash") S.sort = "tot"
    val k = S.sort; val r = ranking()
    val raceOn = S.race && raceData() != null
    if (!raceOn && Race.timerOn) Race.timerOn = false
    Carnet()
    H2("Clasificación")
    Small(S.lg.name + " · " + (S.rv.size + 1) + (if (S.rv.isNotEmpty()) " mánagers" else " mánager") + " · jornada " + (if (CUR != 0) CUR else 8) + " de 38", modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
    CopaCards()
    val segs = mutableListOf("tot" to "Puntos", "j" to ("Jornada " + (if (rkSel() == CUR && liveOn()) "$CUR ●" else (if (rkSel() != 0) rkSel().toString() else "–"))), "val" to "Valor")
    if (raceData() != null) segs.add("race" to "Carrera")
    Seg(segs, if (raceOn) "race" else k, fit = "n4") { x -> if (x == "race") { S.race = true; S.raceR = null; Race.timerOn = false } else { S.sort = x; S.race = false; Race.timerOn = false }; render() }
    if (raceOn) { RaceBox() }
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
                Box(Modifier.fillMaxWidth().let { if (fc != null) it.layout { me, c -> val e = 8.dp.roundToPx(); val pl = me.measure(c.copy(minWidth = c.maxWidth + 2 * e, maxWidth = c.maxWidth + 2 * e)); layout(c.maxWidth, pl.height) { pl.place(-e, 0) } }.padding(vertical = 2.dp).clip(rsh).background(Brush.horizontalGradient(0f to fc[0].copy(alpha = 0.30f), 0.62f to fc.getOrElse(1) { fc[0] }.copy(alpha = 0.15f), 1f to Color.Transparent)).padding(horizontal = 8.dp) else it }
                    .let { if (m.me) it.background(Brush.horizontalGradient(listOf(Cyan.copy(alpha = 0.17f), Color.Transparent))) else it }) {
                    if (fc != null) Box(Modifier.matchParentSize()) { Box(Modifier.align(Alignment.CenterEnd).wrapContentSize(unbounded = true).offset(x = 14.dp).rotate(-8f).graphicsAlpha(0.13f)) { Crest(m.fav, 92.dp) } }
                    if (m.me) Box(Modifier.align(Alignment.CenterStart).width(3.dp).height(60.dp).background(Cyan))
                    Prow({ sheetMgr(m.n) }, {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(C.surface2), contentAlignment = Alignment.Center) { Text((i + 1).toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 17.sp, color = C.muted) }
                        Spacer(Modifier.width(12.dp)); Mav(m.n, m.ph)
                    }, {
                        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PName(m.n, Modifier)
                            if (REAL) { val mt = medTag(if (m.me) S.user!!.uid else m.uid); if (mt.isNotEmpty()) Text(mt, fontSize = 13.sp) }
                            if (fnd) FndTag()
                            if (mk && !fnd) Text("Creador", color = C.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.border(1.dp, C.line, RoundedCornerShape(999.dp)).padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }, { Text(sub, color = C.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }, { Text(main, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 23.sp, color = C.fg, maxLines = 1); Trend(pm, m, i + 1) }, last = idx == rows.size - 1 || fc != null)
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
    UTabs(listOf("squad" to "Plantilla", "pts" to "Puntos"), S.vt) { S.vt = it; render() }
    if (REAL) MedShelf(m.uid)
    Column(Modifier.padding(top = 14.dp)) {
        if (S.vt == "pts") {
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
fun MedShelf(uid: String) { UiState.ver;
    val m = medOf(uid); val tot = m.g + m.s + m.b
    Section("Sala de trofeos") {
        Panel(pad = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((e, n, l) in listOf(Triple("🥇", m.g, "Oro"), Triple("🥈", m.s, "Plata"), Triple("🥉", m.b, "Bronce")))
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f)).graphicsAlpha(if (n > 0) 1f else 0.5f).padding(vertical = 14.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(e, fontSize = 26.sp); Text(n.toString(), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = C.fg, modifier = Modifier.padding(top = 4.dp)); Small(l, size = 13.sp, color = C.fg.copy(alpha = 0.8f), modifier = Modifier.padding(top = 4.dp))
                    }
            }
            Gap(10)
            val tro = listOf(listOf("🔥", "Racha", "3 jornadas seguidas en el podio", m.run >= 3), listOf("⭐", "Jornada de 70", "Una jornada de 70 puntos o más", m.big > 0), listOf("👑", "Rey de la liga", "5 victorias de jornada", m.g >= 5),
                listOf("🏆", "Campeón de Copa", "Gana la Copa de la liga", m.cup > 0), listOf("⭐", "Campeón de Champions", "Gana la Champions de la liga", m.cl > 0))
            for (t in tro) Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f)).graphicsAlpha(if (t[3] as Boolean) 1f else 0.45f).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t[0] as String, fontSize = 22.sp); Column { Text(t[1] as String, fontWeight = FontWeight.Bold, color = C.fg, fontSize = 14.sp); Small(t[2] as String, size = 12.sp) }
            }
            Small(if (tot > 0) "Mejor jornada: " + m.best + " pts. Se ganan solas: podio de cada jornada terminada." else "Aún sin medallas. Se ganan al acabar cada jornada, con el podio.", modifier = Modifier.padding(top = 10.dp))
        }
    }
}
