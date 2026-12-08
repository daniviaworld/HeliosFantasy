package com.daniviaworld.helios

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** localStorage de la web. */
object Prefs {
    private var sp: SharedPreferences? = null
    fun init(c: Context) { sp = c.getSharedPreferences("helios", Context.MODE_PRIVATE) }
    fun get(k: String): String? = sp?.getString(k, null)
    fun set(k: String, v: String) { sp?.edit()?.putString(k, v)?.apply() }
    fun remove(k: String) { sp?.edit()?.remove(k)?.apply() }
    fun del(k: String) { sp?.edit()?.remove(k)?.apply() }
    private fun pfKey() = "helios.pf." + (S.user?.uid ?: "")
    fun pfLoad(d: Map<String, Any?>?) {
        var l: List<Long>? = null; var lt = 0L
        try {
            val j = get(pfKey())?.let { org.json.JSONObject(it) }
            if (j != null) { val a = j.optJSONArray("l"); if (a != null) { l = (0 until a.length()).mapNotNull { a.opt(it) as? Number }.map { it.toLong() } }; lt = j.optLong("t", 0) }
        } catch (e: Exception) {}
        val dt = numL(d?.get("pfT")) ?: 0L
        if (l != null && lt >= dt) { S.pf = l.toMutableList(); S.pfT = lt }
        else { S.pf = listOf0(d?.get("pf")).mapNotNull { (it as? Number)?.toLong() }.toMutableList(); S.pfT = dt }
    }
    fun pfSave() { set(pfKey(), "{\"l\":[" + S.pf.joinToString(",") + "],\"t\":" + S.pfT + "}") }
}

/** JSON determinista (orden de inserción), solo para comparar payloads como lastSaved de la web. */
fun toJson(x: Any?): String = when (x) {
    null -> "null"
    is String -> org.json.JSONObject.quote(x)
    is Map<*, *> -> x.entries.joinToString(",", "{", "}") { org.json.JSONObject.quote(it.key.toString()) + ":" + toJson(it.value) }
    is List<*> -> x.joinToString(",", "[", "]") { toJson(it) }
    is Double -> if (x == floor(x) && abs(x) < 9e15) x.toLong().toString() else x.toString()
    is Float -> toJson(x.toDouble())
    else -> x.toString()
}

fun fbErr(e: Throwable?): String {
    val c = when (e) {
        is com.google.firebase.auth.FirebaseAuthException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> "auth/invalid-email"; "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> "auth/invalid-credential"
            "ERROR_EMAIL_ALREADY_IN_USE" -> "auth/email-already-in-use"; "ERROR_WEAK_PASSWORD" -> "auth/weak-password"
            "ERROR_TOO_MANY_REQUESTS" -> "auth/too-many-requests"; "ERROR_OPERATION_NOT_ALLOWED" -> "auth/operation-not-allowed"; else -> e.errorCode
        }
        is com.google.firebase.FirebaseNetworkException -> "auth/network-request-failed"
        is com.google.firebase.FirebaseTooManyRequestsException -> "auth/too-many-requests"
        is FirebaseFirestoreException -> when (e.code) { FirebaseFirestoreException.Code.PERMISSION_DENIED -> "permission-denied"; FirebaseFirestoreException.Code.UNAVAILABLE -> "unavailable"; else -> e.code.name.lowercase().replace('_', '-') }
        is HeliosErr -> e.code
        else -> ""
    }
    val m = mapOf(
        "auth/invalid-email" to "El correo no es válido.", "auth/invalid-credential" to "Correo o contraseña incorrectos.",
        "auth/email-already-in-use" to "Ya existe una cuenta con ese correo.", "auth/weak-password" to "La contraseña debe tener al menos 6 caracteres.",
        "auth/too-many-requests" to "Demasiados intentos. Espera unos minutos.", "auth/network-request-failed" to "Sin conexión. Comprueba tu internet.",
        "auth/operation-not-allowed" to "El acceso con correo no está activado en Firebase.",
        "permission-denied" to "No tienes permiso para hacer eso. Revisa las reglas de Firestore.", "unavailable" to "Sin conexión con Firebase. Inténtalo de nuevo."
    )
    return m[c] ?: ("No se pudo completar la acción (" + (c.ifEmpty { "error" }) + ").")
}
class HeliosErr(val code: String) : Exception(code)

@Suppress("UNCHECKED_CAST")
fun parseFix(x: Map<String, Any?>?): Fix? {
    if (x == null) return null
    val ms = ArrayList<Match>()
    for (m0 in listOf0(x["matches"])) {
        val m = mapOf0(m0); val h = m["h"] as? String; val a = m["a"] as? String
        ms.add(Match((m["id"] ?: "").toString(), h, a, (m["hn"] as? String) ?: TEAMN[h] ?: h ?: "", (m["an"] as? String) ?: TEAMN[a] ?: a ?: "",
            (m["d"] as? String) ?: "", (m["st"] as? String) ?: "pre", norm(m["hs"]), norm(m["as"]), numL(m["r"])?.toInt(), truthy(m["adv"])))
    }
    return Fix((x["season"] ?: "").toString(), ms)
}

