package com.eurekabank.config;

import com.eurekabank.model.Agencia;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.EstadoAgencia;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.model.Enums.TipoMovimiento;
import com.eurekabank.model.Establecimiento;
import com.eurekabank.model.Movimiento;
import com.eurekabank.model.Usuario;
import com.eurekabank.repository.Repositorios.Clientes;
import com.eurekabank.security.PasswordHasher;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.logging.Logger;

/**
 * Datos de demostracion para probar la aplicacion sin MySQL (base H2 en memoria). Solo se cargan con
 * MASHUP_DEMO=true y la base vacia. En MySQL se usan los scripts de 03. BDD, que traen los mismos datos.
 *
 * Usuarios de prueba (contrasenas de demostracion, no de produccion):
 *   admin / Admin2026!    jperez / Eureka2026!    mgomez / Eureka2026!
 */
public final class DatosDemo {

    private static final Logger LOG = Logger.getLogger(DatosDemo.class.getName());
    public static final String CLAVE_CLIENTES = "Eureka2026!";
    public static final String CLAVE_ADMIN = "Admin2026!";
    /** Mismo token que el ejemplo del taller. */
    public static final String TOKEN_LOS_ANDES = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";

    private DatosDemo() {
    }

    public static void cargarSiVacio() {
        JpaUtil.ejecutarEnTransaccion(em -> {
            if (new Clientes(em).contar() > 0) {
                return;
            }
            String hashClientes = PasswordHasher.hash(CLAVE_CLIENTES);
            String hashAdmin = PasswordHasher.hash(CLAVE_ADMIN);

            Cliente admin = cliente(em, "1700000001", "Administrador", "EurekaBank", "admin@eurekabank.com", "022345600");
            usuario(em, admin, "admin", hashAdmin, Rol.ADMIN);
            cuenta(em, admin, "22000000001", "CORRIENTE", "USD", "0.00");

            Cliente juan = cliente(em, "1712345678", "Juan", "Pérez", "juan@gmail.com", "0991234567");
            usuario(em, juan, "jperez", hashClientes, Rol.CLIENTE);
            cuenta(em, juan, "22000012345", "AHORROS", "USD", "2500.00");
            cuenta(em, juan, "22000012346", "CORRIENTE", "USD", "500.00");
            cuenta(em, juan, "22000012347", "AHORROS", "EUR", "300.00");

            Cliente maria = cliente(em, "1723456789", "María", "Gómez", "maria@gmail.com", "0987654321");
            usuario(em, maria, "mgomez", hashClientes, Rol.CLIENTE);
            cuenta(em, maria, "22000054321", "AHORROS", "USD", "800.00");

            Cliente titularLosAndes = cliente(em, "1799999999001", "Supermercado Los Andes", "(Comercio)", "pagos@losandes.example", "022345678");
            Cuenta receptora = cuenta(em, titularLosAndes, "99000012345", "CORRIENTE", "USD", "1000.00");
            Establecimiento losAndes = comercio(em, "Supermercado Los Andes", "1799999999001", "Av. Amazonas N24-15, Quito", receptora);
            qr(em, losAndes, TOKEN_LOS_ANDES);

            Cliente titularCafe = cliente(em, "1790000000001", "Cafetería Monster", "(Comercio)", "hola@cafemonster.example", "022999000");
            Cuenta receptoraCafe = cuenta(em, titularCafe, "99000012346", "CORRIENTE", "USD", "0.00");
            Establecimiento cafe = comercio(em, "Cafetería Monster", "1790000000001", "Plaza Foch, Quito", receptoraCafe);
            qr(em, cafe, "7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55");

            agencia(em, "AGE001", "Agencia EurekaBank Centro", "Centro de Quito", "Quito", "Pichincha", "022345678",
                    "centro@eurekabank.com", "-0.2201640", "-78.5123270", "Lunes a viernes 09:00-17:00", "Cajeros, depósitos, retiros, créditos", EstadoAgencia.ACTIVA);
            agencia(em, "AGE002", "Agencia EurekaBank Norte", "Sector norte de Quito", "Quito", "Pichincha", "022345679",
                    "norte@eurekabank.com", "-0.1518200", "-78.4841200", "Lunes a viernes 09:00-17:00", "Cajeros, depósitos, retiros, atención al cliente", EstadoAgencia.ACTIVA);
            agencia(em, "AGE003", "Agencia EurekaBank Valle", "Sector del Valle de Los Chillos", "Quito", "Pichincha", "022345680",
                    "valle@eurekabank.com", "-0.2920000", "-78.4590000", "Lunes a viernes 09:00-17:00", "Cajeros, depósitos, retiros, créditos", EstadoAgencia.ACTIVA);
            agencia(em, "AGE004", "Agencia EurekaBank Sur", "Quitumbe, sur de Quito", "Quito", "Pichincha", "022345681",
                    "sur@eurekabank.com", "-0.2985000", "-78.5493000", "Lunes a viernes 09:00-17:00", "Cajeros, depósitos, retiros", EstadoAgencia.ACTIVA);
            agencia(em, "AGE005", "Agencia EurekaBank Cumbayá", "Cumbayá, Quito", "Quito", "Pichincha", "022345682",
                    "cumbaya@eurekabank.com", "-0.2003000", "-78.4263000", "Lunes a sábado 09:00-18:00", "Cajeros, depósitos, retiros, créditos, inversiones", EstadoAgencia.ACTIVA);
            agencia(em, "AGE006", "Agencia EurekaBank Guayaquil", "Centro de Guayaquil", "Guayaquil", "Guayas", "042345600",
                    "guayaquil@eurekabank.com", "-2.1894000", "-79.8891000", "Lunes a viernes 09:00-17:00", "Cajeros, depósitos, retiros", EstadoAgencia.ACTIVA);
            agencia(em, "AGE007", "Agencia EurekaBank Cuenca (cerrada)", "Centro histórico de Cuenca", "Cuenca", "Azuay", "072345600",
                    "cuenca@eurekabank.com", "-2.9001000", "-79.0059000", "Cerrada temporalmente", "—", EstadoAgencia.INACTIVA);
            LOG.info("Datos de demostración cargados. Usuarios: admin, jperez, mgomez.");
        });
    }

