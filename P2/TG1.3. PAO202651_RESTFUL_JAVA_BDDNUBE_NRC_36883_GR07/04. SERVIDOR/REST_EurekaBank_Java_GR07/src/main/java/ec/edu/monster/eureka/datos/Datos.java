package ec.edu.monster.eureka.datos;

import ec.edu.monster.eureka.integracion.FrankfurterClient;
import ec.edu.monster.eureka.integracion.ProveedorTasas;
import java.time.Clock;

/**
 * Punto unico de acceso a la base de datos, al reloj del servidor y a los tipos de cambio. En produccion usa
 * MySQL, la hora del sistema y Frankfurter; las pruebas lo cambian con {@link #configurar} y
 * {@link #configurarTasas} para usar H2, una fecha fija y tasas fijas.
 */
public final class Datos {

    private static volatile FuenteDatos fuente = new ConexionMySql();
    private static volatile Clock reloj = Clock.systemDefaultZone();
    private static volatile ProveedorTasas tasas = new FrankfurterClient();

    private Datos() {
    }

    public static FuenteDatos fuente() {
        return fuente;
    }

    public static Clock reloj() {
        return reloj;
    }

    public static ProveedorTasas tasas() {
        return tasas;
    }

    public static void configurar(FuenteDatos nuevaFuente, Clock nuevoReloj) {
        fuente = nuevaFuente;
        reloj = nuevoReloj;
    }

    public static void configurarTasas(ProveedorTasas nuevo) {
        tasas = nuevo;
    }

    /** Vuelve a MySQL, a la hora del sistema y a Frankfurter. */
    public static void restablecer() {
        configurar(new ConexionMySql(), Clock.systemDefaultZone());
        tasas = new FrankfurterClient();
    }
}
