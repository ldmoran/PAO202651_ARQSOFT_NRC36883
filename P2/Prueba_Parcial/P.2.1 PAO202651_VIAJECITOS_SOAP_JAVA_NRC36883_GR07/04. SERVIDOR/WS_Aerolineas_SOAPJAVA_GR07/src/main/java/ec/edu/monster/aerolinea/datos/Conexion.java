package ec.edu.monster.aerolinea.datos;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Conexion a MySQL. Se configura con -Daerolinea.db.* o las variables AEROLINEA_DB_*. */
public final class Conexion {
    private Conexion() {}

    private static String valor(String propiedad, String variable, String porDefecto) {
        String v = System.getProperty(propiedad, System.getenv(variable));
        return v == null || v.isBlank() ? porDefecto : v;
    }

    public static Connection abrir() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Falta el driver de MySQL", e);
        }
        Properties p = new Properties();
        p.setProperty("user", valor("aerolinea.db.usuario", "AEROLINEA_DB_USUARIO", "admin"));
        p.setProperty("password", valor("aerolinea.db.clave", "AEROLINEA_DB_CLAVE", ""));
        // Payara define su propio almacen de certificados; sin esto el driver se lo presenta a RDS y la conexion se corta
        p.setProperty("fallbackToSystemKeyStore", "false");
        p.setProperty("fallbackToSystemTrustStore", "false");
        return DriverManager.getConnection(
                valor("aerolinea.db.url", "AEROLINEA_DB_URL",
                        "jdbc:mysql://localhost:3306/aerolineas_condor?allowPublicKeyRetrieval=true&connectTimeout=10000"), p);
    }
}
