package com.eurekabank.repository;

import com.eurekabank.model.Agencia;
import com.eurekabank.model.Auditoria;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums;
import com.eurekabank.model.Establecimiento;
import com.eurekabank.model.Movimiento;
import com.eurekabank.model.Pago;
import com.eurekabank.model.Usuario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

/**
 * Repositorios: unica capa que habla JPQL con la base de datos. Reciben el EntityManager de quien controla la
 * transaccion (los servicios), asi varias operaciones pueden confirmarse o revertirse juntas.
 * Todas las consultas son parametrizadas (sin concatenar texto): no hay inyeccion SQL.
 */
public final class Repositorios {

    private Repositorios() {
    }

    // ------------------------------------------------------------------------------------------- clientes
    public static final class Clientes {
        private final EntityManager em;

        public Clientes(EntityManager em) {
            this.em = em;
        }

        public Optional<Cliente> porId(Long id) {
            return Optional.ofNullable(em.find(Cliente.class, id));
        }

        public boolean existeIdentificacion(String identificacion) {
            return em.createQuery("select count(c) from Cliente c where c.identificacion = :v", Long.class)
                    .setParameter("v", identificacion).getSingleResult() > 0;
        }

        public boolean existeCorreo(String correo) {
            return em.createQuery("select count(c) from Cliente c where lower(c.correo) = :v", Long.class)
                    .setParameter("v", correo.toLowerCase()).getSingleResult() > 0;
        }

        public List<Cliente> listar() {
            return em.createQuery("select c from Cliente c order by c.id desc", Cliente.class).getResultList();
        }

        public long contar() {
            return em.createQuery("select count(c) from Cliente c", Long.class).getSingleResult();
        }

        public void guardar(Cliente c) {
            em.persist(c);
        }
    }

    // ------------------------------------------------------------------------------------------ usuarios
    public static final class Usuarios {
        private final EntityManager em;

        public Usuarios(EntityManager em) {
            this.em = em;
        }

        public Optional<Usuario> porUsername(String username) {
            return em.createQuery("select u from Usuario u join fetch u.cliente where lower(u.username) = :v", Usuario.class)
                    .setParameter("v", username.toLowerCase()).getResultStream().findFirst();
        }

        /** Con bloqueo de fila: evita que dos intentos simultaneos se salten el conteo de fallos. */
        public Optional<Usuario> porUsernameBloqueando(String username) {
            return em.createQuery("select u from Usuario u join fetch u.cliente where lower(u.username) = :v", Usuario.class)
                    .setParameter("v", username.toLowerCase()).setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getResultStream().findFirst();
        }

        public Optional<Usuario> porCliente(Long idCliente) {
            return em.createQuery("select u from Usuario u where u.cliente.id = :v", Usuario.class)
                    .setParameter("v", idCliente).getResultStream().findFirst();
        }

        public boolean existeUsername(String username) {
            return em.createQuery("select count(u) from Usuario u where lower(u.username) = :v", Long.class)
                    .setParameter("v", username.toLowerCase()).getSingleResult() > 0;
        }

        public void guardar(Usuario u) {
            em.persist(u);
        }
    }

    // ------------------------------------------------------------------------------------------- cuentas
    public static final class Cuentas {
        private final EntityManager em;

        public Cuentas(EntityManager em) {
            this.em = em;
        }

        public Optional<Cuenta> porId(Long id) {
            return Optional.ofNullable(em.find(Cuenta.class, id));
        }

        /**
         * Lee y BLOQUEA la fila hasta el fin de la transaccion (SELECT ... FOR UPDATE) y vuelve a leer su estado:
         * si la cuenta ya estaba cargada en memoria, el saldo se actualiza con lo ultimo confirmado en la base.
         * Sin esto, dos operaciones simultaneas podrian trabajar con un saldo viejo.
         */
        public Optional<Cuenta> porIdBloqueando(Long id) {
            Cuenta c = em.find(Cuenta.class, id);
            if (c == null) {
                return Optional.empty();
            }
            em.refresh(c, LockModeType.PESSIMISTIC_WRITE);
            return Optional.of(c);
        }