object Cloud {
    val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val fns: FirebaseFunctions by lazy { FirebaseFunctions.getInstance("europe-west1") }
    val scope = MainScope()
    private val h = Handler(Looper.getMainLooper())
    private val unsubs = HashMap<String, ListenerRegistration>()
    var LD: MutableMap<String, Map<String, Any?>> = HashMap()
    var lastSaved = ""
    var loadingLeague = false
    var busy = false
    var pendingEnter: String? = null
    var showCreated = false
    var mktInit = false
    var catBusy = false
    var CATERR = ""
    var pendingName = ""
    var SEED_EX: List<Long> = emptyList()
    private val saveR = Runnable { saveNow() }
    const val APPV = "2026-11-26"

    fun lg(id: String = S.lg.id!!) = db.collection("leagues").document(id)

    // ---------- guardado ----------
    fun saveNow() {
        h.removeCallbacks(saveR)
        val u = S.user ?: return; val lid = S.lg.id ?: return
        if (loadingLeague || !REAL) return
        val p = payload(); val j = toJson(p); if (j == lastSaved) return; lastSaved = j
        lg(lid).collection("members").document(u.uid).set(p).addOnFailureListener { e -> lastSaved = ""; toast("No se pudo guardar: " + fbErr(e)) }
    }
    fun queueSave() { if (S.user == null || S.lg.id == null || loadingLeague) return; h.removeCallbacks(saveR); h.postDelayed(saveR, 700) }

    // ---------- sesión ----------
    fun startAuth() {
        auth.addAuthStateListener { fa ->
            val u = fa.currentUser
            S.authReady = true
            if (u == null) { detachAll(); S.user = null; S.leagues = emptyList(); S.lg = NOLG(); S.rv = emptyList(); S.tab = "leagues"; loadingLeague = false; lastSaved = ""; S.fav = ""; render(); return@addAuthStateListener }
            if (S.user?.uid == u.uid) return@addAuthStateListener
            S.fav = "" // el equipo favorito es de cada cuenta: llega con su ficha de la liga
            S.user = User(u.uid, u.displayName?.takeIf { it.isNotEmpty() } ?: pendingName.ifEmpty { (u.email ?: "").substringBefore('@').ifEmpty { "Mánager" } }, u.email ?: "")
            S.ph = Prefs.get("helios.ph." + u.uid) ?: ""
            if (REAL) startLeagues() else loadCatalog()
            Cr.reset(); Sup.reset(); render(); beatStart(); h.postDelayed({ supLoad() }, 2500); h.postDelayed({ Push.sync(); Push.openTag() }, 1500)
        }
    }
    fun signOut() { saveNow(); Push.unlink(); auth.signOut() }

    private var ptsT: Runnable? = null
    fun loadCatalog() {
        if (REAL || catBusy) return
        catBusy = true; CATERR = ""; render()
        val tries = ++catTry
        // si Firebase no contesta en 25 s, se avisa en vez de dejar la pantalla colgada
        h.postDelayed({ if (tries == catTry && catBusy && !REAL) { catBusy = false; CATERR = "timeout"; render() } }, 25000)
        CrashLog.step = "pidiendo jugadores"
        db.collection("catalog").document("main").get().addOnSuccessListener { d ->
            CrashLog.step = "jugadores recibidos"
            if (tries != catTry) return@addOnSuccessListener
            catBusy = false
            val x = if (d.exists()) d.data else null
            if (x == null || listOf0(x["players"]).size < 100 || x["teams"] == null) { CATERR = "empty"; render(); return@addOnSuccessListener }
            CrashLog.step = "applyCatalog"
            try { applyCatalog(x) } catch (e: Exception) { CrashLog.save(e); CATERR = "Error interno: " + e; render(); return@addOnSuccessListener }
            refreshPts {
                if (ptsT == null) {
                    val r = object : Runnable { override fun run() { if (liveWindow() || now() - lastPts >= 600000) refreshPts { softRender() }; h.postDelayed(this, 60000) } }
                    ptsT = r; h.postDelayed(r, 60000)
                }
                if (S.user != null) startLeagues()
                render()
            }
        }.addOnFailureListener { e -> if (tries != catTry) return@addOnFailureListener; catBusy = false; CATERR = fbErr(e) + " [" + (e.message ?: e.javaClass.simpleName) + "]"; render() }
    }
    private var catTry = 0
    /** Al volver a la app: refresca puntos como haría el temporizador de la web. */
    fun onResume() { if (REAL && now() - lastPts >= 60000) refreshPts { softRender() }; beat() }

