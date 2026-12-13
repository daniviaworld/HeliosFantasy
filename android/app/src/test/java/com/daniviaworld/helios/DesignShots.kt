package com.daniviaworld.helios

import androidx.compose.foundation.layout.requiredWidth
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Genera una liga de prueba (la guarda en dataset.json para la web) y saca una captura de cada pantalla de la app.
 * Se ejecuta a mano: DS_DIR=/ruta gradle testDebugUnitTest --tests '*DesignShots*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [33], qualifiers = "w390dp-h2400dp-xhdpi")
class DesignShots {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val dir = File(System.getenv("DS_DIR") ?: "build/design")

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(ctx).isEmpty()) FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder().setApiKey("x").setApplicationId("1:1:android:1").setProjectId("test-helios").build())
        Prefs.init(ctx); Ui.ctx = ctx
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        FileOutputStream(File(dir, "app-$name.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun capturas() {
        if (System.getenv("DS_DIR") == null) return
        dir.mkdirs()
        val cat = Fake.catalog(); val fx = Fake.fixtures(); val pts = Fake.points(cat); val live = Fake.live(); val rules = Fake.rules()
        // ---- documentos de Firestore ----
        applyCatalog(cat); FIX = parseFix(fx); PTS = pts; LIVE = live; applyPoints()
        S.authReady = true; S.user = User("me", "Dani", "dani@test.es")
        val lgDoc = mapOf("name" to "Liga Helios", "adminUid" to "me", "code" to "HELIOS-7K2P", "memberUids" to (listOf("me") + (1..7).map { "u$it" }), "rules" to rules)
        S.leagues = listOf(LeagueRef("L1", "Liga Helios", true, "HELIOS-7K2P", 8)); S.lg = S.leagues[0]
        Cloud.leagueInit(mergeRules(rules)); S.fav = "BET"
        val names = listOf("Javi", "Lucía", "Marcos", "Sara", "Pablo", "Irene", "Rubén")
        val favs = listOf("RMA", "ATM", "", "SEV", "BAR", "VAL", "ATH")
        val members = LinkedHashMap<String, Map<String, Any?>>()
        for (i in 1..7) {
            val p = LinkedHashMap(Cloud.genMember(100.0, false)); p["uid"] = "u$i"; p["name"] = names[i - 1]; p["fav"] = favs[i - 1]
            val rp = (1..Fake.DONE).associate { it.toString() to (38L + ((i * 11 + it * 7) % 35)) }; p["rp"] = rp; p["tot"] = rp.values.sum(); p["r0"] = 1L
            p["j"] = rp[Fake.DONE.toString()]; members["u$i"] = p
        }
        S.rv = members.map { (u, x) -> Cloud.rvOf(u, x) }
        S.rsLoaded = true; S.mLoaded = true; S.r0 = 1
        settleRounds(); S.saved = true
        members["me"] = payload()
        run { // bajas de prueba (lesión, duda y sanción) para comparar las marcas con la web
            val sq = listOf0(members["me"]!!["squad"]).mapNotNull { numL(it) }
            val inj = linkedMapOf<String, Any?>(sq[0].toString() to mapOf("s" to "Out", "n" to "Rodilla"), sq[3].toString() to mapOf("s" to "Duda", "n" to "Tobillo"))
            val sus = linkedMapOf<String, Any?>(sq[5].toString() to mapOf("k" to "roja", "r" to (Fake.DONE + 1).toLong()), sq[0].toString() to mapOf("k" to "roja", "r" to (Fake.DONE + 1).toLong()))
            rules["inj"] = inj; rules["sus"] = sus; S.rules["inj"] = inj; S.rules["sus"] = sus
        }
        val free = P.map { it.a }.filter { a -> members.values.none { m -> listOf0(m["squad"]).any { numL(it) == a } } }
        val mkt = mapOf("end" to (Fake.now + 9 * 3600000L), "round" to 5L, "values" to emptyMap<String, Any?>(), "listings" to free.filter { it > 0 }.take(16) + free.filter { it < 0 }.take(2))
        S.mkt = mkt; applyMarket()
        val news = listOf(
            mapOf("k" to "fichaje", "ts" to Fake.now - 3600000, "x" to names[1] + " ficha a " + P[30].n + " por 4.250.000 €", "a" to P[30].a),
            mapOf("k" to "clausula", "ts" to Fake.now - 7200000, "x" to names[3] + " paga la cláusula de " + P[55].n + " (8.100.000 €)", "a" to P[55].a),
            mapOf("k" to "jornada", "ts" to Fake.now - 86400000, "x" to "Jornada " + Fake.DONE + " cerrada. Gana " + names[4] + "."))
        S.news = news.map { NewsIt(it["k"] as String, it["ts"] as Long, it["x"] as String, false, it["a"] as Long?) } + NewsIt("jornada", -1, "Bienvenido a «Liga Helios». Código de la liga: HELIOS-7K2P.")
        S.act = S.news.filter { it.ts > 0 }
        // dataset para la web
        val ds = linkedMapOf<String, Any?>("now" to Fake.now, "user" to mapOf("uid" to "me", "displayName" to "Dani", "email" to "dani@test.es"),
            "docs" to linkedMapOf<String, Any?>("catalog/main" to cat, "catalog/fixtures" to fx, "points/season" to pts, "points/live" to live,
                "leagues/L1" to lgDoc, "leagues/L1/market/state" to mkt) .apply {
                    for ((u, m) in members) put("leagues/L1/members/$u", m)
                    news.forEachIndexed { i, n -> put("leagues/L1/news/n$i", n) }
                })
        File(dir, "dataset.json").writeText(toJson(ds))
        // ---- capturas ----
        Cloud.loadingLeague = false
        newsMark(LAST); for (k in listOf("copa", "cl")) { Prefs.set(annKey(k), "99"); Prefs.set(annKey(k) + ".s", "99") }
        Intro.splash = System.getenv("DS_ANIM") != null; Fx.on = false
        if (System.getenv("DS_ANIM") != null || System.getenv("DS_SKINS") != null) { org.robolectric.RuntimeEnvironment.setQualifiers("w390dp-h844dp-xhdpi"); rule.activityRule.scenario.recreate(); rule.mainClock.autoAdvance = System.getenv("DS_ANIM") == null }
        // DS_NARROW: móvil de 360 dp con letra del sistema grande (fontScale 1.3)
        if (System.getenv("DS_BX") != null) { org.robolectric.RuntimeEnvironment.setQualifiers("w390dp-h1900dp-xhdpi"); rule.activityRule.scenario.recreate() }
        if (System.getenv("DS_NARROW") != null) rule.setContent {
            val cf = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current).apply { screenWidthDp = 360 }
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides cf, androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 1.3f)) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.requiredWidth(androidx.compose.ui.unit.Dp(360f))) { App() }
            }
        } else rule.setContent { App() }
        // DS_MF: ficha propia con el botón "Mi fichaje" (y valor largo para ver que "Puntos"/"Media" no se parten)
        if (System.getenv("DS_MF") != null) {
            val fid = S.squad.filter { P[it].p != "ENT" }.maxByOrNull { VAL[it] }!!; VAL[fid] = 15.91
            sheetPlayer(fid); render(); shot("mf-ficha"); Ui.close(); render()
            val other = P.indices.first { !S.squad.contains(it) && P[it].p != "ENT" }; sheetPlayer(other); render(); shot("mf-ajeno"); Ui.close(); return
        }
        // DS_BX: puntos con entrenador + banquillo + cambio automático (propio y rival)
        if (System.getenv("DS_BX") != null) {
            val r = roundsDone().last(); val mc = myCur(); val bn = mc.bn ?: emptyList()
            fun line(b: Long) = mc.rl?.get(b.toString()) ?: P[fromA(b)!!].p
            val pos = POS.first { q -> bn.any { line(it) == q } && (mc.lu[q] ?: emptyList()).any { it != null } }
            val head = fromA(bn.first { line(it) == pos })!!; val out = fromA(mc.lu[pos]!!.first { it != null }!!)!!
            P[head].jp = P[head].jp + (r to 6); P[out].jp = P[out].jp - r
            if (bn.size > 1) { val o2 = fromA(bn.last())!!; if (o2 != head) P[o2].jp = P[o2].jp - r }
            val o = LinkedHashMap<String, Elig>(); o[S.user!!.uid] = Elig(false, false, mc.lu, mc.co, mc.cp, bn, mc.rl)
            val rv = S.rv[0]; o[rv.uid] = Elig(false, false, mc.lu, mc.co, mc.cp, bn, mc.rl)
            S.rsnap = S.rsnap + (r to o); S.ptsR = r
            S.tab = "team"; S.ttab = "pts"; render(); shot("bx-mio")
            S.tab = "liga"; S.vm = rv.n; S.vt = "pts"; S.vr = r; render(); shot("bx-rival"); return
        }
        if (System.getenv("DS_PITCH") != null) { clubRefresh()
            val nuevos = listOf("rombos", "atardecer", "lluvia", "galaxia", "gala", "playa", "pixel", "roja", "punk", "cuantico").map { "helios" to it }
            for ((sk, pk) in if (System.getenv("DS_PITCH") == "nuevos") nuevos else listOf("helios" to "auto", "estadio" to "auto", "retro" to "auto", "neon" to "auto", "copa" to "auto", "club" to "auto", "minimal" to "auto", "holo" to "auto", "invierno" to "auto", "neon" to "clasico", "helios" to "sol")) {
                Th.skin = sk; Th.mode = "dark"; Th.pitch = pk; S.tab = "team"; S.vm = null; render(); shot("pitch-$sk-$pk")
            }
            Th.skin = "helios"; Th.pitch = "auto"; S.tab = "perfil"; render(); shot("pitch-perfil"); return
        }
        if (System.getenv("DS_SKINS") != null) { clubRefresh()
            for (sk in listOf("estadio", "retro", "neon", "copa", "club", "minimal", "light")) {
                if (sk == "light") { Th.skin = "helios"; Th.mode = "light" } else { Th.skin = sk; Th.mode = "dark" }
                for (tab in listOf("liga", "team", "market")) { S.tab = tab; S.vm = null; render(); shot("skin-$sk-$tab") }
            }
            Th.skin = "helios"; Th.mode = "dark"; return
        }
        if (System.getenv("DS_ANIM") != null) {
            var at = 0L
            fun frame(name: String, ms: Long) { rule.mainClock.advanceTimeBy(ms - at); at = ms; shot(name) }
            S.tab = "liga"; render()
            for (ms in listOf(400L, 900L, 1300L, 1800L, 2600L, 3300L)) frame("anim-splash-$ms", ms)
            rule.mainClock.advanceTimeBy(1500); Intro.splash = false
            for (k in listOf("cl", "copa", "ll")) {
                clIntroGo(k); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(16); at = 0
                for (ms in if (k == "ll") listOf(650L, 800L, 1400L, 3000L) else listOf(400L, 900L, 1500L, 2400L)) frame("anim-$k-$ms", ms)
                rule.mainClock.advanceTimeBy(2000); Intro.cl = null
            }
            run { // tarjeta de «NUEVO FICHAJE»
                val sid = S.squad.first { P[it].p != "ENT" }
                Ui.signId = sid; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(16); at = 0
                for (ms in listOf(250L, 450L, 1500L)) frame("anim-sign-$ms", ms)
                Ui.signId = null; File(dir, "sign.txt").writeText(sid.toString())
            }
            run { // sala de trofeos: entrada animada y trofeo de cerca
                S.tab = "perfil"; render(); val tm = medOf("me"); tm.run = 3; tm.at["run"] = 9; tm.big = 2; tm.at["big"] = 5; tm.lead = 1; tm.at["lead"] = 11; tm.ad = 1; tm.at["ad"] = 12; tm.cup = 1
                Fx.on = true; Ui.troU = "me"; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(16); at = 0
                for (ms in listOf(250L, 700L, 1000L, 1400L, 2100L, 3600L)) frame("anim-tro-$ms", ms)
                Ui.troZ = 0; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(16); at = 0; frame("anim-tro-zoom0", 900L)
                Ui.troZ = 1; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(16); at = 0; frame("anim-tro-zoom1", 900L)
                Ui.troZ = null; Ui.troU = null; Fx.on = false
            }
            rule.mainClock.autoAdvance = true
            return
        }
        for (tab in listOf("liga", "team", "market", "home", "set", "perfil", "copa", "cl", "leagues")) { S.tab = tab; S.vm = null; render(); shot(tab) }
        run { // sala de trofeos completa (sin animaciones) y de cerca
            val tm = medOf("me"); tm.run = 3; tm.at["run"] = 9; tm.big = 2; tm.at["big"] = 5; tm.lead = 1; tm.at["lead"] = 11; tm.ad = 1; tm.at["ad"] = 12; tm.cup = 1
            S.tab = "perfil"; render(); Ui.troU = "me"; render(); shot("tro"); Ui.troZ = 0; render(); shot("tro-zoom0"); Ui.troZ = 7; render(); shot("tro-zoom7")
            Ui.troZ = null; Ui.troU = null; render()
        }
        S.tab = "team"; S.ttab = "squad"; render(); shot("plantilla"); S.ttab = "lineup"
        S.tab = "liga"; S.sort = "j"; render(); shot("liga-jornada")
        S.sort = "val"; render(); shot("liga-valor")
        S.sort = "tot"; render()
        Ui.newsR = Fake.DONE; render(); shot("gaceta"); Ui.newsR = null
        annShow(annList("copa").first { it.r > LAST }.r, false, false, "copa"); render(); shot("anuncio-copa"); Ui.annOpen = null
        annShow(annList("cl").first { it.r > LAST }.r, false, false, "cl"); render(); shot("anuncio-cl"); Ui.annOpen = null
        run { Reveal.show(); render(); shot("presentacion"); Reveal.on = false; render() }
        run { // elegir suplente: las bajas tienen que verse en las cartas del banquillo
            val pos = POS.filter { it != "POR" }.maxByOrNull { benchSorted(it).size }!!
            val old = S.rules["inj"]; val bn = benchSorted(pos)
            val inj = LinkedHashMap((old as? Map<String, Any?>) ?: emptyMap()); inj[P[bn[0]].a.toString()] = mapOf("s" to "Out", "n" to "Rodilla")
            S.rules["inj"] = inj; UiState.ver++
            sheetPick(pos, 0); render(); shot("suplentes"); Ui.close(); S.rules["inj"] = old
        }
        run { val fid = S.squad.filter { P[it].p != "ENT" }.maxByOrNull { VAL[it] }!!; File(dir, "ficha.txt").writeText(fid.toString()); sheetPlayer(fid); render(); shot("ficha"); rule.onNodeWithText("↻").performClick(); render(); shot("flip"); Ui.close() }
        S.tab = "liga"; S.vm = S.rv[0].n; S.vt = "vs"; render(); shot("vs"); S.vm = null; S.vt = "squad"
        S.tab = "home"; S.atab = "sum"; render(); shot("sum")
        S.tab = "home"; S.atab = "feed"; S.act = emptyList(); render(); shot("empty")
        run { // duelo en directo: foto de la jornada para todos, puntos en directo y capitán (igual que la prueba de la web)
            val r = CUR; val mc = myCur(); val o = LinkedHashMap<String, Elig>()
            o[S.user!!.uid] = Elig(false, false, mc.lu, mc.co, mc.cp, mc.bn, mc.rl)
            for (m in S.rv) o[m.uid] = Elig(false, false, m.lu, m.co, m.cp, null, null)
            S.rsnap = S.rsnap + (r to o)
            var k = 0
            for (m in coreFx().filter { it.r == r && it.st != "pre" }) for (pl in P) if (pl.t == m.h || pl.t == m.a) { k++; pl.lv = ((k * 7) % 11) - 2 }
            S.rules["cap"] = true
            S.tab = "team"; S.ttab = "pts"; render(); shot("team-live"); S.ttab = "lineup"
            Ui.duelK = cplTies().firstOrNull()?.k; render(); shot("duelo"); Ui.duelK = null; render()
        }
        run { // liga de ligas (mismos datos que la prueba de la web ll-t.js)
            val me = S.lg.id!!; val cur = CUR
            fun mk(b: Int): Map<String, Any?> { val o = HashMap<String, Any?>(); for (r in cur - 4 until cur) o[r.toString()] = Math.round((b + ((r * 7) % 11)) * 10.0) / 10.0; return o }
            LL.llc = listOf(
                mapOf("id" to "c1", "a" to me, "an" to "Liga Helios", "b" to "L2", "bn" to "Liga Benidorm", "by" to "me", "st" to "on", "r0" to (cur - 4).toLong()),
                mapOf("id" to "c2", "a" to "L3", "an" to "Los Galácticos", "b" to me, "bn" to "Liga Helios", "by" to "x", "st" to "on", "r0" to (cur - 3).toLong()),
                mapOf("id" to "c3", "a" to "L4", "an" to "Peña DWT", "b" to me, "bn" to "", "by" to "y", "st" to "pending"))
            LL.lls[me] = mapOf("name" to "Liga Helios", "n" to 8L, "avg" to mk(52), "live" to mapOf("r" to cur.toLong(), "avg" to 31.4, "n" to 8L))
            LL.lls["L2"] = mapOf("name" to "Liga Benidorm", "n" to 12L, "avg" to mk(49), "live" to mapOf("r" to cur.toLong(), "avg" to 35.2, "n" to 12L))
            LL.lls["L3"] = mapOf("name" to "Los Galácticos", "n" to 6L, "avg" to mk(55), "live" to mapOf("r" to cur.toLong(), "avg" to 22.8, "n" to 6L))
            S.tab = "liga"; S.vm = null; render(); shot("liga-ll")
            S.tab = "ll"; render(); shot("ll"); S.tab = "liga"; render()
        }
        run { // fila del fundador (marco de oro y corona)
            val old = FOUNDER_UIDS; FOUNDER_UIDS = old + S.user!!.uid
            S.tab = "liga"; S.vm = null; S.sort = "tot"; render(); shot("fundador"); FOUNDER_UIDS = old; render()
        }
        run { // el fundador visto por otro mánager, en modo valor (la etiqueta no se parte)
            val old = FOUNDER_UIDS; val u = S.rv.getOrNull(3)?.uid
            if (u != null) { FOUNDER_UIDS = old + u; S.tab = "liga"; S.vm = null; S.sort = "val"; render(); shot("fundador-otro"); FOUNDER_UIDS = old; S.sort = "tot"; render() }
        }
        run { // récords de la liga (sustituye a la carrera)
            S.tab = "liga"; S.vm = null; S.race = true; Rx.show = false; render(); shot("records"); S.race = false; render()
        }
        run { // menú, carnet de mánager (con sello de fundador) y soporte
            S.tab = "liga"; S.vm = null; render(); sheetMenu(); shot("menu")
            val old = FOUNDER_UIDS; FOUNDER_UIDS = old + S.user!!.uid
            sheetCarnet(); shot("carnet"); FOUNDER_UIDS = old
            Sup.list = listOf(mapOf("k" to "bug", "x" to "Al vender a un jugador el saldo no se actualizó hasta recargar.", "ts" to 1764950000000L, "st" to "done", "re" to "¡Gracias! Ya está arreglado en la versión 0.6.3.", "rts" to 1764990000000L))
            S.tab = "market"; sheetSupport(); shot("soporte"); Ui.close(); S.tab = "liga"; render()
            sheetGuide(); shot("guia"); rule.onNodeWithText("Qué suma y qué resta cada jugador").performClick(); render(); shot("guia-puntos")
            rule.onNodeWithText("Primas y cómo cambian los precios").performClick(); render(); shot("guia-dinero")
            rule.onNodeWithText("Competiciones entre mánagers").performClick(); render(); shot("guia-copa"); Ui.close(); render()
        }
        println("CAPTURAS EN " + dir.absolutePath)
    }
}
