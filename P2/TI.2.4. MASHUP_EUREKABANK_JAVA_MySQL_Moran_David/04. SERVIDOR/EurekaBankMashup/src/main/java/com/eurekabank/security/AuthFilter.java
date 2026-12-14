package com.eurekabank.security;

import com.eurekabank.dto.Vistas.SesionUsuario;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Control de acceso: solo /login y los archivos estaticos son publicos. Todo lo demas exige sesion iniciada,
 * y /admin/* ademas exige el rol ADMIN. La sesion expira por inactividad (web.xml).
 */
public class AuthFilter implements Filter {

    public static final String SESION_USUARIO = "usuario";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String ruta = request.getRequestURI().substring(request.getContextPath().length());

        if (esPublica(ruta)) {
            chain.doFilter(req, res);
            return;
        }

        HttpSession sesion = request.getSession(false);
        SesionUsuario usuario = sesion == null ? null : (SesionUsuario) sesion.getAttribute(SESION_USUARIO);
        if (usuario == null) {
            if (ruta.startsWith("/api/")) {
                responderJson(response, HttpServletResponse.SC_UNAUTHORIZED, "{\"error\":\"Sesión no iniciada\"}");
                return;
            }
            boolean expirada = request.getRequestedSessionId() != null && !request.isRequestedSessionIdValid();
            String destino = "GET".equals(request.getMethod()) ? "?destino=" + URLEncoder.encode(ruta, StandardCharsets.UTF_8) : "";
            String sep = destino.isEmpty() ? "?" : "&";
            response.sendRedirect(request.getContextPath() + "/login" + destino + (expirada ? sep + "expirada=1" : ""));
            return;
        }

        if (ruta.startsWith("/admin") && !usuario.esAdmin()) {
            if (ruta.startsWith("/api/")) {
                responderJson(response, HttpServletResponse.SC_FORBIDDEN, "{\"error\":\"Acceso denegado\"}");
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        chain.doFilter(req, res);
    }

    private static boolean esPublica(String ruta) {
        return ruta.equals("/login") || ruta.equals("/registro")
                || ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/")
                || ruta.startsWith("/webjars/") || ruta.equals("/favicon.ico")
                || ruta.equals("/error") || ruta.startsWith("/errores/");
    }

    private static void responderJson(HttpServletResponse response, int estado, String cuerpo) throws IOException {
        response.setStatus(estado);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(cuerpo);
    }
}
