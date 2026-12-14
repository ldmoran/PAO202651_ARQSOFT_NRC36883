package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.service.NegocioException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Registro publico de clientes: crea el cliente, su usuario (rol CLIENTE) y una cuenta de ahorros con saldo cero. */
@WebServlet("/registro")
public class RegistroServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (usuario(request) != null) {
            response.sendRedirect(request.getContextPath() + "/dashboard");
            return;
        }
        vista(request, response, "registro", "Crear cuenta", "registro");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String clave = request.getParameter("clave");
        try {
            if (clave == null || !clave.equals(request.getParameter("clave2"))) {
                throw new NegocioException("CLAVE", "Las contraseñas no coinciden.");
            }
            Contenedor.admin().registrarse(request.getParameter("identificacion"), request.getParameter("nombre"),
                    request.getParameter("apellido"), request.getParameter("correo"), request.getParameter("telefono"),
                    request.getParameter("username"), clave, ip(request));
            avisarYRedirigir(request, response, "ok", "Registro completado. Ya puede iniciar sesión con su usuario y contraseña.", "/login");
        } catch (NegocioException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            avisar(request, "error", e.getMessage());
            Map<String, String> datos = new HashMap<>();
            request.getParameterMap().forEach((k, v) -> {
                if (!k.startsWith("clave") && !k.equals("_csrf") && v.length > 0) {
                    datos.put(k, v[0]); // nunca se devuelve la contraseña escrita
                }
            });
            request.setAttribute("f", datos);
            vista(request, response, "registro", "Crear cuenta", "registro");
        }
    }
}