    fun refreshPts(done: () -> Unit = {}) {
        if (!REAL) { done(); return }
        lastPts = now()
        scope.launch(CrashLog.handler) {
            suspend fun g(c: String, d: String): DocumentSnapshot? = try { db.collection(c).document(d).get().await() } catch (e: Exception) { null }
            CrashLog.step = "pidiendo puntos"
            val r0 = g("catalog", "fixtures"); val r1 = g("points", "season"); val r2 = g("points", "live"); val r3 = g("points", "ideal"); val r4 = g("points", "avail")
            if (r4 != null && r4.exists()) AVAIL = r4.data
            LIVE = if (r2 != null && r2.exists()) r2.data else null
            IDEAL = if (r3 != null && r3.exists()) mapOf0(r3.data?.get("r")) else IDEAL
            FIX = if (r0 != null && r0.exists()) parseFix(r0.data) else null
            PTS = if (r1 != null) (if (r1.exists()) r1.data else mapOf("pl" to emptyMap<String, Any?>(), "coach" to emptyMap<String, Any?>())) else null
            val lm = mapOf0(LIVE?.get("m"))
            if (FIX != null && lm.isNotEmpty()) for (m in FIX!!.matches) {
                val x = lm[m.id] as? Map<*, *> ?: continue
                if (m.st != "post" && (m.st == "in" || m.t <= now())) { m.hs = norm(x["hs"]); m.aS = norm(x["as"]); m.st = "in" }
            }
            CrashLog.step = "applyPoints"
            try { applyPoints() } catch (e: Exception) { CrashLog.save(e); toast("Error al calcular los puntos: " + e) }
            CrashLog.step = "tras puntos"
            try { done() } catch (e: Exception) { CrashLog.save(e); toast("Error: " + e); render() }
        }
    }

    fun startLeagues() {
        val u = S.user ?: return
        unsubs.remove("leagues")?.remove()
        unsubs["leagues"] = db.collection("leagues").whereArrayContains("memberUids", u.uid).addSnapshotListener { qs, e ->
            if (e != null) { toast(fbErr(e)); return@addSnapshotListener }
            if (qs == null) return@addSnapshotListener
            CrashLog.step = "ligas recibidas"
            LD = HashMap()
            S.leagues = qs.documents.map { d -> val x = d.data ?: emptyMap(); LD[d.id] = x; LeagueRef(d.id, (x["name"] as? String) ?: "", x["adminUid"] == u.uid, (x["code"] as? String) ?: "", listOf0(x["memberUids"]).size) }
            val cur = S.leagues.firstOrNull { it.id == S.lg.id }
            if (cur != null) {
                S.lg = cur; S.rules = mergeRules(mapOf0(LD[cur.id]!!["rules"])); rulesBase = norm(S.rules)
                try { val mc = myCup().toString() + "|" + myCl(); if (mc != S.cupSeen) { S.cupSeen = mc; queueSave() } } catch (x: Exception) {}
            } else if (S.lg.id != null) { detachMembers(); S.lg = NOLG(); S.rv = emptyList(); S.tab = "leagues" }
            val pe = pendingEnter
            if (pe != null && S.leagues.any { it.id == pe }) { pendingEnter = null; cloudEnter(pe) }
            else if (S.lg.id == null && !busy && pendingEnter == null && !loadingLeague && S.leagues.isNotEmpty()) {
                val last = Prefs.get("helios.last") ?: ""
                val t = S.leagues.firstOrNull { it.id == last } ?: S.leagues[0]; cloudEnter(t.id!!)
            }
            softRender()
        }
    }

    fun detachMembers() {
        S.clog = emptyList(); S.ann = Ann(); S.deals = emptyList(); S.bpub = emptyList(); S.rsnap = emptyMap(); S.rsLoaded = false; S.pkd = emptyMap()
        for (k in listOf("members", "market", "news", "deals", "bidpub", "rounds", "draft", "clog", "ann", "pk")) unsubs.remove(k)?.remove()
        LL.detach()
    }
    fun detachAll() { for (r in unsubs.values) r.remove(); unsubs.clear() }

