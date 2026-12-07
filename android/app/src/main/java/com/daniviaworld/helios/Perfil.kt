package com.daniviaworld.helios

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream

/* Mi perfil (viewPerfil de la web). */

/** setPhoto de la web: recorte cuadrado de 160 px en JPEG al 80 %. */
fun setPhoto(uri: Uri?) {
    val u = S.user ?: return; if (uri == null) return
    try {
        val src = Ui.ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: run { toast("No se pudo leer esa imagen"); return }
        val m = minOf(src.width, src.height)
        val sq = Bitmap.createBitmap(src, (src.width - m) / 2, (src.height - m) / 2, m, m)
        val sm = Bitmap.createScaledBitmap(sq, 160, 160, true)
        val out = ByteArrayOutputStream(); sm.compress(Bitmap.CompressFormat.JPEG, 80, out)
        val url = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        if (url.length > 60000) { toast("La foto es demasiado grande"); return }
        S.ph = url; Prefs.set("helios.ph." + u.uid, url)
        Cloud.queueSave(); render(); toast("Foto guardada")
    } catch (e: Exception) { toast("No se pudo leer esa imagen") }
}

@Composable
fun ViewPerfil() {
    UiState.ver
    val u = S.user
    val nm = u?.name ?: "Mánager"
    H2("Mi perfil")
    Small(nm + (if (u != null && u.email.isNotEmpty()) " · " + u.email else "") + ". Esto es solo tuyo: no cambia nada en tus ligas.", modifier = Modifier.padding(top = 2.dp))
    if (REAL && u != null) {
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { setPhoto(it) }
        H3("Foto y equipo favorito")
        Panel(pad = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Mav(nm, S.ph, 78.dp)
                Column(Modifier.weight(1f)) {
                    Text(nm, fontWeight = FontWeight.Bold, color = C.fg)
                    Small("Tu foto se ve en la clasificación.", modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn(if (S.ph.isNotEmpty()) "Cambiar foto" else "Subir foto", sm = true) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        if (S.ph.isNotEmpty()) Btn("Quitar", sm = true) { S.ph = ""; Prefs.remove("helios.ph." + u.uid); Cloud.queueSave(); render(); toast("Foto quitada") }
                    }
                }
            }
            Small("Equipo favorito (colorea tu tarjeta)", modifier = Modifier.padding(top = 12.dp))
            val opts = listOf("" to "Sin equipo") + TEAMN.keys.sortedBy { sn(TEAMN[it]) }.map { it to (TEAMN[it] ?: it) }
            Pick(opts, S.fav) { S.fav = it; S.saved = false; Cloud.queueSave(); render(); toast(if (it.isNotEmpty()) "Equipo favorito: " + (TEAMN[it] ?: it) else "Tarjeta sin equipo") }
        }
        StadSection(u.uid, nm)
        MedShelf(u.uid)
        PosChart(u.uid)
    }
    H3("Tema de la app")
    val keys = SKINS.keys.filter { it != "club" || Th.club != null }
    for (row in keys.chunked(2)) {
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (k in row) { val o = if (k == "club") Th.club!! else SKINS[k]!!; SkinCard(k, o, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Small("Se recuerda en este dispositivo. Cada tema cambia colores, tipografías y formas.", modifier = Modifier.padding(top = 8.dp, start = 2.dp))
    H3("Campo")
    val pks = PITCHES.keys.filter { it != "club" || Th.club != null }
    for (row in pks.chunked(3)) {
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in row) PitchCard(k, Modifier.weight(1f))
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Small("Con «Según el tema» cada tema trae su campo (Helios, el clásico de siempre). Se recuerda en este dispositivo.", modifier = Modifier.padding(top = 8.dp, start = 2.dp))
    H3("Modo claro u oscuro")
    Panel {
        val hel = Th.skin == "helios"
        SetRow("Modo oscuro", if (hel) "Cambia entre la versión oscura y la clara del tema Helios." else "El tema " + SK.n + " ya fija su propio modo. Elige Helios para cambiarlo.", last = true) {
            Sw(if (hel) Th.mode == "dark" else C.dark) { if (hel) { Th.mode = if (Th.mode == "dark") "light" else "dark"; Prefs.set("helios.theme", Th.mode); render() } }
        }
    }
    if (u != null) {
        H3("Avisos en el móvil")
        Panel {
            SetRow("Avisos de fichajes", "Te avisamos al cerrar el mercado si ganas una puja, cuando te hacen un clausulazo, cuando se mueven tus favoritos y cuando te contestamos en soporte.", last = !Push.on) {
                Sw(Push.on) { Push.toggle() }
            }
            if (Push.on) Box(Modifier.padding(top = 12.dp, bottom = 4.dp)) { Btn(if (Push.busy) "Enviando…" else "Enviar aviso de prueba", "ghost", sm = true, enabled = !Push.busy) { Push.test() } }
        }
        H3("Cuenta")
        Panel(pad = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { Text("Sesión iniciada", fontWeight = FontWeight.Bold, color = C.fg); Small(u.email, modifier = Modifier.padding(top = 2.dp)) }
                Btn("Cerrar sesión", sm = true) { Cloud.signOut() }
            }
        }
    }
    H3("Privacidad")
    Panel(pad = true) {
        Small("Qué datos guardamos, para qué y cómo pedir su borrado.", modifier = Modifier.padding(bottom = 10.dp))
        Btn("Leer la política de privacidad", full = true, modifier = Modifier.padding(top = 0.dp)) { Ui.open { PrivacyText() } }
    }
}

@Composable
private fun PitchCard(k: String, modifier: Modifier) { UiState.ver;
    val on = k == Th.pitch; val r = RoundedCornerShape(12.dp)
    Column(modifier.clip(r).background(C.surface).border(if (on) 2.dp else 1.5.dp, if (on) C.accent else C.line, r).clickable {
        Th.pitch = k; Prefs.set("helios.pitch", k); render(); toast("Campo: " + (PITCHES[k] ?: k))
    }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PitchSwatch(k, Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)))
        Text(PITCHES[k] ?: k, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SkinCard(k: String, o: Skin, modifier: Modifier) { UiState.ver;
    val on = k == Th.skin; val r = RoundedCornerShape(16.dp); val p = o.prev
    Column(modifier.clip(r).background(C.surface).border(if (on) 2.dp else 1.dp, if (on) C.hot else C.line, r).clickable {
        Th.skin = k; Prefs.set("helios.skin", k); render(); toast("Tema: " + o.n)
    }.padding(8.dp)) {
        Box(Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(10.dp)).background(p.getOrElse(0) { C.bg })) {
            Box(Modifier.fillMaxWidth().height(6.dp).background(Brush.horizontalGradient(listOf(p.getOrElse(1) { C.hot }, p.getOrElse(2) { C.accent }))))
            Text("Aa", color = p.getOrElse(3) { C.fg }, fontFamily = Display, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, fontSize = 24.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp))
            Row(Modifier.align(Alignment.BottomEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(p.getOrElse(1) { C.hot })); Box(Modifier.size(12.dp).clip(CircleShape).background(p.getOrElse(2) { C.accent }))
            }
        }
        Text(o.n, fontWeight = FontWeight.Bold, color = C.fg, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        Small(o.d, size = 12.sp)
    }
}

@Composable
fun ColumnScope.PrivacyText() { UiState.ver;
    SheetTitle("Política de privacidad")
    Small("Actualizada el 27 de octubre de 2026")
    for ((h, t) in listOf(
        "Quién es el responsable" to "Helios Fantasy DWT es una app de DANIVIA World Technologies (Benidorm, Alicante, España). Es un juego entre amigos, sin anuncios. Contacto: daniviaworld@gmail.com.",
        "Qué datos guardamos" to "Tu correo y tu nombre en la liga. Tu contraseña la gestiona Google Firebase Authentication y nosotros no podemos verla. También guardamos tu foto de perfil y tu equipo favorito si los eliges, las ligas en las que juegas, tu plantilla, tus pujas, fichajes, clausulazos y puntos, y los avisos del móvil si los activas.",
        "Para qué los usamos" to "Solo para que el juego funcione: mostrarte tus ligas, calcular puntos y clasificaciones, resolver el mercado y enviarte avisos de tus fichajes y clausulazos. No los usamos para publicidad ni perfiles comerciales.",
        "Quién puede ver qué" to "Los demás mánagers de tu liga ven tu nombre, tu foto, tu equipo y tus puntos. Tu saldo está oculto en la app. Tu correo no se muestra a otros mánagers.",
        "Con quién se comparten" to "No vendemos ni cedemos tus datos. Se almacenan en los servidores de Google Firebase y la app se aloja en GitHub Pages. Los datos de jugadores y partidos vienen de fuentes públicas de fútbol y no contienen datos tuyos.",
        "Avisos en el móvil" to "Si activas los avisos, guardamos el identificador técnico de tu navegador o móvil para poder enviártelos. Puedes desactivarlos cuando quieras en Mi perfil.",
        "Tus derechos" to "Puedes pedir que veamos, corrijamos o borremos tus datos escribiendo a daniviaworld@gmail.com. Puedes salir de una liga cuando quieras y dejarás de verla. Si pides el borrado, eliminamos tu cuenta y tus datos personales.",
        "Cambios" to "Si cambiamos esta política, aparecerá aquí con la fecha nueva.")) {
        H3(h); Text(t, color = C.fg, fontSize = 15.sp, lineHeight = 21.sp)
    }
    Btn("Cerrar", full = true) { Ui.close() }
}

/** 🏟️ Tu estadio (stSection de la web): nombre que sale en Copa y Champions. Se guarda en stadiums/{uid}, aparte de las ligas. */
@androidx.compose.runtime.Composable
private fun StadSection(uid: String, nm: String) {
    Stad.load(uid)
    val cur = Stad.names[uid] ?: ""
    val v = androidx.compose.runtime.remember(uid, cur) { androidx.compose.runtime.mutableStateOf(cur) }
    H3("🏟️ Tu estadio")
    Panel(pad = true) {
        Small("En Copa y Champions de ida y vuelta, un partido se juega en tu estadio y el otro en el del rival. Sale en el marcador en directo y en el duelo.")
        FieldLabel("Nombre del estadio (máx. 30 letras)")
        Inp(v.value, { v.value = it }, ph = "Estadio de $nm", max = 30)
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Guardar estadio", sm = true) {
                val n = Stad.clean(v.value)
                if (n.length < 3) toast("Escribe un nombre de al menos 3 letras") else Stad.put(n, "Estadio guardado: $n")
            }
            if (cur.isNotEmpty()) Btn("Quitar nombre", sm = true) { Stad.put("", "Ahora tu estadio es «Estadio de $nm»") { v.value = "" } }
        }
    }
}
