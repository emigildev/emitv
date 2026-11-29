package com.emigildev.emitv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emigildev.emitv.data.Categoria
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lo que la pantalla de catálogo (películas o series) tiene que recordar aunque vayas a una ficha
 * y vuelvas: las categorías, cuál elegiste, lo que tiene y en qué póster estabas parada.
 *
 * <T> es "lo que hay en el catálogo": Pelicula o Serie. Así la misma pantalla sirve para las dos.
 */
class CatalogoViewModel<T>(
    private val pedirCategorias: suspend () -> List<Categoria>,
    private val pedirContenido: suspend (categoriaId: String) -> List<T>,
) : ViewModel() {

    var categorias by mutableStateOf<Carga<List<Categoria>>>(Carga.Cargando)
        private set

    var categoriaElegida by mutableStateOf<Categoria?>(null)
        private set

    var contenido by mutableStateOf<Carga<List<T>>>(Carga.Cargando)
        private set

    // Para volver al mismo póster después de ver una ficha
    var indicePoster = 0
    var volviendoDeFicha = false

    // Lo que ya se descargó, por categoría: volver a una categoría es instantáneo
    private val guardado = mutableMapOf<String, List<T>>()
    private var pedido: Job? = null

    init {
        cargarCategorias()
    }

    fun cargarCategorias() {
        categorias = Carga.Cargando
        viewModelScope.launch {
            try {
                val lista = pedirCategorias()
                categorias = Carga.Listo(lista)
                lista.firstOrNull()?.let { elegir(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                categorias = Carga.Error(e.message ?: e.toString())
            }
        }
    }

    fun elegir(categoria: Categoria) {
        if (categoria.id == categoriaElegida?.id && contenido !is Carga.Error) return
        categoriaElegida = categoria
        indicePoster = 0
        pedido?.cancel()   // si estaba cargando otra categoría, ya no hace falta

        guardado[categoria.id]?.let {
            contenido = Carga.Listo(it)
            return
        }
        contenido = Carga.Cargando
        pedido = viewModelScope.launch {
            contenido = try {
                val lista = pedirContenido(categoria.id)
                guardado[categoria.id] = lista
                Carga.Listo(lista)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Carga.Error(e.message ?: e.toString())
            }
        }
    }
}
