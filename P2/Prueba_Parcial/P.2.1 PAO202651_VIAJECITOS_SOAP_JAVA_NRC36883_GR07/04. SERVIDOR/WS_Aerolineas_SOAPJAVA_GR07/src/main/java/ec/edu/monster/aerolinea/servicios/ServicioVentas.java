package ec.edu.monster.aerolinea.servicios;

import ec.edu.monster.aerolinea.datos.Bd;
import ec.edu.monster.aerolinea.modelos.Modelos.*;
import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Vuelos, asientos, compras de varios boletos, facturas e historial. */
public class ServicioVentas {
    private static final DateTimeFormatter FH = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String VUELOS = "SELECT v.*, a.modelo, a.matricula, a.filas, a.columnas, "
            + "a.filas*CHAR_LENGTH(a.columnas) - (SELECT COUNT(*) FROM boleto b WHERE b.id_vuelo=v.id_vuelo AND b.ocupado=1) libres "
            + "FROM vuelo v JOIN avion a ON a.id_avion=v.id_avion ";

    private static String hora(ResultSet r, String columna) throws SQLException {
        return r.getTimestamp(columna).toLocalDateTime().format(FH);
    }

    public Listado ciudades() {
        Listado l = new Listado();
        l.ciudades = Bd.en(c -> Bd.listar(c, r -> {
            Ciudad x = new Ciudad();
            x.codigo = r.getString("cod_ciudad");
            x.ciudad = r.getString("ciudad");
            x.aeropuerto = r.getString("nombre");
            x.pais = r.getString("pais");
            return x;
        }, "SELECT * FROM aeropuerto ORDER BY ciudad"));
        return l;
    }

    public Listado buscarVuelos(String origen, String destino, String fecha) {
        String o = Reglas.texto(origen, 3, "la ciudad de origen").toUpperCase();
        String d = Reglas.texto(destino, 3, "la ciudad de destino").toUpperCase();
        if (o.equals(d)) throw new ReglaNegocio("El origen y el destino deben ser diferentes.");
        LocalDate dia;
        try {
            dia = LocalDate.parse(Reglas.texto(fecha, 10, "la fecha"));
        } catch (java.time.format.DateTimeParseException e) {
            throw new ReglaNegocio("La fecha debe tener el formato AAAA-MM-DD.");
        }
        if (dia.isBefore(LocalDate.now())) throw new ReglaNegocio("La fecha no puede ser anterior a hoy.");
        Listado l = new Listado();
        l.vuelos = Bd.en(c -> Bd.listar(c, r -> {
            Vuelo v = new Vuelo();
            v.idVuelo = r.getInt("id_vuelo");
            v.numero = r.getString("numero_vuelo");
            v.origen = r.getString("ciudad_origen");
            v.destino = r.getString("ciudad_destino");
            v.valor = r.getBigDecimal("valor");
            v.horaSalida = hora(r, "hora_salida");
            v.avion = r.getString("modelo");
            v.matricula = r.getString("matricula");
            v.asientosLibres = r.getInt("libres");
            return v;
        }, VUELOS + "WHERE v.ciudad_origen=? AND v.ciudad_destino=? AND DATE(v.hora_salida)=? AND v.estado='PROGRAMADO' "
                + "AND v.hora_salida > NOW() ORDER BY v.valor DESC, v.hora_salida", o, d, dia.toString()));
        if (l.vuelos.isEmpty()) l.mensaje = "Vuelo no Disponible";
        else l.vuelos.get(0).mayorValor = true;
        return l;
    }

    public MapaAsientos asientos(int idVuelo) {
        return Bd.en(c -> {
            MapaAsientos m = Bd.uno(c, r -> {
                MapaAsientos x = new MapaAsientos();
                x.idVuelo = idVuelo;
                x.filas = r.getInt("filas");
                x.columnas = r.getString("columnas");
                x.avion = r.getString("modelo") + " (" + r.getString("matricula") + ")";
                x.filasEjecutiva = Reglas.FILAS_EJECUTIVA;
                x.filasPremium = Reglas.FILAS_PREMIUM;
                BigDecimal base = r.getBigDecimal("valor");
                x.precioEjecutiva = Reglas.precio(base, "Ejecutiva");
                x.precioPremium = Reglas.precio(base, "Premium");
                x.precioEconomica = Reglas.precio(base, "Economica");
                return x;
            }, VUELOS + "WHERE v.id_vuelo=?", idVuelo);
            if (m == null) throw new ReglaNegocio("El vuelo no existe.");
            m.ocupados = Bd.listar(c, r -> r.getString(1), "SELECT asiento FROM boleto WHERE id_vuelo=? AND ocupado=1", idVuelo);
            return m;
        });
    }

