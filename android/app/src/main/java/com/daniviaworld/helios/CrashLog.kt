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
    /** Vigilante: si el hilo principal no responde en 10 s, guarda dónde está atascado.
     *  Usa uptimeMillis (no avanza con el móvil dormido) y solo avisa si el hilo principal
     *  sigue ocupado de verdad (no esperando mensajes) en dos comprobaciones seguidas. */
    private fun watch() {
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        lastTick = android.os.SystemClock.uptimeMillis()
        Thread {
            var strikes = 0
            while (true) {
                try { Thread.sleep(1000) } catch (e: InterruptedException) { return@Thread }
                val late = android.os.SystemClock.uptimeMillis() - lastTick
                h.post { lastTick = android.os.SystemClock.uptimeMillis() }
                if (late < 2000) { reported = false; strikes = 0; continue }
                if (late <= 10000 || reported) continue
                val tr = android.os.Looper.getMainLooper().thread.stackTrace
                val idle = tr.isEmpty() || tr.take(3).any { it.methodName == "nativePollOnce" }
                if (idle) { strikes = 0; continue }
                if (++strikes < 2) continue
                reported = true
                val st = tr.take(60).joinToString("\n") { "  at $it" }
                try {
                    val v = "BLOQUEO " + BuildConfig.VERSION_NAME + " · " + java.time.Instant.now() + " · paso: " + step + "\n" + st
                    ctx?.getSharedPreferences("helios", Context.MODE_PRIVATE)?.edit()?.putString(K, v)?.commit()
                } catch (e: Throwable) {}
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
