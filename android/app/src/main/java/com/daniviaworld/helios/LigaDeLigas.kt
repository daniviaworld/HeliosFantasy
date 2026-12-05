package com.daniviaworld.helios

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/* Liga de ligas (viewLL de la web): tu liga compite contra otras ligas.
   Conexiones en lclash/{id} {a, an, b, bn, by, st: pending|on|off, r0}; medias por jornada en lstats/{liga} (las escribe el servidor). */

object LL {
    var llc: List<Map<String, Any?>> = emptyList()
    val lls = HashMap<String, Map<String, Any?>?>()
    private val regs = HashMap<String, ListenerRegistration>()
    private val stats = HashMap<String, ListenerRegistration>()
    private val parts = HashMap<String, Map<String, Map<String, Any?>>>()
    var busy = false; var err = ""; var code = ""

    fun attach(id: String) {
        detach()
        for ((k, f) in listOf("llA" to "a", "llB" to "b")) {
            regs[k] = Cloud.db.collection("lclash").whereEqualTo(f, id).addSnapshotListener { qs, _ ->
                if (qs == null || S.lg.id != id) return@addSnapshotListener
                parts[k] = qs.documents.associate { d -> d.id to ((d.data ?: emptyMap()) + ("id" to d.id)) }
                val m = LinkedHashMap<String, Map<String, Any?>>(); for (p in parts.values) m.putAll(p)
                llc = m.values.toList(); statsFor(id); softRender()
            }
        }
        statsFor(id)
    }
    private fun statsFor(id: String) {
        val want = HashSet<String>(); want.add(id)
        for (c in llc) if (c["st"] == "on") { (c["a"] as? String)?.let { want.add(it) }; (c["b"] as? String)?.let { want.add(it) } }
        for (l in stats.keys.toList()) if (!want.contains(l)) { stats.remove(l)?.remove(); lls.remove(l) }
        for (l in want) if (!stats.containsKey(l)) stats[l] = Cloud.db.collection("lstats").document(l).addSnapshotListener { d, _ ->
            if (S.lg.id != id) return@addSnapshotListener
            lls[l] = if (d != null && d.exists()) d.data else null; softRender()
        }
    }
    fun detach() { for (r in regs.values) r.remove(); regs.clear(); for (r in stats.values) r.remove(); stats.clear(); parts.clear(); llc = emptyList(); lls.clear() }

