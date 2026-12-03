package com.daniviaworld.helios

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Picture
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId

/* Anuncios de la Copa y de la Champions (annList / annHtml / annOpen / annEdOpen de la web). */

fun annKey(k: String) = "helios.ann." + (if (k == "cl") "cl." else "") + (S.lg.id ?: "")
private fun annDocs(k: String): Pair<Map<String, Any?>, Map<String, Map<String, Any?>>> = if (k == "cl") Pair(S.ann.la, S.ann.lj) else Pair(S.ann.art, S.ann.j)
private fun annId(k: String, r: Int) = (if (k == "cl") "l" else "j") + r
private fun annSeen(k: String) = Prefs.get(annKey(k))?.toIntOrNull() ?: 0
private fun annMark(r: Int, k: String) = Prefs.set(annKey(k), r.toString())
private fun annSeen2(k: String) = Prefs.get(annKey(k) + ".s")?.toIntOrNull() ?: 0
private fun annMark2(r: Int, k: String) = Prefs.set(annKey(k) + ".s", r.toString())
private fun annKick(r: Int): Long { val t = coreFx().filter { it.r == r }.map { it.t }; return if (t.isNotEmpty()) t.min() else 0L }
private fun sameDay(t: Long): Boolean { val z = ZoneId.systemDefault(); return Instant.ofEpochMilli(t).atZone(z).toLocalDate() == Instant.ofEpochMilli(now()).atZone(z).toLocalDate() }

fun annSoon(k: String): Int {
    if (!REAL || S.user == null || S.lg.id == null || !S.rsLoaded || FIX == null || CUR == 0) return 0
    val e = annList(k).firstOrNull { it.r == CUR }; if (e == null || annSeen2(k) >= CUR) return 0
    val kk = annKick(CUR); val d = kk - now()
    return if (kk != 0L && d > 0 && d <= 36 * 3600000L) CUR else 0
}

class AnnG(val name: String, val ties: List<Tie>)
class AnnE(val cmp: String, val r: Int, val kind: String, val stage: String, val tag: String, val groups: List<AnnG>?, val ties: List<Tie>?, val big: String, val slogan: String)

// En la web T1/T2/T3 de la Copa quedan sin valor (variable local sin inicializar) y el primer anuncio
// sale con «undefined». Aquí se usan los textos que claramente se buscaban.
fun annList(k: String): List<AnnE> = withCmp(k) {
    val br = copaBracket() ?: return@withCmp emptyList<AnnE>()
    val out = ArrayList<AnnE>(); val cl = CMP == "cl"
    val T1 = if (cl) "¡COMIENZA LA CHAMPIONS!" else "¡COMIENZA LA COPA!"
    val T2 = if (cl) "¡Que ruede la Champions!" else "¡Que comience la Copa!"
    val T3 = if (cl) "¡Todo por la Champions!" else "¡Todo por la Copa!"
    br.groups?.let { G ->
        G.rs.forEachIndexed { i, r ->
            out.add(AnnE(CMP, r, "grp", "Fase de grupos", "Partido " + (i + 1) + " de " + G.gm, G.groups.map { g -> AnnG(g.name, g.days.getOrNull(i)?.ties ?: emptyList()) }, null,
                if (i == 0) T1 else "FASE DE GRUPOS", if (i == 0) T2 else "¡A sumar puntos!"))
        }
    }
    br.rounds.forEachIndexed { ri, R ->
        R.rs.forEachIndexed { li, r ->
            val two = R.rs.size > 1; val fin = R.n == 2; val first = br.groups == null && ri == 0 && li == 0
            out.add(AnnE(CMP, r, "ko", R.stage, if (two) (if (li > 0) "Vuelta" else "Ida") else "", null, R.ties,
                if (first) T1 else if (fin) "¡LA GRAN FINAL!" else R.stage.uppercase(), if (fin) T3 else if (first) T2 else "¡A por la siguiente ronda!"))
        }
    }
    out.sortedBy { it.r }
}

