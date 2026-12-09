package com.daniviaworld.helios

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.max
import kotlin.math.min

/*
 * Motor de la app: traducción directa de la lógica de index.html (mismos nombres de funciones).
 * Todo el estado vive aquí; las pantallas de Compose solo lo leen y llaman a estas funciones.
 * IMPORTANTE: el documento leagues/{id}/members/{uid} se guarda con payload() igual que la web.
 */

// ---------- modelo ----------
class Pl(val id: Int, val a: Long, val n: String, val t: String, val p: String, val v: Double, val num: Int, val x: Boolean = false, val b: Long = 0L, val pb: Boolean = false) {
    var jp: Map<Int, Int> = emptyMap()
    var pts: Int = 0
    var lv: Int = 0
    var f: IntArray = IntArray(5)
}

class Match(
    val id: String, val h: String?, val a: String?, val hn: String, val an: String, val d: String,
    var st: String, var hs: Any?, var aS: Any?, val r: Int?, val adv: Boolean
) { val t: Long = isoMs(d) }

class Fix(val season: String, val matches: MutableList<Match>)

class Listing(val id: Int, val seller: String, val uid: String? = null, var ask: Double? = null)

/** Lo que se ve de otro mánager (sin su dinero). También se usa para las filas de la clasificación. */
data class Rv(
    val uid: String, val n: String, val tot: Int, val j: Int, val v: Double, val pl: Int,
    val sq: List<Long>, val sell: Map<String, Double>, val lu: Map<String, List<Long?>>?,
    val co: Long?, val cp: Long?, val rp: Map<Int, Int>, val adv: Map<Int, Int>, val r0: Int?,
    val pm: Map<String, Any?>, val ph: String, val fav: String, val cup: String?, val cl: String?,
    val live: Boolean = false, val me: Boolean = false, val fnd: Boolean = false, val cash: Double = 0.0,
    val pd: Map<String, String> = emptyMap()
)

/** Una alineación: once por línea (ids a), entrenador, capitán, banquillo ordenado y posiciones. */
class LU(
    val lu: Map<String, List<Long?>>, val co: Long?, val cp: Long?,
    val bn: List<Long>? = null, val rl: Map<String, String>? = null, val snap: Boolean = false
)

/** Foto del servidor al empezar la jornada (rounds/{r}.elig[uid]). */
class Elig(val okFalse: Boolean, val neg: Boolean, val lu: Map<String, List<Long?>>?, val co: Long?, val cp: Long?, val bn: List<Long>?, val rl: Map<String, String>?)

class LeagueRef(val id: String?, val name: String, val admin: Boolean, val code: String, val n: Int)

class User(val uid: String, var name: String, val email: String)

// ---------- catálogo y datos globales ----------
var REAL = false
var P: List<Pl> = emptyList()
var VAL: DoubleArray = DoubleArray(0)
var HIST: Array<DoubleArray> = emptyArray()
var IDX: HashMap<Long, Int> = HashMap()
var TEAMN: Map<String, String> = emptyMap()
var TLOGO: Map<String, Long> = emptyMap()
var AVAIL: Map<String, Any?>? = null
var IDEAL: Map<String, Any?> = emptyMap()
var FIX: Fix? = null
var PTS: Map<String, Any?>? = null
var LIVE: Map<String, Any?>? = null
var LAST = 0
var CUR = 0
var lastPts = 0L

const val ASK_MAX = 1.25
const val DEAL_LOCK = 14 * 86400000L
const val CLAUSE_MULT = 1.5
const val SHIELD_MS = 48 * 3600000L
const val SHIELD_EVERY = 7 * 86400000L
const val SHIELD_WEEK = 2
/** Blindajes usados esta semana (lunes a domingo, hora de España) en esta liga: por los blindajes de pm y por shAt (el último). Igual que shUsed() de la web. */
fun shUsed(): Int {
    val wk = weekKeyC(now()); val ts = ArrayList<Long>()
    for (v in S.pm.values) { val e = v as? Map<*, *> ?: continue; val s = numL(e["s"]) ?: 0L; if (s > 0) { val t = s - SHIELD_MS; if (weekKeyC(t) == wk) ts.add(t) } }
    val a = S.shAt; if (a > 0 && weekKeyC(a) == wk && ts.none { kotlin.math.abs(it - a) < 50 }) ts.add(a)
    return ts.size
}
fun shTxt(): String { val n = SHIELD_WEEK - shUsed(); return if (n > 0) "Te " + (if (n == 1) "queda 1 blindaje" else "quedan $n blindajes") + " esta semana (de lunes a domingo)." else "Ya has usado tus $SHIELD_WEEK blindajes de esta semana. Se renuevan el lunes." }
/** Días de «Protección tras fichar» de la liga (14 por defecto). */
fun lockMsR(): Long = ((numD(S.rules["lockDays"]).takeIf { it > 0 } ?: 14.0) * 86400000L).toLong()
const val MULTIPOS = false
var FOUNDER_UIDS = listOf("i7UylKpfryc5g6HWMfAnlFU6M5I2")

/** Contador de redibujado: las pantallas lo leen y se recomponen al cambiar (equivale a render() de la web). */
object UiState {
    var ver by mutableIntStateOf(0)
    var toast by mutableStateOf("")
    var toastAt by mutableStateOf(0L)
}

// ---------- estado (S de la web) ----------
object S {
    var tab = "leagues"; var mtab = "market"; var otab = "buy"; var atab = "feed"; var ttab = "lineup"
    var vt = "squad"; var vm: String? = null; var vr: Int? = null; var ptsR: Int? = null; var rkR: Int? = null; var idealR: Int? = null
    var sort = "tot"; var race = false; var raceR: Int? = null; var racePlay = false
    var q = ""; var dq = ""; var dpos = "all"; var admQ = ""; var admMgr: String? = null; var admOpen = false; var fxOpen = false
    var authReady = false
    var user: User? = null
    var leagues: List<LeagueRef> = emptyList()
    var lg: LeagueRef = NOLG()
    var rules: MutableMap<String, Any?> = mergeRules(null)
    var rv: List<Rv> = emptyList()
    var mkt: Map<String, Any?>? = null
    var mktRound: Any? = null
    var mktEnd = 0L
    var bidsRaw: Map<String, Any?>? = null
    var bids: MutableMap<Int, Double> = LinkedHashMap()
    var listings: MutableList<Listing> = ArrayList()
    var squad: MutableList<Int> = ArrayList()
    var coach: Int? = null
    var cap: Int? = null
    var lineup: MutableMap<String, MutableList<Int?>> = emptyLineup()
    var role: MutableMap<Int, String> = LinkedHashMap()
    var bo: List<Int> = emptyList()
    var formation = "4-3-3"
    var saved = true
    var cash = 0.0
    var myTot = 0
    var rev = 0L
    var rp: MutableMap<Int, Int> = LinkedHashMap()
    var adv: MutableMap<Int, Int> = LinkedHashMap()
    var r0: Int? = null
    var pm: MutableMap<String, Any?> = LinkedHashMap()
    var shAt = 0L
    var bp: Map<String, Any?> = emptyMap()
    var ip: Map<String, Any?> = emptyMap()
    var ln: Map<String, Any?> = emptyMap()
    var lo: Map<String, Any?> = emptyMap()
    var ph = ""
    var fav = ""
    var pf: MutableList<Long> = ArrayList()
    var pfT = 0L
    // quiniela: {jornada: uid apostado} y fecha del último cambio (campos opcionales pd/pdT del mánager)
    var pd: MutableMap<String, String> = LinkedHashMap()
    var pdT = 0L
    var dr = false
    var deadline = 0L
    var rsnap: Map<Int, Map<String, Elig>> = emptyMap()
    var rsLoaded = false
    var mLoaded = false
    var deals: List<Map<String, Any?>> = emptyList()
    var bpub: List<Map<String, Any?>> = emptyList()
    var pkd: Map<String, Map<String, Any?>> = emptyMap()
    var draft: Map<String, Any?>? = null
    var clog: List<Map<String, Any?>> = emptyList()
    var ann = Ann()
    var act: List<NewsIt> = emptyList()
    var trs: List<TrIt> = emptyList()
    var hist: List<NewsIt> = emptyList()
    var news: List<NewsIt> = emptyList()
    var cupSeen: String? = null
}

