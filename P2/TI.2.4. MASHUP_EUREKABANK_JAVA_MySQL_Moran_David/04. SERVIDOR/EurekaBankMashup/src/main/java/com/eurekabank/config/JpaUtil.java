package com.eurekabank.config;

import com.eurekabank.service.ServicioNoDisponibleException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Punto unico de acceso a Hibernate/JPA. Crea una sola EntityManagerFactory (con pool HikariCP) y ofrece
 * ayudas para ejecutar trabajo dentro de una transaccion o en solo lectura.
 *
 * Si la base de datos no responde al arrancar, la aplicacion NO se cae: reintenta en la siguiente solicitud
 * (maximo una vez cada 10 segundos) y mientras tanto responde 503.
 */
public final class JpaUtil {

    private static final Logger LOG = Logger.getLogger(JpaUtil.class.getName());
    private static final long ESPERA_REINTENTO_MS = 10_000;

    private static volatile EntityManagerFactory emf;
    private static volatile long ultimoIntento;

    private JpaUtil() {
    }

    /** Intenta crear la fabrica; devuelve true si ya esta lista. */
    public static synchronized boolean iniciar() {
        if (emf != null && emf.isOpen()) {
            return true;
        }
        ultimoIntento = System.currentTimeMillis();
        try {
            emf = Persistence.createEntityManagerFactory("eurekabankPU", propiedades());
            // Fuerza una conexion real para detectar de inmediato credenciales o red incorrectas.
            try (EntityManager em = emf.createEntityManager()) {
                em.createNativeQuery("select 1").getSingleResult();
            }
            LOG.info("Hibernate inicializado (EntityManagerFactory creada).");
            return true;
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "No se pudo inicializar Hibernate/JPA: {0}", causaRaiz(e));
            if (emf != null) {
                try {
                    emf.close();
                } catch (RuntimeException ignorada) {
                    // nada que hacer
                }
            }
            emf = null;
            return false;
        }
    }

    public static EntityManagerFactory emf() {
        EntityManagerFactory actual = emf;
        if (actual != null && actual.isOpen()) {
            return actual;
        }
        if (System.currentTimeMillis() - ultimoIntento >= ESPERA_REINTENTO_MS && iniciar()) {
            return emf;
        }
        throw new ServicioNoDisponibleException("La base de datos no está disponible en este momento. Intente de nuevo en unos segundos.");
    }

    public static synchronized void cerrar() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
        emf = null;
    }

    /** Ejecuta trabajo en una transaccion: confirma si termina bien y revierte todo si lanza una excepcion. */
    public static <T> T transaccion(Function<EntityManager, T> trabajo) {
        EntityManager em = emf().createEntityManager();
        try {
            em.getTransaction().begin();
            T resultado = trabajo.apply(em);
            em.getTransaction().commit();
            return resultado;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                try {
                    em.getTransaction().rollback();
                } catch (RuntimeException ignorada) {
                    // se conserva la causa original
                }
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /** Igual que {@link #transaccion(Function)} pero para trabajo que no devuelve nada. */
    public static void ejecutarEnTransaccion(Consumer<EntityManager> trabajo) {
        transaccion(em -> {
            trabajo.accept(em);
            return null;
        });
    }

    /** Ejecuta una consulta de solo lectura. */
    public static <T> T lectura(Function<EntityManager, T> trabajo) {
        EntityManager em = emf().createEntityManager();
        try {
            return trabajo.apply(em);
        } finally {
            em.close();
        }
    }

    private static Map<String, Object> propiedades() {
        String url = AppConfig.dbUrl();
        Map<String, Object> p = new HashMap<>();
        p.put("jakarta.persistence.jdbc.url", url);
        p.put("jakarta.persistence.jdbc.user", AppConfig.dbUsuario());
        p.put("jakarta.persistence.jdbc.password", AppConfig.dbClave());
        p.put("hibernate.connection.provider_class", "org.hibernate.hikaricp.internal.HikariCPConnectionProvider");
        p.put("hibernate.hikari.maximumPoolSize", String.valueOf(AppConfig.dbPool()));
        p.put("hibernate.hikari.minimumIdle", "2");
        p.put("hibernate.hikari.connectionTimeout", "10000");
        p.put("hibernate.hikari.idleTimeout", "300000");
        p.put("hibernate.hikari.maxLifetime", "1200000");
        p.put("hibernate.hikari.poolName", "eurekabank-pool");
        p.put("hibernate.hbm2ddl.auto", AppConfig.dbDdl());
        p.put("hibernate.boot.allow_jdbc_metadata_access", "true");
        // El controlador se indica de forma explicita: en el servidor de aplicaciones DriverManager puede haber
        // desregistrado el del WAR ("No suitable driver"), y asi Hikari lo instancia directamente.
        if (url.startsWith("jdbc:h2")) {
            p.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
            p.put("hibernate.connection.driver_class", "org.h2.Driver");
            p.put("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        } else if (url.startsWith("jdbc:mysql")) {
            p.put("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
            p.put("hibernate.connection.driver_class", "com.mysql.cj.jdbc.Driver");
            p.put("jakarta.persistence.jdbc.driver", "com.mysql.cj.jdbc.Driver");
        }
        return p;
    }

    private static String causaRaiz(Throwable t) {
        Throwable raiz = t;
        while (raiz.getCause() != null && raiz.getCause() != raiz) {
            raiz = raiz.getCause();
        }
        return raiz.getClass().getSimpleName() + ": " + raiz.getMessage();
    }
}
