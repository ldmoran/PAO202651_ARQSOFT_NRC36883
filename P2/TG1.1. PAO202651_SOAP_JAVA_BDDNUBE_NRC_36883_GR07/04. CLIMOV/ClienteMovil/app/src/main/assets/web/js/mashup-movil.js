// Arranca la seccion del mashup que pide la pantalla (?seccion=conversion|pago|agencias). Las llamadas pasan por el puente nativo
// EurekaNative, que las convierte en operaciones SOAP del servidor; el QR llega como base64 y se muestra como data URL.
(function () {
  "use strict";
  const pendientes = {};
  let contador = 0;
  window.__eurekaResp = function (id, estado, texto) {
    const f = pendientes[id];
    delete pendientes[id];
    let datos = null;
    try { datos = JSON.parse(texto); } catch (e) { datos = null; }
    if (f) f({ estado: estado, datos: datos || { mensaje: "Respuesta no válida del servidor" } });
  };

  function api(ruta, op) {
    const o = op || {};
    return new Promise((resolve) => {
      const id = String(++contador);
      pendientes[id] = resolve;
      window.EurekaNative.llamar(id, o.method || "GET", ruta, o.body || "");
    });
  }

  async function imagenQr(token) {
    const r = await api("qr/" + token + "/png");
    return r.estado === 200 && r.datos && r.datos.png ? "data:image/png;base64," + r.datos.png : "";
  }

  const raiz = document.getElementById("mashup");
  const seccion = new URLSearchParams(location.search).get("seccion") || "pago";
  const titulos = { conversion: "Conversión de moneda", pago: "Pago con QR", agencias: "Agencias" };
  document.getElementById("subtitulo").textContent = titulos[seccion] || "";
  document.getElementById("volver").addEventListener("click", () => window.EurekaNative.cerrar());
  EurekaMashup.montar(raiz, seccion, { api: api, imagenQr: imagenQr, base: "", sesionTermino: () => window.EurekaNative.cerrar() });
})();