        /** Id del cliente titular de la cuenta, sin cargar la cuenta ni bloquearla (para comprobar propiedad antes de bloquear). */
        public Optional<Long> idClienteDe(Long idCuenta) {
            return em.createQuery("select c.cliente.id from Cuenta c where c.id = :id", Long.class)
                    .setParameter("id", idCuenta).getResultStream().findFirst();
        }

        public Optional<Cuenta> porNumero(String numero) {
            return em.createQuery("select c from Cuenta c where c.numeroCuenta = :n", Cuenta.class)
                    .setParameter("n", numero).getResultStream().findFirst();
        }

        public boolean existeNumero(String numero) {
            return em.createQuery("select count(c) from Cuenta c where c.numeroCuenta = :n", Long.class)
                    .setParameter("n", numero).getSingleResult() > 0;
        }

        public List<Cuenta> porCliente(Long idCliente) {
            return em.createQuery("select c from Cuenta c where c.cliente.id = :id order by c.id", Cuenta.class)
                    .setParameter("id", idCliente).getResultList();
        }

        public long contar() {
            return em.createQuery("select count(c) from Cuenta c", Long.class).getSingleResult();
        }

        public void guardar(Cuenta c) {
            em.persist(c);
        }
    }

    // --------------------------------------------------------------------------------------- movimientos
    public static final class Movimientos {
        private final EntityManager em;

        public Movimientos(EntityManager em) {
            this.em = em;
        }

        public void guardar(Movimiento m) {
            em.persist(m);
        }

        public long contar(Long idCuenta, Enums.TipoMovimiento tipo) {
            String jpql = "select count(m) from Movimiento m where m.cuenta.id = :c" + (tipo != null ? " and m.tipo = :t" : "");
            var q = em.createQuery(jpql, Long.class).setParameter("c", idCuenta);
            if (tipo != null) {
                q.setParameter("t", tipo);
            }
            return q.getSingleResult();
        }

        public List<Movimiento> pagina(Long idCuenta, Enums.TipoMovimiento tipo, int desde, int tamano) {
            String jpql = "select m from Movimiento m join fetch m.cuenta where m.cuenta.id = :c"
                    + (tipo != null ? " and m.tipo = :t" : "") + " order by m.fecha desc, m.id desc";
            var q = em.createQuery(jpql, Movimiento.class).setParameter("c", idCuenta);
            if (tipo != null) {
                q.setParameter("t", tipo);
            }
            return q.setFirstResult(desde).setMaxResults(tamano).getResultList();
        }

        public List<Movimiento> recientesDelCliente(Long idCliente, int cantidad) {
            return em.createQuery("select m from Movimiento m join fetch m.cuenta c where c.cliente.id = :cl "
                            + "order by m.fecha desc, m.id desc", Movimiento.class)
                    .setParameter("cl", idCliente).setMaxResults(cantidad).getResultList();
        }
    }

    // ------------------------------------------------------------------------------------ establecimientos
    public static final class Establecimientos {
        private final EntityManager em;

        public Establecimientos(EntityManager em) {
            this.em = em;
        }

        public Optional<Establecimiento> porId(Long id) {
            return Optional.ofNullable(em.find(Establecimiento.class, id));
        }

        public boolean existeRuc(String ruc) {
            return em.createQuery("select count(e) from Establecimiento e where e.ruc = :r", Long.class)
                    .setParameter("r", ruc).getSingleResult() > 0;
        }

        public List<Establecimiento> listar() {
            return em.createQuery("select e from Establecimiento e order by e.nombre", Establecimiento.class).getResultList();
        }

        public long contar() {
            return em.createQuery("select count(e) from Establecimiento e", Long.class).getSingleResult();
        }

        public void guardar(Establecimiento e) {
            em.persist(e);
        }
    }

    // ------------------------------------------------------------------------------------------- codigos QR
    public static final class CodigosQr {
        private final EntityManager em;

        public CodigosQr(EntityManager em) {
            this.em = em;
        }

        public Optional<CodigoQr> porToken(String token) {
            return em.createQuery("select q from CodigoQr q join fetch q.establecimiento where q.token = :t", CodigoQr.class)
                    .setParameter("t", token).getResultStream().findFirst();
        }