class Ann(
    val art: Map<String, Any?> = emptyMap(), val j: Map<String, Map<String, Any?>> = emptyMap(),
    val la: Map<String, Any?> = emptyMap(), val lj: Map<String, Map<String, Any?>> = emptyMap()
)
class NewsIt(val k: String, val ts: Long, val x: String, val mine: Boolean = false, val a: Long? = null)
class TrIt(val id: String, val ts: Long, val a: Long?, val tr: Map<String, Any?>, val x: String)

fun NOLG() = LeagueRef(null, "Helios Fantasy", false, "", 0)
fun emptyLineup(): MutableMap<String, MutableList<Int?>> = linkedMapOf("POR" to ArrayList(), "DEF" to ArrayList(), "MED" to ArrayList(), "DEL" to ArrayList())

// ---------- reglas ----------
private val RULE_DEF: LinkedHashMap<String, Any?> = linkedMapOf(
    "anon" to false, "perDay" to 18L, "bonus" to 0.01, "src" to "helios", "budget" to 40L, "cap" to false, "clause" to false,
    "debt" to 20L, "ideal" to 0L, "clubMax" to 0L, "offerDays" to 2L, "lockDays" to 14L, "clauseMult" to 1.5, "clauseGiven" to 0L,
    "clauseTaken" to 0L, "clauseLock" to true, "clauseDouble" to false, "copa" to null, "cl" to null, "inj" to emptyMap<String, Any?>(),
    "sus" to emptyMap<String, Any?>(), "start" to "random"
)

/** Copia profunda y modificable (los mapas de Firestore no siempre lo son). */
@Suppress("UNCHECKED_CAST")
fun deepMut(x: Any?): Any? = when (x) {
    is Map<*, *> -> { val o = LinkedHashMap<String, Any?>(); for ((k, v) in x) o[k.toString()] = deepMut(v); o }
    is List<*> -> { val o = ArrayList<Any?>(); for (v in x) o.add(deepMut(v)); o }
    else -> norm(x)
}

/** mergeRules de la web: aplica los valores por defecto. */
@Suppress("UNCHECKED_CAST")
fun mergeRules(r: Map<String, Any?>?): MutableMap<String, Any?> {
    val o = LinkedHashMap<String, Any?>()
    for ((k, d) in RULE_DEF) o[k] = if (r != null && r.containsKey(k)) deepMut(r[k]) else deepMut(d)
    if (!(numD(o["perDay"]) >= 18)) o["perDay"] = 18L
    return o
}
fun rb(k: String): Boolean = truthy(S.rules[k])
fun rn(k: String): Double = numD(S.rules[k])

// ---------- jornadas y partidos ----------
fun isLate(m: Match): Boolean = m.st == "ppd" || (m.st == "pre" && m.t < now() - 6 * 3600e3.toLong())

fun coreFx(): List<Match> {
    val ms = FIX?.matches ?: return emptyList()
    val first = HashMap<Int, Long>()
    for (m in ms) { if (m.adv || isLate(m) || m.r == null) continue; val t = m.t; val f = first[m.r]; if (f == null || t < f) first[m.r] = t }
    return ms.filter { m -> !m.adv && !isLate(m) && m.r != null && first[m.r] != null && m.t - first[m.r]!! <= 4 * 86400000L }
}
fun curRound(): Int {
    val open = coreFx().filter { it.st != "post" }
    if (open.isNotEmpty()) return open.minOf { it.r!! }
    val ms = (FIX?.matches ?: emptyList()).filter { it.r != null }
    return if (ms.isNotEmpty()) ms.maxOf { it.r!! } else 0
}
fun roundsDone(): List<Int> {
    if (FIX == null) return emptyList()
    val n = HashMap<Int, Int>(); val d = HashMap<Int, Int>()
    for (m in coreFx()) { n[m.r!!] = (n[m.r] ?: 0) + 1; if (m.st == "post") d[m.r] = (d[m.r] ?: 0) + 1 }
    return n.keys.filter { r -> n[r]!! >= 6 && (d[r] ?: 0) == n[r] }.sorted()
}
fun liveWindow(): Boolean {
    if (!(REAL && FIX != null && CUR != 0)) return false
    val ms = coreFx().filter { it.r == CUR }; if (ms.isEmpty()) return false
    val a = ms.minOf { it.t }; val b = ms.maxOf { it.t }; val n = now()
    return n >= a - 600000 && n <= b + (3.5 * 3600000).toLong()
}
fun lineupLocked(): Boolean {
    if (!(REAL && FIX != null && CUR != 0)) return false
    val t = coreFx().filter { it.r == CUR }.map { it.t }
    return t.isNotEmpty() && now() >= t.min()
}
fun liveOn(): Boolean = REAL && FIX != null && CUR != 0 && coreFx().any { it.r == CUR && (it.st == "in" || it.st == "post") }
fun liveOf(kind: String, key: String): Int {
    val L = LIVE ?: return 0; val lm = mapOf0(L["m"]); if (lm.isEmpty() || FIX == null) return 0
    val st = HashMap<String, String>(); FIX!!.matches.forEach { st[it.id] = it.st }
    var t = 0
    for ((id, x0) in lm) {
        val x = x0 as? Map<*, *> ?: continue
        if (numI(x["r"]) != CUR || st[id] == "post") continue
        t += numI((x[kind] as? Map<*, *>)?.get(key))
    }
    return t
}
fun lateIn(r: Int, uid: String?): Boolean { val sn = S.rsnap[r]; return sn != null && sn.isNotEmpty() && uid != null && sn[uid] == null }
/** Liga creada con una jornada ya empezada: esa jornada no cuenta para nadie de la liga (empieza en la siguiente). */
fun bornMs(): Long {
    val c = Cloud.LD[S.lg.id ?: return 0]?.get("createdAt") ?: return 0
    return try { when (c) { is com.google.firebase.Timestamp -> c.toDate().time; is Number -> c.toLong(); is java.util.Date -> c.time; else -> 0L } } catch (e: Exception) { 0L }
}
fun bornRound(): Int {
    val b = bornMs(); val fx = FIX ?: return 0; if (b == 0L) return 0
    val f = HashMap<Int, Long>(); for (m in fx.matches) { if (m.adv) continue; val r = m.r ?: continue; if (m.d.isEmpty()) continue; val t = m.t; if (f[r] == null || t < f[r]!!) f[r] = t }
    var best = 0; for ((r, t) in f) if (t < b && r + 1 > best) best = r + 1
    return best
}
/** Partidos adelantados jugados antes de crear la liga: esa primera parte no cuenta (vale 0). */
fun bornAdv(): Set<Int> {
    val b = bornMs(); val fx = FIX ?: return emptySet(); if (b == 0L) return emptySet()
    val f = HashMap<Int, Long>(); for (m in fx.matches) { if (!m.adv) continue; val r = m.r ?: continue; if (m.d.isEmpty()) continue; if (f[r] == null || m.t < f[r]!!) f[r] = m.t }
    return f.filter { it.value < b }.keys
}
fun liveEligible(uid: String?): Boolean {
    if (CUR != 0 && lateIn(CUR, uid)) return false
    if (CUR != 0 && CUR < bornRound()) return false
    val e = if (CUR != 0) S.rsnap[CUR]?.get(uid) else null
    return !(e != null && e.okFalse)
}
fun snapOf(r: Int, uid: String?): Elig? { val e = S.rsnap[r]?.get(uid); return if (e?.lu != null) e else null }
fun ptsLineup(r: Int, uid: String?, cur: LU): LU { val e = snapOf(r, uid); return if (e != null) LU(e.lu!!, e.co, e.cp, e.bn, e.rl, true) else cur }
fun benchSnap(): Pair<List<Long>, Map<String, String>> {
    val bn = ArrayList<Long>(); val rl = LinkedHashMap<String, String>()
    for (id in benchAll()) { val a = toA(id) ?: continue; bn.add(a); S.role[id]?.let { rl[a.toString()] = it } }
    return Pair(bn, rl)
}
fun luA(): Map<String, List<Long?>> = POS.associateWith { q -> S.lineup[q]!!.map { toA(it) } }
fun myCur(): LU { val b = benchSnap(); return LU(luA(), S.coach?.let { toA(it) }, S.cap?.let { toA(it) }, b.first, b.second) }

