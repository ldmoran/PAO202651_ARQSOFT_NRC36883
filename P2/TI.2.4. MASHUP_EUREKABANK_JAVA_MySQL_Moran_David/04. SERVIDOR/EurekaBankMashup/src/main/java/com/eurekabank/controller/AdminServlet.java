package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.service.NegocioException;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Panel del administrador (el acceso por rol lo exige AuthFilter): clientes, comercios y QR, agencias y anulacion de pagos.
 * Cada accion queda en la auditoria.
 */
@WebServlet("/admin/*")
public class AdminServlet extends BaseServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String ruta = request.getPathInfo() == null ? "" : request.getPathInfo();
        switch (ruta) {
            case "", "/" -> {
                request.setAttribute("resumen", Contenedor.admin().resumen());
                request.setAttribute("pagos", Contenedor.pagos().recientes(8));
                vista(request, response, "admin-index", "Administración", "admin");
            }
            case "/clientes" -> listaClientes(request, response);
            case "/establecimientos" -> listaComercios(request, response);
            case "/agencias" -> listaAgencias(request, response);
            case "/pagos" -> listaPagos(request, response);
            case "/establecimientos/qr" -> imagenQr(request, response);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String ruta = request.getPathInfo() == null ? "" : request.getPathInfo();
        SesionUsuario admin = usuario(request);
        String ip = ip(request);
        try {
            switch (ruta) {
                case "/clientes" -> {
                    BigDecimal inicial = null;
                    String texto = request.getParameter("deposito");
                    if (texto != null && !texto.isBlank()) {
                        inicial = Validacion.importe(texto);
                    }
                    var c = Contenedor.admin().crearCliente(admin, request.getParameter("identificacion"), request.getParameter("nombre"),
                            request.getParameter("apellido"), request.getParameter("correo"), request.getParameter("telefono"),
                            request.getParameter("username"), request.getParameter("clave"),
                            "ADMIN".equals(request.getParameter("rol")) ? Rol.ADMIN : Rol.CLIENTE,
                            request.getParameter("tipoCuenta"), request.getParameter("moneda"), inicial, ip);
                    avisarYRedirigir(request, response, "ok", "Cliente «" + c.nombreCompleto() + "» creado con su usuario y su cuenta.", "/admin/clientes");
                }
                case "/establecimientos" -> {
                    int dias = entero(request.getParameter("dias"), 365);
                    var e = Contenedor.admin().registrarEstablecimiento(admin, request.getParameter("nombre"), request.getParameter("ruc"),
                            request.getParameter("direccion"), request.getParameter("telefono"), request.getParameter("correo"), dias, ip);
                    avisarYRedirigir(request, response, "ok", "Comercio «" + e.nombre() + "» registrado. Su cuenta receptora es " + e.cuentaReceptora() + " y ya tiene su código QR.", "/admin/establecimientos");
                }
                case "/establecimientos/regenerar" -> {
                    var e = Contenedor.admin().regenerarQr(admin, Validacion.id(request.getParameter("id"), "Comercio"), entero(request.getParameter("dias"), 365), ip);
                    avisarYRedirigir(request, response, "ok", "Se emitió un código QR nuevo para «" + e.nombre() + "». El anterior dejó de funcionar.", "/admin/establecimientos");
                }
                case "/establecimientos/estado" -> {
                    boolean activo = "1".equals(request.getParameter("activo"));
                    Contenedor.admin().cambiarEstadoEstablecimiento(admin, Validacion.id(request.getParameter("id"), "Comercio"), activo, ip);
                    avisarYRedirigir(request, response, "ok", activo ? "Comercio habilitado." : "Comercio deshabilitado: ya no puede recibir pagos.", "/admin/establecimientos");
                }
                case "/agencias" -> {
                    var a = Contenedor.agencias().registrar(admin, request.getParameter("codigo"), request.getParameter("nombre"),
                            request.getParameter("direccion"), request.getParameter("ciudad"), request.getParameter("provincia"),
                            request.getParameter("telefono"), request.getParameter("correo"), request.getParameter("latitud"),
                            request.getParameter("longitud"), request.getParameter("horario"), request.getParameter("servicios"), ip);
                    avisarYRedirigir(request, response, "ok", "Agencia «" + a.nombre() + "» registrada. Ya aparece en el mapa.", "/admin/agencias");
                }
                case "/agencias/estado" -> {
                    boolean activa = "1".equals(request.getParameter("activa"));
                    Contenedor.agencias().cambiarEstado(admin, Validacion.id(request.getParameter("id"), "Agencia"), activa, ip);
                    avisarYRedirigir(request, response, "ok", activa ? "Agencia activada." : "Agencia desactivada: ya no aparece en el mapa.", "/admin/agencias");
                }
                case "/pagos/anular" -> {
                    var p = Contenedor.pagos().anular(admin, request.getParameter("ref"), request.getParameter("motivo"), ip);
                    avisarYRedirigir(request, response, "ok", "Pago " + p.referencia() + " anulado y el dinero devuelto al cliente.", "/admin/pagos");
                }
                default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (NegocioException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            avisar(request, "error", e.getMessage());
            Map<String, String> datos = new HashMap<>();
            request.getParameterMap().forEach((k, v) -> {
                if (!k.equals("clave") && !k.equals("_csrf") && v.length > 0) {
                    datos.put(k, v[0]); // nunca se devuelve la contrasena escrita
                }
            });
            request.setAttribute("f", datos);
            if (ruta.startsWith("/clientes")) {
                listaClientes(request, response);
            } else if (ruta.startsWith("/establecimientos")) {
                listaComercios(request, response);
            } else if (ruta.startsWith("/agencias")) {
                listaAgencias(request, response);
            } else {
                listaPagos(request, response);
            }
        }
    }

    private void listaClientes(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("clientes", Contenedor.admin().clientes());
        vista(request, response, "admin-clientes", "Clientes", "admin");
    }

    private void listaComercios(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("comercios", Contenedor.admin().establecimientos());
        vista(request, response, "admin-establecimientos", "Comercios y códigos QR", "admin");
    }

    private void listaAgencias(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("agencias", Contenedor.agencias().todas());
        vista(request, response, "admin-agencias", "Agencias", "admin");
    }

    private void listaPagos(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("pagos", Contenedor.pagos().recientes(100));
        vista(request, response, "admin-pagos", "Pagos QR", "admin");
    }

    private void imagenQr(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            byte[] png = Contenedor.admin().imagenQr(Validacion.id(request.getParameter("id"), "Comercio"), 520);
            response.setContentType("image/png");
            response.setHeader("Content-Disposition", (request.getParameter("descargar") != null ? "attachment" : "inline") + "; filename=\"qr-comercio-" + request.getParameter("id").replaceAll("\\D", "") + ".png\"");
            response.setContentLength(png.length);
            response.getOutputStream().write(png);
        } catch (NegocioException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }

    private static int entero(String valor, int porDefecto) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (RuntimeException e) {
            return porDefecto;
        }
    }
}