fun annNext(k: String): Int {
    if (!REAL || S.user == null || S.lg.id == null || !S.rsLoaded || FIX == null) return 0
    val nx = annList(k).firstOrNull { it.r > LAST }
    return if (nx != null && annSeen(k) < nx.r) nx.r else 0
}

/** annOpen de la web. */
fun annShow(r: Int, auto: Boolean, soon: Boolean, k: String) {
    val A0 = annList(k).firstOrNull { it.r == r }
    if (A0 == null) { if (!auto) toast("Esa jornada no es de la " + (if (k == "cl") "Champions" else "Copa")); return }
    if (auto) {
        if (Ui.annOpen != null || Ui.newsR != null || Ui.sheet != null) return
        if (soon) { annMark2(r, k); annMark(r, k) }
        else { annMark(r, k); val kk = annKick(r) - now(); if (r == CUR && kk > 0 && kk <= 36 * 3600000L) annMark2(r, k) }
    }
    Ui.annOpen = AnnOpen(k, r, soon)
}

private val AGold = Color(0xFFFFD34A); private val ANavy = Color(0xFF07163F)
private val Heavy = FontFamily.SansSerif

@Composable
fun AnnHost() {
    val o = Ui.annOpen ?: return
    UiState.ver
    val A0 = remember(o, UiState.ver) { try { annList(o.k).firstOrNull { it.r == o.r } } catch (e: Exception) { null } }
    if (A0 == null) { LaunchedEffect(o) { Ui.annOpen = null }; return }
    var shot by remember(o) { mutableStateOf(false) }
    val pic = remember(o) { Picture() }
    var pw by remember { mutableStateOf(0) }; var ph by remember { mutableStateOf(0) }
    LaunchedEffect(shot) {
        if (!shot) return@LaunchedEffect
        delay(350)
        try { sharePic(pic, pw, ph, (if (o.k == "cl") "champions-helios-J" else "copa-helios-J") + o.r + ".png", if (o.k == "cl") "Champions Helios" else "Copa Helios") } catch (e: Exception) { toast("No se pudo crear la imagen") }
        shot = false
    }
    Box(Modifier.fillMaxSize().background(Color(0xF7050914)).clickable(remember { MutableInteractionSource() }, null) {}
        .verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 28.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth()) {
            Box(Modifier.shot(shot, pic) { a, b -> pw = a; ph = b }) { AnnCard(A0, o.soon, shot) }
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ABtn("Compartir anuncio", AGold, ANavy, AGold, Modifier.fillMaxWidth()) { toast("Preparando la imagen…"); shot = true }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ABtn("Ver cuadro", Color.White.copy(alpha = 0.14f), Color.White, Color.White, Modifier.weight(1f)) { Ui.annOpen = null; copaOpen(o.k) }
                    ABtn("Cerrar", Color.White, ANavy, Color.White, Modifier.weight(1f)) { Ui.annOpen = null }
                }
            }
        }
    }
}

@Composable
private fun ABtn(t: String, bg: Color, fg: Color, bd: Color, modifier: Modifier, on: () -> Unit) { UiState.ver;
    val r = RoundedCornerShape(6.dp)
    Box(modifier.clip(r).background(bg).border(2.dp, bd, r).clickable { on() }.padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(t, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = Body)
    }
}

