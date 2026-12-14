package com.eurekabank.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Token CSRF por sesion: cada formulario lo envia y el filtro lo compara antes de aceptar cambios (POST). */
public final class Csrf {

    public static final String ATRIBUTO = "csrf";
    public static final String PARAMETRO = "_csrf";
    public static final String CABECERA = "X-CSRF-Token";

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Csrf() {
    }

    public static String asegurar(HttpSession sesion) {
        Object actual = sesion.getAttribute(ATRIBUTO);
        if (actual instanceof String s && !s.isEmpty()) {
            return s;
        }
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesion.setAttribute(ATRIBUTO, token);
        return token;
    }

    public static boolean valido(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        if (sesion == null) {
            return false;
        }
        Object esperado = sesion.getAttribute(ATRIBUTO);
        String recibido = request.getHeader(CABECERA);
        if (recibido == null || recibido.isEmpty()) {
            recibido = request.getParameter(PARAMETRO);
        }
        if (!(esperado instanceof String e) || recibido == null) {
            return false;
        }
        // comparacion en tiempo constante
        return MessageDigest.isEqual(e.getBytes(StandardCharsets.UTF_8), recibido.getBytes(StandardCharsets.UTF_8));
    }
}
