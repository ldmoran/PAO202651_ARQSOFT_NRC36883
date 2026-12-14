package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Enums.TipoMovimiento;
import com.eurekabank.service.NegocioException;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/** RF05 y RF10: historial de movimientos de UNA cuenta propia, con filtro por tipo y paginacion. */
@WebServlet("/movimientos")
public class MovimientosServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        List<CuentaVista> cuentas = Contenedor.cuentas().cuentasDe(s.idCliente());
        request.setAttribute("cuentas", cuentas);
        request.setAttribute("tipos", TipoMovimiento.values());
        if (cuentas.isEmpty()) {
            vista(request, response, "movimientos", "Movimientos", "movimientos");
            return;
        }
        try {
            Long idCuenta = request.getParameter("cuenta") == null || request.getParameter("cuenta").isBlank()
                    ? cuentas.get(0).id() : Validacion.id(request.getParameter("cuenta"), "Cuenta");
            TipoMovimiento tipo = null;
            String t = request.getParameter("tipo");
            if (t != null && !t.isBlank()) {
                try {
                    tipo = TipoMovimiento.valueOf(t);
                } catch (IllegalArgumentException e) {
                    throw new NegocioException("TIPO", "El tipo de movimiento no es válido.");
                }
            }
            int pagina = 1;
            try {
                pagina = Integer.parseInt(request.getParameter("pagina"));
            } catch (NumberFormatException e) {
                // pagina 1
            }
            // La consulta verifica que la cuenta sea del cliente autenticado (si no, rechaza con el mismo mensaje que una inexistente).
            request.setAttribute("cuentaActual", Contenedor.cuentas().cuentaDe(s.idCliente(), idCuenta));
            request.setAttribute("pagina", Contenedor.cuentas().movimientos(s.idCliente(), idCuenta, tipo, pagina));
            request.setAttribute("tipoActual", tipo == null ? "" : tipo.name());
        } catch (NegocioException e) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            avisar(request, "error", e.getMessage());
        }
        vista(request, response, "movimientos", "Movimientos", "movimientos");
    }
}
