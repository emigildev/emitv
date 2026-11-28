package com.emigildev.emitv.data

import androidx.compose.runtime.mutableStateMapOf
import java.util.Base64

/** Un programa de la guía: qué dan, y desde/hasta cuándo (en milisegundos). */
data class Programa(
    val titulo: String,
    val descripcion: String,
    val inicio: Long,
    val fin: Long,
) {
    fun estaAlAire(ahora: Long) = ahora in inicio until fin

    /** Cuánto pasó del programa, de 0 a 1 (para la barrita). */
    fun avance(ahora: Long): Float =
        ((ahora - inicio).toFloat() / (fin - inicio).coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** Lo que está al aire ahora y lo que viene después (cualquiera de los dos puede faltar). */
data class AhoraYDespues(val ahora: Programa?, val despues: Programa?)

/**
 * La guía de programación (EPG), que la da tu proveedor Xtream canal por canal.
 *
 * Se pide SOLO cuando hace falta (al ver un canal o pararse sobre él en la lista)
 * y se guarda un rato, para no pedir lo mismo a cada rato.
 */
object Guia {

    private const val MS_VALIDEZ = 30 * 60_000L   // lo guardado sirve 30 minutos...

    private class Guardada(val programas: List<Programa>, val pedidaEn: Long)

    // mutableStateMapOf: cuando llega una guía nueva, la pantalla se actualiza sola.
    private val guardadas = mutableStateMapOf<Int, Guardada>()

    /** El canal del proveedor del que sacamos la guía (la principal o algún respaldo). Null si no hay. */
    fun idDe(canal: CanalEnLista): Int? =
        (listOf(canal.principal) + canal.respaldos)
            .filterIsInstance<Senal.DeXtream>()
            .firstOrNull { !it.canal.epgId.isNullOrBlank() }   // sin epg_channel_id, el proveedor no tiene guía
            ?.canal?.id

    /** Lo que ya tenemos guardado para ese canal (sin pedir nada). */
    fun guardada(canal: CanalEnLista, ahora: Long = System.currentTimeMillis()): AhoraYDespues? {
        val id = idDe(canal) ?: return null
        val programas = guardadas[id]?.programas ?: return null
        return armar(programas, ahora)
    }

    /** Pide la guía si hace falta (no la tenemos, es vieja, o ya terminó lo que teníamos). */
    suspend fun actualizar(canal: CanalEnLista) {
        val id = idDe(canal) ?: return
        val ahora = System.currentTimeMillis()
        val ya = guardadas[id]
        val sirve = ya != null &&
            ahora - ya.pedidaEn < MS_VALIDEZ &&
            (ya.programas.isEmpty() || ya.programas.any { it.fin > ahora })
        if (sirve) return
        val programas = Xtream.programacion(id)
        guardadas[id] = Guardada(programas, ahora)
    }

    private fun armar(programas: List<Programa>, ahora: Long): AhoraYDespues {
        val actual = programas.firstOrNull { it.estaAlAire(ahora) }
        val siguiente = programas.firstOrNull { it.inicio >= (actual?.fin ?: ahora) }
        return AhoraYDespues(actual, siguiente)
    }
}

/** Los textos de la guía vienen en base64 ("SG9sYQ==" -> "Hola"). Si no lo están, quedan como vienen. */
internal fun desdeBase64(texto: String): String {
    val decodificado = runCatching { String(Base64.getDecoder().decode(texto.trim()), Charsets.UTF_8) }
        .getOrNull()
    // Si "decodificar" dio caracteres raros, es que no estaba en base64: se deja el original
    val raro = decodificado == null ||
        decodificado.any { it == '\uFFFD' || (it.isISOControl() && it != '\n' && it != '\r' && it != '\t') }
    return (if (raro) texto else decodificado!!).trim()
}
