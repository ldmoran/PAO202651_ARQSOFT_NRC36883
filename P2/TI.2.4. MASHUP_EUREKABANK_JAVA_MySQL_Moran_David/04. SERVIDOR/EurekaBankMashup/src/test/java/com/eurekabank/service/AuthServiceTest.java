package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.model.Usuario;
import com.eurekabank.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** RF01 (autenticacion) y defensas: BCrypt, mensaje unico, bloqueo por fuerza bruta y auditoria. */
class AuthServiceTest extends BaseDatos {

    private final AuthService auth = new AuthService();

    @BeforeEach
    void usuarioDePrueba() {
        Cliente c = cliente("1712345678", "Juan");
        JpaUtil.ejecutarEnTransaccion(em -> {
            Usuario u = new Usuario();
            u.setCliente(em.getReference(Cliente.class, c.getId()));
            u.setUsername("jperez");
            u.setPasswordHash(PasswordHasher.hash("Eureka2026!"));
            u.setRol(Rol.CLIENTE);
            em.persist(u);
        });
    }

    private String mensaje(String usuario, String clave) {
        return assertThrows(NegocioException.class, () -> auth.autenticar(usuario, clave, "10.0.0.1")).getMessage();
    }

    @Test
    void elRegistroPublicoCreaClienteConCuentaEnCeroYPuedeIngresar() {
        new AdminService().registrarse("1798765432", "Ana", "Lopez", "ana@correo.com", null, "analopez", "ClaveSegura2026", "10.0.0.5");
        SesionUsuario s = auth.autenticar("analopez", "ClaveSegura2026", "10.0.0.5");
        assertEquals(Rol.CLIENTE, s.rol());
        assertEquals(1, new CuentaService().cuentasDe(s.idCliente()).size());
        assertEquals(0, new CuentaService().cuentasDe(s.idCliente()).get(0).saldo().signum());
        NegocioException e = assertThrows(NegocioException.class, () ->
                new AdminService().registrarse("1798765433", "Otra", "Persona", "otra@correo.com", null, "analopez", "ClaveSegura2026", "10.0.0.5"));
        assertTrue(e.getMessage().contains("usuario"));
    }

    @Test
    void loginCorrectoDevuelveLaSesion() {
        SesionUsuario s = auth.autenticar("JPerez", "Eureka2026!", "10.0.0.1"); // el usuario no distingue mayusculas
        assertEquals("jperez", s.username());
        assertEquals(Rol.CLIENTE, s.rol());
    }

    @Test
    void laContrasenaSeGuardaConBcryptNuncaEnTextoPlano() {
        String hash = JpaUtil.lectura(em -> em.createQuery("select u.passwordHash from Usuario u", String.class).getSingleResult());
        assertTrue(hash.startsWith("$2"), "formato BCrypt");
        assertNotEquals("Eureka2026!", hash);
    }

    @Test
    void usuarioInexistenteYClaveIncorrectaDanElMismoMensaje() {
        assertEquals(AuthService.MENSAJE_GENERICO, mensaje("fantasma", "Eureka2026!"));
        assertEquals(AuthService.MENSAJE_GENERICO, mensaje("jperez", "mala-clave-123"));
        assertEquals(AuthService.MENSAJE_GENERICO, mensaje("", ""));
    }

    @Test
    void tras5FallosLaCuentaSeBloqueaIncluidoElIntentoCorrecto() {
        for (int i = 0; i < 4; i++) {
            assertEquals(AuthService.MENSAJE_GENERICO, mensaje("jperez", "mala-clave-" + i));
        }
        assertTrue(mensaje("jperez", "mala-clave-5").contains("bloqueada"));
        String durante = mensaje("jperez", "Eureka2026!");
        assertTrue(durante.contains("bloqueada"), "ni la clave correcta entra durante el bloqueo: " + durante);
    }

    @Test
    void unLoginCorrectoReiniciaElContadorDeFallos() {
        for (int i = 0; i < 3; i++) {
            mensaje("jperez", "mala-clave-" + i);
        }
        auth.autenticar("jperez", "Eureka2026!", "ip");
        for (int i = 0; i < 4; i++) {
            mensaje("jperez", "otra-mala-" + i);
        }
        assertEquals("jperez", auth.autenticar("jperez", "Eureka2026!", "ip").username(), "no esta bloqueado");
    }

    @Test
    void usuarioDesactivadoNoEntra() {
        JpaUtil.ejecutarEnTransaccion(em -> em.createQuery("update Usuario u set u.activo = false").executeUpdate());
        assertEquals(AuthService.MENSAJE_GENERICO, mensaje("jperez", "Eureka2026!"));
    }

    @Test
    void todosLosIntentosQuedanAuditadosSinGuardarLaClave() {
        mensaje("jperez", "mala-clave-secreta");
        auth.autenticar("jperez", "Eureka2026!", "10.0.0.1");
        long fallidos = JpaUtil.lectura(em -> em.createQuery("select count(a) from Auditoria a where a.accion = 'LOGIN_FALLIDO'", Long.class).getSingleResult());
        long correctos = JpaUtil.lectura(em -> em.createQuery("select count(a) from Auditoria a where a.accion = 'LOGIN_OK'", Long.class).getSingleResult());
        assertEquals(1, fallidos);
        assertEquals(1, correctos);
        boolean claveGuardada = JpaUtil.lectura(em -> em.createQuery("select count(a) from Auditoria a where a.detalle like '%secreta%'", Long.class).getSingleResult() > 0);
        assertFalse(claveGuardada);
    }

    @Test
    void politicaDeContrasenas() {
        assertNotEquals(null, PasswordHasher.validarPolitica("corta1"));
        assertNotEquals(null, PasswordHasher.validarPolitica("soloLetrasLargas"));
        assertEquals(null, PasswordHasher.validarPolitica("Eureka2026!"));
    }
}
