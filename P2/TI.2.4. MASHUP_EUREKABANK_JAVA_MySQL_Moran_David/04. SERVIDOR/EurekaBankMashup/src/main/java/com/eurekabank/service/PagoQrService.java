package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.ComercioIdentificado;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.PagoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.integration.QRGenerator;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.EstadoPago;
import com.eurekabank.model.Enums.TipoMovimiento;
import com.eurekabank.model.Establecimiento;
import com.eurekabank.model.Pago;
import com.eurekabank.repository.Repositorios.CodigosQr;
import com.eurekabank.repository.Repositorios.Cuentas;
import com.eurekabank.repository.Repositorios.Pagos;
import com.eurekabank.util.Validacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Pagos mediante codigo QR a establecimientos (RF11 a RF21). Reglas de negocio RN01 a RN12 del taller:
 * la identificacion del comercio NO autoriza el pago; el cliente debe revisar y confirmar, y el debito del cliente
 * y el credito del comercio se confirman juntos o no se confirma ninguno (transaccion ACID).
 */
public class PagoQrService {

    private static final Pattern CLAVE = Pattern.compile("^[A-Za-z0-9\\-]{16,64}$");

    /** Datos que se muestran en la pantalla "revise y confirme" antes de mover dinero. */
    public record Revision(ComercioIdentificado comercio, CuentaVista cuenta, BigDecimal importe,
                           BigDecimal saldoDespues) {
        public ComercioIdentificado getComercio() { return comercio; }
        public CuentaVista getCuenta() { return cuenta; }
        public BigDecimal getImporte() { return importe; }
        public BigDecimal getSaldoDespues() { return saldoDespues; }
    }

    // ---------------------------------------------------------------------------------------- identificar
    /** RF13 y RF14: del contenido del QR al comercio (RN02 a RN04). */
    public ComercioIdentificado identificar(String contenidoQr) {
        String token = QRGenerator.extraerToken(contenidoQr)
                .orElseThrow(() -> new NegocioException("QR", "El código no tiene el formato de EurekaBank."));
        return JpaUtil.lectura(em -> {
            CodigoQr qr = cargarQrValido(em, token);
            Establecimiento e = qr.getEstablecimiento();
            return new ComercioIdentificado(token, e.getId(), e.getNombre(), e.getDireccion(), e.getRuc());
        });
    }

