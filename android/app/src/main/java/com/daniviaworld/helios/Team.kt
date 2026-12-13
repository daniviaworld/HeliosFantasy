package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Pestaña Equipo: alineación (con arrastrar y soltar), plantilla y puntos. */

// ---------- arrastrar y soltar ----------
object Dg {
    val rects = HashMap<String, Pair<Spot, Rect>>()
    var src by mutableStateOf<Spot?>(null)
    var srcId by mutableStateOf<Int?>(null)
    var pos by mutableStateOf(Offset.Zero)
    var over by mutableStateOf<String?>(null)
    var moved = false
    var lastAt = 0L
    fun key(s: Spot) = s.k + ":" + (s.pos ?: "") + ":" + s.i
    fun hit(p: Offset): String? {
        val s = src ?: return null
        for ((k, v) in rects) { if (k == key(s)) continue; if (v.first.k == "B" && s.k == "B") continue; if (v.second.contains(p)) return k }
        return null
    }
}
@Composable
private fun Modifier.dragSpot(spot: Spot, id: Int?, onTap: () -> Unit, onLong: (() -> Unit)?): Modifier { UiState.ver;
    val hf = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val k = Dg.key(spot)
    return this
        .onGloballyPositioned { c -> val r = c.boundsInRoot(); origin = r.topLeft; Dg.rects[k] = Pair(spot, r) }
        .alpha(if (Dg.src != null && Dg.key(Dg.src!!) == k && Dg.moved) 0.3f else 1f)
        .let { m -> if (Dg.over == k) m.border(3.dp, C.accent, RoundedCornerShape(10.dp)) else m }
        .pointerInput(spot.k, spot.pos, spot.i, id) {
            if (id == null) { detectTapGestures { onTap() }; return@pointerInput }
            detectDragGesturesAfterLongPress(
                onDragStart = { o -> Dg.lastAt = now(); hf.performHapticFeedback(HapticFeedbackType.LongPress); Dg.src = spot; Dg.srcId = id; Dg.moved = false; Dg.pos = origin + o; Dg.over = null },
                onDrag = { ch, d -> ch.consume(); Dg.pos += d; if (!Dg.moved && (Dg.pos - origin).getDistance() > 10f) Dg.moved = true; if (Dg.moved) Dg.over = Dg.hit(Dg.pos) },
                onDragEnd = {
                    val s = Dg.src; val ov = Dg.over; val mv = Dg.moved; Dg.lastAt = now()
                    Dg.src = null; Dg.srcId = null; Dg.over = null; Dg.moved = false
                    if (s == null) return@detectDragGesturesAfterLongPress
                    if (mv) { val dst = ov?.let { Dg.rects[it]?.first }; if (dst != null) swapPlayers(s, dst) }
                    else if (s.k == "L") onLong?.invoke()
                },
                onDragCancel = { Dg.src = null; Dg.srcId = null; Dg.over = null; Dg.moved = false })
        }
        .pointerInput(spot.k, spot.pos, spot.i, id, "tap") { if (id != null) detectTapGestures { if (now() - Dg.lastAt > 600) onTap() } }
}
/** Foto fantasma que sigue al dedo (se pinta en la raíz de la app). */
@Composable
fun DragGhost() { UiState.ver;
    val id = Dg.srcId ?: return; if (!Dg.moved) return
    val d = LocalDensity.current
    Box(Modifier.offset { IntOffset((Dg.pos.x - with(d) { 34.dp.toPx() }).toInt(), (Dg.pos.y - with(d) { 50.dp.toPx() }).toInt()) }.shadow(12.dp, RoundedCornerShape(15.dp))) {
        Ph(id, "lg")
    }
}

