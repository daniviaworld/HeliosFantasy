package com.daniviaworld.helios

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.Instant

/** Arranca la app con una liga sintética del tamaño de la real y recorre todas las pantallas. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class SmokeTest {
    @get:Rule val rule = createComposeRule()

    private fun t(label: String, f: () -> Unit) { val a = System.nanoTime(); f(); println("TIEMPO " + label + ": " + (System.nanoTime() - a) / 1_000_000 + " ms") }

    private val teams = (0 until 20).map { "T" + ('A' + it) }
    private fun catalog(): Map<String, Any?> {
        val pos = listOf("POR", "DEF", "DEF", "DEF", "DEF", "DEF", "DEF", "DEF", "DEF", "MED", "MED", "MED", "MED", "MED", "MED", "MED", "MED", "DEL", "DEL", "DEL", "DEL", "DEL", "POR", "POR", "MED", "DEF", "DEL", "MED", "DEF")
        val players = ArrayList<Map<String, Any?>>(); var a = 1000L
        for (tc in teams) {
            for ((i, p) in pos.withIndex()) players.add(mapOf("a" to a++, "n" to "Jugador $a", "t" to tc, "p" to p, "v" to (1.0 + (a % 40)) / 1.0, "num" to (i + 1).toLong()))
            players.add(mapOf("a" to -(a++), "n" to "Míster $tc", "t" to tc, "p" to "ENT", "v" to 3.0, "num" to 0L))
        }
        return mapOf("season" to "2026", "teams" to teams.mapIndexed { i, c -> mapOf("c" to c, "n" to "Equipo $c", "i" to (500L + i)) }, "players" to players, "updatedAt" to com.google.firebase.Timestamp.now())
    }
    private val DONE = 14
    private fun fixtures(): Map<String, Any?> {
        val ms = ArrayList<Map<String, Any?>>(); val base = Instant.now().toEpochMilli() - DONE * 7L * 86400000 - 86400000
        for (r in 1..38) for (k in 0 until 10) {
            val h = teams[(k + r) % 20]; val aw = teams[(19 - k + r) % 20]
            val d = Instant.ofEpochMilli(base + (r - 1) * 7L * 86400000 + k * 3600000L).toString()
            val st = if (r <= DONE) "post" else if (r == DONE + 1 && k < 4) "in" else "pre"
            ms.add(mapOf("id" to "m$r-$k", "h" to h, "a" to aw, "hn" to "Equipo $h", "an" to "Equipo $aw", "d" to d, "st" to st, "hs" to (if (st != "pre") (k % 3).toLong() else null), "as" to (if (st != "pre") (k % 2).toLong() else null), "r" to r.toLong()))
        }
        return mapOf("season" to "2026", "round" to (DONE + 1).toLong(), "matches" to ms)
    }
    private fun points(cat: Map<String, Any?>): Map<String, Any?> {
        val pl = HashMap<String, Any?>(); val coach = HashMap<String, Any?>()
        for (p0 in listOf0(cat["players"])) { val p = mapOf0(p0); val j = (1..DONE).associate { it.toString() to ((numL(p["a"])!! + it) % 13 - 2) }
            if (p["p"] == "ENT") coach[p["t"] as String] = mapOf("j" to j) else pl[numL(p["a"]).toString()] = mapOf("j" to j) }
        return mapOf("pl" to pl, "coach" to coach, "updatedAt" to com.google.firebase.Timestamp.now())
    }

    @Before fun setUp() { Fx.on = false
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(ctx).isEmpty()) FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder().setApiKey("x").setApplicationId("1:1:android:1").setProjectId("test-helios").build())
        Prefs.init(ctx); Ui.ctx = ctx
    }

    @Test fun pantallaCargando() {
        // 1) sin sesión: pantalla de acceso
        S.authReady = true; S.user = null; REAL = false
        rule.setContent { App() }
        rule.waitForIdle()
        rule.onAllNodesWithText("Entrar")[0].assertExists()
        // 2) llega la sesión: debe pasar a "Cargando jugadores"
        S.user = User("me", "Yo", "yo@test.es"); render(); rule.waitForIdle()
        rule.onNodeWithText("Cargando jugadores de LaLiga…").assertExists()
        // 3) llegan los jugadores y los puntos: la pantalla de carga debe desaparecer
        val cat = catalog(); applyCatalog(cat); FIX = parseFix(fixtures()); PTS = points(cat); applyPoints()
        S.leagues = emptyList(); S.tab = "leagues"; render(); rule.waitForIdle()
        rule.onAllNodesWithText("Cargando jugadores de LaLiga…").assertCountEquals(0)
        rule.onAllNodesWithText("Mis ligas")[0].assertExists()
        println("CARGANDO OK: la pantalla cambia al llegar los datos")
    }

    @Test fun arrancaYRecorrePantallas() {
        val cat = catalog()
        t("applyCatalog") { applyCatalog(cat) }
        t("parseFix") { FIX = parseFix(fixtures()) }
        PTS = points(cat)
        LIVE = mapOf("m" to (0 until 4).associate { "m${DONE + 1}-$it" to mapOf("r" to (DONE + 1).toLong(), "hs" to 1L, "as" to 0L, "pl" to mapOf("1005" to 4L), "coach" to emptyMap<String, Any?>()) })
        t("applyPoints") { applyPoints() }
        println("LAST=$LAST CUR=$CUR P=${P.size}")
        S.authReady = true; S.user = User("me", "Yo", "yo@test.es")
        val rules = mergeRules(mapOf("budget" to 100L,
            "copa" to mapOf("on" to true, "uids" to (listOf("me") + (1..7).map { "u$it" }), "rounds" to listOf(10L, 12L, 14L, 16L), "seed" to 12345L),
            "cl" to mapOf("on" to true, "fmt" to "groups", "uids" to (listOf("me") + (1..7).map { "u$it" }), "rounds" to listOf(9L, 11L, 13L, 15L, 17L, 19L), "seed" to 999L)))
        S.leagues = listOf(LeagueRef("L1", "Liga de prueba", true, "HELIOS-TEST", 8)); S.lg = S.leagues[0]
        rule.setContent { App() }
        rule.waitForIdle()
        t("leagueInit") { Cloud.leagueInit(rules) }
        val rv = ArrayList<Rv>()
        t("rivales") { for (i in 1..7) { val p = HashMap(Cloud.genMember(100.0, false)); p["name"] = "Rival $i"; p["rp"] = (1..DONE).associate { it.toString() to (40L + i * 3 + it) }; p["tot"] = 600L + i; rv.add(Cloud.rvOf("u$i", p)) } }
        S.rv = rv; S.rsLoaded = true; S.mLoaded = true; S.r0 = 1
        t("settleRounds") { settleRounds() }
        Cloud.loadingLeague = false
        for (tab in listOf("liga", "team", "market", "home", "set", "perfil", "copa", "cl", "leagues", "liga")) {
            t("pantalla $tab") { S.tab = tab; render(); rule.waitForIdle(); ShadowLooper.idleMainLooper() }
        }
        t("cara a cara") { S.tab = "liga"; S.vm = S.rv[0].n; S.vt = "vs"; render(); rule.waitForIdle() }
        S.vm = null; S.vt = "squad"
        t("sala de trofeos") {
            val T = trophies(medOf(S.rv[0].uid)); check(T.size == 10 && T.all { it.cur in 0..it.max && it.lab.isNotEmpty() }) { "trofeos sin progreso" }
            S.tab = "perfil"; render(); Ui.troU = S.user!!.uid; rule.waitForIdle(); Ui.troZ = 0; rule.waitForIdle()
            Ui.troU = S.rv[0].uid; Ui.troZ = 9; rule.waitForIdle(); Ui.troZ = null; Ui.troU = null; rule.waitForIdle()
        }
        t("resumen y quiniela") { S.tab = "home"; S.atab = "sum"; render(); rule.waitForIdle(); pdSet(S.rv[0].uid); rule.waitForIdle() }
        t("quiniela ida y vuelta") {
            S.pd = linkedMapOf("15" to "u1"); S.pdT = 5L
            val p = payload(); check(p["pd"] is Map<*, *> && p["pdT"] == 5L) { "payload sin pd" }
            S.pd = LinkedHashMap(); S.pdT = 0L; check(applyMember(p)) { "applyMember falló" }
            check(S.pd["15"] == "u1" && S.pdT == 5L) { "pd no vuelve: " + S.pd }
            val g = Cloud.genMember(100.0, false); check((g["pd"] as Map<*, *>).isEmpty()) { "genMember copia la quiniela" }
        }
        S.pd = LinkedHashMap(); S.pdT = 0L
        t("gaceta") { Ui.newsR = LAST; render(); rule.waitForIdle() }
        Ui.newsR = null
        t("anuncio") { annShow(annList("copa").first().r, false, false, "copa"); rule.waitForIdle() }
        Ui.annOpen = null
        t("anuncio cl") { annShow(annList("cl").first().r, false, false, "cl"); rule.waitForIdle() }
        Ui.annOpen = null
        t("ficha jugador") { sheetPlayer(S.squad[0]); rule.waitForIdle() }
        Ui.close(); rule.waitForIdle()
        println("OK: todas las pantallas se pintaron")
    }
}
