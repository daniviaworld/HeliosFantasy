package com.daniviaworld.helios

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable fun ViewHome() { Text("Actividad") }
@Composable fun ViewMarket() { Text("Mercado") }
@Composable fun ViewTeam() { Text("Equipo") }
@Composable fun ViewLiga() { Text("Liga") }
@Composable fun ViewSet() { Text("Ajustes") }
@Composable fun ViewPerfil() { Text("Perfil") }
@Composable fun ViewCopa() { Text("Copa") }
@Composable fun ViewRival() { Text("Rival") }
@Composable fun ColumnScope.PrivacyText() { Text("Privacidad") }
@Composable fun NewsHost() {}
@Composable fun AnnHost() {}
@Composable fun CplFloat(modifier: Modifier) {}
fun annShow(r: Int, auto: Boolean, soon: Boolean, k: String) {}
fun annNext(k: String): Int = 0
fun annSoon(k: String): Int = 0
