package com.daniviaworld.helios

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.graphics.Picture
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/* Carnet de mánager (idHtml de la web): categoría según los puntos de carrera de todas las ligas y temporadas. */

/** Nombre, mínimo de puntos, emblema y colores (c1, c2, c3) de cada categoría: CATS de la web. */
class CrCat(val n: String, val min: Int, val e: String, val c1: Color, val c2: Color, val c3: Color)
val CATS = listOf(
    CrCat("Debutante", 0, "🌱", Color(0xFF3B4A6B), Color(0xFF5E719B), Color(0xFF232D45)),
    CrCat("Aficionado", 30, "⚽", Color(0xFF6E3F1A), Color(0xFFB87333), Color(0xFF4A2A10)),
    CrCat("Promesa", 80, "⭐", Color(0xFF5D6573), Color(0xFFBCC4CF), Color(0xFF434A55)),
    CrCat("Profesional", 160, "🎖️", Color(0xFF7A5A0C), Color(0xFFE2B22C), Color(0xFF5A4207)),
    CrCat("Veterano", 280, "🛡️", Color(0xFF0D5539), Color(0xFF26A86A), Color(0xFF083A27)),
    CrCat("Élite", 450, "💎", Color(0xFF3F2378), Color(0xFF8A58F0), Color(0xFF26144D)),
    CrCat("Leyenda", 700, "👑", Color(0xFF2A2006), Color(0xFF8C6B16), Color(0xFF0B0802)))
fun crCat(x: Int): Int { var i = 0; CATS.forEachIndexed { k, c -> if (x >= c.min) i = k }; return i }

/** Una liga en una temporada (campo cr de users/{uid}, mismas claves que la web). */
class CrE(val n: String, val ss: String, val j: Int, val g: Int, val s: Int, val b: Int, val lg: Int, val cup: Int, val cl: Int, val lc: Int, val pos: Int, val of: Int, val at: Long) {
    fun toMap(): Map<String, Any?> = linkedMapOf("n" to n, "ss" to ss, "j" to j.toLong(), "g" to g.toLong(), "s" to s.toLong(), "b" to b.toLong(), "lg" to lg.toLong(),
        "cup" to cup.toLong(), "cl" to cl.toLong(), "lc" to lc.toLong(), "pos" to pos.toLong(), "of" to of.toLong(), "at" to at)
    fun toJson(): JSONObject = JSONObject(toMap())
    companion object {
        fun from(m: Map<String, Any?>) = CrE(m["n"]?.toString() ?: "", m["ss"]?.toString() ?: "", numI(m["j"]), numI(m["g"]), numI(m["s"]), numI(m["b"]), numI(m["lg"]),
            numI(m["cup"]), numI(m["cl"]), numI(m["lc"]), numI(m["pos"]), numI(m["of"]), numL(m["at"]) ?: 0L)
        fun fromJson(j: JSONObject) = from(j.keys().asSequence().associateWith { j.opt(it) })
    }
}
class CrT(val j: Int, val g: Int, val s: Int, val b: Int, val lg: Int, val tit: Int, val xp: Int, val nl: Int, val ns: Int)

object Cr {
    var remote: Map<String, CrE>? by mutableStateOf(null)
    var loading = false
    fun reset() { remote = null; loading = false }
}

