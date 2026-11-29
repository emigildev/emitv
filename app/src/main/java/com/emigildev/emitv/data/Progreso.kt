package com.emigildev.emitv.data

import android.content.Context
import androidx.core.content.edit

/**
 * Hasta dónde viste cada película o capítulo, para poder "seguir viendo".
 * Se guarda en esta TV. Si casi lo terminaste, se borra la posición y queda marcado como visto.
 */
class Progreso(context: Context) {

    private val prefs = context.getSharedPreferences("progreso", Context.MODE_PRIVATE)

    /** En qué milisegundo quedaste (0 si no lo empezaste o ya lo terminaste). */
    fun posicion(clave: String): Long = prefs.getLong(clave, 0L)

    /** ¿Lo viste hasta el final (o casi)? */
    fun visto(clave: String): Boolean = prefs.getBoolean("visto_$clave", false)

    fun guardar(clave: String, posicion: Long, duracion: Long) {
        prefs.edit {
            when {
                posicion < MS_MINIMO -> remove(clave)                                 // apenas empezado
                duracion > 0 && posicion > duracion * PARTE_VISTA -> {                // casi terminado
                    remove(clave)
                    putBoolean("visto_$clave", true)
                }
                else -> putLong(clave, posicion)
            }
        }
    }

    // ---------- Series: cuál fue el último capítulo que pusiste de cada una ----------

    fun ultimoEpisodio(serieId: Int): String? = prefs.getString("ultimo_serie_$serieId", null)

    fun marcarUltimoEpisodio(serieId: Int, episodioId: String) {
        prefs.edit { putString("ultimo_serie_$serieId", episodioId) }
    }

    // ---------- "Seguir viendo": lo que pusiste hace poco ----------

    /** Guarda los datos de lo que empezaste a ver (en texto JSON) y cuándo. */
    fun recordar(clave: String, datos: String) {
        prefs.edit {
            putString("datos_$clave", datos)
            putLong("fecha_$clave", System.currentTimeMillis())
        }
    }

    /**
     * Lo que pusiste hace poco (clave y datos), lo más reciente primero.
     * "tipo" es el comienzo de la clave: "pelicula_" o "serie_".
     */
    fun recientes(tipo: String, dias: Int = 60): List<Pair<String, String>> {
        val desde = System.currentTimeMillis() - dias * 24L * 60 * 60_000
        return prefs.all.keys
            .filter { it.startsWith("datos_$tipo") }
            .map { it.removePrefix("datos_") }
            .filter { prefs.getLong("fecha_$it", 0L) >= desde }
            .sortedByDescending { prefs.getLong("fecha_$it", 0L) }
            .mapNotNull { clave -> prefs.getString("datos_$clave", null)?.let { clave to it } }
    }

    fun olvidar(clave: String) {
        prefs.edit {
            remove("datos_$clave")
            remove("fecha_$clave")
        }
    }

    companion object {
        private const val MS_MINIMO = 60_000L     // menos de 1 minuto: no vale la pena recordarlo
        private const val PARTE_VISTA = 0.95      // pasado el 95 %, lo damos por visto

        fun clavePelicula(id: Int) = "pelicula_$id"
        fun claveEpisodio(id: String) = "episodio_$id"
        fun claveSerie(id: Int) = "serie_$id"
    }
}
