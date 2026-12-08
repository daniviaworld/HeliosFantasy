package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Récords de la liga (recHtml de la web): sustituye a la pestaña Carrera, que queda como botón dentro. */

object Rx { var show by mutableStateOf(false) }

fun rxF1(x: Double): String = String.format(java.util.Locale.US, "%.1f", Math.round(x * 10) / 10.0).replace('.', ',')

class RxPick(val m: RaceM, val r: Int, val v: Int)
class RxSt(val m: RaceM, val n: Int, val sum: Int, val avg: Double, val sd: Double)
class RxH2h(val m: RaceM, val w: Int, val l: Int, val d: Int)
class RxSq(val m: RaceM, val ids: List<Int>, val v: Double, val tot: Int)
class RxData(val ms: List<RaceM>, val R: List<Int>, val win: Map<Int, Pair<Int?, List<RaceM>>>, val wins: Map<String, Int>, val best: RxPick?, val worst: RxPick?,
             val reg: RxSt?, val bav: RxSt?, val lead: Triple<RaceM, Int, Int>?, val meBest: RxPick?, val meWorst: RxPick?, val meWins: Int, val mePos: Double?,
             val h2h: List<RxH2h>, val star: Pair<Int, RaceM>?, val rich: RxSq?, val eff: RxSq?)

fun rxKey(m: RaceM) = if (m.me) "me" else m.uid

fun rxData(): RxData? {
    val D = raceData() ?: return null
    val ms = D.ms; val R = D.rounds
    fun pt(m: RaceM, r: Int): Int? = m.rp[r]
    val wins = HashMap<String, Int>(); val win = LinkedHashMap<Int, Pair<Int?, List<RaceM>>>(); var best: RxPick? = null; var worst: RxPick? = null
    for (r in R) {
        val mx = ms.mapNotNull { pt(it, r) }.maxOrNull(); val wl = ArrayList<RaceM>()
        for (m in ms) { val v = pt(m, r) ?: continue
            if (v == mx) { wl.add(m); wins[rxKey(m)] = (wins[rxKey(m)] ?: 0) + 1 }
            if (best == null || v > best!!.v) best = RxPick(m, r, v); if (worst == null || v < worst!!.v) worst = RxPick(m, r, v) }
        win[r] = mx to wl
    }
    val st = ms.map { m -> val a = R.mapNotNull { pt(m, it) }; val n = a.size; val sm = a.sum(); val av = if (n > 0) sm.toDouble() / n else 0.0
        RxSt(m, n, sm, av, if (n > 0) Math.sqrt(a.sumOf { (it - av) * (it - av) } / n) else 0.0) }
    val reg = st.filter { it.n >= 3 }.minByOrNull { it.sd }; val bav = st.filter { it.n >= 2 }.maxByOrNull { it.avg }
    val cum = HashMap<String, Int>(); val cur = HashMap<String, Int>(); var lead: Triple<RaceM, Int, Int>? = null; val posSum = HashMap<String, Int>(); val posN = HashMap<String, Int>()
    for (r in R) {
        for (m in ms) cum[rxKey(m)] = (cum[rxKey(m)] ?: 0) + (pt(m, r) ?: 0)
        val srt = ms.sortedByDescending { cum[rxKey(it)] ?: 0 }; val top = cum[rxKey(srt[0])] ?: 0
        srt.forEachIndexed { i, m -> val k = rxKey(m)
            if (pt(m, r) != null) { posSum[k] = (posSum[k] ?: 0) + i + 1; posN[k] = (posN[k] ?: 0) + 1 }
            if ((cum[k] ?: 0) == top) { cur[k] = (cur[k] ?: 0) + 1; if (lead == null || cur[k]!! > lead!!.second) lead = Triple(m, cur[k]!!, r) } else cur[k] = 0 }
    }
    val me = ms[0]; val mine = R.mapNotNull { r -> pt(me, r)?.let { RxPick(me, r, it) } }
    val h2h = ms.drop(1).map { o -> var w = 0; var l = 0; var d = 0
        for (r in R) { val a = pt(me, r) ?: continue; val b = pt(o, r) ?: continue; if (a > b) w++ else if (a < b) l++ else d++ }
        RxH2h(o, w, l, d) }.filter { it.w + it.l + it.d > 0 }.sortedByDescending { it.w - it.l }
    val sq = listOf(RxSq(me, S.squad.toList(), teamValue(), S.myTot)) + S.rv.map { o -> RxSq(ms.firstOrNull { !it.me && it.uid == o.uid } ?: RaceM(o.n, o.uid, false, o.rp, o.ph), o.sq.mapNotNull { fromA(it) }.filter { it < P.size }, o.v, o.tot) }
    var star: Pair<Int, RaceM>? = null; var rich: RxSq? = null; var eff: RxSq? = null
    for (x in sq) {
        for (id in x.ids) { if (P[id].p == "ENT") continue; if (star == null || P[id].pts > P[star!!.first].pts) star = id to x.m }
        if (rich == null || x.v > rich!!.v) rich = x
        if (x.v > 0 && (eff == null || x.tot / x.v > eff!!.tot / eff!!.v)) eff = x
    }
    return RxData(ms, R, win, wins, best, worst, reg, bav, lead, mine.maxByOrNull { it.v }, mine.minByOrNull { it.v }, wins["me"] ?: 0,
        posN["me"]?.let { posSum["me"]!!.toDouble() / it }, h2h, star, rich, eff)
}

