import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import ec.edu.monster.eureka.db.ConexionMySql;

/** Prueba la misma conexion que usa el servidor (ConexionMySql) y muestra el error completo si falla. No imprime la clave. */
public class Sonda {
    public static void main(String[] args) throws Exception {
        String clave = System.getenv("EUREKA_DB_CLAVE");
        System.out.println("Variable EUREKA_DB_CLAVE: " + (clave == null ? "NO EXISTE" : "definida (" + clave.length() + " caracteres)"));
        try (Connection cn = new ConexionMySql().obtenerConexion(); Statement st = cn.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT VERSION()")) {
                rs.next();
                System.out.println("Version de MySQL en RDS: " + rs.getString(1));
            }
            for (String t : new String[] {"agencia", "cuenta", "cliente"}) {
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + t)) {
                    rs.next();
                    System.out.println("  tabla " + t + ": " + rs.getInt(1) + " filas");
                } catch (Exception e) {
                    System.out.println("  tabla " + t + ": ERROR " + e.getMessage());
                }
            }
            System.out.println("CONEXION OK");
        } catch (Exception e) {
            System.out.println("FALLO LA CONEXION:");
            for (Throwable t = e; t != null; t = t.getCause()) {
                System.out.println("  - " + t.getClass().getName() + ": " + t.getMessage());
            }
        }
    }
}
