package com.emigildev.emitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.emigildev.emitv.data.FichaPelicula
import com.emigildev.emitv.data.Favoritos
import com.emigildev.emitv.data.jsonLista
import com.emigildev.emitv.data.Pelicula
import com.emigildev.emitv.data.Progreso
import com.emigildev.emitv.data.Xtream

/** La ficha de una película: imagen, datos, sinopsis y el botón para verla. */
@Composable
fun PantallaFicha(
    pelicula: Pelicula,
    onVer: (desde: Long) -> Unit,
    onVolver: () -> Unit,
) {
    BackHandler(onBack = onVolver)
    val context = LocalContext.current

    // Los datos de la ficha se piden al proveedor al abrirla
    var ficha by remember(pelicula.id) { mutableStateOf<FichaPelicula?>(null) }
    LaunchedEffect(pelicula.id) {
        ficha = runCatching { Xtream.fichaPelicula(pelicula.id) }.getOrDefault(FichaPelicula())
    }

    // ¿La habías empezado? (se vuelve a leer cada vez que se abre la ficha)
    val desde = remember(pelicula.id) {
        Progreso(context).posicion(Progreso.clavePelicula(pelicula.id))
    }

    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Fondo: la imagen grande de la película, oscurecida para que se lea el texto
        val fondo = ficha?.fondo ?: pelicula.poster
        AsyncImage(
            model = fondo?.takeIf { it.isNotBlank() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Color.Black,
                    0.55f to Color.Black.copy(alpha = 0.85f),
                    1f to Color.Black.copy(alpha = 0.3f),
                )
            )
        )

        Row(
            Modifier.fillMaxSize().padding(56.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = pelicula.poster?.takeIf { it.isNotBlank() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(260.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF222222)),
            )

            Column(
                Modifier.widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(pelicula.nombreLimpio, style = MaterialTheme.typography.displaySmall, color = Color.White)

                val f = ficha
                // "2019 · 1 h 52 min · Drama · ★ 7.4"
                val datos = listOfNotNull(
                    f?.anio,
                    f?.duracion,
                    f?.genero,
                    (f?.puntaje ?: pelicula.puntaje)?.takeIf { it != "0" && it.isNotBlank() }?.let { "★ $it" },
                ).joinToString("  ·  ")
                if (datos.isNotEmpty()) {
                    Text(datos, style = MaterialTheme.typography.titleMedium, color = Color.LightGray)
                }

                when {
                    f == null -> Text("Cargando datos…", color = Color.LightGray)
                    f.sinopsis != null -> Text(
                        f.sinopsis,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        maxLines = 7,
                    )
                }
                f?.director?.let {
                    Text("Dirección: $it", color = Color.LightGray, maxLines = 1)
                }
                f?.reparto?.let {
                    Text("Reparto: $it", color = Color.LightGray, maxLines = 2)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 16.dp),
                ) {
                    if (desde > 0) {
                        Button(onClick = { onVer(desde) }, modifier = Modifier.focusRequester(foco)) {
                            Text("▶  Seguir desde ${tiempo(desde)}")
                        }
                        OutlinedButton(onClick = { onVer(0L) }) {
                            Text("Desde el principio")
                        }
                    } else {
                        Button(onClick = { onVer(0L) }, modifier = Modifier.focusRequester(foco)) {
                            Text("▶  Ver")
                        }
                    }
                    BotonFavorito(
                        clave = Progreso.clavePelicula(pelicula.id),
                        datos = { jsonLista.encodeToString(Pelicula.serializer(), pelicula) },
                    )
                }
            }
        }
    }
}

/** ☆ / ★: agregar o sacar de "Mis favoritos" (lo usan la ficha de película y la de serie). */
@Composable
fun BotonFavorito(clave: String, datos: () -> String) {
    val context = LocalContext.current
    val favoritos = remember { Favoritos(context) }
    var es by remember(clave) { mutableStateOf(favoritos.es(clave)) }
    OutlinedButton(onClick = { es = favoritos.alternar(clave, datos()) }) {
        Text(if (es) "★  En Mis favoritos" else "☆  Agregar a Mis favoritos")
    }
}

/** 6730000 -> "1:52:10" ; 610000 -> "10:10" */
fun tiempo(milisegundos: Long): String {
    val total = (milisegundos / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