// ---------- vista ----------
@Composable
fun ViewTeam() { UiState.ver;
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TStat("Plantilla", S.squad.size.toString() + "/26")
        if (liveCounts(S.rp, S.r0)) TStat("Jornada $CUR · en directo", myLive().toString() + " pts", Color(0xFF2ECC71))
        else if (lineupLocked()) TStat("Jornada $CUR", "En juego")
        else DeadlineStat("Jornada " + (if (CUR != 0) CUR else 9) + " · cierra en")
        TStat("Valor equipo", fmt(teamValue()), alignEnd = true)
    }
    UTabs(listOf("lineup" to "Alineación", "squad" to "Plantilla", "pts" to "Puntos"), S.ttab) { S.ttab = it; render() }
    if (S.ttab == "lineup") { EligWarn(); AdvBanner(true) }
    Column(Modifier.padding(top = 14.dp)) {
        when (S.ttab) { "squad" -> TeamSquad(); "pts" -> { AdvBanner(false); TeamPts() }; else -> TeamLineup() }
    }
}
@Composable
private fun TStat(l: String, v: String, color: Color = C.fg, alignEnd: Boolean = false) { UiState.ver;
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) { Small(kCase(l), size = 10.5.sp, weight = FontWeight.SemiBold); Big(v, kSize(23f, 23f, 14f).sp, color) }
}
/** Cuenta atrás que avanza cada segundo (como data-end de la web); solo se redibuja este número, no todo el campo. */
@Composable
private fun DeadlineStat(l: String) {
    val t = rememberNow()
    TStat(l, if (S.deadline > 0) cd(S.deadline - t) else "–")
}
@Composable
fun EligWarn() { UiState.ver;
    val w = eligWarnData() ?: return
    Panel(Modifier.padding(top = 10.dp), pad = true) { Text(w.first, fontWeight = FontWeight.Bold, color = C.accentText); Small(w.second, modifier = Modifier.padding(top = 6.dp)) }
}
@Composable
fun AdvBanner(soon: Boolean) { UiState.ver;
    val b = advBanner(soon) ?: return
    val r = RoundedCornerShape(16.dp)
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(r).background(HeroBrush).border(1.dp, Color(0x73FFD23F), r).padding(14.dp)) {
        Text(b.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(b.text, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun TeamLineup() { UiState.ver;
    if (lineupLocked()) Panel(Modifier.padding(top = 10.dp), pad = true) {
        Text("La jornada $CUR ya ha empezado.", fontWeight = FontWeight.Bold, color = C.fg)
        Small("Lo que cambies aquí es para la jornada " + (CUR + 1) + ". Tus puntos de la jornada " + CUR + " se cuentan con el once que tenías al empezar: míralo en la pestaña Puntos.", modifier = Modifier.padding(top = 6.dp))
    }
    val forms = ArrayList<Pair<String, String>>()
    if (FORM[S.formation] == null) forms.add("__" to S.formation + " personalizada")
    for (f in FORM.keys) forms.add(f to f)
    Seg(forms, if (FORM[S.formation] == null) "__" else S.formation, fit = "grid4") { if (it != "__") { applyFormation(it); render() } }
    Pitch(Modifier.padding(top = 10.dp)) {
        for (pos in listOf("DEL", "MED", "DEF", "POR")) PitchRow {
            S.lineup[pos]!!.forEachIndexed { i, id ->
                Box(Modifier.dragSpot(Spot("L", pos, i, id), id, { sheetPick(pos, i) }, { sheetMove(pos, i) })) { Slot(pos, id) }
            }
        }
    }
    Small("Arrastra un jugador sobre otro para cambiarlos de sitio. Mantén pulsado y arrastra.", modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp))
    AvailWarn()
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Text(if (S.saved) "Alineación guardada" else "Cambios sin guardar", fontWeight = FontWeight.Bold, color = C.fg)
            Btn(if (S.saved) "Alineación guardada" else "Guardar alineación", "primary", full = true, enabled = !S.saved) { saveLineup() }
            if (rb("cap")) Small(if (S.cap != null && S.cap!! < P.size) "Capitán: " + shortN(P[S.cap!!].n) else "Elige capitán: toca un titular y pulsa «Poner de capitán».", modifier = Modifier.padding(top = 6.dp))
        }
        // .coachbox: recuadro con borde y fondo de superficie
        val cb = RoundedCornerShape(if (Th.skin == "helios") 20.dp else minOf(20f, KT.rad).dp)
        Column(Modifier.clip(cb).background(C.surface).background(Brush.verticalGradient(0f to Color.White.copy(alpha = .045f), .7f to Color.Transparent)).border(1.dp, C.line, cb).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Small("Entrenador", size = 12.sp, weight = FontWeight.Bold)
            val c = S.coach?.takeIf { it < P.size }
            Box(Modifier.padding(top = 6.dp, bottom = 2.dp).clickable { sheetCoach() }) { Slot("ENT", c, showRival = false) }
        }
    }
    if (S.cash < 0) Panel(Modifier.padding(top = 12.dp), pad = true) { Text("Con saldo negativo no puntúas, aunque guardes la alineación.", color = C.bad, fontWeight = FontWeight.SemiBold) }
    BenchBox()
    FxFold()
    Small("El entrenador suma 5 puntos si gana su equipo, 2 si empata y 0 si pierde.", modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp))
}
fun saveLineup() {
    S.saved = true
    val lk = REAL && CUR != 0 && liveOn() && S.user != null && snapOf(CUR, S.user!!.uid) != null
    toast(if (lk) "Alineación guardada para la jornada " + (CUR + 1) + ". La jornada " + CUR + " sigue con el once con el que empezó." else "Alineación guardada para la jornada " + (if (CUR != 0) CUR else 9))
    render()
}
@Composable
private fun AvailWarn() { UiState.ver;
    if (!REAL) return
    val out = ArrayList<Pair<String, String>>()
    for (pos in POS) for (id in S.lineup[pos]!!) { if (id == null) continue; val t = availTxt(id); if (t.isNotEmpty()) out.add(Pair(shortN(P[id].n), t)) }
    if (out.isEmpty()) return
    val r = RoundedCornerShape(18.dp)
    // .avwarn: degradado rojo a 120° sobre la superficie, lista con viñetas y nombre en negrita
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(r).background(C.surface)
        .background(Brush.linearGradient(0f to Color(0x2EE5213B), .75f to Color.Transparent, start = androidx.compose.ui.geometry.Offset.Zero, end = androidx.compose.ui.geometry.Offset(900f, 520f)))
        .border(1.dp, Color(0x80E5213B), r).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(if (out.size == 1) "Tienes 1 jugador de baja en tu once" else "Tienes " + out.size + " jugadores de baja en tu once", fontWeight = FontWeight.Bold, color = C.fg)
        Column(Modifier.padding(vertical = 6.dp)) {
            for ((n, t) in out) Row(Modifier.padding(vertical = 2.dp)) {
                Text("•", fontSize = 14.sp, color = C.fg, modifier = Modifier.width(18.dp).padding(start = 4.dp))
                Text(androidx.compose.ui.text.buildAnnotatedString { pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(n); pop(); append(" · $t") }, fontSize = 14.sp, color = C.fg)
            }
        }
        Small("No puntuarán si no juegan. Cámbialos por un suplente antes de que empiece la jornada.")
    }
}
@Composable
private fun BenchBox() { UiState.ver;
    Panel(Modifier.padding(top = 22.dp), pad = true) {
        Text("Banquillo", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.fg, modifier = Modifier.padding(bottom = 10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            for (pos in POS) {
                val arr = benchSorted(pos)
                val id = arr.firstOrNull()
                Box(Modifier.dragSpot(Spot("B", pos, 0, id), id, { sheetBench(pos) }, null)) {
                    Slot(pos, id, showRival = false)
                    if (arr.size > 1) Text("+" + (arr.size - 1), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 4.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xD90F1E3D)).padding(horizontal = 5.dp))
                }
            }
        }
        Small("Toca un hueco para ver los suplentes de esa posición. También puedes arrastrar la foto de un suplente sobre un titular (mantén pulsado y arrastra).", modifier = Modifier.padding(top = 10.dp))
        Small("Solo puntúa el primer suplente de cada posición (el que ves en cada hueco), y solo si un titular de su posición no juega. Los demás suplentes nunca cuentan; toca para cambiar el orden. Cuenta el banquillo que tengas al empezar la jornada.", modifier = Modifier.padding(top = 8.dp))
    }
}
@Composable
fun FxFold() { UiState.ver;
    if (!REAL) return
    val r = RoundedCornerShape(16.dp)
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(r).background(C.surface).border(1.dp, C.line, r)) {
        Row(Modifier.fillMaxWidth().clickable { S.fxOpen = !S.fxOpen; render() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Próximos partidos · Jornada " + (if (CUR != 0) CUR.toString() else "–"), fontWeight = FontWeight.Bold, color = C.fg, modifier = Modifier.weight(1f))
            Text(if (S.fxOpen) "▴" else "▾", color = C.muted)
        }
        if (S.fxOpen) { Hr(); FxList() }
    }
}
@Composable
fun FxList() { UiState.ver;
    val fx = FIX
    if (fx == null || fx.matches.isEmpty()) { Small("El calendario todavía no está disponible.", modifier = Modifier.padding(14.dp)); return }
    val core = coreFx(); val cur = core.filter { it.r == CUR }.sortedBy { it.d }
    if (cur.isEmpty()) { Small("No quedan partidos programados.", modifier = Modifier.padding(14.dp)); return }
    val ids = core.map { it.id }.toSet()
    val late = fx.matches.filter { !ids.contains(it.id) && it.st != "post" && (isLate(it) || it.t > now()) }.sortedBy { it.d }.take(4)
    Small("Jornada $CUR", weight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp))
    for (m in cur) MatchRow(m)
    if (late.isNotEmpty()) { Small("Partidos aplazados", weight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)); for (m in late) MatchRow(m) }
}
@Composable
fun MatchRow(m: Match) { UiState.ver;
    val live = m.st == "in"; val done = m.st == "post"
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { m.h?.let { Crest(it, 24.dp) }; Text(m.h ?: m.hn, color = C.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        if (done || live) Row { Text(norm(m.hs).toString() + " – " + norm(m.aS), fontWeight = FontWeight.Bold, color = C.fg); if (live) Text(" ●", color = Color(0xFFFF4D4F), fontWeight = FontWeight.Bold) }
        else Small(if (isLate(m)) "Aplazado" else madShort(m.t), size = 12.5.sp)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) { Text(m.a ?: m.an, color = C.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); m.a?.let { Crest(it, 24.dp) } }
    }
}