        public Optional<CodigoQr> vigenteDe(Long idEstablecimiento) {
            return em.createQuery("select q from CodigoQr q where q.establecimiento.id = :e and q.estado = :a "
                            + "order by q.id desc", CodigoQr.class)
                    .setParameter("e", idEstablecimiento).setParameter("a", Enums.EstadoRegistro.ACTIVO)
                    .setMaxResults(1).getResultStream().findFirst();
        }

        public List<CodigoQr> activosDe(Long idEstablecimiento) {
            return em.createQuery("select q from CodigoQr q where q.establecimiento.id = :e and q.estado = :a", CodigoQr.class)
                    .setParameter("e", idEstablecimiento).setParameter("a", Enums.EstadoRegistro.ACTIVO).getResultList();
        }

        public void guardar(CodigoQr q) {
            em.persist(q);
        }
    }

    // ------------------------------------------------------------------------------------------------ pagos
    public static final class Pagos {
        private final EntityManager em;

        public Pagos(EntityManager em) {
            this.em = em;
        }

        public Optional<Pago> porId(Long id) {
            return Optional.ofNullable(em.find(Pago.class, id));
        }

        public Optional<Pago> porReferencia(String referencia) {
            return em.createQuery("select p from Pago p where p.referencia = :r", Pago.class)
                    .setParameter("r", referencia).getResultStream().findFirst();
        }

        public Optional<Pago> porClave(String clave) {
            return em.createQuery("select p from Pago p where p.claveIdempotencia = :c", Pago.class)
                    .setParameter("c", clave).getResultStream().findFirst();
        }

        public List<Pago> delCliente(Long idCliente, int maximo) {
            return em.createQuery("select p from Pago p where p.cliente.id = :c order by p.fechaCreacion desc, p.id desc", Pago.class)
                    .setParameter("c", idCliente).setMaxResults(maximo).getResultList();
        }

        public List<Pago> recientes(int maximo) {
            return em.createQuery("select p from Pago p order by p.fechaCreacion desc, p.id desc", Pago.class)
                    .setMaxResults(maximo).getResultList();
        }

        public long contarCompletados() {
            return em.createQuery("select count(p) from Pago p where p.estado = :e", Long.class)
                    .setParameter("e", Enums.EstadoPago.COMPLETADO).getSingleResult();
        }

        public java.math.BigDecimal sumaCompletados() {
            java.math.BigDecimal suma = em.createQuery("select sum(p.importe) from Pago p where p.estado = :e", java.math.BigDecimal.class)
                    .setParameter("e", Enums.EstadoPago.COMPLETADO).getSingleResult();
            return suma == null ? java.math.BigDecimal.ZERO.setScale(2) : suma;
        }

        public void guardar(Pago p) {
            em.persist(p);
        }
    }

    // --------------------------------------------------------------------------------------------- agencias
    public static final class Agencias {
        private final EntityManager em;

        public Agencias(EntityManager em) {
            this.em = em;
        }

        public Optional<Agencia> porId(Long id) {
            return Optional.ofNullable(em.find(Agencia.class, id));
        }

        public boolean existeCodigo(String codigo) {
            return em.createQuery("select count(a) from Agencia a where a.codigo = :c", Long.class)
                    .setParameter("c", codigo).getSingleResult() > 0;
        }

        public List<Agencia> activas() {
            return em.createQuery("select a from Agencia a where a.estado = :e order by a.ciudad, a.nombre", Agencia.class)
                    .setParameter("e", Enums.EstadoAgencia.ACTIVA).getResultList();
        }

        public List<Agencia> todas() {
            return em.createQuery("select a from Agencia a order by a.ciudad, a.nombre", Agencia.class).getResultList();
        }

        public long contar() {
            return em.createQuery("select count(a) from Agencia a", Long.class).getSingleResult();
        }

        public void guardar(Agencia a) {
            em.persist(a);
        }
    }

    // ------------------------------------------------------------------------------------------- auditoria
    public static final class Auditorias {
        private final EntityManager em;

        public Auditorias(EntityManager em) {
            this.em = em;
        }

        public void registrar(String username, String accion, String detalle, String ip) {
            Auditoria a = new Auditoria();
            a.setUsername(username);
            a.setAccion(accion);
            a.setDetalle(detalle == null ? null : (detalle.length() > 500 ? detalle.substring(0, 500) : detalle));
            a.setIp(ip);
            em.persist(a);
        }
    }
}
