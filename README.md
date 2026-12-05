<p align="center">
  <img src="docs/portada.jpg" alt="EmiTV" width="100%">
</p>

<h1 align="center">EmiTV</h1>

<p align="center">
  Aplicación de TV para <b>Android TV / Google TV</b>, hecha a medida para mi familia:<br>
  televisión en vivo con una lista de canales curada, películas y series, y un modo simple pensado para personas con baja visión.
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose for TV" src="https://img.shields.io/badge/Jetpack%20Compose%20for%20TV-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Media3 ExoPlayer" src="https://img.shields.io/badge/Media3%20%2F%20ExoPlayer-3DDC84?logo=android&logoColor=white">
  <img alt="GitHub Actions" src="https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white">
  <img alt="GitHub Pages" src="https://img.shields.io/badge/Curaci%C3%B3n-GitHub%20Pages-222?logo=github">
</p>

---

## ¿Qué es?

EmiTV es un cliente de IPTV para el televisor que uso con mi familia (mi papá, un amigo y yo), cada uno en su propio
dispositivo: un Google TV, un Chromecast con Google TV y un TV box. Se conecta a **nuestra propia suscripción** de un
servicio IPTV (API Xtream Codes) y la combina con señales públicas: listas M3U abiertas y canales oficiales de YouTube.

La idea central es que **quien mira no tenga que configurar nada**: yo armo la lista de canales desde una página web y
cada tele la recibe sola, sin salir de la app.

> La app no incluye ni distribuye contenido. Cada dispositivo usa la cuenta del servicio contratado y los datos de
> acceso se guardan solo en ese dispositivo: nunca están en este repositorio.

## Funciones

### 📺 TV en vivo
- **Lista curada** con números de canal fijos: ⬆️⬇️ cambia de canal y los números del control van directo.
- **Dos modos**:
  - **Completo**: lista de canales con OK, guía, audio/subtítulos, películas y series.
  - **Simple**: como una tele de siempre. Sin menús que confundan, con el cartel del canal en letra grande (pensado para mi papá, que tiene baja visión).
- **Respaldo automático**: cada canal puede tener varias señales (del servicio IPTV, de listas M3U o de YouTube). Si una se corta o no arranca, la app pasa sola a la siguiente.
- **YouTube automático**: para los canales que transmiten por YouTube, la app busca la transmisión en vivo del momento, aunque cambie el enlace.
- **Guía de programación** (ahora / después, con barra de avance y descripción).
- **Audio y subtítulos**: elección de pista y estilo de subtítulos configurable (tamaño, color y fondo).

### 🎬 Películas y series
- Catálogo por categorías, con pósters, ficha (sinopsis, reparto, año, duración) y reproductor con pausa y saltos.
- Series con temporadas, capítulos y paso automático al siguiente.
- **Seguir viendo**, **Mis favoritos** y **buscador** en todo el catálogo.

### 🛠️ Administración sin tocar la tele
- **Página de curación** (web, funciona en PC y celular): elegir canales, ordenarlos, agregar respaldos, sumar canales de YouTube y ordenar o renombrar las categorías de películas y series. Al publicar, cada tele toma los cambios sola.
- **Actualizaciones desde la app**: cada cambio en el código genera una versión firmada; las teles la ofrecen desde Ajustes.
- **Configuración con QR**: una tele nueva muestra un código; se escanea con el celular y los datos viajan por la red local de la casa, directo a la tele.

## Cómo funciona

```mermaid
flowchart LR
    subgraph Web["Página de curación (GitHub Pages)"]
        C[Elegir y ordenar canales,<br/>respaldos y categorías]
    end
    subgraph Repo["Este repositorio"]
        D[(datos/*.json)]
        A[Código de la app]
    end
    subgraph CI["GitHub Actions"]
        B[Compila y firma el APK<br/>y publica una Release]
    end
    subgraph TV["Cada televisor"]
        E[EmiTV]
    end
    S[(Servicio IPTV<br/>API Xtream)]
    Y[(YouTube y<br/>listas M3U públicas)]

    C -- publica --> D
    A -- push --> B
    D -- lista y config --> E
    B -- actualización --> E
    S -- canales, guía,<br/>películas y series --> E
    Y -- señales --> E
```

- La **lista** (`datos/lista.json`) guarda *referencias* a canales, no direcciones: la app las resuelve contra el catálogo del servicio y las listas M3U en cada carga. Así, si el proveedor cambia algo, la lista sigue sirviendo.
- La app revisa cada pocos minutos si hubo cambios en GitHub y **recarga sin cortar lo que se está viendo**.
- Si no hay internet o GitHub no responde, usa la última copia buena guardada en el dispositivo.

## Tecnologías

| Área | Herramientas |
|---|---|
| App | Kotlin, Jetpack Compose for TV (tv-material3), arquitectura con ViewModel |
| Reproducción | AndroidX Media3 / ExoPlayer (HLS, MPEG-TS, MP4/MKV), WebView con la IFrame API de YouTube |
| Red y datos | Retrofit, OkHttp, kotlinx.serialization, Coil (imágenes) |
| Página de curación | HTML, CSS y JavaScript sin frameworks; API de contenidos de GitHub |
| Entrega | GitHub Actions (build firmado + Releases), GitHub Pages |
| Otros | ZXing (códigos QR), servidor HTTP mínimo propio para la configuración por red local |

## Estructura del repositorio

```
app/              App de Android TV (Kotlin + Compose)
  └─ src/main/java/com/emigildev/emitv/
       ├─ data/   Acceso al servicio IPTV, listas, guía, progreso, actualizaciones
       └─ ui/     Pantallas: TV en vivo, películas y series, ajustes, configuración
curacion/         Página web para armar la lista de canales y las categorías
reproductor/      Página que reproduce YouTube dentro de la app
datos/            Lo que publica la página y leen las teles (lista, configuración, categorías)
.github/workflows Compilación y publicación automática del APK
```

## Compilar

Requisitos: Android Studio reciente y JDK 21.

```bash
git clone https://github.com/emigildev/emitv.git
cd emitv
./gradlew assembleDebug
```

La versión de desarrollo se instala como **"EmiTV prueba"**, una app aparte que puede convivir con la definitiva en el
mismo dispositivo.

La versión definitiva la compila y firma **GitHub Actions** en cada cambio de la app y la publica en
[Releases](https://github.com/emigildev/emitv/releases). La clave de firma vive solo en los *secrets* del repositorio.

## Seguridad y privacidad

- Los datos de acceso al servicio se cargan en cada televisor (con el control o por QR en la red local) y se guardan solo ahí.
- El token para publicar desde la página de curación se guarda solo en el navegador de quien administra.
- La clave de firma del APK no está en el repositorio.

## Estado

Proyecto personal en uso diario. Lo desarrollé aprendiendo paso a paso Android TV, Compose y reproducción de video,
con la ayuda de Claude (Anthropic) como asistente de programación.

---

<p align="center">
  <img src="docs/icono.png" alt="Ícono de EmiTV" width="96"><br>
  Hecho por <a href="https://github.com/emigildev">emigildev</a>
</p>
