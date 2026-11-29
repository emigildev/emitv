package com.emigildev.emitv.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * YouTube automático: averigua cuál es la transmisión en vivo de un canal EN ESTE MOMENTO.
 *
 * Cómo: la página youtube.com/@canal/live, cuando el canal está en vivo, es la página de ese video,
 * y trae su dirección ("canonical"). De ahí sacamos el ID del video.
 * No es una forma oficial de YouTube: si un día cambian sus páginas puede dejar de andar.
 * Por eso siempre hay un plan B (el último vivo que encontramos, o el video que pusiste en la lista).
 */
object VivoYoutube {

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    // <link rel="canonical" href="https://www.youtube.com/watch?v=XXXXXXXXXXX">
    private val CANONICO = Regex("""<link rel="canonical" href="https://www\.youtube\.com/watch\?v=([\w-]{11})"""")
    // Que esté en vivo AHORA (y no que sea un vivo programado para más tarde)
    private val EN_VIVO = Regex(""""isLive(?:Now)?":true""")

    // Nos presentamos como un navegador de PC común (si no, YouTube puede mandar otra página)
    private const val NAVEGADOR =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"

    /** El ID del video en vivo del canal ("UC…" o "@nombre"), o null si no está en vivo o no se pudo saber. */
    suspend fun buscar(canal: String): String? = withContext(Dispatchers.IO) {
        val ruta = if (canal.startsWith("UC")) "channel/$canal" else canal
        val pedido = Request.Builder()
            .url("https://www.youtube.com/$ruta/live")
            .header("User-Agent", NAVEGADOR)
            .header("Accept-Language", "es-AR,es;q=0.9")
            .header("Cookie", "CONSENT=YES+cb; SOCS=CAI")   // saltear el cartel de cookies
            .build()
        http.newCall(pedido).execute().use { respuesta ->
            if (!respuesta.isSuccessful) return@withContext null
            val pagina = respuesta.body?.string() ?: return@withContext null
            val video = CANONICO.find(pagina)?.groupValues?.get(1) ?: return@withContext null
            if (EN_VIVO.containsMatchIn(pagina)) video else null
        }
    }

    /**
     * Antes de abrir YouTube: si la señal tiene canal, cambia el canal por su vivo de ahora.
     * Si no se encuentra, usa el último vivo que anduvo y, si no, el video de tu lista.
     */
    suspend fun preparar(context: Context, senal: Senal.DeYoutube): Senal.DeYoutube {
        val canal = senal.canal ?: return senal               // solo video: como siempre
        val prefs = context.getSharedPreferences("youtube_vivo", Context.MODE_PRIVATE)

        val encontrado = try {
            buscar(canal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null   // sin internet, YouTube cambió su página, etc.: plan B
        }
        if (encontrado != null) {
            prefs.edit { putString(canal, encontrado) }       // para la próxima, por si falla
            return Senal.DeYoutube(canal = null, video = encontrado)
        }

        val planB = prefs.getString(canal, null) ?: senal.video
        return if (planB != null) Senal.DeYoutube(canal = null, video = planB)
        else senal   // último recurso: que lo intente el reproductor con el canal (solo sirve con "UC…")
    }
}
