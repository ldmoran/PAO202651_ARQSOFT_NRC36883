package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Panel principal: cuentas con su saldo, el equivalente en otra moneda (mashup con Frankfurter) y movimientos recientes. */
@WebServlet("/dashboard")
public class DashboardServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        List<CuentaVista> cuentas = Contenedor.cuentas().cuentasDe(s.idCliente());
        Map<String, String> monedas = Contenedor.conversion().monedas();

        String moneda = request.getParameter("moneda") == null ? "" : request.getParameter("moneda").trim().toUpperCase();
        if (!monedas.containsKey(moneda)) {
            // por defecto: euros, o dolares si todas las cuentas ya estan en euros
            boolean todasEnEuros = !cuentas.isEmpty() && cuentas.stream().allMatch(c -> c.moneda().equals("EUR"));
            moneda = todasEnEuros ? "USD" : "EUR";
        }
        request.setAttribute("cuentas", Contenedor.conversion().equivalentes(cuentas, moneda));
        request.setAttribute("monedas", monedas);
        request.setAttribute("monedaEq", moneda);
        request.setAttribute("fuente", Contenedor.conversion().fuente());
        request.setAttribute("recientes", Contenedor.cuentas().recientes(s.idCliente(), 6));
        vista(request, response, "dashboard", "Panel", "dashboard");
    }
}
