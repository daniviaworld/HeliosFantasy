package com.daniviaworld.helios

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.draw.drawBehind

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Estado de la interfaz que en la web vive en el DOM (hoja abierta, avisos, superposiciones). */
object Ui {
    var sheet by mutableStateOf<(@Composable ColumnScope.() -> Unit)?>(null)
    var sheetKey by mutableStateOf(0)
    var confirmMsg by mutableStateOf<String?>(null)
    var confirmYes: (() -> Unit)? = null
    var newsR by mutableStateOf<Int?>(null)
    /** Sala de trofeos abierta (uid del dueño) y trofeo visto de cerca. */
    var troU by mutableStateOf<String?>(null)
    var troZ by mutableStateOf<Int?>(null)
    /** Duelo en directo abierto (copa / cl), al tocar el marcador flotante. */
    var duelK by mutableStateOf<String?>(null)
    var annOpen by mutableStateOf<AnnOpen?>(null)
    var signId by mutableStateOf<Int?>(null)
    var liveFx = mutableStateListOf<Pair<Long, String>>()
    var sqSeen: List<Int>? = null
    var sqSeenA: List<Long>? = null
    /** La app está delante (MainActivity onResume/onPause). */
    var fg = true
    var sqSeenLg: String? = null
    var lvSeen: Map<Int, Int>? = null
    private val signQ = ArrayList<Int>()
    lateinit var ctx: Context

    fun open(c: @Composable ColumnScope.() -> Unit) { sheet = c; sheetKey++ }
    fun close() { sheet = null }
    /** window.confirm de la web. */
    fun confirm(m: String, yes: () -> Unit) { confirmYes = yes; confirmMsg = m }
    fun copy(t: String, msg: String = "Copiado") {
        try { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Helios", t)); toast(msg) } catch (e: Exception) { toast("No se pudo copiar") }
    }
    fun share(t: String) {
        try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, t); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { copy(t) }
    }
    fun tab(t: String) { S.vm = null; S.tab = t; close(); render() }

    // nuevo fichaje
    fun signShow() { if (signId != null || signQ.isEmpty()) return; signId = signQ.removeAt(0) }
    fun signNext() { signId = null; signShow() }
    fun signCheck() {
        try {
            if (!REAL || !S.mLoaded || Cloud.loadingLeague || S.dr || S.squad.isEmpty()) return
            // con la app en segundo plano no se mira: así la animación no se pierde (se mira al volver, en onResume)
            if (!fg) return
            // la última plantilla vista se guarda en el móvil (por id a): si el mercado cerró con la app cerrada, al abrirla sale igual
            val key = S.lg.id; val sk = "helios.sq." + (S.user?.uid ?: "") + "." + key
            val cur = S.squad.map { P[it].a }
            if (sqSeenA == null || sqSeenLg != key) {
                sqSeenLg = key; val st = Prefs.get(sk)
                if (st == null) { sqSeenA = cur; Prefs.set(sk, cur.joinToString(",")); return }
                sqSeenA = if (st.isEmpty()) emptyList() else st.split(",").mapNotNull { it.toLongOrNull() }
            }
            val seen = sqSeenA!!.toHashSet()
            val fresh = S.squad.filter { !seen.contains(P[it].a) && P[it].p != "ENT" }
            sqSeenA = cur; Prefs.set(sk, cur.joinToString(","))
            // muchos de golpe = plantilla nueva (liga reiniciada, draft): sin animación
            if (fresh.isNotEmpty() && fresh.size <= 6) { signQ.addAll(fresh); signShow() }
        } catch (e: Exception) {}
    }
    // puntos en directo que cambian
    fun liveCheck() {
        try {
            if (!REAL || !liveOn()) { lvSeen = null; return }
            val cur = HashMap<Int, Int>(); for (k in POS) for (i in S.lineup[k]!!) if (i != null && i < P.size) cur[i] = P[i].lv
            val old = lvSeen
            if (old != null) for ((i, v) in cur) { if (!old.containsKey(i)) continue; val dd = v - old[i]!!; if (dd == 0) continue
                liveFx.add(Pair(now(), P[i].n + " " + (if (dd > 0) "+" else "") + dd)); while (liveFx.size > 3) liveFx.removeAt(0) }
            lvSeen = cur
        } catch (e: Exception) {}
    }
    // Gaceta y anuncios automáticos
    // se marca como vista solo cuando de verdad se abre; si al cerrar la jornada aún faltan puntos, se reintenta cada 30 s
    private var newsTry = 0L
    fun newsAuto() {
        if (newsR != null || annOpen != null || sheet != null) return
        if (newsTry != 0L && now() - newsTry < 30000) return
        val ok = try { newsReady(LAST) } catch (e: Exception) { false }
        if (!ok) { newsTry = now(); return }
        newsMark(LAST); newsR = LAST
    }
    fun annAuto() {
        try {
            if (newsR != null || annOpen != null || sheet != null) return
            var pick: AnnOpen? = null
            for (k in listOf("copa", "cl")) if (pick == null) { val r = annNext(k); if (r != 0) pick = AnnOpen(k, r, false) }
            if (pick == null) for (k in listOf("copa", "cl")) if (pick == null) { val r = annSoon(k); if (r != 0) pick = AnnOpen(k, r, true) }
            val p = pick ?: return
            annShow(p.r, true, p.soon, p.k)
        } catch (e: Exception) {}
    }
}
class AnnOpen(val k: String, val r: Int, val soon: Boolean)

