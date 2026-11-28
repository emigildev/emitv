package com.emigildev.emitv.ui

import android.app.Activity
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.emigildev.emitv.data.Actualizacion
import com.emigildev.emitv.data.Config
import com.emigildev.emitv.data.ConfigRepo
import com.emigildev.emitv.data.Modo
import com.emigildev.emitv.data.Pelicula
import com.emigildev.emitv.data.Progreso
import com.emigildev.emitv.data.Xtream
import kotlinx.coroutines.delay

/** Las pantallas de la app (la de configuración inicial aparece sola si no hay cuenta). */
private sealed interface Pantalla {
    data object Tv : Pantalla
    data object Menu : Pantalla
    data class Ajustes(val volverA: Pantalla) : Pantalla
    data object Peliculas : Pantalla
    data class Ficha(val pelicula: Pelicula) : Pantalla
    data class VerPelicula(val pelicula: Pelicula, val desde: Long) : Pantalla
}

@Composable
fun App() {
    val context = LocalContext.current
    val repo = remember { ConfigRepo(context.applicationContext) }

    // Al arrancar: leer la configuración guardada y, si hay, aplicarla.
    var config by remember { mutableStateOf(repo.leer()?.also { Xtream.configurar(it) }) }
    var pantalla by remember { mutableStateOf<Pantalla>(Pantalla.Tv) }

    // Un solo lugar para cambiar la configuración: guarda, aplica y actualiza la pantalla.
    fun actualizar(nueva: Config?) {
        if (nueva == null) {
            repo.borrar()
        } else {
            repo.guardar(nueva)
            Xtream.configurar(nueva)
        }
        config = nueva
    }

    // Aviso de versión nueva: SOLO en modo Completo (en Simple no aparece nada que confunda).
    // Se fija al abrir la app y después cada 6 horas; avisa una sola vez por versión.
    val modoActual by rememberUpdatedState(config?.modo)
    LaunchedEffect(Unit) {
        var yaAvisada = 0
        while (true) {
            if (modoActual == Modo.COMPLETO) {
                val nueva = runCatching { Actualizacion.buscar(context) }.getOrNull()
                if (nueva != null && nueva.numero != yaAvisada) {
                    yaAvisada = nueva.numero
                    Toast.makeText(
                        context,
                        "Hay una versión nueva de EmiTV (${nueva.nombre}). " +
                            "Para instalarla: mantené OK 3 segundos y entrá a Ajustes.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            delay(6 * 60 * 60_000L)
        }
    }

    val actual = config
    if (actual == null) {
        PantallaConfiguracion(onListo = { actualizar(it) })
        return
    }
    // En modo Simple no hay menú ni películas: si por algo quedó en otra pantalla, se muestra la TV
    val visible = if (actual.modo == Modo.SIMPLE && pantalla !is Pantalla.Ajustes) Pantalla.Tv else pantalla

    // Un ViewModel por cuenta: si cerrás sesión y entrás con otra, no quedan datos viejos.
    val claveCuenta = "${actual.url}|${actual.usuario}"

    when (val p = visible) {
        Pantalla.Tv -> PantallaTv(
            vm = viewModel(key = "$claveCuenta|${actual.modo}"),
            mostrarDiagnostico = actual.diagnostico,
            onAjustes = {
                config = repo.leer()   // por si la TV adoptó un servidor remoto nuevo
                pantalla = Pantalla.Ajustes(volverA = Pantalla.Tv)
            },
            onMenu = if (actual.modo == Modo.COMPLETO) {
                { pantalla = Pantalla.Menu }
            } else null,
        )

        Pantalla.Menu -> MenuInicio(
            onTv = { pantalla = Pantalla.Tv },
            onPeliculas = { pantalla = Pantalla.Peliculas },
            onAjustes = {
                config = repo.leer()
                pantalla = Pantalla.Ajustes(volverA = Pantalla.Menu)
            },
            onSalir = { (context as? Activity)?.finish() },
        )

        is Pantalla.Ajustes -> PantallaAjustes(
            config = actual,
            onCambiar = { actualizar(it) },
            onCerrarSesion = {
                actualizar(null)
                pantalla = Pantalla.Tv
            },
            onVolver = { pantalla = p.volverA },
        )

        Pantalla.Peliculas -> PantallaPeliculas(
            vm = viewModel(key = "peliculas|$claveCuenta"),
            onElegir = { pantalla = Pantalla.Ficha(it) },
            onVolver = { pantalla = Pantalla.Menu },
        )

        is Pantalla.Ficha -> PantallaFicha(
            pelicula = p.pelicula,
            onVer = { desde -> pantalla = Pantalla.VerPelicula(p.pelicula, desde) },
            onVolver = { pantalla = Pantalla.Peliculas },
        )

        is Pantalla.VerPelicula -> ReproductorVod(
            titulo = p.pelicula.nombreLimpio,
            url = Xtream.urlPelicula(p.pelicula),
            claveProgreso = Progreso.clavePelicula(p.pelicula.id),
            desde = p.desde,
            onSalir = { pantalla = Pantalla.Ficha(p.pelicula) },
        )
    }
}