class Sub(val out: Long, val inn: Long, val pos: String)
/** Sustituciones automáticas (misma regla que rounds-lib.mjs subsFor). */
fun subsOf(L: LU?, r: Int): List<Sub> {
    val res = ArrayList<Sub>(); if (!REAL || L == null || L.bn.isNullOrEmpty()) return res
    val cf = coreFx(); val dn = roundsDone().contains(r)
    fun idx(a: Long): Int? { val i = fromA(a); return if (i != null && i < P.size) i else null }
    fun played(a: Long): Boolean { val i = idx(a) ?: return false; val j = P[i].jp; return j[r] != null || (r == CUR && P[i].lv != 0) }
    fun done(a: Long): Boolean {
        val i = idx(a) ?: return false; if (dn) return true
        val t = P[i].t; val ms = cf.filter { it.r == r && (it.h == t || it.a == t) }
        return ms.isNotEmpty() && ms.all { it.st == "post" }
    }
    fun line(b: Long): String? { val i = idx(b); return L.rl?.get(b.toString()) ?: (if (i != null) P[i].p else null) }
    for (pos in POS) {
        val head = L.bn.firstOrNull { line(it) == pos } ?: continue
        if (!played(head)) continue
        val lu = L.lu[pos] ?: emptyList()
        val out = lu.firstOrNull { a -> a != null && done(a) && !played(a) }
        if (out != null) res.add(Sub(out, head, pos))
    }
    return res
}

// ---------- partidos adelantados ----------
fun advTeams(r: Int): Set<String>? {
    val o = HashSet<String>(); var n = 0
    for (m in FIX?.matches ?: emptyList()) if (m.adv && m.r == r) { m.h?.let { o.add(it) }; m.a?.let { o.add(it) }; n++ }
    return if (n > 0) o else null
}
class Banner(val title: String, val text: String, val boldPts: String? = null)
fun advBanner(soon: Boolean = false): Banner? {
    try {
        val fx = FIX ?: return null; if (!REAL) return null
        val done = roundsDone(); val rs = sortedMapOf<Int, MutableList<Match>>()
        for (m in fx.matches) if (m.adv && m.r != null && !done.contains(m.r)) rs.getOrPut(m.r) { ArrayList() }.add(m)
        if (rs.isEmpty()) return null
        // Object.keys ordena las claves numéricas de menor a mayor
        val r = rs.firstKey(); val ms = rs[r]!!.sortedBy { it.t }
        if (soon && S.adv[r] != null) return null
        val nm = ms.joinToString(" y ") { it.hn + " – " + it.an }
        val first = ms[0].t
        val t = when {
            S.adv[r] != null -> "Primera parte de la jornada $r cerrada: +${S.adv[r]} pts ya suman a tu total. En la fecha real solo puntúan los demás equipos."
            now() < first -> "La jornada $r se juega en dos partes. $nm se adelantan al ${madLong(ms[0].t)}: tu once queda congelado a esa hora para los jugadores de esos equipos y sus puntos van a la jornada $r. Los demás puntúan en su fecha."
            else -> "Primera parte de la jornada $r en juego ($nm). Sus puntos se sumarán a la jornada $r cuando terminen los partidos."
        }
        return Banner("Jornada $r en dos partes", t, if (S.adv[r] != null) "+${S.adv[r]} pts" else null)
    } catch (e: Exception) { return null }
}
fun advPart(r: Int): Int = if (advTeams(r) != null) (S.adv[r] ?: 0) else 0
fun totalOf(rp: Map<Int, Int>?, adv: Map<Int, Int>?): Int {
    var t = 0; rp?.values?.forEach { t += it }
    adv?.forEach { (r, v) -> if (rp?.get(r) == null) t += v }
    return t
}
fun advRest(L: LU, r: Int): LU {
    val E = advTeams(r) ?: return L
    fun inE(a: Long): Boolean { val i = fromA(a); return i != null && i < P.size && E.contains(P[i].t) }
    val lu = POS.associateWith { q -> (L.lu[q] ?: emptyList()).map { a -> if (a != null && !inE(a)) a else null } }
    return LU(lu, if (L.co != null && !inE(L.co)) L.co else null, if (L.cp != null && !inE(L.cp)) L.cp else null, L.bn?.filter { !inE(it) }, L.rl, L.snap)
}
fun sumLineup(L0: LU, r: Int): Int {
    val L = advRest(L0, r)
    var t = 0; val capOn = rb("cap")
    for (pp in POS) for (a in L.lu[pp] ?: emptyList()) {
        if (a == null) continue; val i = fromA(a) ?: continue; if (i >= P.size) continue
        t += roundPts(i, r) * (if (capOn && L.cp != null && a == L.cp) 2 else 1)
    }
    if (L.co != null) { val ci = fromA(L.co); if (ci != null && ci < P.size) t += roundPts(ci, r) }
    for (s in subsOf(L, r)) { val bi = fromA(s.inn); if (bi != null && bi < P.size) t += roundPts(bi, r) }
    return t
}
fun liveFor(lu: Map<String, List<Long?>>?, co: Long?, cp: Long?, uid: String?): Int {
    if (!liveOn() || lu == null || !liveEligible(uid)) return 0
    return sumLineup(ptsLineup(CUR, uid, LU(lu, co, cp)), CUR)
}
fun myLive(): Int = liveFor(luA(), S.coach?.let { toA(it) }, S.cap?.let { toA(it) }, S.user?.uid)
fun liveCounts(rp: Map<Int, Int>?, r0: Int?): Boolean = liveOn() && rp?.get(CUR) == null && !(r0 != null && CUR < r0)