    fun on() = llc.filter { it["st"] == "on" }
    fun other(c: Map<String, Any?>): String = (if (c["a"] == S.lg.id) c["b"] else c["a"]) as? String ?: ""
    fun r0(c: Map<String, Any?>): Int = numI(c["r0"]).let { if (it == 0) 1 else it }
    fun name(l: String): String {
        (lls[l]?.get("name") as? String)?.takeIf { it.isNotEmpty() }?.let { return it }
        if (l == S.lg.id) return S.lg.name
        val c = llc.firstOrNull { it["a"] == l || it["b"] == l } ?: return "Liga"
        return ((if (c["a"] == l) c["an"] else c["bn"]) as? String)?.takeIf { it.isNotEmpty() } ?: "Liga"
    }
    fun avg(l: String, r: Int): Double? { val a = lls[l]?.get("avg") as? Map<*, *> ?: return null; val v = a[r.toString()] ?: return null; return numD(v) }
    fun live(l: String): Double? {
        val lv = lls[l]?.get("live") as? Map<*, *> ?: return null
        if (numI(lv["r"]) != CUR || roundsDone().contains(CUR)) return null
        return numD(lv["avg"])
    }
    fun f(x: Double?): String = if (x == null) "–" else String.format(java.util.Locale.US, "%.1f", Math.round(x * 10) / 10.0).replace('.', ',')
    /** Primera jornada que aún no ha empezado (desde ahí cuenta una conexión nueva). */
    fun nextR(): Int {
        if (CUR == 0) return 1
        var t: Long? = null; for (m in FIX?.matches ?: emptyList()) if (m.r == CUR && !m.adv && m.d.isNotEmpty()) { if (t == null || m.t < t) t = m.t }
        return if (roundsDone().contains(CUR) || (t != null && t <= now())) CUR + 1 else CUR
    }
    class DRow(val r: Int, val a: Double, val b: Double, val k: Char)
    class Duel(val o: String, val w: Int, val d: Int, val l: Int, val pts: Int, val rows: List<DRow>, val live: Triple<Int, Double, Double>?)
    fun duel(c: Map<String, Any?>): Duel {
        val me = S.lg.id ?: ""; val o = other(c); var w = 0; var d = 0; var l = 0; val rows = ArrayList<DRow>()
        for (r in roundsDone()) {
            if (r < r0(c)) continue; val a = avg(me, r) ?: continue; val b = avg(o, r) ?: continue
            val k = if (Math.round(a * 10) == Math.round(b * 10)) 'd' else if (a > b) 'w' else 'l'
            when (k) { 'w' -> w++; 'd' -> d++; else -> l++ }; rows.add(DRow(r, a, b, k))
        }
        val la = live(me); val lb = live(o)
        return Duel(o, w, d, l, w * 3 + d, rows, if (CUR >= r0(c) && la != null && lb != null) Triple(CUR, la, lb) else null)
    }
    class TRow(val l: String, val n: Int, val tot: Double, val last: Double?, val live: Double?, val mg: Int?)
    class Table(val s0: Int, val rows: List<TRow>, val end: Boolean)
    fun table(): Table? {
        val on = on(); if (on.isEmpty()) return null
        val s0 = on.minOf { r0(it) }; val ids = ArrayList<String>(); ids.add(S.lg.id ?: return null)
        for (c in on) { val o = other(c); if (!ids.contains(o)) ids.add(o) }
        val done = roundsDone()
        val t = ids.map { l ->
            var tot = 0.0; var n = 0; var last: Double? = null
            for (r in done) { if (r < s0) continue; val v = avg(l, r) ?: continue; tot += v; n++; last = v }
            val lv = live(l)?.takeIf { CUR >= s0 }
            TRow(l, n, tot + (lv ?: 0.0), last, lv, lls[l]?.get("n")?.let { numI(it) })
        }.sortedByDescending { it.tot }
        return Table(s0, t, done.contains(38))
    }

    fun req() {
        if (!S.lg.admin || busy) return
        val cd = code.trim().uppercase().replace(Regex("\\s+"), ""); code = cd; err = ""
        fun bad(t: String) { err = t; render() }
        if (cd.isEmpty()) return bad("Escribe el código de la otra liga.")
        if (cd == S.lg.code.uppercase()) return bad("Ese es el código de tu propia liga.")
        busy = true; render()
        Cloud.scope.launch {
            try {
                val c = Cloud.db.collection("codes").document(cd).get().await()
                if (!c.exists()) throw HeliosErr("No existe ninguna liga con ese código.")
                val o = c.getString("leagueId")
                if (o == null || o == S.lg.id) throw HeliosErr("Ese es el código de tu propia liga.")
                if (llc.any { it["st"] != "off" && (it["a"] == o || it["b"] == o) }) throw HeliosErr("Ya tienes un reto o un cruce con esa liga.")
                Cloud.db.collection("lclash").document().set(mapOf("a" to S.lg.id, "an" to S.lg.name, "b" to o, "bn" to "", "by" to S.user!!.uid, "st" to "pending", "at" to now())).await()
                busy = false; err = ""; code = ""; toast("Reto enviado. Falta que la otra liga lo acepte"); render()
            } catch (e: Exception) { busy = false; bad((e as? HeliosErr)?.code ?: fbErr(e)) }
        }
    }
    private fun upd(c: Map<String, Any?>, m: Map<String, Any?>, ok: String) {
        val id = c["id"] as? String ?: return
        Cloud.db.collection("lclash").document(id).update(m).addOnSuccessListener { toast(ok) }.addOnFailureListener { toast(fbErr(it)) }
    }
    fun acc(c: Map<String, Any?>) {
        if (!S.lg.admin) return; val r0 = nextR()
        Ui.confirm("¿Aceptar el reto de «${(c["an"] as? String)?.ifEmpty { null } ?: "la otra liga"}»? Las dos ligas competirán desde la jornada $r0.") {
            upd(c, mapOf("st" to "on", "bn" to S.lg.name, "r0" to r0.toLong(), "acc" to S.user!!.uid, "at2" to now()), "¡Reto aceptado! Empezáis en la jornada $r0")
        }
    }
    fun rej(c: Map<String, Any?>) { if (!S.lg.admin) return; upd(c, mapOf("st" to "off", "end" to S.user!!.uid, "at3" to now()), if (c["a"] == S.lg.id) "Reto cancelado" else "Reto rechazado") }
    fun end(c: Map<String, Any?>) {
        if (!S.lg.admin) return
        Ui.confirm("¿Terminar el cruce con «${name(other(c))}»? Dejará de contar para las dos ligas.") { upd(c, mapOf("st" to "off", "end" to S.user!!.uid, "at3" to now()), "Cruce terminado") }
    }
}