    /** Valida el pedido completo y calcula totales sin guardar nada. */
    Factura preparar(Connection c, Pedido p) throws SQLException {
        if (p == null) throw new ReglaNegocio("Falta el pedido.");
        Factura f = new Factura();
        f.clienteNombre = Reglas.nombre(p.clienteNombre, "el nombre del cliente");
        f.clienteCedula = Reglas.documento(p.clienteCedula, "el documento del cliente");
        f.clienteEmail = Reglas.correo(p.clienteEmail);
        f.formaPago = Reglas.texto(p.formaPago, 8, "la forma de pago").toUpperCase();
        if (!List.of("CONTADO", "CREDITO", "QR").contains(f.formaPago)) throw new ReglaNegocio("Forma de pago no valida.");
        if (p.boletos == null || p.boletos.isEmpty()) throw new ReglaNegocio("Agregue al menos un boleto.");
        if (p.boletos.size() > Reglas.MAX_BOLETOS)
            throw new ReglaNegocio("Maximo " + Reglas.MAX_BOLETOS + " boletos por compra.");
        Set<String> elegidos = new HashSet<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (BoletoPedido bp : p.boletos) {
            Boleto b = Bd.uno(c, r -> {
                Boleto x = new Boleto();
                x.idVuelo = r.getInt("id_vuelo");
                x.numeroVuelo = r.getString("numero_vuelo");
                x.origen = r.getString("ciudad_origen");
                x.destino = r.getString("ciudad_destino");
                x.horaSalida = hora(r, "hora_salida");
                x.avion = r.getString("modelo");
                x.matricula = r.getString("matricula");
                String asiento = Reglas.texto(bp.asiento, 4, "el asiento").toUpperCase();
                if (!asiento.matches("\\d{1,2}[A-Z]")
                        || Integer.parseInt(asiento.substring(0, asiento.length() - 1)) < 1
                        || Integer.parseInt(asiento.substring(0, asiento.length() - 1)) > r.getInt("filas")
                        || r.getString("columnas").indexOf(asiento.charAt(asiento.length() - 1)) < 0)
                    throw new ReglaNegocio("El asiento " + asiento + " no existe en el avion del vuelo " + x.numeroVuelo + ".");
                x.asiento = Integer.parseInt(asiento.substring(0, asiento.length() - 1)) + asiento.substring(asiento.length() - 1);
                x.clase = Reglas.clase(x.asiento);
                x.valor = Reglas.precio(r.getBigDecimal("valor"), x.clase);
                if (!r.getString("estado").equals("PROGRAMADO")
                        || !r.getTimestamp("hora_salida").toLocalDateTime().isAfter(LocalDateTime.now()))
                    throw new ReglaNegocio("El vuelo " + x.numeroVuelo + " ya no esta disponible.");
                return x;
            }, VUELOS + "WHERE v.id_vuelo=?", bp.idVuelo);
            if (b == null) throw new ReglaNegocio("El vuelo no existe.");
            b.pasajeroNombre = Reglas.nombre(bp.pasajeroNombre, "el nombre del pasajero");
            b.pasajeroCedula = Reglas.documento(bp.pasajeroCedula, "el documento del pasajero");
            if (!elegidos.add(b.idVuelo + ":" + b.asiento))
                throw new ReglaNegocio("El asiento " + b.asiento + " esta repetido en el pedido.");
            if (Bd.uno(c, r -> 1, "SELECT 1 FROM boleto WHERE id_vuelo=? AND asiento=? AND ocupado=1", b.idVuelo, b.asiento) != null)
                throw new ReglaNegocio("El asiento " + b.asiento + " del vuelo " + b.numeroVuelo + " ya fue vendido.");
            f.boletos.add(b);
            subtotal = subtotal.add(b.valor);
        }
        f.cantidad = f.boletos.size();
        f.subtotal = subtotal;
        f.iva = Reglas.iva(subtotal);
        f.total = subtotal.add(f.iva);
        f.tasaMensual = BigDecimal.ZERO;
        if (f.formaPago.equals("CREDITO")) {
            f.tasaMensual = p.tasaMensual;
            f.numCuotas = p.cuotas;
            f.cuotas = Reglas.amortizar(f.total, p.tasaMensual, p.cuotas, LocalDate.now());
        }
        return f;
    }

