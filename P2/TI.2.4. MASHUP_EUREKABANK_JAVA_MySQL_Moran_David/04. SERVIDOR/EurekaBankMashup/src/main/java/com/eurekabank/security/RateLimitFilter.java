package com.eurekabank.security;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Limita las llamadas a /api/*: 60 por minuto y por usuario (o por IP). Frena el abuso y la recoleccion masiva de datos. */
public class RateLimitFilter implements Filter {

    static final int MAXIMO = 60;
    static final long VENTANA_MS = 60_000;
    private final Map<String, Deque<Long>> registro = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String clave = request.getSession(false) != null ? "s:" + request.getSession(false).getId() : "ip:" + request.getRemoteAddr();
        long ahora = System.currentTimeMillis();
        Deque<Long> tiempos = registro.computeIfAbsent(clave, k -> new ArrayDeque<>());
        boolean permitido;
        synchronized (tiempos) {
            while (!tiempos.isEmpty() && ahora - tiempos.peekFirst() > VENTANA_MS) {
                tiempos.pollFirst();
            }
            permitido = tiempos.size() < MAXIMO;
            if (permitido) {
                tiempos.addLast(ahora);
            }
        }
        if (registro.size() > 10_000) {
            registro.entrySet().removeIf(e -> e.getValue().isEmpty());
        }
        if (!permitido) {
            response.setStatus(429);
            response.setHeader("Retry-After", "30");
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Demasiadas solicitudes. Espere unos segundos.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