fun applyPoints() {
    if (!REAL) return
    val done = roundsDone(); LAST = if (done.isNotEmpty()) done.last() else 0; CUR = curRound()
    val last5 = done.takeLast(5)
    val pl = mapOf0(PTS?.get("pl")); val coach = mapOf0(PTS?.get("coach"))
    for (p in P) {
        val src = if (PTS == null) null else mapOf0(if (p.p == "ENT") coach[p.t] else pl[p.a.toString()])
        val j = HashMap<Int, Int>()
        mapOf0(src?.get("j")).forEach { (k, v) -> k.toIntOrNull()?.let { j[it] = numI(v) } }
        p.jp = j; p.pts = j.values.sum()
        p.lv = if (p.p == "ENT") liveOf("coach", p.t) else liveOf("pl", p.a.toString())
        val f = IntArray(5); for (i in last5.indices) f[5 - last5.size + i] = j[last5[i]] ?: 0; p.f = f
    }
    val fx = FIX
    if (fx != null) {
        val up = coreFx().filter { it.r == CUR }.map { it.t }.sorted()
        if (up.isNotEmpty()) S.deadline = up[0]
    }
    settleRounds()
}

/** Cierra en el cliente las jornadas terminadas (igual que la web: rellena rp y tot y guarda). */
fun settleRounds() {
    val u = S.user
    if (!REAL || FIX == null || PTS == null || S.lg.id == null || S.squad.isEmpty() || u == null || !S.rsLoaded) return
    val done = roundsDone(); var ch = false
    if (S.r0 == null) { S.r0 = (if (CUR != 0) CUR else 1) + (if (lateIn(CUR, u.uid)) 1 else 0); ch = true }
    else if (CUR != 0 && S.r0 == CUR && lateIn(CUR, u.uid) && S.rp[CUR] == null) { S.r0 = CUR + 1; ch = true }
    val br = bornRound(); if (br != 0 && S.r0!! < br && S.rp.keys.none { it >= S.r0!! && it < br }) { S.r0 = br; ch = true }
    for (r in bornAdv()) if ((S.adv[r] ?: 0) != 0 && S.rp[r] == null) { S.adv[r] = 0; ch = true }
    for (r in done) {
        if (r < S.r0!! || S.rp[r] != null) continue
        val el = S.rsnap[r]?.get(u.uid)
        if ((el != null && el.okFalse) || lateIn(r, u.uid)) { S.rp[r] = advPart(r); ch = true; continue }
        val t = sumLineup(ptsLineup(r, u.uid, myCur()), r) + advPart(r)
        S.rp[r] = t; ch = true
    }
    val tot = totalOf(S.rp, S.adv)
    if (tot != S.myTot) { S.myTot = tot; ch = true }
    if (ch) Cloud.saveNow()
}

// ---------- utilidades de jugadores ----------
fun toA(id: Int?): Long? = if (id == null) null else if (REAL && id < P.size) P[id].a else id.toLong()
fun fromA(a: Long?): Int? = if (a == null) null else IDX[a]
fun pidOf(a: Any?): Int? { val l = numL(a) ?: return null; return IDX[l] }
fun askCapOf(id: Int): Double = fix2(VAL[id] * ASK_MAX)
fun pmE(pm: Map<String, Any?>?, id: Int): Map<String, Any?>? = if (pm == null || id >= P.size) null else pm[P[id].a.toString()] as? Map<String, Any?>
fun clauseIn(pm: Map<String, Any?>?, id: Int): Double {
    val e = pmE(pm, id); val c = e?.get("c")
    return if (c != null) r2(maxOf(numD(c), VAL.getOrElse(id) { 0.0 })) else r2(VAL[id] * (rn("clauseMult").takeIf { it != 0.0 } ?: CLAUSE_MULT))
}
fun offerTtl(): Long = ((rn("offerDays").takeIf { it != 0.0 } ?: 2.0) * 86400000).toLong()
fun clubBlock(id: Int): String {
    val mx = rn("clubMax").toInt(); if (mx == 0 || !REAL || id >= P.size || P[id].p == "ENT") return ""
    val n = S.squad.count { P[it].p != "ENT" && P[it].t == P[id].t }
    return if (n >= mx) "Límite de $mx jugadores por club en esta liga." else ""
}
fun protIn(pm: Map<String, Any?>?, id: Int): Long { val e = pmE(pm, id) ?: emptyMap(); return max(numL(e["l"]) ?: 0L, numL(e["s"]) ?: 0L) }
fun ownerRv(id: Int): Rv? { val a = if (id < P.size) P[id].a else return null; return S.rv.firstOrNull { it.sq.contains(a) } }
fun myDeals(): List<Map<String, Any?>> = S.deals.filter { it["status"] == "pending" || it["status"] == "accepted" }
fun inOffers(): List<Map<String, Any?>> = myDeals().filter { (it["type"] == "offer" || it["type"] == "swap" || it["type"] == "loan") && it["status"] == "pending" && it["seller"] == S.user?.uid }
fun outDeals(): List<Map<String, Any?>> = myDeals().filter { it["buyer"] == S.user?.uid }
fun cpuOffers(): List<Map<String, Any?>> {
    val me = S.user?.uid
    return S.deals.filter { d ->
        if (d["type"] != "cpu" || d["status"] != "pending" || d["seller"] != me) false
        else { val id = pidOf(d["a"]); id != null && S.listings.any { it.id == id && it.seller == "Tú" } }
    }
}
fun offerCount(): Int = if (REAL) inOffers().size + cpuOffers().size else 0
fun rivalOf(code: String?): String {
    if (!REAL || FIX == null || code == null) return ""
    val m = coreFx().firstOrNull { it.r == CUR && (it.h == code || it.a == code) } ?: return ""
    return if (m.h == code) "vs " + (m.a ?: m.an) else "@ " + (m.h ?: m.hn)
}
class JRow(val j: Int, val pts: Int, val home: Boolean, val opp: String?, val tg: Any?, val og: Any?)
fun realJornadas(p: Pl): List<JRow> {
    val fx = FIX ?: return emptyList()
    val out = ArrayList<JRow>()
    for (r in p.jp.keys.sorted()) {
        val m = fx.matches.firstOrNull { it.r == r && (it.h == p.t || it.a == p.t) } ?: continue
        val home = m.h == p.t
        out.add(JRow(r, p.jp[r]!!, home, if (home) m.a else m.h, if (home) m.hs else m.aS, if (home) m.aS else m.hs))
    }
    return out
}

