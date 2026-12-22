package ec.edu.monster.aerolinea.datos;

import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Ayudas minimas sobre JDBC: consultas con parametros y transacciones. */
public final class Bd {
    private Bd() {}

    public interface Trabajo<T> { T hacer(Connection c) throws SQLException; }

    public interface Fila<T> { T leer(ResultSet r) throws SQLException; }

    /** Ejecuta todo en una sola transaccion: o se guarda completo o no se guarda nada. */
    public static <T> T en(Trabajo<T> trabajo) {
        try (Connection c = Conexion.abrir()) {
            c.setAutoCommit(false);
            try {
                T r = trabajo.hacer(c);
                c.commit();
                return r;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            Logger.getLogger(Bd.class.getName()).log(Level.SEVERE, "Error de base de datos", e);
            throw new ReglaNegocio("No se pudo acceder a la base de datos. Intente nuevamente.");
        }
    }

    private static PreparedStatement preparar(Connection c, String sql, Object... p) throws SQLException {
        PreparedStatement s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        for (int i = 0; i < p.length; i++) s.setObject(i + 1, p[i]);
        return s;
    }

    public static <T> List<T> listar(Connection c, Fila<T> fila, String sql, Object... p) throws SQLException {
        try (PreparedStatement s = preparar(c, sql, p); ResultSet r = s.executeQuery()) {
            List<T> lista = new ArrayList<>();
            while (r.next()) lista.add(fila.leer(r));
            return lista;
        }
    }

    public static <T> T uno(Connection c, Fila<T> fila, String sql, Object... p) throws SQLException {
        List<T> l = listar(c, fila, sql, p);
        return l.isEmpty() ? null : l.get(0);
    }

    /** INSERT, UPDATE o DELETE. Devuelve la llave generada (o 0). */
    public static int ejecutar(Connection c, String sql, Object... p) throws SQLException {
        try (PreparedStatement s = preparar(c, sql, p)) {
            s.executeUpdate();
            try (ResultSet k = s.getGeneratedKeys()) {
                return k.next() ? k.getInt(1) : 0;
            }
        }
    }
}