@Composable
private fun DataImg(url: String, modifier: Modifier = Modifier) { UiState.ver;
    val bmp = remember(url) { dataUrlBitmap(url) } ?: return
    Image(bmp, null, modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
}

@Composable
private fun AnnCard(A0: AnnE, soon: Boolean, shot: Boolean) { UiState.ver;
    val cl = A0.cmp == "cl"
    val (art, J) = annDocs(A0.cmp)
    val cu = J[A0.r.toString()] ?: emptyMap()
    val full = cu["full"] as? String
    if (!full.isNullOrEmpty()) { Box(Modifier.clip(RoundedCornerShape(if (shot) 0.dp else 10.dp))) { DataImg(full) }; return }
    val sh = RoundedCornerShape(if (shot) 0.dp else 14.dp)
    val bg = if (cl) listOf(Color(0xFF0B2A8C), Color(0xFF071A5C), Color(0xFF030B33)) else listOf(Color(0xFF0A2A6B), Color(0xFF07163F), Color(0xFF050D27))
    Column(Modifier.fillMaxWidth().clip(sh).background(Brush.verticalGradient(bg)).border(3.dp, if (cl) Color(0xFF9FBCFF) else Color(0xFFF2B705), sh)) {
        val head = art["head"] as? String
        if (!head.isNullOrEmpty()) DataImg(head)
        else if (cl) ClAdHead()
        else Image(painterResource(R.drawable.ann_head), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        // banda del título
        val big = (cu["title"] as? String)?.takeIf { it.isNotEmpty() } ?: A0.big
        Box(Modifier.offset(y = (-6).dp).padding(horizontal = 10.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(if (cl) listOf(Color(0xFFE8F0FF), Color(0xFFA9C4FF)) else listOf(Color(0xFF1D5FD0), Color(0xFF0B2F78))))
            .border(2.dp, if (cl) Color.White else Color(0xFFF2B705), RoundedCornerShape(6.dp)).padding(start = 8.dp, end = 8.dp, top = 9.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
            Text(big.uppercase(), fontFamily = Heavy, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 24.sp, lineHeight = 25.sp, letterSpacing = 0.5.sp, textAlign = TextAlign.Center,
                color = if (cl) Color(0xFF0A1A66) else AGold, style = if (cl) TextStyle.Default else TextStyle(shadow = Shadow(Color(0xFF7A4B00), Offset(0f, 4f), 0f)))
        }
        val jt = "JORNADA " + A0.r + (if (A0.tag.isNotEmpty() && A0.kind == "ko") " · " + A0.tag.uppercase() else "") + (if (A0.kind == "grp") " · " + A0.tag.uppercase() else "")
        Text(jt, color = Color(0xFFBCD6FF), fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, letterSpacing = 0.6.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 2.dp))
        if (soon) Text("⏰ " + (if (sameDay(annKick(A0.r))) "¡Hoy empieza!" else "¡Mañana empieza!") + " Deja tu alineación guardada antes del primer partido.",
            color = ANavy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (cl) Color(0xFFBCD6FF) else AGold).padding(horizontal = 10.dp, vertical = 8.dp))
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (A0.groups != null) for (g in A0.groups) AnnGroup(cl, "Grupo " + g.name, g.ties)
            else AnnGroup(cl, null, A0.ties ?: emptyList())
        }
        (cu["note"] as? String)?.takeIf { it.isNotEmpty() }?.let { Text(it, color = Color(0xFFE6EFFF), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 4.dp)) }
        val foot = art["foot"] as? String
        if (!foot.isNullOrEmpty()) DataImg(foot, Modifier.padding(top = 8.dp))
        else if (!cl && A0.slogan == "¡Que comience la Copa!") Image(painterResource(R.drawable.ann_foot), null, Modifier.padding(top = 8.dp).fillMaxWidth(), contentScale = ContentScale.FillWidth)
        else Box(Modifier.padding(top = 10.dp).fillMaxWidth().background(Brush.verticalGradient(if (cl) listOf(Color(0xFF2A52D0), Color(0xFF0A1A78)) else listOf(Color(0xFF2C8A35), Color(0xFF14561D)))).padding(horizontal = 10.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
            Text(A0.slogan, color = Color.White, fontFamily = Heavy, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 22.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(if (cl) Color(0xFF040D4A) else Color(0xFF0D3B13), Offset(0f, 4f), 0f)))
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFF050D27)).padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Helios Fantasy DWT", color = Color(0xFF8FA6D4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Danivia World Technologies", color = Color(0xFF8FA6D4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AnnGroup(cl: Boolean, title: String?, ties: List<Tie>) { UiState.ver;
    val r = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().clip(r).background(Color.White.copy(alpha = 0.07f)).border(1.dp, if (cl) Color(0x8C9FBCFF) else Color(0x73FFD34A), r).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = if (title != null) 4.dp else 8.dp)) {
        if (title != null) Text(title, color = if (cl) Color(0xFFBCD6FF) else AGold, fontFamily = Heavy, fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 0.4.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
        if (ties.isEmpty()) AnnTieBox { AVs(cl, "descansan todos") }
        for (t in ties) AnnTie(cl, t)
    }
}

