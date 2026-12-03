package com.daniviaworld.helios

import android.content.Context
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.PrintWriter
import java.io.StringWriter

/** Guarda el último error grave para enseñarlo al volver a abrir la app (no hay Crashlytics). */
object CrashLog {
    private const val K = "helios.crash"
    private var ctx: Context? = null
    fun text(e: Throwable): String { val w = StringWriter(); e.printStackTrace(PrintWriter(w)); return w.toString().take(6000) }
    fun save(e: Throwable) {
        try {
            val v = (BuildConfig.VERSION_NAME) + " · " + java.time.Instant.now() + "\n" + text(e)
            ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE)?.edit()?.putString(K, v)?.commit()
        } catch (x: Throwable) {}
    }
    fun take(): String? = try { val sp = ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE); val v = sp?.getString(K, null); if (v != null) sp.edit().remove(K).commit(); v } catch (e: Throwable) { null }
    val handler = CoroutineExceptionHandler { _, e -> save(e); toast("Error: " + e); try { render() } catch (x: Throwable) {} }
    fun install(c: Context) {
        ctx = c.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> save(e); prev?.uncaughtException(t, e) }
    }
}
