package ec.edu.monster.aerolinea.servicios;

import ec.edu.monster.aerolinea.modelos.Modelos.Cuota;
import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reglas puras (sin base de datos): validaciones, IVA y amortizacion. */
public final class Reglas {
    public static final BigDecimal IVA = new BigDecimal("0.15");
    public static final int MAX_BOLETOS = 10;
    /** La clase depende de la fila: 1-2 Ejecutiva, 3-5 Premium y el resto Economica. */
    public static final int FILAS_EJECUTIVA = 2, FILAS_PREMIUM = 5;

    public static String clase(String asiento) {
        int fila = Integer.parseInt(asiento.substring(0, asiento.length() - 1));
        return fila <= FILAS_EJECUTIVA ? "Ejecutiva" : fila <= FILAS_PREMIUM ? "Premium" : "Economica";
    }

    /** Precio del asiento a partir del valor del vuelo: Ejecutiva x2, Premium x1.4. */
    public static BigDecimal precio(BigDecimal valorVuelo, String clase) {
        String factor = clase.equals("Ejecutiva") ? "2" : clase.equals("Premium") ? "1.4" : "1";
        return valorVuelo.multiply(new BigDecimal(factor)).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private Reglas() {}

    public static String texto(String v, int max, String campo) {
        String t = v == null ? "" : v.trim();
        if (t.isEmpty()) throw new ReglaNegocio("Ingrese " + campo + ".");
        if (t.length() > max) throw new ReglaNegocio(campo + ": maximo " + max + " caracteres.");
        return t;
    }

    public static String nombre(String v, String campo) {
        String t = texto(v, 80, campo);
        if (!t.matches("[\\p{L} .'-]{3,}")) throw new ReglaNegocio(campo + ": solo letras, minimo 3.");
        return t;
    }

    /** Cedula ecuatoriana (digito verificador) o pasaporte (6 a 13 caracteres con al menos una letra). */
    public static String documento(String v, String campo) {
        String t = texto(v, 13, campo).toUpperCase();
        if (t.matches("(?=.*[A-Z])[A-Z0-9]{6,13}")) return t;
        if (t.matches("\\d{10}")) {
            int suma = 0;
            for (int i = 0; i < 9; i++) {
                int d = (t.charAt(i) - '0') * (i % 2 == 0 ? 2 : 1);
                suma += d > 9 ? d - 9 : d;
            }
            int provincia = Integer.parseInt(t.substring(0, 2));
            if (provincia >= 1 && (provincia <= 24 || provincia == 30) && (10 - suma % 10) % 10 == t.charAt(9) - '0') return t;
        }
        throw new ReglaNegocio(campo + ": cedula o pasaporte no valido.");
    }

    public static String correo(String v) {
        String t = texto(v, 100, "el correo");
        if (!t.matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) throw new ReglaNegocio("El correo no es valido.");
        return t;
    }

    public static BigDecimal iva(BigDecimal subtotal) {
        return subtotal.multiply(IVA).setScale(2, RoundingMode.HALF_UP);
    }

    /** Sistema frances (cuota fija). La tasa es el porcentaje mensual, por ejemplo 1.5. */
    public static List<Cuota> amortizar(BigDecimal total, BigDecimal tasa, int cuotas, LocalDate desde) {
        if (total == null || total.signum() <= 0) throw new ReglaNegocio("El monto debe ser mayor que cero.");
        if (tasa == null || tasa.signum() < 0 || tasa.compareTo(new BigDecimal("5")) > 0)
            throw new ReglaNegocio("La tasa mensual debe estar entre 0 y 5 %.");
        if (cuotas < 3 || cuotas > 24) throw new ReglaNegocio("El numero de cuotas debe estar entre 3 y 24.");
        BigDecimal i = tasa.movePointLeft(2);
        BigDecimal cuota;
        if (i.signum() == 0) {
            cuota = total.divide(BigDecimal.valueOf(cuotas), 2, RoundingMode.HALF_UP);
        } else {
            BigDecimal factor = BigDecimal.ONE.add(i).pow(cuotas);
            cuota = total.multiply(i).multiply(factor)
                    .divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL64).setScale(2, RoundingMode.HALF_UP);
        }
        List<Cuota> tabla = new ArrayList<>();
        BigDecimal saldo = total.setScale(2, RoundingMode.HALF_UP);
        for (int n = 1; n <= cuotas; n++) {
            Cuota c = new Cuota();
            c.numero = n;
            c.vencimiento = desde.plusMonths(n).toString();
            c.interes = saldo.multiply(i).setScale(2, RoundingMode.HALF_UP);
            c.capital = n == cuotas ? saldo : cuota.subtract(c.interes);   // la ultima cierra el saldo
            c.valorCuota = c.capital.add(c.interes);
            saldo = saldo.subtract(c.capital);
            c.saldo = saldo;
            tabla.add(c);
        }
        return tabla;
    }
}
