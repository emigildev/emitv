package com.emigildev.emitv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emigildev.emitv.data.Categoria
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Normalizer

// "Categorías" especiales que no vienen del proveedor
const val ID_BUSCAR = "__buscar__"
const val ID_SEGUIR = "__seguir__"
const val ID_FAVORITOS = "__favoritos__"

/**
 * Lo que la pantalla de catálogo (películas o series) tiene que recordar aunque vayas a una ficha
 * y vuelvas: las categorías, cuál elegiste, lo que tiene, lo que buscaste y en qué póster estabas.
 *
 * <T> es "lo que hay en el catálogo": Pelicula o Serie. Así la misma pantalla sirve para las dos.
 */
class CatalogoViewModel<T>(
    private val pedirCategorias: suspend () -> List<Categoria>,
    private val pedirContenido: suspend (categoriaId: String) -> List<T>,
    private val pedirTodo: suspend () -> List<T>,          // para el buscador
    private val seguirViendo: () -> List<T>,                // lo que dejaste a medias
    private val favoritos: () -> List<T>,                   // lo que marcaste con ★
    private val nombreDe: (T) -> String,
    private val categoriaDe: (T) -> String?,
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

    // Buscador
    var textoBuscado by mutableStateOf("")
        private set
    private var todo: List<T>? = null                 // todo el catálogo (se baja la primera vez que buscás)
    private var idsVisibles: Set<String> = emptySet()  // para no mostrar resultados de categorías ocultas
    private var delProveedor: List<Categoria> = emptyList()

    // Arriba de todo: Buscar; después Seguir viendo y Mis favoritos (solo si tienen algo)
    private fun especiales() = buildList {
        add(Categoria(ID_BUSCAR, "Buscar"))
        if (seguirViendo().isNotEmpty()) add(Categoria(ID_SEGUIR, "Seguir viendo"))
        if (favoritos().isNotEmpty()) add(Categoria(ID_FAVORITOS, "Mis favoritos"))
    }

    init {
        cargarCategorias()
    }

    fun cargarCategorias() {
        categorias = Carga.Cargando
        viewModelScope.launch {
            try {
                delProveedor = pedirCategorias()
                idsVisibles = delProveedor.map { it.id }.toSet()
                val especiales = especiales()
                categorias = Carga.Listo(especiales + delProveedor)
                // Arranca en "Seguir viendo" (o "Mis favoritos") si hay algo; si no, en la primera de verdad
                (especiales.getOrNull(1) ?: delProveedor.firstOrNull())?.let { elegir(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                categorias = Carga.Error(e.message ?: e.toString())
            }
        }
    }

    /**
     * Al volver a la pantalla: "Seguir viendo" y "Mis favoritos" pueden haber cambiado
     * (viste algo, terminaste algo, agregaste o sacaste un favorito).
     */
    fun refrescarEspeciales() {
        if (categorias !is Carga.Listo) return
        categorias = Carga.Listo(especiales() + delProveedor)
        when (categoriaElegida?.id) {
            ID_SEGUIR -> contenido = Carga.Listo(seguirViendo())
            ID_FAVORITOS -> contenido = Carga.Listo(favoritos())
        }
    }

    fun elegir(categoria: Categoria) {
        if (categoria.id == categoriaElegida?.id && contenido !is Carga.Error) return
        categoriaElegida = categoria
        indicePoster = 0
        pedido?.cancel()   // si estaba cargando otra categoría, ya no hace falta

        when (categoria.id) {
            ID_SEGUIR -> {
                contenido = Carga.Listo(seguirViendo())
                return
            }
            ID_FAVORITOS -> {
                contenido = Carga.Listo(favoritos())
                return
            }
            ID_BUSCAR -> {
                buscar(textoBuscado)
                return
            }
        }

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

    /** Busca en TODO el catálogo (sin las categorías ocultas). Espera un poquito por si seguís escribiendo. */
    fun buscar(texto: String) {
        textoBuscado = texto
        if (categoriaElegida?.id != ID_BUSCAR) return
        pedido?.cancel()
        val buscado = normalizar(texto)
        if (buscado.length < 2) {
            contenido = Carga.Listo(emptyList())
            return
        }
        pedido = viewModelScope.launch {
            delay(400)
            try {
                val catalogo = todo ?: run {
                    contenido = Carga.Cargando   // la primera vez tarda un poco: baja todo el catálogo
                    pedirTodo().also { todo = it }
                }
                val resultados = catalogo
                    .filter { cosa -> categoriaDe(cosa)?.let { it in idsVisibles } ?: true }
                    .filter { normalizar(nombreDe(it)).contains(buscado) }
                    .take(MAX_RESULTADOS)
                contenido = Carga.Listo(resultados)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                contenido = Carga.Error(e.message ?: e.toString())
            }
        }
    }

    companion object {
        private const val MAX_RESULTADOS = 200

        // "Película Acción" -> "pelicula accion" (sin tildes ni mayúsculas, para comparar)
        fun normalizar(texto: String): String =
            Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}"), "")
                .lowercase()
                .trim()
    }
}
