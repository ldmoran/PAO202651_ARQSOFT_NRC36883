package ec.edu.monster.viajecitos;

/** Mensaje de error para mostrar al usuario (SOAP Fault o problema de conexion). */
public class ServicioException extends Exception {
    public ServicioException(String mensaje) { super(mensaje); }
}
