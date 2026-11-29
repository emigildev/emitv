package com.emigildev.emitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.delay

/**
 * Catálogo (películas o series): categorías a la izquierda, pósters a la derecha.
 * "nombreDe" y "posterDe" le dicen a la pantalla cómo mostrar cada cosa.
 */
@Composable
fun <T> PantallaCatalogo(
    titulo: String,
    vm: CatalogoViewModel<T>,
    nombreDe: (T) -> String,
    posterDe: (T) -> String?,
    onElegir: (T) -> Unit,
    onVolver: () -> Unit,
) {
    BackHandler(onBack = onVolver)
    // Al volver (de una ficha o de ver algo), "Seguir viendo" y "Mis favoritos" pueden haber cambiado
    LaunchedEffect(Unit) { vm.refrescarEspeciales() }

    when (val c = vm.categorias) {
        Carga.Cargando -> Mensaje("Cargando ${titulo.lowercase()}…")
        is Carga.Error -> Mensaje("No se pudo cargar el catálogo:\n${c.mensaje}")
        is Carga.Listo -> if (c.datos.isEmpty()) {
            Mensaje("Tu proveedor no tiene ${titulo.lowercase()}.")
        } else {
            Row(Modifier.fillMaxSize().padding(start = 32.dp, top = 32.dp, end = 32.dp)) {
                ColumnaCategorias(titulo, c.datos, vm, Modifier.width(300.dp).fillMaxHeight())
                Spacer(Modifier.width(24.dp))
                Grilla(vm, nombreDe, posterDe, onElegir, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun <T> ColumnaCategorias(
    titulo: String,
    categorias: List<Categoria>,
    vm: CatalogoViewModel<T>,
    modifier: Modifier,
) {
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
            titulo,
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
private fun <T> Grilla(
    vm: CatalogoViewModel<T>,
    nombreDe: (T) -> String,
    posterDe: (T) -> String?,
    onElegir: (T) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(
            vm.categoriaElegida?.nombreLimpio.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        val idElegida = vm.categoriaElegida?.id
        if (idElegida == ID_BUSCAR) CampoBusqueda(vm)

        when (val p = vm.contenido) {
            Carga.Cargando -> Text(
                if (idElegida == ID_BUSCAR) "Buscando en todo el catálogo… (la primera vez tarda un poco)" else "Cargando…",
                modifier = Modifier.padding(8.dp),
            )
            is Carga.Error -> Text("No se pudo cargar esta categoría:\n${p.mensaje}", modifier = Modifier.padding(8.dp))
            is Carga.Listo -> if (p.datos.isEmpty()) {
                Text(
                    when {
                        idElegida == ID_BUSCAR && vm.textoBuscado.trim().length < 2 ->
                            "Escribí el nombre de lo que buscás (al menos 2 letras)."
                        idElegida == ID_BUSCAR -> "No encontré nada con “${vm.textoBuscado.trim()}”."
                        idElegida == ID_SEGUIR -> "No tenés nada a medias."
                        idElegida == ID_FAVORITOS -> "Todavía no tenés favoritos. Agregalos con ☆ desde la ficha."
                        else -> "No hay nada en esta categoría."
                    },
                    modifier = Modifier.padding(8.dp),
                )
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
                        itemsIndexed(p.datos) { i, cosa ->
                            Poster(
                                nombre = nombreDe(cosa),
                                poster = posterDe(cosa),
                                onClick = {
                                    vm.indicePoster = i
                                    vm.volviendoDeFicha = true
                                    onElegir(cosa)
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
private fun Poster(nombre: String, poster: String?, onClick: () -> Unit, modificadorTarjeta: Modifier) {
    Column(Modifier.fillMaxWidth()) {
        Card(
            onClick = onClick,
            modifier = modificadorTarjeta.fillMaxWidth().aspectRatio(2f / 3f),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF222222))) {
                // Si no hay póster (o tarda), al menos se lee el nombre
                Text(
                    nombre,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    color = Color.LightGray,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
                AsyncImage(
                    model = poster?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            nombre,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * El campo para buscar. En la tele: pararse encima y apretar OK abre el teclado
 * (y el teclado suele tener micrófono para dictar). "Buscar" en el teclado baja a los resultados.
 */
@Composable
private fun <T> CampoBusqueda(vm: CatalogoViewModel<T>) {
    val teclado = LocalSoftwareKeyboardController.current
    val foco = LocalFocusManager.current
    var enfocado by remember { mutableStateOf(false) }

    BasicTextField(
        value = vm.textoBuscado,
        onValueChange = vm::buscar,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 22.sp),
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            teclado?.hide()
            foco.moveFocus(FocusDirection.Down)   // a los resultados
        }),
        decorationBox = { campo ->
            Box {
                if (vm.textoBuscado.isEmpty()) {
                    Text("Nombre de la película o serie…", color = Color.Gray, fontSize = 22.sp)
                }
                campo()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .onFocusChanged { enfocado = it.isFocused }
            .border(2.dp, if (enfocado) Color.White else Color.Gray, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
