package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.SesionUsuario;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** RF02 a RF04: datos del cliente, sus cuentas y saldos. */
@WebServlet("/cuentas")
public class CuentasServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        request.setAttribute("cliente", Contenedor.cuentas().datosCliente(s.idCliente()));
        request.setAttribute("cuentas", Contenedor.cuentas().cuentasDe(s.idCliente()));
        vista(request, response, "cuentas", "Mis cuentas", "cuentas");
    }
}
