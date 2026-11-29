package com.emigildev.emitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.emigildev.emitv.data.Episodio
import com.emigildev.emitv.data.FichaSerie
import com.emigildev.emitv.data.Progreso
import com.emigildev.emitv.data.Serie
import com.emigildev.emitv.data.jsonLista
import com.emigildev.emitv.data.Xtream

/**
 * La ficha de una serie: datos a la izquierda; temporadas y capítulos a la derecha.
 * El botón grande ofrece seguir por donde ibas (o el capítulo siguiente al último que terminaste).
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PantallaSerie(
    serie: Serie,
    onVer: (episodios: List<Episodio>, indice: Int, desde: Long) -> Unit,
    onVolver: () -> Unit,
) {
    BackHandler(onBack = onVolver)
    val context = LocalContext.current
    val progreso = remember { Progreso(context) }

    var ficha by remember(serie.id) { mutableStateOf<Carga<FichaSerie>>(Carga.Cargando) }
    LaunchedEffect(serie.id) {
        ficha = try {
            Carga.Listo(Xtream.fichaSerie(serie.id))
        } catch (e: Exception) {
            Carga.Error(e.message ?: e.toString())
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val datos = (ficha as? Carga.Listo)?.datos
        AsyncImage(
            model = (datos?.fondo ?: serie.poster)?.takeIf { it.isNotBlank() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            0f to Color.Black,
            0.6f to Color.Black.copy(alpha = 0.88f),
            1f to Color.Black.copy(alpha = 0.6f),
        )))

        when (val f = ficha) {
            Carga.Cargando -> Mensaje("Cargando ${serie.nombreLimpio}…")
            is Carga.Error -> Mensaje("No se pudo cargar la serie:\n${f.mensaje}")
            is Carga.Listo -> if (f.datos.temporadas.isEmpty()) {
                Mensaje("${serie.nombreLimpio} no tiene capítulos disponibles.")
            } else {
                ContenidoSerie(serie, f.datos, progreso, onVer)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ContenidoSerie(
    serie: Serie,
    ficha: FichaSerie,
    progreso: Progreso,
    onVer: (List<Episodio>, Int, Long) -> Unit,
) {
    val todos = ficha.todos
    fun clave(e: Episodio) = Progreso.claveEpisodio(e.id)

    // ¿Qué capítulo ofrecer en el botón grande?
    val ultimo = todos.indexOfFirst { it.id == progreso.ultimoEpisodio(serie.id) }
    val sugerido = when {
        ultimo < 0 -> 0                                                          // nunca la empezaste
        progreso.posicion(clave(todos[ultimo])) > 0 -> ultimo                    // lo dejaste a la mitad
        progreso.visto(clave(todos[ultimo])) && ultimo + 1 < todos.size -> ultimo + 1   // el siguiente
        else -> ultimo
    }
    val episodioSugerido = todos[sugerido]
    val desdeSugerido = progreso.posicion(clave(episodioSugerido))

    // Temporada que se muestra: la del capítulo sugerido
    var temporadaElegida by remember(serie.id) {
        mutableIntStateOf(ficha.temporadas.indexOfFirst { it.numero == episodioSugerido.temporada }.coerceAtLeast(0))
    }

    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Row(
        Modifier.fillMaxSize().padding(48.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        // ---------- Izquierda: la serie ----------
        Column(Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(serie.nombreLimpio, style = MaterialTheme.typography.displaySmall, color = Color.White)
            val linea = listOfNotNull(
                ficha.anio,
                "${ficha.temporadas.size} temporada" + if (ficha.temporadas.size == 1) "" else "s",
                ficha.genero,
                (ficha.puntaje ?: serie.puntaje)?.takeIf { it != "0" && it.isNotBlank() }?.let { "★ $it" },
            ).joinToString("  ·  ")
            Text(linea, style = MaterialTheme.typography.titleMedium, color = Color.LightGray)
            ficha.sinopsis?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White, maxLines = 6)
            }
            ficha.reparto?.let { Text("Reparto: $it", color = Color.LightGray, maxLines = 2) }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Button(
                    onClick = { onVer(todos, sugerido, desdeSugerido) },
                    modifier = Modifier.focusRequester(foco),
                ) {
                    val cual = "T${episodioSugerido.temporada} E${episodioSugerido.numero}"
                    Text(if (desdeSugerido > 0) "▶  Seguir $cual desde ${tiempo(desdeSugerido)}" else "▶  Ver $cual")
                }
                BotonFavorito(
                    clave = Progreso.claveSerie(serie.id),
                    datos = { jsonLista.encodeToString(Serie.serializer(), serie) },
                )
            }
        }

        // ---------- Derecha: temporadas y capítulos ----------
        Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Al pararte sobre una temporada, se muestran sus capítulos
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(ficha.temporadas) { i, temporada ->
                    FilterChip(
                        selected = i == temporadaElegida,
                        onClick = { temporadaElegida = i },
                        modifier = Modifier.onFocusChanged { if (it.isFocused) temporadaElegida = i },
                    ) { Text(temporada.nombre) }
                }
            }

            val episodios = ficha.temporadas.getOrNull(temporadaElegida)?.episodios.orEmpty()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(episodios) { ep ->
                    val desde = progreso.posicion(clave(ep))
                    val estado = when {
                        desde > 0 -> "Quedaste en ${tiempo(desde)}"
                        progreso.visto(clave(ep)) -> "✓ Visto"
                        else -> null
                    }
                    ListItem(
                        selected = false,
                        onClick = { onVer(todos, todos.indexOf(ep), desde) },
                        headlineContent = { Text("${ep.numero}. ${ep.titulo}", maxLines = 1) },
                        supportingContent = {
                            val texto = estado ?: ep.sinopsis
                            if (texto != null) Text(texto, maxLines = 2)
                        },
                        trailingContent = { ep.duracion?.let { Text(it) } },
                    )
                }
            }
        }
    }
}
