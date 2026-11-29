package com.emigildev.emitv.data

import kotlinx.serialization.Serializable

/** Una categoría de películas o series, como la dejaste en la página de curación. */
@Serializable
data class CategoriaCurada(
    val id: String,
    val nombre: String? = null,    // tu nombre (si no hay, se usa el del proveedor)
    val oculta: Boolean = false,
)

/** datos/categorias.json: el orden, los nombres y qué se ve de películas y series. */
@Serializable
data class CategoriasRemotas(
    val version: Int = 1,
    val peliculas: List<CategoriaCurada> = emptyList(),
    val series: List<CategoriaCurada> = emptyList(),
)

/**
 * Aplica tu curación a las categorías del proveedor:
 * primero las tuyas, en tu orden y con tus nombres (sin las ocultas);
 * después, las que el proveedor agregó y todavía no ordenaste.
 * Si no hay curación (todavía no publicaste nada), quedan como vienen.
 */
fun ordenarCategorias(delProveedor: List<Categoria>, curadas: List<CategoriaCurada>?): List<Categoria> {
    if (curadas.isNullOrEmpty()) return delProveedor
    val porId = delProveedor.associateBy { it.id }
    val tuyas = curadas.mapNotNull { c ->
        val delServidor = porId[c.id] ?: return@mapNotNull null   // el proveedor ya no la tiene
        if (c.oculta) null
        else delServidor.copy(nombre = c.nombre?.takeIf { it.isNotBlank() } ?: delServidor.nombre)
    }
    val conocidas = curadas.map { it.id }.toSet()
    val nuevas = delProveedor.filter { it.id !in conocidas }
    return tuyas + nuevas
}