@Composable
fun App() {
    // La web no crece con el tamaño de letra del sistema: la app tampoco (si no, se cortan textos y cifras)
    val dn = androidx.compose.ui.platform.LocalDensity.current
    if (dn.fontScale > 1f) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dn.density, 1f)) { App() }; return }
    @Suppress("UNUSED_VARIABLE") val v = UiState.ver
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Updater.check(ctx) }
    // animaciones del sistema desactivadas: sin animaciones decorativas en bucle
    remember { try { if (android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) Fx.on = false } catch (e: Throwable) {}; 0 }
    // reloj de la web (tick): cuentas atrás y avisos que caducan
    var clock by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { delay(1000); clock = now() } }
    HeliosTheme {
        Box(Modifier.fillMaxSize().background(C.bg)) {
            if (Th.skin == "helios" || (Th.skin == "club" && Th.club == null)) {
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFFFF8A1E).copy(alpha = if (C.dark) 0.22f else 0.16f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(1100f, -60f), radius = 1300f)))
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Cyan.copy(alpha = if (C.dark) 0.14f else 0.10f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(-120f, 120f), radius = 1100f)))
            } else Box(Modifier.fillMaxSize().drawBehind {
                // --k-body: luces de cada tema (radial 700x420 px)
                for ((o, k, col) in KT.glows) drawRect(Brush.radialGradient(listOf(col, Color.Transparent), center = androidx.compose.ui.geometry.Offset(o.x * size.width, o.y * size.height + 0f), radius = 520.dp.toPx() * k))
                if (KT.hard) { val st = 7.dp.toPx(); var y = 0f; while (y < size.height) { var x = 0f; while (x < size.width) { drawCircle(Color(0x1A16223E), 1.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y)); x += st }; y += st } }
            })
            Column(Modifier.fillMaxSize()) {
                Header()
                Box(Modifier.weight(1f)) { MainView(clock) }
            }
            val showNav = S.authReady && S.user != null && REAL && S.lg.id != null
            val dn = androidx.compose.ui.platform.LocalDensity.current
            val navDp = with(dn) { BotH.nav.intValue.toDp() }
            if (showNav) NavBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { BotH.nav.intValue = it.height })
            if (!showNav) SideEffect { BotH.nav.intValue = 0 }
            // el marcador flotante va siempre encima del menú (que ya incluye la barra de gestos/botones de Android)
            CplFloat(Modifier.align(Alignment.BottomCenter).then(if (showNav) Modifier.padding(bottom = navDp + 8.dp) else Modifier.navigationBarsPadding().padding(bottom = 16.dp)).onSizeChanged { BotH.cpl.intValue = it.height })
            TroHost()
            PkHost()
            DuelHost()
            ToastHost(Modifier.align(Alignment.BottomCenter).padding(bottom = (if (showNav) navDp else 0.dp) + 22.dp).navigationBarsPadding(), clock)
            LiveFx(Modifier.align(Alignment.TopEnd).padding(top = 90.dp, end = 12.dp), clock)
            DragGhost()
            SheetHost()
            NewsHost()
            AnnHost()
            SignHost()
            UpdaterDialog()
            RevealHost()
            ClIntroHost()
            SplashHost()
            var crash by remember { mutableStateOf(CrashLog.take()) }
            crash?.let { c ->
                AlertDialog(onDismissRequest = { crash = null }, containerColor = C.surface,
                    title = { Text(if (c.startsWith("BLOQUEO")) "La app se quedó bloqueada" else "La app se cerró por un error", color = C.fg, fontWeight = FontWeight.Bold) },
                    text = { Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) { Text("Copia este texto y envíaselo al administrador para que lo arregle:", color = C.muted, fontSize = 14.sp); Text(c, color = C.fg, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)) } },
                    confirmButton = { TextButton(onClick = { Ui.share(c); crash = null }) { Text("Compartir", color = C.hot, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = { Ui.copy(c); crash = null }) { Text("Copiar", color = C.muted) } })
            }
            Ui.confirmMsg?.let { m ->
                AlertDialog(onDismissRequest = { Ui.confirmMsg = null }, text = { Text(m, color = C.fg) }, containerColor = C.surface,
                    confirmButton = { TextButton(onClick = { Ui.confirmMsg = null; Ui.confirmYes?.invoke() }) { Text("Aceptar", color = C.hot, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = { Ui.confirmMsg = null }) { Text("Cancelar", color = C.muted) } })
            }
        }
    }
    BackHandler(enabled = Ui.sheet != null || S.vm != null || (S.tab != "liga" && S.lg.id != null)) {
        when { Ui.sheet != null -> Ui.close(); S.vm != null -> { S.vm = null; render() }; else -> { S.tab = "liga"; render() } }
    }
}

