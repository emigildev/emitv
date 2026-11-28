package com.emigildev.emitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.emigildev.emitv.data.Categoria
import com.emigildev.emitv.data.Pelicula
import kotlinx.coroutines.delay

/** Películas: categorías a la izquierda, pósters a la derecha. */
@Composable
fun PantallaPeliculas(
    vm: PeliculasViewModel,
    onElegir: (Pelicula) -> Unit,
    onVolver: () -> Unit,
) {
    BackHandler(onBack = onVolver)

    when (val c = vm.categorias) {
        Carga.Cargando -> Mensaje("Cargando películas…")
        is Carga.Error -> Mensaje("No se pudieron cargar las películas:\n${c.mensaje}")
        is Carga.Listo -> if (c.datos.isEmpty()) {
            Mensaje("Tu proveedor no tiene películas.")
        } else {
            Row(Modifier.fillMaxSize().padding(start = 32.dp, top = 32.dp, end = 32.dp)) {
                ColumnaCategorias(c.datos, vm, Modifier.width(300.dp).fillMaxHeight())
                Spacer(Modifier.width(24.dp))
                GrillaPeliculas(vm, onElegir, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun ColumnaCategorias(categorias: List<Categoria>, vm: PeliculasViewModel, modifier: Modifier) {
    val indiceElegida = categorias.indexOfFirst { it.id == vm.categoriaElegida?.id }.coerceAtLeast(0)
    val estado = rememberLazyListState(initialFirstVisibleItemIndex = (indiceElegida - 3).coerceAtLeast(0))
    val focoElegida = remember { FocusRequester() }

    // Al pararte sobre una categoría, se cargan sus películas.
    // Se espera medio segundo por si estás bajando rápido (así no se carga cada una que pasa).
    var enfocada by remember { mutableStateOf<Categoria?>(null) }
    LaunchedEffect(enfocada) {
        val categoria = enfocada ?: return@LaunchedEffect
        delay(500)
        vm.elegir(categoria)
    }

    Column(modifier) {
        Text(
            "Películas",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 12.dp, bottom = 16.dp),
        )
        // focusRestorer: al volver desde los pósters, el foco cae en la categoría donde estabas
        LazyColumn(
            state = estado,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.focusRestorer(),
        ) {
            itemsIndexed(categorias) { i, categoria ->
                ListItem(
                    selected = categoria.id == vm.categoriaElegida?.id,
                    onClick = { vm.elegir(categoria) },
                    headlineContent = { Text(categoria.nombreLimpio, maxLines = 2) },
                    modifier = (if (i == indiceElegida) Modifier.focusRequester(focoElegida) else Modifier)
                        .onFocusChanged { if (it.isFocused) enfocada = categoria },
                )
            }
        }
    }

    // Al entrar (no al volver de una ficha), el foco arranca en las categorías
    LaunchedEffect(Unit) {
        if (!vm.volviendoDeFicha) runCatching { focoElegida.requestFocus() }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GrillaPeliculas(vm: PeliculasViewModel, onElegir: (Pelicula) -> Unit, modifier: Modifier) {
    Column(modifier) {
        Text(
            vm.categoriaElegida?.nombreLimpio.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        when (val p = vm.peliculas) {
            Carga.Cargando -> Text("Cargando…", modifier = Modifier.padding(8.dp))
            is Carga.Error -> Text("No se pudo cargar esta categoría:\n${p.mensaje}", modifier = Modifier.padding(8.dp))
            is Carga.Listo -> if (p.datos.isEmpty()) {
                Text("No hay películas en esta categoría.", modifier = Modifier.padding(8.dp))
            } else {
                // key(): cada categoría tiene su propia grilla (arranca desde arriba)
                key(vm.categoriaElegida?.id) {
                    val estado = rememberLazyGridState(initialFirstVisibleItemIndex = vm.indicePoster)
                    val focoPoster = remember { FocusRequester() }
                    val volviendo = remember { vm.volviendoDeFicha }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(160.dp),
                        state = estado,
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.focusRestorer(),
                    ) {
                        itemsIndexed(p.datos) { i, pelicula ->
                            Poster(
                                pelicula = pelicula,
                                onClick = {
                                    vm.indicePoster = i
                                    vm.volviendoDeFicha = true
                                    onElegir(pelicula)
                                },
                                modificadorTarjeta = if (volviendo && i == vm.indicePoster) {
                                    Modifier.focusRequester(focoPoster)
                                } else Modifier,
                            )
                        }
                    }

                    // Al volver de una ficha: el foco, en el póster donde estabas
                    LaunchedEffect(Unit) {
                        if (volviendo) {
                            runCatching { focoPoster.requestFocus() }
                            vm.volviendoDeFicha = false
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Poster(pelicula: Pelicula, onClick: () -> Unit, modificadorTarjeta: Modifier) {
    Column(Modifier.fillMaxWidth()) {
        Card(
            onClick = onClick,
            modifier = modificadorTarjeta.fillMaxWidth().aspectRatio(2f / 3f),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF222222))) {
                // Si no hay póster (o tarda), al menos se lee el nombre
                Text(
                    pelicula.nombreLimpio,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    color = Color.LightGray,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
                AsyncImage(
                    model = pelicula.poster?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            pelicula.nombreLimpio,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
