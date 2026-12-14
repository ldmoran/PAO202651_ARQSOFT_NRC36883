package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.SesionUsuario;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Cierre de sesion. Es POST (con token CSRF) para que otro sitio no pueda cerrar la sesion con un enlace o una imagen. */
@WebServlet("/logout")
public class LogoutServlet extends BaseServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        SesionUsuario quien = usuario(request);
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        try {
            Contenedor.auth().registrarSalida(quien, ip(request));
        } catch (RuntimeException e) {
            // la sesion ya esta cerrada; la auditoria de la salida es secundaria
        }
        response.sendRedirect(request.getContextPath() + "/login?salio=1");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(request.getContextPath() + "/dashboard");
    }
}
