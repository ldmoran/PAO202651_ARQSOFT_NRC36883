package com.eurekabank.service;

/**
 * Error de regla de negocio con un mensaje que SI se puede mostrar al usuario
 * (saldo insuficiente, cuenta inactiva, QR vencido...). Los errores tecnicos no usan esta clase.
 */
public class NegocioException extends RuntimeException {

    private final String codigo;

    public NegocioException(String mensaje) {
        this("NEG", mensaje);
    }

    public NegocioException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
