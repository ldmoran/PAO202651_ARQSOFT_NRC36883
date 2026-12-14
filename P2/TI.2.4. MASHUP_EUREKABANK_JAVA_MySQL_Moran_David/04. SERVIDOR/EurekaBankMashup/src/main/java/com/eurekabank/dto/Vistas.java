package com.eurekabank.dto;

import com.eurekabank.model.Enums;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Objetos de transferencia (DTO) que viajan a las vistas JSP y al JSON. Las entidades JPA nunca llegan a la vista:
 * asi no se exponen datos internos ni se disparan cargas perezosas fuera de la transaccion.
 */
public final class Vistas {

    private Vistas() {
    }

    /** Usuario autenticado guardado en la sesion HTTP. */
    public record SesionUsuario(Long idUsuario, Long idCliente, String username, String nombreCompleto, Enums.Rol rol) {
        public boolean esAdmin() {
            return rol == Enums.Rol.ADMIN;
        }

        public boolean isAdmin() { return esAdmin(); }
        public String getUsername() { return username; }
        public String getNombreCompleto() { return nombreCompleto; }
        public Enums.Rol getRol() { return rol; }
    }

    public record CuentaVista(Long id, String numero, String tipo, BigDecimal saldo, String moneda, String estado,
                              String titular) {
        /** 22000012345 -> ******2345 (para mostrar sin exponer el numero completo). */
        public String getNumeroEnmascarado() {
            if (numero == null || numero.length() <= 4) {
                return numero;
            }
            return "*".repeat(numero.length() - 4) + numero.substring(numero.length() - 4);
        }

        public boolean isActiva() {
            return "ACTIVA".equals(estado);
        }

        public Long getId() {
            return id;
        }

        public String getNumero() {
            return numero;
        }

        public String getTipo() {
            return tipo;
        }

        public BigDecimal getSaldo() {
            return saldo;
        }

        public String getMoneda() {
            return moneda;
        }

        public String getEstado() {
            return estado;
        }

        public String getTitular() {
            return titular;
        }
    }

    public record MovimientoVista(Long id, LocalDateTime fecha, String tipo, String etiqueta, boolean credito,
                                  BigDecimal valor, BigDecimal saldoResultante, String descripcion, String cuenta) {
        public Long getId() { return id; }
        public LocalDateTime getFecha() { return fecha; }
        public String getTipo() { return tipo; }
        public String getEtiqueta() { return etiqueta; }
        public boolean isCredito() { return credito; }
        public BigDecimal getValor() { return valor; }
        public BigDecimal getSaldoResultante() { return saldoResultante; }
        public String getDescripcion() { return descripcion; }
        public String getCuenta() { return cuenta; }
    }

    public record Pagina<T>(List<T> items, int pagina, int totalPaginas, long total) {
        public List<T> getItems() { return items; }
        public int getPagina() { return pagina; }
        public int getTotalPaginas() { return totalPaginas; }
        public long getTotal() { return total; }
        public boolean isHayAnterior() { return pagina > 1; }
        public boolean isHaySiguiente() { return pagina < totalPaginas; }
    }

    /** Tasa de cambio entregada por la API externa. {@code enCache} indica que se uso una copia guardada. */
    public record TasaCambio(String origen, String destino, BigDecimal tasa, LocalDate fecha, boolean enCache,
                             boolean obsoleta) {
        public String getOrigen() { return origen; }
        public String getDestino() { return destino; }
        public BigDecimal getTasa() { return tasa; }
        public LocalDate getFecha() { return fecha; }
        public boolean isEnCache() { return enCache; }
        public boolean isObsoleta() { return obsoleta; }
    }

    public record ConversionVista(BigDecimal importe, String origen, String destino, BigDecimal resultado,
                                  TasaCambio tasa) {
        public BigDecimal getImporte() { return importe; }
        public String getOrigen() { return origen; }
        public String getDestino() { return destino; }
        public BigDecimal getResultado() { return resultado; }
        public TasaCambio getTasa() { return tasa; }
    }