    /** Guarda la compra, los boletos, la factura, las cuotas y el movimiento. */
    int registrar(Connection c, String usuario, Factura f) throws SQLException {
        int id = Bd.ejecutar(c, "INSERT INTO compra (usuario,cliente_nombre,cliente_cedula,cliente_email,forma_pago,subtotal,iva,total,"
                        + "tasa_mensual,num_cuotas,fecha) VALUES (?,?,?,?,?,?,?,?,?,?,NOW())",
                usuario, f.clienteNombre, f.clienteCedula, f.clienteEmail, f.formaPago, f.subtotal, f.iva, f.total,
                f.tasaMensual, f.numCuotas);
        StringBuilder detalle = new StringBuilder();
        for (Boleto b : f.boletos) {
            try {
                Bd.ejecutar(c, "INSERT INTO boleto (id_compra,id_vuelo,asiento,pasajero_nombre,pasajero_cedula,valor) VALUES (?,?,?,?,?,?)",
                        id, b.idVuelo, b.asiento, b.pasajeroNombre, b.pasajeroCedula, b.valor);
            } catch (java.sql.SQLIntegrityConstraintViolationException e) {
                throw new ReglaNegocio("El asiento " + b.asiento + " del vuelo " + b.numeroVuelo + " acaba de ser vendido.");
            }
            detalle.append(b.numeroVuelo).append(' ').append(b.origen).append('-').append(b.destino)
                    .append(" asiento ").append(b.asiento).append(' ').append(b.clase).append(" (").append(b.matricula).append(") $").append(b.valor).append("; ");
        }
        for (Cuota q : f.cuotas)
            Bd.ejecutar(c, "INSERT INTO cuota (id_compra,numero,vencimiento,valor_cuota,interes,capital,saldo) VALUES (?,?,?,?,?,?,?)",
                    id, q.numero, q.vencimiento, q.valorCuota, q.interes, q.capital, q.saldo);
        Bd.ejecutar(c, "INSERT INTO factura (id_compra,numero,fecha_emision) VALUES (?,?,NOW())",
                id, String.format("001-001-%09d", id));
        ServicioSesion.movimiento(c, usuario, "COMPRA", f.clienteNombre, detalle.toString(), f.total, f.formaPago, id);
        return id;
    }

    public Factura comprar(Sesion s, Pedido p) {
        if (p != null && "QR".equalsIgnoreCase(p.formaPago))
            throw new ReglaNegocio("El pago con QR se registra al confirmar el codigo.");
        return Bd.en(c -> leer(c, registrar(c, s.usuario, preparar(c, p))));
    }

    private static Factura cabecera(ResultSet r) throws SQLException {
        Factura f = new Factura();
        f.idCompra = r.getInt("id_compra");
        f.numero = r.getString("numero");
        f.fecha = hora(r, "fecha");
        f.vendedor = r.getString("usuario");
        f.clienteNombre = r.getString("cliente_nombre");
        f.clienteCedula = r.getString("cliente_cedula");
        f.clienteEmail = r.getString("cliente_email");
        f.formaPago = r.getString("forma_pago");
        f.estado = r.getString("estado");
        f.subtotal = r.getBigDecimal("subtotal");
        f.iva = r.getBigDecimal("iva");
        f.total = r.getBigDecimal("total");
        f.tasaMensual = r.getBigDecimal("tasa_mensual");
        f.numCuotas = r.getInt("num_cuotas");
        return f;
    }

    private static final String COMPRAS = "SELECT c.*, f.numero FROM compra c JOIN factura f ON f.id_compra=c.id_compra ";

    private Factura leer(Connection c, int id) throws SQLException {
        Factura f = Bd.uno(c, ServicioVentas::cabecera, COMPRAS + "WHERE c.id_compra=?", id);
        if (f == null) throw new ReglaNegocio("La compra no existe.");
        f.boletos = Bd.listar(c, r -> {
            Boleto b = new Boleto();
            b.idVuelo = r.getInt("id_vuelo");
            b.numeroVuelo = r.getString("numero_vuelo");
            b.origen = r.getString("ciudad_origen");
            b.destino = r.getString("ciudad_destino");
            b.horaSalida = hora(r, "hora_salida");
            b.avion = r.getString("modelo");
            b.matricula = r.getString("matricula");
            b.asiento = r.getString("asiento");
            b.clase = Reglas.clase(b.asiento);
            b.pasajeroNombre = r.getString("pasajero_nombre");
            b.pasajeroCedula = r.getString("pasajero_cedula");
            b.valor = r.getBigDecimal("valor");
            return b;
        }, "SELECT b.*, v.numero_vuelo, v.ciudad_origen, v.ciudad_destino, v.hora_salida, a.modelo, a.matricula FROM boleto b "
                + "JOIN vuelo v ON v.id_vuelo=b.id_vuelo JOIN avion a ON a.id_avion=v.id_avion WHERE b.id_compra=? ORDER BY b.id_boleto", id);
        f.cantidad = f.boletos.size();
        f.cuotas = Bd.listar(c, r -> {
            Cuota q = new Cuota();
            q.numero = r.getInt("numero");
            q.vencimiento = r.getString("vencimiento");
            q.valorCuota = r.getBigDecimal("valor_cuota");
            q.interes = r.getBigDecimal("interes");
            q.capital = r.getBigDecimal("capital");
            q.saldo = r.getBigDecimal("saldo");
            return q;
        }, "SELECT * FROM cuota WHERE id_compra=? ORDER BY numero", id);
        return f;
    }

