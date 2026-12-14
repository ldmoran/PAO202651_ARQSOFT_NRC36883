package com.eurekabank.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Parte 3: pagina del mapa. Los datos de las agencias los pide el JavaScript a /api/agencias; las rutas, a OSRM. */
@WebServlet("/agencias")
public class AgenciasServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("osrmUrl", getServletContext().getAttribute("osrmUrl"));
        vista(request, response, "agencias", "Agencias y rutas", "agencias");
    }
}