fun crKey() = (S.lg.id ?: "") + "_" + (FIX?.season ?: "")
fun crSnap(): CrE? {
    val u = S.user ?: return null; val fx = FIX ?: return null
    if (!REAL || S.lg.id == null || PTS == null || Cloud.loadingLeague) return null
    val m = medOf(u.uid); val T = trophies(m); val done = roundsDone(); val pos = 1 + S.rv.count { it.tot > S.myTot }
    return CrE(S.lg.name, fx.season, m.pos.size, m.g, m.s, m.b, T.withIndex().count { it.index < 8 && it.value.ok }, if (m.cup > 0) 1 else 0, if (m.cl > 0) 1 else 0,
        if (pos == 1 && done.contains(38)) 1 else 0, pos, S.rv.size + 1, now())
}
/** Las guardadas en la cuenta, las de este móvil y la liga abierta ahora (crAll de la web). */
fun crAll(): Map<String, CrE> {
    val u = S.user ?: return emptyMap(); val k = "helios.cr." + u.uid
    val o = LinkedHashMap<String, CrE>()
    try { Prefs.get(k)?.let { val j = JSONObject(it); for (key in j.keys()) o[key] = CrE.fromJson(j.getJSONObject(key)) } } catch (e: Exception) {}
    Cr.remote?.forEach { (key, r) -> val old = o[key]; if (old == null || r.at > old.at) o[key] = r }
    crSnap()?.let { s -> val ck = crKey(); val old = o[ck]; if (old == null || old.j <= s.j) o[ck] = s }
    try { val j = JSONObject(); o.forEach { (key, r) -> j.put(key, r.toJson()) }; Prefs.set(k, j.toString()) } catch (e: Exception) {}
    return o
}
fun crSum(o: Map<String, CrE>): CrT {
    val L = HashSet<String>(); val Ss = HashSet<String>(); var j = 0; var g = 0; var s = 0; var b = 0; var lg = 0; var tit = 0; var xp = 0
    for ((k, r) in o) {
        L.add(k.substringBefore('_')); if (r.ss.isNotEmpty()) Ss.add(r.ss)
        j += r.j; g += r.g; s += r.s; b += r.b; lg += r.lg; tit += r.cup + r.cl + r.lc
        xp += r.j + 6 * r.g + 3 * r.s + 2 * r.b + 8 * r.lg + 25 * (r.cup + r.cl) + 40 * r.lc
    }
    xp += 5 * L.size + 15 * Ss.size
    return CrT(j, g, s, b, lg, tit, xp, L.size, Ss.size)
}
private fun crFnv(s: String): Long { var h = 2166136261L; for (c in s) { h = h xor c.code.toLong(); h = (h * 16777619L) and 0xFFFFFFFFL }; return h }
private fun crB36(h: Long): String = (h % 1679616L).toString(36).uppercase().padStart(4, '0')
fun crNum(uid: String): String = "HF-" + crB36(crFnv(uid)) + "-" + crB36(crFnv(uid + "#"))
private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")
fun crSince(): String {
    val t = try { Cloud.auth.currentUser?.metadata?.creationTimestamp } catch (e: Exception) { null } ?: return "—"
    val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Madrid")).apply { timeInMillis = t }
    return MESES[c.get(java.util.Calendar.MONTH)] + " " + c.get(java.util.Calendar.YEAR)
}
fun crFetch() {
    val u = S.user ?: return; if (Cr.loading || !REAL) return; Cr.loading = true
    try {
        Cloud.db.collection("users").document(u.uid).get().addOnSuccessListener { d ->
            Cr.remote = mapOf0(d.get("cr")).mapValues { (_, v) -> CrE.from(mapOf0(v)) }; UiState.ver++
        }
    } catch (e: Exception) {}
}

fun sheetCarnet() { crFetch(); Ui.open { CarnetView() } }