    private static void permitir(Sesion s, Factura f) {
        if (!s.rol.equals("ADMIN") && !s.usuario.equals(f.vendedor))
            throw new ReglaNegocio("Solo puede consultar o anular sus propias ventas.");
    }

    public Factura factura(Sesion s, int idCompra) {
        Factura f = Bd.en(c -> leer(c, idCompra));
        permitir(s, f);
        return f;
    }

    private static String filtro(String texto) {
        return "%" + (texto == null ? "" : texto.trim()) + "%";
    }

    public Listado compras(Sesion s, String texto) {
        Listado l = new Listado();
        l.compras = Bd.en(c -> {
            List<Factura> lista = Bd.listar(c, ServicioVentas::cabecera, COMPRAS
                            + "WHERE (?='ADMIN' OR c.usuario=?) AND (c.cliente_nombre LIKE ? OR c.cliente_cedula LIKE ? OR f.numero LIKE ?) "
                            + "ORDER BY c.id_compra DESC LIMIT 100",
                    s.rol, s.usuario, filtro(texto), filtro(texto), filtro(texto));
            for (Factura f : lista) {
                List<String> rutas = Bd.listar(c, r -> r.getString(1),
                        "SELECT CONCAT(v.ciudad_origen,'-',v.ciudad_destino) FROM boleto b JOIN vuelo v ON v.id_vuelo=b.id_vuelo "
                                + "WHERE b.id_compra=? ORDER BY b.id_boleto", f.idCompra);
                f.cantidad = rutas.size();
                f.rutas = String.join(", ", rutas);
            }
            return new ArrayList<>(lista);
        });
        return l;
    }

    public Factura anular(Sesion s, int idCompra) {
        return Bd.en(c -> {
            Factura f = leer(c, idCompra);
            permitir(s, f);
            if (f.estado.equals("ANULADA")) throw new ReglaNegocio("La compra ya esta anulada.");
            if (f.boletos.stream().anyMatch(b -> !LocalDateTime.parse(b.horaSalida, FH).isAfter(LocalDateTime.now())))
                throw new ReglaNegocio("No se puede anular: uno de los vuelos ya salio.");
            Bd.ejecutar(c, "UPDATE compra SET estado='ANULADA' WHERE id_compra=?", idCompra);
            Bd.ejecutar(c, "UPDATE boleto SET ocupado=NULL WHERE id_compra=?", idCompra);
            ServicioSesion.movimiento(c, s.usuario, "ANULACION", f.clienteNombre,
                    "Anulacion de la factura " + f.numero, f.total, f.formaPago, idCompra);
            f.estado = "ANULADA";
            return f;
        });
    }

    public Listado movimientos(Sesion s, String texto) {
        Listado l = new Listado();
        l.movimientos = Bd.en(c -> Bd.listar(c, r -> {
            Movimiento m = new Movimiento();
            m.fecha = hora(r, "fecha");
            m.usuario = r.getString("usuario");
            m.tipo = r.getString("tipo");
            m.cliente = r.getString("cliente");
            m.detalle = r.getString("detalle");
            m.monto = r.getBigDecimal("monto");
            m.formaPago = r.getString("forma_pago");
            m.idCompra = (Integer) r.getObject("id_compra");
            return m;
        }, "SELECT * FROM movimiento WHERE (?='ADMIN' OR usuario=?) AND "
                + "CONCAT_WS(' ',usuario,tipo,cliente,detalle,forma_pago) LIKE ? ORDER BY id_movimiento DESC LIMIT 200",
                s.rol, s.usuario, filtro(texto)));
        return l;
    }
}
