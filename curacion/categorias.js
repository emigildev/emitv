// =====================================================================
//  Películas y series: el orden, los nombres y qué categorías se ven en la tele.
//  Se publica en datos/categorias.json; la app lo lee al abrir Películas o Series.
//  (Usa funciones de app.js: github, shasRemotos, token, aBase64, notificar, crearBoton…)
// =====================================================================

const RUTA_CATEGORIAS = "datos/categorias.json";
const CLAVE_CATEGORIAS = "emitv-categorias-vod";
const CLAVE_SHA_CATEGORIAS = "emitv-sha-categorias";
const CLAVE_PENDIENTE_CATEGORIAS = "emitv-pendiente-categorias";

// Igual que en la app: estas se ocultan solas al aparecer
const ADULTOS = /(xxx|adult|porn|\+ ?18|18 ?\+)/i;

// { peliculas: [{ id, original, nombre, oculta }], series: [...] }  (en el orden de la tele)
let categoriasVod = { peliculas: [], series: [] };
let tipoVod = "peliculas";

function guardarCategoriasLocal() {
  localStorage.setItem(CLAVE_CATEGORIAS, JSON.stringify(categoriasVod));
}

function cargarCategoriasLocal() {
  try {
    const texto = localStorage.getItem(CLAVE_CATEGORIAS);
    if (texto) categoriasVod = { peliculas: [], series: [], ...JSON.parse(texto) };
  } catch (e) {
    console.warn("No se pudieron leer las categorías guardadas:", e);
  }
}

function marcarPendienteCategorias(hay) {
  localStorage.setItem(CLAVE_PENDIENTE_CATEGORIAS, hay ? "1" : "");
  document.getElementById("pendiente-categorias").hidden = !hay;
}

function hayPendienteCategorias() {
  return localStorage.getItem(CLAVE_PENDIENTE_CATEGORIAS) === "1";
}

function cambioCategorias() {
  guardarCategoriasLocal();
  marcarPendienteCategorias(true);
  mostrarCategoriasVod();
}

// ---------- Cargar el archivo del proveedor ----------
// Mezcla lo nuevo con lo que ya tenías: se respetan tu orden, tus nombres y lo oculto.
// Las categorías nuevas van al final; las que el proveedor ya no tiene, se van.
function mezclarCategorias(actuales, delProveedor) {
  const porId = new Map(delProveedor.map(c => [String(c.category_id), c]));
  const quedan = actuales
    .filter(c => porId.has(c.id))
    .map(c => ({ ...c, original: porId.get(c.id).category_name }));
  const conocidas = new Set(quedan.map(c => c.id));
  const nuevas = delProveedor
    .filter(c => !conocidas.has(String(c.category_id)))
    .map(c => ({
      id: String(c.category_id),
      original: c.category_name,
      nombre: "",
      oculta: ADULTOS.test(c.category_name),
    }));
  return { lista: [...quedan, ...nuevas], nuevas: nuevas.length, salieron: actuales.length - quedan.length };
}

async function cargarArchivoCategorias(tipo, input) {
  try {
    const datos = await leerJson(input);
    if (!datos) return;
    if (!Array.isArray(datos) || !datos.every(c => c.category_id !== undefined && c.category_name !== undefined)) {
      throw new Error("no parece un archivo de categorías (tiene que ser una lista con category_id y category_name)");
    }
    const { lista, nuevas, salieron } = mezclarCategorias(categoriasVod[tipo], datos);
    categoriasVod[tipo] = lista;
    tipoVod = tipo;
    cambioCategorias();
    notificar(`${tipo === "peliculas" ? "Películas" : "Series"}: ${lista.length} categorías` +
      ` (${nuevas} nuevas${salieron ? `, ${salieron} ya no están` : ""}) ✓`);
  } catch (e) {
    alert("No se pudo leer el archivo: " + e.message);
  } finally {
    input.value = "";   // para poder volver a cargar el mismo archivo
  }
}

