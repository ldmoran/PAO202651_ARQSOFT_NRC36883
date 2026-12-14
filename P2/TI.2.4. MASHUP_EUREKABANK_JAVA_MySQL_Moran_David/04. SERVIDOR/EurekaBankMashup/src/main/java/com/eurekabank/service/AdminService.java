package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.ClienteVista;
import com.eurekabank.dto.Vistas.EstablecimientoVista;
import com.eurekabank.dto.Vistas.ResumenAdmin;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.integration.QRGenerator;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.EstadoRegistro;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.model.Enums.TipoMovimiento;
import com.eurekabank.model.Establecimiento;
import com.eurekabank.model.Usuario;
import com.eurekabank.repository.Repositorios.Agencias;
import com.eurekabank.repository.Repositorios.Clientes;
import com.eurekabank.repository.Repositorios.CodigosQr;
import com.eurekabank.repository.Repositorios.Cuentas;
import com.eurekabank.repository.Repositorios.Establecimientos;
import com.eurekabank.repository.Repositorios.Pagos;
import com.eurekabank.repository.Repositorios.Usuarios;
import com.eurekabank.security.PasswordHasher;
import com.eurekabank.util.Validacion;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tareas del administrador: clientes, comercios (RF11, RF12) y resumen del sistema. Todo queda auditado. */
public class AdminService {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    public ResumenAdmin resumen() {
        return JpaUtil.lectura(em -> new ResumenAdmin(new Clientes(em).contar(), new Cuentas(em).contar(),
                new Establecimientos(em).contar(), new Agencias(em).contar(), new Pagos(em).contarCompletados(),
                new Pagos(em).sumaCompletados()));
    }

    // ------------------------------------------------------------------------------------------- clientes
    public List<ClienteVista> clientes() {
        return JpaUtil.lectura(em -> {
            Usuarios usuarios = new Usuarios(em);
            Cuentas cuentas = new Cuentas(em);
            return new Clientes(em).listar().stream().map(c -> {
                Optional<Usuario> u = usuarios.porCliente(c.getId());
                return new ClienteVista(c.getId(), c.getIdentificacion(), c.getNombreCompleto(), c.getCorreo(),
                        c.getTelefono(), u.map(Usuario::getUsername).orElse("—"),
                        u.map(x -> x.getRol().name()).orElse("—"), u.map(Usuario::isActivo).orElse(false),
                        cuentas.porCliente(c.getId()).size());
            }).toList();
        });
    }

    /** Registro publico: el propio cliente se da de alta (siempre rol CLIENTE, cuenta de ahorros en USD con saldo cero). */
    public ClienteVista registrarse(String identificacion, String nombre, String apellido, String correo, String telefono,
                                    String username, String clave, String ip) {
        return crearCliente(null, identificacion, nombre, apellido, correo, telefono, username, clave, Rol.CLIENTE,
                "AHORROS", "USD", null, ip);
    }

