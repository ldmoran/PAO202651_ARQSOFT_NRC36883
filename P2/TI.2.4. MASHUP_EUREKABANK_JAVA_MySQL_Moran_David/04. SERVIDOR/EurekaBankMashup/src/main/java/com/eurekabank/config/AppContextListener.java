package com.eurekabank.config;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.annotation.WebListener;

import java.util.EnumSet;
import java.util.logging.Logger;

/** Arranque y cierre de la aplicacion: cookie de sesion segura, Hibernate/JPA y (opcional) datos de demostracion. */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent evento) {
        ServletContext ctx = evento.getServletContext();

        // La sesion viaja solo en una cookie HttpOnly (JavaScript no puede leerla), con SameSite y, bajo HTTPS, Secure.
        SessionCookieConfig cookie = ctx.getSessionCookieConfig();
        cookie.setName("EBSESSION");
        cookie.setHttpOnly(true);
        cookie.setSecure(AppConfig.cookieSegura());
        cookie.setPath(ctx.getContextPath().isEmpty() ? "/" : ctx.getContextPath());
        cookie.setAttribute("SameSite", "Lax");
        ctx.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE));

        if (!AppConfig.cookieSegura()) {
            LOG.warning("MASHUP_COOKIE_SECURE=false: use HTTPS y MASHUP_COOKIE_SECURE=true en produccion.");
        }
        boolean lista = JpaUtil.iniciar();
        if (lista && AppConfig.demo()) {
            DatosDemo.cargarSiVacio();
        }
        ctx.setAttribute("osrmUrl", AppConfig.osrmUrl());
        LOG.info("EurekaBank Mashup iniciado (base de datos " + (lista ? "conectada" : "NO disponible: se reintentara") + ").");
    }

    @Override
    public void contextDestroyed(ServletContextEvent evento) {
        JpaUtil.cerrar();
    }
}
