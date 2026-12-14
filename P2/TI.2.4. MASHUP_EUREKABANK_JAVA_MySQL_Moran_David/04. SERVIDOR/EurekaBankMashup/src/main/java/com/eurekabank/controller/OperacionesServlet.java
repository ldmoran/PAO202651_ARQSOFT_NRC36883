package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.MovimientoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.service.NegocioException;
import com.eurekabank.util.Formato;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

/** RF06, RF07 y transferencias. Siempre Post-Redirect-Get: recargar la pagina nunca repite una operacion. */
@WebServlet("/operaciones/*")
public class OperacionesServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        mostrar(request, response, "deposito");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        String accion = request.getPathInfo() == null ? "" : request.getPathInfo();
        String pestana = switch (accion) {
            case "/retirar" -> "retiro";
            case "/transferir" -> "transferencia";
            default -> "deposito";
        };
        try {
            Long idCuenta = Validacion.id(request.getParameter("cuenta"), "Cuenta");
            BigDecimal importe = Validacion.importe(request.getParameter("importe"));
            String descripcion = request.getParameter("descripcion");
            MovimientoVista m;
            String mensaje;
            switch (accion) {
                case "/depositar" -> {
                    m = Contenedor.operaciones().depositar(s, idCuenta, importe, descripcion, ip(request));
                    mensaje = "Depósito registrado. Nuevo saldo: " + Formato.numero(m.saldoResultante()) + ".";
                }
                case "/retirar" -> {
                    m = Contenedor.operaciones().retirar(s, idCuenta, importe, descripcion, ip(request));
                    mensaje = "Retiro registrado. Nuevo saldo: " + Formato.numero(m.saldoResultante()) + ".";
                }
                case "/transferir" -> {
                    m = Contenedor.operaciones().transferir(s, idCuenta, request.getParameter("destino"), importe, descripcion, ip(request));
                    mensaje = "Transferencia realizada. Nuevo saldo: " + Formato.numero(m.saldoResultante()) + ".";
                }
                default -> {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
            }
            avisarYRedirigir(request, response, "ok", mensaje, "/operaciones?pestana=" + pestana + "&cuenta=" + idCuenta);
        } catch (NegocioException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            avisar(request, "error", e.getMessage());
            // se conservan los datos escritos para que el usuario solo corrija lo necesario
            request.setAttribute("valorImporte", request.getParameter("importe"));
            request.setAttribute("valorDescripcion", request.getParameter("descripcion"));
            request.setAttribute("valorDestino", request.getParameter("destino"));
            mostrar(request, response, pestana);
        }
    }

    private void mostrar(HttpServletRequest request, HttpServletResponse response, String pestanaPorDefecto) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        List<CuentaVista> cuentas = Contenedor.cuentas().cuentasDe(s.idCliente());
        String pestana = request.getParameter("pestana");
        if (pestana == null || !List.of("deposito", "retiro", "transferencia").contains(pestana)) {
            pestana = pestanaPorDefecto;
        }
        request.setAttribute("cuentas", cuentas);
        request.setAttribute("pestana", pestana);
        request.setAttribute("cuentaSel", request.getParameter("cuenta") == null ? "" : request.getParameter("cuenta"));
        vista(request, response, "operaciones", "Operaciones", "operaciones");
    }
}