@Composable
private fun Header() { UiState.ver;
    Column(Modifier.fillMaxWidth().shadow(14.dp).background(TopBrush).let { m ->
        val stp = KT.stripes
        if (stp == null) m else m.drawBehind {
            // cabecera de "Mi equipo": franjas del club con velo oscuro
            val w = 22.dp.toPx(); var x = 0f; var i = 0
            while (x < size.width) { drawRect(stp[i % 2], androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height)); x += w; i++ }
            drawRect(Brush.verticalGradient(listOf(Color(0x8C04060C), Color(0xD104060C))))
        }
    }.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (S.lg.id != null) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).clickable { sheetMenu() }, contentAlignment = Alignment.Center) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.5.dp)) { repeat(3) { Box(Modifier.size(20.dp, 2.2.dp).clip(RoundedCornerShape(1.dp)).background(HeadFg)) } }
                    if (supNew() > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 3.dp).size(9.dp).clip(CircleShape).background(Color(0xFFFF5A52)))
                }
                Spacer(Modifier.width(8.dp))
            }
            Row(Modifier.weight(1f).clickable { Ui.tab("leagues") }, verticalAlignment = Alignment.CenterVertically) {
                val nar = scrW() <= 420 // @media (max-width:420px) de la web
                Image(painterResource(R.drawable.logo), null, Modifier.size(if (nar) 34.dp else 38.dp).onGloballyPositioned { Intro.logoAt = it.boundsInRoot() }.clip(RoundedCornerShape(11.dp)).border(1.5.dp, Color(0x99FFD23F), RoundedCornerShape(11.dp)))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("HELIOS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = (if (nar) 21f else if (Th.skin == "retro") 23f else kSize(25f, 25f, 19f)).sp, lineHeight = 25.sp, color = HeadFg, letterSpacing = (if (Th.skin == "helios") 1.2f else 0.3f).sp, maxLines = 1, softWrap = false)
                    Text(kCase(if (S.lg.id != null) S.lg.name else "Fantasy · DWT"), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = HeadMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = if (nar) 84.dp else 170.dp))
                }
            }
            if (S.lg.id != null && REAL && !Cloud.loadingLeague) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(kCase("Saldo"), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = HeadMuted)
                    // saldo animado: cuenta hasta el valor nuevo con brillo verde (sube) o rojo (baja), como la web
                    val (bv, bd) = rememberBal(S.cash, S.lg.id)
                    val glow = if (bd == 0) null else androidx.compose.ui.graphics.Shadow(if (bd > 0) Color(0xF219E38A) else Color(0xF2FF5470), Offset.Zero, 22f)
                    if (S.cash < 0) Text(fmt(bv), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = (if (scrW() <= 420) 21 else 26).sp, lineHeight = 26.sp, color = Color(0xFFFF8E84), maxLines = 1, softWrap = false, style = androidx.compose.ui.text.TextStyle(shadow = glow))
                    else Text(fmt(bv), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = (if (scrW() <= 420) 21f else kSize(26f, 21f, 19f)).sp, lineHeight = 26.sp, maxLines = 1, softWrap = false,
                        style = androidx.compose.ui.text.TextStyle(brush = BalBrush, shadow = glow))
                    val pb = pendingBids()
                    if (pb > 0) {
                        Text("−" + fmt(pb) + " en pujas", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFF8E84))
                        Text(fmt(availCash()) + " disponible", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (availCash() < 0) Color(0xFFFF8E84) else HeadMuted)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(SunBrush))
    }
}

