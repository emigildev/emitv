package com.emigildev.emitv.data

import android.content.Context
import androidx.core.content.edit

/**
 * "Mis favoritos": películas y series que marcaste con ★. Se guarda en esta TV.
 * De cada una se guardan sus datos (nombre, póster…) en texto JSON, para mostrarla sin pedir nada.
 */
class Favoritos(context: Context) {

    private val prefs = context.getSharedPreferences("favoritos", Context.MODE_PRIVATE)

    fun es(clave: String): Boolean = prefs.contains("datos_$clave")

    /** La agrega si no estaba; la saca si estaba. Devuelve si quedó como favorita. */
    fun alternar(clave: String, datos: String): Boolean {
        val agregar = !es(clave)
        prefs.edit {
            if (agregar) {
                putString("datos_$clave", datos)
                putLong("fecha_$clave", System.currentTimeMillis())
            } else {
                remove("datos_$clave")
                remove("fecha_$clave")
            }
        }
        return agregar
    }

    /** Los datos de las favoritas de un tipo ("pelicula_" o "serie_"), la última que agregaste primero. */
    fun lista(tipo: String): List<String> =
        prefs.all.keys
            .filter { it.startsWith("datos_$tipo") }
            .map { it.removePrefix("datos_") }
            .sortedByDescending { prefs.getLong("fecha_$it", 0L) }
            .mapNotNull { prefs.getString("datos_$it", null) }
}
