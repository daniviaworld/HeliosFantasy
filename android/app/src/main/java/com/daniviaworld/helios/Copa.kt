package com.daniviaworld.helios

import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt

/* Copa y Champions de la liga, medallas y puntos por jornada: traducción de index.html. */

/** "Por decidir" (undefined en la web). null = pasa directo. */
const val TBD = "\u0000tbd"

var CMP = "copa"
inline fun <T> withCmp(k: String, f: () -> T): T { val o = CMP; CMP = k; try { return f() } finally { CMP = o } }
fun copaCfg(): Map<String, Any?>? { val c = S.rules[CMP] as? Map<String, Any?>; return if (c != null && truthy(c["on"])) c else null }
fun copaDrawn(c: Map<String, Any?>?): Boolean = c != null && listOf0(c["uids"]).size >= 2 && listOf0(c["rounds"]).isNotEmpty()
fun copaLegs(c: Map<String, Any?>?): Int = if (c != null && numD(c["legs"]) == 2.0) 2 else 1
fun copaNeed(n: Int): Int = max(1, ceil(ln(max(n, 2).toDouble()) / ln(2.0) - 1e-9).toInt())
fun copaFmt(c: Map<String, Any?>?): String = if (c != null && c["fmt"] == "groups") "groups" else "ko"
fun copaGN(n: Int): Int = if (n >= 12) 4 else if (n >= 6) 2 else 1
fun copaQ(n: Int): Int { val g = copaGN(n); return if (g == 1) (if (n >= 5) 4 else 2) else g * 2 }
fun copaGM(n: Int): Int { val k = ceil(n.toDouble() / copaGN(n)).toInt(); return if (k % 2 != 0) k else k - 1 }
fun copaKOr(n: Int, c: Map<String, Any?>?): Int = if (copaFmt(c) == "groups") (ln(copaQ(n).toDouble()) / ln(2.0)).roundToInt() else copaNeed(n)
fun copaTotal(n: Int, c: Map<String, Any?>?): Int = (if (copaFmt(c) == "groups") copaGM(n) else 0) + copaKOr(n, c) * copaLegs(c)
fun copaPrize(c: Map<String, Any?>?): Double = if (c != null && c["prize"] != null) numD(c["prize"]) else (if (CMP == "cl") 30.0 else 20.0)
fun copaStage(n: Int): String = when (n) { 2 -> "Final"; 4 -> "Semifinales"; 8 -> "Cuartos de final"; 16 -> "Octavos de final"; else -> "Ronda de $n" }
fun copaName(u: String?): String {
    if (S.user != null && u == S.user!!.uid) return S.user!!.name.ifEmpty { "Tú" }
    return S.rv.firstOrNull { it.uid == u }?.n ?: "Mánager"
}
fun copaJ(R: CRound): String = if (R.rs.size > 1) "jornadas " + R.rs.joinToString(" y ") else "jornada " + R.rs[0]

class PtsR(val done: Boolean, val live: Boolean, val show: Boolean, val pts: Map<String, Int>)
class Leg(val r: Int, val pa: Int?, val pb: Int?)
class Tie(val a: String?, val b: String?, val pa: Int?, val pb: Int?, val w: String?, val tb: Boolean = false, val bye: Boolean = false, val legs: List<Leg> = emptyList(), val h: String? = null) {
    val decided get() = w != TBD
}
class GRow(val u: String) { var pj = 0; var g = 0; var e = 0; var p = 0; var pf = 0; var pc = 0; var pts = 0 }
class GDay(val r: Int, val ms: List<Pair<String, String>>) { var ties: List<Tie> = emptyList() }
class Group(val name: String) { val uids = ArrayList<String>(); val days = ArrayList<GDay>(); val tab = LinkedHashMap<String, GRow>(); var rows: List<GRow> = emptyList() }
class Groups(val groups: List<Group>, val done: Boolean, val pairs: List<Pair<String?, String?>>, val gm: Int, val rs: List<Int>)
class CRound(val r: Int, val rs: List<Int>, val n: Int, val stage: String, val state: String, val ties: List<Tie>)
class Bracket(val rounds: List<CRound>, val champ: String?, val size: Int, val legs: Int, val groups: Groups?)

