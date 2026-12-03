package com.daniviaworld.helios

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable fun ViewHome() { Text("Actividad") }
@Composable fun ViewMarket() { Text("Mercado") }
@Composable fun ViewSet() { Text("Ajustes") }
@Composable fun ViewPerfil() { Text("Perfil") }
@Composable fun ViewCopa() { Text("Copa") }
@Composable fun ColumnScope.PrivacyText() { Text("Privacidad") }
@Composable fun NewsHost() {}
@Composable fun AnnHost() {}
@Composable fun CplFloat(modifier: Modifier) {}
fun annShow(r: Int, auto: Boolean, soon: Boolean, k: String) {}
fun annNext(k: String): Int = 0
fun annSoon(k: String): Int = 0
fun sheetPlayer(id: Int, ctx: Pair<String, Int>? = null) {}
fun sheetOffer(id: Int) {}
fun sheetSwap(id: Int) {}
fun sheetLoan(id: Int) {}
fun sheetClause(id: Int) {}
fun sheetOwnAct(id: Int) {}
