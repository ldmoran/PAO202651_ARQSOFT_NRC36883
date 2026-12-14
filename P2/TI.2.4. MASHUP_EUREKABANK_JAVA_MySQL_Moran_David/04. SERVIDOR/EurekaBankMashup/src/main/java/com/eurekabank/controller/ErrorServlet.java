package com.eurekabank.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Paginas de error amables (403, 404, 500): nunca se muestran trazas ni datos tecnicos. */
@WebServlet("/errores/*")
public class ErrorServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        responder(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        responder(request, response);
    }

    private void responder(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Object codigoAtributo = request.getAttribute("jakarta.servlet.error.status_code");
        int codigo = codigoAtributo instanceof Integer i ? i : 500;
        String titulo;
        String mensaje;
        switch (codigo) {
            case 403 -> {
                titulo = "Acceso denegado";
                mensaje = "No tiene permiso para ver esta página o la solicitud venció. Vuelva al inicio e intente de nuevo.";
            }
            case 404 -> {
                titulo = "Página no encontrada";
                mensaje = "La dirección no existe o fue movida.";
            }
            default -> {
                titulo = "No pudimos completar la operación";
                mensaje = "Ocurrió un problema inesperado. Intente de nuevo en unos minutos.";
            }
        }
        response.setStatus(codigo);
        request.setAttribute("errorTitulo", titulo);
        request.setAttribute("errorMensaje", mensaje);
        request.setAttribute("errorCodigo", codigo);
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
}