fun copaGroups(rsG: List<Int>, ptsOf: (Int) -> PtsR, tot: Map<String, Int>, u: List<String>): Groups {
    val n = u.size; val g = copaGN(n); val gm = copaGM(n); val names = "ABCD"
    val G = (0 until g).map { Group(names[it].toString()) }
    u.forEachIndexed { ix, id -> G[ix % g].uids.add(id) }
    for (gr in G) {
        val L = ArrayList<String?>(gr.uids); if (L.size % 2 != 0) L.add(null)
        val m = L.size; val nd = m - 1
        for (d in 0 until nd) {
            val ms = ArrayList<Pair<String, String>>()
            for (q in 0 until m / 2) { val a = L[q]; val b = L[m - 1 - q]; if (a != null && b != null) ms.add(Pair(a, b)) }
            // rsG[d] puede no existir si hay pocas jornadas: la web usa undefined (nunca se juega)
            gr.days.add(GDay(rsG.getOrElse(d) { -1 }, ms))
            L.add(1, L.removeAt(L.size - 1))
        }
        for (id in gr.uids) gr.tab[id] = GRow(id)
        // estadio de cada partido de grupo, repartido por posiciones en el grupo (como la web): con grupos impares todos juegan en casa la mitad; con pares, la diferencia es como mucho de uno
        fun hostOf(a: String, b: String): String {
            val U = gr.uids; val n = U.size; val i = U.indexOf(a); val j = U.indexOf(b); val d = ((j - i) % n + n) % n; val half = (n - 1) / 2
            if (d in 1..half) return a
            if (n % 2 == 0 && d == n / 2) { val lo = minOf(i, j); val hi = maxOf(i, j); return U[if (lo % 2 == 0) lo else hi] }
            return b
        }
        for (dy in gr.days) {
            val o = ptsOf(dy.r)
            dy.ties = dy.ms.map { (a, b) ->
                val pa = if (o.show) (o.pts[a] ?: 0) else null; val pb = if (o.show) (o.pts[b] ?: 0) else null; var w: String? = TBD
                if (o.done) {
                    val ta = gr.tab[a]!!; val tb = gr.tab[b]!!; ta.pj++; tb.pj++; ta.pf += pa!!; ta.pc += pb!!; tb.pf += pb; tb.pc += pa
                    if (pa > pb) { ta.g++; ta.pts += 3; tb.p++; w = a } else if (pb > pa) { tb.g++; tb.pts += 3; ta.p++; w = b } else { ta.e++; tb.e++; ta.pts++; tb.pts++ }
                }
                Tie(a, b, pa, pb, w, h = hostOf(a, b))
            }
        }
        gr.rows = gr.uids.map { gr.tab[it]!! }.sortedWith { x, y ->
            val c1 = y.pts - x.pts; if (c1 != 0) return@sortedWith c1
            val c2 = (y.pf - y.pc) - (x.pf - x.pc); if (c2 != 0) return@sortedWith c2
            val c3 = y.pf - x.pf; if (c3 != 0) return@sortedWith c3
            val c4 = (tot[y.u] ?: 0) - (tot[x.u] ?: 0); if (c4 != 0) return@sortedWith c4
            if (x.u < y.u) -1 else 1
        }
    }
    val done = rsG.all { ptsOf(it).done }
    fun W(gi: Int, pos: Int): String? = if (done && pos < G[gi].rows.size) G[gi].rows[pos].u else TBD
    val pairs = ArrayList<Pair<String?, String?>>()
    if (g == 1) { if (copaQ(n) == 4) { pairs.add(Pair(W(0, 0), W(0, 3))); pairs.add(Pair(W(0, 1), W(0, 2))) } else pairs.add(Pair(W(0, 0), W(0, 1))) }
    else { val ord = ArrayList<Int>(); var i = 0; while (i < g) { ord.add(i); i += 2 }; i = 1; while (i < g) { ord.add(i); i += 2 }; for (gi in ord) pairs.add(Pair(W(gi, 0), W(gi xor 1, 1))) }
    return Groups(G, done, pairs, gm, rsG)
}

