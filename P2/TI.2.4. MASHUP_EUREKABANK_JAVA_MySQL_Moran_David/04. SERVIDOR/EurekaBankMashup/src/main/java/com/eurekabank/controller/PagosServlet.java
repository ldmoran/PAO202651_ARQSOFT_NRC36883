package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.ComercioIdentificado;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.PagoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.service.NegocioException;
import com.eurekabank.service.PagoQrService;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Pagos mediante codigo QR (RF13 a RF20). Pasos de pantalla:
 *   1 escanear o escribir el codigo (/pagos/qr)  ->  2 elegir cuenta e importe  ->  3 revisar y confirmar  ->  4 comprobante.
 * Leer el QR solo IDENTIFICA al comercio: nada se cobra hasta que el cliente confirma en el paso 3.
 */
@WebServlet("/pagos/*")
public class PagosServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String ruta = request.getPathInfo() == null ? "/qr" : request.getPathInfo();
        SesionUsuario s = usuario(request);
        switch (ruta) {
            case "/qr", "/" -> {
                String codigo = request.getParameter("codigo");
                if (codigo == null || codigo.isBlank()) {
                    vista(request, response, "pago-qr", "Pagar con QR", "pagos");
                } else {
                    pantallaImporte(request, response, codigo, null, null);
                }
            }
            case "/comprobante" -> {
                try {
                    PagoVista pago = Contenedor.pagos().comprobante(s, request.getParameter("ref"));
                    request.setAttribute("pago", pago);
                    vista(request, response, "comprobante", "Comprobante de pago", "pagos");
                } catch (NegocioException e) {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    request.setAttribute("errorTitulo", "Comprobante no disponible");
                    request.setAttribute("errorMensaje", e.getMessage());
                    request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
                }
            }
            case "/historial" -> {
                request.setAttribute("pagos", Contenedor.pagos().historial(s.idCliente()));
                vista(request, response, "pagos-historial", "Mis pagos QR", "pagos");
            }
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String ruta = request.getPathInfo() == null ? "" : request.getPathInfo();
        SesionUsuario s = usuario(request);
        String codigo = request.getParameter("codigo");
        switch (ruta) {
            case "/revisar" -> {
                try {
                    Long cuenta = Validacion.id(request.getParameter("cuenta"), "Cuenta");
                    BigDecimal importe = Validacion.importe(request.getParameter("importe"));
                    PagoQrService.Revision revision = Contenedor.pagos().revisar(s, codigo, cuenta, importe);
                    request.setAttribute("revision", revision);
                    request.setAttribute("codigo", codigo);
                    // clave de idempotencia: la misma para este pago aunque el cliente toque dos veces "Confirmar"
                    request.setAttribute("clave", UUID.randomUUID().toString());
                    vista(request, response, "pago-revisar", "Confirmar pago", "pagos");
                } catch (NegocioException e) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    pantallaImporte(request, response, codigo, e.getMessage(), request.getParameter("importe"));
                }
            }
            case "/confirmar" -> {
                try {
                    Long cuenta = Validacion.id(request.getParameter("cuenta"), "Cuenta");
                    BigDecimal importe = Validacion.importe(request.getParameter("importe"));
                    PagoVista pago = Contenedor.pagos().procesar(s, codigo, cuenta, importe, request.getParameter("clave"), ip(request));
                    avisarYRedirigir(request, response, "ok", "Pago realizado correctamente.",
                            "/pagos/comprobante?ref=" + URLEncoder.encode(pago.referencia(), StandardCharsets.UTF_8));
                } catch (NegocioException e) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    pantallaImporte(request, response, codigo, e.getMessage() + " No se realizó ningún cobro.", request.getParameter("importe"));
                }
            }
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /** Paso 2: muestra el comercio identificado y pide cuenta e importe. Si el codigo no sirve, vuelve al paso 1 con el motivo. */
    private void pantallaImporte(HttpServletRequest request, HttpServletResponse response, String codigo, String error, String importe)
            throws ServletException, IOException {
        SesionUsuario s = usuario(request);
        try {
            ComercioIdentificado comercio = Contenedor.pagos().identificar(codigo);
            List<CuentaVista> cuentas = Contenedor.cuentas().cuentasDe(s.idCliente()).stream().filter(CuentaVista::isActiva).toList();
            request.setAttribute("comercio", comercio);
            request.setAttribute("codigo", codigo);
            request.setAttribute("cuentas", cuentas);
            request.setAttribute("valorImporte", importe == null ? "" : importe);
            request.setAttribute("cuentaSel", request.getParameter("cuenta") == null ? "" : request.getParameter("cuenta"));
            if (error != null) {
                avisar(request, "error", error);
            }
            vista(request, response, "pago-importe", "Pagar con QR", "pagos");
        } catch (NegocioException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            avisar(request, "error", e.getMessage());
            vista(request, response, "pago-qr", "Pagar con QR", "pagos");
        }
    }
}
