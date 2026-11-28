package com.emigildev.emitv.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.util.Locale

/** Una opción del panel: un audio o un subtítulo del canal. */
data class Pista(val grupo: Tracks.Group, val indice: Int, val nombre: String) {
    val elegida: Boolean get() = grupo.isTrackSelected(indice)
}

/** Las pistas de un tipo (audio o texto) que el reproductor puede usar. */
@androidx.annotation.OptIn(UnstableApi::class)
fun pistasDe(tracks: Tracks, tipo: Int): List<Pista> {
    val lista = mutableListOf<Pista>()
    for (grupo in tracks.groups) {
        if (grupo.type != tipo) continue
        for (i in 0 until grupo.length) {
            if (!grupo.isTrackSupported(i)) continue
            lista += Pista(grupo, i, nombreDe(grupo.getTrackFormat(i), lista.size + 1, tipo))
        }
    }
    return lista
}

/** "Español · 5.1", "Inglés", "Subtítulos (CC1)", "Audio 2"… */
@androidx.annotation.OptIn(UnstableApi::class)
private fun nombreDe(formato: Format, numero: Int, tipo: Int): String {
    val idioma = formato.language
        ?.takeIf { it.isNotBlank() && it != "und" && it != C.LANGUAGE_UNDETERMINED }
        ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.forLanguageTag("es")) }
        ?.takeIf { it.isNotBlank() }
        ?.replaceFirstChar { it.uppercase() }
    val base = formato.label?.takeIf { it.isNotBlank() } ?: idioma
        ?: if (tipo == C.TRACK_TYPE_AUDIO) "Audio $numero" else "Subtítulos $numero"
    val extra = when {
        tipo == C.TRACK_TYPE_AUDIO && formato.channelCount >= 6 -> " · 5.1"
        tipo == C.TRACK_TYPE_TEXT && formato.sampleMimeType?.contains("cea") == true -> " (CC)"
        else -> ""
    }
    return base + extra
}

/**
 * Lo que elegiste se recuerda en esta TV: si elegís "Inglés", los demás canales que tengan
 * audio en inglés arrancan en inglés. Lo mismo con los subtítulos.
 */
@androidx.annotation.OptIn(UnstableApi::class)
object PreferenciasPistas {
    private const val ARCHIVO = "pistas"
    private const val IDIOMA_AUDIO = "idioma_audio"
    private const val IDIOMA_SUBTITULOS = "idioma_subtitulos"
    private const val SUBTITULOS = "subtitulos_activados"

    private fun prefs(context: Context) = context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    /** Al crear el reproductor: aplicar lo que se eligió la última vez. */
    fun aplicar(context: Context, player: Player) {
        val p = prefs(context)
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(p.getString(IDIOMA_AUDIO, null))
            .setPreferredTextLanguage(p.getString(IDIOMA_SUBTITULOS, null))
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !p.getBoolean(SUBTITULOS, false))
            .build()
    }

    /** Elegir un audio o un subtítulo del canal actual (y recordar su idioma, si lo tiene). */
    fun elegir(context: Context, player: Player, pista: Pista) {
        val tipo = pista.grupo.type
        val idioma = pista.grupo.getTrackFormat(pista.indice).language
            ?.takeIf { it.isNotBlank() && it != "und" }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(tipo, false)
            .setOverrideForType(TrackSelectionOverride(pista.grupo.mediaTrackGroup, pista.indice))
            .apply {
                if (idioma != null) {
                    if (tipo == C.TRACK_TYPE_AUDIO) setPreferredAudioLanguage(idioma)
                    else setPreferredTextLanguage(idioma)
                }
            }
            .build()
        prefs(context).edit {
            if (tipo == C.TRACK_TYPE_TEXT) putBoolean(SUBTITULOS, true)
            if (idioma != null) putString(if (tipo == C.TRACK_TYPE_AUDIO) IDIOMA_AUDIO else IDIOMA_SUBTITULOS, idioma)
        }
    }

    fun apagarSubtitulos(context: Context, player: Player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        prefs(context).edit { putBoolean(SUBTITULOS, false) }
    }

    /** Al cambiar de canal: olvidar lo elegido "a mano" (cada canal tiene sus propias pistas). */
    fun limpiarElecciones(player: Player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .build()
    }
}

/** El panel "Audio y subtítulos" (flecha izquierda, en modo Completo). */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PanelAudioSubtitulos(
    audios: List<Pista>,
    subtitulos: List<Pista>,
    subtitulosApagados: Boolean,
    onElegir: (Pista) -> Unit,
    onApagarSubtitulos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Column(
        modifier
            .fillMaxHeight()
            .width(460.dp)
            .background(Color.Black.copy(alpha = 0.8f))
            .padding(vertical = 24.dp, horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // El foco arranca en lo que está elegido (o en lo primero que haya)
        var focoPuesto = false
        fun conFoco(elegida: Boolean): Modifier =
            if (elegida && !focoPuesto) { focoPuesto = true; Modifier.focusRequester(foco) } else Modifier

        Text("Audio", style = MaterialTheme.typography.titleLarge, color = Color.White,
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
        if (audios.size <= 1) {
            Text(
                if (audios.isEmpty()) "Este canal no tiene audio para elegir" else "Este canal tiene un solo audio",
                color = Color.LightGray,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
        } else {
            audios.forEach { pista ->
                ListItem(
                    selected = pista.elegida,
                    onClick = { onElegir(pista) },
                    headlineContent = { Text(pista.nombre) },
                    modifier = conFoco(pista.elegida),
                )
            }
        }

        Text("Subtítulos", style = MaterialTheme.typography.titleLarge, color = Color.White,
            modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp))
        if (subtitulos.isEmpty()) {
            Text(
                "Este canal no tiene subtítulos",
                color = Color.LightGray,
                modifier = Modifier.padding(start = 12.dp),
            )
        } else {
            val ningunoElegido = subtitulosApagados || subtitulos.none { it.elegida }
            ListItem(
                selected = ningunoElegido,
                onClick = onApagarSubtitulos,
                headlineContent = { Text("Sin subtítulos") },
                modifier = conFoco(ningunoElegido && audios.size <= 1),
            )
            subtitulos.forEach { pista ->
                val elegida = pista.elegida && !subtitulosApagados
                ListItem(
                    selected = elegida,
                    onClick = { onElegir(pista) },
                    headlineContent = { Text(pista.nombre) },
                    modifier = conFoco(elegida && audios.size <= 1),
                )
            }
        }

        Text(
            "Atrás para cerrar",
            color = Color.Gray,
            modifier = Modifier.padding(start = 12.dp, top = 24.dp),
        )
    }
}
