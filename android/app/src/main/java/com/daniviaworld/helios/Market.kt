package com.daniviaworld.helios

import androidx.compose.foundation.layout.fillMaxHeight

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

/* Pestaña Mercado (viewMarket de la web) con sus hojas y acciones de dinero. */

// ---------- utilidades ----------
@Composable
fun rememberNow(): Long {
    var t by remember { mutableLongStateOf(now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); t = now() } }
    return t
}
fun log(x: String) { S.hist = listOf(NewsIt("fichaje", now(), x, true)) + S.hist }
fun newsLocal(k: String, x: String) { S.news = listOf(NewsIt(k, now(), x)) + S.news }
private fun ttlDays(): Long = Math.round(offerTtl() / 86400000.0)
private fun wk(days: Any?): Long { val d = numDn(days) ?: 7.0; return Math.round((if (d == 0.0) 7.0 else d) / 7) }

@Composable
fun ListBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Panel(modifier.padding(top = 10.dp), content = content)
@Composable
fun Item(last: Boolean = false, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), content = content)
    if (!last) Hr()
}
/** h3 de la web: Barlow 700 15px con barrita de color a la izquierda (azul en la Champions). */
@Composable fun H3(t: String, top: Int = 16, cl: Boolean = false, color: Color = C.fg, bottomPad: Int = 10, pos: String? = null) { UiState.ver
    Row(Modifier.padding(top = top.dp, bottom = bottomPad.dp), verticalAlignment = Alignment.CenterVertically) {
        // cabeceras de posición de la plantilla: etiqueta de color en vez de la barrita (igual que h3.hpos en la web)
        if (pos != null) Box(Modifier.shadow(4.dp, RoundedCornerShape(6.dp))) { PosChip(pos, 11.sp) }
        else Box(Modifier.size(4.dp, 17.dp).clip(RoundedCornerShape(2.dp)).background(if (cl) Brush.verticalGradient(listOf(Color(0xFF8FD8FF), Color(0xFF2A52D0))) else SunBrush))
        Spacer(Modifier.width(if (pos != null) 8.dp else 9.dp))
        Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 17.sp, color = color)
    }
}
@Composable fun Muted(t: String, top: Int = 0) = Small(t, modifier = Modifier.padding(top = top.dp, start = 2.dp, end = 2.dp))

// ---------- favoritos ----------
fun isFav(id: Int): Boolean = REAL && id < P.size && S.pf.contains(P[id].a)
fun favT(id: Int) {
    if (!REAL || S.user == null) return
    val p = P.getOrNull(id) ?: return
    val on = !S.pf.contains(p.a)
    if (on) S.pf.add(p.a) else S.pf.remove(p.a)
    S.pfT = now(); Prefs.pfSave(); Cloud.queueSave()
    toast(if (on) "★ " + shortN(p.n) + " en favoritos" else "Quitado de favoritos")
    render()
}
private val hnd = Handler(Looper.getMainLooper())
fun favPing(id: Int, kind: String) {
    val lid = S.lg.id ?: return; if (!REAL || S.user == null || id >= P.size) return
    val a = P[id].a
    hnd.postDelayed({ try { Cloud.fns.getHttpsCallable("favPing").call(mapOf("lid" to lid, "a" to a, "kind" to kind)) } catch (e: Exception) {} }, if (kind == "listed") 3000L else 1500L)
}
@Composable
fun FavBtn(id: Int, size: Dp = 34.dp, row: Boolean = false, modifier: Modifier = Modifier) { UiState.ver;
    if (!REAL || id >= P.size) return
    val on = isFav(id)
    var m = modifier.size(size).clip(CircleShape)
    m = if (on) m.background(Brush.linearGradient(listOf(Color(0xFFFFE27A), Color(0xFFF2A90F)))).border(1.5.dp, Color.White, CircleShape)
    else if (row) m.background(C.surface2).border(1.5.dp, C.line, CircleShape)
    else m.background(Color(0x99080E2C)).border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
    val col = if (on) Color(0xFF4A2C00) else if (row) C.muted else Color.White
    Box(m.clickable { favT(id) }, contentAlignment = Alignment.Center) { Star(col, on, size * 0.5f) }
}
@Composable
fun Star(col: Color, fill: Boolean, size: Dp) { UiState.ver;
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        val pts = listOf(12f to 2.6f, 14.9f to 8.7f, 21.6f to 9.5f, 16.7f to 14.1f, 18f to 20.7f, 12f to 17.4f, 6f to 20.7f, 7.3f to 14.1f, 2.4f to 9.5f, 9.1f to 8.7f)
        val path = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * s, y * s) else lineTo(x * s, y * s) }; close() }
        if (fill) drawPath(path, col, style = Fill)
        drawPath(path, col, style = Stroke(width = 1.9f * s, join = StrokeJoin.Round))
    }
}

// ---------- tarjeta de mercado ----------
@Composable
fun MarketBar(end: Long, nowT: Long) { UiState.ver;
    val rem = end - nowT; val f = (rem / 86400000f).coerceIn(0f, 1f); val hot = rem < 3600000
    Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(C.surface2)) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(
            if (hot) Brush.horizontalGradient(listOf(Color(0xFFFF9A1F), Color(0xFFFF3D57))) else Brush.horizontalGradient(listOf(Color(0xFF19E38A), Color(0xFFFFD23F), Color(0xFFFF9A1F)))))
    }
}

@Composable
private fun MCard(l: Listing, nowT: Long) { UiState.ver;
    val id = l.id; val p = P[id]; val mineL = l.seller == "Tú"; val comp = l.seller == "Ordenador"; val b = S.bids[id]; val c = dayChg(id)
    val min = if (comp) VAL[id] else (l.ask ?: VAL[id])
    val who = if (comp) "LaLiga" else if (mineL) "Tuyo, en venta" else if (rb("anon")) "Otro mánager" else l.seller
    val fcm = favCol(p.t)?.map { cssColor(it) }
    val sh = RoundedCornerShape(18.dp)
    var m = Modifier.padding(top = 10.dp).fillMaxWidth().clip(sh).background(C.surface)
    if (fcm != null) m = m.background(Brush.horizontalGradient(listOf(fcm[0].copy(alpha = 0.22f), fcm[1].copy(alpha = 0.10f), Color.Transparent)))
    if (C.dark) m = m.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.045f), Color.Transparent)))
    // categoría del jugador: aro metálico en la tarjeta, marco en la foto y etiqueta (como .mcard/.mimg en la web)
    val tr = tierOf(id); val tf = tierFrame(tr)
    Box(m.border(1.dp, if (tf != null) Color.Transparent else C.line, sh)) {
        if (fcm != null) Box(Modifier.align(Alignment.CenterEnd).offset(x = 10.dp).rotate(-8f).alpha(0.1f)) { Crest(p.t, 110.dp) }
        // .mcard.cmp / .mcard.usr: barra azul si lo vende LaLiga, naranja si lo vende un mánager
        Box(Modifier.matchParentSize()) { Box(Modifier.width(4.dp).fillMaxHeight().background(if (comp) Cyan else Color(0xFFFFB224))) }
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(84.dp, 100.dp).clickable { sheetPlayer(id) }, contentAlignment = Alignment.BottomCenter) {
                Ph(id, "mc", Modifier.align(Alignment.Center).let { if (tf != null) it.tierFrameBehind(tr, 3.dp, 15.dp, .35f) else it }, pc = tf != null)
                Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)) { Crest(p.t, 22.dp) }
                if (tf != null) TierPill(tr, modifier = Modifier.offset(y = 8.dp))
            }
            Column(Modifier.weight(1f).heightIn(min = 100.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosChip(p.p)
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.n, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = kSize(22f, 19f, 14f).sp, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); AvailBadge(id)
                    }
                    Row(verticalAlignment = Alignment.Bottom) { Small("PTS ", size = 11.sp, weight = FontWeight.SemiBold); Text(p.pts.toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 24.sp, color = C.fg) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Small("Valor", size = 14.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFE27A), Color(0xFFF2A20F)))), contentAlignment = Alignment.Center) { Text("€", color = Color(0xFF3A2400), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
                        Spacer(Modifier.width(6.dp)); Text(eur(VAL[id]), color = C.accentText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Small("Puja mínima", size = 14.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(eur(min), color = C.fg, fontWeight = FontWeight.Medium, fontSize = 19.sp)
                    }
                    Text(pct(c) + " hoy", fontSize = 12.sp, color = if (c >= 0) C.good else C.bad, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val bt = bidTxt(id)
                    Text(buildString {
                        append(who); append(" · "); append(cd(S.mktEnd - nowT))
                        if (bt.isNotEmpty()) append(" · $bt")
                        if (b != null) append(" · " + fmt(b))
                    }, color = C.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (mineL) Btn("Retirar", "primary", sm = true) { unlist(id) }
                    else Btn(if (b != null) "Cambiar puja" else if (comp) "Fichar" else "Pujar", "primary", sm = true) { sheetBid(id) }
                }
            }
        }
        Box(Modifier.padding(8.dp)) { FavBtn(id, 30.dp) }
        if (tf != null) Box(Modifier.matchParentSize().border(2.dp, Brush.linearGradient(*tf.toTypedArray()), sh))
    }
}

// ---------- vista ----------
fun draftTabOn(): Boolean { val D = S.draft; return (D != null && D["status"] == "running") || (S.dr && D == null) }