@Suppress("UNCHECKED_CAST")
fun applyCatalog(cat: Map<String, Any?>) {
    val tn = LinkedHashMap<String, String>(); val tl = HashMap<String, Long>()
    for (t0 in listOf0(cat["teams"])) { val t = mapOf0(t0); val c = t["c"] as? String ?: continue; tn[c] = t["n"] as? String ?: c; numL(t["i"])?.let { tl[c] = it } }
    val ps = ArrayList<Pl>()
    for ((i, r0) in listOf0(cat["players"]).withIndex()) {
        val r = mapOf0(r0)
        ps.add(Pl(i, numL(r["a"]) ?: (-1_000_000L - i), (r["n"] as? String) ?: "?", (r["t"] as? String) ?: "", (r["p"] as? String) ?: "MED", numD(r["v"]), numI(r["num"]), truthy(r["x"]), numL(r["b"]) ?: 0L, truthy(r["pb"])))
    }
    P = ps; VAL = DoubleArray(P.size) { P[it].v }
    HIST = Array(P.size) { DoubleArray(15) { _ -> P[it].v } }
    IDX = HashMap(); for (p in P) IDX[p.a] = p.id
    TEAMN = tn; TLOGO = tl; REAL = true
    S.squad = ArrayList(); S.coach = null; S.cap = null; S.lineup = emptyLineup(); S.role = LinkedHashMap(); S.bo = emptyList(); S.listings = ArrayList(); S.bids = LinkedHashMap()
}
fun owners(): Map<Long, String> {
    val o = HashMap<Long, String>()
    for (id in S.squad) if (id < P.size) o[P[id].a] = "Tú"
    for (m in S.rv) for (a in m.sq) o[a] = m.n
    return o
}
fun ownedApi(): MutableMap<Long, Boolean> {
    val o = HashMap<Long, Boolean>()
    for (id in S.squad) if (id < P.size) o[P[id].a] = true
    for (m in S.rv) { for (a in m.sq) o[a] = true; for (a in m.sell.keys) numL(a)?.let { o[it] = true } }
    for (l in S.listings) if (l.seller == "Tú" && l.id < P.size) o[P[l.id].a] = true
    return o
}
fun rebuildListings() {
    if (!REAL) return
    val out = ArrayList<Listing>(); val own = HashSet<Long>()
    for (id in S.squad) if (id < P.size) own.add(P[id].a)
    for (m in S.rv) own.addAll(m.sq)
    S.mkt?.let { mk -> for (a0 in listOf0(mk["listings"])) { val a = numL(a0) ?: continue; val i = IDX[a]; if (i != null && !own.contains(a)) out.add(Listing(i, "Ordenador")) } }
    for (l in S.listings) if (l.seller == "Tú") out.add(l)
    for (m in S.rv) for ((a, ask) in m.sell) { val al = numL(a) ?: continue; val i = IDX[al]; if (i != null && m.sq.contains(al)) out.add(Listing(i, m.n, m.uid, ask)) }
    for (l in out) if (l.ask != null) l.ask = min(l.ask!!, askCapOf(l.id))
    S.listings = out
}
fun applyMarket() {
    val mk = S.mkt ?: return
    for (p in P) VAL[p.id] = p.v
    for ((a, v) in mapOf0(mk["values"])) { val i = IDX[numL(a) ?: continue] ?: continue; VAL[i] = numD(v); val h = DoubleArray(15) { VAL[i] }; HIST[i] = h }
    for ((a, q0) in mapOf0(mk["vh"])) {
        val i = IDX[numL(a) ?: continue] ?: continue; val q1 = listOf0(q0).map { numD(it) }; if (q1.isEmpty()) continue
        val q = q1.toMutableList(); while (q.size < 15) q.add(0, q[0]); val qq = q.takeLast(15)
        VAL[i] = qq.last(); HIST[i] = qq.toDoubleArray()
    }
    S.mktEnd = numL(mk["end"]) ?: 0L
    if (S.mktRound != null && norm(mk["round"]) != S.mktRound) S.bids = LinkedHashMap()
    S.mktRound = norm(mk["round"])
    val br = S.bidsRaw
    if (br != null && norm(br["round"]) == norm(mk["round"])) {
        S.bids = LinkedHashMap(); for ((a, v) in mapOf0(br["bids"])) { val i = IDX[numL(a) ?: continue] ?: continue; S.bids[i] = numD(v) }
    }
    S.bidsRaw = null
    rebuildListings()
}

// ---------- documento del mánager ----------
fun teamValue(): Double { var t = 0.0; for (id in S.squad) t += VAL[id]; return t }
fun debtPct(): Double { val d = S.rules["debt"]; return if (d == null || numDn(d) == null) 20.0 else max(0.0, numD(d)) }
fun debtLimit(): Double = r2(teamValue() * debtPct() / 100)
fun lineupN(): Int { var n = 0; for (p in POS) for (id in S.lineup[p]!!) if (id != null) n++; return n }
fun pendingBids(skip: Int? = null): Double { var t = 0.0; for (l in S.listings) { val b = S.bids[l.id]; if (b != null && l.id != skip) t += b }; return r2(t) }
fun availCash(skip: Int? = null): Double = r2(S.cash + debtLimit() - pendingBids(skip))
fun isCap(id: Int): Boolean = rb("cap") && S.cap != null && S.cap == id
fun lineupPts(): Int { var t = 0; for (p in POS) for (id in S.lineup[p]!!) if (id != null) t += P[id].f[4] * (if (isCap(id)) 2 else 1); S.coach?.let { if (it < P.size) t += P[it].f[4] }; return t }
fun dayChg(id: Int): Double { val h = HIST[id]; return (VAL[id] / h[h.size - 2] - 1) * 100 }
fun bidCount(id: Int): Int {
    val mk = S.mkt ?: return 0; val a = toA(id); var n = 0
    for (x in S.bpub) if (norm(x["round"]) == norm(mk["round"]) && listOf0(x["ids"]).any { numL(it) == a }) n++
    return n
}
fun bidTxt(id: Int): String { val n = bidCount(id); return if (n > 0) "$n puja" + (if (n == 1) "" else "s") else "" }

fun payload(): LinkedHashMap<String, Any?> {
    val u = S.user!!
    val o = LinkedHashMap<String, Any?>()
    o["uid"] = u.uid; o["name"] = u.name; o["fav"] = S.fav
    o["cash"] = jsNum(fix2(S.cash)); o["v"] = 2L; o["rev"] = S.rev
    o["coach"] = S.coach?.let { toA(it) }; o["cap"] = S.cap?.let { toA(it) }
    val sell = LinkedHashMap<String, Any?>(); for (l in S.listings) if (l.seller == "Tú" && l.id < P.size) sell[P[l.id].a.toString()] = l.ask?.let { jsNum(it) }
    o["selling"] = sell
    o["squad"] = S.squad.map { toA(it) }
    o["lineup"] = linkedMapOf<String, Any?>("POR" to S.lineup["POR"]!!.map { toA(it) }, "DEF" to S.lineup["DEF"]!!.map { toA(it) }, "MED" to S.lineup["MED"]!!.map { toA(it) }, "DEL" to S.lineup["DEL"]!!.map { toA(it) })
    val ro = LinkedHashMap<String, Any?>(); for ((k, v) in S.role) toA(k)?.let { ro[it.toString()] = v }; o["role"] = ro
    o["formation"] = S.formation
    o["bo"] = benchAll().map { toA(it) }
    o["saved"] = S.saved; o["tot"] = S.myTot.toLong()
    val ks = S.rp.keys.sorted(); o["j"] = (if (ks.isNotEmpty()) S.rp[ks.last()]!! else 0).toLong()
    o["rp"] = intMap(S.rp); o["adv"] = intMap(S.adv)
    o["r0"] = S.r0?.toLong()
    o["pm"] = norm(S.pm); o["shAt"] = S.shAt; o["bp"] = norm(S.bp); o["ip"] = norm(S.ip); o["ph"] = S.ph
    o["cup"] = if (REAL) myCup() else null; o["cl"] = if (REAL) myCl() else null
    o["pf"] = S.pf.toList(); o["pfT"] = S.pfT; o["dr"] = S.dr; o["ln"] = norm(S.ln); o["lo"] = norm(S.lo)
    o["val"] = jsNum(fix2(teamValue())); o["pl"] = S.squad.size.toLong()
    o["pd"] = LinkedHashMap<String, Any?>(S.pd); o["pdT"] = S.pdT
    return o
}
private fun intMap(m: Map<Int, Int>): LinkedHashMap<String, Any?> { val o = LinkedHashMap<String, Any?>(); for ((k, v) in m) o[k.toString()] = v.toLong(); return o }
fun pdMap(x: Any?): MutableMap<String, String> { val o = LinkedHashMap<String, String>(); for ((k, v) in mapOf0(x)) if (v is String) o[k] = v; return o }
fun intKeys(x: Any?): LinkedHashMap<Int, Int> { val o = LinkedHashMap<Int, Int>(); for ((k, v) in mapOf0(x)) k.toIntOrNull()?.let { o[it] = numI(v) }; return o }