// ---------- plantilla ----------
@Composable
private fun TeamSquad() { UiState.ver;
    val listed = S.listings.filter { it.seller == "Tú" }.map { it.id }.toSet()
    val ks = S.lo.keys.filter { pidOf(it.toLongOrNull()) != null }
    if (ks.isNotEmpty()) {
        H3("Cedidos a otros (" + ks.size + ")", bottomPad = 0)
        Panel(Modifier.padding(top = 8.dp)) {
            ks.forEachIndexed { n, a -> val i = pidOf(a.toLongOrNull())!!; val e = mapOf0(S.lo[a])
                PlayerRow(i, { Small("vuelve el " + fmtD(numL(e["u"]) ?: 0L)) }, { Tag("A " + admName(e["t"]?.toString())) }, last = n == ks.size - 1) }
        }
    }
    for (pos in POS + "ENT") {
        val ids = S.squad.filter { P[it].p == pos }.sortedByDescending { P[it].pts }
        if (ids.isEmpty()) continue
        H3(POSN[pos] + (if (pos == "ENT") "es" else "s") + " (" + ids.size + ")", bottomPad = 0, pos = pos)
        for (id in ids) SquadCard(id, listed.contains(id), null)
    }
}

// ---------- puntos ----------
@Composable
private fun TeamPts() { UiState.ver;
    val done = roundsDone().toMutableList(); if (liveOn() && !done.contains(CUR)) done.add(CUR)
    if (done.isEmpty()) { EmptyPanel("Todavía no hay jornadas terminadas.", "Cuando acabe una jornada verás aquí los puntos de cada jugador.", top = 0); return }
    val sel = if (S.ptsR != null && done.contains(S.ptsR!!)) S.ptsR!! else done.last(); val r0 = S.r0 ?: CUR
    val uid = S.user!!.uid
    JBar(done.takeLast(12).map { r -> Triple(r, if (r < r0) "–" else (S.rp[r]?.toString() ?: (if (r == CUR && !liveEligible(uid)) "0" else lineupRound(r).toString())), r >= r0) }, sel, { it == CUR && liveOn() && S.rp[it] == null }) { S.ptsR = it; render() }
    val PL = ptsLineup(sel, uid, myCur()); val capA = if (rb("cap")) PL.cp else null
    val tot = lineupRound(sel); val counts = sel >= r0
    Panel {
        Kv(if (sel == CUR && liveOn() && S.rp[sel] == null) "Jornada $sel · EN DIRECTO (provisional)" else if (counts) "Jornada $sel" else "Jornada $sel (tu once actual, solo informativo)", if (counts) "$tot pts" else "$tot pts · no suma")
        if (counts) Kv("Prima por puntos", fmt(tot * rn("bonus"))) else Kv("Jornada anterior a tu entrada", "no cuenta")
    }
    val sb = subsOf(PL, sel); val sbOut = sb.map { it.out }.toSet()
    Pitch(Modifier.padding(top = 12.dp)) {
        for (pos in listOf("DEL", "MED", "DEF", "POR")) PitchRow {
            for (a in PL.lu[pos] ?: emptyList()) {
                var id = a?.let { fromA(it) }; if (id != null && id >= P.size) id = null
                val isC = id != null && capA != null && a == capA
                val v = if (id != null) roundPts(id, sel) * (if (isC) 2 else 1) else 0
                Slot(pos, id, v, isC, lp = if (id != null && sel == CUR && liveOn()) lpOf(id, v) else null, tag = if (a != null && a in sbOut) -1 else 0) { id?.let { sheetPlayer(it) } }
            }
        }
    }
    PtsExtras(PL, sel, sb)
    Small((if (PL.snap) "Se muestra el once con el que empezó la jornada " else "Se muestra tu once actual ") + "con los puntos que hizo cada jugador esa jornada." + (if (rb("cap")) " El capitán cuenta doble." else ""), modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp))
}