private val brCache = HashMap<String, Pair<String, Bracket?>>()
fun copaBracket(): Bracket? {
    val c = copaCfg(); if (!REAL || FIX == null || !copaDrawn(c)) return null
    val legs = copaLegs(c)
    var x = ((numL(c!!["seed"]) ?: 0L) and 0xFFFFFFFFL).toInt(); if (x == 0) x = 1
    val rng = { x = x xor (x shl 13); x = x xor (x ushr 17); x = x xor (x shl 5); (x.toLong() and 0xFFFFFFFFL) / 4294967296.0 }
    val u = listOf0(c["uids"]).map { it.toString() }.toMutableList()
    for (i in u.size - 1 downTo 1) { val j = (rng() * (i + 1)).toInt(); val t = u[i]; u[i] = u[j]; u[j] = t }
    var S2 = 1; while (S2 < u.size) S2 *= 2
    val slots: List<String?> = u + List(S2 - u.size) { null }
    var cur: List<Pair<String?, String?>> = (0 until S2 / 2).map { Pair(slots[it], slots[S2 - 1 - it]) }
    var rs = listOf0(c["rounds"]).map { numD(it).toInt() }.sorted()
    val done = roundsDone(); val tot = HashMap<String, Int>()
    for (m in ranking(true)) tot[if (m.me) S.user!!.uid else m.uid] = m.tot
    val out = ArrayList<CRound>(); var champ: String? = TBD; val ptsBy = HashMap<Int, PtsR>(); var gs: Groups? = null
    val ptsOf = { r: Int ->
        ptsBy.getOrPut(r) {
            val isDone = done.contains(r); val isLive = !isDone && r == CUR && liveOn()
            val pts = HashMap<String, Int>(); if (isDone || isLive) for (e in newsPts(r)) pts[e.uid] = e.pts
            PtsR(isDone, isLive, isDone || isLive, pts)
        }
    }
    if (copaFmt(c) == "groups") {
        val gm = copaGM(u.size)
        gs = copaGroups(rs.take(gm), ptsOf, tot, u)
        cur = gs.pairs; rs = rs.drop(gm)
    }
    var st = 0
    while (st * legs < rs.size) {
        val lr = rs.subList(st * legs, minOf(rs.size, st * legs + legs)); val L = lr.map(ptsOf)
        val allDone = L.all { it.done }; val anyOn = L.any { it.show }
        val ties = cur.map { (a, b) ->
            if (a == null || b == null) Tie(a, b, null, null, if (a == null) b else a, bye = true)
            else if (a == TBD || b == TBD) Tie(a, b, null, null, TBD)
            else {
                val lg = L.mapIndexed { q, o -> Leg(lr[q], if (o.show) (o.pts[a] ?: 0) else null, if (o.show) (o.pts[b] ?: 0) else null) }
                val shown = lg.filter { it.pa != null }; var pa: Int? = null; var pb: Int? = null; var w: String? = TBD; var tb = false
                if (shown.isNotEmpty()) { pa = shown.sumOf { it.pa!! }; pb = shown.sumOf { it.pb!! } }
                if (allDone) {
                    val xa = pa ?: 0; val xb = pb ?: 0
                    if (xa > xb) w = a else if (xb > xa) w = b else { tb = true; val ta = tot[a] ?: 0; val tc = tot[b] ?: 0; w = if (ta > tc) a else if (tc > ta) b else (if (a < b) a else b) }
                }
                Tie(a, b, pa, pb, w, tb, false, lg)
            }
        }
        out.add(CRound(lr[0], lr, cur.size * 2, copaStage(cur.size * 2), if (allDone) "done" else if (anyOn) "live" else "wait", ties))
        val nx = ArrayList<Pair<String?, String?>>(); var q = 0
        while (q < ties.size) { nx.add(Pair(ties[q].w, if (q + 1 < ties.size) ties[q + 1].w else null)); q += 2 }
        champ = if (ties.isNotEmpty()) ties[0].w else TBD
        cur = nx; st++
    }
    return Bracket(out, if (champ == TBD) null else champ, S2, legs, gs)
}

class Mine(val st: String, val R: CRound? = null, val t: Tie? = null, val g: Group? = null, val pos: Int = 0)
fun copaMine(br: Bracket): Mine? {
    val me = S.user!!.uid; var last: Pair<CRound, Tie>? = null
    if (br.groups != null) {
        val gi = br.groups.groups.firstOrNull { it.uids.contains(me) } ?: return null
        if (!br.groups.done) return Mine("grp", g = gi, pos = gi.rows.indexOfFirst { it.u == me } + 1)
    }
    for (R in br.rounds) {
        val t = R.ties.firstOrNull { it.a == me || it.b == me } ?: continue
        last = Pair(R, t)
        if (t.w == TBD) return Mine("next", R, t)
        if (t.w != me) return Mine("out", R, t)
    }
    return if (last != null && br.champ == me) Mine("champ") else if (last != null) Mine("wait", last.first, last.second) else if (br.groups != null) Mine("outg") else null
}