@Suppress("UNCHECKED_CAST")
fun applyMember(d: Map<String, Any?>): Boolean {
    if (numL(d["v"]) != 2L) return false
    val sq = listOf0(d["squad"]).mapNotNull { fromA(numL(it)) }
    if (sq.isEmpty() && !truthy(d["dr"])) return false
    S.dr = truthy(d["dr"])
    S.squad = sq.toMutableList()
    var cI = numL(d["coach"])?.let { fromA(it) }
    if (cI == null || !sq.contains(cI)) cI = sq.firstOrNull { P[it].p == "ENT" }
    S.coach = cI
    val L = mapOf0(d["lineup"])
    fun cv(a: Any?): MutableList<Int?> = listOf0(a).map { x -> val i = fromA(numL(x)); if (i != null && sq.contains(i)) i else null }.toMutableList()
    S.lineup = linkedMapOf("POR" to cv(L["POR"]), "DEF" to cv(L["DEF"]), "MED" to cv(L["MED"]), "DEL" to cv(L["DEL"]))
    val ro = LinkedHashMap<Int, String>(); for ((k, v) in mapOf0(d["role"])) { val i = fromA(numL(k)); if (i != null && v is String) ro[i] = v }; S.role = ro
    if (d["cash"] is Number) S.cash = numD(d["cash"])
    (d["formation"] as? String)?.takeIf { it.isNotEmpty() }?.let { S.formation = it }
    S.bo = listOf0(d["bo"]).mapNotNull { fromA(numL(it)) }.filter { sq.contains(it) }
    val cp = numL(d["cap"])?.let { fromA(it) }; S.cap = if (cp != null && sq.contains(cp)) cp else null
    S.saved = truthy(d["saved"]); S.myTot = numI(d["tot"]); S.rev = numL(d["rev"]) ?: 0L
    S.rp = intKeys(d["rp"]); S.adv = intKeys(d["adv"]); S.r0 = numL(d["r0"])?.toInt()
    S.pm = (deepMut(mapOf0(d["pm"])) as MutableMap<String, Any?>); S.shAt = numL(d["shAt"]) ?: 0L
    S.bp = norm(mapOf0(d["bp"])) as Map<String, Any?>; S.ip = norm(mapOf0(d["ip"])) as Map<String, Any?>
    S.ln = norm(mapOf0(d["ln"])) as Map<String, Any?>; S.lo = norm(mapOf0(d["lo"])) as Map<String, Any?>
    S.ph = (d["ph"] as? String) ?: ""; S.fav = (d["fav"] as? String) ?: ""
    Prefs.pfLoad(d)
    S.pd = pdMap(d["pd"]); S.pdT = numL(d["pdT"]) ?: 0L
    if (S.ph.isEmpty() && S.user != null) S.ph = Prefs.get("helios.ph." + S.user!!.uid) ?: ""
    S.listings = S.listings.filter { it.seller != "Tú" }.toMutableList()
    for ((a, v) in mapOf0(d["selling"])) { val i = fromA(numL(a)); if (i != null && sq.contains(i)) S.listings.add(0, Listing(i, "Tú", null, numD(v))) }
    return true
}

fun removeFromSquad(id: Int) {
    S.squad = S.squad.filter { it != id }.toMutableList()
    if (S.cap == id) S.cap = null
    if (S.coach == id) S.coach = S.squad.firstOrNull { P[it].p == "ENT" }
    for (p in POS) S.lineup[p] = S.lineup[p]!!.map { if (it == id) null else it }.toMutableList()
    S.listings = S.listings.filter { !(it.id == id && it.seller == "Tú") }.toMutableList()
    if (id < P.size) S.pm.remove(P[id].a.toString())
    S.saved = false
}
fun eff(id: Int): String = S.role[id] ?: P[id].p
fun cleanRoles() {
    val inL = HashMap<Int, String>(); for (p in POS) for (x in S.lineup[p]!!) if (x != null) inL[x] = p
    for (k in S.role.keys.toList()) if (inL[k] == null || S.role[k] != inL[k] || S.role[k] == P[k].p) S.role.remove(k)
}
fun applyFormation(f: String) {
    val c = FORM[f] ?: return
    val need = mapOf("POR" to 1, "DEF" to c[0], "MED" to c[1], "DEL" to c[2])
    val used = HashSet<Int>(); val next = LinkedHashMap<String, MutableList<Int?>>()
    for (p in POS) { next[p] = S.lineup[p]!!.filterNotNull().take(need[p]!!).toMutableList<Int?>(); next[p]!!.forEach { used.add(it!!) } }
    for (p in POS) {
        val pool = S.squad.filter { P[it].p == p && !used.contains(it) }.sortedByDescending { P[it].pts }.toMutableList()
        while (next[p]!!.size < need[p]!!) { val id = if (pool.isEmpty()) null else pool.removeAt(0); next[p]!!.add(id); if (id != null) used.add(id) }
    }
    S.lineup = next; S.formation = f; S.saved = false
}
fun tierOf(id: Int): String {
    if (id >= P.size || P[id].p == "ENT") return ""
    val v = VAL[id]; if (!(v >= 0)) return ""
    return if (v >= 50) "e" else if (v >= 15) "g" else if (v >= 3) "s" else "b"
}
fun isFounder(uid: String?): Boolean = uid != null && FOUNDER_UIDS.contains(uid)
fun meFounder(): Boolean = isFounder(S.user?.uid)

