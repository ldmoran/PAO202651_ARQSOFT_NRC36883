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
    raiz.replaceChildren();
    window.EurekaMashup.montar(raiz, seccion, { api: api, base: "mashup/", sesionTermino: function () { window.location.href = "/"; } });
  }
};
