// Arranca la seccion del mashup que pide la pagina (data-seccion) y le da la funcion api() que habla con /mashup/* del cliente web.
(function () {
  "use strict";
  const raiz = document.getElementById("mashup");
  const base = raiz.dataset.base;

  async function api(ruta, opciones) {
    try {
      const r = await fetch(base + ruta, opciones);
      const datos = await r.json().catch(() => ({}));
      return { estado: r.status, datos };
    } catch (e) {
      return { estado: 0, datos: { mensaje: "No se pudo conectar con el servidor" } };
    }
  }

  EurekaMashup.montar(raiz, raiz.dataset.seccion, { api, base, sesionTermino: () => { location.href = raiz.dataset.inicio; } });
})();