private val FAVC = listOf(
    listOf("atletico", "#E2402B", "#2A3F8F"), listOf("real madrid", "#F5F5FA", "#FEBE10"), listOf("barcelona", "#C4124F", "#1A5FB4"),
    listOf("betis", "#0BB363", "#E9F5EE"), listOf("villarreal", "#FBE122", "#0A6AA8"), listOf("sociedad", "#1B7FCB", "#F2F2F8"),
    listOf("athletic", "#EE2523", "#F4F4F8"), listOf("celta", "#8AC3EE", "#E5254B"), listOf("getafe", "#1A74BA", "#E8E8F0"),
    listOf("valencia", "#FF8A00", "#2B2B33"), listOf("sevilla", "#E0112B", "#F4F4F8"), listOf("rayo", "#F4F4F8", "#E53027"),
    listOf("osasuna", "#D91A21", "#1F4C99"), listOf("espanyol", "#1B8FD6", "#F4F4F8"), listOf("alaves", "#1A70BE", "#F4F4F8"),
    listOf("levante", "#C2124B", "#1F5FB0"), listOf("elche", "#12A055", "#F2F2F2"), listOf("racing", "#17A25A", "#F2F2F2"),
    listOf("deportivo", "#1A5BB5", "#F4F4F8"), listOf("malaga", "#2D7BD1", "#F2F2F2")
)
/** Colores del club favorito: [principal, secundario] como "#RRGGBB" o "hsl(h s% l%)". */
fun favCol(t: String?): List<String>? {
    if (t.isNullOrEmpty()) return null
    val n = sn(TEAMN[t] ?: t)
    for (f in FAVC) if (n.contains(f[0])) return listOf(f[1], f[2])
    val h = hue(t); return listOf("hsl($h 60% 50%)", "hsl(${(h + 40) % 360} 55% 38%)")
}

// ---------- clasificación ----------
fun rkDef(): Int = if (liveOn()) CUR else LAST
fun rkOpts(): List<Int> { val o = roundsDone().toMutableList(); if (liveOn() && !o.contains(CUR)) o.add(CUR); return o }
fun rkSel(): Int { val d = rkDef(); val r = S.rkR; return if (r != null && rkOpts().contains(r)) r else d }
fun meRow(): Rv {
    val lm = if (REAL && liveCounts(S.rp, S.r0)) myLive() else null
    val u = S.user
    return Rv(u?.uid ?: "", "Tú", S.myTot + (lm ?: 0), if (lm != null) lm else (S.rp[LAST] ?: 0), teamValue(), S.squad.size,
        S.squad.mapNotNull { toA(it) }, emptyMap(), luA(), S.coach?.let { toA(it) }, S.cap?.let { toA(it) }, S.rp, S.adv, S.r0, S.pm, S.ph, S.fav,
        null, null, lm != null, true, meFounder(), S.cash)
}
fun sortKey(m: Rv, k: String): Double = when (k) { "j" -> m.j.toDouble(); "val" -> m.v; "cash" -> m.cash; else -> m.tot.toDouble() }
fun ranking(noSel: Boolean = false): List<Rv> {
    var me = meRow()
    val k = S.sort
    var rv = S.rv.map { m ->
        if (!REAL || !liveCounts(m.rp, m.r0)) m
        else { val l = liveFor(m.lu, m.co, m.cp, m.uid); m.copy(tot = m.tot + l, j = l, live = true) }
    }
    if (REAL && !noSel && k == "j" && rkSel() != rkDef()) {
        val q = rkSel()
        me = me.copy(j = S.rp[q] ?: 0, live = false)
        rv = rv.map { it.copy(j = it.rp[q] ?: 0, live = false) }
    }
    // Array.sort de JS es estable: mismos puntos, mismo orden de llegada
    return (listOf(me) + rv).sortedByDescending { sortKey(it, k) }
}
fun liveSum(): Triple<Int, Int, Int> {
    val r = ranking(true).sortedByDescending { it.tot }; val i = r.indexOfFirst { it.me }
    return Triple(i + 1, r.size, if (i > -1) r[i].tot else S.myTot)
}

// ---------- clausulazos ----------
fun clauseBlockedAt(): Long {
    if (S.rules["clauseLock"] == false) return 0
    val ms = FIX?.matches ?: emptyList(); val n = now(); val first = HashMap<Int, Long>()
    for (m in ms) { if (m.r == null || m.d.isEmpty() || m.st == "ppd") continue; val t = m.t; val f = first[m.r]; if (f == null || t < f) first[m.r] = t }
    val v = first.values.filter { it > n }; if (v.isEmpty()) return 0
    val t = v.min(); return if (t - n <= 86400000) t else 0
}
class ClWeek(val wk: String, val given: Map<String, Int>, val taken: Map<String, Int>, val limG: Int, val limT: Int)
fun clauseWeek(): ClWeek {
    val wk = weekKeyC(now()); val g = HashMap<String, Int>(); val t = HashMap<String, Int>()
    for (r in S.clog) { if (r["wk"] != wk) continue; val b = r["buyer"].toString(); val s = r["seller"].toString(); g[b] = (g[b] ?: 0) + 1; t[s] = (t[s] ?: 0) + 1 }
    val lg = rn("clauseGiven").toInt(); val lt = rn("clauseTaken").toInt()
    return ClWeek(wk, g, t, if (lg >= 1) lg else 0, if (lt >= 1) lt else 0)
}
fun clauseGate(sellerUid: String?): String {
    val b = clauseBlockedAt(); if (b != 0L) return "Los clausulazos están cerrados hasta que empiece la jornada (" + clauseWhen(b) + ")."
    val w = clauseWeek(); val me = S.user?.uid ?: ""
    if (w.limG > 0 && (w.given[me] ?: 0) >= w.limG) return "Ya has hecho " + (if (w.limG == 1) "tu clausulazo" else "tus ${w.limG} clausulazos") + " de esta semana."
    if (w.limT > 0 && sellerUid != null && (w.taken[sellerUid] ?: 0) >= w.limT) return "Ese mánager ya ha recibido el máximo de clausulazos esta semana (${w.limT})."
    return ""
}
fun clName(uid: Any?, n: Any?): String = if (rb("anon")) "Un mánager" else if (uid == S.user?.uid) "Tú" else (n as? String ?: "Mánager")

// ---------- bajas ----------
/** out: ha salido de LaLiga (x en el catálogo): no disponible, solo para venderlo. */
class Avail(val sus: Map<String, Any?>?, val inj: Map<String, Any?>?, val out: Boolean = false)
fun availOf(id: Int?): Avail? {
    if (!REAL || id == null || id < 0 || id >= P.size) return null
    val out = P[id].x
    if (P[id].p == "ENT") return if (out) Avail(null, null, true) else null
    val a = P[id].a.toString()
    var sus = (mapOf0(AVAIL?.get("sus"))[a] as? Map<String, Any?>) ?: (mapOf0(S.rules["sus"])[a] as? Map<String, Any?>)
    val inj = (mapOf0(AVAIL?.get("inj"))[a] as? Map<String, Any?>) ?: (mapOf0(S.rules["inj"])[a] as? Map<String, Any?>)
    if (sus != null && sus["r"] != null && CUR != 0 && numI(sus["r"]) < CUR) sus = null
    if (sus == null && inj == null && !out) return null
    return Avail(sus, inj, out)
}
fun availTxt(id: Int?): String {
    val v = availOf(id) ?: return ""
    val o = ArrayList<String>()
    if (v.out) o.add("No disponible: ha salido de LaLiga y ya no puntúa. Puedes venderlo")
    v.sus?.let { s ->
        val r = norm(s["r"]); val nn = s["n"] as? String
        o.add(when (s["k"]) { "manual" -> "Sancionado: se pierde hasta la jornada $r" + (if (!nn.isNullOrEmpty()) " ($nn)" else ""); "roja" -> "Sancionado por roja: se pierde la jornada $r"; else -> "Sancionado por 5 amarillas: se pierde la jornada $r" })
    }
    v.inj?.let { i ->
        val nn = i["n"] as? String; val d = i["d"]
        o.add((if (i["s"] == "Duda") "Duda" else "Lesionado") + (if (!nn.isNullOrEmpty()) " ($nn)" else "") + (if (d != null && truthy(d)) ", vuelta prevista " + dayMonShort(if (d is String) isoMs(d) else numL(d) ?: 0L) else ""))
    }
    return o.joinToString(" · ")
}

