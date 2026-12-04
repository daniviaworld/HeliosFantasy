package com.daniviaworld.helios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Pestaña Actividad (viewHome de la web): feed, clausulazos, 11 ideal y resumen. */

@Composable
fun ViewHome() {
    UiState.ver
    val tabs = ArrayList(listOf("feed" to "Actividad", "ideal" to "11 ideal", "sum" to "Resumen"))
    if (rb("clause")) tabs.add(1, "cl" to "Clausulazos")
    if (tabs.none { it.first == S.atab }) S.atab = "feed"
    Seg(tabs, S.atab, fit = "fit") { S.atab = it; render() }
    if (S.atab != "sum") AdvBanner(true)
    when (S.atab) { "feed" -> ViewFeed(); "cl" -> ViewClauses(); "ideal" -> ViewIdeal(); else -> ViewSummary() }
}

// ---------- feed ----------
private val FeedCol = mapOf("cl" to Color(0xFFFF5470), "mk" to Color(0xFF22D3EE), "jr" to Color(0xFF19E38A), "ad" to Color(0xFFC084FC), "ms" to Color(0xFFFFD23F), "op" to Color(0xFFFFB224))
@Composable
private fun FeedIcon(k: String) { UiState.ver;
    Canvas(Modifier.size(17.dp)) {
        val s = size.width / 24f; val st = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round); val c = Color(0xFF14102A)
        fun P(vararg pts: Pair<Float, Float>, close: Boolean = false) = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * s, y * s) else lineTo(x * s, y * s) }; if (close) close() }
        when (k) {
            "cl" -> drawPath(P(13f to 2f, 4f to 14f, 11f to 14f, 10f to 22f, 19f to 10f, 12f to 10f, close = true), c, style = st)
            "jr" -> { drawPath(P(5f to 21f, 5f to 4f), c, style = st); drawPath(P(5f to 4f, 16f to 4f, 14f to 8f, 16f to 12f, 5f to 12f), c, style = st) }
            "ad" -> { val p = Path().apply { moveTo(12 * s, 3 * s); lineTo(4 * s, 6 * s); lineTo(4 * s, 12 * s); cubicTo(4 * s, 17 * s, 7.4f * s, 20 * s, 12 * s, 21 * s); cubicTo(16.6f * s, 20 * s, 20 * s, 17 * s, 20 * s, 12 * s); lineTo(20 * s, 6 * s); close() }; drawPath(p, c, style = st) }
            "ms" -> drawPath(P(4f to 5f, 20f to 5f, 20f to 16f, 9f to 16f, 4f to 20f, close = true), c, style = st)
            else -> { drawPath(P(7f to 7f, 20f to 7f, 17f to 4f), c, style = st); drawPath(P(17f to 17f, 4f to 17f, 7f to 20f), c, style = st) }
        }
    }
}
@Composable
private fun FeedDate(t: String) = Text(t, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.muted, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 2.dp))

@Composable
private fun ViewFeed() { UiState.ver;
    val a = S.act.sortedByDescending { it.ts }
    if (a.isEmpty()) {
        EmptyPanel("Todavía no hay movimientos en esta liga.", "Aquí verás los fichajes, clausulazos y cierres de mercado de todos los mánagers.")
        return
    }
    var last = ""
    Column(Modifier.padding(top = 6.dp)) {
        for (it in a) {
            val dl = dayLbl(it.ts)
            if (dl != last) { FeedDate(dl); last = dl }
            val clause = Regex("cláusula", RegexOption.IGNORE_CASE).containsMatchIn(it.x)
            val title = when { it.k == "admin" -> "Administrador"; it.k == "msg" -> "Mensaje"; clause -> "Clausulazo"; it.k == "jornada" -> "Mercado"; it.k == "mercado" -> "Tu puja"; else -> "Operación de mercado" }
            val ik = when { it.k == "admin" -> "ad"; it.k == "msg" -> "ms"; clause -> "cl"; it.k == "jornada" -> "jr"; it.k == "mercado" -> "mk"; else -> "op" }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(Modifier.width(44.dp).fillMaxHeight()) {
                    Box(Modifier.padding(start = 17.dp).width(2.dp).fillMaxHeight().background(C.line))
                    Box(Modifier.padding(top = 20.dp).size(34.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(FeedCol[ik]!!).border(4.dp, C.bg, CircleShape), contentAlignment = Alignment.Center) { FeedIcon(ik) }
                }
                val r = RoundedCornerShape(16.dp)
                // movimientos con jugador: su foto a la derecha y el color de su categoría (.feedc.hasp en la web)
                val pi = it.a?.let { a -> fromA(a) }?.takeIf { i -> i < P.size }
                val tc = pi?.let { i -> tierCol[tierOf(i)] }
                Row(Modifier.weight(1f).padding(top = 8.dp).clip(r).background(C.surface)
                    .let { m -> if (tc != null) m.background(Brush.linearGradient(0f to tc.copy(alpha = .16f), .55f to Color.Transparent, start = Offset.Zero, end = Offset(900f, 380f))) else m }
                    .border(if (it.mine) 1.5.dp else 1.dp, if (it.mine) C.hot else C.line, r).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.fg, modifier = Modifier.weight(1f))
                            Text(hhmm(it.ts), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.muted)
                        }
                        Text(it.x, fontSize = 15.sp, lineHeight = 21.sp, color = C.fg, modifier = Modifier.padding(top = 5.dp))
                    }
                    if (pi != null) Box(Modifier.clickable { sheetPlayer(pi) }) { Ph(pi) }
                }
            }
        }
    }
}

