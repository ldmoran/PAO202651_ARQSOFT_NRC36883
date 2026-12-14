package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.service.NegocioException;
import com.eurekabank.service.ServicioNoDisponibleException;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * RF08 y RF09: conversion de monedas con tasas de la API externa. Es una consulta (GET, no cambia datos) y es informativa:
 * nunca modifica un saldo.
 */
@WebServlet("/conversion")
public class ConversionServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        List<CuentaVista> cuentas = Contenedor.cuentas().cuentasDe(s.idCliente());
        Map<String, String> monedas = Contenedor.conversion().monedas();
        String origen = parametro(request, "origen", cuentas.isEmpty() ? "USD" : cuentas.get(0).moneda());
        String destino = parametro(request, "destino", "EUR".equals(origen) ? "USD" : "EUR");
        request.setAttribute("monedas", monedas);
        request.setAttribute("cuentas", cuentas);
        request.setAttribute("origen", origen);
        request.setAttribute("destino", destino);
        request.setAttribute("fuente", Contenedor.conversion().fuente());
        String importe = request.getParameter("importe");
        request.setAttribute("importe", importe == null ? "" : importe);
        if (importe != null && !importe.isBlank()) {
            try {
                request.setAttribute("resultado", Contenedor.conversion().convertir(Validacion.importe(importe), origen, destino));
            } catch (NegocioException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                avisar(request, "error", e.getMessage());
            } catch (ServicioNoDisponibleException e) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                avisar(request, "error", e.getMessage());
            }
        }
        vista(request, response, "conversion", "Conversión de monedas", "conversion");
    }

    private static String parametro(HttpServletRequest request, String nombre, String porDefecto) {
        String v = request.getParameter(nombre);
        return v == null || !v.trim().matches("(?i)[a-z]{3}") ? porDefecto : v.trim().toUpperCase();
    }
}