    // ------------------------------------------------------------------------------------------- revisar
    /** Valida importe y cuenta (RN05 a RN10) sin mover dinero; devuelve lo que se mostrara para confirmar. */
    public Revision revisar(SesionUsuario sesion, String contenidoQr, Long idCuentaOrigen, BigDecimal importe) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String token = QRGenerator.extraerToken(contenidoQr)
                .orElseThrow(() -> new NegocioException("QR", "El código no tiene el formato de EurekaBank."));
        return JpaUtil.lectura(em -> {
            CodigoQr qr = cargarQrValido(em, token);
            Establecimiento e = qr.getEstablecimiento();
            Cuenta origen = new Cuentas(em).porId(idCuentaOrigen)
                    .orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
            validarOrigen(origen, e.getCuentaReceptora(), sesion.idCliente(), valor);
            ComercioIdentificado c = new ComercioIdentificado(token, e.getId(), e.getNombre(), e.getDireccion(), e.getRuc());
            return new Revision(c, Mapeo.cuenta(origen), valor, origen.getSaldo().subtract(valor));
        });
    }

    // ------------------------------------------------------------------------------------------ procesar
    /**
     * RF17 y RF18. Una sola transaccion: bloquea ambas cuentas (en orden de id), revalida todo con los datos
     * bloqueados, debita, acredita, registra el pago, los dos movimientos y la auditoria.
     * Si algo falla, no queda nada a medias. Repetir la misma clave de idempotencia devuelve el mismo pago (RN11).
     */
    public PagoVista procesar(SesionUsuario sesion, String contenidoQr, Long idCuentaOrigen, BigDecimal importe,
                              String claveIdempotencia, String ip) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String token = QRGenerator.extraerToken(contenidoQr)
                .orElseThrow(() -> new NegocioException("QR", "El código no tiene el formato de EurekaBank."));
        if (claveIdempotencia == null || !CLAVE.matcher(claveIdempotencia).matches()) {
            throw new NegocioException("CLAVE", "La solicitud de pago no es válida. Vuelva a iniciar el pago.");
        }
        try {
            return JpaUtil.transaccion(em -> ejecutar(em, sesion, token, idCuentaOrigen, valor, claveIdempotencia, ip));
        } catch (RuntimeException e) {
            // Dos solicitudes simultaneas con la misma clave: la segunda choca con la restriccion unica; se devuelve el pago ya creado.
            if (esViolacionUnica(e)) {
                Optional<PagoVista> existente = JpaUtil.lectura(em -> new Pagos(em).porClave(claveIdempotencia)
                        .filter(p -> p.getCliente().getId().equals(sesion.idCliente())).map(Mapeo::pago));
                if (existente.isPresent()) {
                    return existente.get();
                }
            }
            throw e;
        }
    }

    private PagoVista ejecutar(EntityManager em, SesionUsuario sesion, String token, Long idCuentaOrigen, BigDecimal valor,
                               String clave, String ip) {
        // Repetir la solicitud (doble clic, recarga, reintento de red) devuelve el pago ya hecho, aunque el QR ya no este vigente.
        Optional<Pago> yaProcesado = new Pagos(em).porClave(clave);
        if (yaProcesado.isPresent()) {
            return pagoPropio(yaProcesado.get(), sesion);
        }
        CodigoQr qr = cargarQrValido(em, token);
        Establecimiento comercio = qr.getEstablecimiento();
        Cuentas cuentas = new Cuentas(em);
        Long idReceptora = comercio.getCuentaReceptora().getId();
        if (idCuentaOrigen.equals(idReceptora)) {
            throw new NegocioException("CUENTA", "No puede pagarse a su propia cuenta.");
        }

        // Verifica que la cuenta es del cliente ANTES de bloquear (no se bloquean cuentas ajenas).
        Long titular = cuentas.idClienteDe(idCuentaOrigen).orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
        if (!titular.equals(sesion.idCliente())) {
            throw new NegocioException("CUENTA", CuentaService.NO_ES_SUYA);
        }

        // Bloqueo en orden de id: evita interbloqueos entre pagos simultaneos.
        Cuenta primera = cuentas.porIdBloqueando(Math.min(idCuentaOrigen, idReceptora)).orElseThrow();
        Cuenta segunda = cuentas.porIdBloqueando(Math.max(idCuentaOrigen, idReceptora)).orElseThrow();
        Cuenta origen = primera.getId().equals(idCuentaOrigen) ? primera : segunda;
        Cuenta receptora = origen == primera ? segunda : primera;

        // RN11: con las cuentas ya bloqueadas, si esta clave ya genero un pago, se devuelve ese mismo.
        Optional<Pago> previo = new Pagos(em).porClave(clave);
        if (previo.isPresent()) {
            return pagoPropio(previo.get(), sesion);
        }

        validarOrigen(origen, receptora, sesion.idCliente(), valor);

        OperacionService.debitar(origen, valor);
        OperacionService.acreditar(receptora, valor);

        Pago pago = new Pago();
        pago.setReferencia("EB-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        pago.setCliente(origen.getCliente());
        pago.setCuentaOrigen(origen);
        pago.setEstablecimiento(comercio);
        pago.setCodigoQr(qr);
        pago.setImporte(valor);
        pago.setMoneda(origen.getMoneda());
        pago.setEstado(EstadoPago.COMPLETADO);
        pago.setClaveIdempotencia(clave);
        pago.setFechaPago(LocalDateTime.now());
        new Pagos(em).guardar(pago);
        em.flush();

        String detalle = "Pago QR " + pago.getReferencia() + " - " + comercio.getNombre();
        OperacionService.asentar(em, origen, TipoMovimiento.PAGO_QR_SALIDA, valor, detalle, pago.getId());
        OperacionService.asentar(em, receptora, TipoMovimiento.PAGO_QR_ENTRADA, valor,
                "Cobro QR " + pago.getReferencia() + " - " + sesion.nombreCompleto(), pago.getId());
        OperacionService.auditar(em, sesion, "PAGO_QR", pago.getReferencia() + " " + origen.getNumeroCuenta()
                + " -> " + receptora.getNumeroCuenta() + " " + valor, ip);
        return Mapeo.pago(pago);
    }

    /** Una clave de idempotencia solo puede devolver el pago de quien la creo. */
    private static PagoVista pagoPropio(Pago p, SesionUsuario sesion) {
        if (!p.getCliente().getId().equals(sesion.idCliente())) {
            throw new NegocioException("CLAVE", "La solicitud de pago no es válida. Vuelva a iniciar el pago.");
        }
        return Mapeo.pago(p);
    }

    // --------------------------------------------------------------------------- comprobante e historial
    /** RF19. Un cliente solo ve sus propios comprobantes; el administrador puede ver cualquiera. */
    public PagoVista comprobante(SesionUsuario sesion, String referencia) {
        String ref = referencia == null ? "" : referencia.trim();
        return JpaUtil.lectura(em -> {
            Pago p = new Pagos(em).porReferencia(ref)
                    .orElseThrow(() -> new NegocioException("PAGO", "El comprobante no existe o no le pertenece."));
            if (!sesion.esAdmin() && !p.getCliente().getId().equals(sesion.idCliente())) {
                throw new NegocioException("PAGO", "El comprobante no existe o no le pertenece.");
            }
            return Mapeo.pago(p);
        });
    }

    /** RF20. */
    public List<PagoVista> historial(Long idCliente) {
        return JpaUtil.lectura(em -> new Pagos(em).delCliente(idCliente, 100).stream().map(Mapeo::pago).toList());
    }

    public List<PagoVista> recientes(int maximo) {
        return JpaUtil.lectura(em -> new Pagos(em).recientes(maximo).stream().map(Mapeo::pago).toList());
    }

    // ------------------------------------------------------------------------------------------ anulacion
    /**
     * RF21: reversion autorizada y auditada. Solo el administrador; el comercio debe tener saldo para devolver.
     * Genera los movimientos inversos y deja el pago ANULADO con su motivo.
     */
    public PagoVista anular(SesionUsuario admin, String referencia, String motivo, String ip) {
        if (!admin.esAdmin()) {
            throw new NegocioException("PERMISO", "Solo un administrador puede anular pagos.");
        }
        String razon = Validacion.texto(motivo, "Motivo de la anulación", 5, 200);
        return JpaUtil.transaccion(em -> {
            Pago p = new Pagos(em).porReferencia(referencia == null ? "" : referencia.trim())
                    .orElseThrow(() -> new NegocioException("PAGO", "El pago no existe."));
            Cuentas cuentas = new Cuentas(em);
            Long idOrigen = p.getCuentaOrigen().getId();
            Long idReceptora = p.getEstablecimiento().getCuentaReceptora().getId();
            Cuenta primera = cuentas.porIdBloqueando(Math.min(idOrigen, idReceptora)).orElseThrow();
            Cuenta segunda = cuentas.porIdBloqueando(Math.max(idOrigen, idReceptora)).orElseThrow();
            Cuenta origen = primera.getId().equals(idOrigen) ? primera : segunda;
            Cuenta receptora = origen == primera ? segunda : primera;
            // El estado se lee DESPUES de bloquear las cuentas: dos anulaciones simultaneas no devuelven el dinero dos veces.
            em.refresh(p);
            if (p.getEstado() != EstadoPago.COMPLETADO) {
                throw new NegocioException("PAGO", "Solo se pueden anular pagos completados (estado actual: " + p.getEstado() + ").");
            }
            if (receptora.getSaldo().compareTo(p.getImporte()) < 0) {
                throw new NegocioException("SALDO", "El comercio no tiene saldo suficiente para devolver el importe.");
            }
            receptora.debitar(p.getImporte());
            OperacionService.acreditar(origen, p.getImporte());
            OperacionService.asentar(em, receptora, TipoMovimiento.REVERSO_PAGO_QR_SALIDA, p.getImporte(),
                    "Reverso del pago " + p.getReferencia(), p.getId());
            OperacionService.asentar(em, origen, TipoMovimiento.REVERSO_PAGO_QR_ENTRADA, p.getImporte(),
                    "Reverso del pago " + p.getReferencia(), p.getId());
            p.setEstado(EstadoPago.ANULADO);
            p.setFechaAnulacion(LocalDateTime.now());
            p.setMotivoAnulacion(razon);
            OperacionService.auditar(em, admin, "PAGO_ANULADO", p.getReferencia() + " " + p.getImporte() + " - " + razon, ip);
            return Mapeo.pago(p);
        });
    }

    // ------------------------------------------------------------------------------------ reglas comunes
    /** RN02, RN03 y RN04: el QR debe existir, estar vigente y su comercio y cuenta receptora activos. */
    private CodigoQr cargarQrValido(EntityManager em, String token) {
        CodigoQr qr = new CodigosQr(em).porToken(token)
                .orElseThrow(() -> new NegocioException("QR_INEXISTENTE", "Código QR no reconocido."));
        if (!qr.estaVigente(LocalDateTime.now())) {
            throw new NegocioException("QR_INACTIVO", "Este código QR está inactivo o venció.");
        }
        Establecimiento e = qr.getEstablecimiento();
        if (!e.estaActivo() || !e.getCuentaReceptora().estaActiva()) {
            throw new NegocioException("COMERCIO_INACTIVO", "El comercio no está habilitado para recibir pagos.");
        }
        return qr;
    }

    /** RN05 a RN10 (sobre las cuentas ya cargadas). */
    private void validarOrigen(Cuenta origen, Cuenta receptora, Long idCliente, BigDecimal valor) {
        if (!origen.getCliente().getId().equals(idCliente)) {
            throw new NegocioException("CUENTA", CuentaService.NO_ES_SUYA);
        }
        if (!origen.estaActiva()) {
            throw new NegocioException("CUENTA_INACTIVA", "La cuenta seleccionada no está activa.");
        }
        if (!receptora.estaActiva()) {
            throw new NegocioException("COMERCIO_INACTIVO", "La cuenta del comercio no está activa.");
        }
        if (!origen.getMoneda().equals(receptora.getMoneda())) {
            throw new NegocioException("MONEDA", "La cuenta seleccionada está en " + origen.getMoneda()
                    + " y el comercio cobra en " + receptora.getMoneda() + ". Elija una cuenta de la misma moneda.");
        }
        if (origen.getSaldo().compareTo(valor) < 0) {
            throw new NegocioException("SALDO", "Saldo insuficiente: su saldo disponible es " + origen.getMoneda() + " "
                    + origen.getSaldo().toPlainString() + ".");
        }
    }

    private static boolean esViolacionUnica(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            String nombre = t.getClass().getSimpleName();
            String mensaje = t.getMessage() == null ? "" : t.getMessage().toLowerCase();
            if (nombre.contains("ConstraintViolation") || nombre.contains("DuplicateKey")
                    || mensaje.contains("duplicate") || mensaje.contains("unique")) {
                return true;
            }
            if (t instanceof PersistenceException && t.getCause() == null) {
                return false;
            }
        }
        return false;
    }
}