// ---------- clausulazos ----------
private fun clText(wk: String, recs: List<Map<String, Any?>>): String =
    "CLAUSULAZOS " + weekLbl(wk) + "\n" + recs.joinToString("\n") { "-" + (it["buyerName"] ?: "Mánager") + " a " + (it["sellerName"] ?: "Mánager") + "\n" + (it["pname"] ?: "Jugador") } + "\n"

@Composable
private fun ViewClauses() { UiState.ver;
    if (!rb("clause")) {
        Panel(Modifier.padding(top = 14.dp), pad = true) {
            Text("Los clausulazos están desactivados en esta liga.", fontWeight = FontWeight.Bold, color = C.fg)
            Small(if (S.lg.admin) "Puedes activarlos en Ajustes de la liga." else "El administrador puede activarlos en Ajustes.", modifier = Modifier.padding(top = 6.dp))
        }
        return
    }
    val w = clauseWeek(); val b = clauseBlockedAt(); val me = S.user?.uid
    val r0 = RoundedCornerShape(20.dp)
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(r0).background(C.surface)
        .background(Brush.linearGradient(listOf((if (b != 0L) Color(0xFFFF5470).copy(alpha = 0.2f) else Color(0xFF19E38A).copy(alpha = 0.16f)), Color.Transparent)))
        .border(1.dp, C.line, r0).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text((if (b != 0L) "Clausulazos cerrados" else "Clausulazos abiertos").uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = C.fg)
        Small(if (b != 0L) "Se abren cuando empiece el primer partido de la jornada (" + clauseWhen(b) + ")." else "Desde 24 h antes del primer partido de cada jornada se cierran hasta que empieza.", size = 13.5.sp, modifier = Modifier.padding(top = 4.dp))
        if (w.limG != 0 || w.limT != 0) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (w.limG != 0) ClCount((w.given[me] ?: 0).toString() + "/" + w.limG, "Hechos esta semana")
            if (w.limT != 0) ClCount((w.taken[me] ?: 0).toString() + "/" + w.limT, "Recibidos esta semana")
        } else Small("Esta liga no limita los clausulazos por semana.", modifier = Modifier.padding(top = 8.dp))
    }
    val by = LinkedHashMap<String, MutableList<Map<String, Any?>>>()
    for (r in S.clog) by.getOrPut(r["wk"]?.toString() ?: continue) { ArrayList() }.add(r)
    by.getOrPut(w.wk) { ArrayList() }
    for (wk in by.keys.sorted().reversed()) {
        val recs = by[wk]!!.sortedBy { numL(it["ts"]) ?: 0L }; val cur = wk == w.wk
        val r = RoundedCornerShape(22.dp)
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().let { if (cur) it.shadow(10.dp, r, spotColor = Color(0x24FF961E)) else it }.clip(r).background(C.surface)
            .border(1.dp, if (cur) Color(0x8CFFB224) else C.line, r).padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CLAUSULAZOS " + weekLbl(wk).uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 21.sp, lineHeight = 23.sp, color = C.fg)
                    Small((if (cur) "Esta semana · " else "") + recs.size + (if (recs.size == 1) " clausulazo" else " clausulazos"), weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
                }
                if (recs.isNotEmpty() && !rb("anon")) Btn("Copiar", sm = true) { Ui.copy(clText(wk, recs), "Lista copiada") }
            }
            if (recs.isEmpty()) Small(if (cur) "Todavía no se ha hecho ningún clausulazo esta semana." else "Sin clausulazos.", modifier = Modifier.padding(top = 10.dp, start = 2.dp, bottom = 2.dp))
            for (x in recs) {
                val mine = x["buyer"] == me || x["seller"] == me; val rr = RoundedCornerShape(14.dp)
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(IntrinsicSize.Min).clip(rr).background(C.surface2).let { if (mine) it.border(1.5.dp, Cyan, rr) else it }) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(Color(0xFFFF5470)))
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(clName(x["buyer"], x["buyerName"]), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = C.fg)
                            Text("→", fontWeight = FontWeight.ExtraBold, color = Color(0xFFFF5470))
                            Text(clName(x["seller"], x["sellerName"]), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = C.fg)
                        }
                        Row(Modifier.padding(top = 3.dp)) {
                            Text((x["pname"] ?: "Jugador").toString(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.fg)
                            Small(" · " + fmt(numD(x["price"])) + " · " + wdHm(numL(x["ts"]) ?: 0L), size = 13.5.sp)
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun RowScope.ClCount(v: String, l: String) { UiState.ver;
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.surface2).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 26.sp, color = C.fg)
        Small(l, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
    }
}

