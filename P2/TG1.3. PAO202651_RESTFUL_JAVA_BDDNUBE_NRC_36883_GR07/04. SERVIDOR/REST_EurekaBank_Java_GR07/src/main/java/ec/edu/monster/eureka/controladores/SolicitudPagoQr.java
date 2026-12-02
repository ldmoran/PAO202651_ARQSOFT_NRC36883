package ec.edu.monster.eureka.controladores;

import java.math.BigDecimal;

/** Cuerpo JSON de POST /api/pagos-qr. */
public class SolicitudPagoQr {

    private String token;
    private String cuentaOrigen;
    private BigDecimal monto;
    private String claveIdempotencia;

    public SolicitudPagoQr() {
    }

    public SolicitudPagoQr(String token, String cuentaOrigen, BigDecimal monto, String claveIdempotencia) {
        this.token = token;
        this.cuentaOrigen = cuentaOrigen;
        this.monto = monto;
        this.claveIdempotencia = claveIdempotencia;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getCuentaOrigen() {
        return cuentaOrigen;
    }

    public void setCuentaOrigen(String cuentaOrigen) {
        this.cuentaOrigen = cuentaOrigen;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public String getClaveIdempotencia() {
        return claveIdempotencia;
    }

    public void setClaveIdempotencia(String claveIdempotencia) {
        this.claveIdempotencia = claveIdempotencia;
    }
}
