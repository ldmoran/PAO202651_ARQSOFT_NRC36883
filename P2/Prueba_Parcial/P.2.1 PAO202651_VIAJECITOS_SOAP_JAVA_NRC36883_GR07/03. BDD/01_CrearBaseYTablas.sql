-- Aerolineas Condor (MySQL 8): esquema completo. Se puede ejecutar varias veces (borra y vuelve a crear).
CREATE DATABASE IF NOT EXISTS aerolineas_condor CHARACTER SET utf8mb4;
USE aerolineas_condor;
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS movimiento, pago_qr, cuota, factura, boleto, compra, vuelo, avion, agencia, aeropuerto, usuario;
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE usuario (
  usuario    VARCHAR(30) PRIMARY KEY,
  nombre     VARCHAR(60) NOT NULL,
  rol        VARCHAR(10) NOT NULL CHECK (rol IN ('ADMIN','AGENTE')),
  sal        CHAR(16)    NOT NULL,
  clave_hash CHAR(64)    NOT NULL,
  estado     VARCHAR(10) NOT NULL DEFAULT 'ACTIVO' CHECK (estado IN ('ACTIVO','INACTIVO'))
) ENGINE=InnoDB;

CREATE TABLE aeropuerto (
  cod_ciudad VARCHAR(3)   PRIMARY KEY,
  ciudad     VARCHAR(40)  NOT NULL,
  nombre     VARCHAR(80)  NOT NULL,
  pais       VARCHAR(30)  NOT NULL,
  latitud    DECIMAL(9,6) NOT NULL,
  longitud   DECIMAL(9,6) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE avion (
  id_avion  INT AUTO_INCREMENT PRIMARY KEY,
  matricula VARCHAR(10) NOT NULL UNIQUE,
  modelo    VARCHAR(40) NOT NULL,
  filas     INT         NOT NULL CHECK (filas BETWEEN 1 AND 40),
  columnas  VARCHAR(8)  NOT NULL
) ENGINE=InnoDB;

CREATE TABLE vuelo (
  id_vuelo       INT AUTO_INCREMENT PRIMARY KEY,
  numero_vuelo   VARCHAR(8)   NOT NULL,
  ciudad_origen  VARCHAR(3)   NOT NULL,
  ciudad_destino VARCHAR(3)   NOT NULL,
  valor          NUMERIC(7,2) NOT NULL CHECK (valor > 0),
  hora_salida    DATETIME     NOT NULL,
  id_avion       INT          NOT NULL,
  estado         VARCHAR(12)  NOT NULL DEFAULT 'PROGRAMADO' CHECK (estado IN ('PROGRAMADO','CANCELADO')),
  FOREIGN KEY (ciudad_origen)  REFERENCES aeropuerto(cod_ciudad),
  FOREIGN KEY (ciudad_destino) REFERENCES aeropuerto(cod_ciudad),
  FOREIGN KEY (id_avion)       REFERENCES avion(id_avion),
  CHECK (ciudad_origen <> ciudad_destino),
  INDEX ix_vuelo_ruta (ciudad_origen, ciudad_destino, hora_salida)
) ENGINE=InnoDB;

-- Una compra agrupa uno o varios boletos, incluso de vuelos, destinos y aviones distintos.
CREATE TABLE compra (
  id_compra      INT AUTO_INCREMENT PRIMARY KEY,
  usuario        VARCHAR(30)   NOT NULL,
  cliente_nombre VARCHAR(80)   NOT NULL,
  cliente_cedula VARCHAR(13)   NOT NULL,
  cliente_email  VARCHAR(100)  NOT NULL,
  forma_pago     VARCHAR(8)    NOT NULL CHECK (forma_pago IN ('CONTADO','CREDITO','QR')),
  subtotal       NUMERIC(10,2) NOT NULL,
  iva            NUMERIC(10,2) NOT NULL,
  total          NUMERIC(10,2) NOT NULL,
  tasa_mensual   NUMERIC(5,2)  NOT NULL DEFAULT 0,
  num_cuotas     INT           NOT NULL DEFAULT 0,
  fecha          DATETIME      NOT NULL,
  estado         VARCHAR(8)    NOT NULL DEFAULT 'EMITIDA' CHECK (estado IN ('EMITIDA','ANULADA')),
  FOREIGN KEY (usuario) REFERENCES usuario(usuario)
) ENGINE=InnoDB;

-- Un boleto por asiento. "ocupado" es NULL cuando se anula, asi el asiento vuelve a venderse
-- y la llave unica impide vender dos veces el mismo asiento.
CREATE TABLE boleto (
  id_boleto       INT AUTO_INCREMENT PRIMARY KEY,
  id_compra       INT          NOT NULL,
  id_vuelo        INT          NOT NULL,
  asiento         VARCHAR(4)   NOT NULL,
  pasajero_nombre VARCHAR(80)  NOT NULL,
  pasajero_cedula VARCHAR(13)  NOT NULL,
  valor           NUMERIC(7,2) NOT NULL,
  ocupado         TINYINT      NULL DEFAULT 1,
  FOREIGN KEY (id_compra) REFERENCES compra(id_compra),
  FOREIGN KEY (id_vuelo)  REFERENCES vuelo(id_vuelo),
  UNIQUE KEY uq_asiento (id_vuelo, asiento, ocupado)
) ENGINE=InnoDB;

CREATE TABLE factura (
  id_factura    INT AUTO_INCREMENT PRIMARY KEY,
  id_compra     INT         NOT NULL UNIQUE,
  numero        VARCHAR(20) NOT NULL UNIQUE,
  fecha_emision DATETIME    NOT NULL,
  FOREIGN KEY (id_compra) REFERENCES compra(id_compra)
) ENGINE=InnoDB;

CREATE TABLE cuota (
  id_cuota    INT AUTO_INCREMENT PRIMARY KEY,
  id_compra   INT           NOT NULL,
  numero      INT           NOT NULL,
  vencimiento DATE          NOT NULL,
  valor_cuota NUMERIC(10,2) NOT NULL,
  interes     NUMERIC(10,2) NOT NULL,
  capital     NUMERIC(10,2) NOT NULL,
  saldo       NUMERIC(10,2) NOT NULL,
  FOREIGN KEY (id_compra) REFERENCES compra(id_compra),
  UNIQUE (id_compra, numero)
) ENGINE=InnoDB;

-- Mientras no se confirma el pago del QR la compra no existe (solo se guarda el pedido).
CREATE TABLE pago_qr (
  token     CHAR(36)      PRIMARY KEY,
  usuario   VARCHAR(30)   NOT NULL,
  pedido    TEXT          NOT NULL,
  total     NUMERIC(10,2) NOT NULL,
  estado    VARCHAR(10)   NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE','PAGADO')),
  fecha     DATETIME      NOT NULL,
  id_compra INT           NULL,
  FOREIGN KEY (usuario) REFERENCES usuario(usuario)
) ENGINE=InnoDB;

CREATE TABLE agencia (
  cod_agencia VARCHAR(6)   PRIMARY KEY,
  nombre      VARCHAR(80)  NOT NULL,
  direccion   VARCHAR(120) NOT NULL,
  ciudad      VARCHAR(40)  NOT NULL,
  telefono    VARCHAR(15)  NOT NULL,
  horario     VARCHAR(100) NOT NULL,
  latitud     DECIMAL(9,6) NOT NULL,
  longitud    DECIMAL(9,6) NOT NULL
) ENGINE=InnoDB;

-- Registro de movimientos: quien hizo que, cuando, por cuanto y como se pago.
CREATE TABLE movimiento (
  id_movimiento INT AUTO_INCREMENT PRIMARY KEY,
  fecha         DATETIME      NOT NULL,
  usuario       VARCHAR(30)   NOT NULL,
  tipo          VARCHAR(16)   NOT NULL,
  cliente       VARCHAR(80)   NULL,
  detalle       VARCHAR(500)  NOT NULL,
  monto         NUMERIC(10,2) NULL,
  forma_pago    VARCHAR(8)    NULL,
  id_compra     INT           NULL,
  INDEX ix_mov_fecha (fecha)
) ENGINE=InnoDB;