// ---------- 11 ideal ----------
@Composable
private fun ViewIdeal() { UiState.ver;
    val rs = IDEAL.keys.mapNotNull { it.toIntOrNull() }.sorted()
    if (rs.isEmpty()) {
        EmptyPanel("Todavía no hay 11 ideal.", "Cuando termine una jornada, la app elige el mejor once entre todos los jugadores de LaLiga. Si tienes jugadores en él, cobras el premio que fije el administrador.")
        return
    }
    val sel = S.idealR?.takeIf { IDEAL[it.toString()] != null } ?: rs.last()
    val X = mapOf0(IDEAL[sel.toString()]); val per = rn("ideal")
    val mine = HashSet<Long>(); for (id in S.squad) toA(id)?.let { mine.add(it) }
    val by = linkedMapOf<String, MutableList<Pair<Long, Int>>>("POR" to ArrayList(), "DEF" to ArrayList(), "MED" to ArrayList(), "DEL" to ArrayList()); var n = 0
    for (a0 in listOf0(X["ids"])) { val a = numL(a0) ?: continue; val id = fromA(a) ?: continue; by[P[id].p]?.add(a to id); if (mine.contains(a)) n++ }
    JBar(rs.takeLast(12).map { Triple(it, numI(mapOf0(IDEAL[it.toString()])["pts"]).toString(), true) }, sel, modifier = Modifier.padding(top = 14.dp)) { S.idealR = it; render() }
    val got = S.ip[sel.toString()]?.let { numI(it) }; val r0 = S.r0 ?: 0
    val money = if (sel < r0) "Antes de que entraras en la liga" else if (got != null) (if (got > 0) "Cobrado: " + got + " × " + fmt(per) + " = " + fmt(got * per) else "Sin premio esta jornada")
        else if (per > 0) "Se pagará al cerrar la jornada: " + n + " × " + fmt(per) + " = " + fmt(n * per) else "El administrador no ha activado el premio"
    Panel(Modifier.padding(top = 10.dp)) {
        Kv("Jornada " + sel + " · " + (X["f"] ?: ""), numI(X["pts"]).toString() + " pts")
        Kv("Tus jugadores en el 11 ideal", n.toString())
        Kv("Premio", money)
    }
    Pitch(Modifier.padding(top = 12.dp)) {
        for (pos in listOf("DEL", "MED", "DEF", "POR")) PitchRow { for ((a, id) in by[pos]!!) Slot(pos, id, roundPts(id, sel), false, hl = mine.contains(a)) { sheetPlayer(id) } }
    }
    Small("Los jugadores con borde dorado son tuyos. Premio actual: " + (if (per > 0) fmt(per) + " por jugador" else "sin premio") + ".", modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp))
}