@Composable
fun ViewMarket() {
    UiState.ver
    val nowT = rememberNow()
    val oc = offerCount()
    val tabs = listOf("market" to "Mercado") + (if (draftTabOn()) listOf("draft" to "Draft") else emptyList()) +
        listOf("ops" to "Mis ops." + (if (oc > 0) " ($oc)" else ""), "hist" to "Histórico", "fav" to "★ Favoritos", "search" to "Buscar")
    if (S.mtab == "offers") { S.mtab = "ops"; S.otab = "sell" } else if (S.mtab == "mine") { S.mtab = "ops"; S.otab = "buy" }
    if (tabs.none { it.first == S.mtab }) S.mtab = "market"
    H2("Mercado de fichajes")
    Gap(12)
    Seg(tabs, S.mtab, fit = "fit") { S.mtab = it; render() }
    when (S.mtab) {
        "market" -> {
            Panel(Modifier.padding(top = 12.dp), pad = true) {
                Small("El mercado cierra en")
                if (S.mkt == null) Text("Abriendo el mercado…", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = C.fg)
                else { Text(cd(S.mktEnd - nowT), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.fg); MarketBar(S.mktEnd, nowT) }
            }
            Small("Pujas a ciegas: gana la más alta al cierre. Los valores suben o bajan según las pujas. Solo salen jugadores libres o que otro mánager ha puesto a la venta.", modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp))
            if (S.listings.isNotEmpty()) for (l in S.listings.toList()) { if (l.id < P.size) key(l.id, l.seller) { MCard(l, nowT) } }
            else Text("No hay jugadores en el mercado ahora mismo.", color = C.muted, modifier = Modifier.padding(vertical = 16.dp, horizontal = 2.dp))
        }
        "search" -> SearchView()
        "ops" -> OpsView(nowT)
        "fav" -> FavView()
        "draft" -> DraftView()
        "hist" -> HistView()
    }
}

@Composable
private fun SearchView() { UiState.ver;
    var q by remember { mutableStateOf(S.q) }
    Inp(q, { q = it; S.q = it }, Modifier.padding(top = 6.dp), ph = "Buscar jugador o equipo")
    val qq = sn(q.trim())
    if (qq.length < 2) { Small("Escribe al menos 2 letras del nombre del jugador o del equipo.", modifier = Modifier.padding(vertical = 14.dp, horizontal = 2.dp)); return }
    val o = owners(); val lst = HashMap<Long, Listing>(); for (l in S.listings) if (l.id < P.size) lst[P[l.id].a] = l
    val res = P.filter { (!it.x || o[it.a] != null) && (sn(it.n).contains(qq) || sn(TEAMN[it.t] ?: "").contains(qq)) }.take(40)
    if (res.isEmpty()) { Text("No hay ningún jugador con ese nombre.", color = C.muted, modifier = Modifier.padding(vertical = 14.dp, horizontal = 2.dp)); return }
    ListBox {
        res.forEachIndexed { i, p ->
            val ow = o[p.a]; val l = lst[p.a]
            PlayerRow(p.id, { ValRight(p.id) }, {
                if (ow != null) Tag((if (ow == "Tú") "Tuyo" else "De $ow") + (if (l != null) " · en venta" else ""), if (l != null) "warn" else "")
                else Tag(if (l != null) "En el mercado" else "Libre", "ok")
            }, last = i == res.size - 1) { sheetPlayer(p.id, ro = true) }
        }
    }
}

@Composable
private fun FavView() { UiState.ver;
    val ids = S.pf.mapNotNull { pidOf(it) }
    if (ids.isEmpty()) {
        EmptyPanel("Todavía no tienes favoritos.", "Abre cualquier jugador (en el mercado, en el buscador o en la alineación de otro mánager) y pulsa la estrella ★. Te avisamos cuando alguien lo fiche o lo venda, o cuando salga al mercado.", top = 12)
        return
    }
    val o = owners(); val lst = HashMap<Long, Listing>(); for (l in S.listings) if (l.id < P.size) lst[P[l.id].a] = l
    Muted(ids.size.toString() + " favorito" + (if (ids.size > 1) "s" else "") + ". Te avisamos de sus movimientos.", 12)
    ListBox(Modifier.padding(top = 0.dp)) {
        ids.forEachIndexed { i, id ->
            val p = P[id]; val ow = o[p.a]; val l = lst[p.a]
            val tag = if (l != null) (if (l.seller == "Tú") "En venta (tuyo)" else "En el mercado ahora") else if (ow != null) (if (ow == "Tú") "Tuyo" else "De $ow") else "Libre"
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { PlayerRow(id, { ValRight(id) }, { Tag(tag, if (l != null) "warn" else "") }, last = i == ids.size - 1) }
                FavBtn(id, row = true)
            }
        }
    }
}

@Composable
private fun HistView() { UiState.ver;
    val h = S.hist
    if (h.isEmpty()) { EmptyPanel("Aún no tienes movimientos.", "Aquí verás tus fichajes, ventas y subidas de cláusula.", top = 16); return }
    ListBox(Modifier.padding(top = 2.dp)) {
        h.forEachIndexed { i, x ->
            val pi = x.a?.let { pidOf(it) }
            Item(i == h.size - 1) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (pi != null) Ph(pi) else Box(Modifier.size(40.dp, 48.dp).clip(RoundedCornerShape(8.dp)).background(C.surface2), contentAlignment = Alignment.Center) {
                        Text(when (x.k) { "mercado" -> "⏱"; "jornada" -> "⚽"; else -> "⇄" }, fontSize = 18.sp, color = C.fg)
                    }
                    Column(Modifier.weight(1f)) { Small(if (x.ts > 0) fmtT(x.ts) else "Ahora", size = 12.sp); Text(x.x, color = C.fg, fontSize = 15.sp) }
                }
            }
        }
    }
}

// ---------- mis operaciones ----------
@Composable
private fun OpsView(nowT: Long) { UiState.ver;
    val ot = if (S.otab == "sell") "sell" else "buy"; val nIn = inOffers().size
    val bidIds = S.bids.keys.filter { id -> S.listings.any { it.id == id } }
    val outN = outDeals().count { it["status"] == "pending" || it["status"] == "accepted" }; val nBuy = bidIds.size + outN
    Gap(10)
    Seg(listOf("buy" to "Compra" + (if (nBuy > 0) " ($nBuy)" else ""), "sell" to "Venta" + (if (nIn > 0) " ($nIn)" else "")), ot, fit = "fit") { S.otab = it; render() }
    if (ot == "buy") {
        H3("Ofertas de compra · " + nBuy + " jugador" + (if (nBuy == 1) "" else "es"))
        if (bidIds.isNotEmpty()) ListBox(Modifier.padding(top = 0.dp)) {
            bidIds.forEachIndexed { i, id ->
                Item(i == bidIds.size - 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.clickable { sheetPlayer(id) }) { Ph(id) }
                        Column(Modifier.weight(1f)) { PName(P[id].n); Small("Valor " + fmt(VAL[id]) + bidTxt(id).let { if (it.isNotEmpty()) " · $it" else "" }) }
                        Text(fmt(S.bids[id] ?: 0.0), fontWeight = FontWeight.Bold, color = C.fg)
                    }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Cambiar puja", modifier = Modifier.weight(1f)) { sheetBid(id) }
                        Btn("Retirar", modifier = Modifier.weight(1f)) { withdraw(id) }
                    }
                }
            }
        } else Muted("No has pujado por nadie todavía. Elige un jugador del mercado.")
        Muted("Pujas a ciegas: gana la más alta al cierre del mercado.", 10)
        DealsView("out", nowT)
    } else {
        val mine = S.listings.filter { it.seller == "Tú" && it.id < P.size }
        H3("En el mercado · " + mine.size + " jugador" + (if (mine.size == 1) "" else "es"))
        val cpuO = cpuOffers()
        if (mine.isNotEmpty()) ListBox(Modifier.padding(top = 0.dp)) {
            mine.forEachIndexed { i, l ->
                val co = cpuO.firstOrNull { pidOf(it["a"]) == l.id }
                Item(i == mine.size - 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.clickable { sheetPlayer(l.id) }) { Ph(l.id) }
                        Column(Modifier.weight(1f)) { PName(P[l.id].n); Small("Precio mínimo " + fmt(l.ask ?: 0.0) + bidTxt(l.id).let { if (it.isNotEmpty()) " · $it" else "" }) }
                        Btn("Retirar", sm = true) { unlist(l.id) }
                    }
                    if (co != null) {
                        Gap(10); Hr()
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) { Small("Oferta de la liga (" + numI(co["n"]) + " de 3)", size = 12.sp); Text(fmt(numD(co["amount"])), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = C.fg) }
                            Btn("Aceptar", "primary", sm = true) { cpuAccept(co) }
                            Btn("Rechazar", sm = true) { cpuReject(co["id"].toString()) }
                        }
                    } else Small("La liga te hará una oferta cuando cierre el mercado (hasta 3 veces).", modifier = Modifier.padding(top = 8.dp))
                }
            }
        } else Muted("No tienes jugadores en venta. Ponlos desde tu plantilla.")
        DealsView("in", nowT)
    }
}

