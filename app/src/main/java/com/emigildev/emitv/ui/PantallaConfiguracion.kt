package com.emigildev.emitv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.emigildev.emitv.data.FuenteGitHub
import com.emigildev.emitv.data.ServidorConfiguracion
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.emigildev.emitv.data.Config
import com.emigildev.emitv.data.Modo
import com.emigildev.emitv.data.Xtream
import kotlinx.coroutines.launch
import androidx.compose.material3.Text as TextoM3
import androidx.tv.material3.OutlinedButton

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PantallaConfiguracion(onListo: (Config) -> Unit) {
    var url by remember { mutableStateOf("") }
    var usuario by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var verClave by remember { mutableStateOf(false) }
    var modo by remember { mutableStateOf(Modo.SIMPLE) }
    var probando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val completo = url.isNotBlank() && usuario.isNotBlank() && clave.isNotBlank()

    fun conectar() {
        if (probando) return   // ya está conectando: ignorar clics repetidos
        probando = true
        mensaje = null
        scope.launch {
            try {
                val error = probarCuenta(url, usuario.trim(), clave)
                if (error == null) onListo(Config(Xtream.normalizar(url), usuario.trim(), clave, modo))
                else mensaje = error
            } finally {
                probando = false   // ← siempre, salga bien o mal
            }
        }
    }

    // ---------- Configurar desde el celular ----------
    // La tele "atiende" una página en la red de tu casa mientras esté esta pantalla.
    val context = LocalContext.current
    var direccion by remember { mutableStateOf<String?>(null) }
    val servidorLocal = remember {
        ServidorConfiguracion(
            probar = { c -> probarCuenta(c.url, c.usuario, c.clave) },
            alTerminar = onListo,
        )
    }
    DisposableEffect(servidorLocal) {
        onDispose { servidorLocal.cerrar() }   // al salir de esta pantalla, se cierra la "puerta"
    }
    LaunchedEffect(servidorLocal) {
        servidorLocal.atender { direccion = it }
    }
    // Si en la página de curación publicaste el servidor, se sugiere solo (en la tele y en el celular)
    LaunchedEffect(Unit) {
        val sugerido = runCatching { FuenteGitHub(context.applicationContext).obtenerConfig().servidor }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        servidorLocal.servidorSugerido = sugerido
        if (url.isBlank()) url = sugerido
    }
    val qr = remember(direccion) { direccion?.let { codigoQr(it) } }

    Row(
        Modifier.fillMaxSize().padding(48.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        // ---------- Izquierda: bienvenida y QR ----------
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Bienvenido a EmiTV", style = MaterialTheme.typography.headlineMedium)
            Text("Configurá este dispositivo una sola vez.", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Text("Desde el celular (más fácil)", style = MaterialTheme.typography.titleMedium)
            if (qr != null) {
                Image(
                    bitmap = qr,
                    contentDescription = "Código QR para configurar desde el celular",
                    modifier = Modifier
                        .size(220.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                )
                Text(
                    "Escaneá el código con la cámara del celular. El celular tiene que estar " +
                        "conectado al mismo Wi-Fi que la tele.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("O entrá a: ${direccion.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            } else {
                Text(
                    "Para usar el celular, la tele tiene que estar conectada a la red de tu casa.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                )
            }
        }

        // ---------- Derecha: con el control ----------
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("O con el control", style = MaterialTheme.typography.titleMedium)
            Text("Modo de uso", style = MaterialTheme.typography.titleSmall)
            ListItem(
                selected = modo == Modo.SIMPLE,
                onClick = { modo = Modo.SIMPLE },
                headlineContent = { Text("Simple") },
                supportingContent = { Text("Solo TV en vivo, como una tele de siempre") },
            )
            ListItem(
                selected = modo == Modo.COMPLETO,
                onClick = { modo = Modo.COMPLETO },
                headlineContent = { Text("Completo") },
                supportingContent = { Text("TV en vivo, películas y series") },
            )
            Text("Datos del servicio", style = MaterialTheme.typography.titleSmall)
            Campo("Servidor (ej: miservidor.com)", url, { url = it }, KeyboardType.Uri)
            Campo("Usuario", usuario, { usuario = it }, KeyboardType.Text)
            Campo("Contraseña", clave, { clave = it }, KeyboardType.Password, oculto = !verClave)
            OutlinedButton(onClick = { verClave = !verClave }) {
                Text(if (verClave) "Ocultar contraseña" else "Mostrar contraseña")
            }
            Button(onClick = { conectar() }, enabled = completo && !probando) {
                Text(if (probando) "Conectando…" else "Conectar")
            }
            mensaje?.let { Text(it, color = Color(0xFFFF8A80)) }
        }
    }
}

@Composable
private fun Campo(
    etiqueta: String,
    valor: String,
    alCambiar: (String) -> Unit,
    tipo: KeyboardType,
    oculto: Boolean = false,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { TextoM3(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = tipo, imeAction = ImeAction.Next),
        visualTransformation = if (oculto) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color.Gray,
            focusedLabelColor = Color.White,
            unfocusedLabelColor = Color.Gray,
            cursorColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
/** Prueba los datos de acceso. Devuelve un mensaje para mostrar si algo falla, o null si anduvieron. */
suspend fun probarCuenta(url: String, usuario: String, clave: String): String? =
    try {
        val cuenta = Xtream.probar(url, usuario, clave)
        if (cuenta.auth == 1) null else "Usuario o contraseña incorrectos"
    } catch (e: java.net.UnknownHostException) {
        "No se encontró el servidor. Revisá que esté bien escrito."
    } catch (e: java.io.InterruptedIOException) {
        "El servidor no responde. Probá de nuevo en un rato."
    } catch (e: kotlinx.serialization.SerializationException) {
        "Esa dirección no parece ser un servicio IPTV. Revisá el servidor."
    } catch (e: retrofit2.HttpException) {
        when (e.code()) {
            401, 403, 404 -> "No se pudo iniciar sesión. Revisá el usuario y la contraseña."
            else -> "El servidor respondió con un error (${e.code()}). Probá de nuevo."
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        "No se pudo conectar: ${e.message?.take(120) ?: e}"
    }

/** Dibuja un código QR con el texto (en blanco y negro). */
private fun codigoQr(texto: String, tamano: Int = 512): ImageBitmap {
    val matriz = QRCodeWriter().encode(
        texto, BarcodeFormat.QR_CODE, tamano, tamano,
        mapOf(EncodeHintType.MARGIN to 0),
    )
    val pixeles = IntArray(tamano * tamano) { i ->
        if (matriz[i % tamano, i / tamano]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixeles, tamano, tamano, Bitmap.Config.ARGB_8888).asImageBitmap()
}