    // ---------- plantilla inicial ----------
    private fun takenBy(docs: List<DocumentSnapshot>): List<Long> {
        val ex = ArrayList<Long>()
        for (m in docs) { if (m.id == S.user?.uid) continue; val x = m.data ?: continue; listOf0(x["squad"]).forEach { a -> numL(a)?.let { ex.add(it) } }; mapOf0(x["selling"]).keys.forEach { a -> a.toLongOrNull()?.let { ex.add(it) } } }
        return ex
    }
    private fun balancedSquad(ok: (String) -> List<Int>): List<Int> {
        val need = linkedMapOf("POR" to 2, "DEF" to 5, "MED" to 5, "DEL" to 3)
        val pools = HashMap<String, List<Int>>(); var target = 0.0; val all = ArrayList<Double>()
        for ((pos, n) in need) {
            val full = P.filter { it.p == pos && !it.x && !SEED_EX.contains(it.a) }.map { VAL[it.id] }
            val mean = if (full.isNotEmpty()) full.sum() / full.size else 0.0; target += mean * n; all.addAll(full)
            pools[pos] = ok(pos)
        }
        all.sort(); val p90 = if (all.isNotEmpty()) all[floor(all.size * 0.9).toInt()] else 0.0
        var best: List<Int>? = null; var bd = 1e18
        repeat(500) {
            val sq = ArrayList<Int>(); for ((pos, n) in need) sq.addAll(shuffleAny(pools[pos]!!).take(n))
            var tot = 0.0; var stars = 0; val c = HashMap<String, Int>(); var mx = 0
            for (id in sq) { val v = VAL[id]; tot += v; if (v >= p90) stars++; val k = P[id].t; c[k] = (c[k] ?: 0) + 1; if (c[k]!! > mx) mx = c[k]!! }
            val d = abs(tot - target) + (if (stars > 2) target else 0.0) + (if (mx > 3) target * 0.3 else 0.0)
            if (d < bd) { bd = d; best = sq }
        }
        return best ?: emptyList()
    }
    /** seedTeam de la web (solo la parte real). */
    private fun seedTeam(budget: Double, draft: Boolean) {
        val ok = { pos: String -> P.filter { it.p == pos && !it.x && !SEED_EX.contains(it.a) }.map { it.id } }
        var squad = balancedSquad(ok) + shuffleAny(ok("ENT")).take(1)
        if (draft) squad = emptyList()
        S.dr = draft
        S.squad = squad.toMutableList(); S.coach = squad.firstOrNull { P[it].p == "ENT" }
        S.lineup = emptyLineup(); S.cash = budget; S.bids = LinkedHashMap(); S.listings = ArrayList()
        S.mtab = "market"; S.ttab = "lineup"; S.sort = "tot"; S.myTot = 0; S.role = LinkedHashMap(); S.rp = LinkedHashMap(); S.adv = LinkedHashMap()
        S.r0 = if (CUR != 0) CUR else null; S.ptsR = null; S.cap = null; S.pm = LinkedHashMap(); S.shAt = 0; S.bp = emptyMap(); S.ip = emptyMap(); S.ln = emptyMap(); S.lo = emptyMap()
        applyFormation("4-3-3")
    }
    private class Snap(val squad: MutableList<Int>, val coach: Int?, val cap: Int?, val lineup: MutableMap<String, MutableList<Int?>>, val role: MutableMap<Int, String>, val cash: Double, val formation: String,
        val saved: Boolean, val bids: MutableMap<Int, Double>, val listings: MutableList<Listing>, val myTot: Int, val rp: MutableMap<Int, Int>, val adv: MutableMap<Int, Int>, val r0: Int?, val pm: MutableMap<String, Any?>,
        val shAt: Long, val bp: Map<String, Any?>, val ip: Map<String, Any?>, val ln: Map<String, Any?>, val lo: Map<String, Any?>, val dr: Boolean, val rules: MutableMap<String, Any?>)
    private fun snap() = Snap(S.squad, S.coach, S.cap, S.lineup, S.role, S.cash, S.formation, S.saved, S.bids, S.listings, S.myTot, S.rp, S.adv, S.r0, S.pm, S.shAt, S.bp, S.ip, S.ln, S.lo, S.dr, S.rules)
    private fun load(o: Snap) { S.squad = o.squad; S.coach = o.coach; S.cap = o.cap; S.lineup = o.lineup; S.role = o.role; S.cash = o.cash; S.formation = o.formation; S.saved = o.saved; S.bids = o.bids; S.listings = o.listings; S.myTot = o.myTot; S.rp = o.rp; S.adv = o.adv; S.r0 = o.r0; S.pm = o.pm; S.shAt = o.shAt; S.bp = o.bp; S.ip = o.ip; S.ln = o.ln; S.lo = o.lo; S.dr = o.dr; S.rules = o.rules }
    fun genMember(budget: Double, draft: Boolean): Map<String, Any?> {
        val bak = snap(); seedTeam(budget, draft); val p = LinkedHashMap(payload()); load(bak); p["pd"] = LinkedHashMap<String, Any?>(); p["pdT"] = 0L
        // el equipo que te entregan al empezar queda protegido los días de «Protección tras fichar» (14 por defecto), como en la web
        val lu = now() + lockMsR(); val pm = LinkedHashMap<String, Any?>()
        for (x in (p["squad"] as? List<*>).orEmpty()) if (x is Number) pm[x.toLong().toString()] = linkedMapOf<String, Any?>("l" to lu)
        p["pm"] = pm
        return p
    }
    fun leagueInit(rules: MutableMap<String, Any?>) { seedTeam(numD(rules["budget"]), false); S.rules = rules; rulesBase = norm(rules) }