// ---------- puntos de cada mánager por jornada ----------
class NP(val uid: String, val n: String, val ph: String, val me: Boolean, val pts: Int, val sq: List<Long>)
fun newsPts(r: Int): List<NP> {
    val out = ArrayList<NP>(); val u = S.user ?: return out
    fun cp(uid: String, rp: Map<Int, Int>?, adv: Map<Int, Int>?): Int? {
        rp?.get(r)?.let { return it }
        val e = S.rsnap[r]?.get(uid)
        if (e != null && e.okFalse) return null
        if (e?.lu != null) return sumLineup(LU(e.lu, e.co, e.cp), r) + (if (advTeams(r) != null) (adv?.get(r) ?: 0) else 0)
        return null
    }
    var mine = cp(u.uid, S.rp, S.adv)
    if (mine == null && !lateIn(r, u.uid) && (S.r0 == null || r >= S.r0!!) && S.rsnap[r].isNullOrEmpty()) mine = lineupRound(r)
    if (mine != null && !lateIn(r, u.uid) && (S.r0 == null || r >= S.r0!!)) out.add(NP(u.uid, u.name.ifEmpty { "Tú" }, S.ph, true, mine, S.squad.mapNotNull { toA(it) }))
    for (m in S.rv) {
        if (lateIn(r, m.uid) || (m.r0 != null && r < m.r0)) continue
        val v = cp(m.uid, m.rp, m.adv) ?: continue
        out.add(NP(m.uid, m.n, m.ph, false, v, m.sq))
    }
    return out.sortedByDescending { it.pts }
}
fun newsStar(r: Int): Pair<Int, Int>? {
    var best: Pair<Int, Int>? = null
    for (p in P) { if (p.p == "ENT") continue; val v = p.jp[r] ?: continue; if (best == null || v > best.second) best = Pair(p.id, v) }
    return best
}

// ---------- medallas ----------
class Med { var pk = 0; var g = 0; var s = 0; var b = 0; var big = 0; var best = 0; var run = 0; var cur = 0; var last: Pair<String, Int>? = null; var cup = 0; var cl = 0
    var lead = 0; var up = 0; var c50 = 0; var r50 = 0; var ad = 0
    /** Jornada en que se consiguió cada logro, mejor subida, mejor puesto y quinielas jugadas (sala de trofeos). */
    val at = HashMap<String, Int>(); var mup = 0; var bp = 0; var pdn = 0
    /** Puesto en la general al acabar cada jornada: (jornada, puesto, mánagers). */
    val pos = ArrayList<Triple<Int, Int, Int>>() }
