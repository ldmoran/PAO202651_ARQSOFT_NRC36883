/* Lectura del codigo QR del comercio: camara o imagen. Solo identifica al comercio; el cobro se confirma despues. */
(function () {
    'use strict';

    var estado = document.getElementById('estado-lector');
    var visor = document.getElementById('lector');
    var btnCamara = document.getElementById('btn-camara');
    var btnDetener = document.getElementById('btn-detener');
    var archivo = document.getElementById('archivo-qr');
    var zonaArchivo = document.getElementById('lector-archivo');
    var lector = null;
    var camaraActiva = false;
    var ya = false;

    function mensaje(texto, error) {
        estado.textContent = texto;
        estado.className = error ? 'aviso-ruta' : 'suave';
    }

    function continuar(texto) {
        if (ya) { return; }
        var contenido = (texto || '').trim();
        if (!/^EUREKABANK\|PAY\|[0-9a-fA-F-]{36}$/.test(contenido)) {
            mensaje('Ese código no es de EurekaBank. Pruebe con el QR del comercio.', true);
            return;
        }
        ya = true;
        detener().then(function () {
            window.location.href = (document.querySelector('form[action$="/pagos/qr"]') || { action: '' }).action + '?codigo=' + encodeURIComponent(contenido);
        });
    }

    function detener() {
        if (lector && camaraActiva) {
            camaraActiva = false;
            return lector.stop().then(function () { lector.clear(); }).catch(function () { }).then(function () {
                visor.hidden = true; btnDetener.hidden = true; btnCamara.hidden = false;
            });
        }
        return Promise.resolve();
    }

    if (typeof Html5Qrcode === 'undefined') {
        mensaje('No se pudo cargar el lector de códigos. Escriba el código a mano.', true);
        btnCamara.disabled = true;
        archivo.disabled = true;
        return;
    }

    btnCamara.addEventListener('click', function () {
        if (!window.isSecureContext) {
            mensaje('El navegador solo permite la cámara en conexiones seguras (HTTPS) o en localhost. Suba una foto o escriba el código.', true);
            return;
        }
        visor.hidden = false;
        lector = lector || new Html5Qrcode('lector');
        mensaje('Apunte la cámara al código QR…', false);
        lector.start({ facingMode: 'environment' }, { fps: 10, qrbox: { width: 240, height: 240 } },
            function (texto) { continuar(texto); }, function () { })
            .then(function () { camaraActiva = true; btnCamara.hidden = true; btnDetener.hidden = false; })
            .catch(function (e) {
                visor.hidden = true;
                var nombre = (e && e.name) || '';
                if (nombre === 'NotAllowedError' || /Permission/i.test(String(e))) { mensaje('No se dio permiso para usar la cámara. Puede subir una foto del código.', true); }
                else if (nombre === 'NotFoundError') { mensaje('No se encontró ninguna cámara. Suba una foto o escriba el código.', true); }
                else { mensaje('No se pudo abrir la cámara. Suba una foto o escriba el código.', true); }
            });
    });

    btnDetener.addEventListener('click', function () { detener().then(function () { mensaje('Cámara detenida.', false); }); });

    archivo.addEventListener('change', function () {
        var f = archivo.files && archivo.files[0];
        if (!f) { return; }
        if (!/^image\//.test(f.type)) { mensaje('El archivo no es una imagen.', true); return; }
        var lectorArchivo = new Html5Qrcode('lector-archivo');
        mensaje('Leyendo la imagen…', false);
        lectorArchivo.scanFile(f, false)
            .then(function (texto) { continuar(texto); })
            .catch(function () { mensaje('No se encontró un código QR legible en la imagen.', true); })
            .then(function () { archivo.value = ''; });
    });

    window.addEventListener('pagehide', function () { detener(); });
})();
