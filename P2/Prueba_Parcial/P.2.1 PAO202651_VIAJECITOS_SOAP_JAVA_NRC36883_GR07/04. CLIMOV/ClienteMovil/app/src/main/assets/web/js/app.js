/* Viajecitos SA: la misma interfaz para web, escritorio y movil. Los mashups (QR, divisas, mapa) no van en escritorio. */
(function () {
  'use strict';
  var params = new URLSearchParams(location.search);
  var CANAL = params.get('canal') || 'web';
  var MASHUPS = CANAL !== 'escritorio';
  var app = document.getElementById('app');
  var S = { sesion: null, vista: 'buscar', ciudades: [], vuelos: null, aviso: null, busqueda: { origen: 'UIO', destino: 'GYE', fecha: manana() },
            mapa: null, pendientes: [], escaneado: '', camara: false, elegidos: [], carrito: [], cliente: { nombre: '', cedula: '', email: '' }, pago: 'CONTADO', tasa: '1.5', cuotas: '6',
            tabla: [], avion: '', qr: null, factura: null, compras: [], movimientos: [], filtro: '', agencias: [], monedas: [], conversion: null };

  function manana() { var d = new Date(Date.now() + 86400000); return d.getFullYear() + '-' + dos(d.getMonth() + 1) + '-' + dos(d.getDate()); }
  function hoy() { var d = new Date(); return d.getFullYear() + '-' + dos(d.getMonth() + 1) + '-' + dos(d.getDate()); }
  function dos(n) { return (n < 10 ? '0' : '') + n; }
  function e(t) { return String(t == null ? '' : t).replace(/[&<>"']/g, function (c) { return '&#' + c.charCodeAt(0) + ';'; }); }
  function tilde(c) { return c === 'Economica' ? 'Económica' : c; }
  function usd(v) { return '$' + Number(v || 0).toFixed(2); }
  function guardado(k, d) { try { return localStorage.getItem(k) || d; } catch (x) { return d; } }
  function guardar(k, v) { try { localStorage.setItem(k, v); } catch (x) { /* sin almacenamiento */ } }

  /* ---------- comunicacion con el cliente SOAP (Java) ---------- */
  var pendientes = {}, secuencia = 0;
  window.__resp = function (id, texto) { pendientes[id](texto); delete pendientes[id]; };

  function api(operacion, datos) {
    var cuerpo = JSON.stringify(datos || {}), servidor = guardado('servidor', '');
    var promesa = window.Android
      ? new Promise(function (ok) { var id = String(++secuencia); pendientes[id] = ok; window.Android.llamar(id, servidor, operacion, cuerpo); })
      : fetch('api/' + operacion, { method: 'POST', headers: { 'X-Servidor': servidor, 'Content-Type': 'application/json' }, body: cuerpo })
          .then(function (r) { return r.text(); });
    return promesa.then(function (t) {
      var r;
      try { r = JSON.parse(t); } catch (x) { throw new Error('No se pudo hablar con el cliente Java.'); }
      if (!r.ok) {
        if (/sesion no es valida/i.test(r.error)) { S.sesion = null; }
        throw new Error(r.error);
      }
      return r.datos || {};
    });
  }

  function hacer(promesa, listo) {
    S.ocupado = true; S.aviso = null; pintar();
    promesa.then(listo).catch(function (x) { S.aviso = { tipo: 'error', texto: x.message }; })
      .then(function () { S.ocupado = false; pintar(); });
  }

  /* ---------- plantillas ---------- */
  function marca() { return '<span class="v-marca"><svg viewBox="0 0 40 40" aria-hidden="true"><circle cx="20" cy="20" r="19" fill="#f08a2b"/><path d="M8 25l24-12-7 17-5-6z" fill="#fff"/></svg><span><b>Viajecitos SA</b><small>Aerolíneas Cóndor</small></span></span>'; }
  function aviso() { return (S.aviso ? '<div class="v-aviso ' + S.aviso.tipo + '" role="alert">' + e(S.aviso.texto) + '</div>' : '') + (S.ocupado ? '<div class="v-cargando"><span class="v-giro"></span> Consultando…</div>' : ''); }
  function campo(id, etiqueta, valor, extra) { return '<div class="v-campo"><label for="' + id + '">' + etiqueta + '</label><input id="' + id + '" value="' + e(valor) + '" ' + (extra || '') + '></div>'; }
  function nombreCiudad(c) { var x = S.ciudades.filter(function (i) { return i.codigo === c; })[0]; return x ? x.ciudad : c; }

  function vLogin() {
    return '<div class="v-login"><section class="lado">' + marca() + '<div><h1>Vuela con Cóndor</h1><p>Boletos para uno o varios viajes en una sola compra.</p></div></section>' +
      '<section class="formu"><form class="tarjeta" data-f="login"><h2>Iniciar sesión</h2>' + aviso() +
      campo('usuario', 'Usuario', '', 'autocomplete="username" required maxlength="30"') +
      campo('clave', 'Contraseña', '', 'type="password" autocomplete="current-password" required maxlength="60"') +
      '<button class="v-boton principal">Entrar</button><details' + (CANAL === 'movil' ? ' open' : '') + '><summary>Servidor (avanzado)</summary>' +
      campo('servidor', 'IP o URL del Web Service', guardado('servidor', ''), 'placeholder="192.168.1.10"') + '</details></form></section></div>';
  }

  function vPase(v) {
    return '<article class="pase' + (v.mayorValor === 'true' ? ' destacado' : '') + '"><div class="cuerpo">' +
      (v.mayorValor === 'true' ? '<span class="etiqueta-mayor">Vuelo de mayor valor</span>' : '') +
      '<div class="ruta"><div><span class="cod">' + e(v.origen) + '</span><small>' + e(nombreCiudad(v.origen)) + '</small></div><div class="camino"></div>' +
      '<div class="destino"><span class="cod">' + e(v.destino) + '</span><small>' + e(nombreCiudad(v.destino)) + '</small></div></div>' +
      '<div class="datos"><span class="dato">' + e(v.numero) + '</span> <span class="dato">' + e(v.horaSalida) + '</span> <span class="dato">' + e(v.avion) + ' · ' + e(v.matricula) + '</span> <span class="dato">' + e(v.asientosLibres) + ' asientos libres</span></div></div>' +
      '<div class="talon"><div class="precio">' + usd(v.valor) + '<small> económica</small></div><button class="v-boton ' + (v.mayorValor === 'true' ? 'principal' : 'azul') + '" data-a="asientos" data-id="' + v.idVuelo + '">Elegir asientos</button></div></article>';
  }

  function claseFila(f) { var m = S.mapa; return f <= Number(m.filasEjecutiva) ? 'Ejecutiva' : f <= Number(m.filasPremium) ? 'Premium' : 'Economica'; }
  function precioAsiento(a) { return Number(S.mapa['precio' + claseFila(parseInt(a, 10))]); }
  function sumaElegidos() { return S.elegidos.reduce(function (t, a) { return t + precioAsiento(a); }, 0); }

  function vAvion() {
    var m = S.mapa, cols = m.columnas.split(''), mitad = cols.length / 2, i, f;
    var tomados = (m.ocupados || []).concat(S.carrito.filter(function (b) { return b.vuelo.idVuelo === m.idVuelo; }).map(function (b) { return b.asiento; }));
    var rejilla = 'style="grid-template-columns:repeat(' + mitad + ',1fr) 26px repeat(' + mitad + ',1fr)"';
    var h = '<div class="avion"><div class="cabeza" ' + rejilla + '>';
    for (i = 0; i < cols.length; i++) { if (i === mitad) h += '<span></span>'; h += '<span>' + cols[i] + '</span>'; }
    h += '</div>';
    for (f = 1; f <= Number(m.filas); f++) {
      h += '<div class="fila" ' + rejilla + '>';
      for (i = 0; i < cols.length; i++) {
        if (i === mitad) h += '<span class="nfila">' + f + '</span>';
        var c = f + cols[i], ocup = tomados.indexOf(c) >= 0, sel = S.elegidos.indexOf(c) >= 0;
        h += '<button type="button" class="asiento ' + claseFila(f).toLowerCase() + (ocup ? ' ocupado' : sel ? ' elegido' : '') + '" ' + (ocup ? 'disabled' : 'data-a="asiento" data-c="' + c + '"') + ' aria-label="Asiento ' + c + ' ' + claseFila(f) + (ocup ? ' ocupado' : '') + '" aria-pressed="' + sel + '">' + cols[i] + '</button>';
      }
      h += '</div>';
    }
    return h + '</div>';
  }

  function vBuscar() {
    var op = function (sel) { return S.ciudades.map(function (c) { return '<option value="' + c.codigo + '"' + (c.codigo === sel ? ' selected' : '') + '>' + e(c.ciudad) + ' (' + c.codigo + ')</option>'; }).join(''); };
    var h = '<section class="v-hero"><h1>¿A dónde vamos, ' + e(S.sesion.nombre.split(' ')[0]) + '?</h1><p>Agrega al carrito todos los vuelos que quieras, con destinos y aviones distintos.</p></section>' +
      '<form class="v-busqueda" data-f="buscar"><div class="v-campo"><label for="origen">Origen</label><select id="origen">' + op(S.busqueda.origen) + '</select></div>' +
      '<div class="v-campo"><label for="destino">Destino</label><select id="destino">' + op(S.busqueda.destino) + '</select></div>' +
      campo('fecha', 'Fecha de viaje', S.busqueda.fecha, 'type="date" required placeholder="AAAA-MM-DD" min="' + hoy() + '"') + '<button class="v-boton principal">Buscar vuelos</button></form>' + aviso();
    if (S.mapa) {
      var v = S.mapa.vuelo;
      return h + '<section class="v-seccion"><h2>' + e(v.numero) + ' · ' + e(v.origen) + ' a ' + e(v.destino) + '</h2><p class="suave">' + 'Avión <b>' + e(S.mapa.avion) + '</b> · ' + e(v.horaSalida) + '</p>' +
        '<div class="leyenda"><span><i class="ejecutiva"></i>Ejecutiva ' + usd(S.mapa.precioEjecutiva) + '</span><span><i class="premium"></i>Premium ' + usd(S.mapa.precioPremium) + '</span><span><i></i>Económica ' + usd(S.mapa.precioEconomica) + '</span><span><i class="elegido"></i>Elegido</span><span><i class="ocupado"></i>Ocupado</span></div>' + vAvion() +
        '<p class="asientos-elegidos">' + (S.elegidos.length ? 'Elegidos: ' + S.elegidos.map(function (a) { return a + ' (' + tilde(claseFila(parseInt(a, 10))) + ')'; }).join(', ') + ' · ' + usd(sumaElegidos()) : 'Toca los asientos que quieras') + '</p>' +
        '<p style="text-align:center"><button class="v-boton sec" data-a="volver">Volver a los vuelos</button> <button class="v-boton principal" data-a="agregar"' + (S.elegidos.length ? '' : ' disabled') + '>Agregar al carrito</button></p></section>';
    }
    if (S.vuelos && !S.vuelos.length) h += '<div class="v-vacio"><h2>Vuelo no Disponible</h2><p>Prueba con otra fecha o ruta.</p></div>';
    else if (S.vuelos) h += '<section class="v-seccion"><h2>' + S.vuelos.length + ' vuelos encontrados</h2><p class="suave">Primero el de mayor valor. Puedes elegir cualquiera según el avión y la hora.</p>' + vFiltroAvion() + '<div class="v-lista">' + S.vuelos.filter(function (v) { return !S.avion || v.avion === S.avion; }).map(vPase).join('') + '</div></section>';
    return h;
  }

  function vFiltroAvion() {
    var modelos = S.vuelos.map(function (v) { return v.avion; }).filter(function (m, i, t) { return t.indexOf(m) === i; });
    return '<div class="v-campo v-elige-avion"><label for="avionf">Elige el avión</label><select id="avionf"><option value="">Todos los aviones</option>' +
      modelos.map(function (m) { return '<option' + (m === S.avion ? ' selected' : '') + '>' + e(m) + '</option>'; }).join('') + '</select></div>';
  }

  function subtotal() { return S.carrito.reduce(function (t, b) { return t + b.valor; }, 0); }
  function tablaCuotas(t) {
    return '<div class="v-tabla-ancha"><table class="v-tabla"><thead><tr><th>Cuota</th><th>Vence</th><th class="d">Valor</th><th class="d">Interés</th><th class="d">Capital</th><th class="d">Saldo</th></tr></thead><tbody>' +
      t.map(function (c) { return '<tr><td>' + c.numero + '</td><td>' + e(c.vencimiento) + '</td><td class="d">' + usd(c.valorCuota) + '</td><td class="d">' + usd(c.interes) + '</td><td class="d">' + usd(c.capital) + '</td><td class="d">' + usd(c.saldo) + '</td></tr>'; }).join('') + '</tbody></table></div>';
  }

  function vCarrito() {
    if (!S.carrito.length) return aviso() + '<div class="v-vacio"><h2>El carrito está vacío</h2><p>Busca un vuelo y elige tus asientos.</p><button class="v-boton principal" data-a="ir" data-v="buscar">Buscar vuelos</button></div>';
    var st = subtotal(), iva = Math.round(st * 15) / 100, k = S.cliente;
    var formas = [['CONTADO', 'Contado', 'Pago total ahora'], ['CREDITO', 'Crédito', 'Cuotas con tasa de amortización']].concat(MASHUPS ? [['QR', 'Código QR', 'Se paga desde el celular']] : []);
    var h = '<div class="v-compra"><form class="v-form" data-f="pagar">' + aviso() +
      '<div class="v-panel"><h2>Boletos (' + S.carrito.length + ')</h2>' + S.carrito.map(function (b, i) {
        return '<div class="v-boleto"><header><span>' + e(b.vuelo.numero) + ' ' + e(b.vuelo.origen) + ' a ' + e(b.vuelo.destino) + ' · asiento ' + b.asiento + ' ' + tilde(b.clase) + ' · ' + usd(b.valor) + '</span><button type="button" class="v-enlace" data-a="quitar" data-i="' + i + '">Quitar</button></header>' +
          '<small class="suave">' + e(b.vuelo.horaSalida) + ' · ' + 'Avión ' + e(b.vuelo.avion) + ' ' + e(b.vuelo.matricula) + '</small><div class="dos">' +
          campo('pn' + i, 'Nombre del pasajero', b.pasajeroNombre, 'data-b="' + i + '" data-k="pasajeroNombre" required maxlength="80"') +
          campo('pc' + i, 'Cédula o pasaporte', b.pasajeroCedula, 'data-b="' + i + '" data-k="pasajeroCedula" required maxlength="13"') + '</div></div>';
      }).join('') + '</div>' +
      '<div class="v-panel"><h3>Cliente que paga</h3>' + campo('cnombre', 'Nombre', k.nombre, 'data-c="nombre" required maxlength="80"') + '<div class="dos">' +
      campo('ccedula', 'Cédula o pasaporte', k.cedula, 'data-c="cedula" required maxlength="13"') + campo('cemail', 'Correo', k.email, 'data-c="email" type="email" required maxlength="100"') + '</div></div>' +
      '<div class="v-panel"><h3>Forma de pago</h3><div class="v-pagos">' + formas.map(function (f) { return '<label><input type="radio" name="pago" value="' + f[0] + '"' + (S.pago === f[0] ? ' checked' : '') + '> <b>' + f[1] + '</b><small>' + f[2] + '</small></label>'; }).join('') + '</div>';
    if (S.pago === 'CREDITO') h += '<div class="dos">' + campo('tasa', 'Tasa de interés mensual (%)', S.tasa, 'type="number" min="0" max="5" step="0.01" required') + campo('cuotas', 'Número de cuotas (3 a 24)', S.cuotas, 'type="number" min="3" max="24" required') + '</div><button type="button" class="v-boton sec" data-a="simular">Ver tabla de amortización</button>' + (S.tabla.length ? tablaCuotas(S.tabla) : '');
    h += '</div>';
    if (S.qr) h += '<div class="v-panel qr-caja"><div class="qr-marco"><img alt="Código QR de pago" src="data:image/png;base64,' + S.qr.imagenBase64 + '"><i></i></div><div><h3>Cobro de ' + usd(S.qr.total) + '</h3><p><span class="v-giro"></span> Esperando el pago…</p><p class="suave">En el celular entra a <b>Pagar QR</b> y escanéalo. Aquí saldrá la factura sola. El código vale 24 horas.</p></div></div>';
    return h + '</form><aside class="v-panel resumen"><h3>Resumen</h3>' + '<div class="linea"><span>Boletos</span><span>' + S.carrito.length + '</span></div>' +
      '<div class="linea"><span>Subtotal</span><span>' + usd(st) + '</span></div><div class="linea"><span>IVA 15 %</span><span>' + usd(iva) + '</span></div><div class="linea total"><span>Total</span><span>' + usd(st + iva) + '</span></div>' +
      '<div class="acciones"><button class="v-boton principal" data-a="pagar"' + (S.qr ? ' disabled' : '') + '>' + (S.qr ? 'Esperando el pago' : S.pago === 'QR' ? 'Generar código QR' : 'Confirmar compra') + '</button><button class="v-boton sec" data-a="ir" data-v="buscar">Agregar otro vuelo</button></div></aside></div>';
  }

  function vFactura() {
    var f = S.factura, h = aviso() + '<section class="v-seccion"><div class="v-factura"><header><h2>Factura</h2><span class="num">' + e(f.numero) + '</span></header><div class="cuerpo">' +
      '<span class="sello' + (f.formaPago === 'CREDITO' ? ' credito' : '') + '">' + (f.estado === 'ANULADA' ? 'ANULADA' : e(f.formaPago)) + '</span><div class="cuadricula">' +
      [['Cliente', f.clienteNombre], ['Documento', f.clienteCedula], ['Correo', f.clienteEmail], ['Fecha', f.fecha], ['Vendedor', f.vendedor], ['Estado', f.estado]].map(function (x) { return '<div class="item"><small>' + x[0] + '</small><b>' + e(x[1]) + '</b></div>'; }).join('') +
      '</div><div class="v-tabla-ancha"><table class="v-tabla"><thead><tr><th>Vuelo</th><th>Ruta</th><th>Salida</th><th>Avión</th><th>Asiento</th><th>Clase</th><th>Pasajero</th><th class="d">Valor</th></tr></thead><tbody>' +
      (f.boletos || []).map(function (b) { return '<tr><td>' + e(b.numeroVuelo) + '</td><td>' + e(b.origen) + ' a ' + e(b.destino) + '</td><td>' + e(b.horaSalida) + '</td><td>' + e(b.avion) + ' ' + e(b.matricula) + '</td><td>' + e(b.asiento) + '</td><td>' + e(tilde(b.clase)) + '</td><td>' + e(b.pasajeroNombre) + '</td><td class="d">' + usd(b.valor) + '</td></tr>'; }).join('') +
      '</tbody><tfoot><tr><td colspan="7" class="d">Subtotal</td><td class="d">' + usd(f.subtotal) + '</td></tr><tr><td colspan="7" class="d">IVA 15 %</td><td class="d">' + usd(f.iva) + '</td></tr><tr><td colspan="7" class="d"><b>Total</b></td><td class="d"><b>' + usd(f.total) + '</b></td></tr></tfoot></table></div>';
    if (f.cuotas && f.cuotas.length) h += '<h3>Tabla de amortización · ' + f.numCuotas + ' cuotas al ' + Number(f.tasaMensual).toFixed(2) + ' % mensual</h3>' + tablaCuotas(f.cuotas);
    if (MASHUPS) {
      h += '<div class="v-filtro v-noimprimir"><select id="moneda" aria-label="Moneda">' + S.monedas.map(function (m) { return '<option>' + e(m) + '</option>'; }).join('') + '</select><button class="v-boton sec" data-a="convertir">Ver total en otra moneda</button></div>';
      if (S.conversion) h += '<p class="equivale">' + usd(S.conversion.montoUsd) + ' equivale a <b>' + Number(S.conversion.montoConvertido).toFixed(2) + ' ' + e(S.conversion.moneda) + '</b> (tasa ' + e(S.conversion.tasa) + ' del ' + e(S.conversion.fechaTasa) + ')</p>';
    }
    return h + '<p class="v-noimprimir">' + (CANAL === 'web' ? '<button class="v-boton sec" data-a="imprimir">Imprimir</button> ' : '') + (f.estado === 'ANULADA' ? '' : '<button class="v-boton sec" data-a="anular">Anular compra</button> ') + '<button class="v-boton principal" data-a="ir" data-v="buscar">Nueva venta</button></p></div></div></section>';
  }

  function vTabla(titulo, ayuda, cabeza, filas) {
    return '<section class="v-seccion"><h2>' + titulo + '</h2><p class="suave">' + ayuda + '</p><form class="v-filtro" data-f="filtrar"><input id="filtro" value="' + e(S.filtro) + '" placeholder="Buscar por cliente, documento o detalle" aria-label="Filtro"><button class="v-boton azul">Buscar</button></form>' + aviso() +
      '<div class="v-tabla-ancha"><table class="v-tabla"><thead><tr>' + cabeza + '</tr></thead><tbody>' + (filas || '<tr><td colspan="7">Sin registros.</td></tr>') + '</tbody></table></div></section>';
  }
  function vCompras() {
    var porPagar = MASHUPS && S.pendientes.length ? '<section class="v-seccion"><h2>Pendientes de pago QR</h2>' + S.pendientes.map(tarjetaCobro).join('') + '</section>' : '';
    return porPagar + vTabla('Historial de compras', S.sesion.rol === 'ADMIN' ? 'Ventas de todos los agentes.' : 'Tus ventas.', '<th>Factura</th><th>Fecha</th><th>Cliente</th><th>Boletos y rutas</th><th>Pago</th><th class="d">Total</th><th></th>',
      S.compras.map(function (c) { return '<tr><td>' + e(c.numero) + (c.estado === 'ANULADA' ? ' (anulada)' : '') + '</td><td>' + e(c.fecha) + '</td><td>' + e(c.clienteNombre) + '</td><td>' + e(c.cantidad) + ': ' + e(c.rutas) + '</td><td>' + e(c.formaPago) + '</td><td class="d">' + usd(c.total) + '</td><td><button class="v-boton chico sec" data-a="ver" data-id="' + c.idCompra + '">Ver</button></td></tr>'; }).join(''));
  }
  function vMovimientos() {
    return vTabla('Registro de movimientos', 'Quién hizo qué, cuándo, por cuánto y cómo se pagó.', '<th>Fecha</th><th>Usuario</th><th>Movimiento</th><th>Cliente</th><th>Detalle</th><th>Pago</th><th class="d">Monto</th>',
      S.movimientos.map(function (m) { return '<tr><td>' + e(m.fecha) + '</td><td>' + e(m.usuario) + '</td><td>' + e(m.tipo) + '</td><td>' + e(m.cliente) + '</td><td>' + e(m.detalle) + '</td><td>' + e(m.formaPago) + '</td><td class="d">' + (m.monto ? usd(m.monto) : '') + '</td></tr>'; }).join(''));
  }
  function tarjetaCobro(p) {
    return '<article class="v-panel v-cobro' + (p.tokenPago === S.escaneado ? ' leido' : '') + '"><img class="v-cobro-qr" alt="Código QR del cobro de ' + e(p.cliente) + '" src="data:image/png;base64,' + p.imagenBase64 + '"><div class="v-cobro-info">' + (p.tokenPago === S.escaneado ? '<b class="v-leido">Código leído</b>' : '') +
      '<h3>' + e(p.cliente) + ' · ' + usd(p.total) + '</h3><p>' + e(p.detalle) + '</p><small class="suave">Generado ' + e(p.fecha) + '</small></div>' +
      '<button class="v-boton principal" data-a="pagarqr" data-t="' + e(p.tokenPago) + '">Pagar ' + usd(p.total) + '</button></article>';
  }
  function vPorPagar() {
    var orden = S.pendientes.slice().sort(function (x, y) { return (y.tokenPago === S.escaneado) - (x.tokenPago === S.escaneado); });
    return '<section class="v-seccion"><h2>Pagar con código QR</h2><p class="suave">Cada cobro pendiente tiene su código. Al escanearlo con el celular queda pagado.</p>' + aviso() +
      '<p><button class="v-boton azul" data-a="camara">' + (S.camara ? 'Cerrar la cámara' : 'Escanear con la cámara') + '</button> <label class="v-boton sec v-archivo">Subir foto del QR<input type="file" id="fotoqr" accept="image/*"></label></p>' +
      '<div id="lector"></div>' + (orden.length ? orden.map(tarjetaCobro).join('') : '<div class="v-vacio"><h2>No hay cobros pendientes</h2><p>Genera un código QR desde el carrito.</p></div>') + '</section>';
  }

  /* ---------- lector de QR (camara o foto) ---------- */
  var lector = null;
  function cerrarCamara() {
    S.camara = false;
    var l = lector; lector = null;
    if (l && l.isScanning) l.stop().catch(function () {});
  }
  function leido(texto) {
    var m = /PAGO=([0-9a-f-]{36})/i.exec(texto || '');
    cerrarCamara();
    if (!m) { S.aviso = { tipo: 'error', texto: 'Ese código QR no es un cobro de Viajecitos.' }; pintar(); return; }
    /* escanear = pagar */
    if (S.ocupado) return;
    hacer(api('confirmarPagoQr', { token: S.sesion.token, tokenPago: m[1] }), function (f) {
      S.pendientes = S.pendientes.filter(function (p) { return p.tokenPago !== m[1]; });
      if (S.qr && S.qr.tokenPago === m[1]) comprado(f); else mostrarFactura(f);
      S.aviso = { tipo: 'ok', texto: 'Pago realizado: ' + f.cantidad + ' boleto(s) por ' + usd(f.total) + '.' };
      setTimeout(function () { window.scrollTo(0, 0); }, 50);
    });
  }
  function abrirCamara() {
    if (!window.Html5Qrcode || !window.isSecureContext) { S.aviso = { tipo: 'error', texto: 'La cámara funciona en la app del celular o en localhost. Sube una foto del QR.' }; pintar(); return; }
    S.camara = true; S.aviso = null; pintar();
    lector = new Html5Qrcode('lector');
    lector.start({ facingMode: 'environment' }, { fps: 10, qrbox: { width: 220, height: 220 } }, leido, function () {})
      .catch(function () { cerrarCamara(); S.aviso = { tipo: 'error', texto: 'No se pudo abrir la cámara. Da el permiso o sube una foto del QR.' }; pintar(); });
  }

  /* cada 4 s: la pantalla del QR pregunta si ya se pago y "Por pagar" busca cobros nuevos */
  setInterval(function () {
    if (!S.sesion || S.ocupado || !MASHUPS) return;
    var qr = S.qr;
    if (qr) api('consultarPagoQr', { token: S.sesion.token, tokenPago: qr.tokenPago }).then(function (r) {
      if (S.qr !== qr) return;
      if (r.estado === 'VENCIDO') { S.qr = null; S.aviso = { tipo: 'error', texto: 'El código QR venció. Genera uno nuevo.' }; pintar(); }
      if (r.estado !== 'PAGADO') return;
      S.qr = null;
      return api('obtenerFactura', { token: S.sesion.token, idCompra: r.idCompra }).then(function (f) { comprado(f); S.aviso = { tipo: 'ok', texto: 'Pago recibido: ' + f.cantidad + ' boleto(s) por ' + usd(f.total) + '.' }; pintar(); window.scrollTo(0, 0); });
    }).catch(function () {});
    else if (S.vista === 'porpagar' && !S.camara) api('listarPagosPendientes', { token: S.sesion.token }).then(function (r) {
      var nuevos = r.pagos || [];
      if (S.vista !== 'porpagar' || S.camara || JSON.stringify(nuevos) === JSON.stringify(S.pendientes)) return;
      var idos = S.pendientes.filter(function (p) { return !nuevos.some(function (n) { return n.tokenPago === p.tokenPago; }); });
      S.pendientes = nuevos; pintar();
      idos.forEach(function (p) {
        api('consultarPagoQr', { token: S.sesion.token, tokenPago: p.tokenPago }).then(function (r) {
          if (r.estado !== 'PAGADO') return;
          S.aviso = { tipo: 'ok', texto: 'Pago recibido: ' + p.cliente + ', ' + usd(p.total) + '.' }; pintar();
        }).catch(function () {});
      });
    }).catch(function () {});
  }, 4000);

  function vAgencias() {
    return '<section class="v-seccion"><h2>Agencias Viajecitos</h2><p class="suave">Toca el mapa para marcar dónde estás (o usa tu ubicación) y elige una agencia para ver cuánto tardas en llegar.</p>' + aviso() +
      '<p><button class="v-boton sec" data-a="ubicacion">Usar mi ubicación</button></p><p id="ruta" class="v-aviso info">Marca tu ubicación y elige una agencia.</p><div class="v-mapa-fila"><div class="v-agencias">' +
      S.agencias.map(function (a, i) { return '<button class="v-agencia" data-a="agencia" data-i="' + i + '"><b>' + e(a.nombre) + '</b><small>' + e(a.direccion) + ', ' + e(a.ciudad) + '</small><small>' + e(a.horario) + ' · ' + e(a.telefono) + '</small></button>'; }).join('') +
      '</div><div class="v-mapa" id="mapa"></div></div></section>';
  }

  function pintar() {
    if (!S.sesion) { app.innerHTML = vLogin(); return; }
    var menu = [['buscar', 'Vuelos'], ['carrito', 'Carrito' + (S.carrito.length ? ' <b class="cuenta">' + S.carrito.length + '</b>' : '')], ['compras', 'Historial'], ['movimientos', 'Movimientos']].concat(MASHUPS ? [['porpagar', 'Pagar QR'], ['agencias', 'Agencias']] : []);
    var vista = { buscar: vBuscar, carrito: vCarrito, factura: vFactura, compras: vCompras, movimientos: vMovimientos, agencias: vAgencias, porpagar: vPorPagar }[S.vista];
    app.innerHTML = '<div class="v-app"><header class="v-barra">' + marca() + '<nav class="v-nav">' + menu.map(function (m) { return '<button data-a="ir" data-v="' + m[0] + '" class="' + (S.vista === m[0] ? 'activo' : '') + '">' + m[1] + '</button>'; }).join('') +
      '</nav><div class="v-usuario"><span>' + e(S.sesion.nombre) + ' · ' + e(S.sesion.rol) + '</span><button data-a="salir">Salir</button></div></header><main class="v-pagina">' + vista() + '</main><footer class="v-pie">Viajecitos SA · Aerolíneas Cóndor · SOAP Java · GR07</footer></div>';
    var activo = app.querySelector('.v-nav .activo');
    if (activo) activo.parentNode.scrollLeft = activo.offsetLeft - activo.parentNode.offsetLeft - 40;
    if (S.vista === 'agencias') dibujarMapa();
  }

  /* ---------- mapa (Leaflet + OSRM) ---------- */
  var mapa, yo, linea, destino;
  function pin(clase) { return L.divIcon({ className: '', html: '<div class="v-pin ' + clase + '"></div>', iconSize: [22, 22], iconAnchor: [11, 22] }); }
  function dibujarMapa() {
    var caja = document.getElementById('mapa');
    if (!caja || !window.L) return;
    if (mapa) mapa.remove();
    mapa = L.map(caja).setView([-1.4, -78.8], 7);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '© OpenStreetMap', maxZoom: 19 }).addTo(mapa);
    S.agencias.forEach(function (a) { L.marker([a.latitud, a.longitud], { icon: pin('') }).bindPopup(e(a.nombre)).addTo(mapa); });
    yo = linea = null;
    mapa.on('click', function (ev) { ponerme(ev.latlng.lat, ev.latlng.lng); });
  }
  function ponerme(lat, lon) {
    if (yo) yo.remove();
    yo = L.marker([lat, lon], { icon: pin('yo') }).addTo(mapa);
    trazar();
  }
  function trazar() {
    var info = document.getElementById('ruta');
    if (!yo || !destino) { info.textContent = yo ? 'Ahora elige una agencia.' : 'Marca en el mapa dónde estás.'; return; }
    var p = yo.getLatLng();
    info.textContent = 'Calculando la ruta…';
    fetch('https://router.project-osrm.org/route/v1/driving/' + p.lng + ',' + p.lat + ';' + destino.longitud + ',' + destino.latitud + '?overview=full&geometries=geojson')
      .then(function (r) { return r.json(); }).then(function (r) {
        var ruta = r.routes && r.routes[0];
        if (!ruta) throw new Error('sin ruta');
        if (linea) linea.remove();
        linea = L.geoJSON(ruta.geometry, { style: { color: '#f08a2b', weight: 5 } }).addTo(mapa);
        mapa.fitBounds(linea.getBounds(), { padding: [30, 30] });
        var km = ruta.distance / 1000;
        info.textContent = destino.nombre + ': ' + km.toFixed(1) + ' km · en auto ' + duracion(ruta.duration / 60) + ' · a pie ' + duracion(km / 5 * 60);
      }).catch(function () { info.textContent = 'No se pudo calcular la ruta. Revisa la conexión a Internet.'; });
  }
  function duracion(min) { min = Math.round(min); return min < 60 ? min + ' min' : Math.floor(min / 60) + ' h ' + (min % 60) + ' min'; }

  /* ---------- acciones ---------- */
  function ir(vista) {
    cerrarCamara(); S.escaneado = '';
    S.vista = vista; S.aviso = null; S.filtro = ''; S.mapa = null;
    if (vista === 'compras' || vista === 'movimientos') return cargar();
    if (vista === 'porpagar') return hacer(api('listarPagosPendientes', { token: S.sesion.token }), function (r) { S.pendientes = r.pagos || []; });
    if (vista === 'agencias') return hacer(api('listarAgencias'), function (r) { S.agencias = r.agencias || []; destino = null; });
    pintar();
  }
  function cargar() {
    var compras = S.vista === 'compras';
    hacer(api(compras ? 'listarCompras' : 'listarMovimientos', { token: S.sesion.token, filtro: S.filtro }), function (r) {
      if (compras) S.compras = r.compras || []; else S.movimientos = r.movimientos || [];
      if (compras && MASHUPS) api('listarPagosPendientes', { token: S.sesion.token }).then(function (p) { S.pendientes = p.pagos || []; pintar(); });
    });
  }
  function pedido() {
    return { clienteNombre: S.cliente.nombre, clienteCedula: S.cliente.cedula, clienteEmail: S.cliente.email, formaPago: S.pago,
      tasaMensual: S.pago === 'CREDITO' ? S.tasa : '0', cuotas: S.pago === 'CREDITO' ? S.cuotas : '0',
      boletos: S.carrito.map(function (b) { return { idVuelo: b.vuelo.idVuelo, asiento: b.asiento, pasajeroNombre: b.pasajeroNombre, pasajeroCedula: b.pasajeroCedula }; }) };
  }
  function mostrarFactura(f) {
    S.factura = f; S.vista = 'factura'; S.conversion = null;
    if (MASHUPS && !S.monedas.length) api('listarMonedas').then(function (r) { S.monedas = r.monedas || []; pintar(); });
  }
  function comprado(f) { S.carrito = []; S.qr = null; S.tabla = []; S.vuelos = null; S.cliente = { nombre: '', cedula: '', email: '' }; S.pago = 'CONTADO'; mostrarFactura(f); S.aviso = { tipo: 'ok', texto: 'Compra registrada: ' + f.cantidad + ' boleto(s) por ' + usd(f.total) + '.' }; }

  var acciones = {
    ir: function (d) { ir(d.v); },
    salir: function () { api('cerrarSesion', { token: S.sesion.token }).catch(function () {}); location.reload(); },
    asientos: function (d) {
      var v = S.vuelos.filter(function (x) { return String(x.idVuelo) === d.id; })[0];
      hacer(api('obtenerAsientos', { idVuelo: v.idVuelo }), function (m) { m.vuelo = v; m.idVuelo = v.idVuelo; S.mapa = m; S.elegidos = []; });
    },
    asiento: function (d) {
      var i = S.elegidos.indexOf(d.c);
      if (i >= 0) S.elegidos.splice(i, 1);
      else if (S.carrito.length + S.elegidos.length >= 10) S.aviso = { tipo: 'error', texto: 'Máximo 10 boletos por compra.' };
      else S.elegidos.push(d.c);
      var y = window.scrollY; pintar(); window.scrollTo(0, y);
    },
    volver: function () { S.mapa = null; pintar(); },
    agregar: function () {
      S.elegidos.forEach(function (a) { S.carrito.push({ vuelo: S.mapa.vuelo, asiento: a, clase: claseFila(parseInt(a, 10)), valor: precioAsiento(a), pasajeroNombre: '', pasajeroCedula: '' }); });
      S.aviso = { tipo: 'ok', texto: S.elegidos.length + ' boleto(s) en el carrito. Puedes buscar otro vuelo o ir a pagar.' };
      S.mapa = null; S.qr = null; S.tabla = []; pintar(); window.scrollTo(0, 0);
    },
    quitar: function (d) { S.carrito.splice(Number(d.i), 1); S.qr = null; S.tabla = []; pintar(); },
    simular: function () {
      var st = subtotal();
      hacer(api('simularCredito', { monto: (st + Math.round(st * 15) / 100).toFixed(2), tasaMensual: S.tasa || '0', cuotas: S.cuotas || '0' }), function (r) { S.tabla = r.cuotas || []; });
    },
    camara: function () { if (S.camara) { cerrarCamara(); pintar(); } else abrirCamara(); },
    pagarqr: function (d) { cerrarCamara(); hacer(api('confirmarPagoQr', { token: S.sesion.token, tokenPago: d.t }), function (f) { S.pendientes = S.pendientes.filter(function (p) { return p.tokenPago !== d.t; }); if (S.qr && S.qr.tokenPago === d.t) comprado(f); else mostrarFactura(f); S.aviso = { tipo: 'ok', texto: 'Pago realizado: ' + f.cantidad + ' boleto(s) por ' + usd(f.total) + '.' }; }); },
    ver: function (d) { hacer(api('obtenerFactura', { token: S.sesion.token, idCompra: d.id }), mostrarFactura); },
    anular: function () {
      if (!window.confirm || window.confirm('¿Anular la compra ' + S.factura.numero + '? Los asientos quedarán libres.'))
        hacer(api('anularCompra', { token: S.sesion.token, idCompra: S.factura.idCompra }), function (f) { mostrarFactura(f); S.aviso = { tipo: 'ok', texto: 'Compra anulada.' }; });
    },
    convertir: function () { hacer(api('convertirDivisa', { monto: S.factura.total, moneda: document.getElementById('moneda').value }), function (r) { S.conversion = r; }); },
    imprimir: function () { window.print(); },
    agencia: function (d) {
      destino = S.agencias[Number(d.i)];
      Array.prototype.forEach.call(document.querySelectorAll('.v-agencia'), function (b) { b.classList.toggle('elegida', b.dataset.i === d.i); });
      mapa.setView([destino.latitud, destino.longitud], 13); trazar();
    },
    ubicacion: function () {
      var fallo = function () { document.getElementById('ruta').textContent = 'No se pudo leer tu ubicación: tócala en el mapa.'; };
      if (navigator.geolocation) navigator.geolocation.getCurrentPosition(function (p) { ponerme(p.coords.latitude, p.coords.longitude); }, fallo, { timeout: 8000 }); else fallo();
    }
  };

  app.addEventListener('click', function (ev) {
    var b = ev.target.closest('[data-a]');
    if (!b || b.dataset.a === 'pagar' || S.ocupado) return;
    ev.preventDefault();
    acciones[b.dataset.a](b.dataset);
  });
  app.addEventListener('input', function (ev) {
    var t = ev.target;
    if (t.dataset.b !== undefined) S.carrito[t.dataset.b][t.dataset.k] = t.value;
    else if (t.dataset.c) S.cliente[t.dataset.c] = t.value;
    else if (t.id === 'tasa') S.tasa = t.value;
    else if (t.id === 'cuotas') S.cuotas = t.value;
    else if (t.id === 'filtro') S.filtro = t.value;
  });
  app.addEventListener('change', function (ev) {
    if (ev.target.id === 'fotoqr') {
      var foto = ev.target.files[0];
      if (!foto || !window.Html5Qrcode) return;
      cerrarCamara();
      new Html5Qrcode('lector').scanFile(foto, false).then(leido).catch(function () { S.aviso = { tipo: 'error', texto: 'No se encontró un código QR legible en la imagen.' }; pintar(); });
      return;
    }
    if (ev.target.id === 'avionf') { S.avion = ev.target.value; pintar(); return; }
    if (ev.target.name === 'pago') { S.pago = ev.target.value; S.qr = null; S.tabla = []; var y = window.scrollY; pintar(); window.scrollTo(0, y); }
  });
  app.addEventListener('submit', function (ev) {
    ev.preventDefault();
    var f = ev.target.dataset.f, val = function (id) { return document.getElementById(id).value; };
    if (S.ocupado) return;
    if (f === 'login') {
      var datos = { usuario: val('usuario'), contrasena: val('clave') };
      guardar('servidor', val('servidor').trim());
      hacer(api('iniciarSesion', datos).then(function (s) { return api('listarCiudades').then(function (c) { S.sesion = s; S.ciudades = c.ciudades || []; S.vista = 'buscar'; }); }), function () {});
    } else if (f === 'buscar') {
      S.busqueda = { origen: val('origen'), destino: val('destino'), fecha: val('fecha') };
      S.mapa = null; S.vuelos = null; S.avion = '';
      hacer(api('buscarVuelos', S.busqueda), function (r) { S.vuelos = r.vuelos || []; });
    } else if (f === 'filtrar') {
      cargar();
    } else if (f === 'pagar') {
      // el formulario esta fuera del resumen: el boton lateral lo envia con requestSubmit()
      if (S.pago === 'QR') hacer(api('generarPagoQr', { token: S.sesion.token, pedido: pedido() }), function (q) { S.qr = q; });
      else hacer(api('comprarBoletos', { token: S.sesion.token, pedido: pedido() }), comprado);
    }
  });
  app.addEventListener('click', function (ev) {
    if (ev.target.closest('[data-a="pagar"]')) document.querySelector('form[data-f="pagar"]').requestSubmit();
  });

  pintar();
})();