@Composable
private fun DealsView(part: String, nowT: Long) { UiState.ver;
    val inc = inOffers().sortedByDescending { numL(it["ts"]) ?: 0L }; val out = outDeals().sortedByDescending { numL(it["ts"]) ?: 0L }
    @Composable
    fun row(d: Map<String, Any?>, mode: String, last: Boolean) { UiState.ver;
        val id = pidOf(d["a"]) ?: return
        val type = d["type"]; val status = d["status"]; val amount = numD(d["amount"])
        val left = if ((type == "offer" || type == "swap" || type == "loan") && status == "pending") " · caduca en " + leftTxt((numL(d["ts"]) ?: 0L) + offerTtl()) else ""
        val gi = if (type == "swap") pidOf(d["give"]) else null; val gn = if (gi != null) P[gi].n else "un jugador"
        val anonB = if (rb("anon")) "un mánager" else (d["buyerName"] as? String ?: "Mánager")
        val sellerN = d["sellerName"] as? String ?: "Mánager"
        val w = wk(d["days"]); val ws = w.toString() + " semana" + (if (w > 1) "s" else "")
        val who = when {
            type == "loan" -> if (mode == "in") "Cesión de $anonB: lo quiere $ws" else "Cesión con $sellerN · $ws"
            type == "swap" -> if (mode == "in") "Intercambio de $anonB: te da a $gn" + (if (amount > 0) " y " + fmt(amount) else "") + " por este jugador" else "Intercambio con $sellerN: das a $gn" + (if (amount > 0) " y " + fmt(amount) else "")
            mode == "in" -> "Oferta de $anonB"
            type == "clause" -> "Clausulazo a $sellerN"
            else -> "Tu oferta a $sellerN"
        }
        val st = if (mode == "out") (if (status == "accepted") "Aceptada · en trámite" else if (type == "clause") "En trámite" else "Esperando respuesta") else ""
        Item(last) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.clickable { sheetPlayer(id) }) { Ph(id) }
                Column(Modifier.weight(1f)) { PName(P[id].n); Small(who + left + (if (st.isNotEmpty()) " · $st" else "")) }
                Text(if (type == "swap") "⇄" else fmt(amount), fontWeight = FontWeight.Bold, color = C.fg)
            }
            val did = d["id"].toString()
            if (mode == "in") Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Aceptar", "primary", modifier = Modifier.weight(1f)) { dealAccept(d) }
                Btn("Rechazar", modifier = Modifier.weight(1f)) { dealSet(did, "rejected", "Oferta rechazada", "No se pudo rechazar: ") }
            } else if (status == "pending") Box(Modifier.padding(top = 10.dp)) { Btn("Cancelar", sm = true) { dealSet(did, "cancelled", "Cancelado", "No se pudo cancelar: ") } }
        }
    }
    if (part != "out") {
        H3("Ofertas recibidas" + (if (inc.isNotEmpty()) " · " + inc.size else ""))
        if (inc.isNotEmpty()) ListBox(Modifier.padding(top = 0.dp)) { inc.forEachIndexed { i, d -> row(d, "in", i == inc.size - 1) } }
        else Muted("No tienes ofertas pendientes.")
    }
    if (part != "in") {
        H3("Tus ofertas y clausulazos")
        if (out.isNotEmpty()) ListBox(Modifier.padding(top = 0.dp)) { out.forEachIndexed { i, d -> row(d, "out", i == out.size - 1) } }
        else Muted("No tienes ofertas en curso. Entra en la plantilla de un mánager desde la Clasificación para ofertar o clausular.")
        Muted("Las ofertas aceptadas y los clausulazos se ejecutan al momento; si hay un fallo de conexión, el servidor los recoge en unos minutos.", 12)
    }
}

// ---------- draft ----------
val DSLOT = linkedMapOf("POR" to 2, "DEF" to 5, "MED" to 5, "DEL" to 3, "ENT" to 1)
const val DTOTAL = 16
fun draftOrder(D: Map<String, Any?>): List<String> = listOf0(D["order"]).map { it.toString() }
fun draftTurn(D: Map<String, Any?>?): String? {
    if (D == null || D["status"] != "running") return null
    val o = draftOrder(D); if (o.isEmpty()) return null
    val n = o.size; val pk = numI(D["pick"]); val r = pk / n; val i = pk % n
    return o[if (r % 2 == 1) n - 1 - i else i]
}
fun draftTotal(D: Map<String, Any?>): Int = draftOrder(D).size * DTOTAL
fun draftTaken(): MutableMap<Long, Boolean> { val o = ownedApi(); for (x in listOf0(S.draft?.get("picks"))) numL(mapOf0(x)["a"])?.let { o[it] = true }; return o }
fun admSquad(uid: String?): List<Long> = if (uid == S.user?.uid) S.squad.mapNotNull { toA(it) } else S.rv.firstOrNull { it.uid == uid }?.sq ?: emptyList()
fun draftCounts(uid: String?): MutableMap<String, Int> {
    val c = linkedMapOf("POR" to 0, "DEF" to 0, "MED" to 0, "DEL" to 0, "ENT" to 0)
    for (a in admSquad(uid)) { val i = pidOf(a) ?: continue; c[P[i].p] = (c[P[i].p] ?: 0) + 1 }
    return c
}
fun draftPick(a: Long) {
    val D = S.draft; val me = S.user?.uid ?: return; val lid = S.lg.id ?: return
    if (D == null || D["status"] != "running") return
    if (draftTurn(D) != me) { toast("No es tu turno"); return }
    val i = pidOf(a) ?: return
    if (draftTaken()[a] == true) { toast("Ese jugador ya lo han elegido"); return }
    val c = draftCounts(me); if ((c[P[i].p] ?: 0) >= (DSLOT[P[i].p] ?: 0)) { toast("Ya tienes todos los de esa posición"); return }
    val np = numI(D["pick"]) + 1; val done = np >= draftTotal(D)
    val picks = listOf0(D["picks"]) + listOf(linkedMapOf<String, Any?>("u" to me, "a" to a, "t" to now()))
    Cloud.lg(lid).collection("market").document("draft").update(mapOf("pick" to np.toLong(), "picks" to picks, "status" to if (done) "done" else "running"))
        .addOnSuccessListener {
            if (!S.squad.contains(i)) S.squad.add(i)
            S.pm[a.toString()] = LinkedHashMap(mapOf0(S.pm[a.toString()])).apply { put("l", now() + lockMsR()) }
            if (P[i].p == "ENT" && S.coach == null) S.coach = i
            S.saved = false
            if (S.squad.size >= DTOTAL) { S.dr = false; applyFormation(S.formation.ifEmpty { "4-3-3" }) }
            Cloud.saveNow(); toast("Has elegido a " + shortN(P[i].n)); render()
        }.addOnFailureListener { e -> toast("No se pudo elegir: " + fbErr(e)) }
}

