package com.daniviaworld.helios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.ZoneId

/* "Mi fichaje" (igual que mfOpen/mfBody en index.html): cuándo, cómo y por cuánto fichaste a un jugador tuyo.
   Solo lee noticias de la liga, puntos y valores: no escribe nada. */

private val MF_MES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
private val MfG1 = Color(0xFF1FCB8A); private val MfG2 = Color(0xFF0E8F7A)

fun mfDate(ts: Long, short: Boolean = false): String {
    val d = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()); val m = MF_MES[d.monthValue - 1]
    return d.dayOfMonth.toString() + (if (short) " " + m.take(3) + " " else " de $m de ") + d.year
}
private fun mfWho(uid: String?): String { if (uid == null) return "la liga"; if (uid == S.user?.uid) return "ti"; return S.rv.firstOrNull { it.uid == uid }?.n ?: "un mánager" }
fun mfPrice(x: String?): Double? {
    val m = Regex("(?:por|\\()\\s*([\\d.]+(?:,\\d+)?)\\s*(€|M)").find(x ?: "") ?: return null
    val n = m.groupValues[1].replace(".", "").replace(",", ".").toDoubleOrNull() ?: return null
    val v = if (m.groupValues[2] == "M") n else n / 1e6
    return if (v > 0) r2(v) else null
}
private fun mfRoundStart(r: Int): Long? = FIX?.matches?.filter { it.r == r && !it.adv }?.minOfOrNull { it.t }

class MfSign(val ts: Long, val k: String, val f: String?, val p: Double?)

/** último fichaje tuyo de ese jugador según las noticias (null = viene de tu plantilla inicial) */
fun mfCalc(a: Long, me: String, list: List<Map<String, Any?>>): MfSign? {
    var sg: MfSign? = null
    for (x in list.sortedBy { numL(it["ts"]) ?: 0L }) {
        if (truthy(x["undone"])) continue
        val ts = numL(x["ts"]) ?: 0L; val to = x["to"] as? String; val t = x["tr"] as? Map<*, *>
        if (t != null && to == null) {
            val tk = t["k"] as? String; val tf = t["f"] as? String; val tt = t["t"] as? String
            if (tk == "swap" && numL(t["g"]) == a) { if (tf == me) sg = MfSign(ts, "swap", tt, null) else if (tt == me) sg = null; continue }
            if (numL(x["a"]) != a) continue
            if (tt == me) sg = MfSign(ts, tk ?: "", tf, if (tk == "swap") null else numDn(t["p"])?.takeIf { it > 0 })
            else if (tf == me) sg = null
            continue
        }
        val tx = x["x"] as? String ?: ""
        if (to == me && numL(x["a"]) == a && (tx.startsWith("Fichas a") || tx.startsWith("Recibes cedido")) && !(sg != null && kotlin.math.abs(sg.ts - ts) < 60000))
            sg = MfSign(ts, if (tx.startsWith("Recibes cedido")) "cesion" else "old", null, mfPrice(tx))
    }
    return sg
}
private fun mfHow(sg: MfSign): String {
    val f = sg.f?.let { mfWho(it) }
    return when (sg.k) {
        "mercado" -> "Mercado" + (if (f != null) " (de $f)" else " (de la liga)")
        "oferta" -> "Oferta a " + (f ?: "un mánager")
        "clausula" -> "Clausulazo a " + (f ?: "un mánager")
        "swap" -> "Intercambio con " + (f ?: "un mánager")
        "cesion" -> "Cesión"
        else -> "Fichaje"
    }
}

/** botón verde de la ficha (.mfbtn) */
@Composable
fun MfBtn(id: Int) { UiState.ver
    val r = RoundedCornerShape(14.dp)
    Row(Modifier.padding(top = 14.dp, bottom = 4.dp).fillMaxWidth().heightIn(min = 46.dp).clip(r).background(Brush.linearGradient(listOf(MfG1, MfG2))).clickable { sheetMf(id) },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        // mismo icono que la web: portapapeles con una marca
        Canvas(Modifier.size(20.dp)) {
            val u = size.width / 24f; val st = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(Color.White, Offset(4 * u, 5 * u), Size(16 * u, 16 * u), CornerRadius(2 * u), style = st)
            drawRoundRect(MfG1, Offset(8 * u, 3 * u), Size(8 * u, 4 * u), CornerRadius(1 * u))
            drawRoundRect(Color.White, Offset(8 * u, 3 * u), Size(8 * u, 4 * u), CornerRadius(1 * u), style = st)
            drawPath(Path().apply { moveTo(8 * u, 13 * u); lineTo(11 * u, 16 * u); lineTo(16 * u, 10 * u) }, Color.White, style = st)
        }
        Spacer(Modifier.width(10.dp))
        Text("Mi fichaje", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 0.3.sp)
    }
}

fun sheetMf(id: Int) { if (id >= P.size || S.user == null || S.lg.id == null) return; Ui.open { MfSheet(id) } }

