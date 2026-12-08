package com.daniviaworld.helios

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDate
import java.time.ZoneId

/* Tanda de penaltis (pkCard / pkOpen de la web). El juego es el mismo código que la web (assets/pk/pk.html).
   Clasificación del mes por liga en leagues/{id}/pk/{uid} = {d:'AAAA-MM-DD', n: intentos ese día, h:{'AAAA-MM': mejor}, ts}. */

object Pk {
    var open by mutableStateOf(false)
    var ready by mutableStateOf(false)
    const val TRIES = 3
    val MES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    fun day(): String = LocalDate.now(ZoneId.systemDefault()).toString()
    fun mon(): String = day().substring(0, 7)
    fun mesN(m: String) = MES[((m.substring(5, 7).toIntOrNull() ?: 1) - 1).coerceIn(0, 11)]
    fun mine(): Map<String, Any?> = S.user?.uid?.let { S.pkd[it] } ?: emptyMap()
    fun left(): Int { val d = mine(); return maxOf(0, TRIES - (if (d["d"] == day()) (numL(d["n"]) ?: 0L).toInt() else 0)) }
    class Who(val n: String, val uid: String, val me: Boolean, val ph: String)
    fun people(): List<Who> { val u = S.user ?: return emptyList(); return listOf(Who("Tú", u.uid, true, S.ph)) + S.rv.map { Who(it.n, it.uid, false, it.ph) } }
    @Suppress("UNCHECKED_CAST")
    fun hOf(uid: String): Map<String, Any?> = (S.pkd[uid]?.get("h") as? Map<String, Any?>) ?: emptyMap()
    fun bestOf(uid: String, m: String): Int = (numL(hOf(uid)[m]) ?: 0L).toInt()
    fun rank(m: String): List<Pair<Who, Int>> = people().map { it to bestOf(it.uid, m) }.filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<Who, Int>> { it.second }.thenBy { if (it.first.me) 0 else 1 })
    class King(val mon: String, val v: Int, val ms: List<Who>)
    fun kings(): List<King> {
        val cur = mon(); val ms = sortedSetOf<String>()
        for (p in people()) for (k in hOf(p.uid).keys) if (Regex("^\\d{4}-\\d{2}$").matches(k) && k < cur) ms.add(k)
        return ms.reversed().mapNotNull { k -> val r = rank(k); if (r.isEmpty()) null else King(k, r[0].second, r.filter { it.second == r[0].second }.map { it.first }) }
    }
    fun wins(uid: String): Int = kings().count { k -> k.ms.any { it.uid == uid } }
    fun save(o: Map<String, Any?>) {
        val u = S.user ?: return; val lid = S.lg.id ?: return
        S.pkd = S.pkd + (u.uid to o)
        Cloud.lg(lid).collection("pk").document(u.uid).set(o).addOnFailureListener { e -> toast("No se pudo guardar la tanda: " + fbErr(e)) }
    }
    fun openGame() {
        if (S.user == null || S.lg.id == null) { toast("Entra en una liga para jugar"); return }
        Ui.close(); ready = false; open = true
    }
    fun close() { open = false; softRender() }
    @Suppress("UNCHECKED_CAST")
    fun hCopy(): LinkedHashMap<String, Any?> = LinkedHashMap((mine()["h"] as? Map<String, Any?>) ?: emptyMap())
}

private val main = Handler(Looper.getMainLooper())
private fun <T> onMain(f: () -> T): T {
    if (Looper.myLooper() == Looper.getMainLooper()) return f()
    val q = java.util.concurrent.SynchronousQueue<Result<T>>()
    main.post { q.put(runCatching(f)) }
    return q.take().getOrThrow()
}