@Composable
private fun NavBar(modifier: Modifier) { UiState.ver;
    val tabs = listOf(Triple("leagues", "Mis ligas", 0), Triple("liga", "Clasificación", 1), Triple("team", "Equipo", 2), Triple("market", "Mercado", 3), Triple("home", "Actividad", 4))
    val r = RoundedCornerShape(if (Th.skin == "helios") 26.dp else KT.navr.dp)
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(start = 10.dp, end = 10.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 460.dp).fillMaxWidth().shadow(18.dp, r).clip(r).background(C.glass).border(1.dp, C.glassLine, r).padding(5.dp)) {
            for ((k, l, ic) in tabs) {
                val on = S.tab == k || (k == "liga" && S.vm != null)
                val rr = RoundedCornerShape(if (Th.skin == "helios") 20.dp else (KT.navr - 5).dp)
                Box(Modifier.weight(1f).heightIn(min = 54.dp).clip(rr).background(if (on) SunBrush else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))).clickable { Ui.tab(k); if (k == "home") S.atab = S.atab }, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        NavIcon(ic, if (on) SunInk else C.muted)
                        Text(l, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (on) SunInk else C.muted, maxLines = 1)
                    }
                    if (k == "market") { val oc = offerCount(); if (oc > 0) Text(oc.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF02222B), modifier = Modifier.align(Alignment.TopCenter).padding(top = 5.dp).offset(x = 14.dp).clip(CircleShape).background(Cyan).padding(horizontal = 5.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ToastHost(modifier: Modifier, clock: Long) { UiState.ver;
    val t = UiState.toast; val on = t.isNotEmpty() && now() - UiState.toastAt < 2600
    AnimatedVisibility(on, modifier.padding(horizontal = 16.dp), enter = fadeIn(), exit = fadeOut()) {
        val r = RoundedCornerShape(14.dp)
        Text(t, color = C.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.shadow(10.dp, r).clip(r).background(C.glass).border(1.dp, C.glassLine, r).padding(horizontal = 16.dp, vertical = 11.dp))
    }
}

@Composable
private fun LiveFx(modifier: Modifier, clock: Long) { UiState.ver;
    val items = Ui.liveFx.filter { now() - it.first < 4500 }
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((_, t) in items) {
            val neg = t.contains(" -")
            Text(t, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (neg) C.bad else C.good.copy(alpha = 0.9f)).padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun SheetHost() { UiState.ver;
    val c = Ui.sheet
    AnimatedVisibility(c != null, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(C.scrim).clickable(remember { MutableInteractionSource() }, null) { Ui.close() })
    }
    AnimatedVisibility(c != null, enter = slideInVertically { it }, exit = slideOutVertically { it }, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val r = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            Column(Modifier.fillMaxWidth().fillMaxHeight(0.88f).wrapContentHeight(Alignment.Bottom).shadow(20.dp, r).clip(r)
                .background(Brush.verticalGradient(listOf(C.sheetTop, C.surface), endY = 400f)).clickable(remember { MutableInteractionSource() }, null) {}
                .verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
                Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(C.line).align(Alignment.CenterHorizontally))
                key(Ui.sheetKey) { (c ?: lastSheet)?.invoke(this) }
            }
        }
    }
    if (c != null) lastSheet = c
}
private var lastSheet: (@Composable ColumnScope.() -> Unit)? = null

@Composable
private fun SignHost() { UiState.ver;
    val id = Ui.signId ?: return
    LaunchedEffect(id) { delay(5000); if (Ui.signId == id) Ui.signNext() }
    SignFx(id) { Ui.signNext() }
}

@Composable
private fun UpdaterDialog() { UiState.ver;
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    if (Updater.newVersion.isNotEmpty() && !Updater.dismissed) {
        AlertDialog(onDismissRequest = { if (Updater.progress < 0) Updater.dismissed = true }, containerColor = C.surface,
            title = { Text("Nueva versión " + Updater.newVersion, color = C.fg) },
            text = { Column { Text(Updater.notes.ifEmpty { "Hay una versión nueva de Helios Fantasy." }, color = C.fg); if (Updater.progress >= 0) Text("Descargando… " + Updater.progress + " %", color = C.muted); if (Updater.message.isNotEmpty()) Text(Updater.message, color = C.bad) } },
            confirmButton = { TextButton(onClick = { scope.launch { Updater.downloadAndInstall(ctx) } }, enabled = Updater.progress < 0) { Text("Actualizar", color = C.hot, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { Updater.dismissed = true }, enabled = Updater.progress < 0) { Text("Luego", color = C.muted) } })
    }
}

// ---------- vistas ----------
@Composable
private fun MainView(clock: Long) {
    // lee el contador de render(): sin esto la vista central no se repinta al llegar los datos
    @Suppress("UNUSED_VARIABLE") val v = UiState.ver
    val scroll = rememberScrollState()
    LaunchedEffect(S.tab, S.vm) { scroll.scrollTo(0) }
    val msg: String? = when {
        !S.authReady -> "Conectando con Firebase…"
        else -> null
    }
    if (msg != null) { Column(Modifier.padding(16.dp)) { Gap(24); Text(msg, color = C.muted) }; return }
    if (S.user == null) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { ViewAuth() }; return }
    if (!REAL) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { ViewCat() }; return }
    if (S.lg.id == null && S.tab != "leagues") S.tab = "leagues"
    if (Cloud.loadingLeague) { Column(Modifier.padding(16.dp)) { Gap(24); Text("Cargando liga…", color = C.muted) }; return }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = botPad())) {
        when {
            S.vm != null && S.tab == "liga" -> ViewRival()
            S.tab == "home" -> ViewHome()
            S.tab == "market" -> ViewMarket()
            S.tab == "team" -> ViewTeam()
            S.tab == "liga" -> ViewLiga()
            S.tab == "set" -> ViewSet()
            S.tab == "perfil" -> ViewPerfil()
            S.tab == "copa" -> withCmp("copa") { ViewCopa() }
            S.tab == "cl" -> withCmp("cl") { ViewCopa() }
            S.tab == "ll" -> ViewLL()
            else -> ViewLeagues()
        }
    }
}

