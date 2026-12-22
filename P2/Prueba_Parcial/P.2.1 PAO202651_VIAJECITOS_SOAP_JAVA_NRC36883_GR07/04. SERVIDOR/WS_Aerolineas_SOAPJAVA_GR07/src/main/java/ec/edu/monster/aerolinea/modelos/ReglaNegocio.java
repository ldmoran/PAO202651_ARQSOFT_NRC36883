package ec.edu.monster.aerolinea.modelos;

/** Error que se le muestra al usuario; viaja como SOAP Fault. */
public class ReglaNegocio extends RuntimeException {
    public ReglaNegocio(String mensaje) { super(mensaje); }
}
