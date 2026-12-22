package ec.edu.monster.aerolinea.servicios;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import ec.edu.monster.aerolinea.datos.Bd;
import ec.edu.monster.aerolinea.modelos.Modelos.*;
import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mashups: pago con QR (ZXing), cambio de divisas (Frankfurter) y agencias para el mapa. */
public class ServicioMashup {
    private static final List<String> MONEDAS = List.of("EUR", "GBP", "MXN", "BRL", "JPY", "CAD", "CHF", "CNY");
    private final ServicioVentas ventas = new ServicioVentas();

    public PagoQr generarQr(Sesion s, Pedido p) {
        if (p != null) p.formaPago = "QR";
        return Bd.en(c -> {
            Factura f = ventas.preparar(c, p);
            PagoQr q = new PagoQr();
            q.tokenPago = UUID.randomUUID().toString();
            q.total = f.total;
            q.contenido = contenido(q.tokenPago, f.total, f.cantidad);
            try (Jsonb json = JsonbBuilder.create()) {
                Bd.ejecutar(c, "INSERT INTO pago_qr (token,usuario,pedido,total,fecha) VALUES (?,?,?,?,NOW())",
                        q.tokenPago, s.usuario, json.toJson(p), f.total);
                q.imagenBase64 = imagen(q.contenido);
            } catch (java.sql.SQLException e) {
                throw e;
            } catch (Exception e) {
                throw new ReglaNegocio("No se pudo generar el codigo QR.");
            }
            ServicioSesion.movimiento(c, s.usuario, "QR_GENERADO", f.clienteNombre,
                    f.cantidad + " boleto(s) pendientes de pago", f.total, "QR", null);
            return q;
        });
    }

    /** Cobros QR que todavia se pueden pagar (el administrador ve los de todos). */
    public Listado pendientes(Sesion s) {
        Listado l = new Listado();
        l.pagos = Bd.en(c -> {
            List<PagoPendiente> lista = Bd.listar(c, r -> {
                PagoPendiente x = new PagoPendiente();
                x.tokenPago = r.getString("token");
                x.total = r.getBigDecimal("total");
                x.fecha = r.getTimestamp("fecha").toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                x.detalle = r.getString("pedido");
                return x;
            }, "SELECT * FROM pago_qr WHERE estado='PENDIENTE' AND fecha > NOW() - INTERVAL 24 HOUR "
                    + "AND (?='ADMIN' OR usuario=?) ORDER BY fecha DESC", s.rol, s.usuario);
            for (PagoPendiente x : lista) {
                Pedido p = leerPedido(x.detalle);
                x.cliente = p.clienteNombre;
                StringBuilder detalle = new StringBuilder();
                for (BoletoPedido b : p.boletos) {
                    String vuelo = Bd.uno(c, r -> r.getString(1),
                            "SELECT CONCAT(numero_vuelo,' ',ciudad_origen,'-',ciudad_destino) FROM vuelo WHERE id_vuelo=?", b.idVuelo);
                    detalle.append(detalle.length() == 0 ? "" : ", ").append(vuelo).append(" asiento ").append(b.asiento);
                }
                x.detalle = detalle.toString();
                x.imagenBase64 = imagen(contenido(x.tokenPago, x.total, p.boletos.size()));
            }
            return new java.util.ArrayList<>(lista);
        });
        return l;
    }

    /** Lo consulta la pantalla que muestra el QR para saber si ya lo pagaron. */
    public PagoQr consultarQr(Sesion s, String tokenPago) {
        PagoQr q = Bd.en(c -> Bd.uno(c, r -> {
            PagoQr x = new PagoQr();
            x.tokenPago = tokenPago;
            x.total = r.getBigDecimal("total");
            x.idCompra = r.getInt("id_compra");
            x.estado = r.getString("estado").equals("PAGADO") ? "PAGADO" : r.getBoolean("vigente") ? "PENDIENTE" : "VENCIDO";
            return x;
        }, "SELECT *, fecha > NOW() - INTERVAL 24 HOUR vigente FROM pago_qr WHERE token=? AND (?='ADMIN' OR usuario=?)",
                tokenPago, s.rol, s.usuario));
        if (q == null) throw new ReglaNegocio("El codigo QR no existe.");
        return q;
    }