@Composable
private fun ViewCat() { UiState.ver;
    if (Cloud.CATERR.isEmpty()) { Gap(24); Text("Cargando jugadores de LaLiga…", color = C.muted); return }
    val msg = if (Cloud.CATERR == "timeout") "Firebase no contesta. Comprueba tu conexión a internet y vuelve a intentarlo."
    else if (Cloud.CATERR == "empty") "Todavía no hay jugadores cargados en Firebase. Hay que ejecutar «Sincronizar jugadores» en GitHub (Actions) una vez."
    else "No se pudieron cargar los jugadores. " + Cloud.CATERR + " Si acabas de crearlos, comprueba que las reglas de Firestore incluyen el bloque «catalog»."
    Gap(20)
    Panel(pad = true) {
        Text("Jugadores no disponibles", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = C.fg)
        Small(msg, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        Btn("Reintentar", "primary", full = true) { Cloud.loadCatalog() }
        Btn("Cerrar sesión", full = true) { Cloud.signOut() }
    }
}

// ---------- autenticación ----------
private object AuthF { var mode by mutableStateOf("login"); var err by mutableStateOf(""); var busy by mutableStateOf(false); var mail by mutableStateOf(""); var name by mutableStateOf(""); var pass by mutableStateOf("") }

@Composable
private fun ViewAuth() { UiState.ver;
    val reg = AuthF.mode == "register"
    Box(Modifier.fillMaxWidth().padding(top = 18.dp), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.logo), "Helios Fantasy DWT", Modifier.size(150.dp)) }
    Text("Tu LaLiga entre amigos", color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp))
    Panel(pad = true) {
        Text(if (reg) "Crear cuenta" else "Entrar", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 28.sp, color = C.fg)
        Small(if (reg) "Con tu cuenta podrás crear ligas y unirte a las de tus amigos." else "Entra con tu cuenta para ver tus ligas.", modifier = Modifier.padding(top = 4.dp))
        if (reg) { FieldLabel("Tu nombre en la liga"); Inp(AuthF.name, { AuthF.name = it }, max = 16) }
        FieldLabel("Correo"); Inp(AuthF.mail, { AuthF.mail = it }, kb = androidx.compose.ui.text.input.KeyboardType.Email)
        FieldLabel("Contraseña"); Inp(AuthF.pass, { AuthF.pass = it }, kb = androidx.compose.ui.text.input.KeyboardType.Password, pass = true)
        ErrTxt(AuthF.err)
        Btn(if (AuthF.busy) "Un momento…" else if (reg) "Crear cuenta" else "Entrar", "primary", full = true, enabled = !AuthF.busy) { doAuth() }
        Btn(if (reg) "Ya tengo cuenta" else "Crear una cuenta nueva", full = true) { AuthF.mode = if (reg) "login" else "register"; AuthF.err = "" }
        LinkBtn("Política de privacidad") { Ui.open { PrivacyText() } }
        if (!reg) LinkBtn("He olvidado la contraseña") { resetPass() }
    }
}
private fun doAuth() {
    val reg = AuthF.mode == "register"
    val mail = AuthF.mail.trim(); val pass = AuthF.pass; val name = AuthF.name.trim()
    if (reg && name.isEmpty()) { AuthF.err = "Escribe tu nombre."; return }
    if (mail.isEmpty() || pass.isEmpty()) { AuthF.err = "Escribe tu correo y tu contraseña."; return }
    AuthF.busy = true; AuthF.err = ""
    if (reg) {
        Cloud.pendingName = name
        Cloud.auth.createUserWithEmailAndPassword(mail, pass).addOnSuccessListener { r ->
            r.user?.updateProfile(com.google.firebase.auth.userProfileChangeRequest { displayName = name })?.addOnCompleteListener { S.user?.let { it.name = name }; render() }
            AuthF.busy = false; AuthF.pass = ""
        }.addOnFailureListener { e -> AuthF.busy = false; AuthF.err = fbErr(e) }
    } else {
        Cloud.auth.signInWithEmailAndPassword(mail, pass).addOnSuccessListener { AuthF.busy = false; AuthF.pass = "" }.addOnFailureListener { e -> AuthF.busy = false; AuthF.err = fbErr(e) }
    }
}
private fun resetPass() {
    val mail = AuthF.mail.trim()
    if (mail.isEmpty()) { AuthF.err = "Escribe tu correo arriba y vuelve a pulsar."; return }
    Cloud.auth.sendPasswordResetEmail(mail).addOnSuccessListener { AuthF.err = ""; toast("Te hemos enviado un correo para cambiar la contraseña") }.addOnFailureListener { e -> AuthF.err = fbErr(e) }
}