@Composable
private fun CarnetView() { UiState.ver; Cr.remote
    val o = crAll(); val t = crSum(o); val ci = crCat(t.xp); val nx = CATS.getOrNull(ci + 1)
    SheetTitle("Carnet de mánager")
    Small("Tu categoría sube con lo que consigues en todas tus ligas y temporadas.", modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
    // compartir como imagen (idShare de la web): sin brillo ni trama, fondo azul noche
    var shot by remember { mutableStateOf(false) }
    val pic = remember { Picture() }
    var pw by remember { mutableStateOf(0) }; var ph by remember { mutableStateOf(0) }
    LaunchedEffect(shot) {
        if (!shot) return@LaunchedEffect
        delay(350)
        try { sharePic(pic, pw, ph, "carnet-helios.png", "Mi carnet de Helios Fantasy") } catch (e: Exception) { toast("No se pudo crear la imagen") }
        shot = false
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 400.dp).shot(shot, pic) { w, h -> pw = w; ph = h }.let { if (shot) it.background(Color(0xFF0B1240)) else it }) { IdCard(t, ci, shot) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
        Btn("📤 Compartir carnet", "ghost", sm = true, enabled = !shot) { toast("Preparando la imagen…"); shot = true }
    }
    // progreso a la siguiente categoría
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text("${t.xp} puntos de carrera", color = C.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(if (nx != null) "Te faltan ${nx.min - t.xp} para ${nx.e} ${nx.n}" else "Categoría máxima", color = C.muted, fontSize = 12.sp)
    }
    val pr = if (nx != null) ((t.xp - CATS[ci].min).toFloat() / (nx.min - CATS[ci].min)).coerceIn(0f, 1f) else 1f
    Box(Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(C.line)) {
        Box(Modifier.fillMaxWidth(pr).height(8.dp).clip(RoundedCornerShape(8.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFF5A524), Color(0xFFFFD23F)))))
    }
    Section("Categorías") {
        for (row in CATS.withIndex().chunked(4)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((i, c) in row) {
                    val on = i == ci; val r = RoundedCornerShape(10.dp)
                    Column(Modifier.weight(1f).clip(r).background(C.surface2).border(if (on) 2.dp else 1.dp, if (on) c.c2 else C.line, r)
                        .padding(vertical = 7.dp, horizontal = 2.dp).let { m -> if (on) m else m }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val a = if (on) 1f else if (i < ci) .85f else .55f
                        Text(c.e, fontSize = 17.sp, color = C.fg.copy(alpha = a))
                        Text(c.n, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.fg.copy(alpha = a), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.min.toString(), fontSize = 9.sp, color = C.muted.copy(alpha = a))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Section("Cómo se suman") {
        Panel(pad = true) {
            val rows = listOf("Cada jornada jugada" to "+1", "Ganar una jornada 🥇 · 2.º 🥈 · 3.º 🥉" to "+6 · +3 · +2", "Cada logro de la sala de trofeos" to "+8",
                "Ganar la Copa o la Champions" to "+25", "Ganar la liga al final de la temporada" to "+40", "Cada liga en la que juegas" to "+5", "Cada temporada jugada" to "+15")
            rows.forEachIndexed { i, (a, b) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a, color = C.fg, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(b, color = C.hot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (i < rows.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            }
        }
    }
    val rows = o.values.sortedByDescending { it.at }
    if (rows.isNotEmpty()) Section("Tu carrera") {
        Column {
            rows.forEachIndexed { i, r ->
                Prow(null, null, { PName(r.n.ifEmpty { "Liga" }) }, { Small("Temporada ${r.ss.ifEmpty { "—" }} · ${r.j} jornadas · 🥇${r.g} 🥈${r.s} 🥉${r.b}", size = 12.5.sp) },
                    { Row(verticalAlignment = Alignment.Bottom) { Text("${if (r.pos > 0) r.pos else "—"}.º", color = C.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp); Small(" de ${if (r.of > 0) r.of else "—"}", size = 12.sp) } }, i == rows.size - 1)
            }
        }
        Small("Cada liga se apunta en tu carnet cuando entras en ella.", modifier = Modifier.padding(top = 8.dp))
    }
}

/** La tarjeta (.idc de la web): proporción de un carnet real, metal de la categoría, chip y brillo holográfico. */
@Composable
fun IdCard(t: CrT, ci: Int, shot: Boolean = false) { UiState.ver
    val c = CATS[ci]; val u = S.user ?: return; val nm = u.name.ifEmpty { "Mánager" }; val leg = ci == 6
    val fg = if (leg) Color(0xFFFFE7A3) else Color.White
    val r = RoundedCornerShape(18.dp); val loop = loopMs(5500)
    Box(Modifier.fillMaxWidth().widthIn(max = 400.dp).aspectRatio(1.586f).shadow(if (shot) 0.dp else 14.dp, r).clip(r)
        .background(Brush.linearGradient(0f to c.c1, .52f to c.c2, 1f to c.c3, start = Offset.Zero, end = Offset.Infinite))
        .drawWithContent {
            // guilloché: círculos finos desde abajo a la derecha y rayado diagonal
            val o = Offset(size.width * .92f, size.height * 1.18f); val st = 6.dp.toPx(); var rr = st
            while (!shot && rr < size.width * 1.6f) { drawCircle(Color.White.copy(alpha = .075f), rr, o, style = Stroke(1.dp.toPx())); rr += st }
            drawContent()
            // brillo holográfico que cruza la tarjeta
            val p = if (Fx.on) (loop.value / 5500f) else .5f
            val k = ((p - .35f) / .4f).coerceIn(0f, 1f); val x = size.width * (1.2f - 1.8f * k) - size.width * .3f
            if (!shot && k > 0f && k < 1f) drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .28f), Color(0x1FA0DCFF), Color.Transparent), Offset(x, 0f), Offset(x + size.width * .6f, size.height * .35f)))
            drawRoundRect(Color.White.copy(alpha = .28f), cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(1.dp.toPx()))
        }) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .24f)).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), null, Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)))
                Text("HELIOS FANTASY", color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 16.sp, letterSpacing = .6.sp, modifier = Modifier.padding(start = 8.dp).weight(1f), maxLines = 1)
                Text("CARNET DE MÁNAGER", color = fg.copy(alpha = .85f), fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, letterSpacing = 1.5.sp, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .14f)))
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 11.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pr = RoundedCornerShape(10.dp); val bmp = remember(S.ph) { dataUrlBitmap(S.ph) }
                Box(Modifier.size(76.dp, 94.dp).shadow(6.dp, pr).clip(pr).background(Color.Black.copy(alpha = .28f)).border(2.dp, if (leg) Color(0xFFE9C25A) else Color.White.copy(alpha = .65f), pr), contentAlignment = Alignment.Center) {
                    if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text((nm.firstOrNull() ?: '?').toString(), color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(nm.uppercase(), color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 36.dp), style = TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0x59000000), Offset(0f, 2f), 12f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        IdField("Nº de mánager", crNum(u.uid), fg); IdField("Miembro desde", crSince(), fg)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cr = RoundedCornerShape(99.dp)
                        Text(c.e + " " + c.n.uppercase(), color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, letterSpacing = 1.2.sp, maxLines = 1,
                            modifier = Modifier.clip(cr).background(Color.Black.copy(alpha = .3f)).border(1.dp, Color.White.copy(alpha = .45f), cr).padding(horizontal = 10.dp, vertical = 4.dp))
                        if (S.fav.isNotEmpty()) Crest(S.fav, 22.dp)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .3f)).padding(horizontal = 6.dp, vertical = 7.dp)) {
                for ((v, l) in listOf(t.nl to "LIGAS", t.ns to "TEMPORADAS", t.j to "JORNADAS", t.g to "VICTORIAS", t.lg to "LOGROS", t.tit to "TÍTULOS"))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v.toString(), color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 17.sp)
                        Text(l, color = fg.copy(alpha = .78f), fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 7.5.sp, letterSpacing = .45.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
            }
        }
        // chip dorado
        Canvas(Modifier.align(Alignment.TopEnd).padding(top = 55.dp, end = 14.dp).size(30.dp, 22.dp)) {
            val k = size.width / 30f
            drawRoundRect(Color(0xFFE8C66A), Offset(.5f * k, .5f * k), Size(29 * k, 21 * k), CornerRadius(4 * k))
            val sc = Color(0xFF8F6A1A); val w = 1 * k
            drawRoundRect(sc, Offset(.5f * k, .5f * k), Size(29 * k, 21 * k), CornerRadius(4 * k), style = Stroke(w))
            for (x in listOf(10f, 20f)) drawLine(sc, Offset(x * k, 1 * k), Offset(x * k, 21 * k), w)
            for (y in listOf(8f, 14f)) { drawLine(sc, Offset(1 * k, y * k), Offset(10 * k, y * k), w); drawLine(sc, Offset(20 * k, y * k), Offset(29 * k, y * k), w) }
        }
        if (meFounder()) Text("FUNDADOR", color = Color(0xFFFFD23F), fontFamily = Body, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 54.dp).rotate(-10f).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = .25f))
                .border(2.dp, Color(0xFFFFD23F), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
    }
}
@Composable
private fun IdField(l: String, v: String, fg: Color) = Column {
    Text(l.uppercase(), color = fg.copy(alpha = .78f), fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 8.5.sp, letterSpacing = 1.sp, maxLines = 1)
    Text(v, color = fg, fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = .4.sp, maxLines = 1)
}