// ---------- Ordenar, renombrar, ocultar ----------
function moverCategoria(desde, hasta) {
  const lista = categoriasVod[tipoVod];
  hasta = Math.max(0, Math.min(lista.length - 1, hasta));
  if (desde === hasta) return;
  const [cat] = lista.splice(desde, 1);
  lista.splice(hasta, 0, cat);
  cambioCategorias();
  notificar(`${cat.nombre || cat.original} ahora es la ${hasta + 1}`);
  const fila = document.querySelector(`#lista-categorias-vod > li:nth-child(${hasta + 1})`);
  if (fila) {
    fila.scrollIntoView({ block: "center", behavior: "smooth" });
    fila.classList.add("recien-movido");
    setTimeout(() => fila.classList.remove("recien-movido"), 1500);
  }
}

function mostrarCategoriasVod() {
  for (const tipo of ["peliculas", "series"]) {
    const boton = document.getElementById(`pestana-cat-${tipo}`);
    const visibles = categoriasVod[tipo].filter(c => !c.oculta).length;
    boton.textContent = `${tipo === "peliculas" ? "Películas" : "Series"} (${visibles}/${categoriasVod[tipo].length})`;
    boton.classList.toggle("activa", tipo === tipoVod);
  }

  const ul = document.getElementById("lista-categorias-vod");
  ul.innerHTML = "";
  const lista = categoriasVod[tipoVod];

  if (lista.length === 0) {
    const li = document.createElement("li");
    li.className = "vacia";
    li.textContent = "Todavía no hay categorías. Cargalas desde “Cargar categorías del proveedor”, arriba.";
    ul.appendChild(li);
    return;
  }

  lista.forEach((cat, i) => {
    const li = document.createElement("li");
    li.classList.toggle("oculta", cat.oculta);

    const manija = document.createElement("span");
    manija.className = "manija";
    manija.textContent = "⠿";
    manija.title = "Arrastrar para mover";
    manija.draggable = true;
    manija.addEventListener("dragstart", (evento) => {
      evento.dataTransfer.setData("text/plain", String(i));
      evento.dataTransfer.setDragImage(li, 20, 20);
      li.classList.add("arrastrando");
    });
    manija.addEventListener("dragend", () => li.classList.remove("arrastrando"));
    li.addEventListener("dragover", (evento) => { evento.preventDefault(); li.classList.add("destino"); });
    li.addEventListener("dragleave", () => li.classList.remove("destino"));
    li.addEventListener("drop", (evento) => {
      evento.preventDefault();
      li.classList.remove("destino");
      const desde = parseInt(evento.dataTransfer.getData("text/plain"), 10);
      if (Number.isInteger(desde)) moverCategoria(desde, i);
    });

    const numero = document.createElement("input");
    numero.type = "number";
    numero.className = "numero";
    numero.min = 1;
    numero.max = lista.length;
    numero.value = i + 1;
    numero.title = "Escribí otro número para moverla a esa posición";
    numero.addEventListener("change", () => {
      const nuevo = parseInt(numero.value, 10);
      if (Number.isInteger(nuevo)) moverCategoria(i, nuevo - 1);
      else numero.value = i + 1;
    });

    // Nombre: vacío = se usa el del proveedor (que se ve gris, de fondo)
    const textos = document.createElement("div");
    textos.className = "textos";
    const campo = document.createElement("input");
    campo.className = "nombre";
    campo.value = cat.nombre;
    campo.placeholder = cat.original;
    campo.title = "Escribí otro nombre (vacío = el del proveedor)";
    campo.addEventListener("change", () => {
      cat.nombre = campo.value.trim();
      cambioCategorias();
    });
    const original = document.createElement("small");
    original.textContent = cat.nombre ? `Proveedor: ${cat.original}` : "";
    textos.append(campo, original);

    const ver = crearBoton(cat.oculta ? "🚫 Oculta" : "👁 Se ve", () => {
      cat.oculta = !cat.oculta;
      cambioCategorias();
    });
    ver.className = cat.oculta ? "boton-oculta" : "boton-visible";
    ver.title = "Mostrar u ocultar en la tele";

    const acciones = document.createElement("div");
    acciones.className = "acciones";
    acciones.append(
      ver,
      crearBoton("↑", () => moverCategoria(i, i - 1), i === 0),
      crearBoton("↓", () => moverCategoria(i, i + 1), i === lista.length - 1),
    );

    li.append(manija, numero, textos, acciones);
    ul.appendChild(li);
  });
}

