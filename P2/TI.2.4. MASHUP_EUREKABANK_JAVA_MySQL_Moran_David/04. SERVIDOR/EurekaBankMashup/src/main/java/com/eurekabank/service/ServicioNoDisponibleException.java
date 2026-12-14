package com.eurekabank.service;

/** La base de datos o un servicio imprescindible no responde: la web contesta 503 en lugar de fallar con un error tecnico. */
public class ServicioNoDisponibleException extends RuntimeException {

    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