// ---------- resumen ----------
@Composable
private fun ViewSummary() { UiState.ver;
    val nowT = rememberNow()
    val rk = ranking().indexOfFirst { it.me } + 1
    val lr = RoundedCornerShape(14.dp)
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(lr).background(C.surface).border(1.dp, C.line, lr).clickable { Ui.tab("leagues") }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(S.lg.name, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.fg, maxLines = 1)
            Small((if (S.lg.admin) "Administrador" else "Mánager") + " · " + (S.rv.size + 1) + (if (S.rv.isNotEmpty()) " mánagers" else " mánager"), size = 12.5.sp)
        }
        Text("Mis ligas ›", color = C.hot, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
    val hr = RoundedCornerShape(22.dp)
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(hr).background(HeroBrush)
        .background(Brush.radialGradient(listOf(Color(0x73FF9A1F), Color.Transparent), center = androidx.compose.ui.geometry.Offset(1200f, 0f), radius = 700f)).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)) {
        val locked = lineupLocked()
        Text((if (locked) "Jornada $CUR · en juego · tus cambios son para la " + (CUR + 1) else "Jornada " + (if (CUR != 0) CUR else 9) + " · la alineación se cierra en").uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp, color = HeadMuted)
        Text(if (locked) "En directo" else cd(S.deadline - nowT), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 50.sp, lineHeight = 52.sp, color = C.accent, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text((if (S.saved) "Alineación guardada" else "Alineación sin guardar").uppercase(), color = if (S.saved) Color(0xFF6FE3A2) else C.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp,
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 5.dp))
            Btn("Ver alineación", "ghost", sm = true) { Ui.tab("team") }
        }
    }
    AdvBanner(false)
    if (draftTabOn()) Text("Draft en marcha: ve a Mercado → Draft" + (if (draftTurn(S.draft) == S.user?.uid) " · ¡es tu turno!" else "") + ".", color = C.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.surface2).padding(horizontal = 14.dp, vertical = 11.dp))
    if (S.cash < 0) Text("Estás en números rojos: no puntuarás hasta recuperar saldo positivo.", color = C.bad, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x1FC2342A)).padding(horizontal = 14.dp, vertical = 11.dp))
    Panel(Modifier.padding(top = 14.dp)) {
        Kv("Saldo", fmt(S.cash)); Kv("Valor del equipo", fmt(teamValue())); Kv("Posición en la liga", "$rk.º de " + (S.rv.size + 1))
        if (liveCounts(S.rp, S.r0)) Kv("Jornada $CUR · en directo", myLive().toString() + " pts", Color(0xFF2ECC71)) else Kv("Puntos última jornada", (S.rp[LAST] ?: 0).toString())
    }
    PredCard()
    ValCard()
    H3("Próximos partidos")
    Panel { FxList() }
    H3("Actividad y mensajes")
    var msg by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Inp(msg, { msg = it }, Modifier.padding(top = 0.dp), ph = "Escribe un mensaje a la liga", max = 140) }
        Btn("Publicar", "primary") {
            val v = msg.trim(); val u = S.user; val lid = S.lg.id
            if (v.isEmpty() || u == null || lid == null) return@Btn
            Cloud.lg(lid).collection("news").document().set(linkedMapOf("ts" to now(), "k" to "msg", "to" to null, "by" to u.uid, "a" to null, "x" to (u.name + ": " + v).take(190)))
                .addOnFailureListener { e -> toast(fbErr(e)) }
            msg = ""
        }
    }
    val kinds = mapOf("jornada" to "Jornada", "primas" to "Primas", "fichaje" to "Fichaje", "msg" to "Mensaje", "mercado" to "Mercado")
    Panel(Modifier.padding(top = 12.dp)) {
        S.news.forEachIndexed { i, n ->
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 5.dp)) {
                    Tag(kinds[n.k] ?: "Aviso", if (n.k == "msg") "warn" else if (n.k == "jornada") "ok" else "")
                    Small(if (n.ts > 0) fmtT(n.ts) else "Ahora", size = 12.sp)
                }
                Text(n.x, color = C.fg, fontSize = 15.sp)
            }
            if (i < S.news.size - 1) Hr()
        }
    }
}