// ---------- GitHub ----------
function armarCategoriasParaPublicar() {
  const limpiarLista = lista => lista.map(c => ({
    id: c.id,
    ...(c.nombre ? { nombre: c.nombre } : {}),
    original: c.original,
    ...(c.oculta ? { oculta: true } : {}),
  }));
  return {
    version: 1,
    actualizado: new Date().toISOString(),
    peliculas: limpiarLista(categoriasVod.peliculas),
    series: limpiarLista(categoriasVod.series),
  };
}

async function publicarCategorias() {
  if (!token()) {
    alert("Primero guardá tu token de GitHub (en Ajustes).");
    return;
  }
  if (categoriasVod.peliculas.length === 0 && categoriasVod.series.length === 0) {
    alert("Primero cargá las categorías del proveedor.");
    return;
  }
  notificar("Publicando categorías…");
  try {
    const shas = await shasRemotos();
    const remoto = shas[RUTA_CATEGORIAS];
    const mio = localStorage.getItem(CLAVE_SHA_CATEGORIAS);
    if (remoto && mio && remoto !== mio &&
        !confirm("Las categorías en GitHub cambiaron desde otro lado. ¿Reemplazarlas con las tuyas?")) return;
    const cuerpo = {
      message: "Categorías de películas y series actualizadas",
      content: aBase64(JSON.stringify(armarCategoriasParaPublicar(), null, 1)),
    };
    if (remoto) cuerpo.sha = remoto;
    const resultado = await github(RUTA_CATEGORIAS, { method: "PUT", body: JSON.stringify(cuerpo) });
    localStorage.setItem(CLAVE_SHA_CATEGORIAS, resultado.content.sha);
    marcarPendienteCategorias(false);
    notificar("Categorías publicadas ✓ (las TVs las toman al abrir Películas o Series)");
  } catch (e) {
    notificar("No se pudieron publicar las categorías: " + e.message);
  }
}

async function traerCategorias(sha) {
  const texto = await github(RUTA_CATEGORIAS, {}, true);
  const datos = JSON.parse(texto);
  const leer = lista => (lista ?? []).map(c => ({
    id: String(c.id),
    original: c.original ?? c.nombre ?? "",
    nombre: c.nombre && c.nombre !== c.original ? c.nombre : "",
    oculta: !!c.oculta,
  }));
  categoriasVod = { peliculas: leer(datos.peliculas), series: leer(datos.series) };
  guardarCategoriasLocal();
  if (sha) localStorage.setItem(CLAVE_SHA_CATEGORIAS, sha);
  marcarPendienteCategorias(false);
  mostrarCategoriasVod();
}

// Al abrir la página: si en GitHub hay una versión distinta (y no tenés cambios sin publicar), traerla.
async function sincronizarCategorias() {
  try {
    const shas = await shasRemotos();
    const remoto = shas[RUTA_CATEGORIAS];
    if (!remoto || remoto === localStorage.getItem(CLAVE_SHA_CATEGORIAS)) return;
    if (hayPendienteCategorias()) {
      notificar("⚠ Tenés cambios de categorías sin publicar y en GitHub también cambiaron.");
      return;
    }
    await traerCategorias(remoto);
  } catch (e) {
    console.warn("No se pudieron sincronizar las categorías:", e);
  }
}

// ---------- Botones ----------
for (const tipo of ["peliculas", "series"]) {
  document.getElementById(`pestana-cat-${tipo}`).addEventListener("click", () => {
    tipoVod = tipo;
    mostrarCategoriasVod();
  });
  const input = document.getElementById(`archivo-cat-${tipo}`);
  input.addEventListener("change", () => cargarArchivoCategorias(tipo, input));
}
document.getElementById("boton-publicar-categorias").addEventListener("click", publicarCategorias);

// ---------- Al abrir la página ----------
cargarCategoriasLocal();
marcarPendienteCategorias(hayPendienteCategorias());
mostrarCategoriasVod();
sincronizarCategorias();