private fun who(m: RaceM?) = if (m == null) "–" else if (m.me) "Tú" else m.n
private val RxShape = RoundedCornerShape(14.dp)
private fun Modifier.rxCard() = this.clip(RxShape).background(C.surface).border(1.dp, C.line, RxShape)
@Composable private fun RxH(t: String) = Text(t, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(start = 2.dp, top = 20.dp, bottom = 8.dp))

@Composable
fun RecBox() { UiState.ver
    val X = rxData()
    PkCard()
    if (X == null) { Small("Los récords aparecen cuando se hayan cerrado al menos dos jornadas.", size = 14.sp, modifier = Modifier.padding(horizontal = 2.dp, vertical = 14.dp)); return }
    Column(Modifier.padding(top = 6.dp)) {
        RxH("Tu temporada")
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((v, l) in listOf((X.meBest?.v?.toString() ?: "–") to ("Mejor jornada" + (X.meBest?.let { " · J${it.r}" } ?: "")),
                (X.meWorst?.v?.toString() ?: "–") to ("Peor jornada" + (X.meWorst?.let { " · J${it.r}" } ?: "")),
                X.meWins.toString() to "Jornadas ganadas", (X.mePos?.let { rxF1(it) + "º" } ?: "–") to "Posición media"))
                Column(Modifier.weight(1f).fillMaxHeight().rxCard().padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(v, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = C.fg, maxLines = 1)
                    Text(l, color = C.muted, fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
                }
        }
        val wl = X.ms.filter { (X.wins[rxKey(it)] ?: 0) > 0 }.sortedByDescending { X.wins[rxKey(it)] ?: 0 }
        val lr = X.R.last(); val lw = X.win[lr]
        RxH("Ganadores de jornada")
        Column(Modifier.fillMaxWidth().rxCard().padding(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in wl) Row(Modifier.clip(RoundedCornerShape(999.dp)).background(C.surface2).border(1.dp, if (m.me) Cyan else C.line, RoundedCornerShape(999.dp)).padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Mav(m.n, m.ph, 26.dp); Text(who(m), color = C.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text("🏆 " + X.wins[rxKey(m)], color = Color(0xFFF5C453), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
            }
            if (lw != null && lw.second.isNotEmpty()) Small("Última, jornada $lr: " + lw.second.joinToString(" y ") { who(it) } + " con ${lw.first} pts", size = 12.5.sp, modifier = Modifier.padding(top = 10.dp))
        }
        RxH("Récords de la temporada")
        val tiles = listOf(
            Triple("🔥", "Mejor jornada", (X.best?.let { "${it.v} pts" } ?: "–") to (X.best?.let { who(it.m) + " · J${it.r}" } ?: "")),
            Triple("🧊", "Peor jornada", (X.worst?.let { "${it.v} pts" } ?: "–") to (X.worst?.let { who(it.m) + " · J${it.r}" } ?: "")),
            Triple("👑", "Racha de líder", (X.lead?.let { "${it.second} " + if (it.second == 1) "jornada" else "jornadas" } ?: "–") to (X.lead?.let { who(it.first) + " · hasta la J${it.third}" } ?: "")),
            Triple("📈", "Mejor media", (X.bav?.let { rxF1(it.avg) + " pts" } ?: "–") to who(X.bav?.m)),
            Triple("🎯", "El más regular", (X.reg?.let { "± " + rxF1(it.sd) + " pts" } ?: "–") to (X.reg?.let { who(it.m) + " · media " + rxF1(it.avg) } ?: "")),
            Triple("⭐", "Jugador estrella", (X.star?.let { P[it.first].n } ?: "–") to (X.star?.let { "${P[it.first].pts} pts · de " + who(it.second) } ?: "")),
            Triple("💰", "Plantilla más cara", (X.rich?.let { fmt(it.v) } ?: "–") to who(X.rich?.m)),
            Triple("⚡", "Más puntos por millón", (X.eff?.let { rxF1(it.tot / it.v) + " pts" } ?: "–") to who(X.eff?.m)))
        for (row in tiles.chunked(2)) Row(Modifier.padding(bottom = 8.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((ic, lab, vs) in row) Box(Modifier.weight(1f).fillMaxHeight().rxCard().padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
                Text(ic, fontSize = 18.sp, modifier = Modifier.align(Alignment.TopEnd))
                Column {
                    Text(lab.uppercase(), color = C.muted, fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp, modifier = Modifier.padding(end = 24.dp))
                    Text(vs.first, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 19.sp, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(vs.second, color = C.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        // mapa de calor: color según el puesto de cada uno en esa jornada; con borde, el ganador
        RxH("Mapa de jornadas")
        val rows = X.ms.sortedByDescending { m -> X.R.sumOf { m.rp[it] ?: 0 } }
        Column(Modifier.fillMaxWidth().rxCard().padding(horizontal = 8.dp, vertical = 10.dp)) {
            Row {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.height(18.dp))
                    for (m in rows) Box(Modifier.height(24.dp).widthIn(max = 76.dp), contentAlignment = Alignment.CenterStart) {
                        Text(who(m), color = if (m.me) Cyan else C.fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (r in X.R) Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(18.dp), contentAlignment = Alignment.Center) { Text("J$r", color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        val vals = X.ms.mapNotNull { it.rp[r] }; val mn = vals.minOrNull() ?: 0; val mx = vals.maxOrNull() ?: 0
                        for (m in rows) { val v = m.rp[r]
                            if (v == null) Box(Modifier.size(28.dp, 24.dp), contentAlignment = Alignment.Center) { Text("·", color = C.muted, fontSize = 11.sp) }
                            else { val q = if (mx > mn) (v - mn).toFloat() / (mx - mn) else .5f
                                val bg = hslColor(q * 125f, .62f, (30 + q * 6) / 100f); val sh = RoundedCornerShape(6.dp)
                                Box(Modifier.size(28.dp, 24.dp).clip(sh).background(bg).let { if (v == mx) it.border(2.dp, Color(0xFFFFD23F), sh) else it }, contentAlignment = Alignment.Center) {
                                    Text(v.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(hslColor(0f, .62f, .30f))); Small("peor de la jornada", size = 11.sp)
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(hslColor(125f, .62f, .36f))); Small("mejor · con borde, el ganador", size = 11.sp)
            }
        }
        if (X.h2h.isNotEmpty()) {
            RxH("Tus cara a cara")
            Column(Modifier.fillMaxWidth().rxCard().padding(horizontal = 12.dp, vertical = 6.dp)) {
                X.h2h.forEachIndexed { i, x ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Mav(x.m.n, x.m.ph, 30.dp)
                        Text(who(x.m), color = C.fg, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${x.w}", color = Color(0xFF3DDC97), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp)
                        Text("–", color = C.fg); Text("${x.l}", color = Color(0xFFFF5A6E), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp)
                        if (x.d > 0) Small("· ${x.d} emp.", size = 11.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                }
                Small("Jornadas en las que sacaste más puntos que cada uno (ganadas – perdidas).", size = 12.5.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            }
        }
        Btn(if (Rx.show) "Ocultar la carrera" else "🏁 Ver la carrera de la temporada", "ghost", full = true, modifier = Modifier.padding(top = 18.dp)) { Rx.show = !Rx.show; Race.timerOn = false; S.raceR = null; render() }
        if (Rx.show) RaceBox()
    }
}