    private static Cliente cliente(EntityManager em, String ident, String nombre, String apellido, String correo, String tel) {
        Cliente c = new Cliente();
        c.setIdentificacion(ident);
        c.setNombre(nombre);
        c.setApellido(apellido);
        c.setCorreo(correo);
        c.setTelefono(tel);
        em.persist(c);
        return c;
    }

    private static void usuario(EntityManager em, Cliente c, String username, String hash, Rol rol) {
        Usuario u = new Usuario();
        u.setCliente(c);
        u.setUsername(username);
        u.setPasswordHash(hash);
        u.setRol(rol);
        em.persist(u);
    }

    private static Cuenta cuenta(EntityManager em, Cliente c, String numero, String tipo, String moneda, String saldo) {
        Cuenta cu = new Cuenta();
        cu.setCliente(c);
        cu.setNumeroCuenta(numero);
        cu.setTipo(tipo);
        cu.setMoneda(moneda);
        BigDecimal valor = new BigDecimal(saldo);
        cu.setSaldo(valor);
        em.persist(cu);
        if (valor.signum() > 0) {
            Movimiento m = new Movimiento();
            m.setCuenta(cu);
            m.setTipo(TipoMovimiento.DEPOSITO);
            m.setValor(valor);
            m.setDescripcion("Depósito inicial de prueba");
            m.setSaldoResultante(valor);
            em.persist(m);
        }
        return cu;
    }

    private static Establecimiento comercio(EntityManager em, String nombre, String ruc, String direccion, Cuenta receptora) {
        Establecimiento e = new Establecimiento();
        e.setNombre(nombre);
        e.setRuc(ruc);
        e.setDireccion(direccion);
        e.setCuentaReceptora(receptora);
        em.persist(e);
        return e;
    }

    private static void qr(EntityManager em, Establecimiento e, String token) {
        CodigoQr q = new CodigoQr();
        q.setEstablecimiento(e);
        q.setToken(token);
        q.setFechaExpiracion(LocalDateTime.now().plusYears(1));
        em.persist(q);
    }

    private static void agencia(EntityManager em, String codigo, String nombre, String direccion, String ciudad, String provincia,
                                String telefono, String correo, String lat, String lon, String horario, String servicios,
                                EstadoAgencia estado) {
        Agencia a = new Agencia();
        a.setCodigo(codigo);
        a.setNombre(nombre);
        a.setDireccion(direccion);
        a.setCiudad(ciudad);
        a.setProvincia(provincia);
        a.setTelefono(telefono);
        a.setCorreo(correo);
        a.setLatitud(new BigDecimal(lat));
        a.setLongitud(new BigDecimal(lon));
        a.setHorario(horario);
        a.setServicios(servicios);
        a.setEstado(estado);
        em.persist(a);
    }
}
