package ec.edu.monster.aerolinea;

import static org.junit.jupiter.api.Assertions.*;

import ec.edu.monster.aerolinea.modelos.Modelos.Cuota;
import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import ec.edu.monster.aerolinea.servicios.Reglas;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReglasTest {
    private static BigDecimal n(String v) { return new BigDecimal(v); }

    @Test
    void amortizacionCierraElSaldoYSumaElCapital() {
        List<Cuota> t = Reglas.amortizar(n("460.00"), n("1.5"), 6, LocalDate.of(2026, 1, 15));
        assertEquals(6, t.size());
        assertEquals(n("6.90"), t.get(0).interes);
        assertEquals(0, t.get(5).saldo.signum());
        assertEquals(n("460.00"), t.stream().map(c -> c.capital).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void tasaCeroNoGeneraInteres() {
        assertTrue(Reglas.amortizar(n("100"), BigDecimal.ZERO, 3, LocalDate.now()).stream().allMatch(c -> c.interes.signum() == 0));
    }

    @Test
    void rechazaTasaYCuotasFueraDeRango() {
        assertThrows(ReglaNegocio.class, () -> Reglas.amortizar(n("100"), n("5.1"), 6, LocalDate.now()));
        assertThrows(ReglaNegocio.class, () -> Reglas.amortizar(n("100"), n("-1"), 6, LocalDate.now()));
        assertThrows(ReglaNegocio.class, () -> Reglas.amortizar(n("100"), n("1"), 25, LocalDate.now()));
        assertThrows(ReglaNegocio.class, () -> Reglas.amortizar(n("0"), n("1"), 6, LocalDate.now()));
    }

    @Test
    void ivaDeDosBoletosDe200() {
        assertEquals(n("60.00"), Reglas.iva(n("400.00")));
    }

    @Test
    void validaDocumentoNombreYCorreo() {
        assertEquals("1710034065", Reglas.documento("1710034065", "Doc"));
        assertEquals("AB123456", Reglas.documento("ab123456", "Doc"));
        assertThrows(ReglaNegocio.class, () -> Reglas.documento("1710034064", "Doc"));
        assertThrows(ReglaNegocio.class, () -> Reglas.documento("123", "Doc"));
        assertThrows(ReglaNegocio.class, () -> Reglas.nombre("D4vid", "Nombre"));
        assertThrows(ReglaNegocio.class, () -> Reglas.correo("david@"));
    }

    @org.junit.jupiter.api.Test
    void claseYPrecioSegunLaFila() {
        java.math.BigDecimal base = new java.math.BigDecimal("200.00");
        org.junit.jupiter.api.Assertions.assertEquals("Ejecutiva", Reglas.clase("2A"));
        org.junit.jupiter.api.Assertions.assertEquals("Premium", Reglas.clase("5C"));
        org.junit.jupiter.api.Assertions.assertEquals("Economica", Reglas.clase("6C"));
        org.junit.jupiter.api.Assertions.assertEquals("400.00", Reglas.precio(base, "Ejecutiva").toPlainString());
        org.junit.jupiter.api.Assertions.assertEquals("280.00", Reglas.precio(base, "Premium").toPlainString());
        org.junit.jupiter.api.Assertions.assertEquals("200.00", Reglas.precio(base, "Economica").toPlainString());
    }
}
