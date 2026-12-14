USE eurekabank_db;

CREATE TABLE IF NOT EXISTS clientes (
    id_cliente     BIGINT AUTO_INCREMENT PRIMARY KEY,
    identificacion VARCHAR(20)  NOT NULL,
    nombre         VARCHAR(80)  NOT NULL,
    apellido       VARCHAR(80)  NOT NULL,
    correo         VARCHAR(120) NOT NULL,
    telefono       VARCHAR(20),
    fecha_registro DATETIME(6)  DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_clientes_identificacion UNIQUE (identificacion),
    CONSTRAINT uq_clientes_correo UNIQUE (correo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS usuarios (
    id_usuario        BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_cliente        BIGINT       NOT NULL,
    username          VARCHAR(50)  NOT NULL,
    password_hash     VARCHAR(255) NOT NULL,
    rol               VARCHAR(20)  NOT NULL DEFAULT 'CLIENTE',
    activo            BOOLEAN      NOT NULL DEFAULT TRUE,
    intentos_fallidos INT          NOT NULL DEFAULT 0,
    bloqueado_hasta   DATETIME(6),
    ultimo_acceso     DATETIME(6),
    CONSTRAINT uq_usuarios_username UNIQUE (username),
    CONSTRAINT uq_usuarios_cliente UNIQUE (id_cliente),
    CONSTRAINT fk_usuarios_cliente FOREIGN KEY (id_cliente) REFERENCES clientes (id_cliente),
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('CLIENTE', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cuentas (
    id_cuenta     BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_cliente    BIGINT        NOT NULL,
    numero_cuenta VARCHAR(30)   NOT NULL,
    tipo          VARCHAR(30)   NOT NULL,
    saldo         DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    moneda        CHAR(3)       NOT NULL DEFAULT 'USD',
    estado        VARCHAR(20)   NOT NULL DEFAULT 'ACTIVA',
    CONSTRAINT uq_cuentas_numero UNIQUE (numero_cuenta),
    CONSTRAINT fk_cuentas_cliente FOREIGN KEY (id_cliente) REFERENCES clientes (id_cliente),
    CONSTRAINT ck_cuentas_saldo CHECK (saldo >= 0),
    CONSTRAINT ck_cuentas_estado CHECK (estado IN ('ACTIVA', 'INACTIVA', 'BLOQUEADA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE INDEX ix_cuentas_cliente ON cuentas (id_cliente);

CREATE TABLE IF NOT EXISTS establecimientos (
    id_establecimiento  BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre              VARCHAR(120) NOT NULL,
    ruc                 VARCHAR(20)  NOT NULL,
    direccion           VARCHAR(200),
    telefono            VARCHAR(20),
    correo              VARCHAR(120),
    id_cuenta_receptora BIGINT       NOT NULL,
    estado              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO',
    fecha_registro      DATETIME(6)  DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_establecimientos_ruc UNIQUE (ruc),
    CONSTRAINT uq_establecimientos_cuenta UNIQUE (id_cuenta_receptora),
    CONSTRAINT fk_establecimientos_cuenta FOREIGN KEY (id_cuenta_receptora) REFERENCES cuentas (id_cuenta)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS codigos_qr (
    id_qr              BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_establecimiento BIGINT      NOT NULL,
    token              CHAR(36)    NOT NULL,
    estado             VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
    fecha_creacion     DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
    fecha_expiracion   DATETIME(6),
    CONSTRAINT uq_codigos_qr_token UNIQUE (token),
    CONSTRAINT fk_codigos_qr_establecimiento FOREIGN KEY (id_establecimiento) REFERENCES establecimientos (id_establecimiento)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE INDEX ix_codigos_qr_establecimiento ON codigos_qr (id_establecimiento);

CREATE TABLE IF NOT EXISTS pagos (
    id_pago            BIGINT AUTO_INCREMENT PRIMARY KEY,
    referencia         VARCHAR(50)   NOT NULL,
    id_cliente         BIGINT        NOT NULL,
    id_cuenta_origen   BIGINT        NOT NULL,
    id_establecimiento BIGINT        NOT NULL,
    id_qr              BIGINT        NOT NULL,
    importe            DECIMAL(15,2) NOT NULL,
    moneda             CHAR(3)       NOT NULL DEFAULT 'USD',
    estado             VARCHAR(20)   NOT NULL DEFAULT 'PENDIENTE',
    clave_idempotencia VARCHAR(64)   NOT NULL,
    fecha_pago         DATETIME(6),
    fecha_creacion     DATETIME(6)   DEFAULT CURRENT_TIMESTAMP(6),
    fecha_anulacion    DATETIME(6),
    motivo_anulacion   VARCHAR(255),
    CONSTRAINT uq_pagos_referencia UNIQUE (referencia),
    CONSTRAINT uq_pagos_idempotencia UNIQUE (clave_idempotencia),
    CONSTRAINT fk_pagos_cliente FOREIGN KEY (id_cliente) REFERENCES clientes (id_cliente),
    CONSTRAINT fk_pagos_cuenta FOREIGN KEY (id_cuenta_origen) REFERENCES cuentas (id_cuenta),
    CONSTRAINT fk_pagos_establecimiento FOREIGN KEY (id_establecimiento) REFERENCES establecimientos (id_establecimiento),
    CONSTRAINT fk_pagos_qr FOREIGN KEY (id_qr) REFERENCES codigos_qr (id_qr),
    CONSTRAINT ck_pagos_importe CHECK (importe > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE INDEX ix_pagos_cliente_fecha ON pagos (id_cliente, fecha_pago);

CREATE TABLE IF NOT EXISTS movimientos (
    id_movimiento    BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_cuenta        BIGINT        NOT NULL,
    tipo             VARCHAR(30)   NOT NULL,
    valor            DECIMAL(15,2) NOT NULL,
    fecha            DATETIME(6)   DEFAULT CURRENT_TIMESTAMP(6),
    descripcion      VARCHAR(255),
    saldo_resultante DECIMAL(15,2) NOT NULL,
    id_pago          BIGINT,
    CONSTRAINT fk_movimientos_cuenta FOREIGN KEY (id_cuenta) REFERENCES cuentas (id_cuenta),
    CONSTRAINT fk_movimientos_pago FOREIGN KEY (id_pago) REFERENCES pagos (id_pago),
    CONSTRAINT ck_movimientos_valor CHECK (valor > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE INDEX ix_movimientos_cuenta_fecha ON movimientos (id_cuenta, fecha);

CREATE TABLE IF NOT EXISTS agencias (
    id_agencia     BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo         VARCHAR(15)   NOT NULL,
    nombre         VARCHAR(100)  NOT NULL,
    direccion      VARCHAR(200)  NOT NULL,
    ciudad         VARCHAR(80)   NOT NULL,
    provincia      VARCHAR(80)   NOT NULL,
    telefono       VARCHAR(20),
    correo         VARCHAR(120),
    latitud        DECIMAL(10,7) NOT NULL,
    longitud       DECIMAL(10,7) NOT NULL,
    horario        VARCHAR(150),
    servicios      VARCHAR(500),
    estado         VARCHAR(10)   NOT NULL DEFAULT 'ACTIVA',
    fecha_registro DATETIME(6)   DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_agencias_codigo UNIQUE (codigo),
    CONSTRAINT ck_agencias_lat CHECK (latitud BETWEEN -90 AND 90),
    CONSTRAINT ck_agencias_lon CHECK (longitud BETWEEN -180 AND 180)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS auditoria (
    id_auditoria BIGINT AUTO_INCREMENT PRIMARY KEY,
    fecha        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    username     VARCHAR(50),
    accion       VARCHAR(40)  NOT NULL,
    detalle      VARCHAR(500),
    ip           VARCHAR(45)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE INDEX ix_auditoria_fecha ON auditoria (fecha);