@Composable
private fun AnnTieBox(content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    Column(Modifier.padding(bottom = 5.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0x99050D27)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

@Composable
private fun AVs(cl: Boolean, t: String) { UiState.ver;
    Text(t, color = ANavy, fontFamily = Heavy, fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (cl) Color(0xFFBCD6FF) else AGold).padding(horizontal = 7.dp, vertical = 4.dp))
}

@Composable
private fun AnnTie(cl: Boolean, t: Tie) { UiState.ver;
    val me = S.user?.uid
    @Composable
    fun Nm(u: String?, align: TextAlign, m: Modifier) { UiState.ver;
        val txt = if (u == TBD) "Por decidir" else if (u == null) "—" else copaName(u)
        Text(txt, color = if (u != null && u != TBD && u == me) (if (cl) Color(0xFF8FD8FF) else AGold) else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 15.sp, textAlign = align, modifier = m)
    }
    AnnTieBox {
        if (t.bye) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Nm(if (t.a == null) t.b else t.a, TextAlign.Center, Modifier); AVs(cl, "pasa directo") }; return@AnnTieBox }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Nm(t.a, TextAlign.Start, Modifier.weight(1f)); AVs(cl, "VS"); Nm(t.b, TextAlign.End, Modifier.weight(1f))
        }
        if (t.legs.size > 1 && t.legs[0].pa != null) Text("Ida: " + t.legs[0].pa + " – " + t.legs[0].pb, color = Color(0xFFBCD6FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Cabecera por defecto de la Champions (.clad-h): cielo con estrellas y trofeo en el anillo. */
@Composable
private fun ClAdHead() { UiState.ver;
    Box(Modifier.fillMaxWidth().background(Brush.radialGradient(listOf(Color(0xFF2B55D6), Color(0xFF0D2287), Color(0xFF040C40)), center = Offset(500f, 0f), radius = 900f))) {
        Canvas(Modifier.matchParentSize()) {
            for (i in 0 until 26) {
                val x = ((i * 37 + 11) % 100) / 100f; val y = ((i * 53 + 7) % 100) / 100f; val z = (1 + i % 3) * density / 2f
                drawCircle(Color.White.copy(alpha = 0.2f), z, Offset(x * size.width, y * size.height))
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(bottom = 6.dp).size(82.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0x59BED7FF), Color(0x0D78AAFF)))).border(2.dp, Color(0x73BED7FF), CircleShape), contentAlignment = Alignment.Center) {
                Trophy(54, listOf(Color.White, Color(0xFFD6E4FF), Color(0xFF8EA8D8)))
            }
            Text("HELIOS FANTASY DWT", color = Color(0xFFA9C4FF), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text("CHAMPIONS", color = Color.White, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, letterSpacing = 5.sp, modifier = Modifier.padding(top = 6.dp),
                style = TextStyle(shadow = Shadow(Color(0xCC96BEFF), Offset.Zero, 28f)))
        }
    }
}

/** Trofeo dibujado (cpTrophy / clTrophy de la web, viewBox 64). */
@Composable
fun Trophy(sizeDp: Int, cols: List<Color>) { UiState.ver;
    Canvas(Modifier.size(sizeDp.dp)) {
        scale(size.width / 64f, size.height / 64f, pivot = Offset.Zero) {
            val g = Brush.verticalGradient(cols, startY = 6f, endY = 56f)
            val cup = Path().apply { moveTo(19f, 6f); lineTo(45f, 6f); lineTo(45f, 20f); cubicTo(45f, 30f, 39f, 36f, 32f, 38f); cubicTo(25f, 36f, 19f, 30f, 19f, 20f); close() }
            drawPath(cup, g)
            val hd = Path().apply { moveTo(19f, 9f); lineTo(8f, 9f); cubicTo(8f, 19f, 13f, 24f, 20f, 25f); moveTo(45f, 9f); lineTo(56f, 9f); cubicTo(56f, 19f, 51f, 24f, 44f, 25f) }
            drawPath(hd, g, style = Stroke(3.2f, cap = StrokeCap.Round))
            drawRect(g, Offset(29f, 38f), androidx.compose.ui.geometry.Size(6f, 8f))
            val base = Path().apply { moveTo(20f, 46f); lineTo(44f, 46f); lineTo(47f, 50f); lineTo(47f, 56f); lineTo(17f, 56f); lineTo(17f, 50f); close() }
            drawPath(base, g)
            val sh = Path().apply { moveTo(25f, 10f); cubicTo(25f, 17f, 27f, 22f, 31f, 25f) }
            drawPath(sh, Color.White.copy(alpha = 0.75f), style = Stroke(2f, cap = StrokeCap.Round))
        }
    }
}

