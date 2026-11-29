package com.emigildev.emitv.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/** Cómo se ven los subtítulos: tamaño, color de letra y fondo. Se elige en Ajustes. */
object EstiloSubtitulos {

    // Las opciones de cada cosa (el primer valor de cada par es lo que se lee en Ajustes)
    val TAMANOS = listOf("Chico" to 1.0f, "Normal" to 1.25f, "Grande" to 1.5f, "Muy grande" to 1.8f)
    val COLORES = listOf(
        "Blanco" to Color.White,
        "Amarillo" to Color(0xFFFFEB3B),
        "Celeste" to Color(0xFF80D8FF),
        "Verde" to Color(0xFF69F0AE),
    )
    val FONDOS = listOf("Transparente, con borde", "Semitransparente", "Negro")

    private const val ARCHIVO = "subtitulos"

    private fun prefs(context: Context) = context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    // Qué opción está elegida de cada cosa (por posición en las listas de arriba)
    fun tamano(context: Context) = prefs(context).getInt("tamano", 1).coerceIn(TAMANOS.indices)
    fun color(context: Context) = prefs(context).getInt("color", 0).coerceIn(COLORES.indices)
    fun fondo(context: Context) = prefs(context).getInt("fondo", 0).coerceIn(FONDOS.indices)

    fun guardar(context: Context, tamano: Int, color: Int, fondo: Int) {
        prefs(context).edit {
            putInt("tamano", tamano)
            putInt("color", color)
            putInt("fondo", fondo)
        }
    }

    /** Aplica el estilo elegido a los subtítulos de un reproductor. */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun aplicar(context: Context, vista: SubtitleView?) {
        vista ?: return
        val letra = COLORES[color(context)].second.toArgb()
        val transparente = android.graphics.Color.TRANSPARENT
        val estilo = when (fondo(context)) {
            // Sin fondo: un borde negro alrededor de cada letra, para que se lea sobre cualquier imagen
            0 -> CaptionStyleCompat(letra, transparente, transparente,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, Typeface.DEFAULT_BOLD)
            1 -> CaptionStyleCompat(letra, android.graphics.Color.argb(140, 0, 0, 0), transparente,
                CaptionStyleCompat.EDGE_TYPE_NONE, android.graphics.Color.BLACK, Typeface.DEFAULT)
            else -> CaptionStyleCompat(letra, android.graphics.Color.BLACK, transparente,
                CaptionStyleCompat.EDGE_TYPE_NONE, android.graphics.Color.BLACK, Typeface.DEFAULT)
        }
        // Que mande lo que elegiste, no los colores y tamaños que traiga el subtítulo
        vista.setApplyEmbeddedStyles(false)
        vista.setApplyEmbeddedFontSizes(false)
        vista.setStyle(estilo)
        vista.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * TAMANOS[tamano(context)].second)
    }
}

/** La sección "Subtítulos" de Ajustes: cada OK pasa a la opción siguiente, con una vista previa. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OpcionesSubtitulos() {
    val context = LocalContext.current
    var tamano by remember { mutableStateOf(EstiloSubtitulos.tamano(context)) }
    var color by remember { mutableStateOf(EstiloSubtitulos.color(context)) }
    var fondo by remember { mutableStateOf(EstiloSubtitulos.fondo(context)) }
    fun guardar() = EstiloSubtitulos.guardar(context, tamano, color, fondo)

    Text("Subtítulos", style = MaterialTheme.typography.titleMedium)
    ListItem(
        selected = false,
        onClick = { tamano = (tamano + 1) % EstiloSubtitulos.TAMANOS.size; guardar() },
        headlineContent = { Text("Tamaño: ${EstiloSubtitulos.TAMANOS[tamano].first}") },
        supportingContent = { Text("OK para cambiar") },
    )
    ListItem(
        selected = false,
        onClick = { color = (color + 1) % EstiloSubtitulos.COLORES.size; guardar() },
        headlineContent = { Text("Color de letra: ${EstiloSubtitulos.COLORES[color].first}") },
        supportingContent = { Text("OK para cambiar") },
    )
    ListItem(
        selected = false,
        onClick = { fondo = (fondo + 1) % EstiloSubtitulos.FONDOS.size; guardar() },
        headlineContent = { Text("Fondo: ${EstiloSubtitulos.FONDOS[fondo]}") },
        supportingContent = { Text("OK para cambiar") },
    )

    // Vista previa: una "imagen" de colores con un subtítulo de ejemplo encima
    Box(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(
                Brush.linearGradient(listOf(Color(0xFF4E7DA6), Color(0xFFE0C9A6), Color(0xFF3B5E3B))),
                RoundedCornerShape(12.dp),
            )
    ) {
        val letra = EstiloSubtitulos.COLORES[color].second
        val conBorde = fondo == 0
        Text(
            "Así se van a ver los subtítulos",
            color = letra,
            style = TextStyle(
                fontSize = (18 * EstiloSubtitulos.TAMANOS[tamano].second).sp,
                fontWeight = if (conBorde) FontWeight.Bold else FontWeight.Normal,
                shadow = if (conBorde) Shadow(Color.Black, Offset(0f, 0f), blurRadius = 6f) else null,
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .background(
                    when (fondo) {
                        0 -> Color.Transparent
                        1 -> Color.Black.copy(alpha = 0.55f)
                        else -> Color.Black
                    }
                )
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