private val LlG1 = Color(0xFF14A37A); private val LlG2 = Color(0xFF0B5A52); private val LlG3 = Color(0xFF062A2E)
private val LlGreen = Color(0xFF12A36B)

/** .llcard de la web: tarjeta verde con las espadas. */
@Composable
fun LlCard() { UiState.ver
    if (!REAL || S.lg.id == null) return
    val T = LL.table(); val inc = LL.llc.count { it["st"] == "pending" && it["b"] == S.lg.id }
    val txt = if (T != null) { val p = T.rows.indexOfFirst { it.l == S.lg.id } + 1; if (T.end) (if (p == 1) "¡Campeones de la Liga de ligas!" else "Temporada terminada · $p.ª de ${T.rows.size}") else "Tu liga va $p.ª de ${T.rows.size} ligas" }
        else if (S.lg.admin) "Reta a otra liga con su código" else "Tu liga aún no compite contra otras"
    val sh = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).shadow(12.dp, sh, ambientColor = Color(0xFF0A8C6E), spotColor = Color(0xFF0A8C6E)).clip(sh).background(LlG3)
        .drawBehind { drawRect(Brush.radialGradient(0f to LlG1, .45f to LlG2, 1f to LlG3, center = Offset(size.width * .85f, 0f), radius = size.width)) }
        .border(1.dp, Color(0xFF2FC79A), sh).clickable { S.vm = null; S.tab = "ll"; LL.err = ""; clIntroGo("ll"); render() }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = .12f)).border(1.dp, Color(0x80AAFFE1), CircleShape), contentAlignment = Alignment.Center) { Text("⚔️", fontSize = 28.sp) }
                if (inc > 0 && S.lg.admin) Text(inc.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).border(2.dp, LlG3, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFF4D6D)).widthIn(min = 20.dp).padding(horizontal = 6.dp, vertical = 1.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("LIGA DE LIGAS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 22.sp, letterSpacing = 2.1.sp, maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFA8FFE0)))))
                Text(txt, color = Color(0xFFC4F5E4), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("Entrar", color = Color(0xFF06463A), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun LlBox(pad: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(16.dp)
    Column(Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(sh).background(C.surface).border(1.dp, C.line, sh).let { if (pad) it.padding(14.dp) else it }, content = content)
}
@Composable private fun LlH(t: String) = Text(t, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
@Composable private fun Div() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))

@Composable
fun ViewLL() { UiState.ver
    if (!REAL || S.lg.id == null) return
    val me = S.lg.id!!; val T = LL.table(); val on = LL.on(); val adm = S.lg.admin
    Row { Btn("‹ Clasificación", "ghost", sm = true) { S.tab = "liga"; render() } }
    val hs = RoundedCornerShape(20.dp)
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().shadow(14.dp, hs, ambientColor = Color(0xFF0A8C6E), spotColor = Color(0xFF0A8C6E)).clip(hs).background(Color(0xFF052326))
        .drawBehind { drawRect(Brush.radialGradient(0f to Color(0xFF18B585), .45f to LlG2, 1f to Color(0xFF052326), center = Offset(size.width / 2, 0f), radius = size.width * 1.1f)) }
        .border(1.dp, Color(0x7378F0C8), hs).padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("⚔️", fontSize = 40.sp, lineHeight = 42.sp)
        Text("LIGA DE LIGAS", color = Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 30.sp, letterSpacing = 1.8.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
        Text(buildAnnotatedString { append("Tu liga contra otras ligas. Cuenta la "); pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append("media de puntos por mánager"); pop(); append(" de cada jornada, así da igual cuántos mánagers tenga cada liga.") },
            color = Color(0xFFD4FBEF), fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
    }
    if (T != null) {
        LlH("Clasificación" + if (T.end) " final" else "")
        LlBox {
            @Composable fun Tr(bg: Color = Color.Transparent, a: @Composable () -> Unit, b: @Composable RowScope.() -> Unit, c: @Composable () -> Unit, d: @Composable () -> Unit) {
                Row(Modifier.fillMaxWidth().background(bg).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(30.dp)) { a() }; Row(Modifier.weight(1f)) { b() }; Box(Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) { c() }; Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) { d() }
                }
            }
            Tr(a = { Small("#", weight = FontWeight.Bold, size = 12.sp) }, b = { Small("Liga", weight = FontWeight.Bold, size = 12.sp) }, c = { Small("Jorn.", weight = FontWeight.Bold, size = 12.sp) }, d = { Small("Puntos", weight = FontWeight.Bold, size = 12.sp) })
            T.rows.forEachIndexed { i, x ->
                Div()
                Tr(if (x.l == me) Color(0x2418B585) else Color.Transparent,
                    a = { Text("${i + 1}", fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = if (i == 0) Color(0xFFE0A100) else C.muted) },
                    b = { Column {
                        Text(LL.name(x.l), color = C.fg, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(buildAnnotatedString {
                            append((if (x.mg != null) "${x.mg} mánagers · " else "") + "última " + LL.f(x.last))
                            if (x.live != null) { append(" · "); pushStyle(SpanStyle(color = LlGreen, fontWeight = FontWeight.Bold)); append("en directo " + LL.f(x.live)); pop() }
                        }, color = C.muted, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
                    } },
                    c = { Text("${x.n}", color = C.fg) },
                    d = { Text(LL.f(x.tot), color = C.fg, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp) })
            }
        }
        Small("Suma de las medias desde la jornada ${T.s0}" + (if (T.rows.any { it.live != null }) ", con la jornada en juego provisional" else "") + ". " + (if (T.end) "¡Temporada terminada!" else "Gana la liga con más puntos al acabar la temporada."), size = 12.5.sp, modifier = Modifier.padding(horizontal = 2.dp))
        LlH("Cruces")
        for (c in on) {
            val D = LL.duel(c)
            LlBox {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(S.lg.name, color = C.fg, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${D.w} · ${D.d} · ${D.l}", color = C.fg, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                    Text(LL.name(D.o), color = C.fg, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                Text(buildAnnotatedString { append("Desde la jornada ${LL.r0(c)} · ganadas · empatadas · perdidas · "); pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append("${D.pts} pts"); pop() },
                    color = C.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
                Div()
                @Composable fun DR(lab: @Composable () -> Unit, a: Double, b: Double, wa: Boolean, wb: Boolean, live: Boolean = false) {
                    Row(Modifier.fillMaxWidth().background(if (live) Color(0x14FF4060) else Color.Transparent).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f)) { lab() }
                        Text(LL.f(a), color = if (wa) C.fg else C.muted, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
                        Text("–", color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.width(14.dp))
                        Text(LL.f(b), color = if (wb) C.fg else C.muted, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
                    }
                }
                D.live?.let { (r, a, b) -> DR({ Text(buildAnnotatedString { append("J$r "); pushStyle(SpanStyle(color = Color(0xFFE5334F), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)); append("EN DIRECTO"); pop() }, color = C.fg, fontSize = 14.sp) }, a, b, a > b, b > a, true) }
                val last = D.rows.takeLast(6).reversed()
                if (last.isEmpty() && D.live == null) Small("Aún no se ha jugado ninguna jornada del cruce.", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                for (x in last) DR({ Text("Jornada ${x.r}", color = C.fg, fontSize = 14.sp) }, x.a, x.b, x.k == 'w', x.k == 'l')
                if (adm) Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)) { Btn("Terminar cruce", "ghost", sm = true) { LL.end(c) } }
            }
        }
    } else {
        Gap(12)
        LlBox(true) {
            Text("Tu liga aún no compite contra ninguna otra.", color = C.fg, fontWeight = FontWeight.Bold)
            Small(if (adm) "Pide el código de invitación al admin de otra liga y rétala aquí abajo." else "El admin de tu liga puede retar a otra liga con su código de invitación.", size = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
    val inc = LL.llc.filter { it["st"] == "pending" && it["b"] == me }; val out = LL.llc.filter { it["st"] == "pending" && it["a"] == me }
    if (inc.isNotEmpty()) { LlH("Retos recibidos"); for (c in inc) LlBox(true) {
        Text(buildAnnotatedString { pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append((c["an"] as? String)?.ifEmpty { null } ?: "Una liga"); pop(); append(" quiere competir contra tu liga.") }, color = C.fg)
        if (adm) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Aceptar", sm = true) { LL.acc(c) }; Btn("Rechazar", "ghost", sm = true) { LL.rej(c) } }
        else Small("Solo el admin puede aceptarlo.", modifier = Modifier.padding(top = 6.dp))
    } }
    if (out.isNotEmpty()) { LlH("Retos enviados"); for (c in out) LlBox(true) {
        Text("Esperando a que la otra liga acepte.", color = C.fg)
        if (adm) Row(Modifier.padding(top = 10.dp)) { Btn("Cancelar", "ghost", sm = true) { LL.rej(c) } }
    } }
    if (adm) {
        LlH("Retar a otra liga")
        LlBox(true) {
            Small("Escribe el código de invitación de la otra liga. Su admin tendrá que aceptar el reto. El cruce cuenta desde la próxima jornada que empiece.", size = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp))
            var v by remember { mutableStateOf(LL.code) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Inp(v, { v = it.uppercase(); LL.code = v }, Modifier.weight(1f), ph = "Código, p. ej. HELIOS-7K2P", max = 30)
                Btn("Retar", enabled = !LL.busy) { LL.code = v; LL.req() }
            }
            if (LL.err.isNotEmpty()) Text(LL.err, color = C.bad, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
    var open by remember { mutableStateOf(false) }
    Gap(8)
    LlBox {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Cómo funciona", fontWeight = FontWeight.Bold, color = C.fg, modifier = Modifier.weight(1f)); Text(if (open) "▴" else "▾", color = C.muted)
        }
        if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            listOf("Cada jornada se calcula la media de puntos por mánager de cada liga.",
                "Cruces: en cada jornada gana la liga con mejor media (3 puntos; empate 1).",
                "Clasificación: se suman las medias de todas las jornadas desde que empezó la competición. Al acabar la temporada gana la liga con más puntos.",
                "Solo cuentan las jornadas que empiezan después de conectar las ligas. Las medias las calcula el servidor al cerrar cada jornada y, mientras se juega, hay una provisional."
            ).forEachIndexed { i, t -> Row(Modifier.padding(top = 6.dp)) { Text("${i + 1}. ", color = C.muted, fontSize = 14.sp); Text(t, color = C.fg, fontSize = 14.sp, lineHeight = 20.sp) } }
        }
    }
}