// ---------- menú ----------
fun sheetMenu() = Ui.open {
    SheetTitle("Menú")
    Column(Modifier.padding(top = 8.dp)) {
        fun go(t: String) { S.vm = null; S.tab = t; Ui.close(); render() }
        if (S.user != null) MenuRow("Mi perfil", "Tu foto, equipo favorito, modo claro u oscuro y cuenta") { go("perfil") }
        if (S.user != null) MenuRow("🆔 Carnet de mánager", "Tu categoría, tu carrera y cómo subir") { sheetCarnet() }
        if (S.user != null && S.lg.id != null) MenuRow("⚽ Tanda de penaltis", "Minijuego: sé el rey del penalti del mes en tu liga") { Pk.openGame() }
        if (REAL && withCmp("copa") { copaCfg() } != null) MenuRow("🏆 Copa", "Cuadro y tu próximo cruce") { go("copa") }
        if (REAL && withCmp("cl") { copaCfg() } != null) MenuRow("⭐ Champions", "Cuadro y tu próximo cruce") { go("cl") }
        if (REAL && S.lg.id != null) MenuRow("⚔️ Liga de ligas", "Tu liga contra otras ligas") { go("ll") }
        if (S.lg.id != null) MenuRow("Ajustes de la liga", "Reglas, código de invitación y fórmula de puntos de " + S.lg.name) { go("set") }
        MenuRow("Mis ligas", "Cambiar de liga, crear o unirte con código") { go("leagues") }
        if (S.lg.id != null) MenuRow("Invitar amigos", "Copiar el código " + S.lg.code) { Ui.copy(inviteText(), "Invitación copiada") }
        MenuRow("📖 Cómo se juega", "Puntos, mercado, cláusulas y competiciones") { sheetGuide() }
        MenuRow("🌐 Presentación y descarga", "La página para enseñar Helios Fantasy e invitar a tus amigos") {
            try { Ui.ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://daniviaworld.github.io/HeliosFantasy/landing/")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            catch (e: Exception) { Ui.copy("https://daniviaworld.github.io/HeliosFantasy/landing/", "Enlace copiado") }
        }
        val sn = supNew()
        MenuRow("📩 Soporte y contacto" + (if (sn > 0) " 🔴" else ""), if (sn > 0) "Tienes " + (if (sn == 1) "una respuesta nueva" else "$sn respuestas nuevas") else "Cuéntanos un fallo, una idea o una duda") { sheetSupport() }
        if (S.user != null) MenuRow("Cerrar sesión", S.user!!.email, last = true) { Ui.close(); Cloud.signOut() }
    }
}
@Composable
fun MenuRow(n: String, sub: String, last: Boolean = false, onClick: () -> Unit) =
    Prow(onClick, null, { PName(n) }, { Small(sub, size = 12.5.sp) }, { Text("›", color = C.muted, fontSize = 20.sp) }, last)
fun inviteText() = "Únete a mi liga «" + S.lg.name + "» en Helios Fantasy DWT con el código " + S.lg.code

// ---------- mis ligas ----------
@Composable
private fun ViewLeagues() { UiState.ver;
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.logo), "Helios Fantasy DWT", Modifier.size(150.dp).shadow(24.dp, RoundedCornerShape(34.dp), ambientColor = Color(0xFFFF9A1F), spotColor = Color(0xFFFF9A1F)).clip(RoundedCornerShape(34.dp)).border(1.5.dp, Color(0x66FFD23F), RoundedCornerShape(34.dp)))
    }
    H2("Mis ligas")
    Small("Crea una liga con tus amigos o únete con un código.", modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Btn("Crear liga", "primary", modifier = Modifier.weight(1f)) { sheetCreate() }
        Btn("Unirme con código", modifier = Modifier.weight(1f)) { sheetJoin() }
    }
    if (S.leagues.isNotEmpty()) {
        Section("Tus ligas (" + S.leagues.size + ")") {
            for (l in S.leagues) {
                val cur = l.id == S.lg.id
                val r = RoundedCornerShape(20.dp)
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(r).background(C.surface).border(1.dp, C.line, r)
                    .let { if (cur) it.drawBehind { drawRect(SunBrush, size = androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx())) } else it }
                    .clickable { Cloud.cloudEnter(l.id!!) }.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(l.name, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = C.fg, modifier = Modifier.weight(1f, false))
                        if (l.admin) Tag("Admin", "ok"); if (cur) Tag("Actual")
                    }
                    Gap(10)
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        if (cur) {
                            val sm = liveSum()
                            Stat(sm.first.toString() + "/" + sm.second, "Posición"); Stat(num(sm.third), "Puntos"); Stat(fmt(S.cash), "Saldo")
                        } else Stat(maxOf(1, l.n).toString(), if (l.n <= 1) "Mánager" else "Mánagers")
                    }
                }
                if (l.admin) Btn("Eliminar liga para todos", "danger", full = false, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Ui.confirm("¿Eliminar la liga «" + l.name + "» para todos sus mánagers? Se borran plantillas, mercado y mensajes. No se puede deshacer.") { Cloud.cloudDeleteLeague(l.id!!) }
                } else Btn("Abandonar liga", "danger", modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Ui.confirm("¿Abandonar la liga «" + l.name + "»? Perderás tu plantilla en ella.") { Cloud.cloudLeaveLeague(l.id!!) }
                }
            }
        }
    } else Text("Todavía no estás en ninguna liga. Crea la tuya o únete con el código que te dé un amigo.", color = C.muted, modifier = Modifier.padding(top = 18.dp))
    S.user?.let { u ->
        Section("Tu cuenta") {
            Panel(pad = true) {
                Text(u.name, fontWeight = FontWeight.Bold, color = C.fg); Small(u.email)
                Btn("Cerrar sesión", full = true) { Cloud.signOut() }
            }
        }
    }
}
@Composable fun Stat(v: String, l: String, color: Color = C.fg) { UiState.ver;
    Column { Big(v, 20.sp, color); Small(l, size = 12.sp) }
}