// ---------- quiniela de la jornada (predHtml en la web) ----------
private class PqM(val uid: String, val n: String, val ph: String, val me: Boolean)
private fun predMs(): List<PqM> { val u = S.user!!; return listOf(PqM(u.uid, u.name.ifEmpty { "Tú" }, S.ph, true)) + S.rv.map { PqM(it.uid, it.n, it.ph, false) } }
fun pdSet(uid: String) {
    if (!REAL || S.user == null || CUR == 0) return
    if (lineupLocked()) { toast("La jornada $CUR ya ha empezado: la quiniela está cerrada"); render(); return }
    val pd = LinkedHashMap(S.pd); val k = CUR.toString()
    if (pd[k] == uid) { pd.remove(k); toast("Apuesta quitada") }
    else { pd[k] = uid; val m = predMs().firstOrNull { it.uid == uid }; toast("🔮 Apuesta guardada: " + (if (m == null) "" else if (m.me) "tú" else m.n)) }
    // solo se guardan las últimas 40 jornadas apostadas
    val ks = pd.keys.mapNotNull { it.toIntOrNull() }.sorted().toMutableList(); while (ks.size > 40) pd.remove(ks.removeAt(0).toString())
    S.pd = pd; S.pdT = System.currentTimeMillis(); Cloud.queueSave(); render()
}
@Composable
private fun PredCard() { UiState.ver;
    val u = S.user ?: return
    if (!REAL || S.lg.id == null || CUR == 0 || S.rv.isEmpty()) return
    val r = CUR; val lock = lineupLocked(); val pd = S.pd; val my = pd[r.toString()]; val ms = predMs()
    fun nm(x: String) = ms.firstOrNull { it.uid == x }?.let { if (it.me) "ti" else it.n } ?: "un mánager que ya no está"
    H3("Quiniela de la jornada")
    Panel(pad = true) {
        val lp = pd[LAST.toString()]
        if (LAST != 0 && LAST != r && lp != null) {
            val L = newsPts(LAST)
            if (L.size > 1) {
                val w = L.filter { it.pts == L[0].pts }; val ok = w.any { it.uid == lp }; val wn = if (w[0].me) "tú" else w[0].n
                Text(if (ok) "🔮 ¡Acertaste la jornada $LAST! Ganó $wn." else "Jornada $LAST: apostaste por " + nm(lp) + " y ganó $wn.",
                    color = if (ok) Color(0xFF6FE3A2) else C.fg, fontWeight = if (ok) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ok) Color(0x2419E38A) else C.surface2).padding(horizontal = 10.dp, vertical = 8.dp))
            }
        }
        if (!lock) {
            Small("¿Quién hará más puntos en la jornada $r? Se cierra al empezar el primer partido. No hay dinero en juego: si aciertas, ganas el logro 🔮 Adivino.", modifier = Modifier.padding(bottom = 10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in ms) {
                    val on = my == m.uid; val sh = RoundedCornerShape(14.dp)
                    Column(Modifier.width(68.dp).let { if (on) it.shadow(8.dp, sh, ambientColor = Color(0x40FFD23F), spotColor = Color(0x40FFD23F)) else it }.clip(sh)
                        .background(if (on) Color(0x24FFD23F) else C.surface2).border(1.5.dp, if (on) Color(0xFFFFD23F) else Color.Transparent, sh)
                        .clickable { pdSet(m.uid) }.padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Mav(m.n, m.ph, 40.dp, ring = true)
                        Text(if (m.me) "Tú" else m.n, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            val cnt = LinkedHashMap<String, Int>()
            for (m in ms) { val b = if (m.me) pd[r.toString()] else S.rv.firstOrNull { it.uid == m.uid }?.pd?.get(r.toString()); if (b != null) cnt[b] = (cnt[b] ?: 0) + 1 }
            val bold = androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)
            Text(androidx.compose.ui.text.buildAnnotatedString { if (my != null) { append("Tu apuesta para la jornada $r: "); pushStyle(bold); append(nm(my)); pop() } else append("No apostaste en la jornada $r.") }, color = C.fg, fontSize = 15.sp)
            if (cnt.isNotEmpty()) Small("Apuestas de la liga: " + cnt.keys.sortedByDescending { cnt[it] }.joinToString(" · ") { nm(it) + " ×" + cnt[it] }, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ---------- tus jugadores que más han cambiado de valor en 7 días (valHtml en la web) ----------
@Composable
private fun ValCard() { UiState.ver;
    if (!REAL || S.squad.isEmpty()) return
    val rows = S.squad.mapNotNull { id -> val h = HIST.getOrNull(id) ?: return@mapNotNull null; if (h.size < 8 || !(h[h.size - 8] > 0)) return@mapNotNull null; id to (VAL[id] / h[h.size - 8] - 1) * 100 }
        .filter { Math.abs(it.second) >= 5 }.sortedByDescending { Math.abs(it.second) }.take(3)
    if (rows.isEmpty()) return
    H3("Tus jugadores: valor esta semana")
    Panel {
        rows.forEachIndexed { i, (id, c) ->
            Box(Modifier.padding(horizontal = 14.dp)) {
                PlayerRow(id, {
                    Text((if (c >= 0) "▲ " else "▼ ") + pct(c), fontWeight = FontWeight.Bold, color = if (c >= 0) C.good else C.bad, fontSize = 15.sp)
                    Text(fmt(VAL[id]), fontSize = 12.sp, color = C.muted)
                }, last = i == rows.size - 1)
            }
        }
    }
}
