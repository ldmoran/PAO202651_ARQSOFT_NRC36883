package com.eurekabank.security;

import com.eurekabank.config.AppConfig;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Fija UTF-8 y las cabeceras de seguridad HTTP (CSP, anti-clickjacking, anti-sniffing, privacidad). */
public class SecurityHeadersFilter implements Filter {

    /** Solo se permite lo que la aplicacion realmente usa: sus propios archivos, los mosaicos de OpenStreetMap y OSRM. */
    private static String politica() {
        String osrm = AppConfig.osrmUrl();
        return "default-src 'self'; "
                + "script-src 'self'; "
                + "style-src 'self' 'unsafe-inline'; "
                + "img-src 'self' data: blob: https://tile.openstreetmap.org https://*.tile.openstreetmap.org; "
                + "connect-src 'self' " + osrm + "; "
                + "media-src 'self' blob:; "
                + "font-src 'self' data:; "
                + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        response.setHeader("Content-Security-Policy", politica());
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        // La camara se usa para leer el QR; la geolocalizacion para el mapa. Todo lo demas se desactiva.
        response.setHeader("Permissions-Policy", "camera=(self), geolocation=(self), microphone=(), payment=()");
        if (AppConfig.cookieSegura()) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
        // Paginas con datos bancarios: que nadie las guarde en cache del navegador o de intermediarios.
        String ruta = request.getRequestURI();
        if (!ruta.contains("/css/") && !ruta.contains("/js/") && !ruta.contains("/img/") && !ruta.contains("/webjars/")) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }
        chain.doFilter(req, res);
    }
}
