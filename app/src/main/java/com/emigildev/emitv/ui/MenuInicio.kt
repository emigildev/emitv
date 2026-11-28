package com.emigildev.emitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/** El menú de modo Completo (Atrás desde la TV): TV en vivo, películas, series, ajustes, salir. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MenuInicio(
    onTv: () -> Unit,
    onPeliculas: () -> Unit,
    onAjustes: () -> Unit,
    onSalir: () -> Unit,
) {
    BackHandler(onBack = onTv)   // Atrás vuelve a la TV
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Column(
        Modifier.fillMaxSize().padding(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text("EmiTV", style = MaterialTheme.typography.displayMedium)
        Column(Modifier.width(480.dp).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ListItem(
                selected = false,
                onClick = onTv,
                headlineContent = { Text("📺  TV en vivo", style = MaterialTheme.typography.titleLarge) },
                modifier = Modifier.focusRequester(foco),
            )
            ListItem(
                selected = false,
                onClick = onPeliculas,
                headlineContent = { Text("🎬  Películas", style = MaterialTheme.typography.titleLarge) },
            )
            ListItem(
                selected = false,
                enabled = false,
                onClick = {},
                headlineContent = { Text("🎞  Series", style = MaterialTheme.typography.titleLarge) },
                supportingContent = { Text("Próximamente") },
            )
            ListItem(
                selected = false,
                onClick = onAjustes,
                headlineContent = { Text("⚙  Ajustes", style = MaterialTheme.typography.titleLarge) },
            )
            ListItem(
                selected = false,
                onClick = onSalir,
                headlineContent = { Text("Salir de EmiTV", style = MaterialTheme.typography.titleLarge) },
            )
        }
    }
}