    /** Crea cliente + usuario + primera cuenta (con deposito inicial opcional) en una sola transaccion. */
    public ClienteVista crearCliente(SesionUsuario admin, String identificacion, String nombre, String apellido,
                                     String correo, String telefono, String username, String clave, Rol rol,
                                     String tipoCuenta, String moneda, BigDecimal depositoInicial, String ip) {
        String ident = Validacion.identificacion(identificacion, "Identificación");
        String nom = Validacion.texto(nombre, "Nombre", 2, 80);
        String ape = Validacion.texto(apellido, "Apellido", 2, 80);
        String mail = Validacion.correo(correo);
        String tel = Validacion.telefonoOpcional(telefono);
        String user = Validacion.usuario(username);
        String problema = PasswordHasher.validarPolitica(clave);
        if (problema != null) {
            throw new NegocioException("CLAVE", problema);
        }
        String tipo = "CORRIENTE".equalsIgnoreCase(tipoCuenta) ? "CORRIENTE" : "AHORROS";
        String mon = Validacion.moneda(moneda == null || moneda.isBlank() ? "USD" : moneda);
        BigDecimal inicial = depositoInicial == null ? BigDecimal.ZERO : depositoInicial;
        if (inicial.signum() < 0) {
            throw new NegocioException("IMPORTE", "El depósito inicial no puede ser negativo.");
        }
        if (inicial.signum() > 0) {
            inicial = Validacion.validarImporte(inicial);
        }
        final BigDecimal deposito = inicial.setScale(2);
        String hash = PasswordHasher.hash(clave); // fuera de la transaccion: BCrypt es lento a proposito

        return JpaUtil.transaccion(em -> {
            if (new Clientes(em).existeIdentificacion(ident)) {
                throw new NegocioException("DUPLICADO", "Ya existe un cliente con esa identificación.");
            }
            if (new Clientes(em).existeCorreo(mail)) {
                throw new NegocioException("DUPLICADO", "Ya existe un cliente con ese correo.");
            }
            if (new Usuarios(em).existeUsername(user)) {
                throw new NegocioException("DUPLICADO", "Ese nombre de usuario ya está en uso.");
            }
            Cliente c = new Cliente();
            c.setIdentificacion(ident);
            c.setNombre(nom);
            c.setApellido(ape);
            c.setCorreo(mail);
            c.setTelefono(tel);
            new Clientes(em).guardar(c);

            Usuario u = new Usuario();
            u.setCliente(c);
            u.setUsername(user);
            u.setPasswordHash(hash);
            u.setRol(rol == null ? Rol.CLIENTE : rol);
            new Usuarios(em).guardar(u);

            Cuenta cuenta = nuevaCuenta(em, c, "22", tipo, mon);
            if (deposito.signum() > 0) {
                cuenta.acreditar(deposito);
                OperacionService.asentar(em, cuenta, TipoMovimiento.DEPOSITO, deposito, "Depósito de apertura", null);
            }
            OperacionService.auditar(em, admin, "CLIENTE_CREADO", user + " / cuenta " + cuenta.getNumeroCuenta(), ip);
            return new ClienteVista(c.getId(), ident, c.getNombreCompleto(), mail, tel, user, u.getRol().name(), true, 1);
        });
    }

    // -------------------------------------------------------------------------------------- establecimientos
    public List<EstablecimientoVista> establecimientos() {
        return JpaUtil.lectura(em -> {
            CodigosQr qrs = new CodigosQr(em);
            return new Establecimientos(em).listar().stream().map(e -> vista(e, qrs.vigenteDe(e.getId()).orElse(null))).toList();
        });
    }

    /** RF11 y RF12: registra el comercio, le crea su cuenta receptora y genera su QR unico. */
    public EstablecimientoVista registrarEstablecimiento(SesionUsuario admin, String nombre, String ruc, String direccion,
                                                         String telefono, String correo, int diasValidezQr, String ip) {
        String nom = Validacion.texto(nombre, "Nombre del comercio", 3, 120);
        String id = Validacion.identificacion(ruc, "RUC");
        String dir = Validacion.textoOpcional(direccion, "Dirección", 200);
        String tel = Validacion.telefonoOpcional(telefono);
        String mail = Validacion.correoOpcional(correo);
        int dias = Math.min(Math.max(diasValidezQr, 1), 3650);
        return JpaUtil.transaccion(em -> {
            if (new Establecimientos(em).existeRuc(id) || new Clientes(em).existeIdentificacion(id)) {
                throw new NegocioException("DUPLICADO", "Ya existe un comercio o cliente con ese RUC.");
            }
            String correoComercio = mail != null ? mail : id + "@comercios.eurekabank.invalid";
            if (new Clientes(em).existeCorreo(correoComercio)) {
                throw new NegocioException("DUPLICADO", "Ya existe un cliente con ese correo.");
            }
            // El comercio es un titular comercial: tiene su propia ficha de cliente y su cuenta receptora.
            Cliente titular = new Cliente();
            titular.setIdentificacion(id);
            titular.setNombre(nom.length() > 80 ? nom.substring(0, 80) : nom);
            titular.setApellido("(Comercio)");
            titular.setCorreo(correoComercio);
            titular.setTelefono(tel);
            new Clientes(em).guardar(titular);
            Cuenta receptora = nuevaCuenta(em, titular, "99", "CORRIENTE", "USD");

            Establecimiento e = new Establecimiento();
            e.setNombre(nom);
            e.setRuc(id);
            e.setDireccion(dir);
            e.setTelefono(tel);
            e.setCorreo(mail);
            e.setCuentaReceptora(receptora);
            new Establecimientos(em).guardar(e);
            CodigoQr qr = nuevoQr(em, e, dias);
            OperacionService.auditar(em, admin, "COMERCIO_REGISTRADO", nom + " RUC " + id, ip);
            return vista(e, qr);
        });
    }

