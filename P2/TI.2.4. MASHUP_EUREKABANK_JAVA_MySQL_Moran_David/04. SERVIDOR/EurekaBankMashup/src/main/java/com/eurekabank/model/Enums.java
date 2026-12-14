package com.eurekabank.model;

/** Contenedor de las enumeraciones del dominio. Se guardan como texto (VARCHAR) en MySQL. */
public final class Enums {

    private Enums() {
    }

    public enum Rol { CLIENTE, ADMIN }

    public enum EstadoCuenta { ACTIVA, INACTIVA, BLOQUEADA }

    public enum EstadoRegistro { ACTIVO, INACTIVO }

    public enum EstadoAgencia { ACTIVA, INACTIVA }

    public enum EstadoPago { PENDIENTE, COMPLETADO, RECHAZADO, ANULADO }

    public enum TipoMovimiento {
        DEPOSITO("Depósito", true),
        RETIRO("Retiro", false),
        TRANSFERENCIA_SALIDA("Transferencia enviada", false),
        TRANSFERENCIA_ENTRADA("Transferencia recibida", true),
        PAGO_QR_SALIDA("Pago QR", false),
        PAGO_QR_ENTRADA("Cobro QR", true),
        REVERSO_PAGO_QR_ENTRADA("Reverso de pago QR", true),
        REVERSO_PAGO_QR_SALIDA("Reverso de cobro QR", false);

        private final String etiqueta;
        private final boolean credito;

        TipoMovimiento(String etiqueta, boolean credito) {
            this.etiqueta = etiqueta;
            this.credito = credito;
        }

        public String getEtiqueta() {
            return etiqueta;
        }

        /** true si el movimiento aumenta el saldo de la cuenta. */
        public boolean isCredito() {
            return credito;
        }
    }
}