private fun sheetCreate() = Ui.open {
    var name by remember { mutableStateOf("") }; var budget by remember { mutableStateOf("40") }; var src by remember { mutableStateOf("helios") }
    var cap by remember { mutableStateOf(true) }; var start by remember { mutableStateOf("random") }; var clause by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    SheetTitle("Crear liga")
    Small("Serás el administrador y podrás cambiar las reglas. Al crearla se genera un código para invitar a tus amigos.")
    FieldLabel("Nombre de la liga"); Inp(name, { name = it }, ph = "Por ejemplo, Los del grupo", max = 24)
    FieldLabel("Presupuesto inicial, en millones"); Inp(budget, { budget = it }, kb = androidx.compose.ui.text.input.KeyboardType.Decimal)
    Small("Escribe los millones que quieras. Puedes cambiarlo después en Ajustes.", modifier = Modifier.padding(top = 6.dp))
    FieldLabel("Origen de los puntos"); Pick(listOf("helios" to "Fórmula Helios", "sofascore" to "Sofascore (no oficial)", "manual" to "Introducción manual"), src) { src = it }
    FieldLabel("Capitán (puntúa doble)"); Pick(listOf("si" to "Sí, cada mánager elige capitán", "no" to "No"), if (cap) "si" else "no") { cap = it == "si" }
    FieldLabel("Reparto inicial"); Pick(listOf("random" to "Plantilla aleatoria para cada mánager", "draft" to "Draft: elegís por turnos"), start) { start = it }
    Small("En el draft empezáis sin jugadores y el administrador lo inicia cuando estéis todos.", modifier = Modifier.padding(top = 6.dp))
    FieldLabel("Clausulazos"); Pick(listOf("si" to "Sí", "no" to "No"), if (clause) "si" else "no") { clause = it == "si" }
    Small("Puedes cambiar estas dos reglas después en Ajustes.", modifier = Modifier.padding(top = 6.dp))
    ErrTxt(err)
    Btn("Crear liga", "primary", full = true, enabled = !busy) {
        val n = name.trim(); val b = jsParseFloat(budget.replace(',', '.'))
        if (n.isEmpty()) { err = "Ponle un nombre a la liga."; return@Btn }
        if (!(b > 0)) { err = "Escribe un presupuesto válido."; return@Btn }
        busy = true; err = ""
        Cloud.cloudCreate(n, b.toLong(), src, cap, clause, start) { e -> busy = false; err = e }
    }
}
fun sheetCreated() = Ui.open {
    val l = S.lg
    SheetTitle("Liga creada")
    Small("Eres el administrador de «" + l.name + "».")
    Gap(12)
    Panel(pad = true) { Small("Código de acceso"); Big(l.code, 34.sp, C.accentText) }
    Small("Pásalo a tus amigos. Se unen desde Mis ligas, con «Unirme con código».", modifier = Modifier.padding(top = 10.dp))
    Btn("Copiar invitación", "primary", full = true) { Ui.copy(inviteText(), "Invitación copiada") }
    Btn("Entrar a la liga", full = true) { Ui.close() }
}
private fun sheetJoin() = Ui.open {
    var code by remember { mutableStateOf("") }; var err by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    SheetTitle("Unirme con código")
    Small("Pídele el código al administrador de la liga.")
    FieldLabel("Código de la liga"); Inp(code, { code = it.uppercase() }, ph = "HELIOS-XXXX", max = 11)
    ErrTxt(err)
    Btn("Unirme", "primary", full = true, enabled = !busy) {
        val c = code.trim().uppercase().let { if (Regex("^[A-Z0-9]{4}$").matches(it)) "HELIOS-$it" else it }
        if (!Regex("^HELIOS-[A-Z0-9]{4}$").matches(c)) { err = "El código tiene el formato HELIOS-XXXX."; return@Btn }
        busy = true; err = ""
        Cloud.cloudJoin(c, { Ui.close() }) { e -> busy = false; err = e }
    }
}

