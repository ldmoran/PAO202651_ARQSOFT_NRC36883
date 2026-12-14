/* EurekaBank - comportamiento comun. Sin scripts en linea (la politica CSP solo permite este archivo). */
(function () {
    'use strict';

    var meta = document.querySelector('meta[name="csrf-token"]');
    window.EB = { csrf: meta ? meta.content : '' };

    // Selectores que envian su formulario al cambiar (filtros)
    document.querySelectorAll('select[data-autoenviar]').forEach(function (s) {
        s.addEventListener('change', function () { s.form.submit(); });
    });

    // Confirmaciones antes de acciones delicadas
    document.addEventListener('click', function (ev) {
        var b = ev.target.closest('[data-confirmar]');
        if (b && b.getAttribute('data-confirmar')) {
            if (!window.confirm(b.getAttribute('data-confirmar'))) { ev.preventDefault(); }
        }
        if (ev.target.closest('[data-imprimir]')) { window.print(); }
    });

    // Un solo envio por formulario: evita cobros o altas dobles por doble clic
    document.querySelectorAll('form[data-una-vez]').forEach(function (f) {
        f.addEventListener('submit', function (ev) {
            if (f.dataset.enviado === '1') { ev.preventDefault(); return; }
            window.setTimeout(function () {
                if (ev.defaultPrevented) { return; }
                f.dataset.enviado = '1';
                f.querySelectorAll('button[type="submit"]').forEach(function (b) { b.disabled = true; });
            }, 0);
        });
    });

    // Titular de la cuenta destino antes de transferir
    var destino = document.getElementById('titular-destino') && document.querySelector('[data-titular]');
    if (destino) {
        var salida = document.getElementById('titular-destino');
        var url = destino.getAttribute('data-titular');
        var temporizador = null;
        var consultar = function () {
            var n = destino.value.trim();
            if (!/^[0-9]{6,20}$/.test(n)) {
                salida.textContent = 'Escriba el número y verá el titular antes de enviar.';
                salida.className = 'ayuda';
                return;
            }
            fetch(url + '?cuenta=' + encodeURIComponent(n), { headers: { 'Accept': 'application/json', 'X-CSRF-Token': window.EB.csrf }, credentials: 'same-origin' })
                .then(function (r) { return r.json().then(function (j) { return { ok: r.ok, j: j }; }); })
                .then(function (res) {
                    if (res.ok) { salida.textContent = 'Titular: ' + res.j.titular; salida.className = 'ayuda'; }
                    else { salida.textContent = res.j.error || 'No se encontró la cuenta.'; salida.className = 'ayuda debito'; }
                })
                .catch(function () { salida.textContent = 'No se pudo consultar el titular. Verifique el número antes de enviar.'; salida.className = 'ayuda'; });
        };
        destino.addEventListener('input', function () { window.clearTimeout(temporizador); temporizador = window.setTimeout(consultar, 350); });
        if (destino.value) { consultar(); }
    }
})();
