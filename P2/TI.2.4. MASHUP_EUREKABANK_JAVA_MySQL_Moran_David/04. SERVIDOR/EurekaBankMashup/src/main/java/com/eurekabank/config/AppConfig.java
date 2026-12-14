package com.eurekabank.config;

import java.math.BigDecimal;

/**
 * Configuracion de la aplicacion. Ningun dato sensible va en el codigo ni en el repositorio:
 * se lee de propiedades del sistema (-DMASHUP_DB_PASSWORD=...) o de variables de entorno.
 *
 * <pre>
 * MASHUP_DB_URL            jdbc:mysql://&lt;endpoint-rds&gt;:3306/eurekabank_db?serverTimezone=America/Guayaquil
 * MASHUP_DB_USER           usuario de la base
 * MASHUP_DB_PASSWORD       clave de la base (nunca se escribe en archivos)
 * MASHUP_DB_DDL            validate (defecto) | none | update | create | create-drop
 * MASHUP_DB_POOL           conexiones maximas del pool (10)
 * MASHUP_COOKIE_SECURE     true cuando se publica con HTTPS
 * MASHUP_FX_URL            API de tasas de cambio (https://api.frankfurter.dev/v2)
 * MASHUP_OSRM_URL          servicio de rutas (https://router.project-osrm.org)
 * MASHUP_LIMITE_OPERACION  importe maximo por operacion (50000.00)
 * MASHUP_DEMO              true carga datos de demostracion (solo para pruebas con H2)
 * </pre>
 */
public final class AppConfig {

    private AppConfig() {
    }

    public static String get(String nombre, String porDefecto) {
        String valor = System.getProperty(nombre);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(nombre);
        }
        return (valor == null || valor.isBlank()) ? porDefecto : valor.trim();
    }

    public static boolean getBoolean(String nombre, boolean porDefecto) {
        return Boolean.parseBoolean(get(nombre, String.valueOf(porDefecto)));
    }

    public static int getInt(String nombre, int porDefecto) {
        try {
            return Integer.parseInt(get(nombre, String.valueOf(porDefecto)));
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public static String dbUrl() {
        return get("MASHUP_DB_URL",
                "jdbc:mysql://localhost:3306/eurekabank_db?serverTimezone=America/Guayaquil&allowPublicKeyRetrieval=true");
    }

    public static String dbUsuario() {
        return get("MASHUP_DB_USER", "eureka_app");
    }

    public static String dbClave() {
        return get("MASHUP_DB_PASSWORD", "");
    }

    public static String dbDdl() {
        return get("MASHUP_DB_DDL", "validate");
    }

    public static int dbPool() {
        return Math.max(2, getInt("MASHUP_DB_POOL", 10));
    }

    public static boolean cookieSegura() {
        return getBoolean("MASHUP_COOKIE_SECURE", false);
    }

    public static String frankfurterUrl() {
        return get("MASHUP_FX_URL", "https://api.frankfurter.dev/v2");
    }

    public static String osrmUrl() {
        return get("MASHUP_OSRM_URL", "https://router.project-osrm.org");
    }

    public static boolean demo() {
        return getBoolean("MASHUP_DEMO", false);
    }

    public static BigDecimal limiteOperacion() {
        try {
            return new BigDecimal(get("MASHUP_LIMITE_OPERACION", "50000.00"));
        } catch (NumberFormatException e) {
            return new BigDecimal("50000.00");
        }
    }
}
