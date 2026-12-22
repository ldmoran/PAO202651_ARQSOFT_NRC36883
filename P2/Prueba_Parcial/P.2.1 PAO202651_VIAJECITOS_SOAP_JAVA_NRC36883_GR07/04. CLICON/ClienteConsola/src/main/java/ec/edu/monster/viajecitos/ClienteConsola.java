package ec.edu.monster.viajecitos;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cliente de consola de Viajecitos SA (sin mashups). */
public class ClienteConsola {
    private static final BufferedReader TECLADO = new BufferedReader(new InputStreamReader(System.in,
            System.console() != null ? System.console().charset() : Charset.defaultCharset()));
    private static SoapClient ws;
    private static String token, rol;
    private static final List<Map<String, Object>> CARRITO = new ArrayList<>();
    private static final List<String> DESCRIPCION = new ArrayList<>();
    private static BigDecimal subtotal = BigDecimal.ZERO;

    public static void main(String[] args) throws IOException {
        ws = new SoapClient(args.length > 0 ? args[0] : System.getProperty("aerolinea.url", "localhost"));
        System.out.println("=== VIAJECITOS SA - Venta de boletos de Aerolineas Condor ===");
        System.out.println("Servicio: " + ws.url());
        while (token == null) iniciarSesion();
        while (true) {
            System.out.println("\n1) Buscar vuelo y agregar boletos   2) Ver carrito y pagar (" + CARRITO.size() + ")");
            System.out.println("3) Historial de compras             4) Ver factura / anular");
            System.out.println("5) Registro de movimientos          6) Vaciar carrito      0) Salir");
            try {
                switch (leer("Opcion")) {
                    case "1" -> buscar();
                    case "2" -> pagar();
                    case "3" -> historial();
                    case "4" -> verFactura();
                    case "5" -> movimientos();
                    case "6" -> vaciar();
                    case "0" -> {
                        ws.llamar("cerrarSesion", mapa("token", token));
                        return;
                    }
                    default -> System.out.println("Opcion no valida.");
                }
            } catch (ServicioException e) {
                System.out.println("** " + e.getMessage());
            } catch (NumberFormatException e) {
                System.out.println("** Ingrese un numero valido.");
            }
        }
    }

    private static String leer(String etiqueta) throws IOException {
        System.out.print(etiqueta + ": ");
        String s = TECLADO.readLine();
        if (s == null) System.exit(0);
        return s.trim();
    }

