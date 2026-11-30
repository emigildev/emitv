package com.emigildev.emitv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder

/**
 * Una "página web" chiquita que la tele sirve en tu casa, para configurarla desde el celular.
 *
 * La tele muestra un QR con su dirección (ej: http://192.168.1.50:8080/k7p2qx). El celular,
 * conectado al MISMO Wi-Fi, abre esa página, completás los datos y llegan directo a la tele:
 * no pasan por internet, ni por GitHub, ni por ningún otro lado.
 *
 * El código del final (k7p2qx) cambia cada vez: sin él, la página no responde.
 * Solo funciona mientras la tele está en la pantalla de configuración.
 */
class ServidorConfiguracion(
    /** Prueba los datos. Devuelve un mensaje de error, o null si están bien. */
    private val probar: suspend (Config) -> String?,
    /** Se llama (en el hilo principal) cuando los datos anduvieron. */
    private val alTerminar: (Config) -> Unit,
) {
    private val codigo = (1..6).map { "abcdefghjkmnpqrstuvwxyz23456789".random() }.joinToString("")
    private var socket: ServerSocket? = null

    /** El servidor que conviene sugerir en el formulario (el de config.json, si hay). */
    @Volatile var servidorSugerido: String = ""

    /** Abre la "puerta" y atiende pedidos hasta que se llame a cerrar(). Avisa su dirección apenas la tiene. */
    suspend fun atender(alTenerDireccion: (String?) -> Unit) = withContext(Dispatchers.IO) {
        val servidor = try {
            ServerSocket(PUERTO)
        } catch (e: Exception) {
            ServerSocket(0)   // el 8080 estaba ocupado: cualquier otro libre
        }
        socket = servidor
        val ip = ipLocal()
        withContext(Dispatchers.Main) {
            alTenerDireccion(ip?.let { "http://$it:${servidor.localPort}/$codigo" })
        }
        try {
            while (!servidor.isClosed) {
                val cliente = servidor.accept()
                runCatching { atenderCliente(cliente) }
                runCatching { cliente.close() }
            }
        } catch (e: SocketException) {
            // se cerró: listo
        } finally {
            runCatching { servidor.close() }
        }
    }

    fun cerrar() {
        runCatching { socket?.close() }
    }

    private suspend fun atenderCliente(cliente: Socket) {
        cliente.soTimeout = 15_000
        val lector = BufferedReader(InputStreamReader(cliente.getInputStream(), Charsets.UTF_8))
        val primeraLinea = lector.readLine() ?: return            // "POST /k7p2qx HTTP/1.1"
        val (metodo, ruta) = primeraLinea.split(" ").let { it.getOrNull(0) to it.getOrNull(1) }

        // Encabezados: solo nos importa el largo del contenido
        var largo = 0
        while (true) {
            val linea = lector.readLine() ?: break
            if (linea.isEmpty()) break
            if (linea.startsWith("Content-Length:", ignoreCase = true)) {
                largo = linea.substringAfter(":").trim().toIntOrNull() ?: 0
            }
        }

        if (ruta?.substringBefore("?") != "/$codigo") {
            responder(cliente, 404, pagina("No encontrado", "<p>Esta dirección no es válida. Escaneá el QR de la tele.</p>"))
            return
        }

        if (metodo == "POST") {
            val cuerpo = CharArray(largo.coerceAtMost(10_000))
            var leidos = 0
            while (leidos < cuerpo.size) {
                val n = lector.read(cuerpo, leidos, cuerpo.size - leidos)
                if (n < 0) break
                leidos += n
            }
            val datos = String(cuerpo, 0, leidos).split("&").mapNotNull { par ->
                val partes = par.split("=", limit = 2)
                if (partes.size == 2) URLDecoder.decode(partes[0], "UTF-8") to URLDecoder.decode(partes[1], "UTF-8") else null
            }.toMap()

            val config = Config(
                url = datos["servidor"].orEmpty().trim(),
                usuario = datos["usuario"].orEmpty().trim(),
                clave = datos["clave"].orEmpty(),
                modo = if (datos["modo"] == "completo") Modo.COMPLETO else Modo.SIMPLE,
            )
            val error = if (config.url.isBlank() || config.usuario.isBlank() || config.clave.isBlank()) {
                "Completá los tres datos."
            } else {
                probar(config)
            }
            if (error == null) {
                responder(cliente, 200, pagina("¡Listo!",
                    "<p class='ok'>✅ La tele ya está configurada.</p><p>Podés cerrar esta página.</p>"))
                withContext(Dispatchers.Main) { alTerminar(config.copy(url = Xtream.normalizar(config.url))) }
            } else {
                responder(cliente, 200, formulario(config, error))
            }
        } else {
            responder(cliente, 200, formulario(null, null))
        }
    }

    private fun responder(cliente: Socket, estado: Int, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val salida = cliente.getOutputStream()
        val texto = if (estado == 200) "OK" else "Not Found"
        salida.write(
            ("HTTP/1.1 $estado $texto\r\n" +
                "Content-Type: text/html; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Cache-Control: no-store\r\n" +
                "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
        )
        salida.write(bytes)
        salida.flush()
    }

    // ---------- Las páginas que ve el celular ----------

    private fun formulario(anterior: Config?, error: String?): String {
        val servidor = escapar(anterior?.url ?: servidorSugerido)
        val usuario = escapar(anterior?.usuario.orEmpty())
        val completo = anterior?.modo == Modo.COMPLETO
        return pagina("Configurar EmiTV", """
            <p>Completá los datos de tu servicio. Se mandan directo a la tele, sin pasar por internet.</p>
            ${error?.let { "<p class='error'>⚠ ${escapar(it)}</p>" } ?: ""}
            <form method="post" action="/$codigo">
              <label>Servidor<input name="servidor" value="$servidor" placeholder="miservidor.com" autocapitalize="off" autocorrect="off" inputmode="url" required></label>
              <label>Usuario<input name="usuario" value="$usuario" autocapitalize="off" autocorrect="off" required></label>
              <label>Contraseña<input name="clave" id="clave" type="password" autocapitalize="off" required></label>
              <label class="casilla"><input type="checkbox" onclick="clave.type = this.checked ? 'text' : 'password'"> Mostrar contraseña</label>
              <fieldset>
                <legend>Modo de uso</legend>
                <label class="casilla"><input type="radio" name="modo" value="simple" ${if (!completo) "checked" else ""}> <b>Simple</b>: solo TV en vivo, como una tele de siempre</label>
                <label class="casilla"><input type="radio" name="modo" value="completo" ${if (completo) "checked" else ""}> <b>Completo</b>: TV en vivo, películas y series</label>
              </fieldset>
              <button type="submit" onclick="this.textContent='Probando…'">Configurar la tele</button>
            </form>
        """.trimIndent())
    }

    private fun pagina(titulo: String, contenido: String) = """
        <!DOCTYPE html>
        <html lang="es"><head>
        <meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
        <title>${escapar(titulo)}</title>
        <style>
          body { font-family: system-ui, sans-serif; background: #0f1115; color: #e8eaed; margin: 0; padding: 20px; }
          h1 { color: #60a5fa; margin-top: 0; }
          label { display: block; margin: 14px 0 4px; color: #9aa0a6; }
          input[name] { display: block; width: 100%; box-sizing: border-box; margin-top: 6px; padding: 12px;
                        font-size: 1.05rem; border-radius: 10px; border: 1px solid #3c4043; background: #1a1d23; color: #e8eaed; }
          .casilla { color: #e8eaed; }
          fieldset { border: 1px solid #3c4043; border-radius: 10px; margin-top: 16px; }
          button { width: 100%; margin-top: 20px; padding: 14px; font-size: 1.1rem; font-weight: bold; border: none;
                   border-radius: 12px; background: linear-gradient(90deg, #60a5fa, #a78bfa); color: #0b0d12; }
          .error { color: #ff8a80; } .ok { font-size: 1.3rem; }
        </style></head>
        <body><h1>EmiTV</h1>$contenido</body></html>
    """.trimIndent()

    private fun escapar(texto: String) = texto
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    companion object {
        private const val PUERTO = 8080

        /** La dirección de la tele en la red de tu casa (ej: 192.168.1.50), o null si no hay red. */
        fun ipLocal(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }
}