private class PkBridge {
    @JavascriptInterface fun best(): Int = onMain { S.user?.uid?.let { Pk.bestOf(it, Pk.mon()) } ?: 0 }
    @JavascriptInterface fun left(): Int = onMain { Pk.left() }
    @JavascriptInterface fun start(): Boolean = onMain {
        if (Pk.left() <= 0) { toast("No te quedan intentos hoy. Vuelve mañana."); false }
        else {
            val d = Pk.mine(); val day = Pk.day()
            Pk.save(linkedMapOf("d" to day, "n" to (if (d["d"] == day) (numL(d["n"]) ?: 0L) else 0L) + 1, "h" to Pk.hCopy(), "ts" to now()))
            true
        }
    }
    @JavascriptInterface fun end(score: Int, goals: Int): String = onMain {
        val d = Pk.mine(); val h = Pk.hCopy(); val m = Pk.mon()
        if (score > (numL(h[m]) ?: 0L)) { h[m] = score.toLong(); Pk.save(linkedMapOf("d" to (d["d"] as? String ?: Pk.day()), "n" to (numL(d["n"]) ?: 0L), "h" to h, "ts" to now())) }
        val r = Pk.rank(m); val pos = r.indexOfFirst { it.first.me }
        val o = org.json.JSONObject(); o.put("left", Pk.left())
        o.put("rank", if (pos > -1) "Vas ${pos + 1}º de " + android.text.TextUtils.htmlEncode(S.lg.name) + " en " + Pk.mesN(m) + "." else "")
        o.toString()
    }
    @JavascriptInterface fun close() { main.post { Pk.close() } }
    @JavascriptInterface fun ready() { main.post { Pk.ready = true } }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PkHost() {
    if (!Pk.open) return
    BackHandler { Pk.close() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(3000); Pk.ready = true }
    Box(Modifier.fillMaxSize().background(Color(0xFF070C1F)).clickable(remember { MutableInteractionSource() }, null) {}) {
        AndroidView(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#070C1F"))
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                settings.mediaPlaybackRequiresUserGesture = true
                isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false
                overScrollMode = WebView.OVER_SCROLL_NEVER
                addJavascriptInterface(PkBridge(), "AND")
                loadUrl("file:///android_asset/pk/pk.html")
            }
        }, onRelease = { it.destroy() })
        // mientras arranca el WebView: balón girando sobre el mismo fondo (sin pantallazo negro)
        val a by androidx.compose.animation.core.animateFloatAsState(if (Pk.ready) 0f else 1f, androidx.compose.animation.core.tween(350), label = "pkLoad")
        if (a > 0.01f) {
            val spin = loopMs(900)
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = a }.background(Brush.verticalGradient(listOf(Color(0xFF0B1233), Color(0xFF121B47), Color(0xFF0F5A34)))), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("⚽", fontSize = 54.sp, modifier = Modifier.graphicsLayer { rotationZ = spin.value / 900f * 360f; translationY = -kotlin.math.abs(kotlin.math.sin(spin.value / 900f * Math.PI.toFloat())) * 40f })
                    Text("TANDA DE PENALTIS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 30.sp, color = Color(0xFFFFB347), modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
    }
}

/* Tarjeta «Rey del penalti» de Récords (pkCard de la web) */
@Composable
fun PkCard() { UiState.ver
    if (S.user == null || S.lg.id == null) return
    val mon = Pk.mon(); val r = Pk.rank(mon); val left = Pk.left(); val mi = r.indexOfFirst { it.first.me }
    Text("Rey del penalti · " + Pk.mesN(mon), color = C.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(start = 2.dp, top = 20.dp, bottom = 8.dp))
    val sh = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(sh).background(C.surface).border(1.dp, C.line, sh).padding(10.dp)) {
        val bs = RoundedCornerShape(13.dp)
        Row(Modifier.fillMaxWidth().clip(bs).background(Brush.linearGradient(listOf(Color(0xFF0F5A34), Color(0xFF16224F)))).border(1.dp, Color(0x59FFD23F), bs).clickable { Pk.openGame() }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) { Text("⚽", fontSize = 22.sp) }
            Column(Modifier.weight(1f)) {
                Text("TANDA DE PENALTIS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 21.sp, color = Color.White, letterSpacing = .4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (left > 0) "Te quedan $left intento" + (if (left == 1) "" else "s") + " hoy" else "Sin intentos hoy · vuelve mañana") + (if (mi > -1) " · tu mejor: ${r[mi].second} pts" else ""),
                    color = Color(0xFFC9D5F2), fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            }
            Box(Modifier.clip(RoundedCornerShape(11.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFFF5A5F), Color(0xFFFF9A1F), Color(0xFFFFD23F)))).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(if (left > 0) "JUGAR" else "VER", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 17.sp, color = Color(0xFF1A1205))
            }
        }
        val rows = r.take(3).mapIndexed { i, x -> i to x } + (if (mi > 2) listOf(mi to r[mi]) else emptyList())
        if (rows.isNotEmpty()) Column(Modifier.padding(top = 8.dp)) {
            for ((i, x) in rows) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (x.first.me) Color(0x1AFFD23F) else Color.Transparent).padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (i == 0) "👑" else "${i + 1}º", modifier = Modifier.width(26.dp), textAlign = TextAlign.Center, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = C.muted)
                Mav(x.first.n, x.first.ph, 28.dp)
                Text(if (x.first.me) "Tú" else x.first.n, Modifier.weight(1f), color = C.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${x.second} pts", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFFF5C453))
            }
        } else Small("Nadie ha chutado este mes. ¡Estrena el marcador!", size = 14.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp))
        Pk.kings().firstOrNull()?.let { k ->
            Text("👑 Rey del penalti de " + Pk.mesN(k.mon) + ": " + k.ms.joinToString(" y ") { if (it.me) "Tú" else it.n } + " · ${k.v} pts",
                color = C.fg, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x1FF5C453)).padding(horizontal = 10.dp, vertical = 8.dp))
        }
        Small("Cuenta tu mejor tanda del mes. El día 1 se corona al ganador.", size = 12.5.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp))
    }
}
