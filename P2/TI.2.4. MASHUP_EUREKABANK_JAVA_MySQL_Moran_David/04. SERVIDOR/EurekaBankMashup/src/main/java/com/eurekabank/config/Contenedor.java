package com.eurekabank.config;

import com.eurekabank.integration.ExchangeRateProvider;
import com.eurekabank.integration.FrankfurterClient;
import com.eurekabank.service.AdminService;
import com.eurekabank.service.AgenciaService;
import com.eurekabank.service.AuthService;
import com.eurekabank.service.ConversionService;
import com.eurekabank.service.CuentaService;
import com.eurekabank.service.OperacionService;
import com.eurekabank.service.PagoQrService;

/**
 * Punto unico donde se arman las piezas de la aplicacion (los servicios no guardan estado, asi que basta una
 * instancia de cada uno). Las pruebas pueden cambiar el proveedor de tasas por uno falso.
 */
public final class Contenedor {

    private static final AuthService AUTH = new AuthService();
    private static final CuentaService CUENTAS = new CuentaService();
    private static final OperacionService OPERACIONES = new OperacionService();
    private static final PagoQrService PAGOS = new PagoQrService();
    private static final AgenciaService AGENCIAS = new AgenciaService();
    private static final AdminService ADMIN = new AdminService();

    private static volatile ConversionService conversion;

    private Contenedor() {
    }

    public static AuthService auth() { return AUTH; }
    public static CuentaService cuentas() { return CUENTAS; }
    public static OperacionService operaciones() { return OPERACIONES; }
    public static PagoQrService pagos() { return PAGOS; }
    public static AgenciaService agencias() { return AGENCIAS; }
    public static AdminService admin() { return ADMIN; }

    public static ConversionService conversion() {
        ConversionService actual = conversion;
        if (actual == null) {
            synchronized (Contenedor.class) {
                if (conversion == null) {
                    conversion = new ConversionService(new FrankfurterClient(AppConfig.frankfurterUrl()));
                }
                actual = conversion;
            }
        }
        return actual;
    }

    /** Solo para pruebas: reemplaza el proveedor de tasas de cambio. */
    public static void usarProveedorDeTasas(ExchangeRateProvider proveedor) {
        conversion = new ConversionService(proveedor);
    }
}