/** annBar: botón del anuncio de la próxima jornada (y editor para el admin). */
@Composable
fun AnnBar(k: String) {
    UiState.ver
    val L = remember(UiState.ver, k) { try { annList(k) } catch (e: Exception) { emptyList() } }
    if (L.isEmpty()) return
    val nx = L.firstOrNull { it.r > LAST } ?: L.last()
    Row(Modifier.padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("📣 Anuncio J" + nx.r, sm = true) { annShow(nx.r, false, false, k) }
        if (S.lg.admin) Btn("Editar anuncios", "ghost", sm = true) { AnnEd.c = k; AnnEd.r = 0; annEdOpen() }
    }
}

// ---------- editor de anuncios (admin) ----------
private object AnnEd { var c by mutableStateOf("copa"); var r by mutableStateOf(0) }

private fun annRef(id: String) = Cloud.db.collection("leagues").document(S.lg.id!!).collection("announce").document(id)
private fun annSaveDoc(id: String, obj: Map<String, Any?>, msg: String) {
    annRef(id).set(obj, SetOptions.merge()).addOnSuccessListener { toast(msg) }.addOnFailureListener { toast("No se pudo guardar: " + fbErr(it)) }
}

/** annImg: reduce la imagen a JPEG por debajo de maxB caracteres. */
private fun annImg(uri: Uri?, maxW: Int, maxB: Int, cb: (String) -> Unit) {
    if (uri == null) return
    try {
        val im = Ui.ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: run { toast("No se pudo leer la imagen"); return }
        var w = minOf(maxW, im.width); var q = 82; var u = ""
        for (i in 0 until 6) {
            val sc = Bitmap.createScaledBitmap(im, w, Math.round(im.height.toDouble() * w / im.width).toInt().coerceAtLeast(1), true)
            val out = ByteArrayOutputStream(); sc.compress(Bitmap.CompressFormat.JPEG, q, out)
            u = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (u.length <= maxB) break
            q -= 10; w = Math.round(w * 0.85f)
        }
        if (u.length > maxB) { toast("La imagen es demasiado grande"); return }
        cb(u)
    } catch (e: Exception) { toast("No se pudo leer la imagen") }
}

fun annEdOpen() {
    if (!S.lg.admin || !REAL) return
    val L = annList(AnnEd.c)
    if (L.isEmpty()) { toast("Primero sortea " + (if (AnnEd.c == "cl") "la Champions" else "la Copa")); return }
    if (L.none { it.r == AnnEd.r }) AnnEd.r = 0
    if (AnnEd.r == 0) AnnEd.r = (L.firstOrNull { it.r > LAST } ?: L[0]).r
    Ui.open { AnnEditor() }
}

