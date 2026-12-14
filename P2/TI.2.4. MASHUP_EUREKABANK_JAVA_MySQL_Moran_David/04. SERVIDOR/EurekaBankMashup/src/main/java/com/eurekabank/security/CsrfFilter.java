package com.eurekabank.security;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Proteccion CSRF: toda solicitud que cambia datos (POST/PUT/DELETE) debe traer el token de la sesion. */
public class CsrfFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        boolean estatico = ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/") || ruta.startsWith("/webjars/");

        if (!estatico) {
            // El formulario de login tambien necesita token: se crea la sesion anonima al abrir /login.
            HttpSession sesion = request.getSession(("/login".equals(ruta) || "/registro".equals(ruta)) && "GET".equals(request.getMethod()));
            if (sesion != null) {
                request.setAttribute("csrf", Csrf.asegurar(sesion));
            }
        }

        String metodo = request.getMethod();
        boolean cambia = "POST".equals(metodo) || "PUT".equals(metodo) || "DELETE".equals(metodo) || "PATCH".equals(metodo);
        if (cambia && !estatico && !Csrf.valido(request)) {
            if ("/login".equals(ruta) || "/registro".equals(ruta)) {
                // formulario de login vencido (la sesion anonima expiro): se muestra uno nuevo en lugar de un error
                response.sendRedirect(request.getContextPath() + ("/registro".equals(ruta) ? "/registro" : "/login?expirada=1"));
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Solicitud no autorizada (token CSRF inválido o vencido).");
            }
            return;
        }
        chain.doFilter(req, res);
    }
}
