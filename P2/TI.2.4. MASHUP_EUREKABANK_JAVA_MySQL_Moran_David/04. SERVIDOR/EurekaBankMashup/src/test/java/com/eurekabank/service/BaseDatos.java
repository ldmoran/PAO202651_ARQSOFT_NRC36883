package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.model.Establecimiento;
import com.eurekabank.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Base de las pruebas: una base H2 en memoria NUEVA (con el esquema generado por Hibernate) para cada prueba. */
abstract class BaseDatos {

    @BeforeEach
    void iniciarBase() {
        System.setProperty("MASHUP_DB_URL", "jdbc:h2:mem:eb" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        System.setProperty("MASHUP_DB_USER", "sa");
        System.setProperty("MASHUP_DB_PASSWORD", "");
        System.setProperty("MASHUP_DB_DDL", "create-drop");
        JpaUtil.cerrar();
        assertTrue(JpaUtil.iniciar(), "Hibernate debe iniciar con la base H2");
    }

    @AfterEach
    void cerrarBase() {
        JpaUtil.cerrar();
    }

    protected Cliente cliente(String identificacion, String nombre) {
        return JpaUtil.transaccion(em -> {
            Cliente c = new Cliente();
            c.setIdentificacion(identificacion);
            c.setNombre(nombre);
            c.setApellido("Prueba");
            c.setCorreo(identificacion + "@prueba.test");
            em.persist(c);
            return c;
        });
    }

    protected Cuenta cuenta(Cliente titular, String numero, String saldo, String moneda) {
        return JpaUtil.transaccion(em -> {
            Cuenta c = new Cuenta();
            c.setCliente(em.getReference(Cliente.class, titular.getId()));
            c.setNumeroCuenta(numero);
            c.setTipo("AHORROS");
            c.setMoneda(moneda);
            c.setSaldo(new BigDecimal(saldo));
            em.persist(c);
            return c;
        });
    }

    protected Cuenta cuenta(Cliente titular, String numero, String saldo) {
        return cuenta(titular, numero, saldo, "USD");
    }

    protected SesionUsuario sesion(Cliente c, Rol rol) {
        return JpaUtil.transaccion(em -> {
            Usuario u = new Usuario();
            u.setCliente(em.getReference(Cliente.class, c.getId()));
            u.setUsername("u" + c.getIdentificacion());
            u.setPasswordHash("no-importa");
            u.setRol(rol);
            em.persist(u);
            return new SesionUsuario(u.getId(), c.getId(), u.getUsername(), c.getNombreCompleto(), rol);
        });
    }

    protected SesionUsuario sesion(Cliente c) {
        return sesion(c, Rol.CLIENTE);
    }

    protected Establecimiento comercio(String nombre, Cuenta receptora, String token) {
        return JpaUtil.transaccion(em -> {
            Establecimiento e = new Establecimiento();
            e.setNombre(nombre);
            e.setRuc("RUC" + receptora.getId() + "001");
            e.setCuentaReceptora(em.getReference(Cuenta.class, receptora.getId()));
            em.persist(e);
            CodigoQr qr = new CodigoQr();
            qr.setEstablecimiento(e);
            qr.setToken(token);
            qr.setFechaExpiracion(LocalDateTime.now().plusDays(30));
            em.persist(qr);
            return e;
        });
    }

    protected BigDecimal saldo(Long idCuenta) {
        return JpaUtil.lectura(em -> em.find(Cuenta.class, idCuenta).getSaldo());
    }

    protected long contar(String entidad) {
        return JpaUtil.lectura(em -> em.createQuery("select count(x) from " + entidad + " x", Long.class).getSingleResult());
    }

    protected static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }
}
