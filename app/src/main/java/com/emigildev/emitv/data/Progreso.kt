package com.emigildev.emitv.data

import android.content.Context
import androidx.core.content.edit

/**
 * Hasta dónde viste cada película (o capítulo), para poder "seguir viendo".
 * Se guarda en esta TV. Si casi la terminaste, se borra: ya está vista.
 */
class Progreso(context: Context) {

    private val prefs = context.getSharedPreferences("progreso", Context.MODE_PRIVATE)

    /** En qué milisegundo quedaste (0 si no la empezaste o ya la terminaste). */
    fun posicion(clave: String): Long = prefs.getLong(clave, 0L)

    fun guardar(clave: String, posicion: Long, duracion: Long) {
        prefs.edit {
            when {
                posicion < MS_MINIMO -> remove(clave)                                   // apenas empezada
                duracion > 0 && posicion > duracion * PARTE_VISTA -> remove(clave)      // casi terminada
                else -> putLong(clave, posicion)
            }
        }
    }

    companion object {
        private const val MS_MINIMO = 60_000L     // menos de 1 minuto: no vale la pena recordarlo
        private const val PARTE_VISTA = 0.95      // pasado el 95 %, la damos por vista

        fun clavePelicula(id: Int) = "pelicula_$id"
    }
}