    private static String contenido(String token, BigDecimal total, int boletos) {
        return "VIAJECITOS|PAGO=" + token + "|USD=" + total + "|BOLETOS=" + boletos;
    }

    private static String imagen(String contenido) {
        try (ByteArrayOutputStream png = new ByteArrayOutputStream()) {
            MatrixToImageWriter.writeToStream(new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 260, 260), "PNG", png);
            return Base64.getEncoder().encodeToString(png.toByteArray());
        } catch (Exception e) {
            throw new ReglaNegocio("No se pudo generar el codigo QR.");
        }
    }

    private static Pedido leerPedido(String texto) {
        try (Jsonb json = JsonbBuilder.create()) {
            return json.fromJson(texto, Pedido.class);
        } catch (Exception e) {
            throw new ReglaNegocio("No se pudo leer el pedido del QR.");
        }
    }

    public Factura confirmarQr(Sesion s, String tokenPago) {
        Factura guardada = Bd.en(c -> {
            String[] cobro = Bd.uno(c, r -> new String[]{r.getString("pedido"), r.getString("usuario")},
                    "SELECT pedido, usuario FROM pago_qr WHERE token=? AND (?='ADMIN' OR usuario=?) AND estado='PENDIENTE' "
                            + "AND fecha > NOW() - INTERVAL 24 HOUR FOR UPDATE", tokenPago, s.rol, s.usuario);
            if (cobro == null) throw new ReglaNegocio("El codigo QR no existe, ya fue pagado o expiro (24 horas).");
            int id = ventas.registrar(c, cobro[1], ventas.preparar(c, leerPedido(cobro[0])));
            Bd.ejecutar(c, "UPDATE pago_qr SET estado='PAGADO', id_compra=? WHERE token=?", id, tokenPago);
            Factura f = new Factura();
            f.idCompra = id;
            return f;
        });
        return ventas.factura(s, guardada.idCompra);
    }

    public Listado monedas() {
        Listado l = new Listado();
        l.monedas = MONEDAS;
        return l;
    }

    public Conversion convertir(BigDecimal monto, String moneda) {
        if (monto == null || monto.signum() <= 0 || monto.compareTo(new BigDecimal("1000000")) > 0)
            throw new ReglaNegocio("El monto debe estar entre 0.01 y 1000000.");
        String m = Reglas.texto(moneda, 3, "la moneda").toUpperCase();
        if (!MONEDAS.contains(m)) throw new ReglaNegocio("Moneda no disponible.");
        try {
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(
                            URI.create("https://api.frankfurter.dev/v1/latest?base=USD&symbols=" + m))
                    .timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofString());
            Matcher tasa = Pattern.compile("\"" + m + "\"\\s*:\\s*([0-9.]+)").matcher(r.body());
            Matcher fecha = Pattern.compile("\"date\"\\s*:\\s*\"([0-9-]+)\"").matcher(r.body());
            if (r.statusCode() != 200 || !tasa.find()) throw new ReglaNegocio("El servicio de divisas no respondio.");
            Conversion c = new Conversion();
            c.moneda = m;
            c.montoUsd = monto;
            c.tasa = new BigDecimal(tasa.group(1));
            c.montoConvertido = monto.multiply(c.tasa).setScale(2, RoundingMode.HALF_UP);
            c.fechaTasa = fecha.find() ? fecha.group(1) : "";
            return c;
        } catch (java.io.IOException e) {
            throw new ReglaNegocio("No hay conexion con el servicio de divisas.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReglaNegocio("La consulta de divisas fue interrumpida.");
        }
    }

    public Listado agencias() {
        Listado l = new Listado();
        l.agencias = Bd.en(c -> Bd.listar(c, r -> {
            Agencia a = new Agencia();
            a.codigo = r.getString("cod_agencia");
            a.nombre = r.getString("nombre");
            a.direccion = r.getString("direccion");
            a.ciudad = r.getString("ciudad");
            a.telefono = r.getString("telefono");
            a.horario = r.getString("horario");
            a.latitud = r.getBigDecimal("latitud");
            a.longitud = r.getBigDecimal("longitud");
            return a;
        }, "SELECT * FROM agencia ORDER BY nombre"));
        return l;
    }
}
