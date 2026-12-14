// Une el mashup (js/mashup.js) con la sesion de Blazor: cada llamada pasa por el circuito del usuario (ref .NET), asi el
// navegador nunca habla con el servidor REST ni sin haber iniciado sesion.
window.ebMashup = {
  montar: function (raiz, seccion, puente) {
    const api = async function (ruta, op) {
      const o = op || {};
      const r = await puente.invokeMethodAsync("Llamar", o.method || "GET", ruta, o.body || null);
      let datos = null;
      try { datos = r.cuerpo ? JSON.parse(r.cuerpo) : null; } catch (e) { datos = null; }
      return { estado: r.estado, datos: datos || { mensaje: "Respuesta no válida del servidor" } };
    };
    const imagenQr = async function (token) {
      const r = await puente.invokeMethodAsync("Llamar", "GET", "qr/" + token + "/png", null);
      return r.estado === 200 && r.cuerpo ? "data:image/png;base64," + r.cuerpo : "";
    };
    raiz.replaceChildren();
    window.EurekaMashup.montar(raiz, seccion, { api: api, imagenQr: imagenQr, base: "mashup/", sesionTermino: function () { window.location.href = "/"; } });
  }
};
