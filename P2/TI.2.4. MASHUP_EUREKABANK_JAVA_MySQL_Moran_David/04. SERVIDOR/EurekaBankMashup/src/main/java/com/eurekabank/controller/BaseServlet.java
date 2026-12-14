package com.eurekabank.controller;

import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.security.AuthFilter;
import com.eurekabank.service.ServicioNoDisponibleException;
import com.eurekabank.util.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base de los controladores (la "C" de MVC). Centraliza tres cosas:
 *  - el reenvio a la vista JSP con los datos comunes (usuario, seccion, aviso);
 *  - el aviso "flash" que sobrevive a una redireccion (patron Post-Redirect-Get: recargar no repite la operacion);
 *  - el manejo de errores: nunca se muestra una traza tecnica al usuario.
 */
public abstract class BaseServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(BaseServlet.class.getName());
    static final String FLASH = "flash";

    /** Aviso para el usuario: tipo "ok", "error" o "info". */
    public record Aviso(String tipo, String texto) {
        public String getTipo() { return tipo; }
        public String getTexto() { return texto; }
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            super.service(request, response);
        } catch (ServicioNoDisponibleException e) {
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("errorTitulo", "Servicio no disponible");
                request.setAttribute("errorMensaje", e.getMessage());
                request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Error inesperado en " + request.getRequestURI(), e);
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                request.setAttribute("errorTitulo", "No pudimos completar la operación");
                request.setAttribute("errorMensaje", "Ocurrió un problema inesperado. No se realizó ningún cambio dudoso en sus cuentas; revise su historial antes de reintentar.");
                request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
            }
        }
    }

    protected SesionUsuario usuario(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        return sesion == null ? null : (SesionUsuario) sesion.getAttribute(AuthFilter.SESION_USUARIO);
    }

    protected String ip(HttpServletRequest request) {
        return Validacion.ip(request);
    }

    /** Muestra una vista JSP (dentro de WEB-INF, no accesible directamente desde el navegador). */
    protected void vista(HttpServletRequest request, HttpServletResponse response, String jsp, String titulo, String seccion)
            throws ServletException, IOException {
        request.setAttribute("titulo", titulo);
        request.setAttribute("seccion", seccion);
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            Object flash = sesion.getAttribute(FLASH);
            if (flash != null) {
                request.setAttribute("aviso", flash);
                sesion.removeAttribute(FLASH);
            }
        }
        request.getRequestDispatcher("/WEB-INF/views/" + jsp + ".jsp").forward(request, response);
    }

    /** Aviso para la pagina actual (sin redireccion). */
    protected void avisar(HttpServletRequest request, String tipo, String texto) {
        request.setAttribute("aviso", new Aviso(tipo, texto));
    }

    /** Aviso para la siguiente pagina (despues de redirigir). */
    protected void avisarYRedirigir(HttpServletRequest request, HttpServletResponse response, String tipo, String texto, String destino)
            throws IOException {
        request.getSession().setAttribute(FLASH, new Aviso(tipo, texto));
        response.sendRedirect(request.getContextPath() + destino);
    }

    protected void json(HttpServletResponse response, int estado, String cuerpo) throws IOException {
        response.setStatus(estado);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(cuerpo);
    }
}