private var MEDC: Map<String, Med>? = null
private var MEDK = ""
fun medals(): Map<String, Med> {
    if (!REAL || FIX == null || S.user == null) return emptyMap()
    val done = roundsDone()
    val key = toJson(norm(S.rules["copa"])) + toJson(norm(S.rules["cl"])) + done.joinToString(",") + "|" + S.rv.size + "|" + S.rp.size + "|" + S.rv.joinToString(",") { it.rp.size.toString() } + "|" + toJson(LinkedHashMap<String, Any?>(S.pd)) + S.rv.joinToString("") { toJson(LinkedHashMap<String, Any?>(it.pd)) }
    if (MEDC != null && MEDK == key) return MEDC!!
    val out = LinkedHashMap<String, Med>()
    fun get(u: String) = out.getOrPut(u) { Med() }
    val cum = LinkedHashMap<String, Int>(); val prevPos = HashMap<String, Int>()
    val pdOf = LinkedHashMap<String, Map<String, String>>(); S.user?.let { pdOf[it.uid] = S.pd }; for (m in S.rv) pdOf[m.uid] = m.pd
    for (r in done) {
        val L = newsPts(r); if (L.size < 2) continue
        val got = HashSet<String>()
        for (x in L) {
            val m = get(x.uid); val rk = L.count { it.pts > x.pts } + 1
            when (rk) { 1 -> { m.g++; m.last = Pair("g", r); if (m.g >= 5) m.at.putIfAbsent("g5", r) }; 2 -> { m.s++; m.last = Pair("s", r) }; 3 -> { m.b++; m.last = Pair("b", r) } }
            if (rk <= 3) { got.add(x.uid); m.cur++; if (m.cur > m.run) m.run = m.cur; if (m.run >= 3) m.at.putIfAbsent("run", r) } else m.cur = 0
            if (x.pts >= 70) { m.big++; m.at.putIfAbsent("big", r) }
            if (x.pts >= 90) m.at.putIfAbsent("j90", r)
            if (x.pts > m.best) m.best = x.pts
            if (x.pts >= 50) { m.c50++; if (m.c50 > m.r50) m.r50 = m.c50; if (m.r50 >= 5) m.at.putIfAbsent("r50", r) } else m.c50 = 0
            cum[x.uid] = (cum[x.uid] ?: 0) + x.pts
        }
        for ((u, m) in out) if (!got.contains(u)) m.cur = 0
        val inR = L.map { it.uid }.toHashSet()
        for ((u, m) in out) if (!inR.contains(u)) m.c50 = 0
        // clasificación general al acabar la jornada: líder, remontada y gráfica de posición
        for (u in cum.keys.toList()) {
            val p = 1 + cum.values.count { it > cum[u]!! }; val m = get(u)
            if (p == 1) { m.lead++; m.at.putIfAbsent("lead", r) }
            if (m.bp == 0 || p < m.bp) m.bp = p
            prevPos[u]?.let { val cl = it - p; if (cl > m.mup) m.mup = cl; if (cl >= 3) { m.up++; m.at.putIfAbsent("up", r) } }
            m.pos.add(Triple(r, p, cum.size)); prevPos[u] = p
        }
        // quiniela: acierta quien apostó por el ganador (o por uno de los empatados arriba)
        val win = L.filter { it.pts == L[0].pts }.map { it.uid }.toHashSet()
        for ((u, pd) in pdOf) { val b = pd[r.toString()] ?: continue; val mm = get(u); mm.pdn++; if (win.contains(b)) { mm.ad++; mm.at.putIfAbsent("ad", r) } }
    }
    withCmp("copa") { copaBracket() }?.champ?.let { get(it).cup = 1 }
    withCmp("cl") { copaBracket() }?.champ?.let { get(it).cl = 1 }
    MEDC = out; MEDK = key; return out
}
fun medOf(uid: String): Med = (medals()[uid] ?: Med()).also { it.pk = try { Pk.wins(uid) } catch (e: Exception) { 0 } }
/** Logro: emoji, nombre, descripción, conseguido, progreso (cur de max), jornada en que se ganó y texto de progreso. */
class Tro(val e: String, val n: String, val d: String, val ok: Boolean, val cur: Int = 0, val max: Int = 1, val at: Int? = null, val lab: String = "")
/** Logros de la sala de trofeos (trophies() de la web), en el mismo orden y con el mismo progreso. */
fun trophies(m: Med): List<Tro> {
    fun q(c: Int, x: Int) = c.coerceIn(0, x)
    val mup = m.mup
    return listOf(
        Tro("🔥", "Racha", "3 jornadas seguidas en el podio", m.run >= 3, q(m.run, 3), 3, m.at["run"], q(m.run, 3).toString() + "/3 jornadas seguidas"),
        Tro("⭐", "Jornada de 70", "Una jornada de 70 puntos o más", m.big > 0, q(m.best, 70), 70, m.at["big"], "Tu mejor jornada: " + m.best + " pts"),
        Tro("💯", "Jornada de 90", "Una jornada de 90 puntos o más", m.best >= 90, q(m.best, 90), 90, m.at["j90"], "Tu mejor jornada: " + m.best + " pts"),
        Tro("👑", "Rey de la liga", "5 victorias de jornada", m.g >= 5, q(m.g, 5), 5, m.at["g5"], q(m.g, 5).toString() + "/5 victorias"),
        Tro("🔝", "Líder", "Acaba una jornada primero en la general", m.lead > 0, if (m.lead > 0) 1 else 0, 1, m.at["lead"], if (m.bp > 0) "Tu mejor puesto: " + m.bp + ".º" else "Aún sin jornadas"),
        Tro("🚀", "Remontada", "Sube 3 puestos o más en una jornada", m.up > 0, q(mup, 3), 3, m.at["up"], "Tu mejor subida: " + mup + (if (mup == 1) " puesto" else " puestos")),
        Tro("📈", "Regular", "5 jornadas seguidas de 50 puntos o más", m.r50 >= 5, q(m.r50, 5), 5, m.at["r50"], q(m.r50, 5).toString() + "/5 jornadas seguidas"),
        Tro("🔮", "Adivino", "Acierta el ganador de una jornada en la quiniela", m.ad > 0, if (m.ad > 0) 1 else 0, 1, m.at["ad"], "Quinielas jugadas: " + m.pdn),
        Tro("🏆", "Campeón de Copa", "Gana la Copa de la liga", m.cup > 0, if (m.cup > 0) 1 else 0, 1, null, "Gana la final de la Copa"),
        Tro("⭐", "Campeón de Champions", "Gana la Champions de la liga", m.cl > 0, if (m.cl > 0) 1 else 0, 1, null, "Gana la final de la Champions"),
        Tro("⚽", "Rey del penalti", "Gana la Tanda de penaltis de un mes", m.pk > 0, if (m.pk > 0) 1 else 0, 1, null, if (m.pk > 0) "Meses ganados: " + m.pk else "Sé el mejor de la liga en un mes"))
}
fun cupValid(s: String?): Boolean {
    val a = s?.let { Regex("^\\s*-?\\d+").find(it)?.value?.trim()?.toIntOrNull() } ?: return false
    val b = FIX?.season?.let { Regex("^\\s*-?\\d+").find(it)?.value?.trim()?.toIntOrNull() } ?: return false
    return a > 0 && b > 0 && b - a >= 0 && b - a <= 1
}
private fun champSeason(k: String): String? {
    var best: String? = null; val u = S.user ?: return null
    for ((_, l) in Cloud.LD) {
        val ch = mapOf0(mapOf0(l["rules"])[k])["champ"] as? Map<*, *> ?: continue
        val s = ch["season"]?.toString()
        if (ch["uid"] == u.uid && cupValid(s) && (best == null || s!! > best)) best = s
    }
    return best
}
fun myCup(): String? = champSeason("copa")
fun myCl(): String? = champSeason("cl")
fun cupOf(uid: String): String? = if (uid == S.user?.uid) myCup() else S.rv.firstOrNull { it.uid == uid }?.cup?.takeIf { cupValid(it) }
fun clOf(uid: String): String? = if (uid == S.user?.uid) myCl() else S.rv.firstOrNull { it.uid == uid }?.cl?.takeIf { cupValid(it) }
/** medTag de la web en texto: 🥇3 ⭐ 🏆 */
fun medTag(uid: String): String {
    val m = medOf(uid)
    val k = if (m.g > 0) "🥇" + m.g else if (m.s > 0) "🥈" + m.s else if (m.b > 0) "🥉" + m.b else ""
    return listOf(k, if (clOf(uid) != null) "⭐" else "", if (cupOf(uid) != null) "🏆" else "").filter { it.isNotEmpty() }.joinToString(" ")
}
fun medCheck() {
    try {
        val u = S.user ?: return
        val k = "helios.med." + u.uid + "." + S.lg.id; val m = medOf(u.uid); val n = m.g + m.s + m.b
        val cur = "$n,${m.big},${if (m.run >= 3) 1 else 0}"; val old = Prefs.get(k)
        Prefs.set(k, cur)
        if (old == null || old == cur) return
        val o = old.split(",").map { it.toIntOrNull() ?: 0 }
        if (n > o[0] && m.last != null) toast("Nueva medalla: " + mapOf("g" to "🥇 Oro", "s" to "🥈 Plata", "b" to "🥉 Bronce")[m.last!!.first] + " en la jornada " + m.last!!.second)
        else if (m.big > o[1]) toast("Nueva medalla: ⭐ Jornada de 70")
        else if (m.run >= 3 && o[2] == 0) toast("Nueva medalla: 🔥 Racha")
    } catch (e: Exception) {}
    // logros nuevos (la primera vez solo se apuntan, sin aviso)
    try {
        val u = S.user ?: return
        val k2 = "helios.tro." + u.uid + "." + S.lg.id; val T = trophies(medOf(u.uid)); val got = T.filter { it.ok }.map { it.n }
        val o2 = Prefs.get(k2)
        Prefs.set(k2, got.joinToString("|"))
        if (o2 == null) return
        val prev = o2.split("|").toSet()
        T.firstOrNull { it.ok && !prev.contains(it.n) }?.let { toast("Nuevo logro: " + it.e + " " + it.n) }
    } catch (e: Exception) {}
}