@Composable
private fun DraftView() { UiState.ver;
    val D = S.draft; val me = S.user?.uid
    if (D == null) {
        Panel(Modifier.padding(top = 12.dp), pad = true) {
            Text("El draft todavía no ha empezado.", fontWeight = FontWeight.Bold, color = C.fg)
            Small(if (S.lg.admin) "Cuando estéis todos en la liga, inícialo desde Ajustes → Herramientas del administrador." else "El administrador lo iniciará cuando estéis todos. Empezáis sin jugadores y vais eligiendo por turnos.", modifier = Modifier.padding(top = 6.dp))
        }
        return
    }
    val tn = draftTurn(D); val tot = draftTotal(D); val mine = tn == me; val c = draftCounts(me)
    Panel(Modifier.padding(top = 12.dp), pad = true) {
        Small("Pick " + minOf(numI(D["pick"]) + 1, tot) + " de " + tot)
        Text(if (mine) "¡Es tu turno!" else "Turno de " + admName(tn), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.fg, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((q, n) in DSLOT) Tag(lab(q) + " " + c[q] + "/" + n, if ((c[q] ?: 0) >= n) "ok" else "")
        }
    }
    if (mine) {
        val taken = draftTaken()
        var pos by remember { mutableStateOf(S.dpos) }
        var q by remember { mutableStateOf(S.dq) }
        Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (x in listOf("all", "POR", "DEF", "MED", "DEL", "ENT").filter { it == "all" || (c[it] ?: 0) < (DSLOT[it] ?: 0) }) {
                val on = pos == x; val r = RoundedCornerShape(20.dp)
                Text(if (x == "all") "Todos" else lab(x), color = if (on) SunInk else C.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(r).let { if (on) it.background(SunBrush) else it.background(C.surface).border(1.dp, C.line, r) }.clickable { pos = x; S.dpos = x }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
        Inp(q, { q = it; S.dq = it }, Modifier.padding(top = 4.dp), ph = "Buscar jugador o equipo")
        val qq = sn(q.trim())
        val list = P.filter { p -> taken[p.a] != true && !p.x && (c[p.p] ?: 0) < (DSLOT[p.p] ?: 0) && (pos == "all" || p.p == pos) && (qq.isEmpty() || sn(p.n).contains(qq) || sn(TEAMN[p.t] ?: "").contains(qq)) }
            .sortedByDescending { VAL[it.id] }.take(30)
        if (list.isNotEmpty()) ListBox {
            list.forEachIndexed { i, p ->
                PlayerRow(p.id, { Btn("Elegir", "primary", sm = true) { draftPick(p.a) } }, { Tag(fmt(VAL[p.id])) }, last = i == list.size - 1) { sheetPlayer(p.id, ro = true) }
            }
        } else Small("No hay jugadores con ese filtro.", modifier = Modifier.padding(14.dp))
    }
    H3("Últimos picks")
    val picks = listOf0(D["picks"]); val last = picks.takeLast(10).reversed()
    Panel {
        if (last.isEmpty()) Small("Todavía no se ha elegido a nadie.", modifier = Modifier.padding(vertical = 14.dp))
        last.forEachIndexed { i, x0 ->
            val x = mapOf0(x0); val pi = pidOf(x["a"])
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(if (pi != null) P[pi].n else "Jugador", fontWeight = FontWeight.Bold, color = C.fg)
                Small("Pick " + (picks.size - i) + " · " + admName(x["u"]?.toString()))
            }
            if (i < last.size - 1) Hr()
        }
    }
}

// ---------- acciones de mercado ----------
fun unlist(id: Int) { S.listings = S.listings.filter { !(it.id == id && it.seller == "Tú") }.toMutableList(); toast("Retirado del mercado"); render() }
fun withdraw(id: Int) { S.bids.remove(id); Cloud.saveBids(); toast("Puja retirada"); render() }
private fun dealSet(did: String, st: String, ok: String, bad: String) {
    val lid = S.lg.id ?: return
    Cloud.lg(lid).collection("deals").document(did).update("status", st).addOnSuccessListener { toast(ok) }.addOnFailureListener { e -> toast(bad + fbErr(e)) }
}
private fun dealAccept(x: Map<String, Any?>) {
    val lid = S.lg.id ?: return
    val id = pidOf(x["a"]); if (id == null || !S.squad.contains(id)) { toast("Ese jugador ya no es tuyo"); return }
    val amount = numD(x["amount"])
    Ui.confirm("¿Aceptar este trato por " + P[id].n + (if (amount != 0.0) " (" + fmt(amount) + ")" else "") + "?\nSe completa al momento y no se puede deshacer.") {
        Cloud.lg(lid).collection("deals").document(x["id"].toString()).update("status", "accepted")
            .addOnSuccessListener { toast("Oferta aceptada. Completando el traspaso…"); Cloud.callDeals() }
            .addOnFailureListener { e -> toast("No se pudo aceptar: " + fbErr(e)) }
    }
}
private fun cpuReject(did: String) = dealSet(did, "rejected", "Oferta rechazada. La liga volverá a ofertar al cierre del mercado.", "No se pudo rechazar: ")
private fun cpuAccept(x: Map<String, Any?>) {
    val lid = S.lg.id ?: return; val u = S.user ?: return
    if (x["status"] != "pending") return
    val id = pidOf(x["a"]); if (id == null || !S.squad.contains(id)) { toast("Ese jugador ya no está en tu plantilla"); return }
    if (S.squad.size <= 11) { toast("Necesitas al menos 11 jugadores: no puedes vender más."); return }
    val v = r2(numD(x["amount"])); val name = P[id].n; val a = P[id].a
    Cloud.lg(lid).collection("deals").document(x["id"].toString()).update("status", "accepted")
    removeFromSquad(id); S.pm.remove(a.toString()); S.cash = r2(S.cash + v)
    log("Vendes a $name a la liga por " + fmt(v) + "."); newsLocal("fichaje", "Vendes a $name a la liga por " + fmt(v) + ".")
    Cloud.cloudNews("Vendes a $name a la liga por " + fmt(v) + ".", a, u.name + " vende a " + name + " a la liga por " + fmt(v) + ".", linkedMapOf("f" to u.uid, "t" to null, "p" to jsNum(v), "k" to "liga"))
    toast("Vendido a la liga por " + fmt(v)); render()
}
/** Venta inmediata a la liga: paga la mitad del valor (como en Fantasy); el valor completo, poniéndolo en el mercado. */
fun quickSale(id: Int): Double = Math.round(VAL[id] * 50) / 100.0
private fun sellNow(id: Int) {
    val v = quickSale(id); val u = S.user ?: return
    if (S.squad.size <= 11) { toast("Necesitas al menos 11 jugadores: no puedes vender más."); return }
    Ui.confirm("¿Vender a " + P[id].n + " a la liga por " + fmt(v) + "?\nNo se puede deshacer.") {
        if (!S.squad.contains(id)) return@confirm
        val a = P[id].a
        removeFromSquad(id); S.cash = fix2(S.cash + v)
        log("Vendes a " + P[id].n + " a la liga por " + fmt(v) + "."); newsLocal("fichaje", "Vendes a " + P[id].n + " a la liga por " + fmt(v) + ".")
        Cloud.cloudNews("Vendes a " + P[id].n + " a la liga por " + fmt(v) + ".", a, u.name + " vende a " + P[id].n + " a la liga por " + fmt(v) + ".", linkedMapOf("f" to u.uid, "t" to null, "p" to jsNum(v), "k" to "liga"))
        favPing(id, "sold"); Ui.close(); toast("Vendido por " + fmt(v)); render()
    }
}

// ---------- hojas ----------
@Composable
private fun MoneyIn(label: String, v: String, onV: (String) -> Unit) { UiState.ver; FieldLabel(label); Inp(v, onV, kb = KeyboardType.Decimal) }

fun sheetBid(id: Int) {
    val l = S.listings.firstOrNull { it.id == id } ?: return
    Ui.open {
        val comp = l.seller == "Ordenador"; val min = if (comp) VAL[id] else (l.ask ?: VAL[id]); val cur = S.bids[id] ?: min
        var v by remember { mutableStateOf(eur(cur)) }; var err by remember { mutableStateOf("") }
        SheetTitle("Pujar por " + P[id].n)
        Small(if (comp) "Puja a ciegas: gana la más alta al cierre del mercado." else "Jugador de " + l.seller + ". Precio mínimo " + fmt(l.ask ?: 0.0) + ". Al cierre del mercado tu puja le llega como oferta y solo se hace el traspaso si el dueño la acepta.", modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        Kv("Valor de mercado", fmt(VAL[id])); Kv("Tu saldo", fmt(S.cash)); Kv("Disponible para pujar", fmt(maxOf(0.0, availCash(id))))
        if (debtPct() > 0) Small("Puedes endeudarte hasta el " + num(debtPct()) + " % del valor de tu equipo (" + fmt(debtLimit()) + ").", modifier = Modifier.padding(top = 4.dp))
        MoneyIn("Tu puja, en euros", v) { v = it }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((t, d) in listOf("+500.000" to 0.5, "+1.000.000" to 1.0, "+2.000.000" to 2.0)) QuickAdd(t, Modifier.weight(1f)) { val x = parseE(v).let { if (it.isNaN()) 0.0 else it }; v = eur(x + d) }
        }
        ErrTxt(err)
        Btn("Confirmar puja", "primary", full = true) {
            val x = parseE(v)
            if (x.isNaN()) { err = "Escribe una cantidad válida, por ejemplo 1.250.000."; return@Btn }
            if (x < min - 0.0001) { err = "La puja mínima es " + fmt(min) + "."; return@Btn }
            val cb = clubBlock(id); if (cb.isNotEmpty()) { err = cb; return@Btn }
            val av = availCash(id); if (x > av + 0.0001) { err = "Te pasas del límite. Disponible para esta puja: " + fmt(maxOf(0.0, av)) + (if (debtPct() > 0) " (incluye el endeudamiento permitido del " + num(debtPct()) + " %)." else "."); return@Btn }
            S.bids[id] = fix2(x); Cloud.saveBids(); Ui.close(); toast("Puja de " + fmt(x) + " enviada por " + shortN(P[id].n)); render()
        }
    }
}

fun sheetSell(id: Int) = Ui.open {
    val v0 = VAL[id]
    var v by remember { mutableStateOf(eur(v0 * 1.05)) }; var err by remember { mutableStateOf("") }
    SheetTitle("Vender a " + P[id].n)
    Small("Si lo vendes ya, la liga paga la mitad de su valor de mercado. Para cobrar el valor completo, ponlo en el mercado: pujan tus rivales y, si nadie lo compra, la liga te hace una oferta al cierre.", modifier = Modifier.padding(top = 4.dp))
    Btn("Vender a la liga ya por " + fmt(quickSale(id)), "primary", full = true) { sellNow(id) }
    MoneyIn("O ponlo en el mercado con precio mínimo, en euros (máximo " + fmt(askCapOf(id)) + ")", v) { v = it }
    ErrTxt(err)
    Btn("Poner en el mercado", full = true) {
        val x = parseE(v)
        if (x.isNaN() || x < 0.16) { err = "El precio mínimo es " + fmt(0.16) + "."; return@Btn }
        if (x > askCapOf(id) + 1e-9) { err = "El precio máximo para " + P[id].n + " es " + fmt(askCapOf(id)) + " (el 125 % de su valor de mercado)."; return@Btn }
        S.listings.add(0, Listing(id, "Tú", null, fix2(x))); favPing(id, "listed"); Ui.close() // te quedas donde estabas (p. ej. en tu plantilla), como en la web
        toast(P[id].n + " está en el mercado desde " + fmt(x) + ". Lo ves en Mercado."); render()
    }
}

fun sheetOwnAct(id: Int) {
    if (loanIn(id) != null) { toast("Está cedido: no puedes venderlo ni tocar su cláusula hasta que termine la cesión"); return }
    Ui.open {
        val pu = protIn(S.pm, id); val cl = rb("clause"); val left = leftTxt(pu)
        val canShield = cl && left.isEmpty() && shUsed() < SHIELD_WEEK
        val inO = inOffers().count { pidOf(it["a"]) == id }
        SHead(id)
        Gap(8)
        Kv("Valor de mercado", fmt(VAL[id]))
        if (cl) { Kv("Cláusula", fmt(clauseIn(S.pm, id))); Kv("Protección", left.ifEmpty { "ninguna" }) }
        if (inO > 0) Text("Tienes " + inO + " oferta" + (if (inO > 1) "s" else "") + " por este jugador. Míralas en Mercado → Ofertas.", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.fg, modifier = Modifier.padding(top = 10.dp))
        Btn("Vender a la liga ya por " + fmt(quickSale(id)), "primary", full = true) { sellNow(id) }
        Small("Venta inmediata: la liga paga la mitad de su valor. Para cobrar el valor completo, ponlo en el mercado y espera su oferta.", modifier = Modifier.padding(top = 6.dp))
        Btn("Poner en el mercado", full = true) { sheetSell(id) }
        if (cl) {
            Btn("Subir cláusula", full = true) { sheetRaise(id) }
            Btn("Blindar 48 horas", full = true, enabled = canShield) { shield(id) }
            Small(if (left.isNotEmpty()) "Ya está protegido. " + shTxt() else shTxt(), modifier = Modifier.padding(top = 4.dp, start = 2.dp))
        }
    }
}
private fun shield(id: Int) {
    val a = P[id].a.toString()
    if (!rb("clause")) return
    if (protIn(S.pm, id) > now()) { toast("Ya está protegido"); return }
    if (shUsed() >= SHIELD_WEEK) { toast("Ya has usado tus $SHIELD_WEEK blindajes de esta semana"); return }
    Ui.confirm("¿Blindar a " + P[id].n + " durante 48 horas?\n" + shTxt()) {
        val e = LinkedHashMap(mapOf0(S.pm[a])); e["s"] = now() + SHIELD_MS; S.pm[a] = e; S.shAt = now()
        log("Blindas a " + P[id].n + " durante 48 horas."); Ui.close(); toast(shortN(P[id].n) + " blindado 48 horas"); render()
    }
}

fun sheetRaise(id: Int) = Ui.open {
    val cur = clauseIn(S.pm, id)
    var v by remember { mutableStateOf("1.000.000") }; var err by remember { mutableStateOf("") }
    SheetTitle("Subir cláusula de " + P[id].n)
    Small((if (rb("clauseDouble")) "Pagas el aumento ahora y la cláusula sube el doble: si pagas 1.000.000 €, sube 2.000.000 €." else "Pagas el aumento ahora y la cláusula sube lo mismo.") + " Así es más caro clausularte al jugador.", modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
    Kv("Cláusula actual", fmt(cur)); Kv("Tu saldo", fmt(S.cash))
    MoneyIn("Aumento, en euros", v) { v = it }
    ErrTxt(err)
    Btn("Pagar y subir cláusula", "primary", full = true) {
        var x = parseE(v)
        if (x.isNaN() || x < 0.1) { err = "El aumento mínimo es " + fmt(0.1) + "."; return@Btn }
        if (x > S.cash) { err = "No tienes saldo suficiente."; return@Btn }
        x = r2(x); val inc = if (rb("clauseDouble")) r2(x * 2) else x
        Ui.confirm("¿Subir la cláusula de " + P[id].n + "?\nPagas " + fmt(x) + " ahora y la cláusula pasa de " + fmt(cur) + " a " + fmt(cur + inc) + ".\nNo se puede deshacer.") {
            val a = P[id].a.toString(); val e = LinkedHashMap(mapOf0(S.pm[a])); e["c"] = jsNum(r2(cur + inc)); S.pm[a] = e
            S.cash = r2(S.cash - x); log("Subes la cláusula de " + P[id].n + " a " + fmt(cur + inc) + ".")
            Cloud.cloudNews("Has subido la cláusula de " + P[id].n + " de " + fmt(cur) + " a " + fmt(cur + inc) + ".", P[id].a, null)
            Ui.close(); toast("Cláusula de " + shortN(P[id].n) + ": " + fmt(cur + inc)); render()
        }
    }
}

private fun sendDeal(type: String, id: Int, amount: Double, extra: Map<String, Any?> = emptyMap()) {
    val m = ownerRv(id); val u = S.user ?: return; val lid = S.lg.id ?: return
    if (m == null) { toast("Ese jugador ya no es de ningún mánager"); return }
    val dup = myDeals().any { it["buyer"] == u.uid && numL(it["a"]) == P[id].a }
    if (dup) { toast("Ya tienes un trato pendiente por este jugador"); return }
    val d = linkedMapOf<String, Any?>("type" to type, "buyer" to u.uid, "buyerName" to u.name, "seller" to m.uid, "sellerName" to m.n, "a" to P[id].a, "amount" to jsNum(r2(amount)), "status" to "pending", "ts" to now())
    d.putAll(extra)
    Cloud.lg(lid).collection("deals").document().set(d).addOnSuccessListener {
        Ui.close()
        toast(if (type == "clause") "Clausulazo enviado…" else (if (type == "swap") "Intercambio propuesto a " else if (type == "loan") "Cesión pedida a " else "Oferta enviada a ") + m.n + ". Caduca en " + ttlDays() + " días.")
        if (type == "clause") Cloud.callDeals()
    }.addOnFailureListener { e -> toast("No se pudo enviar: " + fbErr(e)) }
}

fun sheetOffer(id: Int) {
    val m = ownerRv(id) ?: run { toast("Ese jugador ya no es de ningún mánager"); return }
    Ui.open {
        var v by remember { mutableStateOf(eur(r2(VAL[id] * 1.1))) }; var err by remember { mutableStateOf("") }
        SHead(id); Small("Jugador de " + m.n)
        Small("Si " + m.n + " la acepta, el traspaso se completa al momento y el jugador queda protegido 14 días. La oferta caduca en 48 horas.", modifier = Modifier.padding(vertical = 8.dp))
        Kv("Valor de mercado", fmt(VAL[id])); Kv("Tu saldo", fmt(S.cash))
        MoneyIn("Tu oferta, en euros", v) { v = it }
        ErrTxt(err)
        Btn("Enviar oferta", "primary", full = true) {
            val x = parseE(v)
            if (x.isNaN() || x <= 0) { err = "Escribe un importe válido."; return@Btn }
            if (x > S.cash) { err = "No tienes saldo suficiente."; return@Btn }
            val cb = clubBlock(id); if (cb.isNotEmpty()) { err = cb; return@Btn }
            sendDeal("offer", id, x)
        }
    }
}

fun sheetSwap(id: Int) {
    val m = ownerRv(id) ?: run { toast("Ese jugador ya no es de ningún mánager"); return }
    Ui.open {
        val ord = listOf("POR", "DEF", "MED", "DEL", "ENT")
        val mine = S.squad.sortedWith(compareBy<Int> { ord.indexOf(P[it].p) }.thenByDescending { P[it].pts })
        var give by remember { mutableStateOf(mine.firstOrNull()?.toString() ?: "") }
        var v by remember { mutableStateOf("0") }; var err by remember { mutableStateOf("") }
        SHead(id); Small("Jugador de " + m.n)
        Small("Ofreces uno de tus jugadores y, si quieres, dinero. Si " + m.n + " acepta, el cambio se hace al momento y los dos quedan protegidos " + num(rn("lockDays")) + " días. Caduca en " + ttlDays() + " días.", modifier = Modifier.padding(vertical = 8.dp))
        Kv("Valor de " + shortN(P[id].n), fmt(VAL[id])); Kv("Tu saldo", fmt(S.cash))
        FieldLabel("Tu jugador")
        Pick(mine.map { it.toString() to (P[it].n + " · " + lab(P[it].p) + " · " + fmt(VAL[it])) }, give) { give = it }
        MoneyIn("Dinero que añades, en euros (0 si no)", v) { v = it }
        ErrTxt(err)
        Btn("Proponer intercambio", "primary", full = true) {
            val g = give.toIntOrNull(); val x = parseE(v.ifEmpty { "0" })
            if (g == null || g >= P.size || !S.squad.contains(g)) { err = "Elige uno de tus jugadores."; return@Btn }
            if (x.isNaN() || x < 0) { err = "El dinero tiene que ser 0 o más."; return@Btn }
            if (x > S.cash) { err = "No tienes saldo suficiente."; return@Btn }
            if (clubBlock(id).isNotEmpty() && P[g].t != P[id].t) { err = clubBlock(id); return@Btn }
            sendDeal("swap", id, x, mapOf("give" to P[g].a))
        }
    }
}

fun sheetLoan(id: Int) {
    val m = ownerRv(id) ?: run { toast("Ese jugador ya no es de ningún mánager"); return }
    Ui.open {
        var days by remember { mutableStateOf("14") }
        var v by remember { mutableStateOf(eur(r2(maxOf(0.1, VAL[id] * 0.1)))) }; var err by remember { mutableStateOf("") }
        SHead(id); Small("Jugador de " + m.n)
        Small("Pides al jugador prestado: durante la cesión puntúa en tu equipo y no se puede vender ni clausular. Al terminar vuelve con " + m.n + ". Si acepta, se hace al momento y pagas la cantidad que propongas.", modifier = Modifier.padding(vertical = 8.dp))
        Kv("Valor de mercado", fmt(VAL[id])); Kv("Tu saldo", fmt(S.cash))
        FieldLabel("Duración")
        Pick(listOf("7" to "1 semana", "14" to "2 semanas", "21" to "3 semanas", "28" to "4 semanas"), days) { days = it }
        MoneyIn("Lo que pagas por la cesión, en euros", v) { v = it }
        ErrTxt(err)
        Btn("Pedir cesión", "primary", full = true) {
            val x = parseE(v.ifEmpty { "0" })
            if (x.isNaN() || x < 0) { err = "Escribe un importe válido (0 o más)."; return@Btn }
            if (x > S.cash) { err = "No tienes saldo suficiente."; return@Btn }
            if (S.squad.size >= 26) { err = "Tu plantilla está completa (26)."; return@Btn }
            val cb = clubBlock(id); if (cb.isNotEmpty()) { err = cb; return@Btn }
            sendDeal("loan", id, x, mapOf("days" to days.toLong()))
        }
    }
}

fun sheetClause(id: Int) {
    val m = ownerRv(id) ?: run { toast("Ese jugador ya no es de ningún mánager"); return }
    Ui.open {
        val pu = protIn(m.pm, id); val cl = clauseIn(m.pm, id); val left = if (pu > now()) leftTxt(pu) else ""
        val cg = if (S.user != null) clauseGate(m.uid) else ""
        val okc = rb("clause") && left.isEmpty() && S.cash >= cl && S.squad.size < 26 && cg.isEmpty()
        SHead(id); Small("Jugador de " + m.n)
        Gap(6)
        Kv("Cláusula", fmt(cl)); Kv("Tu saldo", fmt(S.cash), if (S.cash < cl) C.bad else C.fg); Kv("Protección", left.ifEmpty { "ninguna" })
        Small("Pagas la cláusula y el jugador pasa a tu plantilla sin que " + m.n + " pueda impedirlo. Se ejecuta al momento y el jugador queda protegido 14 días.", modifier = Modifier.padding(vertical = 8.dp))
        ErrTxt(cg)
        ErrTxt(if (left.isNotEmpty()) "Está protegido: no se puede clausular todavía." else if (S.cash < cl) "No tienes saldo suficiente." else if (S.squad.size >= 26) "Tu plantilla está completa (26)." else "")
        Btn("Pagar cláusula de " + fmt(cl), "primary", full = true, enabled = okc) { doClause(id) }
    }
}
private fun doClause(id: Int) {
    val m = ownerRv(id) ?: return
    val cl = clauseIn(m.pm, id)
    if (!rb("clause") || protIn(m.pm, id) > now() || S.cash < cl || S.squad.size >= 26) return
    val cb = clubBlock(id); if (cb.isNotEmpty()) { toast(cb); return }
    val cg = clauseGate(m.uid); if (cg.isNotEmpty()) { toast(cg); return }
    Ui.confirm("¿Pagar la cláusula de " + P[id].n + "?\nCuesta " + fmt(cl) + " y el jugador pasa a tu plantilla. No se puede deshacer.") { sendDeal("clause", id, cl) }
}

// ---------- administrador: lesiones y sanciones ----------
private fun sheetInj(id: Int) = Ui.open {
    var n by remember { mutableStateOf("Lesión") }
    SheetTitle("Marcar como lesionado"); Small(P[id].n)
    FieldLabel("Motivo de la lesión (opcional)"); Inp(n, { n = it }, max = 60)
    Btn("Marcar como lesionado", "primary", full = true) {
        val m = LinkedHashMap(mapOf0(S.rules["inj"])); m[P[id].a.toString()] = linkedMapOf("s" to "Out", "n" to n.ifEmpty { "Lesión" }.take(60)); S.rules["inj"] = m
        Cloud.rulesChanged(); Ui.close(); render(); toast(shortN(P[id].n) + " marcado como lesionado")
    }
}
private fun sheetSus(id: Int) = Ui.open {
    var r by remember { mutableStateOf(if (CUR != 0) CUR.toString() else "") }; var n by remember { mutableStateOf("Roja") }; var err by remember { mutableStateOf("") }
    SheetTitle("Marcar como sancionado"); Small(P[id].n)
    FieldLabel("Última jornada que se pierde (número). Ahora estamos en la $CUR"); Inp(r, { r = it }, kb = KeyboardType.Number)
    FieldLabel("Motivo (opcional)"); Inp(n, { n = it }, max = 60)
    ErrTxt(err)
    Btn("Marcar como sancionado", "primary", full = true) {
        val x = r.trim().toIntOrNull(); if (x == null || x < 1 || x > 38) { err = "Escribe un número de jornada entre 1 y 38"; return@Btn }
        val m = LinkedHashMap(mapOf0(S.rules["sus"])); m[P[id].a.toString()] = linkedMapOf("k" to "manual", "r" to x.toLong(), "n" to n.take(60)); S.rules["sus"] = m
        Cloud.rulesChanged(); Ui.close(); render(); toast(shortN(P[id].n) + " marcado como sancionado hasta la jornada " + x)
    }
}
private fun clearRule(k: String, id: Int, msg: String) {
    if (!S.lg.admin) return
    val m = LinkedHashMap(mapOf0(S.rules[k])); m.remove(P[id].a.toString()); S.rules[k] = m
    Cloud.rulesChanged(); Ui.close(); render(); toast(shortN(P[id].n) + msg)
}

// ---------- ficha del jugador ----------
private val RSTATS = HashMap<Int, Map<String, Any?>>()
suspend fun loadRStats(r: Int): Map<String, Any?>? {
    RSTATS[r]?.let { return it }
    return try {
        val d = Cloud.db.collection("points").document("s$r").get().await()
        if (!d.exists()) null else { val m = mapOf0(d.data?.get("pl")); RSTATS[r] = m; m }
    } catch (e: Exception) { null }
}
private fun arr(x: Any?): IntArray? = (x as? List<*>)?.map { numI(it) }?.toIntArray()
private fun addArr(a: IntArray, b: IntArray): IntArray = IntArray(maxOf(a.size, b.size)) { i -> val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }; if (i == 8 || i == 11 || i == 12) maxOf(x, y) else x + y }

/** Reglas de LaLiga Fantasy (desde la J16): misma cuenta que fantasyRows de scripts/results-lib.mjs y fanRowsOf de la web. st[12] == 3 marca esas filas. */
fun isFanSt(st: IntArray?): Boolean = st != null && st.getOrElse(12) { 0 } == 3
fun fanRowsOf(st: IntArray, pos: String): List<Triple<String, Int?, Int>> {
    fun s(i: Int) = st.getOrElse(i) { 0 }
    fun k(n: Int, e: Int) = Math.floorDiv(n, e)
    val m = s(0); val cg = s(11); val y2 = s(20); val am = maxOf(0, s(5) - y2); val rj = if (s(6) - y2 > 0) 1 else 0
    val goal = when (pos) { "POR", "DEF" -> 6; "MED" -> 5; "DEL" -> 4; else -> 0 }
    val cs = when (pos) { "POR" -> 4; "DEF" -> 3; "MED" -> 2; "DEL" -> 1; else -> 0 }
    val conc = when (pos) { "POR", "DEF" -> -2; "MED", "DEL" -> -1; else -> 0 }
    val lost = when (pos) { "POR", "DEF" -> 8; "MED" -> 10; "DEL" -> 12; else -> 99 }
    return listOf(
        Triple("Minutos jugados", m, if (m > 0) (if (m >= 60) 2 else 1) else 0), Triple("Goles", s(1), s(1) * goal), Triple("Asistencias de gol", s(2), s(2) * 3),
        Triple("Asistencias sin gol", s(13), s(13)), Triple("Balones al área", s(14), k(s(14), 2)), Triple("Penaltis provocados", s(15), s(15) * 2),
        Triple("Penaltis cometidos", s(16), s(16) * -2), Triple("Penaltis parados", s(17), s(17) * 5), Triple("Paradas", s(18), if (pos == "POR") k(s(18), 2) else 0),
        Triple("Despejes", s(19), k(s(19), 3)), Triple("Penaltis fallados", s(4), s(4) * -2), Triple("Goles en propia puerta", s(7), s(7) * -2),
        Triple("Goles en contra", cg, if (m >= 60 && cg == 0) cs else k(cg, 2) * conc), Triple("Tarjetas amarillas", am, -am), Triple("Segundas amarillas", y2, -y2),
        Triple("Tarjetas rojas", rj, rj * -3), Triple("Tiros a puerta", s(21), k(s(21), 2)), Triple("Regates", s(22), k(s(22), 2)), Triple("Balones recuperados", s(23), k(s(23), 5)),
        Triple("Posesiones perdidas", s(24), -k(s(24), lost)), Triple("Nota del partido (0 a 4)", null, s(25)))
}
fun fanTotOf(st: IntArray, pos: String): Int = fanRowsOf(st, pos).sumOf { it.third }
fun liveStatOf(p: Pl, r: Int): IntArray? {
    val L = LIVE ?: return null; val fx = FIX ?: return null; val lm = mapOf0(L["m"]); if (lm.isEmpty()) return null
    val st = HashMap<String, String>(); fx.matches.forEach { st[it.id] = it.st }
    var acc: IntArray? = null
    for ((id, x0) in lm) {
        val x = mapOf0(x0); if (numI(x["r"]) != r || st[id] == "post") continue
        val a = arr(mapOf0(x["st"])[p.a.toString()]) ?: continue
        acc = if (acc != null) addArr(acc, a) else a.copyOf()
    }
    return acc
}
fun fanPts(p: Pl, r: Int): Int? {
    val b = p.jp[r]; val l = if (r == CUR) p.lv else 0
    val has = b != null || (r == CUR && liveStatOf(p, r) != null)
    return if (has) (b ?: 0) + l else null
}
fun fanRounds(p: Pl): List<Int> { var mx = CUR; for (r in p.jp.keys) if (r > mx) mx = r; return (1..mx).toList() }

private val FanPos = Color(0xFF22C55E); private val FanZero = Color(0xFFF5A524); private val FanNeg = Color(0xFFEF4444)
private fun fanCol(v: Int?): Color? = if (v == null) null else if (v > 0) FanPos else if (v < 0) FanNeg else FanZero

@Composable
private fun FanSection(p: Pl) { UiState.ver;
    var j by remember { mutableIntStateOf(CUR) }
    val R = fanRounds(p)
    val sc = rememberScrollState(); var did by remember { mutableStateOf(false) }
    LaunchedEffect(sc.maxValue) { if (!did && sc.maxValue > 0) { sc.scrollTo(sc.maxValue); did = true } }
    Row(Modifier.fillMaxWidth().horizontalScroll(sc).padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in R) {
            // .rc de la web: fondo teñido según los puntos, barra con degradado, borde dorado con 10 o más
            val v = fanPts(p, r); val sel = r == j; val c = fanCol(v); val sh = RoundedCornerShape(16.dp)
            val top = v != null && v >= 10
            val tint = when { v == null -> null; v > 0 -> Color(0x3D19E38A); v < 0 -> Color(0x42FF5470); else -> Color(0x33FFB224) }
            val ring = when { sel -> null; top -> Color(0xFFFFD23F); c != null -> c.copy(alpha = if (v!! < 0) .6f else if (v > 0) .55f else .5f); else -> C.line }
            Column(Modifier.size(64.dp, 106.dp)
                .drawBehind {
                    if (sel) { for (i in 1..5) drawRoundRect(Color.Black.copy(alpha = .06f), Offset(-i * 1.5f, 4.dp.toPx() + i), androidx.compose.ui.geometry.Size(size.width + i * 3f, size.height), androidx.compose.ui.geometry.CornerRadius(16.dp.toPx() + i))
                        drawRoundRect(Color(0xE6FFD23F), Offset(-3.dp.toPx(), -3.dp.toPx()), androidx.compose.ui.geometry.Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(19.dp.toPx())) }
                    else if (top) for (i in 1..5) drawRoundRect(Color(0xFFFFD23F).copy(alpha = .08f), Offset(-i * 2f, -i * 2f), androidx.compose.ui.geometry.Size(size.width + i * 4f, size.height + i * 4f), androidx.compose.ui.geometry.CornerRadius(16.dp.toPx() + i * 2))
                }
                .clip(sh).background(if (sel) Color.White else C.surface2)
                .let { if (!sel && tint != null) it.background(Brush.verticalGradient(0f to Color.Transparent, .35f to Color.Transparent, 1f to tint)) else it }
                .let { if (ring != null) it.border(if (v == null) 1.5.dp else 2.dp, ring, sh) else it }
                .clickable { j = r }.padding(top = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("J$r", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (sel) Color(0xFF0B1236) else C.muted)
                    if (r == CUR && liveOn()) Box(Modifier.padding(start = 3.dp).size(7.dp).clip(CircleShape).background(Color(0xFFFF4D4F)))
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(v?.toString() ?: "–", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 30.sp, lineHeight = 30.sp, color = if (sel) Color(0xFF0B1236) else if (top) Color(0xFFFFE27A) else C.fg)
                    val h = if (v == null) 4 else (4 + maxOf(v, 0) * 1.7).let { Math.round(it).toInt() }.coerceIn(4, 38)
                    val bar = when { v == null -> Brush.verticalGradient(listOf(C.muted.copy(alpha = .5f), C.muted.copy(alpha = .5f))); v > 0 -> Brush.verticalGradient(listOf(Color(0xFF7DFFC4), Color(0xFF19E38A))); v < 0 -> Brush.verticalGradient(listOf(Color(0xFFFF9AAE), Color(0xFFFF5470))); else -> Brush.verticalGradient(listOf(Color(0xFFFFD98A), Color(0xFFFFB224))) }
                    Box(Modifier.fillMaxWidth().height(h.dp).background(bar))
                }
            }
        }
    }
    Text("Jornada $j", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = C.fg, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
    FIX?.matches?.firstOrNull { it.r == j && (it.h == p.t || it.a == p.t) }?.let { m ->
        val sc2 = if (m.st == "pre") " vs " else " " + (numL(m.hs) ?: 0) + "–" + (numL(m.aS) ?: 0) + " "
        Row(Modifier.padding(bottom = 6.dp)) {
            Text((m.h ?: "") , fontWeight = FontWeight.Bold, color = C.fg, fontSize = 13.sp); Text(sc2, color = C.muted, fontSize = 13.sp); Text(m.a ?: "", fontWeight = FontWeight.Bold, color = C.fg, fontSize = 13.sp)
            if (m.st == "in") Text(" · EN DIRECTO", color = Color(0xFFFF4D4F), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            else if (m.st == "pre") Text(" · todavía sin jugar", color = C.muted, fontSize = 13.sp)
        }
    }
    val res by produceState<Pair<Boolean, IntArray?>>(Pair(false, null), j) {
        val all = loadRStats(j)
        val base = all?.let { arr(it[p.a.toString()]) }; val live = if (j == CUR) liveStatOf(p, j) else null
        value = Pair(true, if (base != null && live != null) addArr(base, live) else base ?: live)
    }
    if (!res.first) { Small("Cargando…", modifier = Modifier.padding(vertical = 8.dp)); return }
    // reglas de Fantasy: sin minutos no puntúa (aunque viera tarjeta en el banquillo), igual que la web
    val st = res.second?.takeUnless { isFanSt(it) && it.getOrElse(0) { 0 } <= 0 && fanPts(p, j) == null }
    var tot: Int? = null; var adj = 0
    val pos = p.p; val g = when (pos) { "POR", "DEF" -> 6; "MED" -> 5; "DEL" -> 4; else -> 0 }
    if (isFanSt(st)) tot = fanTotOf(st!!, pos)
    else if (st != null) { val min = st.getOrElse(0) { 0 }; tot = (if (min > 60) 2 else 0) + st.getOrElse(1) { 0 } * g + st.getOrElse(2) { 0 } * 3 + (if (st.getOrElse(8) { 0 } != 0 && min > 60 && (pos == "POR" || pos == "DEF")) 4 else 0) + st.getOrElse(3) { 0 } * 3 - st.getOrElse(4) { 0 } * 2 - st.getOrElse(5) { 0 } - st.getOrElse(6) { 0 } * 3 - st.getOrElse(7) { 0 } * 2 + (if (st.size > 9) st.getOrElse(9) { 0 } + st.getOrElse(10) { 0 } else 0); val real = fanPts(p, j); if (real != null) { adj = real - tot!!; tot = real } }
    else if (fanPts(p, j) != null) tot = fanPts(p, j)
    if (st == null) Small(if (fanPts(p, j) != null) "Desglose no disponible para esta jornada." else "No ha jugado esta jornada.", modifier = Modifier.padding(bottom = 8.dp))
    Breakdown(p, st, adj)
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFFF4D4F), Color(0xFFFF7A45)))).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Total jornada $j", color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.weight(1f))
        Text(tot?.toString() ?: "–", color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
    }
}
@Composable
private fun Breakdown(p: Pl, st: IntArray?, adj: Int = 0) { UiState.ver;
    val pos = p.p; val g = when (pos) { "POR", "DEF" -> 6; "MED" -> 5; "DEL" -> 4; else -> 0 }
    fun s(i: Int) = st?.getOrElse(i) { 0 } ?: 0
    val min = s(0); val cs = st != null && s(8) != 0 && min > 60 && (pos == "POR" || pos == "DEF")
    val rows = ArrayList<Triple<String, Int?, Int?>>()
    if (isFanSt(st)) rows.addAll(fanRowsOf(st!!, pos).map { Triple(it.first, it.second, it.third as Int?) }) else {
    rows.add(Triple("Minutos jugados", st?.let { min }, st?.let { if (min > 60) 2 else 0 }))
    rows.add(Triple("Goles", st?.let { s(1) }, st?.let { s(1) * g }))
    rows.add(Triple("Asistencias de gol", st?.let { s(2) }, st?.let { s(2) * 3 }))
    rows.add(Triple("Portería a cero", st?.let { if (cs) 1 else 0 }, st?.let { if (cs) 4 else 0 }))
    rows.add(Triple("Penaltis marcados", st?.let { s(3) }, st?.let { s(3) * 3 }))
    rows.add(Triple("Penaltis fallados", st?.let { s(4) }, st?.let { s(4) * -2 }))
    rows.add(Triple("Tarjetas amarillas", st?.let { s(5) }, st?.let { -s(5) }))
    rows.add(Triple("Tarjetas rojas", st?.let { s(6) }, st?.let { s(6) * -3 }))
    rows.add(Triple("Goles en propia puerta", st?.let { s(7) }, st?.let { s(7) * -2 }))
    if (st != null && st.size > 9) { rows.add(Triple("Goles en contra del equipo", s(11), s(9))); rows.add(Triple("Puntos Helios", s(10), s(10))) }
    if (st != null && adj != 0) rows.add(Triple("Ajuste por la posición que tenía esa jornada", null, adj))
    }
    val fan = isFanSt(st)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surface2)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text("CANTIDAD", fontSize = 12.sp, color = C.muted, letterSpacing = 0.6.sp, textAlign = TextAlign.Center, modifier = Modifier.width(70.dp))
            Text("ESTADÍSTICA", fontSize = 12.sp, color = C.muted, letterSpacing = 0.6.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("PUNTOS", fontSize = 12.sp, color = C.muted, letterSpacing = 0.6.sp, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
        }
        for ((n, q, pt) in rows) {
            Hr()
            Row(Modifier.fillMaxWidth().alpha(if ((q != null && q != 0) || ((fan || q == null) && pt != null && pt != 0)) 1f else 0.55f).padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(q?.toString() ?: if (fan) "" else "–", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.fg, textAlign = TextAlign.Center, modifier = Modifier.width(70.dp))
                Text(n, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.fg, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text(if (pt == null) "–" else (if (pt > 0) "+" else "") + pt, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = fanCol(pt) ?: C.muted, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
            }
        }
    }
}

/** Cara de atrás de la carta del jugador (.pcbk en la web): mejor jornada y las tres últimas. */
@Composable
private fun CardBack(J: List<JRow>, best: JRow?, tc: Color?) {
    val sh = RoundedCornerShape(18.dp)
    var m = Modifier.size(104.dp, 124.dp).clip(sh).background(Brush.linearGradient(listOf(Color(0xFF25306A), Color(0xFF0A1033)), start = Offset(0f, 0f), end = Offset.Infinite))
    m = if (tc == null) m.border(2.5.dp, Color.White.copy(alpha = 0.85f), sh)
        else m.drawBehind { val gh = 40.dp.toPx(); drawRect(Brush.verticalGradient(listOf(Color.Transparent, tc.copy(alpha = 0.55f)), startY = size.height - gh, endY = size.height), topLeft = Offset(0f, size.height - gh)) }
    Column(m, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val lab = tc ?: Color(0xFFFFD23F)
        if (best == null) { Text("SIN\nJORNADAS", color = lab, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, letterSpacing = 1.3.sp, textAlign = TextAlign.Center); return@Column }
        Text("MEJOR", color = lab, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, lineHeight = 9.sp, letterSpacing = 1.3.sp)
        Text(best.pts.toString(), color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 34.sp, lineHeight = 34.sp, modifier = Modifier.padding(top = 3.dp, bottom = 1.dp))
        Text("J" + best.j, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 12.sp)
        Text("ÚLTIMAS", color = lab, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, lineHeight = 9.sp, letterSpacing = 1.3.sp, modifier = Modifier.padding(top = 8.dp))
        Text(J.takeLast(3).joinToString(" · ") { it.pts.toString() }, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

fun sheetPlayer(id: Int, ctx: Pair<String, Int>? = null, ro: Boolean = false) {
    if (id >= P.size) return
    Ui.open { PlayerSheet(id, ctx, ro) }
}

@Composable
private fun PlayerSheet(id: Int, ctx: Pair<String, Int>?, ro: Boolean) {
    UiState.ver
    val p = P[id]; val mine = S.squad.contains(id); val l = S.listings.firstOrNull { it.id == id }; val c = dayChg(id)
    val J = realJornadas(p); val tot = J.sumOf { it.pts }; val avg = if (J.isNotEmpty()) tot.toDouble() / J.size else 0.0
    val best = J.maxByOrNull { it.pts }
    val pfc = (favCol(p.t) ?: listOf("#4A5AA8", "#1B2A6B")).map { cssColor(it) }
    val sh = RoundedCornerShape(24.dp)
    // cabecera (.pcard)
    Box(Modifier.fillMaxWidth().padding(bottom = 14.dp).shadow(14.dp, sh).clip(sh)
        .background(Brush.linearGradient(listOf(lerpC(pfc[1], Color(0xFF0A1033), 0.62f), Color(0xFF0A1033))))
        .background(Brush.radialGradient(listOf(pfc[0].copy(alpha = 0.62f), Color.Transparent), center = Offset(0f, 0f), radius = 600f))
        .border(1.dp, Color.White.copy(alpha = 0.16f), sh)) {
        Box(Modifier.align(Alignment.CenterEnd).offset(x = 20.dp).rotate(-8f).alpha(0.14f)) { Crest(p.t, 170.dp) }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // foto con marco metálico y etiqueta de categoría (.pc-l en la web); sin categoría, aro blanco
            val ptr = tierOf(id)
            // carta girable: al pulsar la foto se da la vuelta y enseña el resumen de la temporada (igual que .pc-l.fl en la web)
            var fl by remember(id) { mutableStateOf(false) }
            val rot by animateFloatAsState(if (fl) 180f else 0f, if (Fx.on) tween(550, easing = CubicBezierEasing(.3f, .7f, .3f, 1.15f)) else snap(), label = "flip")
            val tiered = tierFrame(ptr) != null
            Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { fl = !fl }, contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.then(if (tiered) Modifier.tierFrameBehind(ptr, 4.dp, 21.dp, .45f) else Modifier)
                    .graphicsLayer { rotationY = rot; cameraDistance = 12f * density }) {
                    if (rot <= 90f) {
                        if (!tiered) Ph(id, "mk", Modifier.border(2.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp)))
                        else Ph(id, "mk", pc = true)
                    } else Box(Modifier.graphicsLayer { rotationY = 180f }) { CardBack(J, best, if (tiered) tierCol[ptr] else null) }
                }
                if (tiered) TierPill(ptr, big = true, modifier = Modifier.offset(y = 11.dp))
                Text("↻", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-7).dp).shadow(4.dp, CircleShape).size(22.dp).clip(CircleShape)
                        .background(Color(0xFF0A1033)).border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape).wrapContentHeight(Alignment.CenterVertically))
            }
            Column(Modifier.weight(1f).padding(end = 26.dp)) {
                PosChip(p.p)
                Text(p.n.uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 28.sp, lineHeight = 29.sp, color = Color.White, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Crest(p.t, 18.dp); Text(TEAMN[p.t] ?: p.t, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
                val at = availTxt(id)
                if (at.isNotEmpty()) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) { AvailBadge(id); Text(" $at", color = Color.White, fontSize = 13.sp) }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((ix, vk) in listOf(fmt(VAL[id]) to "Valor", (if (J.isNotEmpty()) tot.toString() else "–") to "Puntos", (if (J.isNotEmpty()) num(avg, 1) else "–") to "Media").withIndex()) {
                        val (v, k) = vk
                        // como la rejilla de la web: la columna del valor crece para que la cifra quepa entera
                        Column((if (ix == 0) Modifier.widthIn(min = 60.dp) else Modifier.weight(1f)).clip(RoundedCornerShape(12.dp)).background(Color(0x66050926)).padding(vertical = 7.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            // valores largos (15.910.000 €) un punto más pequeños, y "Puntos"/"Media" nunca partidos en dos líneas
                            Text(v, color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = if (v.length > 11) 13.sp else 15.sp, maxLines = 1, softWrap = false)
                            Text(k, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(12.dp)) { FavBtn(id) }
    }
    // datos
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.weight(1f)) { Kv("Hoy", pct(c), if (c >= 0) C.good else C.bad); Kv("Jornadas", J.size.toString()) }
        Column(Modifier.weight(1f)) { Kv("Mejor jornada", if (best != null) best.pts.toString() + " (J" + best.j + ")" else "–") }
    }
    if (mine && REAL && S.user != null && S.lg.id != null && !ro) MfBtn(id)
    val hs = HIST.getOrNull(id)
    if (hs != null && hs.isNotEmpty() && hs.max() != hs.min()) { H3("Valor de mercado, 15 días"); Spark(hs) }
    val fan = REAL && p.p != "ENT" && CUR != 0
    if (fan) { Gap(8); FanSection(p) }
    else if (J.isNotEmpty()) {
        H3("Puntos por jornada")
        val mx = maxOf(1, J.maxOf { it.pts })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            for (m in J) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(32.dp)) {
                Text(m.pts.toString(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = C.fg)
                Box(Modifier.width(18.dp).height(maxOf(3, Math.round(m.pts.toDouble() / mx * 54).toInt()).dp).clip(RoundedCornerShape(4.dp)).background(C.hot))
                Small("J" + m.j, size = 11.sp)
            }
        }
        H3("Jornada a jornada")
        Panel {
            for (m in J.reversed()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Small("J" + m.j, weight = FontWeight.Bold)
                    val tg = numL(m.tg)?.toString() ?: "–"; val og = numL(m.og)?.toString() ?: "–"
                    Text(if (m.home) p.t + " " + tg + "–" + og + " " + (m.opp ?: "") else (m.opp ?: "") + " " + og + "–" + tg + " " + p.t, color = C.fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(m.pts.toString(), fontWeight = FontWeight.Bold, color = if (m.pts >= 10) C.good else if (m.pts <= 2) C.bad else C.fg)
                }
                Hr()
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp)) { Text("Total temporada", fontWeight = FontWeight.Bold, color = C.fg, modifier = Modifier.weight(1f)); Text(tot.toString(), fontWeight = FontWeight.Bold, color = C.fg) }
        }
    } else { H3("Jornada a jornada"); Panel { Small("Todavía no hay jornadas jugadas.", modifier = Modifier.padding(vertical = 14.dp)) } }
    // acciones
    if (ro) {
        val ow = owners()[p.a]
        Small((if (ow != null) (if (ow == "Tú") "Es un jugador tuyo." else "Jugador de $ow.") else "Jugador libre.") + " Desde el buscador solo se puede consultar.", modifier = Modifier.padding(top = 14.dp))
    } else if (mine) {
        if (ctx != null) Btn("Cambiar jugador en la alineación", "primary", full = true) { sheetPick(ctx.first, ctx.second) }
        if (ctx != null && ctx.first != "POR") Btn("Mover de posición", full = true) { sheetMove(ctx.first, ctx.second) }
        if (ctx != null && rb("cap") && p.p != "ENT") { if (S.cap == id) Btn("Es tu capitán (puntúa doble)", full = true, enabled = false) {} else Btn("Poner de capitán (puntúa doble)", "primary", full = true) { setCap(id) } }
        if (p.p == "ENT" && S.coach != id) Btn("Poner de entrenador", "primary", full = true) { setCoach(id) }
        Btn("Vender", if (ctx != null || p.p == "ENT") "" else "primary", full = true) { if (loanIn(id) != null) toast("Está cedido: no puedes venderlo ni tocar su cláusula hasta que termine la cesión") else sheetSell(id) }
    } else if (l != null && l.seller != "Tú") {
        Btn(if (S.bids[id] != null) "Cambiar puja" else "Pujar", "primary", full = true) { sheetBid(id) }
    } else {
        val ow2 = owners()[p.a]
        Small(if (ow2 != null && ow2 != "Tú") "Es de $ow2." else "No está en el mercado ahora mismo.", modifier = Modifier.padding(top = 14.dp))
        if (ow2 != null && ow2 != "Tú") {
            Btn("Hacer oferta", full = true) { sheetOffer(id) }
            Btn("Proponer intercambio", full = true) { sheetSwap(id) }
            if (rb("clause")) Btn("Pagar cláusula", "primary", full = true) { sheetClause(id) }
        }
    }
    if (S.lg.admin && REAL && p.p != "ENT") {
        val a = p.a.toString()
        val manI = mapOf0(S.rules["inj"])[a] != null; val manS = mapOf0(S.rules["sus"])[a] != null
        if (manS) Btn("Quitar la sanción marcada", full = true) { clearRule("sus", id, " ya no figura como sancionado") } else Btn("Marcar como sancionado (para toda la liga)", full = true) { sheetSus(id) }
        if (manI) Btn("Quitar la lesión marcada", full = true) { clearRule("inj", id, " ya no figura como lesionado") } else Btn("Marcar como lesionado (para toda la liga)", full = true) { sheetInj(id) }
    }
}

/** Botón de subir la puja (+500.000…): en una línea, con la letra deportiva de las pestañas, y se reduce si no cabe (.qb de la web). */
@Composable
private fun RowScope.QuickAdd(t: String, modifier: Modifier, onClick: () -> Unit) { UiState.ver;
    val r = RoundedCornerShape(if (Th.skin == "helios") 14.dp else KT.btn.dp)
    Box(segOff(modifier.heightIn(min = 46.dp).clip(r), r).clickable { onClick() }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        FitText(t, kSize(19f, 19f, 15f), 1) { f, ok ->
            Text(t, color = segFg(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = f.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, onTextLayout = ok)
        }
    }
}
