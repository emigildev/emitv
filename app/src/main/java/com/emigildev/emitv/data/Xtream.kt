package com.emigildev.emitv.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

// Quita emojis y símbolos: "✴️ Argentina ✴️" -> "Argentina"
fun limpiar(texto: String): String =
    texto
        .replace(Regex("[^\\p{L}\\p{N} +/.-]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

// ---------- Moldes de datos ----------

@Serializable
data class Categoria(
    @SerialName("category_id") val id: String,
    @SerialName("category_name") val nombre: String,
) {
    val nombreLimpio: String
        get() = limpiar(nombre)
}

@Serializable
data class Canal(
    @SerialName("stream_id") val id: Int,
    @SerialName("name") val nombre: String,
    @SerialName("stream_icon") val logo: String? = null,
    @SerialName("epg_channel_id") val epgId: String? = null,
) {
    val nombreLimpio: String
        get() = limpiar(nombre)
}

// Datos de la cuenta (lo que viene en "user_info").
@Serializable
data class InfoCuenta(
    val auth: Int = 0,
    val status: String? = null,
    @SerialName("exp_date") val vencimiento: String? = null,
    @SerialName("max_connections") val maxConexiones: String? = null,
    @SerialName("active_cons") val conexionesActivas: String? = null,
)

@Serializable
data class RespuestaCuenta(
    @SerialName("user_info") val cuenta: InfoCuenta = InfoCuenta(),
)

// Guía de programación de un canal (lo que viene en "epg_listings").
@Serializable
data class ProgramaXtream(
    val title: String = "",
    val description: String = "",
    @SerialName("start_timestamp") val inicio: String? = null,   // segundos desde 1970
    @SerialName("stop_timestamp") val fin: String? = null,
)

@Serializable
data class RespuestaGuia(
    @SerialName("epg_listings") val programas: List<ProgramaXtream> = emptyList(),
)

// Una película del catálogo del proveedor (lo que viene en "get_vod_streams").
@Serializable
data class Pelicula(
    @SerialName("stream_id") val id: Int,
    // Algunos proveedores mandan películas "sin nombre" (null): con un valor por defecto no se rompe
    @SerialName("name") val nombre: String = "",
    @SerialName("stream_icon") val poster: String? = null,
    @SerialName("rating") val puntaje: String? = null,
    @SerialName("container_extension") val extension: String? = null,
    @SerialName("category_id") val categoriaId: String? = null,
) {
    // "ES - Titanic (1997)" -> "Titanic (1997)"
    val nombreLimpio: String
        get() = sinPrefijoIdioma(nombre)
}

private val PREFIJO_IDIOMA = Regex("^\\s*[A-Za-z]{2,3}\\s*[-|:]\\s+")

fun sinPrefijoIdioma(nombre: String): String = nombre.replace(PREFIJO_IDIOMA, "").trim().ifEmpty { nombre }

// Una serie del catálogo del proveedor (lo que viene en "get_series").
@Serializable
data class Serie(
    @SerialName("series_id") val id: Int,
    @SerialName("name") val nombre: String = "",
    @SerialName("cover") val poster: String? = null,
    @SerialName("rating") val puntaje: String? = null,
    @SerialName("category_id") val categoriaId: String? = null,
) {
    val nombreLimpio: String
        get() = sinPrefijoIdioma(nombre)
}

/** Un capítulo de una serie. */
data class Episodio(
    val id: String,
    val temporada: Int,
    val numero: Int,
    val titulo: String,
    val extension: String,
    val sinopsis: String? = null,
    val duracion: String? = null,
)

data class Temporada(val numero: Int, val nombre: String, val episodios: List<Episodio>)

/** La ficha de una serie, con todas sus temporadas y capítulos. */
data class FichaSerie(
    val sinopsis: String? = null,
    val reparto: String? = null,
    val genero: String? = null,
    val anio: String? = null,
    val puntaje: String? = null,
    val fondo: String? = null,
    val temporadas: List<Temporada> = emptyList(),
) {
    /** Todos los capítulos en orden (temporada 1 cap. 1, 2, 3… temporada 2 cap. 1…). */
    val todos: List<Episodio> get() = temporadas.flatMap { it.episodios }
}

/** La ficha de una película: todo lo que se muestra antes de verla. Cualquier dato puede faltar. */
data class FichaPelicula(
    val sinopsis: String? = null,
    val reparto: String? = null,
    val director: String? = null,
    val genero: String? = null,
    val anio: String? = null,
    val duracion: String? = null,
    val puntaje: String? = null,
    val fondo: String? = null,
)

// ---------- Pedidos al servidor ----------

interface XtreamApi {
    @GET("player_api.php")
    suspend fun cuenta(
        @Query("username") usuario: String,
        @Query("password") clave: String,
    ): RespuestaCuenta

    @GET("player_api.php")
    suspend fun categoriasEnVivo(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_live_categories",
    ): List<Categoria>

    @GET("player_api.php")
    suspend fun canalesEnVivo(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("category_id") categoriaId: String,
        @Query("action") accion: String = "get_live_streams",
    ): List<Canal>

    @GET("player_api.php")
    suspend fun todosLosCanalesEnVivo(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_live_streams",
    ): List<Canal>

    @GET("player_api.php")
    suspend fun categoriasPeliculas(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_vod_categories",
    ): List<Categoria>

    @GET("player_api.php")
    suspend fun peliculas(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("category_id") categoriaId: String,
        @Query("action") accion: String = "get_vod_streams",
    ): List<Pelicula>

    // Sin category_id: TODAS las películas (para el buscador)
    @GET("player_api.php")
    suspend fun todasLasPeliculas(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_vod_streams",
    ): List<Pelicula>

    @GET("player_api.php")
    suspend fun todasLasSeries(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_series",
    ): List<Serie>

    // La ficha viene "a mano" (JsonElement): cada proveedor la arma un poco distinta.
    @GET("player_api.php")
    suspend fun infoPelicula(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("vod_id") peliculaId: Int,
        @Query("action") accion: String = "get_vod_info",
    ): JsonElement

    @GET("player_api.php")
    suspend fun categoriasSeries(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("action") accion: String = "get_series_categories",
    ): List<Categoria>

    @GET("player_api.php")
    suspend fun series(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("category_id") categoriaId: String,
        @Query("action") accion: String = "get_series",
    ): List<Serie>

    @GET("player_api.php")
    suspend fun infoSerie(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("series_id") serieId: Int,
        @Query("action") accion: String = "get_series_info",
    ): JsonElement

    // Lo que dan ahora y lo que sigue en UN canal (los próximos "limite" programas).
    @GET("player_api.php")
    suspend fun guiaCorta(
        @Query("username") usuario: String,
        @Query("password") clave: String,
        @Query("stream_id") canalId: Int,
        @Query("limit") limite: Int = 4,
        @Query("action") accion: String = "get_short_epg",
    ): RespuestaGuia
}

// ---------- Punto de acceso para el resto de la app ----------

object Xtream {
    // "ts" o "m3u8". Los paneles XUI suelen andar mejor con "ts".
    const val FORMATO_EN_VIVO = "ts"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private var config: Config? = null
    private var api: XtreamApi? = null
    private var apiPaciente: XtreamApi? = null   // para pedidos grandes (todo el catálogo)

    /** Se llama al arrancar (con la config guardada) o después del login. */
    fun configurar(nueva: Config) {
        config = nueva
        api = crearApi(nueva.url)
        apiPaciente = crearApi(nueva.url, httpPaciente)
    }

    /** "miservidor.com/" -> "https://miservidor.com" */
    fun normalizar(url: String): String {
        val limpia = url.trim().trimEnd('/')
        return if (limpia.startsWith("http://") || limpia.startsWith("https://")) limpia
        else "https://$limpia"
    }

    // Límites de tiempo para no quedar esperando para siempre.
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS) // para establecer la conexión
        .readTimeout(15, TimeUnit.SECONDS)    // sin recibir ningún dato
        .callTimeout(20, TimeUnit.SECONDS)    // límite TOTAL del pedido, pase lo que pase
        .build()

    // Todas las películas o series juntas pueden ser varios MB: a esas se les da más tiempo.
    private val httpPaciente = http.newBuilder()
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private fun crearApi(url: String, cliente: OkHttpClient = http): XtreamApi =
        Retrofit.Builder()
            .baseUrl(normalizar(url) + "/")
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(XtreamApi::class.java)

    private fun cfg(): Config = checkNotNull(config) { "La app todavía no está configurada" }
    private fun api(): XtreamApi = checkNotNull(api) { "La app todavía no está configurada" }
    private fun apiPaciente(): XtreamApi = checkNotNull(apiPaciente) { "La app todavía no está configurada" }

    /** Prueba datos de acceso SIN guardarlos. Se usa en la pantalla de configuración. */
    suspend fun probar(url: String, usuario: String, clave: String): InfoCuenta =
        crearApi(url).cuenta(usuario, clave).cuenta

    /** Datos de la cuenta configurada: estado, vencimiento, conexiones. */
    suspend fun infoCuenta(): InfoCuenta =
        api().cuenta(cfg().usuario, cfg().clave).cuenta

    suspend fun categoriasEnVivo(): List<Categoria> =
        api().categoriasEnVivo(cfg().usuario, cfg().clave)

    suspend fun canales(categoriaId: String): List<Canal> =
        api().canalesEnVivo(cfg().usuario, cfg().clave, categoriaId)

    suspend fun todosLosCanales(): List<Canal> =
        api().todosLosCanalesEnVivo(cfg().usuario, cfg().clave)

    /** La programación de un canal, ordenada y sin lo que ya terminó. */
    suspend fun programacion(canalId: Int): List<Programa> {
        val ahora = System.currentTimeMillis()
        return api().guiaCorta(cfg().usuario, cfg().clave, canalId).programas
            .mapNotNull { p ->
                val inicio = p.inicio?.toLongOrNull() ?: return@mapNotNull null
                val fin = p.fin?.toLongOrNull() ?: return@mapNotNull null
                Programa(
                    titulo = desdeBase64(p.title),
                    descripcion = desdeBase64(p.description),
                    inicio = inicio * 1000,
                    fin = fin * 1000,
                )
            }
            .filter { it.fin > ahora && it.titulo.isNotBlank() }
            .sortedBy { it.inicio }
    }

    // ---------- Películas ----------

    /** Las categorías de películas, sin las de adultos. */
    suspend fun categoriasPeliculas(): List<Categoria> =
        api().categoriasPeliculas(cfg().usuario, cfg().clave)
            .filterNot { ADULTOS.containsMatchIn(it.nombre) }

    suspend fun peliculas(categoriaId: String): List<Pelicula> =
        api().peliculas(cfg().usuario, cfg().clave, categoriaId).filter { it.nombre.isNotBlank() }

    suspend fun todasLasPeliculas(): List<Pelicula> =
        apiPaciente().todasLasPeliculas(cfg().usuario, cfg().clave).filter { it.nombre.isNotBlank() }

    suspend fun fichaPelicula(id: Int): FichaPelicula =
        leerFicha(api().infoPelicula(cfg().usuario, cfg().clave, id))

    fun urlPelicula(pelicula: Pelicula): String {
        val c = cfg()
        val extension = pelicula.extension?.takeIf { it.isNotBlank() } ?: "mp4"
        return "${normalizar(c.url)}/movie/${c.usuario}/${c.clave}/${pelicula.id}.$extension"
    }

    // ---------- Series ----------

    suspend fun categoriasSeries(): List<Categoria> =
        api().categoriasSeries(cfg().usuario, cfg().clave)
            .filterNot { ADULTOS.containsMatchIn(it.nombre) }

    suspend fun series(categoriaId: String): List<Serie> =
        api().series(cfg().usuario, cfg().clave, categoriaId).filter { it.nombre.isNotBlank() }

    suspend fun todasLasSeries(): List<Serie> =
        apiPaciente().todasLasSeries(cfg().usuario, cfg().clave).filter { it.nombre.isNotBlank() }

    // Las fichas de series ya pedidas (al volver de ver un capítulo no hace falta pedirla otra vez)
    private val fichasSeries = mutableMapOf<Int, FichaSerie>()

    suspend fun fichaSerie(id: Int): FichaSerie =
        fichasSeries[id] ?: leerFichaSerie(api().infoSerie(cfg().usuario, cfg().clave, id))
            .also { if (it.temporadas.isNotEmpty()) fichasSeries[id] = it }

    fun urlEpisodio(episodio: Episodio): String {
        val c = cfg()
        return "${normalizar(c.url)}/series/${c.usuario}/${c.clave}/${episodio.id}.${episodio.extension}"
    }

    private val ADULTOS = Regex("(?i)(xxx|adult|porn|\\+ ?18|18 ?\\+)")

    // Saca de la respuesta de get_vod_info lo que nos interesa, venga como venga.
    private fun leerFicha(respuesta: JsonElement): FichaPelicula {
        val info = (respuesta as? JsonObject)?.get("info") as? JsonObject ?: return FichaPelicula()

        // El primer dato (de varios nombres posibles) que tenga algo escrito
        fun texto(vararg claves: String): String? = claves.firstNotNullOfOrNull { clave ->
            (info[clave] as? JsonPrimitive)?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() && it != "null" && it != "0" }
        }

        // La imagen de fondo a veces es una lista y a veces un texto
        val fondo = when (val b = info["backdrop_path"]) {
            is JsonArray -> (b.firstOrNull() as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> b.contentOrNull
            else -> null
        }?.takeIf { it.isNotBlank() }

        return FichaPelicula(
            sinopsis = texto("plot", "description"),
            reparto = texto("cast", "actors"),
            director = texto("director"),
            genero = texto("genre"),
            anio = texto("releasedate", "release_date")?.take(4),
            duracion = texto("duration")?.let { duracionLegible(it) },
            puntaje = texto("rating"),
            fondo = fondo ?: texto("cover_big", "movie_image"),
        )
    }

    // get_series_info: datos de la serie + capítulos agrupados por temporada.
    // Los capítulos a veces vienen como {"1": [...], "2": [...]} y a veces como [[...], [...]].
    private fun leerFichaSerie(respuesta: JsonElement): FichaSerie {
        val raiz = respuesta as? JsonObject ?: return FichaSerie()
        val info = raiz["info"] as? JsonObject

        fun JsonObject.texto(vararg claves: String): String? = claves.firstNotNullOfOrNull { clave ->
            (this[clave] as? JsonPrimitive)?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() && it != "null" && it != "0" }
        }

        val listas: List<JsonArray> = when (val e = raiz["episodes"]) {
            is JsonObject -> e.values.filterIsInstance<JsonArray>()
            is JsonArray -> if (e.all { it is JsonObject }) listOf(e) else e.filterIsInstance<JsonArray>()
            else -> emptyList()
        }
        val episodios = listas.flatMap { it.filterIsInstance<JsonObject>() }.mapNotNull { ep ->
            val id = ep.texto("id") ?: return@mapNotNull null
            val datos = ep["info"] as? JsonObject
            val numero = ep.texto("episode_num")?.toIntOrNull() ?: 0
            Episodio(
                id = id,
                temporada = ep.texto("season")?.toIntOrNull() ?: 1,
                numero = numero,
                titulo = tituloEpisodio(ep.texto("title"), numero),
                extension = ep.texto("container_extension") ?: "mp4",
                sinopsis = datos?.texto("plot", "description"),
                duracion = datos?.texto("duration")?.let { duracionLegible(it) },
            )
        }

        // Los nombres de las temporadas (si el proveedor los manda)
        val nombres = (raiz["seasons"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .mapNotNull { t ->
                val n = t.texto("season_number")?.toIntOrNull() ?: return@mapNotNull null
                n to (t.texto("name") ?: "Temporada $n")
            }.toMap()

        val temporadas = episodios
            .groupBy { it.temporada }
            .toSortedMap()
            .map { (n, eps) -> Temporada(n, nombres[n] ?: "Temporada $n", eps.sortedBy { it.numero }) }

        val fondo = when (val b = info?.get("backdrop_path")) {
            is JsonArray -> (b.firstOrNull() as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> b.contentOrNull
            else -> null
        }?.takeIf { it.isNotBlank() }

        return FichaSerie(
            sinopsis = info?.texto("plot", "description"),
            reparto = info?.texto("cast", "actors"),
            genero = info?.texto("genre"),
            anio = info?.texto("releaseDate", "release_date", "releasedate")?.take(4),
            puntaje = info?.texto("rating"),
            fondo = fondo ?: info?.texto("cover"),
            temporadas = temporadas,
        )
    }

    // "Breaking Bad - S01E03 - ...And the Bag's in the River" -> "...And the Bag's in the River"
    private fun tituloEpisodio(titulo: String?, numero: Int): String {
        val limpio = titulo?.replace(Regex("^.*?S\\d+\\s*E\\d+\\s*[-–:]?\\s*", RegexOption.IGNORE_CASE), "")?.trim()
        return limpio?.takeIf { it.isNotEmpty() } ?: "Capítulo $numero"
    }

    // "01:52:10" -> "1 h 52 min"
    private fun duracionLegible(texto: String): String {
        val partes = texto.split(":").mapNotNull { it.toIntOrNull() }
        if (partes.size < 2) return texto
        val horas = partes[0]
        val minutos = partes[1]
        return if (horas > 0) "$horas h $minutos min" else "$minutos min"
    }

    fun urlEnVivo(canal: Canal): String {
        val c = cfg()
        return "${normalizar(c.url)}/live/${c.usuario}/${c.clave}/${canal.id}.$FORMATO_EN_VIVO"
    }
}