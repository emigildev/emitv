package com.emigildev.emitv.ui

import android.view.KeyEvent
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.emigildev.emitv.R
import com.emigildev.emitv.data.Progreso
import kotlinx.coroutines.delay

// Cuánto saltan las flechas: atrás un poco, adelante un poco más
private const val MS_ATRAS = 10_000L
private const val MS_ADELANTE = 30_000L
private const val MS_CONTROLES = 4000L

/**
 * Reproductor de películas y capítulos:
 *  OK = pausa / seguir · ⬅️ 10 s atrás · ➡️ 30 s adelante · ⬇️ audio y subtítulos · Atrás = salir.
 * Recuerda hasta dónde viste.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ReproductorVod(
    titulo: String,
    url: String,
    claveProgreso: String,
    desde: Long,
    onSalir: () -> Unit,
    onTerminar: (() -> Unit)? = null,   // series: al terminar, el capítulo siguiente
) {
    val context = LocalContext.current
    val progreso = remember { Progreso(context) }

    val player = remember {
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .build()
            .also { PreferenciasPistas.aplicar(context, it) }
    }

    fun guardarProgreso() {
        if (player.playbackState != Player.STATE_IDLE) {
            progreso.guardar(claveProgreso, player.currentPosition, player.duration.coerceAtLeast(0))
        }
    }

    DisposableEffect(player) {
        onDispose {
            guardarProgreso()
            player.release()
        }
    }

    // Botón Inicio: pausar (y guardar). Al volver, sigue.
    LifecycleStartEffect(player) {
        player.play()
        onStopOrDispose {
            player.pause()
            guardarProgreso()
        }
    }

    // Estado que se muestra en pantalla
    var cargando by remember { mutableStateOf(true) }
    var reproduciendo by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pistas by remember { mutableStateOf(Tracks.EMPTY) }
    var posicion by remember { mutableLongStateOf(desde) }
    var duracion by remember { mutableLongStateOf(0L) }

    DisposableEffect(player) {
        val escucha = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                cargando = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    guardarProgreso()   // terminado: queda como visto
                    (onTerminar ?: onSalir)()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                reproduciendo = isPlaying
            }
            override fun onPlayerError(e: PlaybackException) {
                error = e.errorCodeName
            }
            override fun onTracksChanged(tracks: Tracks) {
                pistas = tracks
            }
        }
        player.addListener(escucha)
        onDispose { player.removeListener(escucha) }
    }

    // Arrancar la película (desde donde habías quedado, si corresponde)
    LaunchedEffect(url) {
        player.setMediaItem(MediaItem.fromUri(url), desde)
        player.prepare()
        player.playWhenReady = true
    }

    // Cada medio segundo: actualizar el tiempo en pantalla. Cada 10 segundos: guardar hasta dónde viste.
    LaunchedEffect(player) {
        var vueltas = 0
        while (true) {
            posicion = player.currentPosition
            duracion = player.duration.coerceAtLeast(0)
            if (++vueltas % 20 == 0) guardarProgreso()
            delay(500)
        }
    }

    // Controles: aparecen al tocar algo y se van solos (si está reproduciendo)
    var pedidoControles by remember { mutableIntStateOf(0) }
    var controlesVisibles by remember { mutableStateOf(true) }
    LaunchedEffect(pedidoControles, reproduciendo) {
        controlesVisibles = true
        if (reproduciendo) {
            delay(MS_CONTROLES)
            controlesVisibles = false
        }
    }

    // Panel de audio y subtítulos (flecha abajo)
    var panelAbierto by remember { mutableStateOf(false) }
    BackHandler(enabled = panelAbierto) { panelAbierto = false }
    BackHandler(enabled = !panelAbierto) {
        guardarProgreso()   // antes de volver a la ficha, para que ya muestre "Seguir desde…"
        onSalir()
    }

    val foco = remember { FocusRequester() }
    LaunchedEffect(panelAbierto) {
        if (!panelAbierto) runCatching { foco.requestFocus() }
    }

    fun saltar(ms: Long) {
        val destino = (player.currentPosition + ms).coerceAtLeast(0)
        val tope = player.duration.takeIf { it > 0 }?.minus(1000) ?: destino
        player.seekTo(destino.coerceAtMost(tope))
        posicion = player.currentPosition
        pedidoControles++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { evento ->
                if (panelAbierto) return@onKeyEvent false        // las teclas son del panel
                if (evento.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (evento.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                        if (evento.nativeKeyEvent.repeatCount == 0) {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                        pedidoControles++
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); pedidoControles++; true }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); pedidoControles++; true }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> { saltar(-MS_ATRAS); true }
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { saltar(MS_ADELANTE); true }
                    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CAPTIONS, KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> {
                        panelAbierto = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_INFO -> { pedidoControles++; true }
                    else -> false
                }
            }
            .focusRequester(foco)
            .focusable()
    ) {
        AndroidView(
            factory = { ctx ->
                val vista = LayoutInflater.from(ctx).inflate(R.layout.reproductor_vod, null) as PlayerView
                vista.player = player
                vista.subtitleView?.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 1.25f)
                vista
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (cargando && error == null) {
            Text(
                "Cargando…",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }

        error?.let {
            Text(
                "No se pudo reproducir \"$titulo\".\n($it)\n\nAtrás para volver",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(24.dp),
            )
        }

        // Controles: título, barra de avance y tiempos
        if ((controlesVisibles || !reproduciendo) && !panelAbierto && error == null) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(horizontal = 56.dp, vertical = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(titulo, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(50))
                ) {
                    val avance = if (duracion > 0) (posicion.toFloat() / duracion).coerceIn(0f, 1f) else 0f
                    Box(
                        Modifier
                            .fillMaxWidth(avance)
                            .fillMaxHeight()
                            .background(Color.White, RoundedCornerShape(50))
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        (if (reproduciendo) "▶  " else "⏸  ") + tiempo(posicion) +
                            (if (duracion > 0) "  /  ${tiempo(duracion)}" else ""),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Text(
                        "OK pausa  ·  ⬅ 10 s  ·  ➡ 30 s  ·  ⬇ audio y subtítulos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.LightGray,
                    )
                }
            }
        }

        if (panelAbierto) {
            PanelAudioSubtitulos(
                audios = pistasDe(pistas, C.TRACK_TYPE_AUDIO),
                subtitulos = pistasDe(pistas, C.TRACK_TYPE_TEXT),
                subtitulosApagados = C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes,
                onElegir = { PreferenciasPistas.elegir(context, player, it) },
                onApagarSubtitulos = { PreferenciasPistas.apagarSubtitulos(context, player) },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}