/** ¿Jugó (o está jugando) ese jugador en la jornada r? (ptsPlayed en la web) */
fun ptsPlayed(id: Int, r: Int): Boolean { val p = P[id]; return p.jp[r] != null || (r == CUR && p.lv != 0) }
/** Bajo el campo de puntos: entrenador + banquillo completo + cambios automáticos (ptsExtras en la web). */
@Composable
fun PtsExtras(PL: LU, sel: Int, sb: List<Sub>) { UiState.ver;
    val coId = PL.co?.let { fromA(it) }?.takeIf { it < P.size }
    // Banquillo: solo el primer suplente de cada posición (el que puede entrar), como en la pantalla Alineación
    val bn = PL.bn ?: emptyList()
    fun line(b: Long): String? = PL.rl?.get(b.toString()) ?: fromA(b)?.takeIf { it < P.size }?.let { P[it].p }
    val inn = sb.map { it.inn }.toSet()
    if (coId == null && bn.isEmpty()) return
    val cb = RoundedCornerShape(if (Th.skin == "helios") 20.dp else minOf(20f, KT.rad).dp)
    if (coId != null) Box(Modifier.padding(top = 14.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(Modifier.clip(cb).background(C.surface).background(Brush.verticalGradient(0f to Color.White.copy(alpha = .045f), .7f to Color.Transparent)).border(1.dp, C.line, cb).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Small("Entrenador", size = 12.sp, weight = FontWeight.Bold)
            Slot("ENT", coId, roundPts(coId, sel), showRival = false) { sheetPlayer(coId) }
        }
    }
    if (bn.isNotEmpty()) Panel(Modifier.padding(top = 14.dp), pad = true) {
        Text("Banquillo", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.fg)
        Row(Modifier.fillMaxWidth().padding(top = 19.dp), horizontalArrangement = Arrangement.SpaceAround) {
            for (pos in POS) {
                val a = bn.firstOrNull { line(it) == pos }; val id = a?.let { fromA(it) }?.takeIf { it < P.size }
                if (a == null || id == null) { Slot(pos, null, 0); continue }
                val pl = ptsPlayed(id, sel)
                Slot(pos, id, if (pl) roundPts(id, sel) else null, false, showRival = false, avail = false, ptTxt = if (pl) null else "–", tag = if (a in inn) 1 else 0) { sheetPlayer(id) }
            }
        }
    }
    val lines = sb.mapNotNull { q -> val o = fromA(q.out)?.takeIf { it < P.size }; val n = fromA(q.inn)?.takeIf { it < P.size }; if (o == null || n == null) null else Triple(o, n, roundPts(n, sel)) }
    if (lines.isNotEmpty()) Panel(Modifier.padding(top = 10.dp), pad = true) {
        Text("Cambios automáticos", fontWeight = FontWeight.Bold, color = C.fg)
        for ((o, n, v) in lines) Text(androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(shortN(P[n].n)); pop()
            append(" entra por " + shortN(P[o].n) + " (no jugó) · " + (if (v > 0) "+" else "") + v + " pts")
        }, fontSize = 13.sp, color = C.fg, modifier = Modifier.padding(top = 6.dp))
    }
}

