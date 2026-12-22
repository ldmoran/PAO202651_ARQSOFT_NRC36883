package ec.edu.monster.viajecitos;

import java.util.LinkedHashMap;
import java.util.Map;

/** Une la interfaz HTML con el cliente SOAP: recibe JSON, llama al servicio y devuelve JSON. */
public final class Puente {
    private Puente() {}

    @SuppressWarnings("unchecked")
    public static String atender(String servidor, String operacion, String json) {
        Map<String, Object> r = new LinkedHashMap<>();
        try {
            Object datos = new SoapClient(servidor).llamar(operacion, (Map<String, Object>) Json.leer(json));
            r.put("ok", true);
            r.put("datos", datos);
        } catch (ServicioException e) {
            r.put("ok", false);
            r.put("error", e.getMessage());
        } catch (RuntimeException e) {
            r.put("ok", false);
            r.put("error", "Solicitud no valida.");
        }
        return Json.escribir(r);
    }
}