private var sealing = false
fun copaSeal() {
    try {
        if (sealing || !REAL || !S.lg.admin || FIX == null || !S.mLoaded || !S.rsLoaded || S.rv.isEmpty()) return
        for (k in listOf("copa", "cl")) withCmp(k) {
            val c = copaCfg() ?: return@withCmp
            if (c["champ"] != null) return@withCmp
            val br = copaBracket() ?: return@withCmp
            val ch = br.champ ?: return@withCmp
            sealing = true
            val nc = LinkedHashMap(c); nc["champ"] = linkedMapOf("uid" to ch, "name" to copaName(ch), "season" to FIX!!.season, "prize" to jsNum(copaPrize(c)), "claimed" to false)
            S.rules[k] = nc
            Cloud.rulesChanged()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ sealing = false }, 4000)
        }
    } catch (e: Exception) { sealing = false }
}

/** Marcador flotante de tu cruce de Copa/Champions en directo. */
class Cpl(val t: String, val k: String, val n: String, val l: Int, val r: Int, val x: String, val u: String = "", val hu: String = "", val home: Boolean = false, val st: String = "")
fun cplTies(): List<Cpl> {
    val out = ArrayList<Cpl>()
    val u = S.user ?: return out
    if (!(REAL && FIX != null && CUR != 0 && S.lg.id != null && liveOn())) return out
    if (roundsDone().contains(CUR)) return out
    val me = u.uid
    for ((k, t0) in listOf("copa" to "Copa", "cl" to "Champions")) {
        try {
            withCmp(k) {
                val c = copaCfg() ?: return@withCmp
                if (!copaDrawn(c) || !listOf0(c["rounds"]).map { numD(it).toInt() }.contains(CUR)) return@withCmp
                val br = copaBracket() ?: return@withCmp
                var hit: Cpl? = null
                fun mk(t: Tie, pa: Int, pb: Int, x: String, home: String? = null): Cpl { val im = t.a == me; val hu = home ?: t.a ?: ""; return Cpl(t0, k, if (im) copaName(t.b) else copaName(t.a), if (im) pa else pb, if (im) pb else pa, x, (if (im) t.b else t.a) ?: "", hu, hu == me, Stad.name(hu)) }
                if (br.groups != null && !br.groups.done) for (G in br.groups.groups) for (dy in G.days) {
                    if (hit != null || dy.r != CUR) continue
                    for (t in dy.ties) if (hit == null && (t.a == me || t.b == me) && t.pa != null && t.w == TBD) hit = mk(t, t.pa, t.pb!!, "Grupo ${G.name} · jornada $CUR", t.h)
                }
                if (hit == null) for (R in br.rounds) {
                    if (hit != null || !R.rs.contains(CUR)) continue
                    for (t in R.ties) {
                        if (hit != null || t.bye || t.w != TBD || t.legs.isEmpty() || !(t.a == me || t.b == me)) continue
                        val lg = t.legs.firstOrNull { it.r == CUR } ?: continue
                        if (lg.pa == null) continue
                        val two = t.legs.size > 1
                        var x = R.stage + (if (two) (if (R.rs.indexOf(CUR) == 0) " · ida" else " · vuelta") else " · jornada $CUR")
                        if (two && t.pa != null) x += " · global " + (if (t.a == me) "${t.pa}–${t.pb}" else "${t.pb}–${t.pa}")
                        hit = mk(t, lg.pa, lg.pb!!, x, if (two && R.rs.indexOf(CUR) > 0) t.b else t.a)
                    }
                }
                hit?.let { out.add(it) }
            }
        } catch (e: Exception) {}
    }
    return out
}

/** Gaceta automática: se abre cuando hay una jornada nueva cerrada que no has visto. */
fun newsKey() = "helios.news." + (S.user?.uid ?: "") + "." + (S.lg.id ?: "")
fun newsSeen(): Int = Prefs.get(newsKey())?.toIntOrNull() ?: 0
fun newsMark(r: Int) { Prefs.set(newsKey(), r.toString()) }
fun newsCheck() {
    if (!REAL || S.user == null || S.lg.id == null || !S.rsLoaded || S.rv.isEmpty() || FIX == null || PTS == null || LAST == 0) return
    medCheck()
    if (Ui.newsR != null) return
    if (newsSeen() >= LAST) { Ui.annAuto(); return }
    Ui.newsAuto()
}
