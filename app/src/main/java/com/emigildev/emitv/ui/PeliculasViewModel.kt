package com.emigildev.emitv.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emigildev.emitv.data.Categoria
import com.emigildev.emitv.data.Pelicula
import com.emigildev.emitv.data.Xtream
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lo que la pantalla de películas tiene que recordar aunque vayas a una ficha y vuelvas:
 * las categorías, cuál elegiste, sus películas y en qué póster estabas parada.
 */
class PeliculasViewModel(app: Application) : AndroidViewModel(app) {

    var categorias by mutableStateOf<Carga<List<Categoria>>>(Carga.Cargando)
        private set

    var categoriaElegida by mutableStateOf<Categoria?>(null)
        private set

    var peliculas by mutableStateOf<Carga<List<Pelicula>>>(Carga.Cargando)
        private set

    // Para volver al mismo póster después de ver una ficha
    var indicePoster = 0
    var volviendoDeFicha = false

    // Lo que ya se descargó, por categoría: volver a una categoría es instantáneo
    private val guardadas = mutableMapOf<String, List<Pelicula>>()
    private var pedido: Job? = null

    init {
        cargarCategorias()
    }

    fun cargarCategorias() {
        categorias = Carga.Cargando
        viewModelScope.launch {
            try {
                val lista = Xtream.categoriasPeliculas()
                categorias = Carga.Listo(lista)
                lista.firstOrNull()?.let { elegir(it) }
            } catch (e: Exception) {
                categorias = Carga.Error(e.message ?: e.toString())
            }
        }
    }

    fun elegir(categoria: Categoria) {
        if (categoria.id == categoriaElegida?.id && peliculas !is Carga.Error) return
        categoriaElegida = categoria
        indicePoster = 0
        pedido?.cancel()   // si estaba cargando otra categoría, ya no hace falta

        guardadas[categoria.id]?.let {
            peliculas = Carga.Listo(it)
            return
        }
        peliculas = Carga.Cargando
        pedido = viewModelScope.launch {
            peliculas = try {
                val lista = Xtream.peliculas(categoria.id)
                guardadas[categoria.id] = lista
                Carga.Listo(lista)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Carga.Error(e.message ?: e.toString())
            }
        }
    }
}
