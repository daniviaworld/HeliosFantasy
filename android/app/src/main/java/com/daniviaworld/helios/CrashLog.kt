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
            val v = (BuildConfig.VERSION_NAME) + " · " + java.time.Instant.now() + " · paso: " + step + "\n" + text(e)
            ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE)?.edit()?.putString(K, v)?.commit()
        } catch (x: Throwable) {}
    }
    fun take(): String? = try { val sp = ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE); val v = sp?.getString(K, null); if (v != null) sp.edit().remove(K).commit(); v } catch (e: Throwable) { null }
    val handler = CoroutineExceptionHandler { _, e -> save(e); toast("Error: " + e); try { render() } catch (x: Throwable) {} }
    @Volatile var step = "inicio"
    @Volatile private var lastTick = 0L
    private var reported = false
    /** Vigilante: si el hilo principal no responde en 10 s, guarda dónde está atascado. */
    private fun watch() {
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        lastTick = System.currentTimeMillis()
        Thread {
            while (true) {
                try { Thread.sleep(1000) } catch (e: InterruptedException) { return@Thread }
                h.post { lastTick = System.currentTimeMillis() }
                val late = System.currentTimeMillis() - lastTick
                if (late > 10000 && !reported) {
                    reported = true
                    val st = android.os.Looper.getMainLooper().thread.stackTrace.take(60).joinToString("\n") { "  at $it" }
                    try {
                        val v = "BLOQUEO " + BuildConfig.VERSION_NAME + " · " + java.time.Instant.now() + " · paso: " + step + "\n" + st
                        ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE)?.edit()?.putString(K, v)?.commit()
                    } catch (e: Throwable) {}
                }
                if (late < 2000) reported = false
            }
        }.apply { isDaemon = true; name = "helios-watchdog" }.start()
    }
    fun install(c: Context) {
        watch()
        ctx = c.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> save(e); prev?.uncaughtException(t, e) }
    }
}