// ---------- alineación ----------
fun benchList(): List<Int> { val inL = HashSet<Int>(); for (q in POS) for (x in S.lineup[q]!!) if (x != null) inL.add(x); return S.squad.filter { !inL.contains(it) && P[it].p != "ENT" } }
fun benchSorted(pos: String): List<Int> {
    val bo = S.bo
    return benchList().filter { P[it].p == pos }.sortedWith { x, y ->
        val a = bo.indexOf(x); val b = bo.indexOf(y)
        if (a < 0 && b < 0) P[y].pts - P[x].pts else if (a < 0) 1 else if (b < 0) -1 else a - b
    }
}
fun benchAll(): List<Int> { val o = ArrayList<Int>(); for (q in POS) o.addAll(benchSorted(q)); return o }
fun setRole(id: Int, line: String) { if (line == P[id].p) S.role.remove(id) else S.role[id] = line }
class Spot(val k: String, val pos: String? = null, val i: Int = 0, val id: Int? = null)
fun swapPlayers(a0: Spot?, b0: Spot?) {
    var a = a0 ?: return; var b = b0 ?: return
    if (a.k == "B" && b.k == "B") return
    if (a.k == "B") { val t = a; a = b; b = t }
    val aid = S.lineup[a.pos]?.getOrNull(a.i)
    if (b.k == "B") {
        val bid = b.id; val line = a.pos!!
        if (bid == null || !S.squad.contains(bid)) return
        val nat = P[bid].p; if (nat == "ENT") return
        if (line == "POR" && nat != "POR") { toast("En portería solo juega un portero"); return }
        if (line != "POR" && nat == "POR") { toast("Un portero solo puede jugar de portero"); return }
        if (!MULTIPOS && nat != line) { toast("Cada jugador solo puede jugar en su posición"); return }
        S.lineup[line]!![a.i] = bid; setRole(bid, line)
        if (aid != null) S.role.remove(aid)
        S.saved = false; toast(shortN(P[bid].n) + " entra" + (if (aid != null) " por " + shortN(P[aid].n) else "")); render(); return
    }
    val bid2 = S.lineup[b.pos]?.getOrNull(b.i)
    if (aid == null) return
    if (bid2 == null) {
        if (a.pos != b.pos) { toast("Para mover jugadores entre líneas cambia la formación"); return }
        val arr = S.lineup[a.pos]!!; arr[b.i] = aid; arr[a.i] = null; S.saved = false; render(); return
    }
    if ((a.pos == "POR") != (b.pos == "POR")) { toast("Los porteros no cambian de línea"); return }
    if (!MULTIPOS && a.pos != b.pos && !(P[aid].p == b.pos && P[bid2].p == a.pos)) { toast("Cada jugador solo puede jugar en su posición"); return }
    S.lineup[a.pos]!![a.i] = bid2; S.lineup[b.pos]!![b.i] = aid
    setRole(aid, b.pos!!); setRole(bid2, a.pos!!)
    S.saved = false
    toast(if (a.pos == b.pos) "Jugadores intercambiados" else shortN(P[aid].n) + " juega de " + POSN[b.pos]!!.lowercase() + " y " + shortN(P[bid2].n) + " de " + POSN[a.pos]!!.lowercase())
    render()
}
class MoveCheck(val ok: Boolean, val why: String = "", val label: String = "")
fun moveCheck(pos: String, to: String?, id: Int?): MoveCheck {
    if (pos == "POR" || to == "POR") return MoveCheck(false, "Los porteros no cambian de línea.")
    if (!MULTIPOS && !(id != null && id < P.size && P[id].p == to)) return MoveCheck(false, "Cada jugador solo puede jugar en su posición.")
    if (S.lineup[pos]!!.size - 1 < MINL[pos]!!) return MoveCheck(false, "Necesitas al menos ${MINL[pos]} ${PLUR[pos]} en el campo.")
    if (S.lineup[to]!!.size + 1 > MAXL[to]!!) return MoveCheck(false, "Solo caben ${MAXL[to]} ${PLUR[to]} como máximo.")
    val c = linkedMapOf("DEF" to S.lineup["DEF"]!!.size, "MED" to S.lineup["MED"]!!.size, "DEL" to S.lineup["DEL"]!!.size)
    c[pos] = c[pos]!! - 1; c[to!!] = c[to]!! + 1
    return MoveCheck(true, label = "${c["DEF"]}-${c["MED"]}-${c["DEL"]}")
}
fun roundPts(id: Int, r: Int): Int = if (REAL && id < P.size) ((P[id].jp[r] ?: 0) + (if (r == CUR && P[id].lv != 0) P[id].lv else 0)) else 0
fun lineupRound(r: Int): Int = sumLineup(ptsLineup(r, S.user?.uid, myCur()), r) + advPart(r)
fun loanIn(id: Int): Map<String, Any?>? { val e = mapOf0(S.ln[P[id].a.toString()]); return if (e.isNotEmpty() && (numL(e["u"]) ?: 0L) > now() - 86400000L * 30) e else null }
fun eligWarnData(): Pair<String, String>? {
    if (!REAL) return null
    val m = ArrayList<String>()
    if (S.cash < -0.0001) m.add("tienes saldo negativo (" + fmt(S.cash) + ")")
    if (lineupN() < 11) m.add("no tienes los 11 jugadores alineados (" + lineupN() + "/11)")
    val el = if (CUR != 0) S.rsnap[CUR]?.get(S.user?.uid) else null
    if (el != null && el.okFalse) return Pair("No puntúas en la jornada $CUR.", "Al empezar la jornada " + (if (el.neg) "tenías saldo negativo" else "no tenías los 11 jugadores alineados") + ". Para la siguiente, deja el saldo en positivo y alinea a once.")
    if (m.isEmpty()) return null
    return Pair("Ojo: si empieza la jornada " + (if (lineupLocked()) (CUR + 1).toString() else "") + " así, no puntuarás.", "Ahora mismo " + m.joinToString(" y ") + ". Soluciónalo antes de que empiece el primer partido.")
}

// ---------- utilidades generales ----------
fun toast(m: String) { UiState.toast = m; UiState.toastAt = now() }

/** render() de la web: redibuja y guarda si el documento del mánager ha cambiado. */
fun render() {
    if (S.lg.id != null && !Cloud.loadingLeague) { cleanRoles(); copaSeal() }
    UiState.ver++
    clubRefresh()
    Cloud.queueSave()
    try { newsCheck() } catch (e: Exception) {}
}
fun softRender() { render(); Ui.signCheck(); Ui.liveCheck() }

/** clubSync de la web: el tema "Mi equipo" sigue al equipo favorito. */
private var clubKey: String? = null
fun clubRefresh() {
    val k = if (REAL) S.fav else ""
    if (k == clubKey) return; clubKey = k
    val fc = if (k.isNotEmpty()) favCol(k) else null
    Th.club = fc?.let { clubSkin(cssColor(it[0]), cssColor(it[1]), TEAMN[k] ?: k) }
}