// ---------- hojas de la alineación ----------
@Composable
private fun PgTile(id: Int, tag: String = "", onClick: () -> Unit) { UiState.ver;
    val p = P[id]; val pt = p.f[4]
    Column(Modifier.width(76.dp).clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Slot(p.p, id, pt, false, avail = true) // como pgTile de la web: lesión/sanción visibles al elegir suplente
        if (tag.isNotEmpty()) Small(tag, size = 11.sp, align = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
    }
}
@Composable
private fun PGrid(content: @Composable () -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
@Composable private fun PgH(t: String) = Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.fg, modifier = Modifier.padding(top = 16.dp))
@Composable
fun SHead(id: Int, extra: String = "") { UiState.ver;
    val p = P[id]
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Ph(id, "xl")
        Column { SheetTitle(p.n); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Crest(p.t, 18.dp); Small(TEAMN[p.t] ?: p.t); PosChip(p.p); if (extra.isNotEmpty()) Small(extra) } }
    }
}

fun sheetPick(pos: String, i: Int) = Ui.open {
    val cur = S.lineup[pos]!!.getOrNull(i)
    val bn = benchSorted(pos)
    val st = ArrayList<Triple<Int, String, Int>>()
    for (q in POS) S.lineup[q]!!.forEachIndexed { k, id -> if (id != null && !(q == pos && k == i) && P[id].p == pos && q != pos) st.add(Triple(id, q, k)) }
    if (cur != null) {
        SHead(cur)
        Small("Elige quién juega en su lugar. " + shortN(P[cur].n) + " pasará al banquillo.", modifier = Modifier.padding(top = 6.dp))
        Btn("Ver estadísticas y más opciones", "ghost", sm = true, modifier = Modifier.padding(top = 8.dp)) { sheetPlayer(cur, Pair(pos, i)) }
    } else { SheetTitle("Hueco libre · " + POSN[pos]); Small("Elige quién entra.") }
    if (bn.isNotEmpty()) { PgH("Banquillo"); PGrid { for (id in bn) PgTile(id) { Ui.close(); swapPlayers(Spot("B", id = id), Spot("L", pos, i)) } } }
    if (st.isNotEmpty()) { PgH("Titulares de este puesto jugando en otra línea"); PGrid { for ((id, q, k) in st) PgTile(id, "de " + POSN[q]!!.lowercase().removeSuffix("s")) { Ui.close(); swapPlayers(Spot("L", q, k), Spot("L", pos, i)) } } }
    if (bn.isEmpty() && st.isEmpty()) Text("No tienes más " + POSN[pos]!!.lowercase() + "s disponibles.", color = C.muted, modifier = Modifier.padding(top = 14.dp))
}
fun benchFirst(id: Int) { S.bo = listOf(id) + benchAll().filter { it != id }; S.saved = false; Ui.close(); toast(shortN(P[id].n) + " es ahora el primer suplente"); render() }
fun sheetBench(pos: String) = Ui.open {
    val arr = benchSorted(pos)
    val listed = S.listings.filter { it.seller == "Tú" }.map { it.id }.toSet()
    if (arr.isEmpty()) { SheetTitle("Banquillo · " + POSN[pos] + "s"); Text("No tienes suplentes en esta posición.", color = C.muted, modifier = Modifier.padding(top = 14.dp)); return@open }
    val cur = arr[0]; val others = arr.drop(1)
    SHead(cur, if (listed.contains(cur)) "· En venta" else "")
    Small("Primer suplente de " + POSN[pos]!!.lowercase() + "s. Elige con quién cambiarlo.", modifier = Modifier.padding(top = 6.dp))
    Btn("Ver estadísticas", "ghost", sm = true, modifier = Modifier.padding(top = 8.dp)) { sheetPlayer(cur) }
    if (others.isNotEmpty()) { PgH("Otros suplentes (cambiar el orden)"); PGrid { others.forEachIndexed { n, id -> PgTile(id, (n + 2).toString() + "º suplente" + (if (listed.contains(id)) " · En venta" else "")) { benchFirst(id) } } } }
    val st = S.lineup[pos]!!.withIndex().filter { it.value != null }
    if (st.isNotEmpty()) { PgH("Titulares (entra por uno)"); PGrid { for ((k, id) in st) PgTile(id!!) { Ui.close(); swapPlayers(Spot("B", id = cur), Spot("L", pos, k)) } } }
}
fun sheetSub(id: Int) = Ui.open {
    val p = P[id]
    class R(val pos: String, val i: Int, val t: Int?, val first: Boolean)
    var rows = ArrayList<R>()
    for (pos in POS) { if ((pos == "POR") != (p.p == "POR")) continue; S.lineup[pos]!!.forEachIndexed { i, t -> rows.add(R(pos, i, t, pos == p.p)) } }
    rows = ArrayList(rows.sortedBy { if (it.first) 0 else 1 })
    val own = rows.filter { it.first }; if (own.isNotEmpty()) rows = ArrayList(own)
    SHead(id)
    if (benchSorted(p.p).firstOrNull() != id && S.squad.contains(id) && benchList().contains(id)) Btn("Ponerlo de primer suplente", "primary", full = true) { benchFirst(id) }
    Small("O elige a quién sustituye en el once:", modifier = Modifier.padding(top = 10.dp))
    PGrid {
        for (r in rows) {
            if (r.t == null) Column(Modifier.clickable { Ui.close(); swapPlayers(Spot("B", id = id), Spot("L", r.pos, r.i)) }, horizontalAlignment = Alignment.CenterHorizontally) { Slot(r.pos, null); Small("Hueco libre", size = 11.sp) }
            else PgTile(r.t, if (r.pos != p.p) shortN(p.n) + " jugaría de " + POSN[r.pos]!!.lowercase().removeSuffix("s") else "") { Ui.close(); swapPlayers(Spot("B", id = id), Spot("L", r.pos, r.i)) }
        }
    }
}
fun setCoach(id: Int) { if (!S.squad.contains(id) || P[id].p != "ENT") return; S.coach = id; S.saved = false; Ui.close(); toast(P[id].n + " es tu entrenador"); render() }
fun setCap(id: Int) { if (!rb("cap") || !S.squad.contains(id)) return; S.cap = id; S.saved = false; Ui.close(); toast(shortN(P[id].n) + " es tu capitán"); render() }
fun sheetCoach() = Ui.open {
    val cs = S.squad.filter { P[it].p == "ENT" }
    SheetTitle("Entrenador"); Small("Elige quién dirige tu equipo.")
    Column(Modifier.padding(top = 12.dp)) {
        if (cs.isEmpty()) Text("No tienes entrenadores.", color = C.muted)
        cs.forEachIndexed { n, id -> PlayerRow(id, { if (S.coach == id) Text("Actual", fontWeight = FontWeight.Bold, color = C.fg) else Small("Elegir") }, last = n == cs.size - 1) { setCoach(id) } }
    }
}
fun sheetMove(pos: String, i: Int) = Ui.open {
    val id = S.lineup[pos]!!.getOrNull(i) ?: return@open
    val p = P[id]; val k = POS.indexOf(pos)
    if (pos == "POR") { SheetTitle(p.n); Small("Un portero no puede jugar en el campo."); Btn("Cerrar", full = true) { Ui.close() }; return@open }
    SHead(id, if (pos != p.p) "· juega de " + lab(pos) else "")
    Small("Elige en qué línea juega. La formación del equipo se ajusta sola.", modifier = Modifier.padding(top = 4.dp))
    @Composable fun row(to: String?, txt: String, why: String?, prim: Boolean) { UiState.ver;
        val c = if (why != null) MoveCheck(false, why) else moveCheck(pos, to, id)
        if (c.ok) Btn(txt + " (formación " + c.label + ")", if (prim) "primary" else "", full = true) { doMove(pos, i, to!!) }
        else { Btn(txt, full = true, enabled = false) {}; Small(c.why, modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp)) }
    }
    val up = POS.getOrNull(k + 1); val down = POS.getOrNull(k - 1)
    if (up != null) row(up, "Subir a " + POSN[up], null, true) else row(null, "Subir de línea", "Ya juega en la línea más adelantada.", false)
    if (down != null && down != "POR") row(down, "Bajar a " + POSN[down], null, true) else row(null, "Bajar de línea", "No puede jugar de portero.", false)
    if (pos != p.p) row(p.p, "Volver a " + POSN[p.p]!!.lowercase(), null, false)
}
private fun doMove(pos: String, i: Int, to: String) {
    val id = S.lineup[pos]!!.getOrNull(i); val c = moveCheck(pos, to, id)
    if (id == null || !c.ok) { Ui.close(); return }
    S.lineup[pos]!!.removeAt(i)
    val arr = S.lineup[to]!!; arr.add(Math.ceil(arr.size / 2.0).toInt(), id)
    if (to == P[id].p) S.role.remove(id) else S.role[id] = to
    S.formation = c.label; S.saved = false; Ui.close()
    toast(shortN(P[id].n) + " juega de " + POSN[to]!!.lowercase() + " (" + c.label + ")"); render()
}
