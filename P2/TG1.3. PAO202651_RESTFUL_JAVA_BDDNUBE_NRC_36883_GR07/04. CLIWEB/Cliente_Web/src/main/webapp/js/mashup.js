/*
 * Mashup de EurekaBank para el cliente web: conversion de moneda (Frankfurter), pago con QR y agencias en mapa (OpenStreetMap + OSRM).
 * Es independiente del resto de la pagina: recibe un contenedor y una funcion api(ruta, opciones) -> {estado, datos}.
 * Rutas que usa (todas relativas al servidor de EurekaBank): cuentas, conversion, conversion/monedas, agencias, establecimientos,
 * qr/{token}, qr/{token}/png, pagos-qr (POST y GET).  Todo el texto del servidor se escribe con textContent (nunca como HTML).
 */
(function () {
  "use strict";

  const OSRM = "https://router.project-osrm.org";
  const FORMATO_QR = /^EUREKABANK\|PAY\|[0-9a-fA-F-]{36}$/;

  // ------------------------------------------------------------------ utilidades
  function h(etiqueta, atributos) {
    const e = document.createElement(etiqueta);
    const a = atributos || {};
    for (const k of Object.keys(a)) {
      if (k === "clase") e.className = a[k];
      else if (k === "texto") e.textContent = a[k];
      else if (k.startsWith("on")) e.addEventListener(k.slice(2), a[k]);
      else if (a[k] !== false && a[k] != null) e.setAttribute(k, a[k] === true ? "" : a[k]);
    }
    for (let i = 2; i < arguments.length; i++) {
      const c = arguments[i];
      if (c != null && c !== false) e.append(c.nodeType ? c : document.createTextNode(String(c)));
    }
    return e;
  }

  function dinero(v) {
    return Number(v).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  /** Moneda ISO a partir de la descripcion de la cuenta (Soles, Dolares). */
  function isoDe(descripcion) {
    const d = String(descripcion || "").toLowerCase();
    if (d.indexOf("sol") === 0) return "PEN";
    if (d.indexOf("d") === 0 && d.indexOf("lar") > 0) return "USD";
    return null;
  }

  function aviso(clase, texto) {
    return h("div", { clase: "mk-aviso " + clase, role: clase === "mk-error" ? "alert" : "status", texto });
  }

  function claveNueva() {
    if (window.crypto && crypto.randomUUID) return "pago-" + crypto.randomUUID();
    return "pago-" + Date.now().toString(36) + Math.random().toString(36).slice(2, 10);
  }

  async function cargarCuentas(ctx) {
    const r = await ctx.api("cuentas");
    if (r.estado === 401 && ctx.sesionTermino) ctx.sesionTermino();
    return r.estado === 200 ? r.datos : [];
  }

  // ------------------------------------------------------------------ conversion
  async function vistaConversion(raiz, ctx) {
    raiz.append(h("h2", { texto: "Conversión de moneda" }));
    const [cuentas, monedas] = await Promise.all([cargarCuentas(ctx), ctx.api("conversion/monedas")]);
    const lista = monedas.estado === 200 ? monedas.datos : [{ codigo: "USD", nombre: "Dólar estadounidense" }, { codigo: "PEN", nombre: "Sol peruano" }];

    const selCuenta = h("select", { id: "mk-cv-cuenta" }, h("option", { value: "", texto: "Escribir un monto" }));
    for (const c of cuentas) selCuenta.append(h("option", { value: c.codigo, texto: c.codigo + " — " + c.nombreCliente + " (" + c.moneda + " " + dinero(c.saldo) + ")" }));
    const opcionesMoneda = (def) => lista.map((m) => h("option", { value: m.codigo, texto: m.codigo + " — " + m.nombre, selected: m.codigo === def }));
    const de = h("select", { id: "mk-cv-de" }, ...opcionesMoneda("USD"));
    const a = h("select", { id: "mk-cv-a" }, ...opcionesMoneda("PEN"));
    const monto = h("input", { id: "mk-cv-monto", inputmode: "decimal", placeholder: "0.00", value: "100" });
    const salida = h("div", { "aria-live": "polite" });
    const boton = h("button", { type: "submit", clase: "mk-principal", texto: "Convertir" });

    selCuenta.addEventListener("change", () => {
      const c = cuentas.find((x) => x.codigo === selCuenta.value);
      if (!c) return;
      const iso = isoDe(c.moneda);
      if (iso) de.value = iso;
      monto.value = String(c.saldo);
    });

    async function convertir(ev) {
      ev.preventDefault();
      salida.replaceChildren();
      const valor = parseFloat(String(monto.value).replace(",", "."));
      if (!(valor > 0)) { salida.append(aviso("mk-error", "Escriba un monto mayor a 0.")); return; }
      boton.disabled = true;
      const r = await ctx.api("conversion?de=" + encodeURIComponent(de.value) + "&a=" + encodeURIComponent(a.value) + "&monto=" + encodeURIComponent(valor));
      boton.disabled = false;
      if (r.estado === 401 && ctx.sesionTermino) { ctx.sesionTermino(); return; }
      if (r.estado !== 200) { salida.append(aviso("mk-error", r.datos.mensaje || "No se pudo convertir.")); return; }
      const c = r.datos;
      salida.append(h("div", { clase: "mk-resultado" },
        h("div", { clase: "mk-grande", texto: dinero(c.monto) + " " + c.de + " = " + dinero(c.resultado) + " " + c.a }),
        h("small", { texto: "1 " + c.de + " = " + c.tasa + " " + c.a + (c.fecha ? " · tasa del " + c.fecha : "") + " · fuente: Frankfurter" })));
      if (c.obsoleta) salida.append(aviso("mk-info", "El servicio de tipos de cambio no respondió; se muestra la última tasa guardada (menos de 24 horas)."));
      await equivalentes(c.a);
    }

    /** Saldo de cada cuenta expresado en la moneda elegida. */
    async function equivalentes(destino) {
      if (!cuentas.length) return;
      const tasas = {};
      for (const iso of new Set(cuentas.map((c) => isoDe(c.moneda)).filter(Boolean))) {
        const r = await ctx.api("conversion?de=" + iso + "&a=" + destino + "&monto=1");
        if (r.estado === 200) tasas[iso] = Number(r.datos.tasa);
      }
      const cuerpo = h("tbody");
      for (const c of cuentas) {
        const t = tasas[isoDe(c.moneda)];
        cuerpo.append(h("tr", null, h("td", { texto: c.codigo }), h("td", { texto: c.nombreCliente }),
          h("td", { clase: "mk-der", texto: c.moneda + " " + dinero(c.saldo) }),
          h("td", { clase: "mk-der", texto: t ? dinero(c.saldo * t) + " " + destino : "—" })));
      }
      salida.append(h("h3", { texto: "Saldos en " + destino }), h("div", { clase: "mk-tabla-caja" },
        h("table", { clase: "mk-tabla" }, h("thead", null, h("tr", null, h("th", { texto: "Cuenta" }), h("th", { texto: "Titular" }),
          h("th", { clase: "mk-der", texto: "Saldo" }), h("th", { clase: "mk-der", texto: "Equivale a" }))), cuerpo)));
    }

    const f = h("form", { clase: "mk-form", onsubmit: convertir },
      h("label", { for: "mk-cv-cuenta", texto: "Tomar el saldo de una cuenta (opcional)" }), selCuenta,
      h("label", { for: "mk-cv-monto", texto: "Monto" }), monto,
      h("div", { clase: "mk-fila" },
        h("div", null, h("label", { for: "mk-cv-de", texto: "De" }), de),
        h("div", null, h("label", { for: "mk-cv-a", texto: "A" }), a)),
      boton);
    raiz.append(h("div", { clase: "mk-doble" }, f, salida));
  }

  // ------------------------------------------------------------------ pago con QR
  async function vistaPago(raiz, ctx) {
    raiz.append(h("h2", { texto: "Pagar con QR" }));
    const cuentas = await cargarCuentas(ctx);
    const comercios = await ctx.api("establecimientos");
    let lector = null;
    let camaraActiva = false;
    let clave = claveNueva();
    let establecimiento = null;

    const mensaje = h("div", { id: "mk-qr-estado", "aria-live": "polite" });
    const zonaPago = h("div");
    const zonaHistorial = h("div");
    const visor = h("div", { id: "mk-lector", hidden: true });
    const visorArchivo = h("div", { id: "mk-lector-archivo", hidden: true });
    const vacio = h("p", { clase: "mk-suave", texto: "Aún no se ha leído ningún código." });

    function dec(texto, error) { mensaje.replaceChildren(texto ? aviso(error ? "mk-error" : "mk-info", texto) : ""); }

    async function detener() {
      if (lector && camaraActiva) {
        camaraActiva = false;
        try { await lector.stop(); lector.clear(); } catch (e) { /* ya estaba detenida */ }
      }
      visor.hidden = true;
      btnDetener.hidden = true;
      btnCamara.hidden = false;
    }

    async function identificar(texto) {
      const contenido = String(texto || "").trim();
      if (!FORMATO_QR.test(contenido)) { dec("Ese código no es de EurekaBank. Pruebe con el QR del comercio.", true); return; }
      await detener();
      const token = contenido.split("|")[2].toLowerCase();
      const r = await ctx.api("qr/" + token);
      if (r.estado === 401 && ctx.sesionTermino) { ctx.sesionTermino(); return; }
      if (r.estado !== 200) { dec(r.datos.mensaje || "No se pudo leer el código.", true); return; }
      establecimiento = r.datos;
      clave = claveNueva();
      dec("Código leído: " + establecimiento.nombre + ".", false);
      pintarPago();
    }

    const btnCamara = h("button", { type: "button", clase: "mk-sec", texto: "Escanear con la cámara", onclick: async () => {
      if (typeof Html5Qrcode === "undefined") { dec("No se pudo cargar el lector de códigos. Elija un comercio de la lista.", true); return; }
      if (!window.isSecureContext) { dec("El navegador solo permite la cámara con HTTPS o en localhost. Suba una foto del QR o elija un comercio de la lista.", true); return; }
      visor.hidden = false;
      lector = lector || new Html5Qrcode("mk-lector");
      dec("Apunte la cámara al código QR…", false);
      try {
        await lector.start({ facingMode: "environment" }, { fps: 10, qrbox: { width: 240, height: 240 } }, (t) => identificar(t), () => { });
        camaraActiva = true; btnCamara.hidden = true; btnDetener.hidden = false;
      } catch (e) {
        visor.hidden = true;
        dec(/Permission|NotAllowed/i.test(String(e)) ? "No se dio permiso para usar la cámara. Suba una foto del código." : "No se pudo abrir la cámara. Suba una foto del código.", true);
      }
    } });
    const btnDetener = h("button", { type: "button", clase: "mk-sec", hidden: true, texto: "Detener cámara", onclick: () => detener() });
    const archivo = h("input", { type: "file", accept: "image/*", id: "mk-archivo", clase: "mk-oculto" });
    archivo.addEventListener("change", async () => {
      const f = archivo.files && archivo.files[0];
      if (!f) return;
      if (typeof Html5Qrcode === "undefined") { dec("No se pudo cargar el lector de códigos.", true); return; }
      dec("Leyendo la imagen…", false);
      try {
        const texto = await new Html5Qrcode("mk-lector-archivo").scanFile(f, false);
        await identificar(texto);
      } catch (e) { dec("No se encontró un código QR legible en la imagen.", true); }
      archivo.value = "";
    });
    const btnArchivo = h("label", { for: "mk-archivo", clase: "mk-sec mk-boton-etiqueta", texto: "Subir una foto del QR" });

    // El QR llega por URL (clientes con servidor web propio) o, si el cliente define ctx.imagenQr, como data URL (apps Blazor y moviles).
    function imagenQr(e) {
      const img = h("img", { alt: "Código QR de " + e.nombre, width: 140, height: 140, loading: "lazy" });
      if (ctx.imagenQr) ctx.imagenQr(e.token).then((u) => { if (u) img.src = u; });
      else img.src = ctx.base + "qr/" + e.token + "/png";
      return img;
    }

    // Comercios de demostracion: el empleado puede mostrar o imprimir su QR y usarlo.
    const tarjetas = h("div", { clase: "mk-comercios" });
    if (comercios.estado === 200) {
      for (const e of comercios.datos) {
        tarjetas.append(h("article", { clase: "mk-comercio" },
          imagenQr(e),
          h("div", null, h("strong", { texto: e.nombre }), h("small", { texto: "Cobra en " + e.moneda + " · cuenta " + e.cuenta }),
            h("button", { type: "button", clase: "mk-sec", texto: "Usar este QR", onclick: () => identificar("EUREKABANK|PAY|" + e.token) }))));
      }
    }

    // ---- formulario de pago
    function pintarPago() {
      zonaPago.replaceChildren();
      vacio.hidden = !!establecimiento;
      if (!establecimiento) return;
      const e = establecimiento;
      const posibles = cuentas.filter((c) => c.codigo !== e.cuenta);
      const selOrigen = h("select", { id: "mk-origen" });
      for (const c of posibles) selOrigen.append(h("option", { value: c.codigo, texto: c.codigo + " — " + c.nombreCliente + " (" + c.moneda + " " + dinero(c.saldo) + ")" }));
      const monto = h("input", { id: "mk-monto", inputmode: "decimal", placeholder: "0.00" });
      const equivale = h("div", { clase: "mk-equivale", "aria-live": "polite" });
      const resumen = h("div");
      const boton = h("button", { type: "submit", clase: "mk-principal", texto: "Revisar pago" });
      let temporizador = 0;

      async function calcular() {
        equivale.textContent = "";
        const valor = parseFloat(String(monto.value).replace(",", "."));
        const c = posibles.find((x) => x.codigo === selOrigen.value);
        const iso = c ? isoDe(c.moneda) : null;
        if (!(valor > 0) || !iso) return;
        if (iso === e.moneda) { equivale.textContent = "Se debitan " + dinero(valor) + " " + iso + " de su cuenta."; return; }
        const r = await ctx.api("conversion?de=" + e.moneda + "&a=" + iso + "&monto=" + encodeURIComponent(valor));
        if (r.estado === 200) equivale.textContent = "Aproximadamente " + dinero(r.datos.resultado) + " " + iso + " se debitarán de su cuenta (tasa del momento del pago).";
      }
      const diferir = () => { clearTimeout(temporizador); temporizador = setTimeout(calcular, 400); };
      monto.addEventListener("input", diferir);
      selOrigen.addEventListener("change", () => { diferir(); cargarHistorial(selOrigen.value); });

      const form = h("form", { clase: "mk-form", onsubmit: (ev) => {
        ev.preventDefault();
        resumen.replaceChildren();
        const valor = parseFloat(String(monto.value).replace(",", "."));
        if (!(valor > 0)) { resumen.append(aviso("mk-error", "Escriba un monto mayor a 0 (por ejemplo 12.50).")); return; }
        const c = posibles.find((x) => x.codigo === selOrigen.value);
        if (!c) { resumen.append(aviso("mk-error", "Elija la cuenta con la que paga.")); return; }
        resumen.append(h("div", { clase: "mk-confirmar" },
          h("p", null, "Va a pagar ", h("strong", { texto: dinero(valor) + " " + e.moneda }), " a ", h("strong", { texto: e.nombre }), " desde la cuenta ", h("strong", { texto: c.codigo }), "."),
          h("div", { clase: "mk-fila" },
            h("button", { type: "button", clase: "mk-principal", texto: "Confirmar y pagar", onclick: (x) => pagar(x.currentTarget, c.codigo, valor, resumen) }),
            h("button", { type: "button", clase: "mk-sec", texto: "Cancelar", onclick: () => resumen.replaceChildren() }))));
      } },
        h("label", { for: "mk-origen", texto: "Pagar desde la cuenta" }), selOrigen,
        h("label", { for: "mk-monto", texto: "Monto a pagar en " + e.moneda }), monto, equivale, boton);

      zonaPago.append(h("section", { clase: "mk-pago" },
        h("div", { clase: "mk-datos-comercio" }, h("small", { texto: "Comercio" }), h("h3", { texto: e.nombre }), h("small", { texto: "Cuenta " + e.cuenta + " · cobra en " + e.moneda })),
        form, resumen));
      if (posibles.length) cargarHistorial(posibles[0].codigo);
    }

    async function pagar(boton, origen, valor, resumen) {
      boton.disabled = true;
      // La misma clave se reutiliza si hay que reintentar (red caida): el servidor no cobra dos veces.
      const r = await ctx.api("pagos-qr", { method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token: establecimiento.token, cuentaOrigen: origen, monto: valor, claveIdempotencia: clave }) });
      boton.disabled = false;
      if (r.estado === 401 && ctx.sesionTermino) { ctx.sesionTermino(); return; }
      resumen.replaceChildren();
      if (r.estado === 200 && r.datos.pago) {
        const p = r.datos.pago;
        clave = claveNueva();
        resumen.append(aviso("mk-exito", r.datos.mensaje), h("div", { clase: "mk-comprobante" },
          h("h4", { texto: "Comprobante n.º " + p.id }),
          fila("Comercio", p.establecimiento), fila("Pagado", dinero(p.importeDestino) + " " + p.monedaDestino),
          fila("Debitado", dinero(p.importeOrigen) + " " + p.monedaOrigen + " (cuenta " + p.cuentaOrigen + ")"),
          p.monedaOrigen !== p.monedaDestino ? fila("Tasa", "1 " + p.monedaOrigen + " = " + p.tasa + " " + p.monedaDestino) : null,
          fila("Fecha", String(p.fecha).replace("T", " "))));
        cuentas.splice(0, cuentas.length, ...(await cargarCuentas(ctx)));
        cargarHistorial(origen);
      } else if (r.estado === 0 || r.estado >= 500) {
        resumen.append(aviso("mk-error", (r.datos.mensaje || "No se pudo completar el pago.") + " Puede reintentar: si el pago ya se registró no se cobra de nuevo."));
      } else {
        resumen.append(aviso("mk-error", r.datos.mensaje || "No se pudo completar el pago."));
      }
    }

    function fila(k, v) { return h("div", { clase: "mk-linea" }, h("span", { texto: k }), h("strong", { texto: v })); }

    async function cargarHistorial(cuenta) {
      const r = await ctx.api("pagos-qr?cuenta=" + encodeURIComponent(cuenta));
      zonaHistorial.replaceChildren();
      if (r.estado !== 200) return;
      const cuerpo = h("tbody");
      for (const p of r.datos) {
        cuerpo.append(h("tr", null, h("td", { texto: p.id }), h("td", { texto: String(p.fecha).replace("T", " ") }), h("td", { texto: p.establecimiento }),
          h("td", { clase: "mk-der", texto: dinero(p.importeDestino) + " " + p.monedaDestino }),
          h("td", { clase: "mk-der", texto: dinero(p.importeOrigen) + " " + p.monedaOrigen })));
      }
      zonaHistorial.append(h("h3", { texto: "Pagos con QR de la cuenta " + cuenta }),
        r.datos.length ? h("div", { clase: "mk-tabla-caja" }, h("table", { clase: "mk-tabla" }, h("thead", null, h("tr", null,
          h("th", { texto: "N.º" }), h("th", { texto: "Fecha" }), h("th", { texto: "Comercio" }), h("th", { clase: "mk-der", texto: "Cobrado" }), h("th", { clase: "mk-der", texto: "Debitado" }))), cuerpo))
          : h("p", { clase: "mk-suave", texto: "Esta cuenta todavía no tiene pagos con QR." }));
    }

    raiz.append(
      h("section", { clase: "mk-bloque" },
        h("h3", { texto: "1. Lea el código QR del comercio" }),
        h("div", { clase: "mk-fila" }, btnCamara, btnDetener, btnArchivo, archivo),
        visor, visorArchivo, mensaje),
      comercios.estado === 200 && comercios.datos.length
        ? h("section", { clase: "mk-bloque" }, h("h3", { texto: "O elija un comercio de demostración" }), tarjetas) : null,
      h("section", { clase: "mk-bloque" }, h("h3", { texto: "2. Pague" }), vacio, zonaPago),
      zonaHistorial);
    raiz._limpiar = () => { detener(); };
  }

  // ------------------------------------------------------------------ agencias y rutas
  async function vistaAgencias(raiz, ctx) {
    raiz.append(h("h2", { texto: "Agencias" }));
    if (typeof L === "undefined") { raiz.append(aviso("mk-error", "No se pudo cargar el mapa.")); return; }
    const r = await ctx.api("agencias");
    if (r.estado === 401 && ctx.sesionTermino) { ctx.sesionTermino(); return; }
    if (r.estado !== 200) { raiz.append(aviso("mk-error", r.datos.mensaje || "No se pudieron cargar las agencias.")); return; }
    const agencias = r.datos.filter((a) => isFinite(a.latitud) && isFinite(a.longitud));

    const buscar = h("input", { type: "search", placeholder: "Buscar agencia o ciudad", "aria-label": "Buscar agencia" });
    const lista = h("ul", { clase: "mk-lista" });
    const estadoUbic = h("p", { clase: "mk-suave", "aria-live": "polite", texto: "Indique dónde está para ver cómo llegar." });
    const criterio = h("select", { "aria-label": "Criterio de ruta" },
      h("option", { value: "rapida", texto: "Ruta más rápida" }), h("option", { value: "corta", texto: "Ruta más corta" }),
      h("option", { value: "equilibrada", texto: "Ruta equilibrada" }), h("option", { value: "manual", texto: "Elegir yo" }));
    const rutasEl = h("div", { "aria-live": "polite" });
    const mapaEl = h("div", { clase: "mk-mapa", role: "region", "aria-label": "Mapa de agencias" });
    const btnUbic = h("button", { type: "button", clase: "mk-sec", texto: "Usar mi ubicación" });
    const btnElegir = h("button", { type: "button", clase: "mk-sec", texto: "Marcar en el mapa", "aria-pressed": "false" });

    raiz.append(h("div", { clase: "mk-agencias" },
      h("div", { clase: "mk-lado" }, buscar, h("div", { clase: "mk-fila" }, btnUbic, btnElegir), estadoUbic, criterio, lista, rutasEl),
      mapaEl));

    const mapa = L.map(mapaEl).setView([-0.1807, -78.4678], 11);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19,
      attribution: '&copy; colaboradores de <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>' }).addTo(mapa);
    setTimeout(() => mapa.invalidateSize(), 150);
    raiz._limpiar = () => mapa.remove();

    const pin = (clase) => L.divIcon({ className: "", html: '<div class="mk-pin ' + (clase || "") + '"></div>', iconSize: [26, 26], iconAnchor: [13, 26], popupAnchor: [0, -24] });
    const marcadores = {};
    const capaRutas = L.layerGroup().addTo(mapa);
    let origen = null, marcadorOrigen = null, eligiendo = false, seleccionada = null, rutas = [], elegida = 0, pedido = 0;

    const km = (m) => (m / 1000).toLocaleString("es-EC", { minimumFractionDigits: 1, maximumFractionDigits: 1 }) + " km";
    const tiempo = (s) => { const min = Math.round(s / 60); return min < 60 ? Math.max(1, min) + " min" : Math.floor(min / 60) + " h " + (min % 60) + " min"; };
    function recta(a, b) {
      const R = 6371000, q = Math.PI / 180, dLat = (b.lat - a.lat) * q, dLng = (b.lng - a.lng) * q;
      const x = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * q) * Math.cos(b.lat * q) * Math.sin(dLng / 2) ** 2;
      return 2 * R * Math.asin(Math.sqrt(x));
    }
    const detalle = (a) => { const d = h("div"); d.append(h("strong", { texto: a.nombre }), h("br"), a.direccion + (a.ciudad ? ", " + a.ciudad : ""),
      a.horario ? h("br") : null, a.horario ? "Horario: " + a.horario : null, a.telefono ? h("br") : null, a.telefono ? "Tel. " + a.telefono : null); return d; };

    for (const a of agencias) {
      const mk = L.marker([a.latitud, a.longitud], { icon: pin(), title: a.nombre, alt: a.nombre }).addTo(mapa);
      mk.bindPopup(detalle(a));
      mk.on("click", () => elegirAgencia(a, false));
      marcadores[a.codigo] = mk;
    }
    if (agencias.length) mapa.fitBounds(L.latLngBounds(agencias.map((a) => [a.latitud, a.longitud])).pad(0.15));

    function pintarLista() {
      const q = buscar.value.trim().toLowerCase();
      const items = agencias.filter((a) => !q || (a.nombre + " " + (a.ciudad || "") + " " + (a.direccion || "")).toLowerCase().includes(q))
        .map((a) => ({ a, d: origen ? recta(origen, { lat: a.latitud, lng: a.longitud }) : null }));
      if (origen) items.sort((x, y) => x.d - y.d);
      lista.replaceChildren();
      if (!items.length) { lista.append(h("li", { clase: "mk-suave", texto: "Ninguna agencia coincide con la búsqueda." })); return; }
      for (const it of items) {
        lista.append(h("li", null, h("button", { type: "button", "aria-pressed": seleccionada && seleccionada.codigo === it.a.codigo ? "true" : "false",
          onclick: () => elegirAgencia(it.a, true) },
          h("b", { texto: it.a.nombre }), h("small", { texto: it.a.direccion + (it.a.ciudad ? ", " + it.a.ciudad : "") + (it.d != null ? " · a " + km(it.d) + " en línea recta" : "") }))));
      }
    }
    buscar.addEventListener("input", pintarLista);
    pintarLista();

    function fijarOrigen(lat, lng, texto) {
      origen = { lat, lng };
      if (marcadorOrigen) marcadorOrigen.setLatLng([lat, lng]);
      else marcadorOrigen = L.marker([lat, lng], { icon: pin("mk-yo"), title: "Su ubicación", alt: "Su ubicación" }).addTo(mapa);
      estadoUbic.textContent = texto;
      pintarLista();
      if (seleccionada) calcularRutas(); else mapa.setView([lat, lng], Math.max(mapa.getZoom(), 13));
    }

    // La ubicacion solo se usa en esta pantalla: no se envia al servidor ni se guarda.
    btnUbic.addEventListener("click", () => {
      if (!navigator.geolocation || !window.isSecureContext) { estadoUbic.textContent = "La ubicación automática requiere HTTPS o localhost. Use «Marcar en el mapa»."; return; }
      estadoUbic.textContent = "Buscando su ubicación…";
      navigator.geolocation.getCurrentPosition(
        (p) => fijarOrigen(p.coords.latitude, p.coords.longitude, "Ubicación detectada (precisión aprox. " + Math.round(p.coords.accuracy) + " m)."),
        (e) => { estadoUbic.textContent = e.code === 1 ? "No se dio permiso de ubicación. Use «Marcar en el mapa»." : "No se pudo obtener su ubicación. Use «Marcar en el mapa»."; },
        { enableHighAccuracy: true, timeout: 12000, maximumAge: 60000 });
    });
    btnElegir.addEventListener("click", () => {
      eligiendo = !eligiendo;
      btnElegir.setAttribute("aria-pressed", String(eligiendo));
      estadoUbic.textContent = eligiendo ? "Toque en el mapa el punto donde está." : "Selección cancelada.";
      mapaEl.style.cursor = eligiendo ? "crosshair" : "";
    });
    mapa.on("click", (ev) => {
      if (!eligiendo) return;
      eligiendo = false;
      btnElegir.setAttribute("aria-pressed", "false");
      mapaEl.style.cursor = "";
      fijarOrigen(ev.latlng.lat, ev.latlng.lng, "Ubicación elegida en el mapa.");
    });

    function elegirAgencia(a, centrar) {
      seleccionada = a;
      for (const k of Object.keys(marcadores)) marcadores[k].setIcon(pin(k === a.codigo ? "mk-elegida" : ""));
      marcadores[a.codigo].openPopup();
      if (centrar) mapa.panTo([a.latitud, a.longitud]);
      pintarLista();
      if (origen) calcularRutas();
      else rutasEl.replaceChildren(h("p", { clase: "mk-suave", texto: "Indique su ubicación para ver cómo llegar a " + a.nombre + "." }));
    }

    async function calcularRutas() {
      const mi = ++pedido;
      capaRutas.clearLayers();
      rutas = [];
      rutasEl.replaceChildren(h("p", { clase: "mk-suave", role: "status", texto: "Calculando rutas hacia " + seleccionada.nombre + "…" }));
      const url = OSRM + "/route/v1/driving/" + origen.lng + "," + origen.lat + ";" + seleccionada.longitud + "," + seleccionada.latitud +
        "?alternatives=true&overview=full&geometries=geojson&steps=false";
      const control = new AbortController();
      const limite = setTimeout(() => control.abort(), 15000);
      try {
        const resp = await fetch(url, { signal: control.signal });
        if (!resp.ok) throw new Error("http");
        const j = await resp.json();
        if (mi !== pedido) return;
        if (j.code !== "Ok" || !j.routes || !j.routes.length) throw new Error(j.code === "NoRoute" ? "noroute" : "sinrutas");
        rutas = j.routes;
        elegida = 0;
        dibujar();
      } catch (e) {
        if (mi !== pedido) return;
        const motivo = e.message === "noroute" ? "No hay una ruta por carretera hasta esta agencia." : e.name === "AbortError" ? "El servicio de rutas tardó demasiado." : "No se pudo calcular la ruta ahora.";
        rutasEl.replaceChildren(aviso("mk-error", motivo + " Distancia en línea recta: " + km(recta(origen, { lat: seleccionada.latitud, lng: seleccionada.longitud })) + "."),
          h("button", { type: "button", clase: "mk-sec", texto: "Reintentar", onclick: calcularRutas }));
        capaRutas.addLayer(L.polyline([[origen.lat, origen.lng], [seleccionada.latitud, seleccionada.longitud]], { color: "#6b7a90", dashArray: "6 8", weight: 3 }));
      } finally {
        clearTimeout(limite);
      }
    }

    function mejor(c) {
      const minD = Math.min(...rutas.map((x) => x.distance)), minT = Math.min(...rutas.map((x) => x.duration));
      let idx = 0, mejorValor = Infinity;
      rutas.forEach((x, i) => {
        const v = c === "corta" ? x.distance : c === "equilibrada" ? x.distance / minD + x.duration / minT : x.duration;
        if (v < mejorValor) { mejorValor = v; idx = i; }
      });
      return idx;
    }

    function dibujar() {
      const c = criterio.value;
      if (c !== "manual" || elegida >= rutas.length) elegida = mejor(c === "manual" ? "rapida" : c);
      const idRapida = mejor("rapida"), idCorta = mejor("corta");
      capaRutas.clearLayers();
      rutas.forEach((x, i) => {
        if (i !== elegida) L.geoJSON(x.geometry, { style: { color: "#7f8fa6", weight: 5, opacity: 0.7 } }).on("click", () => { elegida = i; criterio.value = "manual"; dibujar(); }).addTo(capaRutas);
      });
      const capa = L.geoJSON(rutas[elegida].geometry, { style: { color: "#0f5c99", weight: 7, opacity: 0.95 } }).addTo(capaRutas);
      mapa.fitBounds(capa.getBounds().pad(0.2));
      const campos = h("fieldset", { clase: "mk-rutas" }, h("legend", { texto: "Rutas hacia " + seleccionada.nombre }));
      rutas.forEach((x, i) => {
        const et = [i === idRapida ? "más rápida" : null, i === idCorta ? "más corta" : null].filter(Boolean).join(" y ") || "alternativa";
        const radio = h("input", { type: "radio", name: "mk-ruta", value: i, checked: i === elegida });
        radio.addEventListener("change", () => { elegida = i; criterio.value = "manual"; dibujar(); });
        campos.append(h("label", { clase: "mk-ruta" }, radio, h("span", null, "Ruta " + (i + 1), h("small", { texto: et })), h("span", { clase: "mk-der" }, h("b", { texto: tiempo(x.duration) }), h("small", { texto: km(x.distance) }))));
      });
      rutasEl.replaceChildren(campos, rutas.length === 1 ? h("p", { clase: "mk-suave", texto: "Solo existe una ruta por carretera para este trayecto." }) : "");
    }
    criterio.addEventListener("change", () => { if (rutas.length) { if (criterio.value !== "manual") elegida = 0; dibujar(); } });
  }

  // ------------------------------------------------------------------ punto de entrada
  window.EurekaMashup = {
    /** seccion: "conversion", "pago" o "agencias". ctx: { api, base, sesionTermino }. */
    async montar(raiz, seccion, ctx) {
      if (raiz._limpiar) { raiz._limpiar(); raiz._limpiar = null; }
      raiz.replaceChildren();
      raiz.classList.add("mk-raiz");
      const vistas = { conversion: vistaConversion, pago: vistaPago, agencias: vistaAgencias };
      await vistas[seccion](raiz, ctx);
    },
  };
})();
