/* Mapa de agencias y rutas (Leaflet + OpenStreetMap + OSRM). La ubicacion del usuario vive solo en esta pagina: no se envia ni se guarda. */
(function () {
    'use strict';

    var raiz = document.getElementById('app-mapa');
    if (!raiz || typeof L === 'undefined') {
        var m = document.getElementById('mapa');
        if (m) { m.textContent = 'No se pudo cargar el mapa. Revise su conexión a internet.'; }
        return;
    }

    var URL_API = raiz.getAttribute('data-api');
    var URL_OSRM = (raiz.getAttribute('data-osrm') || 'https://router.project-osrm.org').replace(/\/+$/, '');
    var estadoUbic = document.getElementById('estado-ubicacion');
    var listaEl = document.getElementById('lista-agencias');
    var rutasEl = document.getElementById('rutas');
    var criterioEl = document.getElementById('criterio');
    var buscarEl = document.getElementById('buscar-agencia');
    var btnUbic = document.getElementById('btn-ubicacion');
    var btnElegir = document.getElementById('btn-elegir');

    var mapa = L.map('mapa', { zoomControl: true }).setView([-0.1807, -78.4678], 11);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19, attribution: '&copy; colaboradores de <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
    }).addTo(mapa);

    var agencias = [];
    var marcadores = {};
    var origen = null;           // {lat, lng}
    var marcadorOrigen = null;
    var eligiendo = false;
    var seleccionada = null;     // agencia
    var capaRutas = L.layerGroup().addTo(mapa);
    var rutas = [];
    var pedido = 0;

    function pin(clase) {
        return L.divIcon({ className: '', html: '<div class="pin ' + (clase || '') + '"></div>', iconSize: [26, 26], iconAnchor: [13, 26], popupAnchor: [0, -24] });
    }

    function esc(t) {
        return String(t == null ? '' : t).replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; });
    }

    function km(m) { return (m / 1000).toLocaleString('es-EC', { minimumFractionDigits: 1, maximumFractionDigits: 1 }) + ' km'; }
    function tiempo(s) {
        var min = Math.round(s / 60);
        if (min < 60) { return Math.max(1, min) + ' min'; }
        return Math.floor(min / 60) + ' h ' + (min % 60) + ' min';
    }
    function distRecta(a, b) {
        var R = 6371000, r = Math.PI / 180;
        var dLat = (b.lat - a.lat) * r, dLng = (b.lng - a.lng) * r;
        var x = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(a.lat * r) * Math.cos(b.lat * r) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * R * Math.asin(Math.sqrt(x));
    }

    function mensajeUbic(t, error) { estadoUbic.textContent = t; estadoUbic.className = (error ? 'aviso-ruta' : 'suave') + ' pequeno'; }

    // ------------------------------------------------------------- agencias
    function cargar() {
        fetch(URL_API, { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
            .then(function (r) { if (!r.ok) { throw new Error('http ' + r.status); } return r.json(); })
            .then(function (datos) {
                agencias = datos.filter(function (a) { return isFinite(a.latitud) && isFinite(a.longitud); });
                if (!agencias.length) { listaEl.innerHTML = '<li class="vacio">No hay agencias disponibles por ahora.</li>'; return; }
                agencias.forEach(function (a) {
                    var mk = L.marker([a.latitud, a.longitud], { icon: pin(), title: a.nombre, alt: a.nombre }).addTo(mapa);
                    mk.bindPopup(detalle(a));
                    mk.on('click', function () { elegirAgencia(a, false); });
                    marcadores[a.id] = mk;
                });
                mapa.fitBounds(L.latLngBounds(agencias.map(function (a) { return [a.latitud, a.longitud]; })).pad(0.15));
                pintarLista();
            })
            .catch(function () { listaEl.innerHTML = '<li class="aviso-ruta">No se pudieron cargar las agencias. Recargue la página.</li>'; });
    }

    function detalle(a) {
        return '<strong>' + esc(a.nombre) + '</strong><br>' + esc(a.direccion) + (a.ciudad ? ', ' + esc(a.ciudad) : '') +
            (a.horario ? '<br>Horario: ' + esc(a.horario) : '') + (a.telefono ? '<br>Tel. ' + esc(a.telefono) : '') +
            (a.servicios ? '<br>Servicios: ' + esc(a.servicios) : '');
    }

    function pintarLista() {
        var q = (buscarEl.value || '').trim().toLowerCase();
        var items = agencias.filter(function (a) {
            return !q || (a.nombre + ' ' + (a.ciudad || '') + ' ' + (a.direccion || '')).toLowerCase().indexOf(q) >= 0;
        }).map(function (a) { return { a: a, d: origen ? distRecta(origen, { lat: a.latitud, lng: a.longitud }) : null }; });
        if (origen) { items.sort(function (x, y) { return x.d - y.d; }); }
        listaEl.innerHTML = '';
        if (!items.length) { listaEl.innerHTML = '<li class="vacio">Ninguna agencia coincide con la búsqueda.</li>'; return; }
        items.forEach(function (it) {
            var li = document.createElement('li');
            var b = document.createElement('button');
            b.type = 'button';
            b.setAttribute('aria-pressed', seleccionada && seleccionada.id === it.a.id ? 'true' : 'false');
            b.innerHTML = '<b>' + esc(it.a.nombre) + '</b><small>' + esc(it.a.direccion) + (it.a.ciudad ? ', ' + esc(it.a.ciudad) : '') +
                (it.d != null ? ' · a ' + km(it.d) + ' en línea recta' : '') + '</small>';
            b.addEventListener('click', function () { elegirAgencia(it.a, true); });
            li.appendChild(b);
            listaEl.appendChild(li);
        });
    }

    buscarEl.addEventListener('input', pintarLista);

    // ------------------------------------------------------------- ubicacion del usuario
    function fijarOrigen(lat, lng, texto) {
        origen = { lat: lat, lng: lng };
        if (marcadorOrigen) { marcadorOrigen.setLatLng([lat, lng]); }
        else { marcadorOrigen = L.marker([lat, lng], { icon: pin('yo'), title: 'Su ubicación', alt: 'Su ubicación' }).addTo(mapa); }
        mensajeUbic(texto, false);
        pintarLista();
        if (seleccionada) { calcularRutas(); } else { mapa.setView([lat, lng], Math.max(mapa.getZoom(), 13)); }
    }

    btnUbic.addEventListener('click', function () {
        if (!navigator.geolocation) { mensajeUbic('Su navegador no ofrece ubicación. Toque el mapa para marcar dónde está.', true); return; }
        if (!window.isSecureContext) { mensajeUbic('La ubicación automática requiere HTTPS o localhost. Toque el mapa para marcar dónde está.', true); return; }
        mensajeUbic('Buscando su ubicación…', false);
        navigator.geolocation.getCurrentPosition(function (p) {
            fijarOrigen(p.coords.latitude, p.coords.longitude, 'Ubicación detectada (precisión aprox. ' + Math.round(p.coords.accuracy) + ' m).');
        }, function (e) {
            if (e.code === 1) { mensajeUbic('No se dio permiso de ubicación. Puede tocar el mapa para marcar dónde está.', true); }
            else if (e.code === 3) { mensajeUbic('La ubicación tardó demasiado. Intente de nuevo o toque el mapa.', true); }
            else { mensajeUbic('No se pudo obtener su ubicación. Toque el mapa para marcar dónde está.', true); }
        }, { enableHighAccuracy: true, timeout: 12000, maximumAge: 60000 });
    });

    btnElegir.addEventListener('click', function () {
        eligiendo = !eligiendo;
        btnElegir.setAttribute('aria-pressed', eligiendo ? 'true' : 'false');
        mensajeUbic(eligiendo ? 'Toque en el mapa el punto donde está.' : 'Selección cancelada.', false);
        document.getElementById('mapa').style.cursor = eligiendo ? 'crosshair' : '';
    });

    mapa.on('click', function (ev) {
        if (!eligiendo) { return; }
        eligiendo = false;
        btnElegir.setAttribute('aria-pressed', 'false');
        document.getElementById('mapa').style.cursor = '';
        fijarOrigen(ev.latlng.lat, ev.latlng.lng, 'Ubicación elegida en el mapa.');
    });

    // ------------------------------------------------------------- rutas
    function elegirAgencia(a, centrar) {
        seleccionada = a;
        Object.keys(marcadores).forEach(function (id) {
            marcadores[id].setIcon(pin(Number(id) === a.id ? 'elegida' : ''));
        });
        marcadores[a.id].openPopup();
        if (centrar) { mapa.panTo([a.latitud, a.longitud]); }
        pintarLista();
        if (origen) { calcularRutas(); }
        else { rutasEl.innerHTML = '<p class="suave pequeno">Indique su ubicación para ver cómo llegar a <b>' + esc(a.nombre) + '</b>.</p>'; }
    }

    function calcularRutas() {
        var mi = ++pedido;
        capaRutas.clearLayers();
        rutas = [];
        rutasEl.innerHTML = '<p class="suave pequeno" role="status">Calculando rutas hacia ' + esc(seleccionada.nombre) + '…</p>';
        var url = URL_OSRM + '/route/v1/driving/' + origen.lng + ',' + origen.lat + ';' + seleccionada.longitud + ',' + seleccionada.latitud +
            '?alternatives=true&overview=full&geometries=geojson&steps=false';
        var control = new AbortController();
        var limite = window.setTimeout(function () { control.abort(); }, 15000);
        fetch(url, { signal: control.signal })
            .then(function (r) { if (!r.ok) { throw new Error('http ' + r.status); } return r.json(); })
            .then(function (j) {
                if (mi !== pedido) { return; }
                if (j.code !== 'Ok' || !j.routes || !j.routes.length) {
                    throw new Error(j.code === 'NoRoute' ? 'noroute' : 'sinrutas');
                }
                rutas = j.routes;
                dibujar();
            })
            .catch(function (e) {
                if (mi !== pedido) { return; }
                var motivo = e && e.message === 'noroute' ? 'No hay una ruta por carretera entre su ubicación y esta agencia.'
                    : (e && e.name === 'AbortError' ? 'El servicio de rutas tardó demasiado.' : 'No se pudo calcular la ruta ahora.');
                var recta = distRecta(origen, { lat: seleccionada.latitud, lng: seleccionada.longitud });
                rutasEl.innerHTML = '<p class="aviso-ruta pequeno" role="alert">' + esc(motivo) + '</p><p class="suave pequeno">Distancia en línea recta: ' + km(recta) +
                    '. <button type="button" class="boton secundario pequeno" id="reintentar">Reintentar</button></p>';
                var rb = document.getElementById('reintentar');
                if (rb) { rb.addEventListener('click', calcularRutas); }
                var linea = L.polyline([[origen.lat, origen.lng], [seleccionada.latitud, seleccionada.longitud]], { color: '#6b7a90', dashArray: '6 8', weight: 3 });
                capaRutas.addLayer(linea);
            })
            .then(function () { window.clearTimeout(limite); });
    }

    function mejor(criterio) {
        var minD = Math.min.apply(null, rutas.map(function (r) { return r.distance; }));
        var minT = Math.min.apply(null, rutas.map(function (r) { return r.duration; }));
        var idx = 0, mejorValor = Infinity;
        rutas.forEach(function (r, i) {
            var v = criterio === 'corta' ? r.distance : (criterio === 'equilibrada' ? (r.distance / minD + r.duration / minT) : r.duration);
            if (v < mejorValor) { mejorValor = v; idx = i; }
        });
        return idx;
    }

    var elegida = 0;
    function dibujar() {
        var criterio = criterioEl.value;
        if (criterio !== 'manual' || elegida >= rutas.length) { elegida = mejor(criterio === 'manual' ? 'rapida' : criterio); }
        var nombres = { rapida: 'más rápida', corta: 'más corta', equilibrada: 'equilibrada' };
        var idRapida = mejor('rapida'), idCorta = mejor('corta');
        capaRutas.clearLayers();
        rutas.forEach(function (r, i) {
            if (i === elegida) { return; }
            L.geoJSON(r.geometry, { style: { color: '#7f8fa6', weight: 5, opacity: .7 } }).on('click', function () { elegida = i; criterioEl.value = 'manual'; dibujar(); }).addTo(capaRutas);
        });
        var capaElegida = L.geoJSON(rutas[elegida].geometry, { style: { color: '#1558a8', weight: 7, opacity: .95 } }).addTo(capaRutas);
        mapa.fitBounds(capaElegida.getBounds().pad(0.2));

        var html = '<fieldset class="rutas" style="border:0;padding:0;margin:12px 0 0;display:grid;gap:8px"><legend class="pequeno suave">Rutas hacia ' + esc(seleccionada.nombre) + '</legend>';
        rutas.forEach(function (r, i) {
            var etiquetas = [];
            if (i === idRapida) { etiquetas.push('más rápida'); }
            if (i === idCorta) { etiquetas.push('más corta'); }
            html += '<label class="ruta-opcion"><input type="radio" name="ruta" value="' + i + '"' + (i === elegida ? ' checked' : '') + '>' +
                '<span class="etiqueta-ruta">Ruta ' + (i + 1) + '<small>' + (etiquetas.length ? esc(etiquetas.join(' y ')) : 'alternativa') + '</small></span>' +
                '<span><b>' + tiempo(r.duration) + '</b><small>' + km(r.distance) + '</small></span></label>';
        });
        html += '</fieldset>';
        if (rutas.length === 1) { html += '<p class="suave pequeno">Solo existe una ruta por carretera para este trayecto.</p>'; }
        else if (criterio !== 'manual') { html += '<p class="suave pequeno">Se muestra la ruta ' + nombres[criterio] + '. Puede elegir otra.</p>'; }
        rutasEl.innerHTML = html;
        rutasEl.querySelectorAll('input[name="ruta"]').forEach(function (inp) {
            inp.addEventListener('change', function () { elegida = Number(inp.value); criterioEl.value = 'manual'; dibujar(); });
        });
    }

    criterioEl.addEventListener('change', function () { if (rutas.length) { if (criterioEl.value !== 'manual') { elegida = 0; } dibujar(); } });

    cargar();
})();
