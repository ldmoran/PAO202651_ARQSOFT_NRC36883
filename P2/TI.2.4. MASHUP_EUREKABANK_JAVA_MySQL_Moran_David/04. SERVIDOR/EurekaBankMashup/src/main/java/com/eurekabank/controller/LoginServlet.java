package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.security.AuthFilter;
import com.eurekabank.security.Csrf;
import com.eurekabank.service.NegocioException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Inicio de sesion (RF01). */
@WebServlet("/login")
public class LoginServlet extends BaseServlet {

    private static final int INACTIVIDAD_SEGUNDOS = 15 * 60;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (usuario(request) != null) {
            response.sendRedirect(request.getContextPath() + "/dashboard");
            return;
        }
        request.setAttribute("destino", destinoSeguro(request.getParameter("destino")));
        if (request.getParameter("expirada") != null) {
            avisar(request, "info", "Su sesión expiró por inactividad. Ingrese de nuevo.");
        } else if (request.getParameter("salio") != null) {
            avisar(request, "ok", "Cerró sesión correctamente.");
        }
        vista(request, response, "login", "Ingresar", "login");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String username = request.getParameter("username");
        String clave = request.getParameter("password");
        String destino = destinoSeguro(request.getParameter("destino"));
        try {
            SesionUsuario sesionUsuario = Contenedor.auth().autenticar(username, clave, ip(request));
            // Defensa contra "fijacion de sesion": el identificador de sesion cambia al autenticarse.
            request.changeSessionId();
            HttpSession sesion = request.getSession();
            sesion.removeAttribute(Csrf.ATRIBUTO);
            Csrf.asegurar(sesion);
            sesion.setAttribute(AuthFilter.SESION_USUARIO, sesionUsuario);
            sesion.setMaxInactiveInterval(INACTIVIDAD_SEGUNDOS);
            response.sendRedirect(request.getContextPath() + (destino.isEmpty() ? "/dashboard" : destino));
        } catch (NegocioException e) {
            request.setAttribute("usuarioIngresado", username == null ? "" : username.trim());
            request.setAttribute("destino", destino);
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            avisar(request, "error", e.getMessage());
            vista(request, response, "login", "Ingresar", "login");
        }
    }

    /** Solo se acepta volver a una ruta interna de esta aplicacion (evita redirecciones abiertas a otros sitios). */
    static String destinoSeguro(String destino) {
        if (destino == null || destino.isBlank()) {
            return "";
        }
        String d = destino.trim();
        boolean interna = d.startsWith("/") && !d.startsWith("//") && !d.startsWith("/\\") && !d.contains(":") && !d.contains("\n") && !d.contains("\r");
        return interna && !d.startsWith("/login") ? d : "";
    }
}