    /** Cuenta con su equivalente en otra moneda (o el motivo por el que no se pudo calcular). */
    public record CuentaConEquivalente(CuentaVista cuenta, BigDecimal equivalente, String monedaEquivalente,
                                       TasaCambio tasa, String aviso) {
        public CuentaVista getCuenta() { return cuenta; }
        public BigDecimal getEquivalente() { return equivalente; }
        public String getMonedaEquivalente() { return monedaEquivalente; }
        public TasaCambio getTasa() { return tasa; }
        public String getAviso() { return aviso; }
    }

    public record EstablecimientoVista(Long id, String nombre, String ruc, String direccion, String telefono,
                                       String correo, String estado, String cuentaReceptora, String token,
                                       LocalDateTime expiraQr, boolean qrVigente) {
        public Long getId() { return id; }
        public String getNombre() { return nombre; }
        public String getRuc() { return ruc; }
        public String getDireccion() { return direccion; }
        public String getTelefono() { return telefono; }
        public String getCorreo() { return correo; }
        public String getEstado() { return estado; }
        public String getCuentaReceptora() { return cuentaReceptora; }
        public String getToken() { return token; }
        public LocalDateTime getExpiraQr() { return expiraQr; }
        public boolean isQrVigente() { return qrVigente; }
    }

    /** Resultado de leer un QR: el comercio identificado (todavia sin autorizacion de pago). */
    public record ComercioIdentificado(String token, Long idEstablecimiento, String nombre, String direccion,
                                       String ruc) {
        public String getToken() { return token; }
        public Long getIdEstablecimiento() { return idEstablecimiento; }
        public String getNombre() { return nombre; }
        public String getDireccion() { return direccion; }
        public String getRuc() { return ruc; }
    }

    public record PagoVista(Long id, String referencia, LocalDateTime fecha, String clienteNombre,
                            String establecimiento, String rucEstablecimiento, String cuentaOrigen,
                            BigDecimal importe, String moneda, String estado, LocalDateTime fechaAnulacion,
                            String motivoAnulacion) {
        public Long getId() { return id; }
        public String getReferencia() { return referencia; }
        public LocalDateTime getFecha() { return fecha; }
        public String getClienteNombre() { return clienteNombre; }
        public String getEstablecimiento() { return establecimiento; }
        public String getRucEstablecimiento() { return rucEstablecimiento; }
        public String getCuentaOrigen() { return cuentaOrigen; }
        public BigDecimal getImporte() { return importe; }
        public String getMoneda() { return moneda; }
        public String getEstado() { return estado; }
        public LocalDateTime getFechaAnulacion() { return fechaAnulacion; }
        public String getMotivoAnulacion() { return motivoAnulacion; }
        public boolean isCompletado() { return "COMPLETADO".equals(estado); }
    }

    public record AgenciaVista(Long id, String codigo, String nombre, String direccion, String ciudad,
                               String provincia, String telefono, String correo, double latitud, double longitud,
                               String horario, String servicios, String estado) {
        public Long getId() { return id; }
        public String getCodigo() { return codigo; }
        public String getNombre() { return nombre; }
        public String getDireccion() { return direccion; }
        public String getCiudad() { return ciudad; }
        public String getProvincia() { return provincia; }
        public String getTelefono() { return telefono; }
        public String getCorreo() { return correo; }
        public double getLatitud() { return latitud; }
        public double getLongitud() { return longitud; }
        public String getHorario() { return horario; }
        public String getServicios() { return servicios; }
        public String getEstado() { return estado; }
    }

    public record ClienteVista(Long id, String identificacion, String nombreCompleto, String correo, String telefono,
                               String username, String rol, boolean activo, int cuentas) {
        public Long getId() { return id; }
        public String getIdentificacion() { return identificacion; }
        public String getNombreCompleto() { return nombreCompleto; }
        public String getCorreo() { return correo; }
        public String getTelefono() { return telefono; }
        public String getUsername() { return username; }
        public String getRol() { return rol; }
        public boolean isActivo() { return activo; }
        public int getCuentas() { return cuentas; }
    }

    public record ResumenAdmin(long clientes, long cuentas, long establecimientos, long agencias, long pagos,
                               BigDecimal totalPagos) {
        public long getClientes() { return clientes; }
        public long getCuentas() { return cuentas; }
        public long getEstablecimientos() { return establecimientos; }
        public long getAgencias() { return agencias; }
        public long getPagos() { return pagos; }
        public BigDecimal getTotalPagos() { return totalPagos; }
    }
}