    // ---------- entrar en una liga ----------
    fun cloudEnter(id: String) {
        CrashLog.step = "entrando en liga"
        val l = S.leagues.firstOrNull { it.id == id } ?: return
        val u = S.user ?: return
        if (S.lg.id == id && !loadingLeague && unsubs["members"] != null) { S.tab = "liga"; render(); return }
        saveNow(); detachMembers()
        val rules = mergeRules(mapOf0(LD[id]?.get("rules")))
        Ui.sqSeen = null; Ui.sqSeenA = null; S.mLoaded = false; Ui.lvSeen = null; S.admOpen = false; S.lg = l; S.tab = "liga"; S.rv = emptyList(); S.mkt = null; S.mktRound = null; S.bidsRaw = null; S.rev = 0; mktInit = false; SEED_EX = emptyList()
        leagueInit(rules)
        loadingLeague = true; lastSaved = ""; render()
        val ref = lg(id); val col = ref.collection("members")
        scope.launch {
            try {
                val d = col.document(u.uid).get().await()
                if (S.lg.id != id) return@launch
                var okM = true
                if (d.exists()) okM = applyMember(d.data!!)
                if (!d.exists() || !okM) {
                    val qs = col.get().await(); SEED_EX = takenBy(qs.documents); leagueInit(rules); S.rev = if (d.exists()) (numL(d.data?.get("rev")) ?: 0L) else 0L
                }
                if (S.lg.id != id) return@launch
                if (d.exists() && okM) lastSaved = toJson(payload())
                SEED_EX = emptyList()
                try { val b = ref.collection("bids").document(u.uid).get().await(); if (b.exists()) S.bidsRaw = b.data } catch (e: Exception) {}
                if (S.lg.id != id) return@launch
                CrashLog.step = "liga cargada"
                loadingLeague = false
                Prefs.set("helios.last", id)
                attach(id)
                CrashLog.step = "settleRounds"
                settleRounds()
                CrashLog.step = "pintando liga"
                render()
                if (!d.exists() || !okM) saveNow()
                if (showCreated) { showCreated = false; sheetCreated() }
                Reveal.maybe(id)
            } catch (e: Exception) { loadingLeague = false; toast(fbErr(e)); render() }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun attach(id: String) {
        val u = S.user!!; val ref = lg(id)
        unsubs["members"] = ref.collection("members").addSnapshotListener { qs, e ->
            if (e != null) { toast(fbErr(e)); return@addSnapshotListener }
            if (qs == null || S.lg.id != id) return@addSnapshotListener
            val arr = ArrayList<Rv>()
            for (m in qs.documents) {
                val x = m.data ?: continue
                if (m.id == u.uid) {
                    if ((numL(x["pdT"]) ?: 0L) > S.pdT && x["pd"] is Map<*, *>) { S.pd = pdMap(x["pd"]); S.pdT = numL(x["pdT"]) ?: 0L }
                    if (x["rp"] != null) {
                        var add = false
                        for ((r, v) in intKeys(x["rp"])) if (S.rp[r] == null) { S.rp[r] = v; add = true }
                        if (x["r0"] != null && S.r0 == null) S.r0 = numL(x["r0"])?.toInt()
                        if (add) S.myTot = totalOf(S.rp, S.adv)
                    }
                    if (x["adv"] != null) { var a = false; for ((r, v) in intKeys(x["adv"])) if (S.adv[r] == null) { S.adv[r] = v; a = true }; if (a) S.myTot = totalOf(S.rp, S.adv) }
                    if (numL(x["v"]) == 2L && (numL(x["rev"]) ?: 0L) > S.rev) {
                        val wd = S.dr; applyMember(x)
                        if (wd && !S.dr && S.squad.size >= 11 && lineupN() == 0) { applyFormation(S.formation.ifEmpty { "4-3-3" }); S.saved = false; lastSaved = ""; queueSave() }
                        else lastSaved = toJson(payload())
                        toast("Tu plantilla y tu saldo se han actualizado")
                    }
                    continue
                }
                arr.add(rvOf(m.id, x))
            }
            S.rv = arr; S.mLoaded = true; rebuildListings(); softRender()
        }
        unsubs["market"] = ref.collection("market").document("state").addSnapshotListener { m, e ->
            if (e != null) { toast(fbErr(e)); return@addSnapshotListener }
            if (m == null || S.lg.id != id) return@addSnapshotListener
            S.mkt = if (m.exists()) m.data else null
            if (!m.exists() && S.lg.admin && !mktInit) { mktInit = true; initMarketState() }
            applyMarket(); softRender()
        }
        S.draft = null
        unsubs["draft"] = ref.collection("market").document("draft").addSnapshotListener { m, _ -> if (m == null || S.lg.id != id) return@addSnapshotListener; S.draft = if (m.exists()) m.data else null; softRender() }
        unsubs["deals"] = ref.collection("deals").addSnapshotListener { qs, _ ->
            if (qs == null || S.lg.id != id) return@addSnapshotListener
            S.deals = qs.documents.map { d -> val x = LinkedHashMap(d.data ?: emptyMap()); x["id"] = d.id; x }; softRender()
        }
        S.bpub = emptyList(); S.rsnap = emptyMap(); S.rsLoaded = false
        S.pkd = emptyMap()
        unsubs["pk"] = ref.collection("pk").addSnapshotListener { qs, _ -> if (qs == null || S.lg.id != id) return@addSnapshotListener; S.pkd = qs.documents.associate { it.id to (it.data ?: emptyMap()) }; softRender() }
        unsubs["bidpub"] = ref.collection("bidpub").addSnapshotListener { qs, _ -> if (qs == null || S.lg.id != id) return@addSnapshotListener; S.bpub = qs.documents.mapNotNull { it.data }; softRender() }
        unsubs["rounds"] = ref.collection("rounds").addSnapshotListener { qs, e ->
            if (S.lg.id != id) return@addSnapshotListener
            if (e != null || qs == null) { S.rsLoaded = true; settleRounds(); return@addSnapshotListener }
            val o = HashMap<Int, Map<String, Elig>>()
            for (d in qs.documents) {
                val x = d.data ?: continue; val r = numL(x["round"])?.toInt() ?: continue
                val el = LinkedHashMap<String, Elig>()
                for ((uid, v0) in mapOf0(x["elig"])) {
                    val v = mapOf0(v0)
                    val lu = (v["lu"] as? Map<*, *>)?.let { L -> POS.associateWith { q -> listOf0(L[q]).map { numL(it) } } }
                    el[uid] = Elig(v["ok"] == false, truthy(v["neg"]), lu, numL(v["co"]), numL(v["cp"]), (v["bn"] as? List<*>)?.mapNotNull { numL(it) },
                        (v["rl"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value.toString() })
                }
                o[r] = el
            }
            S.rsnap = o; S.rsLoaded = true; settleRounds(); softRender()
        }
        unsubs["news"] = ref.collection("news").orderBy("ts", Query.Direction.DESCENDING).limit(150).addSnapshotListener { qs, _ ->
            if (qs == null || S.lg.id != id) return@addSnapshotListener
            val hist = ArrayList<NewsIt>(); val feed = ArrayList<NewsIt>(); val act = ArrayList<NewsIt>(); val trs = ArrayList<TrIt>()
            for (n in qs.documents) {
                val x = n.data ?: continue; val to = x["to"] as? String; val ts = numL(x["ts"]) ?: 0L; val k = (x["k"] as? String)?.ifEmpty { null } ?: "fichaje"; val tx = (x["x"] as? String) ?: ""
                if (to == null && x["tr"] != null && !truthy(x["undone"])) trs.add(TrIt(n.id, ts, numL(x["a"]), mapOf0(x["tr"]), tx))
                if (to != null && to != u.uid) continue
                if (to == null || k == "mercado") act.add(NewsIt(k, ts, tx, to != null, numL(x["a"])))
                val it = NewsIt(k, ts, tx, to != null, numL(x["a"])); feed.add(it); if (to != null) hist.add(it)
            }
            S.act = act; S.trs = trs; S.hist = hist; S.news = feed + NewsIt("jornada", -1, "Bienvenido a «" + S.lg.name + "». Código de la liga: " + S.lg.code + ".")
            softRender()
        }
        unsubs["clog"] = ref.collection("clausulazos").addSnapshotListener { qs, _ -> if (qs == null || S.lg.id != id) return@addSnapshotListener; S.clog = qs.documents.mapNotNull { it.data }; softRender() }
        LL.attach(id)
        unsubs["ann"] = ref.collection("announce").addSnapshotListener { qs, _ ->
            if (qs == null || S.lg.id != id) return@addSnapshotListener
            var art: Map<String, Any?> = emptyMap(); var la: Map<String, Any?> = emptyMap(); val j = HashMap<String, Map<String, Any?>>(); val lj = HashMap<String, Map<String, Any?>>()
            for (d in qs.documents) { val x = d.data ?: continue; when { d.id == "art" -> art = x; d.id == "artl" -> la = x; Regex("^j\\d+$").matches(d.id) -> j[d.id.substring(1)] = x; Regex("^l\\d+$").matches(d.id) -> lj[d.id.substring(1)] = x } }
            S.ann = Ann(art, j, la, lj); softRender()
        }
    }

    fun rvOf(uid: String, x: Map<String, Any?>): Rv {
        val lu = (x["lineup"] as? Map<*, *>)?.let { L -> POS.associateWith { q -> listOf0(L[q]).map { numL(it) } } }
        val sell = LinkedHashMap<String, Double>(); for ((a, v) in mapOf0(x["selling"])) sell[a] = numD(v)
        return Rv(uid, (x["name"] as? String)?.ifEmpty { null } ?: "Mánager", numI(x["tot"]), numI(x["j"]), numD(x["val"]), numI(x["pl"]),
            listOf0(x["squad"]).mapNotNull { numL(it) }, sell, lu, numL(x["coach"]), numL(x["cap"]), intKeys(x["rp"]), intKeys(x["adv"]), numL(x["r0"])?.toInt(),
            mapOf0(x["pm"]), (x["ph"] as? String) ?: "", (x["fav"] as? String) ?: "", (x["cup"] as? String), (x["cl"] as? String), fnd = isFounder(uid), pd = pdMap(x["pd"]))
    }

    fun initMarketState(ownOv: Map<Long, Boolean>? = null) {
        val own = ownOv ?: ownedApi()
        val free = P.filter { own[it.a] != true && !it.x }.map { it.a }
        val pd = max(18, numI(S.rules["perDay"]).takeIf { it != 0 } ?: 18)
        val fc = shuffleAny(free.filter { it < 0 }).take(min(2, pd / 2))
        val lst = shuffleAny(fc + shuffleAny(free.filter { it >= 0 }).take(pd - fc.size))
        lg().collection("market").document("state").set(mapOf("end" to now() + 86400000, "round" to 1L, "values" to emptyMap<String, Any?>(), "listings" to lst))
            .addOnFailureListener { e -> mktInit = false; toast(fbErr(e)) }
    }

    fun goTo(lid: String) { pendingEnter = lid; if (S.leagues.any { it.id == lid }) { pendingEnter = null; cloudEnter(lid) } }

    private fun genCode(): String {
        val ch = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; var c: String
        do { c = "HELIOS-" + (1..4).map { ch[(Math.random() * ch.length).toInt()] }.joinToString("") } while (S.leagues.any { it.code == c })
        return c
    }
    fun cloudCreate(name: String, budget: Long, src: String, cap: Boolean, clause: Boolean, start: String, onErr: (String) -> Unit) {
        val u = S.user ?: return; val lid = db.collection("leagues").document().id
        busy = true; showCreated = true; saveNow()
        scope.launch {
            try {
                var code = ""; var tries = 0
                while (true) {
                    val c = genCode()
                    try { db.collection("codes").document(c).set(mapOf("leagueId" to lid, "adminUid" to u.uid)).await(); code = c; break }
                    catch (e: FirebaseFirestoreException) { if (++tries < 6 && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) continue; throw e }
                }
                val rules = linkedMapOf<String, Any?>("anon" to false, "perDay" to 18L, "bonus" to 0.1, "src" to src, "budget" to budget, "cap" to cap, "clause" to clause, "debt" to 20L, "ideal" to 0L, "clubMax" to 0L, "offerDays" to 2L, "lockDays" to 14L, "clauseMult" to 1.5, "start" to if (start == "draft") "draft" else "random")
                db.collection("leagues").document(lid).set(mapOf("name" to name, "adminUid" to u.uid, "adminName" to u.name, "code" to code, "memberUids" to listOf(u.uid), "rules" to rules, "createdAt" to FieldValue.serverTimestamp())).await()
                val bakR = S.rules; S.rules = mergeRules(rules)
                val pm = genMember(budget.toDouble(), start == "draft"); S.rules = bakR
                db.collection("leagues").document(lid).collection("members").document(u.uid).set(pm).await()
                if (start != "draft") Reveal.mark(lid)
                busy = false; goTo(lid)
            } catch (e: Exception) { busy = false; showCreated = false; onErr(fbErr(e)) }
        }
    }
    /** Máximo de mánagers por liga (igual que MAXM en la web). */
    val MAXM = 16
    fun cloudJoin(code: String, onDone: () -> Unit, onErr: (String) -> Unit) {
        val u = S.user ?: return
        busy = true; saveNow()
        scope.launch {
            try {
                val c = db.collection("codes").document(code).get().await()
                if (!c.exists()) throw HeliosErr("helios/nocode")
                val lid = c.getString("leagueId")!!
                if (S.leagues.any { it.id == lid }) throw HeliosErr("helios/already")
                db.collection("leagues").document(lid).update("memberUids", FieldValue.arrayUnion(u.uid)).await()
                val d = db.collection("leagues").document(lid).get().await()
                // liga llena (máximo MAXM mánagers): se deshace la entrada
                val mu = listOf0(d.data?.get("memberUids")).map { it.toString() }
                if (mu.size > MAXM && mu.indexOf(u.uid) >= MAXM) { db.collection("leagues").document(lid).update("memberUids", FieldValue.arrayRemove(u.uid)).await(); throw HeliosErr("helios/full") }
                val r = mergeRules(mapOf0(d.data?.get("rules")))
                val dd = try { db.collection("leagues").document(lid).collection("market").document("draft").get().await().exists() } catch (e: Exception) { false }
                val qs = db.collection("leagues").document(lid).collection("members").get().await()
                SEED_EX = takenBy(qs.documents)
                val bakR = S.rules; S.rules = r
                val pm = genMember(numD(r["budget"]), r["start"] == "draft" && !dd); S.rules = bakR; SEED_EX = emptyList()
                db.collection("leagues").document(lid).collection("members").document(u.uid).set(pm).await()
                if (listOf0(pm["squad"]).isNotEmpty()) Reveal.mark(lid)
                busy = false; onDone(); toast("Te has unido a la liga"); goTo(lid)
            } catch (e: Exception) {
                busy = false
                onErr(when ((e as? HeliosErr)?.code) { "helios/nocode" -> "No existe ninguna liga con ese código."; "helios/already" -> "Ya estás en esa liga."; "helios/full" -> "Esa liga está llena: ya tiene $MAXM mánagers."; else -> fbErr(e) })
            }
        }
    }
    fun cloudDeleteLeague(id: String) {
        val l = S.leagues.firstOrNull { it.id == id } ?: return; if (!l.admin) return
        val ref = lg(id); val code = l.code
        busy = true
        if (S.lg.id == id) { detachMembers(); S.lg = NOLG(); S.rv = emptyList(); S.tab = "leagues" }
        toast("Eliminando liga…"); render()
        scope.launch {
            try {
                for (u in listOf0(LD[id]?.get("memberUids"))) try { ref.collection("bids").document(u.toString()).delete().await() } catch (e: Exception) {}
                for (sub in listOf("bidpub", "rounds", "deals", "news", "market", "members")) {
                    val qs = ref.collection(sub).get().await(); if (qs.isEmpty) continue
                    val b = db.batch(); qs.documents.forEach { b.delete(it.reference) }; b.commit().await()
                }
                if (code.isNotEmpty()) try { db.collection("codes").document(code).delete().await() } catch (e: Exception) {}
                ref.delete().await()
                busy = false; toast("Liga eliminada"); softRender()
            } catch (e: Exception) { busy = false; toast("No se pudo eliminar: " + fbErr(e)); softRender() }
        }
    }
    fun cloudLeaveLeague(id: String) {
        val l = S.leagues.firstOrNull { it.id == id } ?: return; if (l.admin) return
        val u = S.user ?: return; val ref = lg(id)
        val mine = listOf0(LD[id]?.get("memberUids")).filter { it != u.uid }
        busy = true
        if (S.lg.id == id) { detachMembers(); S.lg = NOLG(); S.rv = emptyList(); S.tab = "leagues" }
        toast("Saliendo de la liga…"); render()
        scope.launch {
            try {
                try { ref.collection("bids").document(u.uid).delete().await() } catch (e: Exception) {}
                try { ref.collection("bidpub").document(u.uid).delete().await() } catch (e: Exception) {}
                ref.collection("members").document(u.uid).delete().await()
                ref.update("memberUids", mine).await()
                busy = false; toast("Has abandonado la liga"); softRender()
            } catch (e: Exception) { busy = false; toast("No se pudo abandonar: " + fbErr(e)); softRender() }
        }
    }
    // solo se envían las reglas que este móvil ha cambiado desde la última vez que las recibió del servidor (igual que la web):
    // una copia vieja (app abierta desde antes, sin conexión) no puede volver a poner valores antiguos (p. ej. la prima por punto)
    private var rulesBase: Any? = null
    fun rulesChanged() {
        val id = S.lg.id
        if (S.user == null || id == null || !S.lg.admin) return
        @Suppress("UNCHECKED_CAST") val cur = (norm(S.rules) as? Map<String, Any?>) ?: return
        @Suppress("UNCHECKED_CAST") val base = (rulesBase as? Map<String, Any?>) ?: (norm(mergeRules(mapOf0(LD[id]?.get("rules")))) as Map<String, Any?>)
        val up = HashMap<String, Any?>()
        for ((k, v) in cur) if (v != base[k] || !base.containsKey(k)) up["rules.$k"] = v
        rulesBase = cur
        if (up.isEmpty()) return
        lg().update(up).addOnFailureListener { e -> toast(fbErr(e)) }
    }

    // ---------- noticias, pujas, latido ----------
    fun cloudNews(x: String, a: Long?, pubX: String?, tr: Map<String, Any?>? = null) {
        val u = S.user ?: return; val lid = S.lg.id ?: return; if (!REAL) return
        val c = lg(lid).collection("news"); val ts = now()
        c.document().set(mapOf("ts" to ts, "k" to "fichaje", "to" to u.uid, "by" to u.uid, "a" to a, "x" to x))
        if (pubX != null) { val o = linkedMapOf<String, Any?>("ts" to ts, "k" to "fichaje", "to" to null, "by" to u.uid, "a" to a, "x" to pubX); if (tr != null) o["tr"] = tr; c.document().set(o) }
    }
    fun saveBids() {
        val u = S.user ?: return; val lid = S.lg.id ?: return; val mk = S.mkt ?: return
        val b = LinkedHashMap<String, Any?>(); for ((k, v) in S.bids) toA(k)?.let { b[it.toString()] = jsNum(v) }
        lg(lid).collection("bids").document(u.uid).set(mapOf("uid" to u.uid, "round" to mk["round"], "bids" to b)).addOnFailureListener { e -> toast("No se pudo guardar la puja: " + fbErr(e)) }
        lg(lid).collection("bidpub").document(u.uid).set(mapOf("uid" to u.uid, "round" to mk["round"], "ids" to b.keys.map { it.toLong() }))
    }
    /** Llama a la Cloud Function runDeals (igual que callDeals de la web). */
    fun callDeals(done: (() -> Unit)? = null) {
        val lid = S.lg.id ?: return
        fns.getHttpsCallable("runDeals").call(mapOf("lid" to lid)).addOnSuccessListener { res ->
            val r = mapOf0(res.data); var bad: String? = null
            for ((_, v) in mapOf0(r["resolved"])) { val x = mapOf0(v); if (x["status"] == "failed") bad = x["note"]?.toString() ?: "" }
            if (bad != null) toast("No se pudo completar: " + bad) else if (numD(r["done"]) > 0) toast("Traspaso completado")
        }.addOnCompleteListener { done?.invoke() }
    }

    private var beat0 = true
    private var beatR: Runnable? = null
    fun beat() {
        try {
            val u = S.user ?: return; if (!REAL) return
            val d = linkedMapOf<String, Any?>("uid" to u.uid, "name" to u.name, "email" to u.email, "lastSeen" to now(), "plat" to "android", "mode" to "app", "ver" to APPV + "-a" + BuildConfig.VERSION_NAME,
                "nl" to S.leagues.size.toLong(), "tab" to S.tab, "fav" to S.fav)
            auth.currentUser?.metadata?.creationTimestamp?.let { d["created"] = it }
            try {
                val cs = crSnap(); val ca = crAll(); val old = ca[crKey()]
                if (cs != null && old != null && old.j <= cs.j) { d["cr"] = mapOf(crKey() to cs.toMap()); val ct = crSum(crAll()); d["crx"] = ct.xp.toLong(); d["crc"] = CATS[crCat(ct.xp)].n }
            } catch (e: Exception) {}
            if (beat0) { d["opens"] = FieldValue.increment(1); beat0 = false }
            db.collection("users").document(u.uid).set(d, com.google.firebase.firestore.SetOptions.merge())
        } catch (e: Exception) {}
    }
    private fun beatStart() { beat(); if (beatR == null) { val r = object : Runnable { override fun run() { beat(); h.postDelayed(this, 300000) } }; beatR = r; h.postDelayed(r, 300000) } }
    @Suppress("unused") private val dev = Build.MODEL
}