@Composable
private fun MfSheet(id: Int) { UiState.ver
    val p = P[id]; val lid = S.lg.id ?: return; val me = S.user?.uid ?: return
    val res by produceState<Pair<Boolean, List<Map<String, Any?>>?>>(Pair(false, null), id, lid) {
        value = try {
            val col = Cloud.lg(lid).collection("news")
            val o = LinkedHashMap<String, Map<String, Any?>>()
            for (d in col.whereEqualTo("a", p.a).get().await().documents) o[d.id] = d.data ?: emptyMap()
            try { for (d in col.whereEqualTo("tr.g", p.a).get().await().documents) o[d.id] = d.data ?: emptyMap() } catch (_: Exception) {}
            Pair(true, o.values.toList())
        } catch (e: Exception) { Pair(true, null) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Ph(id, "xl")
        Column {
            Text("MI FICHAJE", color = C.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.7.sp)
            SheetTitle(p.n)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Crest(p.t, 18.dp); Small(TEAMN[p.t] ?: p.t); PosChip(p.p) }
        }
    }
    if (!res.first) { Small("Cargando…", modifier = Modifier.padding(vertical = 14.dp)); return }
    val list = res.second
    if (list == null) { Small("No se pudo cargar. Inténtalo de nuevo.", modifier = Modifier.padding(vertical = 14.dp)); return }
    val sg = mfCalc(p.a, me, list); val v = VAL.getOrElse(id) { 0.0 }
    // recuadro verde (.mfbig)
    val bs = RoundedCornerShape(18.dp)
    Column(Modifier.padding(top = 16.dp, bottom = 6.dp).fillMaxWidth().clip(bs)
        .background(Brush.linearGradient(listOf(MfG1.copy(alpha = 0.22f), MfG2.copy(alpha = 0.10f)))).border(1.dp, MfG1.copy(alpha = 0.45f), bs).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        @Composable fun Big(k: String, t: String, col: Color = Color.White, extra: String = "", size: Int = 23, mod: Modifier = Modifier) = Column(mod) {
            Text(k.uppercase(), color = C.fg.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text(t, color = if (col == Color.White) C.fg else col, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = size.sp, lineHeight = (size + 2).sp)
                if (extra.isNotEmpty()) Text(" $extra", color = col.takeIf { it != Color.White } ?: C.fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp)
            }
        }
        if (sg?.p != null) {
            var d = v - sg.p; if (kotlin.math.abs(d) < 0.005) d = 0.0
            val pc = d / sg.p * 100; val sgn = if (d > 0) "+" else if (d < 0) "−" else ""
            val col = if (d > 0) Color(0xFF2BE38F) else if (d < 0) Color(0xFFFF5A5F) else Color.White
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Big("Pagaste", fmt(sg.p), mod = Modifier.weight(1f)); Big("Vale hoy", fmt(v), mod = Modifier.weight(1f)) }
            Big("Revalorización", sgn + fmt(kotlin.math.abs(d)), col, "(" + sgn + num(kotlin.math.abs(pc), 1) + " %)")
        } else {
            Big("Vale hoy", fmt(v))
            if (sg == null) Big("Origen", "De tu plantilla inicial", size = 19)
        }
    }
    @Composable fun Row2(k: String, t: String) {
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(k, color = C.fg.copy(alpha = 0.75f), fontSize = 15.sp); Text(t, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        Hr()
    }
    if (sg != null) {
        val days = maxOf(0L, (now() - sg.ts) / 86400000L)
        var pts = 0; var nj = 0
        for (r in 1..CUR) { val st = mfRoundStart(r); val x = fanPts(p, r); if (st != null && st > sg.ts && x != null) { pts += x; nj++ } }
        Row2("Fichado el", mfDate(sg.ts)); Row2("Cómo", mfHow(sg)); Row2("Días en tu equipo", if (days == 1L) "1 día" else "$days días")
        if (p.p != "ENT") { Row2("Puntos desde que es tuyo", "$pts pts en $nj jornada" + (if (nj == 1) "" else "s")); if (sg.p != null && pts > 0) Row2("Coste por punto", fmt(r2(sg.p / pts))) }
    }
    if (rb("clause")) { Row2("Cláusula", fmt(clauseIn(S.pm, id))); Row2("Protección", leftTxt(protIn(S.pm, id)).ifEmpty { "ninguna" }) }
    // historial: la noticia pública y la tuya del mismo movimiento → se queda la tuya
    val all = list.filter { !truthy(it["undone"]) && (it["to"] == null || it["to"] == me) && !(it["x"] as? String).isNullOrEmpty() }.sortedByDescending { numL(it["ts"]) ?: 0L }
    val mine = all.filter { it["to"] != null }
    val ev = all.filter { x -> x["to"] != null || mine.none { y -> kotlin.math.abs((numL(y["ts"]) ?: 0L) - (numL(x["ts"]) ?: 0L)) < 120000 } }.take(15)
    H3("Historial en la liga", top = 22)
    if (ev.isEmpty()) Small("Todavía no hay movimientos de este jugador en la liga.")
    for ((i, x) in ev.withIndex()) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(22.dp).fillMaxHeight()) {
                if (i < ev.size - 1) Box(Modifier.padding(start = 8.dp, top = 17.dp).width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.18f)))
                Box(Modifier.padding(start = 1.dp, top = 2.dp).size(15.dp).clip(CircleShape).background(MfG1.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Box(Modifier.size(9.dp).clip(CircleShape).background(MfG1)) }
            }
            Column(Modifier.weight(1f).padding(bottom = 14.dp)) {
                Text(x["x"] as String, color = C.fg, fontSize = 14.sp, lineHeight = 19.sp)
                Text(mfDate(numL(x["ts"]) ?: 0L, true), color = C.fg.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}