/** Selector como el <select> de la web. */
@Composable
fun Pick(opts: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) { UiState.ver;
    var open by remember { mutableStateOf(false) }
    val r = RoundedCornerShape(14.dp)
    Box(Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(r).background(if (C.dark) Color.White.copy(alpha = 0.05f) else Color(0xFFF7F9FF)).border(1.dp, C.line, r).clickable { open = true }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(opts.firstOrNull { it.first == sel }?.second ?: "", color = C.fg, fontSize = 17.sp, modifier = Modifier.weight(1f)); Text("▾", color = C.muted)
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }, Modifier.background(C.surface)) {
            for ((k, l) in opts) androidx.compose.material3.DropdownMenuItem(text = { Text(l, color = if (k == sel) C.hot else C.fg) }, onClick = { open = false; onSel(k) })
        }
    }
}

/** Alturas medidas (px) del menú inferior y del marcador flotante, para que nada tape nada. */
object BotH { val nav = mutableIntStateOf(0); val cpl = mutableIntStateOf(0) }

@Composable
fun botPad(): androidx.compose.ui.unit.Dp {
    val d = androidx.compose.ui.platform.LocalDensity.current
    val n = remember(UiState.ver) { cplCount() }
    val nav = with(d) { BotH.nav.intValue.toDp() }
    val cpl = if (n > 0) with(d) { BotH.cpl.intValue.toDp() } else 0.dp
    // mínimo los valores de antes; si el menú o el marcador miden más (barra de Android, letra grande), se suma
    val old = when (n) { 0 -> 120.dp; 1 -> 176.dp; else -> 214.dp }
    return maxOf(old, nav + cpl + (if (n > 0) 8.dp else 0.dp) + 24.dp)
}
