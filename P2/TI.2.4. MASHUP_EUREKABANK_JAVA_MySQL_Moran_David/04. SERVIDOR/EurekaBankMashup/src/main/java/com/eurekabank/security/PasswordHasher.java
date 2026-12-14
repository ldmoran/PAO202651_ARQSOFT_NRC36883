package com.eurekabank.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

/** Hash de contrasenas con BCrypt (costo 12). Nunca se guarda ni se registra una contrasena en texto plano. */
public final class PasswordHasher {

    private static final int COSTO = 12;
    /** Hash valido de una clave al azar: se usa cuando el usuario no existe, para que la respuesta tarde lo mismo. */
    private static final String HASH_FALSO = BCrypt.withDefaults()
            .hashToString(COSTO, "no-es-una-clave-real".toCharArray());

    private PasswordHasher() {
    }

    public static String hash(String clave) {
        return BCrypt.withDefaults().hashToString(COSTO, clave.toCharArray());
    }

    public static boolean verificar(String clave, String hash) {
        if (clave == null || hash == null) {
            return false;
        }
        return BCrypt.verifyer().verify(clave.getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8)).verified;
    }

    /** Gasta el mismo tiempo que una verificacion real (defensa contra enumeracion de usuarios por tiempo de respuesta). */
    public static void verificarFalso(String clave) {
        verificar(clave == null ? "" : clave, HASH_FALSO);
    }

    /** Politica minima: 10 caracteres, con letras y numeros. Devuelve el motivo si no cumple, o null si es valida. */
    public static String validarPolitica(String clave) {
        if (clave == null || clave.length() < 10) {
            return "La contraseña debe tener al menos 10 caracteres.";
        }
        if (clave.length() > 72) {
            return "La contraseña no puede superar 72 caracteres.";
        }
        boolean letra = clave.chars().anyMatch(Character::isLetter);
        boolean numero = clave.chars().anyMatch(Character::isDigit);
        if (!letra || !numero) {
            return "La contraseña debe combinar letras y números.";
        }
        return null;
    }
}