@Composable
private fun ColumnScope.AnnEditor() {
    UiState.ver
    val c = AnnEd.c; val r = AnnEd.r
    val L = annList(c)
    val (art, J) = annDocs(c); val cu = J[r.toString()] ?: emptyMap()
    var t by remember(c, r) { mutableStateOf((cu["title"] as? String) ?: "") }
    var n by remember(c, r) { mutableStateOf((cu["note"] as? String) ?: "") }
    val pkFull = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        annImg(u, 1080, 720000) { x -> annSaveDoc(annId(c, r), (annDocs(c).second[r.toString()] ?: emptyMap()) + mapOf("full" to x, "ts" to now()), "Imagen guardada") }
    }
    val pkHead = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> annImg(u, 1000, 420000) { x -> annSaveDoc(if (c == "cl") "artl" else "art", mapOf("head" to x, "ts" to now()), "Imagen guardada") } }
    val pkFoot = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> annImg(u, 1000, 200000) { x -> annSaveDoc(if (c == "cl") "artl" else "art", mapOf("foot" to x, "ts" to now()), "Imagen guardada") } }
    val img = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    fun del(k: String) {
        if (!S.lg.admin) return
        if (k == "full") annRef(annId(c, r)).update(mapOf("full" to FieldValue.delete())).addOnSuccessListener { toast("Imagen quitada") }.addOnFailureListener { toast(fbErr(it)) }
        else annRef(if (c == "cl") "artl" else "art").update(mapOf(k to FieldValue.delete())).addOnSuccessListener { toast("Imagen original recuperada") }.addOnFailureListener { toast(fbErr(it)) }
    }
    SheetTitle("Anuncios")
    FieldLabel("Competición")
    Pick(listOf("copa" to "Copa", "cl" to "Champions"), c) { v ->
        AnnEd.c = if (v == "cl") "cl" else "copa"; AnnEd.r = 0
        val L2 = annList(AnnEd.c)
        if (L2.isEmpty()) { toast("Primero sortea " + (if (AnnEd.c == "cl") "la Champions" else "la Copa")); AnnEd.c = c; AnnEd.r = r }
        else AnnEd.r = (L2.firstOrNull { it.r > LAST } ?: L2[0]).r
    }
    Small("Cada jornada de la competición tiene su anuncio. Los cruces y los nombres se rellenan solos. Aquí puedes cambiar el título, añadir un mensaje y poner tus propias imágenes.", modifier = Modifier.padding(top = 6.dp))
    FieldLabel("Jornada")
    Pick(L.map { it.r.toString() to ("J" + it.r + " · " + it.stage + (if (it.tag.isNotEmpty()) " · " + it.tag else "")) }, r.toString()) { AnnEd.r = it.toInt() }
    FieldLabel("Título de esta jornada")
    Inp(t, { t = it }, max = 40)
    FieldLabel("Mensaje (opcional)")
    Inp(n, { n = it }, max = 160)
    Btn("Guardar título y mensaje", "primary", full = true) {
        if (!S.lg.admin) return@Btn
        val o = (annDocs(c).second[r.toString()] ?: emptyMap()) + mapOf("title" to t.trim(), "note" to n.trim(), "ts" to now())
        annSaveDoc(annId(c, r), o, "Anuncio guardado")
    }
    @Composable
    fun Sec(title: String, sub: String, up: String, onUp: () -> Unit, delT: String, showDel: Boolean, onDel: () -> Unit) { UiState.ver;
        Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(1.dp).background(C.line))
        Text(title, fontWeight = FontWeight.Bold, color = C.fg, modifier = Modifier.padding(top = 12.dp))
        if (sub.isNotEmpty()) Small(sub)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(up, sm = true) { onUp() }
            if (showDel) Btn(delT, "ghost", sm = true) { onDel() }
        }
    }
    val hasFull = !(cu["full"] as? String).isNullOrEmpty()
    Sec("Imagen completa de esta jornada", "Si subes una, se ve ella en lugar del anuncio automático.", if (hasFull) "Cambiar imagen" else "Subir imagen", { pkFull.launch(img) }, "Quitar", hasFull) { del("full") }
    Sec("Cabecera de todos los anuncios", "Por defecto, la de tu diseño.", "Cambiar cabecera", { pkHead.launch(img) }, "Volver a la original", !(art["head"] as? String).isNullOrEmpty()) { del("head") }
    Sec("Franja inferior de todos los anuncios", "", "Cambiar franja", { pkFoot.launch(img) }, "Volver a la original", !(art["foot"] as? String).isNullOrEmpty()) { del("foot") }
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Vista previa", modifier = Modifier.weight(1f)) { annShow(r, false, false, c) }
        Btn("Cerrar", "primary", modifier = Modifier.weight(1f)) { Ui.close() }
    }
}