    /** Anula el QR anterior (por ejemplo si se extravio o se copio) y emite uno nuevo. */
    public EstablecimientoVista regenerarQr(SesionUsuario admin, Long idEstablecimiento, int diasValidez, String ip) {
        int dias = Math.min(Math.max(diasValidez, 1), 3650);
        return JpaUtil.transaccion(em -> {
            Establecimiento e = new Establecimientos(em).porId(idEstablecimiento)
                    .orElseThrow(() -> new NegocioException("El comercio no existe."));
            for (CodigoQr viejo : new CodigosQr(em).activosDe(e.getId())) {
                viejo.setEstado(EstadoRegistro.INACTIVO);
            }
            CodigoQr nuevo = nuevoQr(em, e, dias);
            OperacionService.auditar(em, admin, "QR_REGENERADO", e.getNombre(), ip);
            return vista(e, nuevo);
        });
    }

    public void cambiarEstadoEstablecimiento(SesionUsuario admin, Long id, boolean activo, String ip) {
        JpaUtil.ejecutarEnTransaccion(em -> {
            Establecimiento e = new Establecimientos(em).porId(id).orElseThrow(() -> new NegocioException("El comercio no existe."));
            e.setEstado(activo ? EstadoRegistro.ACTIVO : EstadoRegistro.INACTIVO);
            OperacionService.auditar(em, admin, activo ? "COMERCIO_HABILITADO" : "COMERCIO_DESHABILITADO", e.getNombre(), ip);
        });
    }

    /** Imagen PNG del QR vigente del comercio, lista para imprimir. */
    public byte[] imagenQr(Long idEstablecimiento, int lado) {
        String token = JpaUtil.lectura(em -> new CodigosQr(em).vigenteDe(idEstablecimiento)
                .orElseThrow(() -> new NegocioException("El comercio no tiene un código QR activo.")).getToken());
        return QRGenerator.png(QRGenerator.contenidoPara(token), Math.min(Math.max(lado, 200), 1000));
    }

    // -------------------------------------------------------------------------------------------- internos
    private CodigoQr nuevoQr(EntityManager em, Establecimiento e, int dias) {
        CodigoQr qr = new CodigoQr();
        qr.setEstablecimiento(e);
        qr.setToken(UUID.randomUUID().toString());
        qr.setFechaExpiracion(LocalDateTime.now().plusDays(dias));
        new CodigosQr(em).guardar(qr);
        return qr;
    }

    private EstablecimientoVista vista(Establecimiento e, CodigoQr qr) {
        return new EstablecimientoVista(e.getId(), e.getNombre(), e.getRuc(), e.getDireccion(), e.getTelefono(), e.getCorreo(),
                e.getEstado().name(), e.getCuentaReceptora().getNumeroCuenta(), qr == null ? null : qr.getToken(),
                qr == null ? null : qr.getFechaExpiracion(), qr != null && qr.estaVigente(LocalDateTime.now()));
    }

    /** Crea una cuenta con numero unico: prefijo + 9 digitos al azar (se reintenta si ya existe). */
    static Cuenta nuevaCuenta(EntityManager em, Cliente titular, String prefijo, String tipo, String moneda) {
        Cuentas repo = new Cuentas(em);
        String numero;
        int intentos = 0;
        do {
            numero = prefijo + String.format("%09d", ALEATORIO.nextInt(1_000_000_000));
            if (++intentos > 20) {
                throw new IllegalStateException("No se pudo generar un número de cuenta único");
            }
        } while (repo.existeNumero(numero));
        Cuenta c = new Cuenta();
        c.setCliente(titular);
        c.setNumeroCuenta(numero);
        c.setTipo(tipo);
        c.setMoneda(moneda);
        repo.guardar(c);
        return c;
    }
}