/* ---------- Soporte y contacto (support/ en Firestore; lo contesta el administrador desde el panel) ---------- */
object Sup {
    var list: List<Map<String, Any?>>? by mutableStateOf(null)
    var k by mutableStateOf("bug")
    var w by mutableStateOf("")
    var loading = false
    const val MAIL = "daniviaworld@gmail.com"
    val KS = listOf("bug" to "🐞 Fallo", "idea" to "💡 Idea", "duda" to "❓ Duda", "otro" to "💬 Otro")
    val WS = listOf("Clasificación", "Mi equipo", "Mercado", "Actividad", "Copa y Champions", "Liga de ligas", "Mi perfil", "Otro")
    fun reset() { list = null; loading = false }
}
private fun supTabW(t: String) = mapOf("liga" to "Clasificación", "team" to "Mi equipo", "market" to "Mercado", "home" to "Actividad", "copa" to "Copa y Champions", "cl" to "Copa y Champions", "ll" to "Liga de ligas", "perfil" to "Mi perfil")[t] ?: ""
private fun supSeenK() = "helios.sup.seen." + (S.user?.uid ?: "")
fun supNew(): Int { val s = Prefs.get(supSeenK())?.toLongOrNull() ?: 0L; return (Sup.list ?: emptyList()).count { it["re"] != null && (numL(it["rts"]) ?: 0L) > s } }
fun supLoad() {
    val u = S.user ?: return; if (Sup.loading || !REAL) return; Sup.loading = true
    try {
        Cloud.db.collection("support").whereEqualTo("uid", u.uid).limit(30).get().addOnSuccessListener { q ->
            Sup.list = q.documents.map { d -> (d.data ?: emptyMap<String, Any?>()) + ("id" to d.id) }.sortedByDescending { numL(it["ts"]) ?: 0L }
        }.addOnCompleteListener { Sup.loading = false }
    } catch (e: Exception) { Sup.loading = false }
}
private fun supTech() = ("App " + BuildConfig.VERSION_NAME + " · Android " + Build.VERSION.RELEASE + " · " + Build.MANUFACTURER + " " + Build.MODEL + " · Liga " + S.lg.name.ifEmpty { "—" } + " (" + (S.lg.id ?: "—") + ") · Jornada " + (if (CUR > 0) CUR.toString() else "—")).take(600)
private fun supMail(d: Map<String, Any?>) {
    val k = Sup.KS.firstOrNull { it.first == d["k"] }?.second?.drop(2) ?: "Mensaje"
    val sub = "Helios Fantasy · " + k + (if ((d["w"] as? String).isNullOrEmpty()) "" else " · " + d["w"])
    val body = d["x"].toString() + "\n\n— " + d["name"] + " (" + d["email"] + ")" + (if (d["tech"] != null) "\n" + d["tech"] else "")
    try { Ui.ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Sup.MAIL + "?subject=" + Uri.encode(sub) + "&body=" + Uri.encode(body))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) { Ui.copy(Sup.MAIL, "No hay app de correo: copiado " + Sup.MAIL) }
}
fun sheetSupport() {
    supTabW(S.tab).takeIf { it.isNotEmpty() }?.let { Sup.w = it }
    supLoad()
    val mx = (Sup.list ?: emptyList()).filter { it["re"] != null }.maxOfOrNull { numL(it["rts"]) ?: 0L } ?: 0L
    if (mx > 0) Prefs.set(supSeenK(), mx.toString())
    Ui.open { SupportView() }
}
@Composable
private fun SupChip(t: String, on: Boolean, sm: Boolean, onClick: () -> Unit) {
    val r = RoundedCornerShape(99.dp)
    Text(t, color = if (on) Color(0xFF1A1204) else C.fg, fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = if (sm) 13.sp else 14.sp,
        modifier = Modifier.clip(r).background(if (on) C.hot else C.surface2).border(1.dp, if (on) Color.Transparent else C.line, r).clickable(onClick = onClick)
            .padding(horizontal = if (sm) 11.dp else 13.dp, vertical = if (sm) 7.dp else 8.dp))
}
@Composable
private fun SupportView() { UiState.ver
    var x by remember { mutableStateOf("") }; var tech by remember { mutableStateOf(true) }; var busy by remember { mutableStateOf(false) }
    SheetTitle("Soporte y contacto")
    Small("¿Has visto un fallo o tienes una idea? Cuéntanoslo con detalle: lo revisamos y te contestamos aquí mismo.", modifier = Modifier.padding(top = 2.dp, bottom = 2.dp))
    FieldLabel("¿Qué nos quieres contar?")
    FlowRow(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for ((k, l) in Sup.KS) SupChip(l, Sup.k == k, false) { Sup.k = k }
    }
    FieldLabel("¿Dónde ha pasado?")
    FlowRow(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (w in Sup.WS) SupChip(w, Sup.w == w, true) { Sup.w = if (Sup.w == w) "" else w }
    }
    FieldLabel("Explícalo con detalle")
    val r = RoundedCornerShape(12.dp)
    BasicTextField(x, { if (it.length <= 2000) x = it }, minLines = 6,
        textStyle = TextStyle(color = C.fg, fontSize = 15.sp, fontFamily = Body, lineHeight = 21.sp), cursorBrush = SolidColor(C.hot),
        modifier = Modifier.padding(top = 7.dp).fillMaxWidth().heightIn(min = 130.dp).clip(r).background(C.surface2).border(1.dp, C.line, r).padding(horizontal = 12.dp, vertical = 11.dp),
        decorationBox = { inner -> Box { if (x.isEmpty()) Text("Qué hiciste, qué pasó y qué esperabas que pasara. Si es un jugador o un mánager, di su nombre.", color = C.muted, fontSize = 15.sp, lineHeight = 21.sp); inner() } })
    Small("${x.length}/2000", size = 11.sp, modifier = Modifier.fillMaxWidth().padding(top = 3.dp), align = androidx.compose.ui.text.style.TextAlign.End)
    Row(Modifier.fillMaxWidth().clickable { tech = !tech }.padding(top = 8.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
        val cr = RoundedCornerShape(4.dp)
        Box(Modifier.padding(top = 1.dp).size(17.dp).clip(cr).background(if (tech) C.hot else Color.Transparent).border(1.5.dp, if (tech) C.hot else C.muted, cr), contentAlignment = Alignment.Center) {
            if (tech) Text("✓", color = Color(0xFF1A1204), fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp)
        }
        Small("Adjuntar datos técnicos (versión, dispositivo, liga y jornada) para encontrar el fallo antes", modifier = Modifier.padding(start = 9.dp))
    }
    Btn(if (busy) "Enviando…" else "Enviar", "primary", full = true, enabled = !busy) {
        val txt = x.trim()
        if (txt.length < 15) { toast("Cuéntanos un poco más (mínimo 15 letras)"); return@Btn }
        val u = S.user
        val d = linkedMapOf<String, Any?>("uid" to (u?.uid ?: ""), "name" to (u?.name ?: ""), "email" to (u?.email ?: ""), "k" to Sup.k, "w" to Sup.w, "x" to txt.take(2000),
            "lid" to (S.lg.id ?: ""), "ln" to S.lg.name, "ts" to now(), "st" to "new", "plat" to "android", "ver" to Cloud.APPV + "-a" + BuildConfig.VERSION_NAME)
        if (tech) d["tech"] = supTech()
        if (u == null) { supMail(d); return@Btn }
        busy = true
        try {
            Cloud.db.collection("support").add(d).addOnSuccessListener {
                toast("¡Gracias! Lo revisamos y te contestamos aquí"); x = ""
                try { Cloud.fns.getHttpsCallable("supPing").call(mapOf("id" to it.id)) } catch (e: Exception) {}
                Sup.list = listOf<Map<String, Any?>>(d + ("id" to it.id)) + (Sup.list ?: emptyList())
            }.addOnFailureListener { Ui.confirm("No se pudo enviar desde aquí. ¿Lo mandamos por correo a ${Sup.MAIL}?") { supMail(d) } }
                .addOnCompleteListener { busy = false }
        } catch (e: Exception) { busy = false; supMail(d) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
        Small("¿Prefieres el correo? Escríbenos a ")
        Text(Sup.MAIL, color = C.hot, fontSize = 13.sp, modifier = Modifier.clickable { supMail(mapOf("k" to Sup.k, "w" to Sup.w, "x" to x, "name" to (S.user?.name ?: ""), "email" to (S.user?.email ?: ""))) })
    }
    val L = Sup.list ?: emptyList()
    if (L.isNotEmpty()) {
        H3("Tus mensajes", top = 18)
        for (it in L) {
            Column(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Sup.KS.firstOrNull { k -> k.first == it["k"] }?.second ?: "💬", color = C.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp)); SupSt(it["st"]?.toString() ?: "new")
                    Spacer(Modifier.weight(1f)); Small(supD(numL(it["ts"]) ?: 0L), size = 11.sp)
                }
                Text(it["x"]?.toString() ?: "", color = C.fg, fontSize = 13.5.sp, modifier = Modifier.padding(top = 5.dp))
                it["re"]?.toString()?.let { re ->
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x1AF5A524))) {
                        Box(Modifier.width(3.dp).heightIn(min = 40.dp).background(C.hot))
                        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                            Text("Respuesta de Helios Fantasy", color = C.hot, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(re, color = C.fg, fontSize = 13.5.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        }
    }
}
@Composable
private fun SupSt(st: String) {
    val (t, bg, fg) = when (st) { "done" -> Triple("Resuelto", Color(0x2E28B46E), Color(0xFF4CD18C)); "seen" -> Triple("En revisión", Color(0x2E508CFF), Color(0xFF8DB4FF)); else -> Triple("Recibido", C.line, C.muted) }
    Text(t, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
}
private fun supD(t: Long): String {
    if (t <= 0) return ""
    val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Madrid")).apply { timeInMillis = t }
    return c.get(java.util.Calendar.DAY_OF_MONTH).toString() + " " + MESES[c.get(java.util.Calendar.MONTH)] + " · " + String.format("%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
}