    private static Map<String, Object> mapa(Object... pares) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) m.put((String) pares[i], pares[i + 1]);
        return m;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> lista(Map<String, Object> m, String clave) {
        return m == null ? List.of() : (List<Map<String, Object>>) m.getOrDefault(clave, List.of());
    }

    private static void iniciarSesion() throws IOException {
        String usuario = leer("Usuario");
        Console consola = System.console();
        String clave = consola != null ? new String(consola.readPassword("Contrasena: ")) : leer("Contrasena");
        try {
            Map<String, Object> s = ws.llamar("iniciarSesion", mapa("usuario", usuario, "contrasena", clave));
            token = (String) s.get("token");
            rol = (String) s.get("rol");
            System.out.println("Bienvenido, " + s.get("nombre") + " (" + rol + ")");
        } catch (ServicioException e) {
            System.out.println("** " + e.getMessage());
        }
    }

    private static void buscar() throws IOException, ServicioException {
        System.out.print("Ciudades:");
        for (Map<String, Object> c : lista(ws.llamar("listarCiudades", mapa()), "ciudades"))
            System.out.print("  " + c.get("codigo") + "=" + c.get("ciudad"));
        System.out.println();
        String origen = leer("Origen"), destino = leer("Destino");
        String fecha = leer("Fecha AAAA-MM-DD (Enter = manana)");
        if (fecha.isEmpty()) fecha = LocalDate.now().plusDays(1).toString();
        List<Map<String, Object>> vuelos = lista(ws.llamar("buscarVuelos",
                mapa("origen", origen, "destino", destino, "fecha", fecha)), "vuelos");
        if (vuelos.isEmpty()) {
            System.out.println("Vuelo no Disponible");
            return;
        }
        Map<String, Object> mayor = vuelos.get(0);
        List<String> aviones = vuelos.stream().map(v -> (String) v.get("avion")).distinct().toList();
        System.out.println("\nAviones disponibles:");
        for (int i = 0; i < aviones.size(); i++) System.out.println("  " + (i + 1) + ") " + aviones.get(i));
        String elegido = leer("Elija el avion (Enter = todos)");
        if (!elegido.isEmpty()) {
            int a = Integer.parseInt(elegido);
            if (a >= 1 && a <= aviones.size())
                vuelos = vuelos.stream().filter(v -> aviones.get(a - 1).equals(v.get("avion"))).toList();
        }
        System.out.println("\nVuelo de mayor valor: " + mayor.get("numero") + "  $" + mayor.get("valor") + "  " + mayor.get("horaSalida"));
        for (int i = 0; i < vuelos.size(); i++) {
            Map<String, Object> v = vuelos.get(i);
            System.out.printf("%2d) %-6s %s  $%-8s %s (%s)  libres: %s%n", i + 1, v.get("numero"), v.get("horaSalida"),
                    v.get("valor"), v.get("avion"), v.get("matricula"), v.get("asientosLibres"));
        }
        int n = Integer.parseInt(leer("Elija el vuelo (0 = cancelar)"));
        if (n < 1 || n > vuelos.size()) return;
        Map<String, Object> vuelo = vuelos.get(n - 1);
        Map<String, Object> m = ws.llamar("obtenerAsientos", mapa("idVuelo", vuelo.get("idVuelo")));
        dibujar(m);
        String asientos = leer("Asientos separados por coma (ej. 1A,1B)").toUpperCase();
        for (String a : asientos.split("[, ]+")) {
            if (a.isEmpty()) continue;
            if (CARRITO.size() >= 10) {
                System.out.println("** Maximo 10 boletos por compra.");
                break;
            }
            String clase = clase(m, a);
            String precio = (String) m.get("precio" + clase);
            CARRITO.add(mapa("idVuelo", vuelo.get("idVuelo"), "asiento", a));
            DESCRIPCION.add(vuelo.get("numero") + " " + vuelo.get("origen") + "-" + vuelo.get("destino") + " asiento " + a + " " + clase + " (" + vuelo.get("avion") + ")  $" + precio);
            subtotal = subtotal.add(new BigDecimal(precio));
        }
        System.out.println("Carrito: " + CARRITO.size() + " boleto(s), subtotal $" + subtotal);
    }

    private static String clase(Map<String, Object> m, String asiento) {
        int fila = Integer.parseInt(asiento.replaceAll("\\D", "").isEmpty() ? "99" : asiento.replaceAll("\\D", ""));
        return fila <= Integer.parseInt((String) m.get("filasEjecutiva")) ? "Ejecutiva"
                : fila <= Integer.parseInt((String) m.get("filasPremium")) ? "Premium" : "Economica";
    }

    @SuppressWarnings("unchecked")
    private static void dibujar(Map<String, Object> m) {
        Object o = m.get("ocupados");
        List<Object> ocupados = o == null ? List.of() : (List<Object>) o;
        String columnas = (String) m.get("columnas");
        System.out.println("\n" + m.get("avion") + "   (XX = ocupado)");
        System.out.println("Filas 1-2 Ejecutiva $" + m.get("precioEjecutiva") + " | 3-5 Premium $" + m.get("precioPremium")
                + " | resto Economica $" + m.get("precioEconomica"));
        for (int f = 1; f <= Integer.parseInt((String) m.get("filas")); f++) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < columnas.length(); i++) {
                String codigo = f + "" + columnas.charAt(i);
                s.append(i == columnas.length() / 2 ? "   " : " ").append(String.format("%-3s", ocupados.contains(codigo) ? "XX" : codigo));
            }
            System.out.println(s);
        }
    }

    private static void vaciar() {
        CARRITO.clear();
        DESCRIPCION.clear();
        subtotal = BigDecimal.ZERO;
        System.out.println("Carrito vacio.");
    }

    private static void pagar() throws IOException, ServicioException {
        if (CARRITO.isEmpty()) {
            System.out.println("El carrito esta vacio.");
            return;
        }
        DESCRIPCION.forEach(System.out::println);
        System.out.println("Subtotal $" + subtotal + " (mas IVA 15 %)");
        for (int i = 0; i < CARRITO.size(); i++) {
            System.out.println("Pasajero del boleto " + DESCRIPCION.get(i));
            CARRITO.get(i).put("pasajeroNombre", leer("  Nombre"));
            CARRITO.get(i).put("pasajeroCedula", leer("  Cedula o pasaporte"));
        }
        System.out.println("Datos del cliente que paga");
        String nombre = leer("  Nombre"), cedula = leer("  Cedula o pasaporte"), correo = leer("  Correo");
        String forma = leer("Forma de pago: 1) Contado  2) Credito").equals("2") ? "CREDITO" : "CONTADO";
        String tasa = "0", cuotas = "0";
        if (forma.equals("CREDITO")) {
            tasa = leer("Tasa de interes mensual % (0 a 5)").replace(',', '.');
            cuotas = leer("Numero de cuotas (3 a 24)");
        }
        Map<String, Object> pedido = mapa("clienteNombre", nombre, "clienteCedula", cedula, "clienteEmail", correo,
                "formaPago", forma, "tasaMensual", new BigDecimal(tasa), "cuotas", Integer.parseInt(cuotas), "boletos", CARRITO);
        if (!leer("Confirmar la compra? (s/n)").equalsIgnoreCase("s")) return;
        imprimir(ws.llamar("comprarBoletos", mapa("token", token, "pedido", pedido)));
        vaciar();
    }

    private static void imprimir(Map<String, Object> f) {
        System.out.println("\n================== FACTURA " + f.get("numero") + " (" + f.get("estado") + ") ==================");
        System.out.println("Cliente: " + f.get("clienteNombre") + "  Doc: " + f.get("clienteCedula") + "  " + f.get("clienteEmail"));
        System.out.println("Fecha: " + f.get("fecha") + "  Vendedor: " + f.get("vendedor") + "  Pago: " + f.get("formaPago"));
        for (Map<String, Object> b : lista(f, "boletos"))
            System.out.printf("  %-6s %s-%s %s  %-18s %-14s %-25s $%s%n", b.get("numeroVuelo"), b.get("origen"), b.get("destino"),
                    b.get("horaSalida"), b.get("avion"), b.get("asiento") + " " + b.get("clase"), b.get("pasajeroNombre"), b.get("valor"));
        System.out.println("Subtotal $" + f.get("subtotal") + "   IVA $" + f.get("iva") + "   TOTAL $" + f.get("total"));
        List<Map<String, Object>> cuotas = lista(f, "cuotas");
        if (!cuotas.isEmpty()) {
            System.out.println("\nTabla de amortizacion, tasa mensual " + f.get("tasaMensual") + " %");
            System.out.println("Cuota Vence       Valor    Interes  Capital  Saldo");
            for (Map<String, Object> c : cuotas)
                System.out.printf("%5s %s %8s %8s %8s %8s%n", c.get("numero"), c.get("vencimiento"), c.get("valorCuota"),
                        c.get("interes"), c.get("capital"), c.get("saldo"));
        }
    }

    private static void historial() throws IOException, ServicioException {
        for (Map<String, Object> c : lista(ws.llamar("listarCompras",
                mapa("token", token, "filtro", leer("Filtro (Enter = todo)"))), "compras"))
            System.out.printf("id %-4s %s %s %-22s %s boleto(s) %s  %s $%s %s%n", c.get("idCompra"), c.get("numero"), c.get("fecha"),
                    c.get("clienteNombre"), c.get("cantidad"), c.get("rutas"), c.get("formaPago"), c.get("total"), c.get("estado"));
    }

    private static void verFactura() throws IOException, ServicioException {
        int id = Integer.parseInt(leer("Id de la compra"));
        imprimir(ws.llamar("obtenerFactura", mapa("token", token, "idCompra", id)));
        if (leer("Anular esta compra? (s/n)").equalsIgnoreCase("s"))
            imprimir(ws.llamar("anularCompra", mapa("token", token, "idCompra", id)));
    }

    private static void movimientos() throws IOException, ServicioException {
        for (Map<String, Object> m : lista(ws.llamar("listarMovimientos",
                mapa("token", token, "filtro", leer("Filtro (Enter = todo)"))), "movimientos"))
            System.out.printf("%s %-9s %-13s %-22s %s %s %s%n", m.get("fecha"), m.get("usuario"), m.get("tipo"),
                    m.getOrDefault("cliente", ""), m.getOrDefault("monto", ""), m.getOrDefault("formaPago", ""), m.get("detalle"));
    }
}
