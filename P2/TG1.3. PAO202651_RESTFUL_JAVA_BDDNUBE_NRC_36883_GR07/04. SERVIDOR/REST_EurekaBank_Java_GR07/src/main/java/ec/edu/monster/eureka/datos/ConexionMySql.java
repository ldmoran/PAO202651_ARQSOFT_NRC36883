package ec.edu.monster.eureka.datos;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Conexion a MySQL en la nube (Amazon RDS, esquema "eurekabank").
 *
 * Los datos de conexion no estan en el codigo: se leen, en este orden, de
 * 1) propiedades del sistema (-Deureka.db.url, -Deureka.db.usuario, -Deureka.db.clave),
 * 2) variables de entorno (EUREKA_DB_URL, EUREKA_DB_USUARIO, EUREKA_DB_CLAVE),
 * 3) el archivo eureka.properties del classpath (valores por defecto de desarrollo).
 */
public class ConexionMySql implements FuenteDatos {

    private final String url;
    private final String usuario;
    private final String clave;

    public ConexionMySql() {
        Properties archivo = new Properties();
        try (InputStream in = ConexionMySql.class.getResourceAsStream("/eureka.properties")) {
            if (in != null) {
                archivo.load(in);
            }
        } catch (IOException e) {
            // se usan los valores por defecto
        }
        this.url = valor("eureka.db.url", "EUREKA_DB_URL", archivo.getProperty("db.url",
                "jdbc:mysql://eurekabank-mysql.czw0u884uh5u.us-east-2.rds.amazonaws.com:3306/eurekabank?allowPublicKeyRetrieval=true&serverTimezone=America/Guayaquil"));
        this.usuario = valor("eureka.db.usuario", "EUREKA_DB_USUARIO", archivo.getProperty("db.usuario", "admin"));
        this.clave = valor("eureka.db.clave", "EUREKA_DB_CLAVE", archivo.getProperty("db.clave", ""));
    }

    private static String valor(String propiedad, String variable, String porDefecto) {
        String v = System.getProperty(propiedad);
        if (v == null || v.isBlank()) {
            v = System.getenv(variable);
        }
        return (v == null || v.isBlank()) ? porDefecto : v;
    }

    @Override
    public Connection obtenerConexion() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("No se encuentra el driver de MySQL", e);
        }
        try {
            Properties propiedades = new Properties();
            propiedades.setProperty("user", usuario);
            propiedades.setProperty("password", clave);
            // Algunos servidores de aplicaciones (Payara) definen un certificado de cliente propio con -Djavax.net.ssl.keyStore y el conector
            // de MySQL lo presentaria a Amazon RDS, que lo rechaza (unknown_ca). Con un almacen vacio propio no se envia ningun certificado de cliente.
            String vacio = almacenVacio();
            if (vacio != null) {
                propiedades.setProperty("clientCertificateKeyStoreUrl", vacio);
                propiedades.setProperty("clientCertificateKeyStoreType", "PKCS12");
                propiedades.setProperty("clientCertificateKeyStorePassword", "eureka");
            }
            return DriverManager.getConnection(url, propiedades);
        } catch (SQLException e) {
            // Se registra la causa (sin la clave) para poder diagnosticar problemas de conexion con la nube.
            StringBuilder causas = new StringBuilder();
            for (Throwable t = e; t != null; t = t.getCause()) {
                causas.append(causas.length() == 0 ? "" : " <- ").append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
            }
            Logger.getLogger("eureka.db").warning("No se pudo conectar a la base de datos con el usuario '" + usuario + "' (clave "
                    + (clave.isEmpty() ? "VACIA" : "definida") + "): " + causas);
            throw e;
        }
    }

    private static String almacenVacio() {
        try {
            java.io.File f = java.io.File.createTempFile("eureka-sin-certificado", ".p12");
            f.deleteOnExit();
            java.security.KeyStore ks = java.security.KeyStore.getInstance("PKCS12");
            ks.load(null, null);
            try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                ks.store(out, "eureka".toCharArray());
            }
            return f.toURI().toString();
        } catch (Exception e) {
            return null;
        }
    }
}
