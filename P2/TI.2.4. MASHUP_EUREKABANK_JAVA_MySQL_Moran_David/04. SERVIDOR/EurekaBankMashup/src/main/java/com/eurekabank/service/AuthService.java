package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Usuario;
import com.eurekabank.repository.Repositorios.Auditorias;
import com.eurekabank.repository.Repositorios.Usuarios;
import com.eurekabank.security.PasswordHasher;
import jakarta.persistence.EntityManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Autenticacion de usuarios (RF01). Defensas incluidas:
 *  - contrasenas con BCrypt;
 *  - mensaje unico "usuario o contrasena incorrectos" (no revela si el usuario existe);
 *  - misma demora cuando el usuario no existe (sin enumeracion por tiempo);
 *  - bloqueo de 15 minutos tras 5 fallos seguidos (fuerza bruta);
 *  - cada intento queda en la auditoria.
 */
public class AuthService {

    static final int MAX_INTENTOS = 5;
    static final Duration BLOQUEO = Duration.ofMinutes(15);
    static final String MENSAJE_GENERICO = "Usuario o contraseña incorrectos.";

    private record Resultado(SesionUsuario sesion, String error) {
    }

    public SesionUsuario autenticar(String username, String clave, String ip) {
        String usuario = username == null ? "" : username.trim();
        if (usuario.isEmpty() || usuario.length() > 50 || clave == null || clave.isEmpty() || clave.length() > 72) {
            PasswordHasher.verificarFalso(clave);
            throw new NegocioException("LOGIN", MENSAJE_GENERICO);
        }
        // La decision (y el conteo de fallos) se confirma aunque el login falle; el error se lanza despues de confirmar.
        Resultado r = JpaUtil.transaccion(em -> evaluar(em, usuario, clave, ip));
        if (r.error() != null) {
            throw new NegocioException("LOGIN", r.error());
        }
        return r.sesion();
    }

    private Resultado evaluar(EntityManager em, String username, String clave, String ip) {
        Auditorias auditoria = new Auditorias(em);
        Optional<Usuario> encontrado = new Usuarios(em).porUsernameBloqueando(username);
        if (encontrado.isEmpty()) {
            PasswordHasher.verificarFalso(clave);
            auditoria.registrar(username, "LOGIN_FALLIDO", "Usuario inexistente", ip);
            return new Resultado(null, MENSAJE_GENERICO);
        }
        Usuario u = encontrado.get();
        LocalDateTime ahora = LocalDateTime.now();
        if (!u.isActivo()) {
            PasswordHasher.verificarFalso(clave);
            auditoria.registrar(u.getUsername(), "LOGIN_FALLIDO", "Usuario desactivado", ip);
            return new Resultado(null, MENSAJE_GENERICO);
        }
        if (u.estaBloqueado(ahora)) {
            long minutos = Duration.between(ahora, u.getBloqueadoHasta()).toMinutes() + 1;
            auditoria.registrar(u.getUsername(), "LOGIN_BLOQUEADO", "Intento durante el bloqueo", ip);
            return new Resultado(null, "Cuenta bloqueada temporalmente por intentos fallidos. Intente de nuevo en " + minutos + " minuto(s).");
        }
        if (PasswordHasher.verificar(clave, u.getPasswordHash())) {
            u.setIntentosFallidos(0);
            u.setBloqueadoHasta(null);
            u.setUltimoAcceso(ahora);
            auditoria.registrar(u.getUsername(), "LOGIN_OK", null, ip);
            SesionUsuario sesion = new SesionUsuario(u.getId(), u.getCliente().getId(), u.getUsername(),
                    u.getCliente().getNombreCompleto(), u.getRol());
            return new Resultado(sesion, null);
        }
        int intentos = u.getIntentosFallidos() + 1;
        if (intentos >= MAX_INTENTOS) {
            u.setIntentosFallidos(0);
            u.setBloqueadoHasta(ahora.plus(BLOQUEO));
            auditoria.registrar(u.getUsername(), "LOGIN_FALLIDO", "Cuenta bloqueada " + BLOQUEO.toMinutes() + " min", ip);
            return new Resultado(null, "Demasiados intentos fallidos. La cuenta quedó bloqueada " + BLOQUEO.toMinutes() + " minutos.");
        }
        u.setIntentosFallidos(intentos);
        auditoria.registrar(u.getUsername(), "LOGIN_FALLIDO", "Intento " + intentos + " de " + MAX_INTENTOS, ip);
        return new Resultado(null, MENSAJE_GENERICO);
    }

    public void registrarSalida(SesionUsuario sesion, String ip) {
        if (sesion == null) {
            return;
        }
        JpaUtil.ejecutarEnTransaccion(em -> new Auditorias(em).registrar(sesion.username(), "LOGOUT", null, ip));
    }
}
