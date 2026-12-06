package com.daniviaworld.helios

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Avisos al móvil con FCM. El token se guarda con savePush (pushSubs/{uid}.fcm) y push.js envía a la web y a la app. */
object Push {
    const val CH = "helios"
    private const val PREF = "helios.push"        // "1" activados · "0" desactivados por el mánager · sin valor: automático
    private const val TOK = "helios.push.tok"
    var on by mutableStateOf(false)
    var busy by mutableStateOf(false)
    /** MainActivity lo rellena: pide el permiso de Android 13+ y devuelve si se concedió. */
    var askPerm: (((Boolean) -> Unit) -> Unit)? = null
    var pendingTag: String? = null
    /** Por qué falló el último intento de activarlos (para el mensaje al mánager). */
    var why = ""
    lateinit var app: Context

    fun channel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CH, "Fichajes y avisos", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Pujas ganadas, clausulazos, favoritos y respuestas de soporte"
            c.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }
    fun allowed(c: Context? = if (::app.isInitialized) app else null): Boolean {
        if (c == null) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        return NotificationManagerCompat.from(c).areNotificationsEnabled()
    }
    private fun want(): Boolean = when (Prefs.get(PREF)) { "1" -> true; "0" -> false; else -> allowed() }

    /** Tras iniciar sesión: registra este móvil si los avisos están activados. */
    fun sync() {
        on = Prefs.get(PREF) != "0" && allowed() && Prefs.get(TOK) != null
        if (Cloud.auth.currentUser == null || !want() || !allowed()) { on = false; return }
        register(null)
    }
    private fun register(done: ((Boolean) -> Unit)?) {
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { t -> save(t, done) }
                .addOnFailureListener { e -> why = "token: " + (e.message ?: e.javaClass.simpleName).take(80); done?.invoke(false) }
        } catch (e: Exception) { why = "token: " + (e.message ?: e.javaClass.simpleName).take(80); done?.invoke(false) }
    }
    fun save(t: String, done: ((Boolean) -> Unit)? = null) {
        if (Cloud.auth.currentUser == null) { done?.invoke(false); return }
        try {
            Cloud.fns.getHttpsCallable("savePush").call(mapOf("fcm" to t, "dev" to (Build.MANUFACTURER + " " + Build.MODEL).take(60)))
                .addOnSuccessListener { Prefs.set(TOK, t); on = true; render(); done?.invoke(true) }
                .addOnFailureListener { e -> why = "server: " + (e.message ?: e.javaClass.simpleName).take(80); done?.invoke(false) }
        } catch (e: Exception) { why = "server: " + (e.message ?: "").take(80); done?.invoke(false) }
    }
    /** Antes de cerrar sesión: este móvil deja de recibir los avisos de esa cuenta. */
    fun unlink() {
        val t = Prefs.get(TOK) ?: return
        try { Cloud.fns.getHttpsCallable("savePush").call(mapOf("fcmOff" to t)) } catch (e: Exception) {}
        Prefs.del(TOK); on = false
    }
    fun toggle() {
        if (busy) return
        if (on) {
            busy = true; Prefs.set(PREF, "0")
            val t = Prefs.get(TOK)
            try {
                Cloud.fns.getHttpsCallable("savePush").call(mapOf("fcmOff" to (t ?: true)))
                    .addOnSuccessListener { Prefs.del(TOK); on = false; toast("Avisos desactivados en este móvil") }
                    .addOnFailureListener { toast("No se pudo desactivar. Prueba otra vez") }
                    .addOnCompleteListener { busy = false; render() }
            } catch (e: Exception) { busy = false }
            return
        }
        val go = {
            busy = true; render()
            register { ok -> busy = false; if (ok) { Prefs.set(PREF, "1"); toast("¡Avisos activados en este móvil!") } else toast(failMsg()); render() }
        }
        if (allowed()) { go(); return }
        if (Build.VERSION.SDK_INT >= 33 && askPerm != null && Prefs.get("helios.push.asked") == null) {
            Prefs.set("helios.push.asked", "1")
            askPerm?.invoke { ok -> if (ok) go() else toast("Sin permiso no podemos avisarte") }
            return
        }
        // permiso denegado o avisos apagados en Android: a los ajustes de la app
        toast("Activa las notificaciones de Helios Fantasy en los ajustes del móvil")
        try {
            val i = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
            else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName))
            app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {}
    }
    private fun failMsg(): String = when {
        why.startsWith("server") && Regex("suscripci|NOT_FOUND|not found|INTERNAL", RegexOption.IGNORE_CASE).containsMatchIn(why) ->
            "El servidor todavía no acepta avisos de la app (falta desplegar las Functions 0.6.4)"
        why.startsWith("server") -> "No se pudieron activar (servidor: " + why.removePrefix("server: ") + ")"
        why.startsWith("token") -> "Este móvil no pudo registrarse para avisos (" + why.removePrefix("token: ") + ")"
        else -> "No se pudieron activar. Revisa tu conexión"
    }
    fun test() {
        if (busy) return
        busy = true; render()
        try {
            Cloud.fns.getHttpsCallable("pushTest").call(emptyMap<String, Any>())
                .addOnSuccessListener { r -> val n = ((r.data as? Map<*, *>)?.get("sent") as? Number)?.toInt() ?: 0
                    toast(if (n > 0) "Aviso enviado: te llegará en unos segundos" else "No hay ningún móvil con avisos activados") }
                .addOnFailureListener { toast("No se pudo enviar el aviso de prueba") }
                .addOnCompleteListener { busy = false; render() }
        } catch (e: Exception) { busy = false }
    }
    /** Abre lo que corresponde al tocar un aviso (por ahora, la respuesta de soporte). */
    fun openTag() {
        val t = pendingTag ?: return
        if (S.user == null) return
        pendingTag = null
        if (t == "helios-sup") { Sup.reset(); sheetSupport() }
    }

    fun show(c: Context, title: String, body: String, tag: String) {
        if (!allowed(c)) return
        channel(c)
        val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("tag", tag)
        val pi = PendingIntent.getActivity(c, tag.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ic_stat_helios).setColor(0xFFF5B400.toInt())
            .setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(pi).build()
        try { NotificationManagerCompat.from(c).notify(tag, 1, n) } catch (e: SecurityException) {}
    }
}

class HeliosMessaging : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // el token cambia (reinstalación, borrado de datos…): se guarda de nuevo si los avisos siguen activados
        if (Prefs.get("helios.push") != "0" && Push.allowed(this)) android.os.Handler(mainLooper).post { Push.save(token) }
    }
    override fun onMessageReceived(m: RemoteMessage) {
        val d = m.data
        val title = m.notification?.title ?: d["title"] ?: "Helios Fantasy"
        val body = m.notification?.body ?: d["body"] ?: ""
        Push.show(this, title, body, d["tag"] ?: "helios")
    }
}
